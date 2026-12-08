package com.jpoe;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.SkillTag;
import com.jpoe.engine.modifier.DamageBreakdown;
import com.jpoe.engine.modifier.Modifier;
import com.jpoe.engine.modifier.ModifierCondition;
import com.jpoe.engine.modifier.ModifierContext;
import com.jpoe.engine.modifier.ModifierEngine;
import com.jpoe.engine.modifier.StatType;
import com.jpoe.game.entity.Player;
import com.jpoe.service.LootService;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ModifierEngineTest {

    private final ModifierEngine engine = new ModifierEngine();

    @Test
    void flatIncreasedReducedMoreLessAndOverrideEvaluateDeterministically() {
        List<Modifier> mods = List.of(
                Modifier.flat(StatType.MAX_LIFE, 50f, "gear:chest"),
                Modifier.flat(StatType.MAX_LIFE, 30f, "gear:ring"),
                Modifier.increased(StatType.MAX_LIFE, 0.40f, "passive:life1"),
                Modifier.increased(StatType.MAX_LIFE, 0.20f, "passive:life2"),
                Modifier.reduced(StatType.MAX_LIFE, 0.10f, "debuff:curse"),
                Modifier.more(StatType.MAX_LIFE, 0.20f, "buff:more1"),
                Modifier.more(StatType.MAX_LIFE, 0.10f, "buff:more2"),
                Modifier.less(StatType.MAX_LIFE, 0.25f, "debuff:less1")
        );

        // (100 + 80) * (1 + 0.60 - 0.10) * 1.20 * 1.10 * 0.75 = 180 * 1.50 * 0.99 = 267.3
        float result = engine.evaluate(StatType.MAX_LIFE, 100f, mods, ModifierContext.DEFAULT);
        assertEquals(267.3f, result, 0.01f);

        // OVERRIDE replaces final value regardless of FLAT/INC/MORE
        List<Modifier> withOverride = new java.util.ArrayList<>(mods);
        withOverride.add(Modifier.overrideVal(StatType.MAX_LIFE, 1f, "keystone:ci"));
        assertEquals(1f, engine.evaluate(StatType.MAX_LIFE, 100f, withOverride, ModifierContext.DEFAULT), 0.001f);
    }

    @Test
    void conditionalAndTagScopedModifiersRespectContext() {
        List<Modifier> mods = List.of(
                Modifier.increased(StatType.ATTACK_SPEED, 0.20f, ModifierCondition.WHILE_DUAL_WIELDING, "passive:dw"),
                Modifier.flat(StatType.BLOCK_CHANCE, 15f, ModifierCondition.WHILE_HOLDING_SHIELD, "passive:shield"),
                Modifier.increased(StatType.ARMOUR, 0.30f, ModifierCondition.WITH_ACTIVE_AURA, "passive:aura_armor"),
                Modifier.more(StatType.SPELL_DAMAGE, 0.35f, Set.of(SkillTag.SPELL, SkillTag.FIRE), "support:fire_spell")
        );

        ModifierContext dualWieldCtx = ModifierContext.builder()
                .dualWielding(true)
                .holdingShield(false)
                .activeAuraCount(2)
                .skillTags(Set.of(SkillTag.ATTACK, SkillTag.MELEE))
                .build();

        assertEquals(1.20f, engine.evaluate(StatType.ATTACK_SPEED, 1f, mods, dualWieldCtx), 0.001f);
        assertEquals(0f, engine.evaluate(StatType.BLOCK_CHANCE, 0f, mods, dualWieldCtx), 0.001f);
        assertEquals(130f, engine.evaluate(StatType.ARMOUR, 100f, mods, dualWieldCtx), 0.01f);
        assertEquals(1f, engine.evaluate(StatType.SPELL_DAMAGE, 1f, mods, dualWieldCtx), 0.001f);

        ModifierContext fireSpellCtx = ModifierContext.builder()
                .holdingShield(true)
                .skillTags(Set.of(SkillTag.SPELL, SkillTag.FIRE, SkillTag.PROJECTILE))
                .build();
        assertEquals(15f, engine.evaluate(StatType.BLOCK_CHANCE, 0f, mods, fireSpellCtx), 0.001f);
        assertEquals(1.35f, engine.evaluate(StatType.SPELL_DAMAGE, 1f, mods, fireSpellCtx), 0.001f);
    }

    @Test
    void damageConversionClampsAt100PercentAndInheritsSourceModifiersWithoutDoubleCounting() {
        // 100 Physical base; 60% Phys->Fire + 60% Phys->Cold => normalized 50% Fire / 50% Cold (0% Phys left)
        // +50% Increased Physical Damage, +50% Increased Elemental Damage, +20% Increased All Damage
        // Each converted half gets (1 + 0.50 + 0.50 + 0.20) = 2.20x => 50 * 2.20 = 110 Fire and 110 Cold!
        // Plus Gain 30% of Physical as Extra Fire => 30 * 2.20 = 66 extra Fire => 176 Fire total!
        List<Modifier> mods = List.of(
                Modifier.flat(StatType.PHYS_TO_FIRE_CONVERSION, 0.60f, "gear:gloves"),
                Modifier.flat(StatType.PHYS_TO_COLD_CONVERSION, 0.60f, "skill:conv"),
                Modifier.flat(StatType.PHYS_AS_EXTRA_FIRE, 0.30f, "support:added_fire"),
                Modifier.increased(StatType.PHYSICAL_DAMAGE, 0.50f, "passive:phys"),
                Modifier.increased(StatType.ELEMENTAL_DAMAGE, 0.50f, "passive:elem"),
                Modifier.increased(StatType.ALL_DAMAGE, 0.20f, "aura:buff")
        );

        ModifierContext ctx = ModifierContext.builder()
                .skillTags(Set.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.PHYSICAL))
                .build();

        DamageBreakdown bd = engine.evaluateDamagePipeline(
                100f, 100f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f,
                1.0f, mods, ctx);

        assertEquals(0f, bd.physMax(), 0.01f);
        assertEquals(176f, bd.fireMax(), 0.05f);
        assertEquals(110f, bd.coldMax(), 0.05f);
        assertEquals(0f, bd.lightningMax(), 0.01f);
        assertEquals(0f, bd.chaosMax(), 0.01f);
    }

    @Test
    void resistancesCapsAndKeystonesWorkOnPlayer() {
        GameBalanceProperties balance = new GameBalanceProperties();
        LootService lootService = new LootService();
        Player player = new Player(balance, lootService.createStarterClub(), 0f, 0f);

        // Energy Shield + All Elemental Resistance + Max Fire Res + Chaos Inoculation + Iron Reflexes
        player.getExternalModifiers().addAll(List.of(
                Modifier.flat(StatType.MAX_ENERGY_SHIELD, 100f, "test:es"),
                Modifier.flat(StatType.EVASION, 200f, "test:ev"),
                Modifier.flat(StatType.ALL_ELEMENTAL_RESISTANCES, 95f, "test:res"),
                Modifier.flat(StatType.MAX_FIRE_RESISTANCE, 5f, "test:max_fire"),
                Modifier.flat(StatType.BLOCK_CHANCE, 90f, "test:block")
        ));
        player.setEnergyShield(player.getMaxEnergyShield());

        assertTrue(player.getMaxEnergyShield() >= 100f);
        assertEquals(80f, player.getFireResistance(), 0.01f);      // 75 + 5 = 80%
        assertEquals(75f, player.getColdResistance(), 0.01f);      // default 75% cap
        assertEquals(75f, player.getBlockChance(), 0.01f);         // hard cap 75%

        // Non-chaos damage hits Energy Shield first
        float lifeBefore = player.getLife();
        float esBefore = player.getEnergyShield();
        player.takeDamage(40f, false);
        assertEquals(lifeBefore, player.getLife(), 0.01f);
        assertEquals(esBefore - 40f, player.getEnergyShield(), 0.01f);

        // Chaos damage bypasses Energy Shield
        player.takeDamage(20f, true);
        assertEquals(lifeBefore - 20f, player.getLife(), 0.01f);

        // Chaos Inoculation overrides Life to 1 and Chaos Resistance to 100%
        player.getExternalModifiers().add(Modifier.flag(StatType.CHAOS_INOCULATION, "test:ci"));
        assertEquals(1f, player.getMaxLife(), 0.001f);
        assertEquals(100f, player.getChaosResistance(), 0.001f);

        // Iron Reflexes converts all Evasion into Armour
        float armourBefore = player.getTotalArmor();
        float evBefore = player.getTotalEvasion();
        assertTrue(evBefore >= 200f);
        player.getExternalModifiers().add(Modifier.flag(StatType.IRON_REFLEXES, "test:ir"));
        assertEquals(0f, player.getTotalEvasion(), 0.001f);
        assertEquals(armourBefore + evBefore, player.getTotalArmor(), 0.1f);
    }
}
