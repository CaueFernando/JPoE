package com.jpoe.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Monster rarity tiers controlling stat scaling, modifier count, XP bonus, and dropped Item Level bonus.
 */
@Getter
@RequiredArgsConstructor
public enum MonsterRarity {
    NORMAL("Normal", 1.0f, 1.0f, 1.0f, 0, 0),
    MAGIC("Magic", 1.65f, 1.22f, 1.85f, 1, 1),
    RARE("Rare", 2.80f, 1.48f, 3.40f, 3, 2),
    UNIQUE_BOSS("Unique Boss", 4.50f, 1.75f, 6.00f, 0, 2);

    private final String displayName;
    private final float lifeMultiplier;
    private final float damageMultiplier;
    private final float xpMultiplier;
    private final int monsterModCount;
    private final int itemLevelBonus;
}
