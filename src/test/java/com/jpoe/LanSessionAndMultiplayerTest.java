package com.jpoe;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.CharacterClass;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemRarity;
import com.jpoe.engine.modifier.ModifierEngine;
import com.jpoe.engine.modifier.StatType;
import com.jpoe.game.entity.Player;
import com.jpoe.network.GameSessionServer;
import com.jpoe.network.LanHostServer;
import com.jpoe.network.LootAllocationMode;
import com.jpoe.network.SessionMode;
import com.jpoe.service.CharacterSaveService;
import com.jpoe.service.CraftingService;
import com.jpoe.service.LootService;
import com.jpoe.service.ProgressionService;
import com.jpoe.service.SkillAndAuraRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class)
class LanSessionAndMultiplayerTest {

    @Autowired
    private GameBalanceProperties balance;
    @Autowired
    private ProgressionService progressionService;
    @Autowired
    private SkillAndAuraRegistry skillAndAuraRegistry;
    @Autowired
    private CharacterSaveService characterSaveService;
    @Autowired
    private CraftingService craftingService;
    @Autowired
    private LootService lootService;
    @Autowired
    private ModifierEngine modifierEngine;

    @Test
    void lanSessionEnforcesMaxPlayersProximityAurasLootAllocationAndDisconnectPersistence(@TempDir Path tempDir) throws Exception {
        GameSessionServer server = new GameSessionServer(
                SessionMode.LAN_HOST, "Karui LAN Party", balance,
                progressionService, skillAndAuraRegistry, characterSaveService);

        assertEquals(4, server.getMaxPlayers());

        Player p1 = new Player(balance, lootService.createStarterClub(), 100f, 100f);
        p1.setLevel(40); // plenty of mana for flat-reservation Auras
        assertTrue(p1.activateAura("determination"));

        Player p2 = new Player(balance, lootService.createStarterClub(), 220f, 100f); // 120px away -> inside Aura range!
        Player p3 = new Player(balance, lootService.createStarterClub(), 900f, 900f); // far away -> outside Aura range!
        Player p4 = new Player(balance, lootService.createStarterClub(), 150f, 150f);
        Player p5 = new Player(balance, lootService.createStarterClub(), 150f, 150f);

        assertTrue(server.joinOrReconnect("p1", "char_p1", "HostKarui", CharacterClass.MARAUDER, p1));
        assertTrue(server.joinOrReconnect("p2", "char_p2", "AllyTwo", CharacterClass.MARAUDER, p2));
        assertTrue(server.joinOrReconnect("p3", "char_p3", "AllyFar", CharacterClass.MARAUDER, p3));
        assertTrue(server.joinOrReconnect("p4", "char_p4", "AllyFour", CharacterClass.MARAUDER, p4));
        // 5th player rejected cleanly when max-players=4
        assertFalse(server.joinOrReconnect("p5", "char_p5", "ExtraFive", CharacterClass.MARAUDER, p5));
        assertEquals(4, server.getConnectedPlayerCount());

        // Proximity Aura sharing: p2 (near p1) receives Determination armour bonus; p3 (far) does NOT!
        var sharedForP2 = server.collectSharedPartyAuraModifiers("p2");
        var sharedForP3 = server.collectSharedPartyAuraModifiers("p3");
        assertFalse(sharedForP2.isEmpty());
        assertTrue(sharedForP3.isEmpty());
        float armourBoostForP2 = modifierEngine.evaluate(StatType.ARMOUR, 0f, sharedForP2, null);
        assertTrue(armourBoostForP2 >= 250f, "Expected Determination armour aura shared to nearby ally");

        // Loot Allocation Mode: PERMANENT_ALLOCATION blocks p2 from taking p1's drop, allows p1 once (no duping!)
        server.setLootAllocationMode(LootAllocationMode.PERMANENT_ALLOCATION);
        Item dropItem = craftingService.createFromBase("astral_plate", ItemRarity.RARE, 65);
        var drop = server.spawnAuthoritativeDrop(dropItem, 120f, 100f, "p1", 1000L);
        assertTrue(server.attemptPickup("p2", drop.dropId(), 2000L).isEmpty());
        assertTrue(server.attemptPickup("p1", drop.dropId(), 2000L).isPresent());
        // Second pickup attempt rejected (already claimed -> zero duplication!)
        assertTrue(server.attemptPickup("p1", drop.dropId(), 2500L).isEmpty());

        // SHORT_ALLOCATION allows ally pickup after timer expires
        server.setLootAllocationMode(LootAllocationMode.SHORT_ALLOCATION);
        Item stone = lootService.createCorruptionStone();
        var shortDrop = server.spawnAuthoritativeDrop(stone, 120f, 100f, "p1", 1000L);
        assertTrue(server.attemptPickup("p2", shortDrop.dropId(), 5000L).isEmpty());
        assertTrue(server.attemptPickup("p2", shortDrop.dropId(), 10_000L).isPresent());

        // Disconnect persists character atomically & reconnect restores slot cleanly
        assertTrue(server.disconnectPlayer("p2", tempDir, Set.of("twilight_strand", "the_coast")));
        assertEquals(3, server.getConnectedPlayerCount());
        assertTrue(characterSaveService.loadCharacterFromDir(tempDir, "char_p2").isPresent());
        assertTrue(server.joinOrReconnect("p2", "char_p2", "AllyTwo", CharacterClass.MARAUDER, p2));
        assertEquals(4, server.getConnectedPlayerCount());
    }

    @Test
    void atomicPlayerTradePreventsDuplicationAndTcpLanHostExchangesCompactSnapshots() throws Exception {
        GameSessionServer server = new GameSessionServer(
                SessionMode.LAN_HOST, "Trade & TCP Test", balance,
                progressionService, skillAndAuraRegistry, characterSaveService);

        Player p1 = new Player(balance, lootService.createStarterClub(), 100f, 200f);
        Player p2 = new Player(balance, lootService.createStarterClub(), 140f, 200f);
        Item uniqueRing = craftingService.createUnique("bloodthorn_band");
        Item corruptStone = lootService.createCorruptionStone();
        assertTrue(p1.getInventoryGrid().autoAdd(uniqueRing));
        assertTrue(p2.getInventoryGrid().autoAdd(corruptStone));

        assertTrue(server.joinOrReconnect("p1", "c1", "ExileA", CharacterClass.MARAUDER, p1));
        assertTrue(server.joinOrReconnect("p2", "c2", "ExileB", CharacterClass.MARAUDER, p2));

        // Execute atomic swap: ExileA trades Bloodthorn Band <-> ExileB trades Corruption Stone
        var trade = server.executeAtomicTrade("p1", List.of(uniqueRing), "p2", List.of(corruptStone));
        assertTrue(trade.success(), trade.message());
        assertFalse(p1.getInventoryGrid().contains(uniqueRing));
        assertTrue(p1.getInventoryGrid().contains(corruptStone));
        assertTrue(p2.getInventoryGrid().contains(uniqueRing));
        assertFalse(p2.getInventoryGrid().contains(corruptStone));

        // LAN Discovery Beacon round-trip
        String beaconStr = server.formatLanDiscoveryAnnouncement(27015);
        var parsed = GameSessionServer.parseLanDiscoveryAnnouncement(beaconStr, "192.168.1.42");
        assertTrue(parsed.isPresent());
        assertEquals("Trade & TCP Test", parsed.get().sessionName());
        assertEquals(2, parsed.get().players());
        assertEquals(4, parsed.get().maxPlayers());

        // Real localhost TCP LAN Host Server handshake, chat, room info & Direct-IP discovery probe!
        try (LanHostServer host = new LanHostServer(server, 0);
             com.jpoe.network.LanDiscoveryClient client = new com.jpoe.network.LanDiscoveryClient(0)) {
            int port = host.getPort();
            String pong = LanHostServer.sendSingleCommand("127.0.0.1", port, "PING", 2000);
            assertNotNull(pong);
            assertTrue(pong.startsWith("PONG|JPOE_LAN_V1|"));

            String info = LanHostServer.sendSingleCommand("127.0.0.1", port, "INFO", 2000);
            assertNotNull(info);
            assertTrue(info.startsWith("INFO|Trade & TCP Test|twilight_strand|2|4|"));

            assertEquals("OK", LanHostServer.sendSingleCommand("127.0.0.1", port, "CHAT|ExileA|Bora farmar Hillock!", 2000));
            String chatLog = LanHostServer.sendSingleCommand("127.0.0.1", port, "CHATLOG", 2000);
            assertNotNull(chatLog);
            assertTrue(chatLog.contains("ExileA: Bora farmar Hillock!"));

            var probed = client.probeDirectIp("127.0.0.1", port, 2000);
            assertTrue(probed.isPresent());
            assertEquals("Trade & TCP Test", probed.get().beacon().sessionName());
            assertEquals(1, client.getActiveRooms().size());

            String snap = LanHostServer.sendSingleCommand("127.0.0.1", port, "SNAPSHOT", 2000);
            assertNotNull(snap);
            assertTrue(snap.startsWith("SNAPSHOTS|twilight_strand|2|"));
            assertTrue(snap.contains("ExileA"));
            assertTrue(snap.contains("ExileB"));
        }
    }
}
