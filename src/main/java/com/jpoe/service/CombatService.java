package com.jpoe.service;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.DamageResult;
import com.jpoe.domain.SkillSheetStats;
import com.jpoe.domain.SkillSupportSummary;
import com.jpoe.domain.SkillTag;
import com.jpoe.domain.SkillType;
import com.jpoe.engine.modifier.DamageBreakdown;
import com.jpoe.engine.modifier.Modifier;
import com.jpoe.engine.modifier.ModifierContext;
import com.jpoe.engine.modifier.ModifierEngine;
import com.jpoe.engine.modifier.StatType;
import com.jpoe.game.entity.Player;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class CombatService {

    private final GameBalanceProperties balance;
    private final ModifierEngine modifierEngine;

    public float getSkillDamageMultiplier(SkillType skill) {
        if (skill == null) return 1.0f;
        return switch (skill) {
            case BASIC_ATTACK -> 0.85f;
            case HEAVY_STRIKE -> balance.getSkills().getHeavyStrike().getDamageMultiplier();
            case CLEAVE -> balance.getSkills().getCleave().getDamageMultiplier();
            case LEAP_SLAM -> balance.getSkills().getLeapSlam().getDamageMultiplier();
            case GROUND_SLAM -> 1.55f;
            case DASH, MOVE_ONLY -> 0f;
            case FIREBOLT, FROSTBOLT, SPARKS, CHAIN_LIGHTNING -> 1.0f;
        };
    }

    /**
     * Computes deterministic Character Sheet Offence stats for any Skill through the unified
     * {@link ModifierEngine} damage conversion & multi-tag scaling pipeline.
     */
    public SkillSheetStats computeSkillStats(Player player, SkillType skill) {
        SkillSupportSummary sup = player.getSupportSummary(skill);
        float levelScale = 1f + (player.getLevel() - 1) * 0.16f;
        Set<SkillTag> tags = (skill != null) ? skill.getTags() : Set.of();
        ModifierContext ctx = player.buildModifierContext(tags);

        List<Modifier> allMods = new ArrayList<>(player.collectAllModifiers());
        // Inject linked support gem modifiers cleanly into the same Modifier Engine pipeline
        if (sup.morePhysicalMultiplier() > 1f) {
            allMods.add(Modifier.more(StatType.PHYSICAL_DAMAGE, sup.morePhysicalMultiplier() - 1f, Set.of(SkillTag.MELEE), "support:melee_phys"));
        }
        if (sup.extraFireRatio() > 0f) {
            if (skill != null && skill.isSpell()) {
                allMods.add(Modifier.more(StatType.FIRE_DAMAGE, sup.extraFireRatio(), Set.of(SkillTag.SPELL), "support:added_fire_spell"));
            } else {
                allMods.add(Modifier.flat(StatType.PHYS_AS_EXTRA_FIRE, sup.extraFireRatio(), "support:added_fire"));
            }
        }
        if (player.hasKeystone(StatType.ELEMENTAL_OVERLOAD)) {
            allMods.add(Modifier.more(StatType.ELEMENTAL_DAMAGE, 0.40f, "keystone:elemental_overload"));
        }

        DamageBreakdown breakdown;
        if (skill == null || skill == SkillType.DASH || skill == SkillType.MOVE_ONLY) {
            breakdown = new DamageBreakdown(0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        } else if (skill.isSpell()) {
            float spellPower = levelScale * (1f + Math.max(0, player.getIntelligence() - 14) * 0.012f);
            float bFireMin = 0f, bFireMax = 0f, bColdMin = 0f, bColdMax = 0f, bLightMin = 0f, bLightMax = 0f;
            switch (skill) {
                case FIREBOLT -> { bFireMin = 18f * spellPower; bFireMax = 30f * spellPower; }
                case FROSTBOLT -> { bColdMin = 15f * spellPower; bColdMax = 25f * spellPower; }
                case SPARKS -> { bLightMin = 7f * spellPower; bLightMax = 26f * spellPower; }
                case CHAIN_LIGHTNING -> { bLightMin = 13f * spellPower; bLightMax = 38f * spellPower; }
                default -> {}
            }
            breakdown = modifierEngine.evaluateDamagePipeline(
                    0f, 0f, bFireMin, bFireMax, bColdMin, bColdMax, bLightMin, bLightMax, 0f, 0f,
                    spellPower, allMods, ctx);
        } else {
            float skillMult = getSkillDamageMultiplier(skill);
            float scale = skillMult * levelScale;
            float bPhysMin = player.getWeaponMinDamage() * scale;
            float bPhysMax = player.getWeaponMaxDamage() * scale;
            breakdown = modifierEngine.evaluateDamagePipeline(
                    bPhysMin, bPhysMax, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f,
                    scale, allMods, ctx);
        }

        float totalMin = breakdown.totalMin();
        float totalMax = breakdown.totalMax();

        float cd = Math.max(0.12f, player.getSkillMaxCooldown(skill));
        float aps = 1f / cd;
        float critChance = player.getSkillCritChance(skill);
        float critMulti = player.getSkillCritMultiplier(skill);
        float avgHit = 0.5f * (totalMin + totalMax) * (1f + critChance * (critMulti - 1f));
        float dps = avgHit * aps;

        return new SkillSheetStats(
                skill,
                sup.available(),
                dps,
                totalMin, totalMax,
                breakdown.physMin(), breakdown.physMax(),
                breakdown.fireMin(), breakdown.fireMax(),
                breakdown.coldMin(), breakdown.coldMax(),
                breakdown.lightningMin(), breakdown.lightningMax(),
                breakdown.chaosMin(), breakdown.chaosMax(),
                aps,
                critChance,
                critMulti,
                player.getSkillAoEMultiplier(skill) * 100f,
                player.getSkillLifeLeechPercent(skill) * 100f,
                player.getSkillManaCost(skill),
                sup.supports()
        );
    }

    public DamageResult calculatePlayerDamage(Player player, SkillType skill) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        SkillSheetStats sheet = computeSkillStats(player, skill);

        float phys = rollRange(rng, sheet.physMin(), sheet.physMax());
        float elem = rollRange(rng, sheet.fireMin(), sheet.fireMax())
                + rollRange(rng, sheet.coldMin(), sheet.coldMax())
                + rollRange(rng, sheet.lightningMin(), sheet.lightningMax());
        float chaos = rollRange(rng, sheet.chaosMin(), sheet.chaosMax());

        boolean crit = !player.getPassives().resoluteTechnique()
                && !player.hasKeystone(StatType.RESOLUTE_TECHNIQUE)
                && rng.nextDouble() < sheet.critChance();
        if (crit) {
            phys *= sheet.critMultiplier();
            elem *= sheet.critMultiplier();
            chaos *= sheet.critMultiplier();
        }

        float total = Math.max(1f, Math.round(phys + elem + chaos));
        return new DamageResult(total, Math.round(phys), Math.round(elem + chaos), crit);
    }

    private float rollRange(ThreadLocalRandom rng, float min, float max) {
        if (max <= 0f) return 0f;
        return (max > min) ? (float) rng.nextDouble(min, max) : min;
    }

    public float calculateEnemyDamageToPlayer(float minDmg, float maxDmg, float multiplier, Player player) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        float raw = ((maxDmg > minDmg) ? (float) rng.nextDouble(minDmg, maxDmg) : minDmg) * multiplier;
        float reduction = modifierEngine.computeArmourPhysicalMitigation(player.getTotalArmor(), raw);
        return Math.max(1f, Math.round(raw * (1f - reduction)));
    }
}
