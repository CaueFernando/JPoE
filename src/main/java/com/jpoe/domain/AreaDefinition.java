package com.jpoe.domain;

import lombok.Builder;
import lombok.Value;

/**
 * Data-driven Area definition loaded from {@code data/areas.yml}.
 */
@Value
@Builder
public class AreaDefinition {
    String id;
    String name;
    int act;
    int monsterLevel;
    float magicChance;
    float rareChance;
    float lootQuantityMultiplier;
    String bossName;
    String nextAreaId;
    boolean safeZone;
}
