package com.jpoe.domain;

import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
public class PassiveNode {
    private final String id;
    private final String name;
    private final PassiveNodeType type;

    /** Normalized coordinates in [-1..1] relative to the passive tree canvas center. */
    private final float nx;
    private final float ny;

    private final List<String> neighbors;
    private final List<String> descriptionLines;

    private final float bonusLife;
    private final float lifePercent;
    private final float bonusMana;
    private final float bonusArmor;
    private final float bonusLifeRegen;
    private final float physicalDamagePercent;
    private final float morePhysicalMultiplier;
    private final float attackSpeedPercent;
    private final float moveSpeedPercent;
    private final float critChanceBonus;
    private final float critMultiplierBonus;
    private final float lifeLeechPercent;

    private final boolean resoluteTechnique;
    private final boolean bloodMagic;
    private final boolean vaalPact;
}
