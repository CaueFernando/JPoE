package com.jpoe;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.AffixCategory;
import com.jpoe.domain.AffixDefinition;
import com.jpoe.domain.EquipmentLoadout;
import com.jpoe.domain.EquipmentSlot;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemCategory;
import com.jpoe.domain.ItemModifierEvaluator;
import com.jpoe.domain.ItemRarity;
import com.jpoe.domain.RolledModifier;
import com.jpoe.domain.SkillType;
import com.jpoe.engine.modifier.ModifierCondition;
import com.jpoe.engine.modifier.ModifierEngine;
import com.jpoe.engine.modifier.ModifierOp;
import com.jpoe.engine.modifier.StatType;
import com.jpoe.game.entity.Player;
import com.jpoe.service.CombatService;
import com.jpoe.service.CraftingService;
import com.jpoe.service.ItemDataRegistry;
import com.jpoe.service.LootService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class)
class EquipmentAndCraftingTest {

    @Autowired
    private ItemDataRegistry registry;

    @Autowired
    private CraftingService craftingService;

    @Autowired
    private LootService lootService;

    @Autowired
    private GameBalanceProperties balance;

    @Autowired
    private ModifierEngine modifierEngine;

    @Autowired
    private CombatService combatService;

    @Test
    void allEquipmentCategoriesAndLoadoutCombinationsValidateProperly() {
        // Verify all 18 ItemCategory entries have bases in data/item_bases.yml
        for (ItemCategory cat : ItemCategory.values()) {
            assertFalse(registry.getBasesByCategory(cat).isEmpty(), "Missing YAML base for category: " + cat);
        }

        Player player = new Player(balance, null, 0f, 0f);
        player.setLevel(65);
        // Ensure high enough attributes for testing
        Item sword1 = craftingService.createFromBase("rusted_sword", ItemRarity.NORMAL, 10);
        Item axe1 = craftingService.createFromBase("rusted_hatchet", ItemRarity.NORMAL, 10);
        Item wand = craftingService.createFromBase("driftwood_wand", ItemRarity.NORMAL, 10);
        Item shield = craftingService.createFromBase("splintered_tower_shield", ItemRarity.NORMAL, 10);
        Item twoHandSword = craftingService.createFromBase("exquisite_blade", ItemRarity.NORMAL, 60);
        twoHandSword.setReqStr(10);
        twoHandSword.setReqDex(10);

        // 1. Single 1H weapon
        assertTrue(player.equipItem(EquipmentSlot.MAIN_HAND, sword1).success());
        assertFalse(player.getEquipment().isDualWielding());

        // 2. Dual Wield (1H Sword + 1H Axe) -> grants Dual Wield speed & block bonus
        float asBefore = player.getTotalAttackSpeedMultiplier();
        assertTrue(player.equipItem(EquipmentSlot.OFF_HAND, axe1).success());
        assertTrue(player.getEquipment().isDualWielding());
        assertTrue(player.getTotalAttackSpeedMultiplier() > asBefore);
        assertEquals(15f, player.getBlockChance(), 0.01f);

        // 3. Incompatible dual wield (Sword + Wand) fails cleanly
        assertFalse(player.equipItem(EquipmentSlot.OFF_HAND, wand).success());

        // 4. 1H + Shield works and sets holdingShield
        assertTrue(player.equipItem(EquipmentSlot.OFF_HAND, shield).success());
        assertTrue(player.getEquipment().isHoldingShield());
        assertFalse(player.getEquipment().isDualWielding());
        assertTrue(player.getBlockChance() >= 24f);

        // 5. 2H weapon occupies both hands, returning previous Main + Off-Hand
        EquipmentLoadout.EquipResult twoHandRes = player.equipItem(EquipmentSlot.MAIN_HAND, twoHandSword);
        assertTrue(twoHandRes.success());
        assertEquals(2, twoHandRes.unequippedItems().size());
        assertTrue(player.getEquipment().isTwoHanded());
        assertNull(player.getEquippedOffHand());

        // 6. Two independent Ring slots work simultaneously
        Item ringL = craftingService.createFromBase("ruby_ring", ItemRarity.NORMAL, 10);
        Item ringR = craftingService.createFromBase("ruby_ring", ItemRarity.NORMAL, 10);
        assertTrue(player.equipItem(EquipmentSlot.RING_LEFT, ringL).success());
        assertTrue(player.equipItem(EquipmentSlot.RING_RIGHT, ringR).success());
        assertEquals(40f, player.getFireResistance(), 0.01f); // 20% + 20%

        // 7. Requirement validation rejects low-level player even if ilvl is 80
        Player lowPlayer = new Player(balance, null, 0f, 0f);
        Item astral = craftingService.createFromBase("astral_plate", ItemRarity.RARE, 80);
        assertFalse(lowPlayer.equipItem(EquipmentSlot.BODY_ARMOUR, astral).success());
    }

    @Test
    void itemLevelGovernsExplicitCapacityNotAffixTiers() {
        assertEquals(2, registry.getMaxPrefixes(ItemRarity.RARE, 1));
        assertEquals(2, registry.getMaxSuffixes(ItemRarity.RARE, 44));
        assertEquals(3, registry.getMaxPrefixes(ItemRarity.RARE, 45));
        assertEquals(3, registry.getMaxSuffixes(ItemRarity.RARE, 59));
        assertEquals(4, registry.getMaxPrefixes(ItemRarity.RARE, 60));
        assertEquals(4, registry.getMaxSuffixes(ItemRarity.RARE, 85));

        // Magic rarity imposes 1/1 cap even at ilvl 80
        assertEquals(1, registry.getMaxPrefixes(ItemRarity.MAGIC, 80));
        assertEquals(1, registry.getMaxSuffixes(ItemRarity.MAGIC, 80));

        // Verify ilvl 10 Rare never exceeds 2 prefixes / 2 suffixes even after repeated Exalted Orbs
        Random rng = new Random(42L);
        Item lowRare = craftingService.createFromBase("war_plate", ItemRarity.RARE, 10, rng);
        Item exalt = lootService.createCurrency("Exalted Orb", "Adds a modifier to Rare gear");
        for (int i = 0; i < 10; i++) {
            craftingService.applyCurrency(exalt, lowRare, rng);
        }
        assertTrue(lowRare.countPrefixes() <= 2);
        assertTrue(lowRare.countSuffixes() <= 2);

        // Verify ilvl 80 Rare can scale up to 4 prefixes + 4 suffixes via Exalted Orbs
        Item highRare = craftingService.createFromBase("astral_plate", ItemRarity.RARE, 80, rng);
        for (int i = 0; i < 12; i++) {
            craftingService.applyCurrency(exalt, highRare, rng);
        }
        assertEquals(4, highRare.countPrefixes());
        assertEquals(4, highRare.countSuffixes());

        // Same affix definition has identical roll range regardless of ilvl (no tiers!)
        AffixDefinition lifeDef = registry.getAffixById("prefix_flat_life");
        assertNotNull(lifeDef);
        assertEquals(45f, lifeDef.getMinValue(), 0.001f);
        assertEquals(100f, lifeDef.getMaxValue(), 0.001f);
    }

    @Test
    void astralPlateAndCelestialRingAmplifyNonRecursivelyAndPreserveBaseRolls() {
        // Astral Plate (ilvl 80): 50% increased Effect of Prefix Modifiers
        Item astralPlate = craftingService.createFromBase("astral_plate", ItemRarity.RARE, 80);
        astralPlate.setExplicitModifiers(new ArrayList<>(List.of(
                new RolledModifier("prefix_flat_life", "Vital", AffixCategory.PREFIX, StatType.MAX_LIFE, ModifierOp.FLAT, 100f, 0, 0, ModifierCondition.ALWAYS, Set.of(), "flat_life"),
                new RolledModifier("prefix_flat_armour", "Fortified", AffixCategory.PREFIX, StatType.ARMOUR, ModifierOp.FLAT, 200f, 0, 0, ModifierCondition.ALWAYS, Set.of(), "flat_armour"),
                new RolledModifier("prefix_inc_armour", "Unbreakable", AffixCategory.PREFIX, StatType.ARMOUR, ModifierOp.INCREASED, 0.40f, 0, 0, ModifierCondition.ALWAYS, Set.of(), "inc_armour"),
                new RolledModifier("suffix_strength", "of the Titan", AffixCategory.SUFFIX, StatType.STRENGTH, ModifierOp.FLAT, 45f, 0, 0, ModifierCondition.ALWAYS, Set.of(), "attr_str")
        )));
        // Add a Corruption Implicit to verify amplification does NOT affect corruption implicits!
        astralPlate.setCorruptionImplicit(new RolledModifier(
                "corrupt_max_life", "Corrupted Vitality", AffixCategory.CORRUPTION_IMPLICIT,
                StatType.MAX_LIFE, ModifierOp.FLAT, 40f, 0, 0, ModifierCondition.ALWAYS, Set.of(), null
        ));

        assertEquals(1.50f, ItemModifierEvaluator.getPrefixScale(astralPlate), 0.001f);
        assertEquals(1.00f, ItemModifierEvaluator.getSuffixScale(astralPlate), 0.001f);

        // Effective Life from Astral Plate = 100 * 1.5 (amplified prefix) + 40 (unamplified corruption) = 190
        var mods = astralPlate.toModifiers();
        float lifeFromItem = modifierEngine.evaluate(StatType.MAX_LIFE, 0f, mods, null);
        assertEquals(190f, lifeFromItem, 0.05f);

        // Suffix (+45 STR) is untouched by Prefix amplification!
        float strFromItem = modifierEngine.evaluate(StatType.STRENGTH, 0f, mods, null);
        assertEquals(45f, strFromItem, 0.05f);

        // Original baseValue is strictly preserved!
        assertEquals(100f, astralPlate.getExplicitModifiers().get(0).baseValue(), 0.001f);

        // Tooltip displays effective values normally AND base values when showOriginal=true
        List<String> normalLines = astralPlate.getEffectiveAffixLines(false);
        List<String> altLines = astralPlate.getEffectiveAffixLines(true);
        assertEquals("+150 to Maximum Life", normalLines.get(0));
        assertTrue(altLines.get(0).contains("+150 to Maximum Life") && altLines.get(0).contains("[base: +100]"));
        assertEquals("+300 to Armour", normalLines.get(1));
        assertEquals("60% increased Armour", normalLines.get(2));
        assertEquals("+45 to Strength", normalLines.get(3));

        // Celestial Ring (ilvl 80): 50% increased Effect of Suffix Modifiers
        Item celestialRing = craftingService.createFromBase("celestial_ring", ItemRarity.RARE, 80);
        celestialRing.setExplicitModifiers(new ArrayList<>(List.of(
                new RolledModifier("suffix_fire_res", "of the Magma", AffixCategory.SUFFIX, StatType.FIRE_RESISTANCE, ModifierOp.FLAT, 30f, 0, 0, ModifierCondition.ALWAYS, Set.of(), "fire_res"),
                new RolledModifier("suffix_cold_res", "of the Ice", AffixCategory.SUFFIX, StatType.COLD_RESISTANCE, ModifierOp.FLAT, 30f, 0, 0, ModifierCondition.ALWAYS, Set.of(), "cold_res"),
                new RolledModifier("suffix_intelligence", "of the Genius", AffixCategory.SUFFIX, StatType.INTELLIGENCE, ModifierOp.FLAT, 30f, 0, 0, ModifierCondition.ALWAYS, Set.of(), "attr_int"),
                new RolledModifier("suffix_aura_effect", "of Sovereignty", AffixCategory.SUFFIX, StatType.AURA_EFFECT, ModifierOp.INCREASED, 0.20f, 0, 0, ModifierCondition.ALWAYS, Set.of(), "aura_effect")
        )));
        List<String> ringLines = celestialRing.getEffectiveAffixLines(false);
        assertEquals("+45% to Fire Resistance", ringLines.get(0));
        assertEquals("+45% to Cold Resistance", ringLines.get(1));
        assertEquals("+45 to Intelligence", ringLines.get(2));
        assertEquals("30% increased Effect of Auras", ringLines.get(3));
    }

    @Test
    void corruptionStoneAddsReplacesImplicitWithoutBlockingFurtherCrafting() {
        Random rng = new Random(1337L);
        Item plate = craftingService.createFromBase("astral_plate", ItemRarity.RARE, 80, rng);
        int naturalImpCountBefore = plate.getNaturalImplicits().size();
        int prefixCountBefore = plate.countPrefixes();
        int suffixCountBefore = plate.countSuffixes();

        Item corruptionStone = lootService.createCorruptionStone();
        assertTrue(craftingService.applyCurrency(corruptionStone, plate, rng).isPresent());
        RolledModifier firstCorrupt = plate.getCorruptionImplicit();
        assertNotNull(firstCorrupt);
        assertEquals(naturalImpCountBefore, plate.getNaturalImplicits().size());
        assertEquals(prefixCountBefore, plate.countPrefixes());
        assertEquals(suffixCountBefore, plate.countSuffixes());

        // Re-applying Corruption Stone replaces the previous corruption implicit (still max 1!)
        assertTrue(craftingService.applyCurrency(corruptionStone, plate, rng).isPresent());
        RolledModifier secondCorrupt = plate.getCorruptionImplicit();
        assertNotNull(secondCorrupt);
        assertNotEquals(firstCorrupt.affixId(), secondCorrupt.affixId());

        // Further crafting STILL WORKS and PRESERVES corruptionImplicit & naturalImplicits!
        Item chaos = lootService.createCurrency("Chaos Orb", "Reforges Rare");
        assertTrue(craftingService.applyCurrency(chaos, plate, rng).isPresent());
        assertEquals(secondCorrupt, plate.getCorruptionImplicit());
        assertEquals(naturalImpCountBefore, plate.getNaturalImplicits().size());

        Item divine = lootService.createCurrency("Divine Orb", "Rerolls numeric values");
        assertTrue(craftingService.applyCurrency(divine, plate, rng).isPresent());
        assertEquals(secondCorrupt, plate.getCorruptionImplicit());

        Item chrom = lootService.createCurrency("Chromatic Orb", "Rerolls socket colors");
        assertTrue(craftingService.applyCurrency(chrom, plate, rng).isPresent());
        Item fusing = lootService.createCurrency("Orb of Fusing", "Links sockets");
        assertTrue(craftingService.applyCurrency(fusing, plate, rng).isPresent());
        assertEquals(secondCorrupt, plate.getCorruptionImplicit());
    }

    @Test
    void allThirtyUniqueAccessoriesAndThirtyNormalAccessoryBasesLoadAndEvaluate() {
        assertTrue(registry.getBasesByCategory(ItemCategory.RING).size() >= 10, "Expected at least 10 Ring bases");
        assertTrue(registry.getBasesByCategory(ItemCategory.AMULET).size() >= 10, "Expected at least 10 Amulet bases");
        assertTrue(registry.getBasesByCategory(ItemCategory.BELT).size() >= 10, "Expected at least 10 Belt bases");

        var allUniques = registry.getAllUniques();
        assertTrue(allUniques.size() >= 30, "Expected at least 30 curated Unique items in data/unique_items.yml");

        for (var uDef : allUniques) {
            Item uniqueItem = craftingService.createUnique(uDef.getId());
            assertNotNull(uniqueItem, "Failed to instantiate unique: " + uDef.getId());
            assertEquals(ItemRarity.UNIQUE, uniqueItem.getRarity(), "Unique rarity mismatch: " + uDef.getId());
            assertNotNull(uniqueItem.getIconKey(), "Missing iconKey on unique: " + uDef.getId());
            assertFalse(uniqueItem.getIconKey().isBlank(), "Blank iconKey on unique: " + uDef.getId());
            assertFalse(uniqueItem.getExplicitModifiers().isEmpty(), "Unique should have curated modifiers: " + uDef.getId());
            // Ensure ModifierEngine evaluates without error
            var mods = uniqueItem.toModifiers();
            assertFalse(mods.isEmpty(), "Unique produced no engine modifiers: " + uDef.getId());
            assertTrue(modifierEngine.evaluate(StatType.MAX_LIFE, 100f, mods, null) >= 0f);
        }
    }

    @Test
    void dualWieldCombatMechanicsAndHandAlternation() {
        Player player = new Player(balance, null, 0f, 0f);
        player.setLevel(10);

        Item swordMain = craftingService.createFromBase("rusted_sword", ItemRarity.NORMAL, 10);
        swordMain.setMinDamage(10);
        swordMain.setMaxDamage(10);

        Item swordOff = craftingService.createFromBase("rusted_sword", ItemRarity.NORMAL, 10);
        swordOff.setMinDamage(50);
        swordOff.setMaxDamage(50);

        assertTrue(player.equipItem(EquipmentSlot.MAIN_HAND, swordMain).success());
        float singleHandSpeed = player.getTotalAttackSpeedMultiplier();
        assertFalse(player.isDualWielding());

        // Equip second 1H Sword in Off-Hand -> Dual Wield activates!
        assertTrue(player.equipItem(EquipmentSlot.OFF_HAND, swordOff).success());
        assertTrue(player.isDualWielding());
        assertEquals(singleHandSpeed * 1.10f, player.getTotalAttackSpeedMultiplier(), 0.01f); // +10% MORE Attack Speed
        assertEquals(15f, player.getBlockChance(), 0.01f); // +15% Dual Wield Block

        // Sheet preview (advanceHand=false) averages Main (10) & Off (50) = 30
        float[] sheetRange = player.getWeaponDamageRangeForSkill(SkillType.HEAVY_STRIKE, false);
        assertEquals(30f, sheetRange[0], 0.01f);
        assertEquals(30f, sheetRange[1], 0.01f);

        // Live Heavy Strike swings alternate Main (10) -> Off (50) -> Main (10)!
        float[] swing1 = player.getWeaponDamageRangeForSkill(SkillType.HEAVY_STRIKE, true);
        float[] swing2 = player.getWeaponDamageRangeForSkill(SkillType.HEAVY_STRIKE, true);
        float[] swing3 = player.getWeaponDamageRangeForSkill(SkillType.HEAVY_STRIKE, true);
        assertEquals(10f, swing1[0], 0.01f);
        assertEquals(50f, swing2[0], 0.01f);
        assertEquals(10f, swing3[0], 0.01f);

        // Cleave strikes simultaneously with BOTH hands (60% Main + 60% Off = 36 > 30 average!)
        float[] cleaveDual = player.getWeaponDamageRangeForSkill(SkillType.CLEAVE, true);
        assertEquals(36f, cleaveDual[0], 0.01f);
        assertEquals(36f, cleaveDual[1], 0.01f);

        var cleaveStats = combatService.computeSkillStats(player, SkillType.CLEAVE);
        assertTrue(cleaveStats.estimatedDps() > 0f);
    }

    @Test
    void helmetGlovesBootsMaxFourSocketsAndBodyArmourMaxSixSockets() {
        var helmets = registry.getBasesByCategory(ItemCategory.HELMET);
        var gloves = registry.getBasesByCategory(ItemCategory.GLOVES);
        var boots = registry.getBasesByCategory(ItemCategory.BOOTS);
        var chests = registry.getBasesByCategory(ItemCategory.BODY_ARMOUR);

        assertEquals(10, helmets.size(), "Expected 10 Helmet bases");
        assertEquals(10, gloves.size(), "Expected 10 Gloves bases");
        assertEquals(10, boots.size(), "Expected 10 Boots bases");
        assertFalse(chests.isEmpty());

        for (var b : helmets) assertEquals(4, b.getMaxSockets(), "Helmet maxSockets must be 4: " + b.getId());
        for (var b : gloves) assertEquals(4, b.getMaxSockets(), "Gloves maxSockets must be 4: " + b.getId());
        for (var b : boots) assertEquals(4, b.getMaxSockets(), "Boots maxSockets must be 4: " + b.getId());
        for (var b : chests) assertEquals(6, b.getMaxSockets(), "Body Armour maxSockets must be 6: " + b.getId());

        Random rng = new Random(2026L);
        Item jeweller = lootService.createCurrency("Jeweller's Orb", "Reforges sockets");

        // Verify Helmet/Gloves/Boots reach 4 sockets and NEVER exceed 4!
        Item helm = craftingService.createFromBase("iron_hat", ItemRarity.RARE, 20, rng);
        boolean helmHit4 = false;
        for (int i = 0; i < 40; i++) {
            craftingService.applyCurrency(jeweller, helm, rng);
            int s = helm.getSockets().size();
            assertTrue(s >= 1 && s <= 4, "Helmet socket count out of 1..4 range: " + s);
            if (s == 4) helmHit4 = true;
        }
        assertTrue(helmHit4, "Helmet should be able to roll 4 sockets via Jeweller's Orb");

        // Verify Body Armour reaches 6 sockets and NEVER exceeds 6!
        Item chest = craftingService.createFromBase("astral_plate", ItemRarity.RARE, 80, rng);
        boolean chestHit6 = false;
        for (int i = 0; i < 60; i++) {
            craftingService.applyCurrency(jeweller, chest, rng);
            int s = chest.getSockets().size();
            assertTrue(s >= 1 && s <= 6, "Body Armour socket count out of 1..6 range: " + s);
            if (s == 6) chestHit6 = true;
        }
        assertTrue(chestHit6, "Body Armour should be able to roll 6 sockets via Jeweller's Orb");
    }

    @Test
    void currencyOrbsStackUpTo999SplitMergeAndOverflowCleanly() {
        com.jpoe.domain.InventoryGrid grid = new com.jpoe.domain.InventoryGrid();

        // Picking up 2 Chaos Orbs merges into ONE single inventory slot with stackCount == 2!
        Item chaos1 = lootService.createCurrency("Chaos Orb", "Reforges a Rare item");
        Item chaos2 = lootService.createCurrency("Chaos Orb", "Reforges a Rare item");
        assertTrue(grid.autoAdd(chaos1));
        assertTrue(grid.autoAdd(chaos2));
        assertEquals(1, grid.getItems().size(), "Two Chaos Orbs should stack into 1 inventory slot");
        assertEquals(2, grid.getItems().get(0).item().getStackCount());
        assertEquals(999, grid.getItems().get(0).item().getEffectiveMaxStackSize());

        // Different orb type occupies its own slot
        Item stone = lootService.createCorruptionStone();
        assertTrue(grid.autoAdd(stone));
        assertEquals(2, grid.getItems().size());

        // Adding 998 more Chaos Orbs fills first stack to 999 and overflows 1 into a second stack!
        Item bigBundle = lootService.createCurrency("Chaos Orb", "Reforges a Rare item");
        bigBundle.setStackCount(998);
        assertTrue(grid.autoAdd(bigBundle));
        assertEquals(3, grid.getItems().size());
        assertEquals(999, grid.getItems().get(0).item().getStackCount());
        assertEquals(1, grid.getItems().get(2).item().getStackCount());

        // Splitting a stack cleanly creates a separate UUID item & reduces original stack
        Item split = grid.getItems().get(0).item().splitStack(400);
        assertNotNull(split);
        assertEquals(400, split.getStackCount());
        assertEquals(599, grid.getItems().get(0).item().getStackCount());
        assertNotEquals(grid.getItems().get(0).item().getId(), split.getId());

        // Manual drag-drop merge onto existing stack merges back cleanly!
        var firstPlaced = grid.getItems().get(0);
        Item leftover = grid.placeOrSwap(split, firstPlaced.col(), firstPlaced.row());
        assertNull(leftover, "Merging 400 into 599 should leave zero leftover");
        assertEquals(999, firstPlaced.item().getStackCount());
    }

    @Test
    void thirtyTwoNewWandsShieldsClubsAndDaggersLoadWithIconsAndProceduralRarities() {
        var wands = registry.getBasesByCategory(ItemCategory.WAND);
        var shields = registry.getBasesByCategory(ItemCategory.SHIELD);
        var clubs = registry.getBasesByCategory(ItemCategory.ONE_HAND_MACE);
        var daggers = registry.getBasesByCategory(ItemCategory.DAGGER);

        assertEquals(10, wands.size(), "Expected 10 Wand bases");
        assertEquals(10, shields.size(), "Expected 10 Shield bases");
        assertEquals(6, clubs.size(), "Expected 6 Club/1H Mace bases");
        assertEquals(6, daggers.size(), "Expected 6 Dagger bases");

        Random rng = new Random(77L);
        List<com.jpoe.domain.ItemBaseDefinition> all32 = new ArrayList<>();
        all32.addAll(wands);
        all32.addAll(shields);
        all32.addAll(clubs);
        all32.addAll(daggers);

        for (var base : all32) {
            String resPath = "assets/textures/icons/weapons/" + base.getIconKey() + ".png";
            assertNotNull(getClass().getClassLoader().getResource(resPath),
                    "Missing sliced weapon/shield icon PNG: " + resPath);

            Item normal = craftingService.createFromBase(base.getId(), ItemRarity.NORMAL, 20, rng);
            assertEquals(ItemRarity.NORMAL, normal.getRarity());
            assertTrue(normal.getExplicitModifiers().isEmpty());

            Item magic = craftingService.createFromBase(base.getId(), ItemRarity.MAGIC, 30, rng);
            assertEquals(ItemRarity.MAGIC, magic.getRarity());
            assertTrue(magic.getExplicitModifiers().size() >= 1 && magic.getExplicitModifiers().size() <= 2);

            Item rare = craftingService.createFromBase(base.getId(), ItemRarity.RARE, 65, rng);
            assertEquals(ItemRarity.RARE, rare.getRarity());
            assertTrue(rare.getExplicitModifiers().size() >= 3 && rare.getExplicitModifiers().size() <= 8,
                    "ilvl 65 Rare should roll 3..8 affixes");
            assertTrue(rare.getName().contains(" "), "Rare should generate a 2-word thematic name");
        }
    }
}
