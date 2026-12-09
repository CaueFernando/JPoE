package com.jpoe.domain;

import com.jpoe.engine.modifier.Modifier;
import com.jpoe.engine.modifier.ModifierCondition;
import com.jpoe.engine.modifier.ModifierOp;
import com.jpoe.engine.modifier.StatType;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Immutable rolled modifier instance stored on an {@link Item}.
 * ALWAYS preserves its original {@code baseValue} (and {@code baseMin}/{@code baseMax} for range mods)
 * while effective values are computed dynamically via {@link ItemModifierEvaluator}.
 */
public record RolledModifier(
        String affixId,
        String name,
        AffixCategory category,
        StatType stat,
        ModifierOp op,
        float baseValue,
        float baseMin,
        float baseMax,
        ModifierCondition condition,
        Set<SkillTag> requiredTags,
        String exclusivityGroup
) {
    public RolledModifier {
        if (category == null) category = AffixCategory.PREFIX;
        if (condition == null) condition = ModifierCondition.ALWAYS;
        requiredTags = (requiredTags == null || requiredTags.isEmpty())
                ? Collections.emptySet()
                : Collections.unmodifiableSet(EnumSet.copyOf(requiredTags));
    }

    public boolean isRange() {
        return baseMax > 0f && (baseMin > 0f || baseMax > baseMin);
    }

    public boolean isAmplifiable() {
        return (category == AffixCategory.PREFIX || category == AffixCategory.SUFFIX)
                && !stat.isMetaAmplification()
                && !stat.isKeystoneFlag()
                && op != ModifierOp.OVERRIDE;
    }

    public float effectiveValue(float scaleFactor) {
        if (!isAmplifiable()) return baseValue;
        return baseValue * scaleFactor;
    }

    public float effectiveMin(float scaleFactor) {
        if (!isAmplifiable()) return baseMin;
        return baseMin * scaleFactor;
    }

    public float effectiveMax(float scaleFactor) {
        if (!isAmplifiable()) return baseMax;
        return baseMax * scaleFactor;
    }

    public Modifier toModifier(float scaleFactor, String sourceId) {
        float effScale = isAmplifiable() ? scaleFactor : 1.0f;
        return new Modifier(
                stat,
                op,
                baseValue * effScale,
                baseMin * effScale,
                baseMax * effScale,
                condition,
                requiredTags,
                sourceId
        );
    }

    public String formatLine(float scaleFactor, boolean showOriginal) {
        float s = isAmplifiable() ? scaleFactor : 1.0f;
        String effStr = formatCore(baseValue * s, baseMin * s, baseMax * s);
        if (showOriginal && Math.abs(s - 1.0f) > 0.001f) {
            String origVal = isRange()
                    ? String.format("%.0f-%.0f", baseMin, baseMax)
                    : formatNumberOnly(baseValue);
            return effStr + "  [base: " + origVal + "]";
        }
        return effStr;
    }

    private String formatCore(float val, float lo, float hi) {
        if (stat == StatType.PREFIX_MODIFIER_EFFECT) {
            return String.format("%d%% increased Effect of Prefix Modifiers", Math.round(val * 100f));
        }
        if (stat == StatType.SUFFIX_MODIFIER_EFFECT) {
            return String.format("%d%% increased Effect of Suffix Modifiers", Math.round(val * 100f));
        }
        if (isRange()) {
            return String.format("Adds %d to %d %s", Math.round(lo), Math.round(hi), prettyStatName(stat));
        }
        if (op == ModifierOp.INCREASED || op == ModifierOp.REDUCED || op == ModifierOp.MORE || op == ModifierOp.LESS) {
            String verb = switch (op) {
                case INCREASED -> "increased";
                case REDUCED -> "reduced";
                case MORE -> "more";
                case LESS -> "less";
                default -> "increased";
            };
            return String.format("%d%% %s %s", Math.round(val * 100f), verb, prettyStatName(stat));
        }
        if (stat == StatType.FIRE_RESISTANCE || stat == StatType.COLD_RESISTANCE
                || stat == StatType.LIGHTNING_RESISTANCE || stat == StatType.CHAOS_RESISTANCE
                || stat == StatType.ALL_ELEMENTAL_RESISTANCES
                || stat == StatType.MAX_FIRE_RESISTANCE || stat == StatType.MAX_COLD_RESISTANCE
                || stat == StatType.MAX_LIGHTNING_RESISTANCE || stat == StatType.MAX_CHAOS_RESISTANCE
                || stat == StatType.BLOCK_CHANCE) {
            return String.format("+%d%% to %s", Math.round(val), prettyStatName(stat));
        }
        if (stat == StatType.CRIT_CHANCE || stat == StatType.CRIT_MULTIPLIER
                || stat == StatType.LIFE_LEECH || stat == StatType.MANA_LEECH
                || stat == StatType.PHYS_TO_FIRE_CONVERSION || stat == StatType.PHYS_TO_COLD_CONVERSION
                || stat == StatType.PHYS_TO_LIGHTNING_CONVERSION || stat == StatType.PHYS_TO_CHAOS_CONVERSION) {
            return String.format("+%d%% to %s", Math.round(val * 100f), prettyStatName(stat));
        }
        if (stat == StatType.LIFE_REGEN || stat == StatType.MANA_REGEN || stat == StatType.ENERGY_SHIELD_REGEN) {
            return String.format("+%.1f %s per second", val, prettyStatName(stat));
        }
        return String.format("+%d to %s", Math.round(val), prettyStatName(stat));
    }

    private String formatNumberOnly(float val) {
        if (op == ModifierOp.INCREASED || op == ModifierOp.REDUCED || op == ModifierOp.MORE || op == ModifierOp.LESS
                || stat == StatType.CRIT_CHANCE || stat == StatType.CRIT_MULTIPLIER || stat == StatType.LIFE_LEECH) {
            return Math.round(val * 100f) + "%";
        }
        if (stat == StatType.FIRE_RESISTANCE || stat == StatType.COLD_RESISTANCE
                || stat == StatType.LIGHTNING_RESISTANCE || stat == StatType.CHAOS_RESISTANCE
                || stat == StatType.ALL_ELEMENTAL_RESISTANCES || stat == StatType.BLOCK_CHANCE) {
            return "+" + Math.round(val) + "%";
        }
        return "+" + Math.round(val);
    }

    private static String prettyStatName(StatType st) {
        return switch (st) {
            case MAX_LIFE -> "Maximum Life";
            case MAX_MANA -> "Maximum Mana";
            case MAX_ENERGY_SHIELD -> "Maximum Energy Shield";
            case ARMOUR -> "Armour";
            case EVASION -> "Evasion Rating";
            case BLOCK_CHANCE -> "Chance to Block";
            case FIRE_RESISTANCE -> "Fire Resistance";
            case COLD_RESISTANCE -> "Cold Resistance";
            case LIGHTNING_RESISTANCE -> "Lightning Resistance";
            case CHAOS_RESISTANCE -> "Chaos Resistance";
            case ALL_ELEMENTAL_RESISTANCES -> "All Elemental Resistances";
            case MAX_FIRE_RESISTANCE -> "Maximum Fire Resistance";
            case MAX_COLD_RESISTANCE -> "Maximum Cold Resistance";
            case MAX_LIGHTNING_RESISTANCE -> "Maximum Lightning Resistance";
            case MAX_CHAOS_RESISTANCE -> "Maximum Chaos Resistance";
            case STRENGTH -> "Strength";
            case DEXTERITY -> "Dexterity";
            case INTELLIGENCE -> "Intelligence";
            case PHYSICAL_DAMAGE -> "Physical Damage";
            case FIRE_DAMAGE -> "Fire Damage";
            case COLD_DAMAGE -> "Cold Damage";
            case LIGHTNING_DAMAGE -> "Lightning Damage";
            case CHAOS_DAMAGE -> "Chaos Damage";
            case ELEMENTAL_DAMAGE -> "Elemental Damage";
            case MELEE_DAMAGE -> "Melee Damage";
            case SPELL_DAMAGE -> "Spell Damage";
            case PROJECTILE_DAMAGE -> "Projectile Damage";
            case ATTACK_SPEED -> "Attack Speed";
            case CAST_SPEED -> "Cast Speed";
            case CRIT_CHANCE -> "Critical Strike Chance";
            case CRIT_MULTIPLIER -> "Critical Strike Multiplier";
            case MOVEMENT_SPEED -> "Movement Speed";
            case AREA_OF_EFFECT -> "Area of Effect";
            case PROJECTILE_COUNT -> "Additional Projectiles";
            case PROJECTILE_SPEED -> "Projectile Speed";
            case SKILL_DURATION -> "Skill Effect Duration";
            case AURA_EFFECT -> "Effect of Auras";
            case AURA_AREA -> "Area of Effect of Auras";
            case LIFE_REGEN -> "Life Regenerated";
            case MANA_REGEN -> "Mana Regeneration Rate";
            case ENERGY_SHIELD_REGEN -> "Energy Shield Regenerated";
            case LIFE_LEECH -> "Damage Leeched as Life";
            case MANA_LEECH -> "Damage Leeched as Mana";
            case PHYS_TO_FIRE_CONVERSION -> "Physical Converted to Fire";
            case PHYS_TO_COLD_CONVERSION -> "Physical Converted to Cold";
            case PHYS_TO_LIGHTNING_CONVERSION -> "Physical Converted to Lightning";
            case PHYS_TO_CHAOS_CONVERSION -> "Physical Converted to Chaos";
            default -> st.name().replace('_', ' ');
        };
    }
}
