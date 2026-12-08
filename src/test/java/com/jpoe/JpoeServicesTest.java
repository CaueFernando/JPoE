package com.jpoe;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.DamageResult;
import com.jpoe.domain.InventoryGrid;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemRarity;
import com.jpoe.domain.SkillType;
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

        assertTrue(player.isSkillUnlocked(SkillType.HEAVY_STRIKE));
        assertFalse(player.isSkillUnlocked(SkillType.CLEAVE));

        Item cleaveGem = lootService.createSkillGem(SkillType.CLEAVE);
        player.pickupItem(cleaveGem);
        assertTrue(player.isSkillUnlocked(SkillType.CLEAVE));

        DamageResult hit = combatService.calculatePlayerDamage(player, SkillType.CLEAVE);
        assertTrue(hit.amount() >= 1f);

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
