package com.jpoe.game.entity;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum EnemyType {
    HUNGRY_CORPSE("Hungry Corpse", false),
    SAND_SPITTER("Sand Spitter", false),
    HILLOCK("Hillock, The Blacksmith", true);

    private final String displayName;
    private final boolean boss;
}
