package com.jpoe;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.AreaDefinition;
import com.jpoe.domain.CharacterClass;
import com.jpoe.domain.EquipmentSlot;
import com.jpoe.domain.HotbarSlot;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemRarity;
import com.jpoe.domain.MonsterRarity;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SupportGemType;
import com.jpoe.game.entity.Enemy;
import com.jpoe.game.entity.EnemyType;
import com.jpoe.game.entity.Player;
import com.jpoe.service.CharacterSaveService;
import com.jpoe.service.CraftingService;
import com.jpoe.service.LootService;
import com.jpoe.service.PassiveTreeService;
import com.jpoe.service.ProgressionService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import java.nio.file.Path;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class)
class PersistenceAndProgressionTest {

    @Autowired
    private GameBalanceProperties balance;

    @Autowired
    private PassiveTreeService passiveTreeService;

    @Autowired
    private CraftingService craftingService;

    @Autowired
    private LootService lootService;

    @Autowired
    private CharacterSaveService saveService;

    @Autowired
    private ProgressionService progressionService;

    @Test
    void atomicCharacterSaveAndLoadPreservesFullBuildItemsSocketsPassivesAndAuras(@TempDir Path tempDir) throws Exception {
        Random rng = new Random(99L);
        Item club = lootService.createStarterClub();
        Player player = new Player(balance, club, 0f, 0f);
        player.setLevel(65);
        player.setXp(420);
        player.setUnspentPassivePoints(6);
        assertTrue(player.allocatePassive("brut_1", passiveTreeService));
        assertTrue(player.allocatePassive("brut_2", passiveTreeService));
        assertTrue(player.allocatePassive("brut_notable", passiveTreeService));

        // Equip an ilvl 80 Rare Astral Plate with a Corruption Stone implicit + Celestial Ring!
        Item astral = craftingService.createFromBase("astral_plate", ItemRarity.RARE, 80, rng);
        craftingService.applyCorruptionStone(astral, rng);
        assertNotNull(astral.getCorruptionImplicit());
        player.getEquipment().setRaw(EquipmentSlot.BODY_ARMOUR, astral);

        Item celestial = craftingService.createFromBase("celestial_ring", ItemRarity.RARE, 80, rng);
        player.getEquipment().setRaw(EquipmentSlot.RING_RIGHT, celestial);

        // Socket a Support Gem into starter club & bind Cleave
        club.socketGemAt(1, lootService.createSupportGem(SupportGemType.ADDED_FIRE_DAMAGE));
        player.bindSkill(HotbarSlot.Q, SkillType.LEAP_SLAM);

        // Activate flat-mana-reservation Aura (Determination = 100 flat mana; Lv65 has >500 mana!)
        assertTrue(player.activateAura("determination"));
        assertEquals(100f, player.getReservedMana(), 0.01f);

        // Place a Corruption Stone in inventory at (4, 2)
        Item stone = lootService.createCorruptionStone();
        assertTrue(player.getInventoryGrid().canPlaceEmpty(4, 2, stone.getGridWidth(), stone.getGridHeight()));
        player.getInventoryGrid().placeAt(stone, 4, 2);

        // Save atomically & reload
        saveService.saveCharacterToDir(tempDir, "karui_hero_1", "Korgoth", CharacterClass.PEDREIRO,
                "caverns_of_wrath", Set.of("twilight_strand", "the_coast", "caverns_of_wrath"), player);

        var summaries = saveService.listSavedCharacters(tempDir);
        assertEquals(1, summaries.size());
        assertEquals("Korgoth", summaries.get(0).name());
        assertEquals(65, summaries.get(0).level());

        var loadedOpt = saveService.loadCharacterFromDir(tempDir, "karui_hero_1");
        assertTrue(loadedOpt.isPresent());
        var loaded = loadedOpt.get();
        Player restored = loaded.player();

        assertEquals(65, restored.getLevel());
        assertEquals(420, restored.getXp());
        assertEquals(3, restored.getUnspentPassivePoints());
        assertTrue(restored.hasPassive("brut_notable"));
        assertEquals(SkillType.LEAP_SLAM, restored.getBoundSkill(HotbarSlot.Q));
        assertTrue(restored.isAuraActive("determination"));
        assertEquals(100f, restored.getReservedMana(), 0.01f);
        assertTrue(loaded.unlockedAreas().contains("caverns_of_wrath"));

        // Verify Astral Plate amplification implicit, Corruption Implicit, and original base rolls survived untouched!
        Item restoredAstral = restored.getEquipped(EquipmentSlot.BODY_ARMOUR);
        assertNotNull(restoredAstral);
        assertEquals(80, restoredAstral.getItemLevel());
        assertTrue(restoredAstral.hasAmplificationImplicit());
        assertNotNull(restoredAstral.getCorruptionImplicit());
        assertEquals(astral.getCorruptionImplicit().affixId(), restoredAstral.getCorruptionImplicit().affixId());
        assertEquals(astral.getExplicitModifiers().size(), restoredAstral.getExplicitModifiers().size());
        assertEquals(astral.getExplicitModifiers().get(0).baseValue(),
                restoredAstral.getExplicitModifiers().get(0).baseValue(), 0.001f);

        // Verify socketed gems & matrix inventory position survived!
        assertTrue(restored.isSkillUnlocked(SkillType.HEAVY_STRIKE));
        assertNotNull(restored.getInventoryGrid().getAt(4, 2));
        assertEquals("Corruption Stone", restored.getInventoryGrid().getAt(4, 2).item().getName());

        // Anti-duplication guard rejects duplicate item UUIDs!
        restored.getEquipment().setRaw(EquipmentSlot.RING_LEFT, restored.getEquipped(EquipmentSlot.RING_RIGHT));
        assertThrows(IllegalStateException.class, () -> saveService.validateNoDuplicateItems(restored));
    }

    @Test
    void areaProgressionMonsterRaritiesAndLanPartyScalingWork() {
        AreaDefinition strand = progressionService.getArea("twilight_strand");
        AreaDefinition endgame = progressionService.getArea("cathedral_sanctum");
        assertNotNull(strand);
        assertNotNull(endgame);
        assertEquals(4, balance.getNetwork().getMaxPlayers());

        Random rng = new Random(77L);
        Enemy normalSolo = new Enemy(EnemyType.HUNGRY_CORPSE, 0, 0, balance);
        progressionService.scaleEnemy(normalSolo, MonsterRarity.NORMAL, strand, 1, rng);

        Enemy rareSolo = new Enemy(EnemyType.HUNGRY_CORPSE, 0, 0, balance);
        progressionService.scaleEnemy(rareSolo, MonsterRarity.RARE, strand, 1, rng);
        assertEquals(MonsterRarity.RARE, rareSolo.getRarity());
        assertEquals(3, rareSolo.getMonsterModNames().size());
        assertTrue(rareSolo.getMaxLife() > normalSolo.getMaxLife() * 2.5f);
        assertTrue(rareSolo.getXpReward() > normalSolo.getXpReward() * 3);

        // 4-player LAN party scales enemy difficulty significantly over 1-player solo!
        Enemy rareParty4 = new Enemy(EnemyType.HUNGRY_CORPSE, 0, 0, balance);
        progressionService.scaleEnemy(rareParty4, MonsterRarity.RARE, strand, 4, new Random(77L));
        assertTrue(rareParty4.getMaxLife() > rareSolo.getMaxLife() * 2.5f);

        // Endgame area drops ilvl >= 64 gear (unlocking 4/4 affix capacity bracket!)
        List<Item> endgameDrops = progressionService.rollAreaLoot(endgame, MonsterRarity.UNIQUE_BOSS, 4, rng);
        assertTrue(endgameDrops.size() >= 6);
        boolean foundHighIlvlGear = endgameDrops.stream().anyMatch(i -> i.isEquippable() && i.getItemLevel() >= 64);
        assertTrue(foundHighIlvlGear, "Expected ilvl >= 64 equippable loot from Cathedral Sanctum boss");
    }
}
