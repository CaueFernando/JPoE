package com.jpoe.domain;

import com.jpoe.engine.modifier.ModifierCondition;
import com.jpoe.engine.modifier.ModifierOp;
import com.jpoe.engine.modifier.StatType;
import lombok.Builder;
import lombok.Value;

import java.util.Collections;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Centralized, tier-free affix definition loaded from {@code data/affixes.yml} or {@code data/corruption_implicits.yml}.
 * Value ranges are identical regardless of item level.
 */
@Value
@Builder
public class AffixDefinition {
    String id;
    String name;
    AffixCategory category;
    StatType stat;
    ModifierOp op;
    float minValue;
    float maxValue;
    float secondaryMin;
    float secondaryMax;
    int weight;
    String exclusivityGroup;

    @Builder.Default
    Set<ItemCategory> compatibleCategories = Collections.emptySet();

    @Builder.Default
    ModifierCondition condition = ModifierCondition.ALWAYS;

    @Builder.Default
    Set<SkillTag> requiredTags = Collections.emptySet();

    public boolean isRangeDamage() {
        return secondaryMax > 0f;
    }

    public boolean supportsCategory(ItemCategory cat) {
        return cat != null && (compatibleCategories == null || compatibleCategories.isEmpty() || compatibleCategories.contains(cat));
    }

    /** Rolls an immutable {@link RolledModifier} preserving exact rolled base values within [minValue, maxValue]. */
    public RolledModifier roll() {
        return roll(ThreadLocalRandom.current());
    }

    public RolledModifier roll(java.util.Random rng) {
        if (isRangeDamage()) {
            float lo = rollFloat(rng, minValue, maxValue);
            float hi = Math.max(lo, rollFloat(rng, secondaryMin, secondaryMax));
            return new RolledModifier(
                    id, name, category, stat, op,
                    (lo + hi) * 0.5f, lo, hi,
                    condition, requiredTags, exclusivityGroup
            );
        }
        float val = rollFloat(rng, minValue, maxValue);
        return new RolledModifier(
                id, name, category, stat, op,
                val, 0f, 0f,
                condition, requiredTags, exclusivityGroup
        );
    }

    private float rollFloat(java.util.Random rng, float lo, float hi) {
        if (hi <= lo) return lo;
        float raw = lo + rng.nextFloat() * (hi - lo);
        // Clean rounding: keep 2 decimal places for percentage decimals (< 2.0), integer for flat >= 2.0
        if (hi <= 2.0f) {
            return Math.round(raw * 100f) / 100f;
        }
        return Math.round(raw);
    }
}
