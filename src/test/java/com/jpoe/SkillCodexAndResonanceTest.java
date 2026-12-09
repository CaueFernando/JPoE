package com.jpoe;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.CharacterClass;
import com.jpoe.domain.EquipmentSlot;
import com.jpoe.domain.GemColor;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemCategory;
import com.jpoe.domain.ItemRarity;
import com.jpoe.domain.ItemSocket;
import com.jpoe.domain.ItemType;
import com.jpoe.domain.SkillCodex;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SocketResonanceDefinition;
import com.jpoe.domain.SupportGemType;
import com.jpoe.engine.modifier.Modifier;
import com.jpoe.engine.modifier.ModifierContext;
import com.jpoe.engine.modifier.ModifierEngine;
import com.jpoe.engine.modifier.StatType;
import com.jpoe.game.entity.Player;
import com.jpoe.network.GameSessionServer;
import com.jpoe.network.SessionMode;
import com.jpoe.service.CharacterSaveService;
import com.jpoe.service.CombatService;
import com.jpoe.service.CraftingService;
import com.jpoe.service.LootService;
import com.jpoe.service.ProgressionService;
import com.jpoe.service.PassiveTreeService;
import com.jpoe.service.SkillAndAuraRegistry;
import com.jpoe.service.SocketSystemRegistry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class SkillCodexAndResonanceTest {

    @Autowired private GameBalanceProperties balance;
    @Autowired private LootService lootService;
    @Autowired private CraftingService craftingService;
    @Autowired private CombatService combatService;
    @Autowired private SkillAndAuraRegistry skillRegistry;
    @Autowired private SocketSystemRegistry socketRegistry;
    @Autowired private CharacterSaveService saveService;
    @Autowired private ProgressionService progressionService;
    @Autowired private PassiveTreeService passiveTreeService;

    @Test
    void focusScalesFromGearAndGracefullyDeactivatesExcessSupportsWithoutLosingConfig() {
        Player player = new Player(balance, lootService.createStarterClub(), 0f, 0f);
        player.setLevel(10);

        // Learn supports deterministically via Codex without touching InventoryGrid
        int invBefore = player.getInventoryGrid().getItems().size();
        player.getSkillCodex().learnSupport(SupportGemType.ADDED_FIRE_DAMAGE);
        player.getSkillCodex().learnSupport(SupportGemType.MELEE_PHYSICAL_DAMAGE);
        assertTrue(player.getSkillCodex().learnSupport(SupportGemType.LIFE_LEECH));
        assertTrue(player.getSkillCodex().learnSupport(SupportGemType.FASTER_ATTACKS));
        assertTrue(player.getSkillCodex().isSupportLearned(SupportGemType.ADDED_FIRE_DAMAGE));
        assertTrue(player.getSkillCodex().isSupportLearned(SupportGemType.MELEE_PHYSICAL_DAMAGE));
        assertEquals(invBefore, player.getInventoryGrid().getItems().size(),
                "Learning Codex skills/supports must never occupy inventory slots");

        // Equip high-Focus endgame Body Armour (Vaal Regalia -> baseFocus = 65) + Starter Club (baseFocus = 8)
        Item regalia = craftingService.createFromBase("vaal_regalia", ItemRarity.NORMAL, 60);
        regalia.setReqInt(0);
        regalia.setRequiredLevel(1);
        assertTrue(regalia.getBaseFocus() >= 60f);
        assertTrue(player.equipItem(EquipmentSlot.BODY_ARMOUR, regalia).success());

        int highFocus = player.getTotalFocus();
        // Configure Slot 0 (Heavy Strike) with 4 supports -> progressive costs: 0 + 10 + 25 + 45 = 80 Focus
        SkillCodex codex = player.getSkillCodex();
        assertTrue(codex.addSupportToSlot(0, SupportGemType.ADDED_FIRE_DAMAGE));
        assertTrue(codex.addSupportToSlot(0, SupportGemType.MELEE_PHYSICAL_DAMAGE));
        assertTrue(codex.addSupportToSlot(0, SupportGemType.LIFE_LEECH));
        assertTrue(codex.addSupportToSlot(0, SupportGemType.FASTER_ATTACKS));

        // Same support CAN also be reused on a different active skill (Slot 1 = Cleave, no global uniqueness restriction!)
        assertTrue(codex.addSupportToSlot(1, SupportGemType.ADDED_FIRE_DAMAGE));

        SkillCodex.FocusEvaluation evalHigh = player.evaluateCodexFocus();
        assertFalse(evalHigh.overBudget(), "With Vaal Regalia equipped, 80 Focus should be within budget (" + highFocus + ")");
        assertEquals(4, evalHigh.getActiveSupportsFor(SkillType.HEAVY_STRIKE).size());
        assertEquals(1, evalHigh.getActiveSupportsFor(SkillType.CLEAVE).size());

        // Now UNEQUIP Vaal Regalia -> Focus drops sharply!
        assertTrue(player.equipItem(EquipmentSlot.BODY_ARMOUR, null).success());
        int lowFocus = player.getTotalFocus();
        assertTrue(lowFocus < highFocus, "Unequipping Focus gear must reduce total Focus");

        SkillCodex.FocusEvaluation evalLow = player.evaluateCodexFocus();
        assertTrue(evalLow.overBudget(), "Dropping below 80 Focus must flag overBudget");
        // Configuration MUST remain preserved (still 4 configured supports in Slot 0!), while excess ones deactivate cleanly
        assertEquals(4, codex.getActiveSlots().get(0).getSupports().size(),
                "Configured supports must be preserved when Focus drops");
        assertTrue(evalLow.getActiveSupportsFor(SkillType.HEAVY_STRIKE).size() < 4,
                "Excess supports must deactivate predictably when over Focus budget");

        // Re-equipping Vaal Regalia automatically reactivates all 4 preserved supports!
        assertTrue(player.equipItem(EquipmentSlot.BODY_ARMOUR, regalia).success());
        SkillCodex.FocusEvaluation evalRestored = player.evaluateCodexFocus();
        assertFalse(evalRestored.overBudget());
        assertEquals(4, evalRestored.getActiveSupportsFor(SkillType.HEAVY_STRIKE).size());
    }

    @Test
    void behavioralSupportsFilterByTagsAndEvaluateThroughModifierEngine() {
        assertEquals(14, skillRegistry.getAllSupports().size());
        // Projectile supports match Firebolt, NOT Melee Physical Damage
        List<SupportGemType> fireboltCompat = skillRegistry.filterCompatibleSupports(
                SkillType.FIREBOLT, List.of(SupportGemType.PIERCE_SUPPORT, SupportGemType.CHAIN_SUPPORT, SupportGemType.MELEE_PHYSICAL_DAMAGE));
        assertTrue(fireboltCompat.contains(SupportGemType.PIERCE_SUPPORT));
        assertTrue(fireboltCompat.contains(SupportGemType.CHAIN_SUPPORT));
        assertFalse(fireboltCompat.contains(SupportGemType.MELEE_PHYSICAL_DAMAGE));

        // Area behavioral support Concentrated Effect matches Cleave and boosts damage while reducing AoE
        Player player = new Player(balance, lootService.createStarterClub(), 0f, 0f);
        player.setLevel(6);
        float baseDps = combatService.computeSkillStats(player, SkillType.CLEAVE).estimatedDps();
        float baseAoe = player.getSkillAoEMultiplier(SkillType.CLEAVE);

        player.getSkillCodex().learnSupport(SupportGemType.CONCENTRATED_EFFECT);
        assertTrue(player.getSkillCodex().addSupportToSlot(1, SupportGemType.CONCENTRATED_EFFECT));

        float concDps = combatService.computeSkillStats(player, SkillType.CLEAVE).estimatedDps();
        float concAoe = player.getSkillAoEMultiplier(SkillType.CLEAVE);
        assertTrue(concDps > baseDps * 1.25f, "Concentrated Effect must grant substantial MORE damage");
        assertTrue(concAoe < baseAoe, "Concentrated Effect must reduce Area of Effect");

        // Verify Pierce & Chain emit PROJECTILE_PIERCE / PROJECTILE_CHAIN into ModifierEngine
        List<Modifier> projMods = skillRegistry.collectSupportModifiers(
                SkillType.FIREBOLT, List.of(SupportGemType.PIERCE_SUPPORT, SupportGemType.CHAIN_SUPPORT));
        ModifierEngine engine = new ModifierEngine();
        ModifierContext ctx = ModifierContext.builder().skillTags(SkillType.FIREBOLT.getTags()).build();
        assertEquals(2f, engine.evaluate(StatType.PROJECTILE_PIERCE, 0f, projMods, ctx), 0.01f);
        assertEquals(2f, engine.evaluate(StatType.PROJECTILE_CHAIN, 0f, projMods, ctx), 0.01f);
    }

    @Test
    void essenceStonesGrantDifferentContextualBonusesInWeaponArmourAndShield() {
        assertEquals(12, socketRegistry.getAllStones().size());
        Item ruby1 = lootService.createEssenceStone("crimson_ruby");
        Item ruby2 = lootService.createEssenceStone("crimson_ruby");
        Item ruby3 = lootService.createEssenceStone("crimson_ruby");

        Item sword = Item.builder()
                .id("w1").name("Test Sword").baseType("Short Sword")
                .type(ItemType.WEAPON).category(ItemCategory.ONE_HAND_SWORD).rarity(ItemRarity.NORMAL)
                .minDamage(10f).maxDamage(15f)
                .sockets(new ArrayList<>(List.of(new ItemSocket(GemColor.RED, null, false))))
                .build();
        Item chest = Item.builder()
                .id("a1").name("Test Chest").baseType("Plate").type(ItemType.ARMOR)
                .category(ItemCategory.BODY_ARMOUR).rarity(ItemRarity.NORMAL)
                .sockets(new ArrayList<>(List.of(new ItemSocket(GemColor.RED, null, false))))
                .build();
        Item shield = Item.builder()
                .id("s1").name("Test Shield").baseType("Tower Shield").type(ItemType.ARMOR)
                .category(ItemCategory.SHIELD).rarity(ItemRarity.NORMAL)
                .sockets(new ArrayList<>(List.of(new ItemSocket(GemColor.RED, null, false))))
                .build();

        sword.socketGemAt(0, ruby1);
        chest.socketGemAt(0, ruby2);
        shield.socketGemAt(0, ruby3);

        ModifierEngine engine = new ModifierEngine();
        // Weapon -> Adds 5-9 Physical Damage
        assertTrue(sword.toModifiers().stream().anyMatch(m -> m.stat() == StatType.PHYSICAL_DAMAGE && m.minValue() == 5f && m.maxValue() == 9f));
        // Armour -> +24 Maximum Life
        assertEquals(24f, engine.evaluate(StatType.MAX_LIFE, 0f, chest.toModifiers(), ModifierContext.DEFAULT), 0.01f);
        // Shield -> +16% Fire Resistance
        assertEquals(16f, engine.evaluate(StatType.FIRE_RESISTANCE, 0f, shield.toModifiers(), ModifierContext.DEFAULT), 0.01f);
    }

    @Test
    void linkResonancesActivateBloodPactArcaneGuardianPhantomHunterAndIndependentGroups() {
        assertTrue(socketRegistry.getAllResonances().size() >= 16);

        // 1. BLOOD PACT (R-R-R-B): Skills consume Life instead of Mana, +90 Max Life, 2.5% Leech, 18% MORE Damage
        Item bloodHelm = Item.builder()
                .id("bp_helm").name("Crimson Crown").baseType("Great Helm")
                .type(ItemType.ARMOR).category(ItemCategory.HELMET).rarity(ItemRarity.NORMAL)
                .sockets(new ArrayList<>(List.of(
                        new ItemSocket(GemColor.RED, lootService.createEssenceStone("crimson_ruby"), true),
                        new ItemSocket(GemColor.RED, lootService.createEssenceStone("volcanic_ember"), true),
                        new ItemSocket(GemColor.RED, lootService.createEssenceStone("warlord_garnet"), true),
                        new ItemSocket(GemColor.BLUE, lootService.createEssenceStone("azure_sapphire"), false)
                ))).build();

        List<SocketResonanceDefinition.ActiveResonance> bpRes = bloodHelm.getActiveResonances();
        assertEquals(1, bpRes.size());
        assertEquals("blood_pact", bpRes.get(0).definition().getId());

        Player p1 = new Player(balance, lootService.createStarterClub(), 0f, 0f);
        assertTrue(p1.getMaxMana() > 0f);
        assertTrue(p1.equipItem(EquipmentSlot.HELMET, bloodHelm).success());
        assertEquals(0f, p1.getMaxMana(), 0.01f, "Blood Pact must activate Blood Magic (0 Mana)");
        float lifeBeforeSkill = p1.getLife();
        float skillCost = p1.getSkillManaCost(SkillType.CLEAVE);
        assertTrue(skillCost > 0f && p1.canUseSkill(SkillType.CLEAVE));
        p1.startCooldown(SkillType.CLEAVE);
        assertEquals(lifeBeforeSkill - skillCost, p1.getLife(), 0.5f, "Blood Pact must deduct skill cost from Life");

        // Unsocketing 1 stone immediately deactivates Blood Pact and restores Mana!
        bloodHelm.unsocketGemAt(3);
        assertTrue(bloodHelm.getActiveResonances().isEmpty());
        assertTrue(p1.getMaxMana() > 0f, "Removing a stone must cleanly deactivate Blood Pact");

        // 2. ARCANE GUARDIAN (B-B-B-R) + IRON VIGOR (R-R) as TWO INDEPENDENT linked groups on one 6-socket Body Armour!
        Item dualGroupChest = Item.builder()
                .id("ag_chest").name("Runic Plate").baseType("Astral Plate")
                .type(ItemType.ARMOR).category(ItemCategory.BODY_ARMOUR).rarity(ItemRarity.NORMAL)
                .sockets(new ArrayList<>(List.of(
                        new ItemSocket(GemColor.RED, lootService.createEssenceStone("crimson_ruby"), true),
                        new ItemSocket(GemColor.RED, lootService.createEssenceStone("volcanic_ember"), false), // link break!
                        new ItemSocket(GemColor.BLUE, lootService.createEssenceStone("azure_sapphire"), true),
                        new ItemSocket(GemColor.BLUE, lootService.createEssenceStone("storm_topaz"), true),
                        new ItemSocket(GemColor.BLUE, lootService.createEssenceStone("aether_amethyst"), true),
                        new ItemSocket(GemColor.RED, lootService.createEssenceStone("titan_bloodstone"), false)
                ))).build();

        List<SocketResonanceDefinition.ActiveResonance> chestRes = dualGroupChest.getActiveResonances();
        assertEquals(2, chestRes.size(), "Two independent linked groups must activate two independent Resonances");
        assertEquals("iron_vigor", chestRes.get(0).definition().getId());
        assertEquals("arcane_guardian", chestRes.get(1).definition().getId());

        Player p2 = new Player(balance, lootService.createStarterClub(), 0f, 0f);
        assertTrue(p2.equipItem(EquipmentSlot.BODY_ARMOUR, dualGroupChest).success());
        p2.setEnergyShield(0f); // Isolate Mind Over Matter test on Life + Mana
        p2.setLife(p2.getMaxLife());
        p2.setMana(p2.getMaxMana());
        float lifeStart = p2.getLife();
        float manaStart = p2.getMana();
        p2.takeDamage(50f, false);
        assertEquals(manaStart - 15f, p2.getMana(), 0.5f, "Arcane Guardian (MoM) must absorb 30% of hit from Mana");
        assertEquals(lifeStart - 35f, p2.getLife(), 0.5f, "Arcane Guardian (MoM) must reduce Life loss by 30%");

        // 3. PHANTOM HUNTER (G-G-G-B): Evasion + Crit Chance + Crit Multiplier
        Item phantomBoots = Item.builder()
                .id("ph_boots").name("Shadow Greaves").baseType("Slink Boots")
                .type(ItemType.ARMOR).category(ItemCategory.BOOTS).rarity(ItemRarity.NORMAL)
                .sockets(new ArrayList<>(List.of(
                        new ItemSocket(GemColor.GREEN, lootService.createEssenceStone("verdant_emerald"), true),
                        new ItemSocket(GemColor.GREEN, lootService.createEssenceStone("glacial_jade"), true),
                        new ItemSocket(GemColor.GREEN, lootService.createEssenceStone("viper_peridot"), true),
                        new ItemSocket(GemColor.BLUE, lootService.createEssenceStone("focus_prism"), false)
                ))).build();

        assertEquals(1, phantomBoots.getActiveResonances().size());
        assertEquals("phantom_hunter", phantomBoots.getActiveResonances().get(0).definition().getId());
        Player p3 = new Player(balance, lootService.createStarterClub(), 0f, 0f);
        float critBefore = p3.getTotalCritChance();
        float multBefore = p3.getTotalCritMultiplier();
        assertTrue(p3.equipItem(EquipmentSlot.BOOTS, phantomBoots).success());
        assertTrue(p3.getTotalCritChance() >= critBefore + 0.04f, "Phantom Hunter must boost Crit Chance");
        assertTrue(p3.getTotalCritMultiplier() >= multBefore + 0.40f, "Phantom Hunter must boost Crit Multiplier");
    }

    @Test
    void savePersistenceAndLanSessionPreserveSkillCodexBaseFocusAndEssenceResonances(@TempDir Path tempDir) throws Exception {
        Player player = new Player(balance, lootService.createStarterClub(), 100f, 200f);
        player.setLevel(5);
        player.getSkillCodex().learnSkill(SkillType.LEAP_SLAM);
        player.getSkillCodex().learnSupport(SupportGemType.ADDED_FIRE_DAMAGE);
        player.getSkillCodex().learnSupport(SupportGemType.CONCENTRATED_EFFECT);
        player.getSkillCodex().setActiveSlotSkill(2, SkillType.LEAP_SLAM);
        player.getSkillCodex().addSupportToSlot(2, SupportGemType.ADDED_FIRE_DAMAGE);
        player.getSkillCodex().addSupportToSlot(2, SupportGemType.CONCENTRATED_EFFECT);

        // Socket R-R Essence Stones into starter club -> activates Iron Vigor [R-R]!
        Item club = player.getEquippedWeapon();
        club.socketGemAt(0, lootService.createEssenceStone("crimson_ruby"));
        club.socketGemAt(1, lootService.createEssenceStone("volcanic_ember"));
        assertEquals(1, club.getActiveResonances().size());
        assertEquals("iron_vigor", club.getActiveResonances().get(0).definition().getId());

        // Save & reload
        saveService.saveCharacterToDir(tempDir, "codex_hero", "Kaelen", CharacterClass.PEDREIRO,
                "twilight_strand", Set.of("twilight_strand"), player);
        CharacterSaveService.LoadedCharacter loaded = saveService.loadCharacterFromDir(tempDir, "codex_hero").orElseThrow();
        Player restored = loaded.player();

        assertTrue(restored.getSkillCodex().isSkillLearned(SkillType.LEAP_SLAM));
        assertEquals(SkillType.LEAP_SLAM, restored.getSkillCodex().getActiveSlots().get(2).getSkill());
        assertEquals(List.of(SupportGemType.ADDED_FIRE_DAMAGE, SupportGemType.CONCENTRATED_EFFECT),
                restored.getSkillCodex().getActiveSlots().get(2).getSupports());
        assertEquals(club.getBaseFocus(), restored.getEquippedWeapon().getBaseFocus(), 0.01f);
        assertEquals(1, restored.getActiveEquipmentResonances().size());
        assertEquals("iron_vigor", restored.getActiveEquipmentResonances().get(0).definition().getId());

        // Verify LAN authoritative session accepts and snapshots the reformulated character cleanly
        GameSessionServer sessionServer = new GameSessionServer(
                SessionMode.LAN_HOST, "Codex LAN Party", balance,
                progressionService, skillRegistry, saveService);
        assertTrue(sessionServer.joinOrReconnect("p_codex", "codex_hero", "Kaelen", CharacterClass.PEDREIRO, restored));
        assertEquals(1, sessionServer.buildSnapshots().size());
    }

    @Test
    void twentyOneJsonSkillsLoadWithClassDefaultsIconsAndCrossClassFreedom() {
        assertEquals(21, skillRegistry.getAllSkills().size(), "All 21 individual JSON skills must load");
        assertEquals(7, skillRegistry.getSkillsForClass(CharacterClass.PEDREIRO).size(), "Pedreiro must have 7 STR skills");
        assertEquals(7, skillRegistry.getSkillsForClass(CharacterClass.SECRETO).size(), "Secreto must have 7 DEX skills");
        assertEquals(7, skillRegistry.getSkillsForClass(CharacterClass.MACUMBEIRA).size(), "Macumbeira must have 7 INT skills");

        for (var def : skillRegistry.getAllSkills()) {
            assertNotNull(def.getName());
            assertFalse(def.getName().isBlank());
            assertNotNull(def.getDescription());
            assertFalse(def.getDescription().isBlank());
            assertNotNull(getClass().getClassLoader().getResource(def.getIconPath()),
                    "Missing icon PNG on classpath for skill: " + def.getIconPath());
        }

        // Verify class-tailored starter defaults (no lock!)
        Player pedreiro = new Player(balance, lootService.createStarterWeaponForClass(CharacterClass.PEDREIRO), 0f, 0f, CharacterClass.PEDREIRO);
        Player secreto = new Player(balance, lootService.createStarterWeaponForClass(CharacterClass.SECRETO), 0f, 0f, CharacterClass.SECRETO);
        Player macumbeira = new Player(balance, lootService.createStarterWeaponForClass(CharacterClass.MACUMBEIRA), 0f, 0f, CharacterClass.MACUMBEIRA);

        assertTrue(pedreiro.getSkillCodex().isSkillLearned(SkillType.HEAVY_STRIKE));
        assertTrue(pedreiro.getSkillCodex().isSkillLearned(SkillType.CLEAVE));
        assertTrue(pedreiro.getSkillCodex().isSkillLearned(SkillType.CHARGE));

        assertTrue(secreto.getSkillCodex().isSkillLearned(SkillType.DOUBLE_STRIKE));
        assertTrue(secreto.getSkillCodex().isSkillLearned(SkillType.REAVE));
        assertTrue(secreto.getSkillCodex().isSkillLearned(SkillType.DASH));

        assertTrue(macumbeira.getSkillCodex().isSkillLearned(SkillType.FIREBOLT));
        assertTrue(macumbeira.getSkillCodex().isSkillLearned(SkillType.FROSTBOLT));
        assertTrue(macumbeira.getSkillCodex().isSkillLearned(SkillType.SPARKS));

        // Cross-class freedom: Pedreiro can learn Chaos Bolt & Flicker Strike, and CombatService evaluates all 21 cleanly!
        assertTrue(pedreiro.getSkillCodex().learnSkill(SkillType.CHAOS_BOLT));
        assertTrue(pedreiro.getSkillCodex().learnSkill(SkillType.FLICKER_STRIKE));
        assertTrue(secreto.getSkillCodex().learnSkill(SkillType.POISON_STRIKE));
        assertTrue(secreto.getSkillCodex().learnSkill(SkillType.WILD_STRIKE));
        assertTrue(secreto.getSkillCodex().learnSkill(SkillType.CYCLONE));
        assertTrue(macumbeira.getSkillCodex().learnSkill(SkillType.ICE_NOVA));
        assertTrue(macumbeira.getSkillCodex().learnSkill(SkillType.SHOCK_NOVA));
        assertTrue(macumbeira.getSkillCodex().learnSkill(SkillType.CHAOS_BOLT));

        var poisonStats = combatService.computeSkillStats(secreto, SkillType.POISON_STRIKE);
        assertTrue(poisonStats.chaosMax() > 0f && poisonStats.estimatedDps() > 0f, "Poison Strike must convert Phys to Chaos");

        var wildStats = combatService.computeSkillStats(secreto, SkillType.WILD_STRIKE);
        assertTrue(wildStats.fireMax() > 0f && wildStats.coldMax() > 0f && wildStats.lightningMax() > 0f,
                "Wild Strike must deal elemental damage");

        var chaosBoltStats = combatService.computeSkillStats(macumbeira, SkillType.CHAOS_BOLT);
        assertTrue(chaosBoltStats.chaosMax() > 0f && chaosBoltStats.estimatedDps() > 0f, "Chaos Bolt must deal pure Chaos spell damage");

        var doubleStrikeStats = combatService.computeSkillStats(secreto, SkillType.DOUBLE_STRIKE);
        assertTrue(doubleStrikeStats.estimatedDps() > 0f, "Double Strike must compute positive multi-hit DPS");
    }

    @Test
    void act1TownSafeZoneSkillWeaponRulesGoldAndStashPersistCleanly(@TempDir Path tempDir) throws Exception {
        // 1. Verify Act 1 Town ("Vila do Ednaldo") safe zone & progression wiring
        var town = progressionService.getArea("act1_town");
        assertNotNull(town, "act1_town must exist in data/areas.yml");
        assertTrue(town.isSafeZone(), "Vila do Ednaldo must be a safeZone");
        assertEquals("act1_town", progressionService.getArea("twilight_strand").getNextAreaId());

        // 2. Verify JSON weapon compatibility & detailed effects across all 21 skills
        for (var def : skillRegistry.getAllSkills()) {
            assertFalse(def.getAllowedWeapons().isEmpty(), "Skill missing allowedWeapons: " + def.getId());
            assertFalse(def.getDetailedEffects().isEmpty(), "Skill missing detailedEffects: " + def.getId());
            assertTrue(def.getNpcPrice() > 0, "Skill must have positive Gold npcPrice: " + def.getId());
        }
        assertTrue(skillRegistry.getSkill(SkillType.BONESHATTER).isWeaponCompatible(ItemCategory.ONE_HAND_MACE));
        assertFalse(skillRegistry.getSkill(SkillType.BONESHATTER).isWeaponCompatible(ItemCategory.WAND));
        assertTrue(skillRegistry.getSkill(SkillType.DOUBLE_STRIKE).isWeaponCompatible(ItemCategory.DAGGER));
        assertFalse(skillRegistry.getSkill(SkillType.DOUBLE_STRIKE).isWeaponCompatible(ItemCategory.ONE_HAND_MACE));
        assertTrue(skillRegistry.getSkill(SkillType.FIREBOLT).isWeaponCompatible(ItemCategory.WAND));
        assertTrue(skillRegistry.getSkill(SkillType.FIREBOLT).isWeaponCompatible(ItemCategory.ONE_HAND_MACE));

        // 3. Verify Gold + 12x8 Stash Grid + Portal Scroll persistence
        Player player = new Player(balance, lootService.createStarterWeaponForClass(CharacterClass.PEDREIRO), 0f, 0f, CharacterClass.PEDREIRO);
        player.addGold(250);
        Item portal = lootService.createPortalScroll();
        assertEquals("scroll_portal", portal.getIconKey());
        assertTrue(player.getStashGrid().autoAdd(portal));
        Item corr = lootService.createCorruptionStone();
        assertEquals("orb_corruption", corr.getIconKey());
        assertTrue(player.getStashGrid().autoAdd(corr));

        saveService.saveCharacterToDir(tempDir, "town_hero", "ZePedreiro", CharacterClass.PEDREIRO,
                "act1_town", Set.of("twilight_strand", "act1_town"), player);
        var loaded = saveService.loadCharacterFromDir(tempDir, "town_hero").orElseThrow();
        assertEquals("act1_town", loaded.currentAreaId());
        assertEquals(player.getGold(), loaded.player().getGold());
        assertEquals(2, loaded.player().getStashGrid().getItems().size(), "Stash items must persist cleanly");
    }

    @Test
    void poeSkillStacksJewellerIconAndPassiveTreeMultiSourcePathWork() {
        // 1. Dedicated Jeweller's Orb icon key
        Item jeweller = lootService.createCurrency("Jeweller's Orb", "Reforges socket count");
        assertEquals("orb_jeweller", jeweller.getIconKey());

        // 2. PoE Reave 4-Stage expanding AoE (1.0x -> 2.0x reach) + reset
        Player secreto = new Player(balance, lootService.createStarterWeaponForClass(CharacterClass.SECRETO), 0f, 0f, CharacterClass.SECRETO);
        float aoeBase = secreto.getSkillAoEMultiplier(SkillType.REAVE);
        for (int s = 1; s <= 5; s++) {
            secreto.addReaveStage();
        }
        assertEquals(4, secreto.getReaveStacks(), "Reave caps at 4 Stages");
        assertEquals(aoeBase * 2.0f, secreto.getSkillAoEMultiplier(SkillType.REAVE), 0.01f, "4 Reave Stages must double AoE");
        secreto.resetReaveStages();
        assertEquals(0, secreto.getReaveStacks());

        // 3. PoE Boneshatter Trauma stacks scale DPS via ModifierEngine (+10% MORE per stack)
        Player pedreiro = new Player(balance, lootService.createStarterWeaponForClass(CharacterClass.PEDREIRO), 0f, 0f, CharacterClass.PEDREIRO);
        float baseBoneDps = combatService.computeSkillStats(pedreiro, SkillType.BONESHATTER).estimatedDps();
        pedreiro.addTraumaStack();
        pedreiro.addTraumaStack();
        pedreiro.addTraumaStack();
        float traumaBoneDps = combatService.computeSkillStats(pedreiro, SkillType.BONESHATTER).estimatedDps();
        assertTrue(traumaBoneDps > baseBoneDps * 1.25f, "3 Trauma stacks must grant +30% MORE Boneshatter DPS");

        // 4. Multi-source BFS shortest path from allocated web to a distant Keystone
        List<String> path = passiveTreeService.findShortestPathFromAllocated(
                Set.of(PassiveTreeService.START_NODE_ID), "keystone_rt");
        assertFalse(path.isEmpty(), "Must find shortest path from Pedreiro origin to Resolute Technique");
        assertEquals("keystone_rt", path.get(path.size() - 1));
    }
}
