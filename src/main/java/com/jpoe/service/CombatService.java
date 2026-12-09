package com.jpoe.service;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.AreaDefinition;
import com.jpoe.domain.DamageResult;
import com.jpoe.domain.MonsterRarity;
import com.jpoe.domain.SkillSheetStats;
import com.jpoe.domain.SkillSupportSummary;
import com.jpoe.domain.SkillTag;
import com.jpoe.domain.SkillType;
import com.jpoe.engine.modifier.DamageBreakdown;
import com.jpoe.engine.modifier.Modifier;
import com.jpoe.engine.modifier.ModifierContext;
import com.jpoe.engine.modifier.ModifierEngine;
import com.jpoe.engine.modifier.StatType;
import com.jpoe.game.entity.Enemy;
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
    private final SkillAndAuraRegistry skillAndAuraRegistry;
    private final AreaService areaService;

    public float getSkillDamageMultiplier(SkillType skill) {
        if (skill == null) return 1.0f;
        if (skill == SkillType.BASIC_ATTACK) return 0.85f;
        if (skill == SkillType.DASH || skill == SkillType.MOVE_ONLY) return 0f;
        com.jpoe.domain.SkillDefinition def = skillAndAuraRegistry.getSkill(skill);
        if (def != null) {
            return def.getDamageMultiplier();
        }
        return 1.0f;
    }

    /**
     * Computes deterministic Character Sheet Offence stats for any Skill through the unified
     * {@link ModifierEngine} damage conversion & multi-tag scaling pipeline.
     */
    public SkillSheetStats computeSkillStats(Player player, SkillType skill) {
        return computeSkillStatsInternal(player, skill, false);
    }

    private SkillSheetStats computeSkillStatsInternal(Player player, SkillType skill, boolean advanceDualWieldHand) {
        SkillSupportSummary sup = player.getSupportSummary(skill);
        float levelScale = 1f + (player.getLevel() - 1) * 0.16f;
        Set<SkillTag> tags = (skill != null) ? skill.getTags() : Set.of();
        ModifierContext ctx = player.buildModifierContext(tags);

        List<Modifier> allMods = new ArrayList<>(player.collectAllModifiers());
        // Inject ALL tag-compatible linked support gem modifiers cleanly from data/supports.yml!
        allMods.addAll(skillAndAuraRegistry.collectSupportModifiers(skill, sup.supports()));
        if (player.hasKeystone(StatType.ELEMENTAL_OVERLOAD)) {
            allMods.add(Modifier.more(StatType.ELEMENTAL_DAMAGE, 0.40f, "keystone:elemental_overload"));
        }
        // PoE Boneshatter signature Trauma scaling (+10% MORE Physical/Attack damage per active Trauma stack!)
        if (skill == SkillType.BONESHATTER && player.getTraumaStacks() > 0) {
            allMods.add(Modifier.more(StatType.ALL_DAMAGE, player.getTraumaStacks() * 0.10f, "buff:trauma"));
        }

        DamageBreakdown breakdown;
        com.jpoe.domain.SkillDefinition sDef = skillAndAuraRegistry.getSkill(skill);
        if (skill == null || skill == SkillType.DASH || skill == SkillType.MOVE_ONLY) {
            breakdown = new DamageBreakdown(0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        } else if (skill.isSpell()) {
            float spellPower = levelScale * (1f + Math.max(0, player.getIntelligence() - 14) * 0.012f);
            float bFireMin = 0f, bFireMax = 0f, bColdMin = 0f, bColdMax = 0f, bLightMin = 0f, bLightMax = 0f, bChaosMin = 0f, bChaosMax = 0f;
            if (sDef != null && sDef.getSpellBaseDamageMax() > 0f) {
                float sMin = sDef.getSpellBaseDamageMin() * spellPower;
                float sMax = sDef.getSpellBaseDamageMax() * spellPower;
                String dType = sDef.getSpellDamageType() != null ? sDef.getSpellDamageType().toUpperCase() : "FIRE";
                switch (dType) {
                    case "COLD" -> { bColdMin = sMin; bColdMax = sMax; }
                    case "LIGHTNING" -> { bLightMin = sMin; bLightMax = sMax; }
                    case "CHAOS" -> { bChaosMin = sMin; bChaosMax = sMax; }
                    default -> { bFireMin = sMin; bFireMax = sMax; }
                }
            }
            breakdown = modifierEngine.evaluateDamagePipeline(
                    0f, 0f, bFireMin, bFireMax, bColdMin, bColdMax, bLightMin, bLightMax, bChaosMin, bChaosMax,
                    spellPower, allMods, ctx);
        } else {
            float skillMult = getSkillDamageMultiplier(skill);
            float scale = skillMult * levelScale;
            float[] weaponRange = player.getWeaponDamageRangeForSkill(skill, advanceDualWieldHand);
            float bPhysMin = weaponRange[0] * scale;
            float bPhysMax = weaponRange[1] * scale;
            // Apply innate skill-JSON conversions (e.g. Poison Strike Phys->Chaos, Wild Strike Phys->Elemental)
            if (sDef != null && sDef.getPhysToChaosConversion() > 0f) {
                allMods.add(Modifier.flat(StatType.PHYS_TO_CHAOS_CONVERSION, sDef.getPhysToChaosConversion(), "skill:" + sDef.getId()));
            }
            if (sDef != null && sDef.isRandomElementalConversion()) {
                allMods.add(Modifier.flat(StatType.PHYS_TO_FIRE_CONVERSION, 0.34f, "skill:" + sDef.getId()));
                allMods.add(Modifier.flat(StatType.PHYS_TO_COLD_CONVERSION, 0.33f, "skill:" + sDef.getId()));
                allMods.add(Modifier.flat(StatType.PHYS_TO_LIGHTNING_CONVERSION, 0.33f, "skill:" + sDef.getId()));
            }
            breakdown = modifierEngine.evaluateDamagePipeline(
                    bPhysMin, bPhysMax, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f,
                    scale, allMods, ctx);
        }

        float totalMin = breakdown.totalMin();
        float totalMax = breakdown.totalMax();
        int multiHits = (sDef != null && sDef.getHitCount() > 1 && !skill.isSpell()) ? sDef.getHitCount() : 1;

        float cd = Math.max(0.12f, player.getSkillMaxCooldown(skill));
        float aps = (1f / cd) * multiHits;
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
        SkillSheetStats sheet = computeSkillStatsInternal(player, skill, true);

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
