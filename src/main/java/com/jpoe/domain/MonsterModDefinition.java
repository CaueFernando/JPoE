package com.jpoe.domain;

import lombok.Builder;
import lombok.Value;

/**
 * Data-driven Magic/Rare monster modifier loaded from {@code data/monster_mods.yml}.
 */
@Value
@Builder
public class MonsterModDefinition {
    String id;
    String name;
    float lifeMultiplier;
    float damageMultiplier;
    float speedMultiplier;
    float xpBonus;
}
