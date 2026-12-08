package com.jpoe.engine.modifier;

import com.jpoe.domain.SkillTag;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Shared, deterministic Modifier Engine for JPoE.
 *
 * Centralizes all stat evaluation, attribute interactions, resistance/defence formulas,
 * and damage conversion pipelines so equipment, passives, supports, auras, buffs, and
 * monster modifiers interact consistently with zero duplicated formulas.
 */
@Service
public class ModifierEngine {

    public static final float DEFAULT_MAX_RESISTANCE = 75f;
    public static final float HARD_CAP_RESISTANCE = 90f;
    public static final float HARD_CAP_BLOCK = 75f;
    public static final float HARD_CAP_ARMOUR_DR = 0.90f;

    /**
     * Evaluates a scalar stat using canonical PoE/JPoE math:
     * 1. OVERRIDE wins immediately (last matching override).
     * 2. (base + sum(FLAT)) * max(0, 1 + sum(INCREASED) - sum(REDUCED)) * prod(1 + MORE) * prod(max(0, 1 - LESS)).
     */
    public float evaluate(StatType stat, float baseValue, Collection<Modifier> modifiers, ModifierContext ctx) {
        ModifierContext context = (ctx != null) ? ctx : ModifierContext.DEFAULT;
        float flat = 0f;
        float increased = 0f;
        float reduced = 0f;
        float moreProduct = 1f;
        float lessProduct = 1f;
        Float overrideValue = null;

        if (modifiers != null) {
            for (Modifier m : modifiers) {
                if (m == null || !matchesStat(m.stat(), stat) || !context.matches(m)) continue;
                switch (m.op()) {
                    case FLAT -> flat += m.value();
                    case INCREASED -> increased += m.value();
                    case REDUCED -> reduced += m.value();
                    case MORE -> moreProduct *= (1f + m.value());
                    case LESS -> lessProduct *= Math.max(0f, 1f - m.value());
                    case OVERRIDE -> overrideValue = m.value();
                }
            }
        }

        if (overrideValue != null) {
            return overrideValue;
        }
        float incMult = Math.max(0f, 1f + increased - reduced);
        return (baseValue + flat) * incMult * moreProduct * lessProduct;
    }

    /**
     * Evaluates a boolean Keystone/Rule flag stat (true if evaluated value >= 0.5).
     */
    public boolean evaluateFlag(StatType flagStat, Collection<Modifier> modifiers, ModifierContext ctx) {
        return evaluate(flagStat, 0f, modifiers, ctx) >= 0.5f;
    }

    /**
     * Evaluates a resistance stat with its corresponding max cap (default 75%, hard cap 90%,
     * or 100% Chaos Resistance under Chaos Inoculation).
     */
    public float evaluateResistance(StatType resStat, StatType maxCapStat, float baseRes,
                                    Collection<Modifier> modifiers, ModifierContext ctx) {
        if (resStat == StatType.CHAOS_RESISTANCE && evaluateFlag(StatType.CHAOS_INOCULATION, modifiers, ctx)) {
            return 100f;
        }
        float raw = evaluate(resStat, baseRes, modifiers, ctx);
        float maxCap = Math.min(HARD_CAP_RESISTANCE,
                evaluate(maxCapStat, DEFAULT_MAX_RESISTANCE, modifiers, ctx));
        return Math.min(maxCap, raw);
    }

    /**
     * Computes inherent Path of Exile attribute bonuses as standard {@link Modifier}s:
     * - Strength: +0.5 Max Life per STR, +0.2% Increased Melee Physical Damage per STR
     * - Dexterity: +2 Flat Evasion per DEX, +0.15% Increased Crit Chance per DEX
     * - Intelligence: +0.5 Max Mana per INT, +0.2% Increased Energy Shield per INT
     */
    public List<Modifier> deriveAttributeModifiers(int strength, int dexterity, int intelligence) {
        List<Modifier> out = new ArrayList<>(6);
        if (strength > 0) {
            out.add(Modifier.flat(StatType.MAX_LIFE, strength * 0.5f, "attr:str"));
            out.add(Modifier.increased(StatType.MELEE_DAMAGE, strength * 0.002f, Set.of(SkillTag.MELEE), "attr:str"));
        }
        if (dexterity > 0) {
            out.add(Modifier.flat(StatType.EVASION, dexterity * 2.0f, "attr:dex"));
            out.add(Modifier.increased(StatType.CRIT_CHANCE, dexterity * 0.0015f, "attr:dex"));
        }
        if (intelligence > 0) {
            out.add(Modifier.flat(StatType.MAX_MANA, intelligence * 0.5f, "attr:int"));
            out.add(Modifier.increased(StatType.MAX_ENERGY_SHIELD, intelligence * 0.002f, "attr:int"));
        }
        return out;
    }

    /**
     * Evaluates a full deterministic damage pipeline including:
     * - Flat added damage modifiers (range or scalar)
     * - PoE conversion hierarchy: Physical -> Lightning -> Cold -> Fire -> Chaos
     * - Proportional normalization if total conversion out of any type exceeds 100%
     * - Gain X% as Extra Y (Physical as Extra Fire/Cold/Lightning/Chaos, Elemental as Extra Chaos)
     * - Multi-bucket INCREASED/REDUCED/MORE/LESS scaling honoring both source & final damage types
     *   without double-counting modifiers shared across source and destination!
     */
    public DamageBreakdown evaluateDamagePipeline(
            float basePhysMin, float basePhysMax,
            float baseFireMin, float baseFireMax,
            float baseColdMin, float baseColdMax,
            float baseLightMin, float baseLightMax,
            float baseChaosMin, float baseChaosMax,
            float damageEffectiveness,
            Collection<Modifier> modifiers,
            ModifierContext ctx) {

        ModifierContext context = (ctx != null) ? ctx : ModifierContext.DEFAULT;
        float eff = Math.max(0f, damageEffectiveness);

        // 1. Add flat damage ranges from modifiers
        float pMin = basePhysMin + sumFlatMin(StatType.PHYSICAL_DAMAGE, modifiers, context) * eff;
        float pMax = basePhysMax + sumFlatMax(StatType.PHYSICAL_DAMAGE, modifiers, context) * eff;
        float fMin = baseFireMin + sumFlatMin(StatType.FIRE_DAMAGE, modifiers, context) * eff;
        float fMax = baseFireMax + sumFlatMax(StatType.FIRE_DAMAGE, modifiers, context) * eff;
        float cMin = baseColdMin + sumFlatMin(StatType.COLD_DAMAGE, modifiers, context) * eff;
        float cMax = baseColdMax + sumFlatMax(StatType.COLD_DAMAGE, modifiers, context) * eff;
        float lMin = baseLightMin + sumFlatMin(StatType.LIGHTNING_DAMAGE, modifiers, context) * eff;
        float lMax = baseLightMax + sumFlatMax(StatType.LIGHTNING_DAMAGE, modifiers, context) * eff;
        float chMin = baseChaosMin + sumFlatMin(StatType.CHAOS_DAMAGE, modifiers, context) * eff;
        float chMax = baseChaosMax + sumFlatMax(StatType.CHAOS_DAMAGE, modifiers, context) * eff;

        // 2. Read conversion & extra-damage ratios
        float p2l = clampNonNeg(evaluate(StatType.PHYS_TO_LIGHTNING_CONVERSION, 0f, modifiers, context));
        float p2c = clampNonNeg(evaluate(StatType.PHYS_TO_COLD_CONVERSION, 0f, modifiers, context));
        float p2f = clampNonNeg(evaluate(StatType.PHYS_TO_FIRE_CONVERSION, 0f, modifiers, context));
        float p2ch = clampNonNeg(evaluate(StatType.PHYS_TO_CHAOS_CONVERSION, 0f, modifiers, context));

        float pConvSum = p2l + p2c + p2f + p2ch;
        if (pConvSum > 1f) {
            p2l /= pConvSum;
            p2c /= pConvSum;
            p2f /= pConvSum;
            p2ch /= pConvSum;
            pConvSum = 1f;
        }
        float pRemain = 1f - pConvSum;

        float l2c = Math.min(1f, clampNonNeg(evaluate(StatType.LIGHTNING_TO_COLD_CONVERSION, 0f, modifiers, context)));
        float c2f = Math.min(1f, clampNonNeg(evaluate(StatType.COLD_TO_FIRE_CONVERSION, 0f, modifiers, context)));
        float f2ch = Math.min(1f, clampNonNeg(evaluate(StatType.FIRE_TO_CHAOS_CONVERSION, 0f, modifiers, context)));

        float pExtraF = clampNonNeg(evaluate(StatType.PHYS_AS_EXTRA_FIRE, 0f, modifiers, context));
        float pExtraC = clampNonNeg(evaluate(StatType.PHYS_AS_EXTRA_COLD, 0f, modifiers, context));
        float pExtraL = clampNonNeg(evaluate(StatType.PHYS_AS_EXTRA_LIGHTNING, 0f, modifiers, context));
        float pExtraCh = clampNonNeg(evaluate(StatType.PHYS_AS_EXTRA_CHAOS, 0f, modifiers, context));
        float elemExtraCh = clampNonNeg(evaluate(StatType.ELEMENTAL_AS_EXTRA_CHAOS, 0f, modifiers, context));

        // 3. Track damage portions with their lineage tags so converted damage inherits source modifiers cleanly!
        float outPhysMin = 0f, outPhysMax = 0f;
        float outLightMin = 0f, outLightMax = 0f;
        float outColdMin = 0f, outColdMax = 0f;
        float outFireMin = 0f, outFireMax = 0f;
        float outChaosMin = 0f, outChaosMax = 0f;

        // Remaining pure Physical
        if (pMax > 0f && pRemain > 0f) {
            float m = computeDamageBucketMultiplier(EnumSet.of(StatType.PHYSICAL_DAMAGE), modifiers, context);
            outPhysMin += pMin * pRemain * m;
            outPhysMax += pMax * pRemain * m;
        }

        // Physical -> Lightning (and chained Lightning -> Cold -> Fire -> Chaos)
        if (pMax > 0f && (p2l + pExtraL) > 0f) {
            float ratio = p2l + pExtraL;
            float stayL = 1f - l2c;
            if (stayL > 0f) {
                float m = computeDamageBucketMultiplier(EnumSet.of(StatType.PHYSICAL_DAMAGE, StatType.LIGHTNING_DAMAGE, StatType.ELEMENTAL_DAMAGE), modifiers, context);
                outLightMin += pMin * ratio * stayL * m;
                outLightMax += pMax * ratio * stayL * m;
                if (elemExtraCh > 0f) {
                    float mCh = computeDamageBucketMultiplier(EnumSet.of(StatType.PHYSICAL_DAMAGE, StatType.LIGHTNING_DAMAGE, StatType.ELEMENTAL_DAMAGE, StatType.CHAOS_DAMAGE), modifiers, context);
                    outChaosMin += pMin * ratio * stayL * elemExtraCh * mCh;
                    outChaosMax += pMax * ratio * stayL * elemExtraCh * mCh;
                }
            }
            if (l2c > 0f) {
                float m = computeDamageBucketMultiplier(EnumSet.of(StatType.PHYSICAL_DAMAGE, StatType.LIGHTNING_DAMAGE, StatType.COLD_DAMAGE, StatType.ELEMENTAL_DAMAGE), modifiers, context);
                outColdMin += pMin * ratio * l2c * m;
                outColdMax += pMax * ratio * l2c * m;
            }
        }

        // Physical -> Cold (and chained Cold -> Fire)
        if (pMax > 0f && (p2c + pExtraC) > 0f) {
            float ratio = p2c + pExtraC;
            float stayC = 1f - c2f;
            if (stayC > 0f) {
                float m = computeDamageBucketMultiplier(EnumSet.of(StatType.PHYSICAL_DAMAGE, StatType.COLD_DAMAGE, StatType.ELEMENTAL_DAMAGE), modifiers, context);
                outColdMin += pMin * ratio * stayC * m;
                outColdMax += pMax * ratio * stayC * m;
                if (elemExtraCh > 0f) {
                    float mCh = computeDamageBucketMultiplier(EnumSet.of(StatType.PHYSICAL_DAMAGE, StatType.COLD_DAMAGE, StatType.ELEMENTAL_DAMAGE, StatType.CHAOS_DAMAGE), modifiers, context);
                    outChaosMin += pMin * ratio * stayC * elemExtraCh * mCh;
                    outChaosMax += pMax * ratio * stayC * elemExtraCh * mCh;
                }
            }
            if (c2f > 0f) {
                float m = computeDamageBucketMultiplier(EnumSet.of(StatType.PHYSICAL_DAMAGE, StatType.COLD_DAMAGE, StatType.FIRE_DAMAGE, StatType.ELEMENTAL_DAMAGE), modifiers, context);
                outFireMin += pMin * ratio * c2f * m;
                outFireMax += pMax * ratio * c2f * m;
            }
        }

        // Physical -> Fire (and chained Fire -> Chaos)
        if (pMax > 0f && (p2f + pExtraF) > 0f) {
            float ratio = p2f + pExtraF;
            float stayF = 1f - f2ch;
            if (stayF > 0f) {
                float m = computeDamageBucketMultiplier(EnumSet.of(StatType.PHYSICAL_DAMAGE, StatType.FIRE_DAMAGE, StatType.ELEMENTAL_DAMAGE), modifiers, context);
                outFireMin += pMin * ratio * stayF * m;
                outFireMax += pMax * ratio * stayF * m;
                if (elemExtraCh > 0f) {
                    float mCh = computeDamageBucketMultiplier(EnumSet.of(StatType.PHYSICAL_DAMAGE, StatType.FIRE_DAMAGE, StatType.ELEMENTAL_DAMAGE, StatType.CHAOS_DAMAGE), modifiers, context);
                    outChaosMin += pMin * ratio * stayF * elemExtraCh * mCh;
                    outChaosMax += pMax * ratio * stayF * elemExtraCh * mCh;
                }
            }
            if (f2ch > 0f) {
                float m = computeDamageBucketMultiplier(EnumSet.of(StatType.PHYSICAL_DAMAGE, StatType.FIRE_DAMAGE, StatType.ELEMENTAL_DAMAGE, StatType.CHAOS_DAMAGE), modifiers, context);
                outChaosMin += pMin * ratio * f2ch * m;
                outChaosMax += pMax * ratio * f2ch * m;
            }
        }

        // Physical -> Chaos (direct + extra)
        if (pMax > 0f && (p2ch + pExtraCh) > 0f) {
            float ratio = p2ch + pExtraCh;
            float m = computeDamageBucketMultiplier(EnumSet.of(StatType.PHYSICAL_DAMAGE, StatType.CHAOS_DAMAGE), modifiers, context);
            outChaosMin += pMin * ratio * m;
            outChaosMax += pMax * ratio * m;
        }

        // Native Lightning (and Lightning -> Cold)
        if (lMax > 0f) {
            float stayL = 1f - l2c;
            if (stayL > 0f) {
                float m = computeDamageBucketMultiplier(EnumSet.of(StatType.LIGHTNING_DAMAGE, StatType.ELEMENTAL_DAMAGE), modifiers, context);
                outLightMin += lMin * stayL * m;
                outLightMax += lMax * stayL * m;
                if (elemExtraCh > 0f) {
                    float mCh = computeDamageBucketMultiplier(EnumSet.of(StatType.LIGHTNING_DAMAGE, StatType.ELEMENTAL_DAMAGE, StatType.CHAOS_DAMAGE), modifiers, context);
                    outChaosMin += lMin * stayL * elemExtraCh * mCh;
                    outChaosMax += lMax * stayL * elemExtraCh * mCh;
                }
            }
            if (l2c > 0f) {
                float m = computeDamageBucketMultiplier(EnumSet.of(StatType.LIGHTNING_DAMAGE, StatType.COLD_DAMAGE, StatType.ELEMENTAL_DAMAGE), modifiers, context);
                outColdMin += lMin * l2c * m;
                outColdMax += lMax * l2c * m;
            }
        }

        // Native Cold (and Cold -> Fire)
        if (cMax > 0f) {
            float stayC = 1f - c2f;
            if (stayC > 0f) {
                float m = computeDamageBucketMultiplier(EnumSet.of(StatType.COLD_DAMAGE, StatType.ELEMENTAL_DAMAGE), modifiers, context);
                outColdMin += cMin * stayC * m;
                outColdMax += cMax * stayC * m;
                if (elemExtraCh > 0f) {
                    float mCh = computeDamageBucketMultiplier(EnumSet.of(StatType.COLD_DAMAGE, StatType.ELEMENTAL_DAMAGE, StatType.CHAOS_DAMAGE), modifiers, context);
                    outChaosMin += cMin * stayC * elemExtraCh * mCh;
                    outChaosMax += cMax * stayC * elemExtraCh * mCh;
                }
            }
            if (c2f > 0f) {
                float m = computeDamageBucketMultiplier(EnumSet.of(StatType.COLD_DAMAGE, StatType.FIRE_DAMAGE, StatType.ELEMENTAL_DAMAGE), modifiers, context);
                outFireMin += cMin * c2f * m;
                outFireMax += cMax * c2f * m;
            }
        }

        // Native Fire (and Fire -> Chaos)
        if (fMax > 0f) {
            float stayF = 1f - f2ch;
            if (stayF > 0f) {
                float m = computeDamageBucketMultiplier(EnumSet.of(StatType.FIRE_DAMAGE, StatType.ELEMENTAL_DAMAGE), modifiers, context);
                outFireMin += fMin * stayF * m;
                outFireMax += fMax * stayF * m;
                if (elemExtraCh > 0f) {
                    float mCh = computeDamageBucketMultiplier(EnumSet.of(StatType.FIRE_DAMAGE, StatType.ELEMENTAL_DAMAGE, StatType.CHAOS_DAMAGE), modifiers, context);
                    outChaosMin += fMin * stayF * elemExtraCh * mCh;
                    outChaosMax += fMax * stayF * elemExtraCh * mCh;
                }
            }
            if (f2ch > 0f) {
                float m = computeDamageBucketMultiplier(EnumSet.of(StatType.FIRE_DAMAGE, StatType.ELEMENTAL_DAMAGE, StatType.CHAOS_DAMAGE), modifiers, context);
                outChaosMin += fMin * f2ch * m;
                outChaosMax += fMax * f2ch * m;
            }
        }

        // Native Chaos
        if (chMax > 0f) {
            float m = computeDamageBucketMultiplier(EnumSet.of(StatType.CHAOS_DAMAGE), modifiers, context);
            outChaosMin += chMin * m;
            outChaosMax += chMax * m;
        }

        return new DamageBreakdown(
                outPhysMin, outPhysMax,
                outFireMin, outFireMax,
                outColdMin, outColdMax,
                outLightMin, outLightMax,
                outChaosMin, outChaosMax
        );
    }

    /**
     * Computes combined INCREASED / REDUCED / MORE / LESS multiplier for a damage bucket
     * without ever double-counting a single modifier!
     */
    private float computeDamageBucketMultiplier(Set<StatType> bucketDamageTypes,
                                                Collection<Modifier> modifiers,
                                                ModifierContext ctx) {
        if (modifiers == null || modifiers.isEmpty()) return 1f;
        boolean isMelee = ctx.getSkillTags().contains(SkillTag.MELEE);
        boolean isSpell = ctx.getSkillTags().contains(SkillTag.SPELL);
        boolean isProj = ctx.getSkillTags().contains(SkillTag.PROJECTILE);

        float inc = 0f;
        float red = 0f;
        float more = 1f;
        float less = 1f;

        for (Modifier m : modifiers) {
            if (m == null || m.op() == ModifierOp.FLAT || m.op() == ModifierOp.OVERRIDE) continue;
            if (!ctx.matches(m)) continue;

            StatType st = m.stat();
            boolean applies = bucketDamageTypes.contains(st)
                    || st == StatType.ALL_DAMAGE
                    || (st == StatType.MELEE_DAMAGE && isMelee)
                    || (st == StatType.SPELL_DAMAGE && isSpell)
                    || (st == StatType.PROJECTILE_DAMAGE && isProj);
            if (!applies) continue;

            switch (m.op()) {
                case INCREASED -> inc += m.value();
                case REDUCED -> red += m.value();
                case MORE -> more *= (1f + m.value());
                case LESS -> less *= Math.max(0f, 1f - m.value());
                default -> {}
            }
        }
        return Math.max(0f, 1f + inc - red) * more * less;
    }

    public float computeArmourPhysicalMitigation(float armour, float rawPhysicalDamage) {
        float safeArmour = Math.max(0f, armour);
        float safeDmg = Math.max(1f, rawPhysicalDamage);
        return Math.min(HARD_CAP_ARMOUR_DR, safeArmour / (safeArmour + 5f * safeDmg));
    }

    public float computeEvadeChance(float evasion, float attackerAccuracy) {
        float safeEv = Math.max(0f, evasion);
        float safeAcc = Math.max(1f, attackerAccuracy);
        float chance = safeEv / (safeEv + 4f * safeAcc);
        return Math.max(0f, Math.min(0.95f, chance));
    }

    private float sumFlatMin(StatType stat, Collection<Modifier> modifiers, ModifierContext ctx) {
        float sum = 0f;
        if (modifiers == null) return 0f;
        for (Modifier m : modifiers) {
            if (m != null && m.op() == ModifierOp.FLAT && m.stat() == stat && ctx.matches(m)) {
                sum += m.isRange() ? m.minValue() : m.value();
            }
        }
        return sum;
    }

    private float sumFlatMax(StatType stat, Collection<Modifier> modifiers, ModifierContext ctx) {
        float sum = 0f;
        if (modifiers == null) return 0f;
        for (Modifier m : modifiers) {
            if (m != null && m.op() == ModifierOp.FLAT && m.stat() == stat && ctx.matches(m)) {
                sum += m.isRange() ? m.maxValue() : m.value();
            }
        }
        return sum;
    }

    private boolean matchesStat(StatType modStat, StatType targetStat) {
        if (modStat == targetStat) return true;
        if (modStat == StatType.ALL_ELEMENTAL_RESISTANCES) {
            return targetStat == StatType.FIRE_RESISTANCE
                    || targetStat == StatType.COLD_RESISTANCE
                    || targetStat == StatType.LIGHTNING_RESISTANCE;
        }
        return false;
    }

    private float clampNonNeg(float v) {
        return Math.max(0f, v);
    }
}
