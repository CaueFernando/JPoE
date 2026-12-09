package com.jpoe.domain;

import lombok.Builder;
import lombok.Value;

import java.util.Collections;
import java.util.List;

/**
 * Data-driven base equipment definition loaded from {@code data/item_bases.yml}.
 */
@Value
@Builder
public class ItemBaseDefinition {
    String id;
    String name;
    ItemCategory category;
    String iconKey;
    int gridWidth;
    int gridHeight;
    int requiredLevel;
    int reqStr;
    int reqDex;
    int reqInt;
    float baseMinDamage;
    float baseMaxDamage;
    float baseAttackSpeed;
    float baseCritChance;
    float baseArmour;
    float baseEvasion;
    float baseEnergyShield;
    float baseBlockChance;
    float baseFocus;
    int maxSockets;

    @Builder.Default
    List<RolledModifier> naturalImplicits = Collections.emptyList();
}
