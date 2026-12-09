package com.jpoe.network;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.AreaDefinition;
import com.jpoe.domain.CharacterClass;
import com.jpoe.domain.Item;
import com.jpoe.engine.modifier.Modifier;
import com.jpoe.game.entity.Player;
import com.jpoe.service.CharacterSaveService;
import com.jpoe.service.ProgressionService;
import com.jpoe.service.SkillAndAuraRegistry;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Shared authoritative server core used by BOTH Offline Single-Player (embedded locally)
 * and Cooperative LAN Multiplayer (run by the Host player, up to configurable max-players).
 *
 * Guarantees:
 * - Zero online authentication or cloud dependencies.
 * - Authoritative player roster, area state, proximity Aura sharing, loot allocation,
 *   atomic player-to-player item trading, and disconnect/reconnect character persistence.
 */
@Slf4j
public class GameSessionServer {

    public static final float BASE_AURA_SHARE_RADIUS = 260f;
    public static final long SHORT_ALLOCATION_MILLIS = 8_000L;

    public record ConnectedMember(
            String playerId,
            String characterId,
            String characterName,
            CharacterClass characterClass,
            Player player,
            boolean connected
    ) {}

    public record WorldDrop(
            String dropId,
            Item item,
            float x,
            float y,
            String allocatedOwnerId,
            long createdAtMillis,
            boolean claimed
    ) {}

    public record TradeResult(boolean success, String message) {}

    private final GameBalanceProperties balance;
    private final ProgressionService progressionService;
    private final SkillAndAuraRegistry skillAndAuraRegistry;
    private final CharacterSaveService characterSaveService;

    @Getter
    private final SessionMode mode;
    @Getter
    private final String sessionName;
    @Getter
    private final int maxPlayers;
    @Getter
    private LootAllocationMode lootAllocationMode = LootAllocationMode.SHORT_ALLOCATION;
    @Getter
    private String currentAreaId = "twilight_strand";

    private final Map<String, ConnectedMember> members = new LinkedHashMap<>();
    private final Map<String, WorldDrop> worldDrops = new LinkedHashMap<>();

    public GameSessionServer(SessionMode mode, String sessionName,
                             GameBalanceProperties balance,
                             ProgressionService progressionService,
                             SkillAndAuraRegistry skillAndAuraRegistry,
                             CharacterSaveService characterSaveService) {
        this.mode = mode != null ? mode : SessionMode.SINGLE_PLAYER;
        this.sessionName = (sessionName == null || sessionName.isBlank()) ? "JPoE Session" : sessionName;
        this.balance = balance;
        this.progressionService = progressionService;
        this.skillAndAuraRegistry = skillAndAuraRegistry;
        this.characterSaveService = characterSaveService;
        this.maxPlayers = (this.mode == SessionMode.SINGLE_PLAYER)
                ? 1
                : Math.max(1, balance.getNetwork().getMaxPlayers());
    }

    public synchronized void setLootAllocationMode(LootAllocationMode mode) {
        if (mode != null) this.lootAllocationMode = mode;
    }

    public synchronized void setCurrentAreaId(String areaId) {
        if (areaId != null && progressionService.getArea(areaId) != null) {
            this.currentAreaId = areaId;
        }
    }

    public synchronized AreaDefinition getCurrentArea() {
        return progressionService.getArea(currentAreaId);
    }

    public synchronized int getConnectedPlayerCount() {
        int count = 0;
        for (ConnectedMember m : members.values()) {
            if (m.connected()) count++;
        }
        return count;
    }

    /** Joins or reconnects a player into the authoritative session while enforcing maxPlayers. */
    public synchronized boolean joinOrReconnect(String playerId, String characterId, String characterName,
                                                CharacterClass charClass, Player player) {
        if (playerId == null || player == null) return false;
        ConnectedMember existing = members.get(playerId);
        if (existing != null) {
            members.put(playerId, new ConnectedMember(playerId, characterId, characterName,
                    charClass != null ? charClass : CharacterClass.MARAUDER, player, true));
            return true;
        }
        if (getConnectedPlayerCount() >= maxPlayers) {
            return false;
        }
        members.put(playerId, new ConnectedMember(playerId, characterId, characterName,
                charClass != null ? charClass : CharacterClass.MARAUDER, player, true));
        return true;
    }

    /** Disconnects a player and atomically persists their character to disk to prevent data loss or duping. */
    public synchronized boolean disconnectPlayer(String playerId, Path saveDir, Set<String> unlockedAreas) {
        ConnectedMember m = members.get(playerId);
        if (m == null) return false;
        if (characterSaveService != null && saveDir != null && m.characterId() != null) {
            try {
                characterSaveService.saveCharacterToDir(saveDir, m.characterId(), m.characterName(),
                        m.characterClass(), currentAreaId, unlockedAreas, m.player());
            } catch (IOException e) {
                log.warn("Failed saving disconnected player {}: {}", playerId, e.getMessage());
            }
        }
        members.put(playerId, new ConnectedMember(m.playerId(), m.characterId(), m.characterName(),
                m.characterClass(), m.player(), false));
        return true;
    }

    public synchronized Collection<ConnectedMember> getMembers() {
        return Collections.unmodifiableCollection(new ArrayList<>(members.values()));
    }

    /** Returns compact graphics-free state snapshots for all players in the session. */
    public synchronized List<PlayerSnapshot> buildSnapshots() {
        List<PlayerSnapshot> snaps = new ArrayList<>(members.size());
        for (ConnectedMember m : members.values()) {
            Player p = m.player();
            snaps.add(new PlayerSnapshot(
                    m.playerId(), m.characterName(), p.getLevel(),
                    p.getX(), p.getY(), p.getFacingX(), p.getFacingY(),
                    p.getLife(), p.getMaxLife(),
                    p.getMana(), p.getMaxMana(), p.getReservedMana(),
                    p.getEnergyShield(), p.getMaxEnergyShield(),
                    p.getLastSkillUsed() != null ? p.getLastSkillUsed().name() : "BASIC_ATTACK",
                    new ArrayList<>(p.getActiveAuraIds()),
                    m.connected()
            ));
        }
        return snaps;
    }

    /**
     * Collects all proximity Aura modifiers shared by nearby connected party members onto {@code targetPlayerId},
     * scaled by each caster's {@code AURA_EFFECT} and radius-checked using each caster's {@code AURA_AREA}!
     */
    public synchronized List<Modifier> collectSharedPartyAuraModifiers(String targetPlayerId) {
        ConnectedMember target = members.get(targetPlayerId);
        if (target == null || !target.connected()) return List.of();
        Player tp = target.player();
        List<Modifier> shared = new ArrayList<>();

        for (ConnectedMember ally : members.values()) {
            if (!ally.connected() || ally.playerId().equals(targetPlayerId)) continue;
            Player ap = ally.player();
            if (ap.getActiveAuraIds().isEmpty()) continue;

            float dx = tp.getX() - ap.getX();
            float dy = tp.getY() - ap.getY();
            float distSq = dx * dx + dy * dy;
            var bundles = skillAndAuraRegistry.buildShareableAuraBundles(
                    ally.playerId(), ap.getActiveAuraIds(), ap.getAuraEffectMultiplier(), ap.getAuraAreaMultiplier());
            for (var bundle : bundles) {
                float r = Math.max(bundle.effectiveRadius(), BASE_AURA_SHARE_RADIUS * ap.getAuraAreaMultiplier());
                if (distSq <= r * r) {
                    shared.addAll(bundle.modifiers());
                }
            }
        }
        return shared;
    }

    /** Registers a server-authoritative ground drop with optional player allocation. */
    public synchronized WorldDrop spawnAuthoritativeDrop(Item item, float x, float y, String allocatedOwnerId, long nowMillis) {
        String dropId = "drop_" + UUID.randomUUID().toString().substring(0, 8);
        WorldDrop drop = new WorldDrop(dropId, item, x, y, allocatedOwnerId, nowMillis, false);
        worldDrops.put(dropId, drop);
        return drop;
    }

    /**
     * Authoritative loot pickup check enforcing {@link LootAllocationMode} and preventing item duplication!
     */
    public synchronized Optional<Item> attemptPickup(String playerId, String dropId, long nowMillis) {
        ConnectedMember member = members.get(playerId);
        WorldDrop drop = worldDrops.get(dropId);
        if (member == null || !member.connected() || drop == null || drop.claimed()) {
            return Optional.empty();
        }
        boolean allowed = switch (lootAllocationMode) {
            case FREE_FOR_ALL -> true;
            case PERMANENT_ALLOCATION -> drop.allocatedOwnerId() == null || drop.allocatedOwnerId().equals(playerId);
            case SHORT_ALLOCATION -> drop.allocatedOwnerId() == null
                    || drop.allocatedOwnerId().equals(playerId)
                    || (nowMillis - drop.createdAtMillis()) >= SHORT_ALLOCATION_MILLIS;
        };
        if (!allowed) return Optional.empty();
        if (!member.player().getInventoryGrid().autoAdd(drop.item())) {
            return Optional.empty();
        }
        worldDrops.put(dropId, new WorldDrop(drop.dropId(), drop.item(), drop.x(), drop.y(),
                drop.allocatedOwnerId(), drop.createdAtMillis(), true));
        return Optional.of(drop.item());
    }

    /**
     * Atomic player-to-player equipment/item exchange with strict anti-duplication & rollback safety.
     */
    public synchronized TradeResult executeAtomicTrade(String playerAId, List<Item> offerFromA,
                                                       String playerBId, List<Item> offerFromB) {
        ConnectedMember memA = members.get(playerAId);
        ConnectedMember memB = members.get(playerBId);
        if (memA == null || memB == null || !memA.connected() || !memB.connected()) {
            return new TradeResult(false, "Both players must be connected to trade");
        }
        List<Item> aList = offerFromA != null ? offerFromA : List.of();
        List<Item> bList = offerFromB != null ? offerFromB : List.of();
        var gridA = memA.player().getInventoryGrid();
        var gridB = memB.player().getInventoryGrid();

        // 1. Validate both players actually own every offered item in their inventory grid
        for (Item it : aList) {
            if (!gridA.contains(it)) return new TradeResult(false, "Player A does not own offered item: " + it.getName());
        }
        for (Item it : bList) {
            if (!gridB.contains(it)) return new TradeResult(false, "Player B does not own offered item: " + it.getName());
        }

        // 2. Capture exact original placements for clean atomic rollback if space is insufficient
        List<com.jpoe.domain.InventoryGrid.PlacedItem> removedA = new ArrayList<>();
        List<com.jpoe.domain.InventoryGrid.PlacedItem> removedB = new ArrayList<>();
        for (Item it : aList) {
            for (var pi : gridA.getItems()) {
                if (pi.item() == it) { removedA.add(pi); break; }
            }
        }
        for (Item it : bList) {
            for (var pi : gridB.getItems()) {
                if (pi.item() == it) { removedB.add(pi); break; }
            }
        }

        // Remove offered items temporarily
        for (var pi : removedA) gridA.removePlaced(pi);
        for (var pi : removedB) gridB.removePlaced(pi);

        // Attempt to place received items into each player's grid
        List<Item> placedIntoA = new ArrayList<>();
        List<Item> placedIntoB = new ArrayList<>();
        boolean ok = true;
        for (Item it : bList) {
            if (gridA.autoAdd(it)) {
                placedIntoA.add(it);
            } else {
                ok = false;
                break;
            }
        }
        if (ok) {
            for (Item it : aList) {
                if (gridB.autoAdd(it)) {
                    placedIntoB.add(it);
                } else {
                    ok = false;
                    break;
                }
            }
        }

        if (!ok) {
            // Atomic rollback — restore exact original positions with zero item loss or duplication!
            for (Item it : placedIntoA) gridA.remove(it);
            for (Item it : placedIntoB) gridB.remove(it);
            for (var pi : removedA) gridA.placeAt(pi.item(), pi.col(), pi.row());
            for (var pi : removedB) gridB.placeAt(pi.item(), pi.col(), pi.row());
            return new TradeResult(false, "Insufficient inventory space — trade rolled back atomically");
        }

        return new TradeResult(true, "Trade completed atomically");
    }

    /** Formats a lightweight UDP LAN discovery beacon packet (zero graphics!). */
    public synchronized String formatLanDiscoveryAnnouncement(int tcpPort) {
        return String.join("|",
                "JPOE_LAN_V1",
                sessionName.replace("|", "_"),
                currentAreaId,
                String.valueOf(getConnectedPlayerCount()),
                String.valueOf(maxPlayers),
                lootAllocationMode.name(),
                String.valueOf(tcpPort)
        );
    }

    public record LanBeacon(String sessionName, String areaId, int players, int maxPlayers,
                            LootAllocationMode lootMode, int tcpPort, String hostAddress) {}

    public static Optional<LanBeacon> parseLanDiscoveryAnnouncement(String packet, String hostAddress) {
        if (packet == null || !packet.startsWith("JPOE_LAN_V1|")) return Optional.empty();
        String[] parts = packet.trim().split("\\|");
        if (parts.length < 7) return Optional.empty();
        try {
            return Optional.of(new LanBeacon(
                    parts[1],
                    parts[2],
                    Integer.parseInt(parts[3]),
                    Integer.parseInt(parts[4]),
                    LootAllocationMode.valueOf(parts[5]),
                    Integer.parseInt(parts[6]),
                    hostAddress
            ));
        } catch (Exception e) {
            return Optional.empty();
        }
    }
}
