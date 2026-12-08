package com.jpoe.domain;

import com.jpoe.engine.modifier.Modifier;

import java.util.List;

public record PassiveTotals(
        float bonusLife,
        float lifePercent,
        float bonusMana,
        float bonusArmor,
        float bonusLifeRegen,
        float physicalDamagePercent,
        float morePhysicalMultiplier,
        float attackSpeedPercent,
        float moveSpeedPercent,
        float critChanceBonus,
        float critMultiplierBonus,
        float lifeLeechPercent,
        boolean resoluteTechnique,
        boolean bloodMagic,
        boolean vaalPact,
        List<Modifier> modifiers
) {
    public PassiveTotals(
            float bonusLife, float lifePercent, float bonusMana, float bonusArmor,
            float bonusLifeRegen, float physicalDamagePercent, float morePhysicalMultiplier,
            float attackSpeedPercent, float moveSpeedPercent, float critChanceBonus,
            float critMultiplierBonus, float lifeLeechPercent,
            boolean resoluteTechnique, boolean bloodMagic, boolean vaalPact) {
        this(bonusLife, lifePercent, bonusMana, bonusArmor, bonusLifeRegen,
                physicalDamagePercent, morePhysicalMultiplier, attackSpeedPercent,
                moveSpeedPercent, critChanceBonus, critMultiplierBonus, lifeLeechPercent,
                resoluteTechnique, bloodMagic, vaalPact, List.of());
    }

    public static final PassiveTotals EMPTY = new PassiveTotals(
            0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, false, false, false, List.of()
    );
}
