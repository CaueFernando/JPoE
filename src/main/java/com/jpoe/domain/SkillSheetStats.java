package com.jpoe.domain;

import java.util.List;

/**
 * Live Path of Exile Character Sheet Offence calculation for a single skill.
 */
public record SkillSheetStats(
        SkillType skill,
        boolean available,
        float estimatedDps,
        float totalMin,
        float totalMax,
        float physMin,
        float physMax,
        float fireMin,
        float fireMax,
        float coldMin,
        float coldMax,
        float lightningMin,
        float lightningMax,
        float chaosMin,
        float chaosMax,
        float attacksPerSecond,
        float critChance,
        float critMultiplier,
        float aoeRadiusPercent,
        float lifeLeechPercent,
        float manaCost,
        List<SupportGemType> linkedSupports
) {
    public float elementalMin() {
        return fireMin + coldMin + lightningMin;
    }

    public float elementalMax() {
        return fireMax + coldMax + lightningMax;
    }
}
