package com.jpoe.domain;

import lombok.Builder;
import lombok.Value;

/**
 * Runtime representation of an area with progression logic.
 */
@Value
@Builder(toBuilder = true)
public class Area {
    String id;
    String name;
    int act;
    int monsterLevel;
    float magicChance;
    float rareChance;
    float lootQuantityMultiplier;
    String bossName;
    String nextAreaId;
    
    // Runtime properties
    boolean visited;
    boolean cleared;
}