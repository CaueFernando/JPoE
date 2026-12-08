package com.jpoe;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.DamageResult;
import com.jpoe.domain.HotbarSlot;
import com.jpoe.domain.InventoryGrid;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemRarity;
import com.jpoe.domain.SkillSheetStats;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SupportGemType;
import com.jpoe.game.entity.Player;
import com.jpoe.service.CombatService;
import com.jpoe.service.LootService;
import com.jpoe.service.PassiveTreeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class)
class JpoeServicesTest {

    @Autowired
    private GameBalanceProperties balance;

    @Autowired
    private CombatService combatService;

    @Autowired
    private LootService lootService;

    @Autowired
    private PassiveTreeService passiveTreeService;

    @Test
    void springBootContextLoadsBalanceAndServices() {
        assertEquals("JPoE — The Twilight Strand", balance.getWindow().getTitle());
        assertTrue(balance.getEnemies().getHillock().getMaxLife() > 300f);

        Item starterClub = lootService.createStarterClub();
        Player player = new Player(balance, starterClub, 100f, 100f);

        // Starter Driftwood Club has Heavy Strike pre-socketed in R-R socket 0; Cleave is NOT unlocked yet
        assertTrue(player.isSkillUnlocked(SkillType.HEAVY_STRIKE));
        assertFalse(player.isSkillUnlocked(SkillType.CLEAVE));

        // Authentic PoE: picking up Cleave places it in the inventory grid (still locked until socketed!)
        Item cleaveGem = lootService.createSkillGem(SkillType.CLEAVE);
        player.pickupItem(cleaveGem);
        assertFalse(player.isSkillUnlocked(SkillType.CLEAVE));

        // Quick-socketing Cleave into Driftwood Club's free Red socket unlocks it & allows binding to RMB/Q/W/E/R!
        assertNotNull(player.quickSocketGemFromGrid(cleaveGem));
        assertTrue(player.isSkillUnlocked(SkillType.CLEAVE));
        player.bindSkill(HotbarSlot.RMB, SkillType.CLEAVE);
        assertEquals(SkillType.CLEAVE, player.getBoundSkill(HotbarSlot.RMB));

        // Linked Support Gem test: swap Heavy Strike out for Added Fire Damage Support linked to Cleave!
        SkillSheetStats unlinkedStats = combatService.computeSkillStats(player, SkillType.CLEAVE);
        assertEquals(0f, unlinkedStats.fireMax(), 0.01f);

        Item addedFire = lootService.createSupportGem(SupportGemType.ADDED_FIRE_DAMAGE);
        starterClub.socketGemAt(0, addedFire);
        SkillSheetStats supportedStats = combatService.computeSkillStats(player, SkillType.CLEAVE);
        assertTrue(supportedStats.fireMax() > 1f);
        assertTrue(supportedStats.estimatedDps() > unlinkedStats.estimatedDps());
        assertEquals(1, supportedStats.linkedSupports().size());

        // Unsocketing Cleave disables it again!
        starterClub.unsocketGemAt(1);
        assertFalse(player.isSkillUnlocked(SkillType.CLEAVE));

        DamageResult hit = combatService.calculatePlayerDamage(player, SkillType.BASIC_ATTACK);
        assertTrue(hit.amount() >= 1f);

        // Test new R-G-B Starter Tunic + Green Dash + Blue Elemental Spells (Firebolt, Frostbolt, Chain Lightning)
        Item tunic = lootService.createStarterTunic();
        player.setEquippedArmor(tunic);
        Item dashGem = lootService.createSkillGem(SkillType.DASH);
        Item fireboltGem = lootService.createSkillGem(SkillType.FIREBOLT);
        assertTrue(tunic.canSocketGemAt(1, dashGem));     // Green socket
        assertTrue(tunic.canSocketGemAt(2, fireboltGem)); // Blue socket
        tunic.socketGemAt(1, dashGem);
        tunic.socketGemAt(2, fireboltGem);
        assertTrue(player.isSkillUnlocked(SkillType.DASH));
        assertTrue(player.isSkillUnlocked(SkillType.FIREBOLT));

        SkillSheetStats fireStats = combatService.computeSkillStats(player, SkillType.FIREBOLT);
        assertTrue(fireStats.fireMax() > 20f);
        assertEquals(0f, fireStats.physMax(), 0.01f);

        tunic.socketGemAt(2, lootService.createSkillGem(SkillType.FROSTBOLT));
        assertTrue(combatService.computeSkillStats(player, SkillType.FROSTBOLT).coldMax() > 15f);

        tunic.socketGemAt(2, lootService.createSkillGem(SkillType.CHAIN_LIGHTNING));
        assertTrue(combatService.computeSkillStats(player, SkillType.CHAIN_LIGHTNING).lightningMax() > 25f);

        List<Item> bossDrops = lootService.rollHillockLootExplosion();
        assertTrue(bossDrops.size() >= 5);
    }

    @Test
    void passiveSkillTreeConnectivityAndKeystonesWork() {
        Player player = new Player(balance, lootService.createStarterClub(), 0f, 0f);
        assertEquals(1, player.getUnspentPassivePoints());

        // Cannot skip directly to a Keystone without connecting path
        assertFalse(player.allocatePassive("keystone_rt", passiveTreeService));
        assertFalse(player.allocatePassive("keystone_bm", passiveTreeService));

        // Allocate path to Resolute Technique (5 nodes)
        for (int i = 0; i < 4; i++) player.grantBonusPassivePoint();
        assertTrue(player.allocatePassive("brut_1", passiveTreeService));
        assertTrue(player.allocatePassive("brut_2", passiveTreeService));
        assertTrue(player.allocatePassive("brut_notable", passiveTreeService));
        assertTrue(player.allocatePassive("brut_4", passiveTreeService));
        assertTrue(player.allocatePassive("keystone_rt", passiveTreeService));

        assertTrue(player.getPassives().resoluteTechnique());
        assertEquals(0f, player.getTotalCritChance(), 0.0001f);
        for (int i = 0; i < 20; i++) {
            assertFalse(combatService.calculatePlayerDamage(player, SkillType.HEAVY_STRIKE).critical());
        }

        // Respec refunds all 5 spent points and lets us path into Blood Magic!
        assertTrue(player.respecAllPassives(passiveTreeService));
        assertEquals(5, player.getUnspentPassivePoints());
        assertFalse(player.getPassives().resoluteTechnique());

        float baseLife = player.getMaxLife();
        assertTrue(player.allocatePassive("life_1", passiveTreeService));
        assertTrue(player.allocatePassive("life_2", passiveTreeService));
        assertTrue(player.allocatePassive("life_notable", passiveTreeService));
        assertTrue(player.allocatePassive("life_4", passiveTreeService));
        assertTrue(player.allocatePassive("keystone_bm", passiveTreeService));

        assertTrue(player.getPassives().bloodMagic());
        assertEquals(0f, player.getMaxMana(), 0.0001f);
        assertTrue(player.getMaxLife() > baseLife * 1.6f);
    }

    @Test
    void matrixInventoryGridAndCurrencyCraftingWork() {
        InventoryGrid grid = new InventoryGrid(10, 5);
        Item armor = lootService.rollArmor(ItemRarity.NORMAL); // 2x3
        Item ring = lootService.rollRing(ItemRarity.MAGIC);    // 1x1
        Item club = lootService.createStarterClub();           // 1x3

        assertTrue(grid.autoAdd(armor));
        assertTrue(grid.autoAdd(ring));
        // Armor occupies cols 0..1, rows 0..2
        assertNotNull(grid.getAt(0, 0));
        assertEquals(armor, grid.getAt(1, 2).item());
        assertFalse(grid.canPlaceEmpty(1, 2, 1, 3));

        // PoE 1-item swap: placing club over armor swaps armor onto cursor!
        Item swapped = grid.placeOrSwap(club, 0, 0);
        assertEquals(armor, swapped);
        assertEquals(club, grid.getAt(0, 2).item());

        // Currency crafting: Orb of Alchemy turns Normal armor into Rare armor!
        Item alchemy = lootService.createCurrency("Orb of Alchemy", "Upgrades Normal to Rare");
        Item rareArmor = lootService.applyCurrencyOrb(alchemy, armor).orElseThrow();
        assertEquals(ItemRarity.RARE, rareArmor.getRarity());
        assertEquals(2, rareArmor.getGridWidth());
        assertEquals(3, rareArmor.getGridHeight());
    }
}
