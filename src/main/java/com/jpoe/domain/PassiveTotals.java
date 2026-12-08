package com.jpoe.domain;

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
        boolean vaalPact
) {
    public static final PassiveTotals EMPTY = new PassiveTotals(
            0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, false, false, false
    );
}
