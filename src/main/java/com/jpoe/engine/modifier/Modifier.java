package com.jpoe.engine.modifier;

import com.jpoe.domain.SkillTag;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Immutable modifier primitive emitted by equipment, passives, support gems, auras, buffs, and monster mods.
 *
 * Conventions:
 * - For FLAT scalar stats: {@code value} is the flat amount (e.g., +50 Life, +15% Fire Resistance -> 15.0f).
 * - For FLAT damage range stats (e.g., Adds 8 to 14 Fire Damage): {@code minValue} and {@code maxValue} carry the range.
 * - For INCREASED / REDUCED / MORE / LESS: {@code value} is a decimal fraction (e.g., 0.25f = 25%).
 * - For OVERRIDE: {@code value} replaces the final evaluated stat (e.g., 0f for Blood Magic Mana, 1f for CI Life).
 */
public record Modifier(
        StatType stat,
        ModifierOp op,
        float value,
        float minValue,
        float maxValue,
        ModifierCondition condition,
        Set<SkillTag> requiredTags,
        String sourceId
) {
    public Modifier {
        if (stat == null) throw new IllegalArgumentException("Modifier stat cannot be null");
        if (op == null) throw new IllegalArgumentException("Modifier op cannot be null");
        condition = (condition != null) ? condition : ModifierCondition.ALWAYS;
        requiredTags = (requiredTags == null || requiredTags.isEmpty())
                ? Collections.emptySet()
                : Collections.unmodifiableSet(EnumSet.copyOf(requiredTags));
        sourceId = (sourceId != null) ? sourceId : "unknown";
    }

    public boolean isRange() {
        return maxValue > 0f && (minValue > 0f || maxValue > minValue);
    }

    public Modifier scaled(float multiplier) {
        if (op == ModifierOp.OVERRIDE || stat.isMetaAmplification() || stat.isKeystoneFlag()) {
            return this;
        }
        return new Modifier(
                stat,
                op,
                value * multiplier,
                minValue * multiplier,
                maxValue * multiplier,
                condition,
                requiredTags,
                sourceId
        );
    }

    public static Modifier flat(StatType stat, float value, String sourceId) {
        return new Modifier(stat, ModifierOp.FLAT, value, 0f, 0f, ModifierCondition.ALWAYS, Set.of(), sourceId);
    }

    public static Modifier flat(StatType stat, float value, ModifierCondition cond, String sourceId) {
        return new Modifier(stat, ModifierOp.FLAT, value, 0f, 0f, cond, Set.of(), sourceId);
    }

    public static Modifier flatRange(StatType stat, float min, float max, String sourceId) {
        return new Modifier(stat, ModifierOp.FLAT, (min + max) * 0.5f, min, max, ModifierCondition.ALWAYS, Set.of(), sourceId);
    }

    public static Modifier flatRange(StatType stat, float min, float max, Set<SkillTag> tags, String sourceId) {
        return new Modifier(stat, ModifierOp.FLAT, (min + max) * 0.5f, min, max, ModifierCondition.ALWAYS, tags, sourceId);
    }

    public static Modifier increased(StatType stat, float decimalPct, String sourceId) {
        return new Modifier(stat, ModifierOp.INCREASED, decimalPct, 0f, 0f, ModifierCondition.ALWAYS, Set.of(), sourceId);
    }

    public static Modifier increased(StatType stat, float decimalPct, ModifierCondition cond, String sourceId) {
        return new Modifier(stat, ModifierOp.INCREASED, decimalPct, 0f, 0f, cond, Set.of(), sourceId);
    }

    public static Modifier increased(StatType stat, float decimalPct, Set<SkillTag> tags, String sourceId) {
        return new Modifier(stat, ModifierOp.INCREASED, decimalPct, 0f, 0f, ModifierCondition.ALWAYS, tags, sourceId);
    }

    public static Modifier reduced(StatType stat, float decimalPct, String sourceId) {
        return new Modifier(stat, ModifierOp.REDUCED, decimalPct, 0f, 0f, ModifierCondition.ALWAYS, Set.of(), sourceId);
    }

    public static Modifier more(StatType stat, float decimalPct, String sourceId) {
        return new Modifier(stat, ModifierOp.MORE, decimalPct, 0f, 0f, ModifierCondition.ALWAYS, Set.of(), sourceId);
    }

    public static Modifier more(StatType stat, float decimalPct, Set<SkillTag> tags, String sourceId) {
        return new Modifier(stat, ModifierOp.MORE, decimalPct, 0f, 0f, ModifierCondition.ALWAYS, tags, sourceId);
    }

    public static Modifier less(StatType stat, float decimalPct, String sourceId) {
        return new Modifier(stat, ModifierOp.LESS, decimalPct, 0f, 0f, ModifierCondition.ALWAYS, Set.of(), sourceId);
    }

    public static Modifier overrideVal(StatType stat, float value, String sourceId) {
        return new Modifier(stat, ModifierOp.OVERRIDE, value, 0f, 0f, ModifierCondition.ALWAYS, Set.of(), sourceId);
    }

    public static Modifier flag(StatType keystoneStat, String sourceId) {
        return new Modifier(keystoneStat, ModifierOp.FLAT, 1f, 0f, 0f, ModifierCondition.ALWAYS, Set.of(), sourceId);
    }
}
