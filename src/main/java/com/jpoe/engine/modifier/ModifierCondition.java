package com.jpoe.engine.modifier;

/**
 * Conditional activation predicates for modifiers across equipment, passives, and auras.
 */
public enum ModifierCondition {
    ALWAYS,
    WHILE_DUAL_WIELDING,
    WHILE_HOLDING_SHIELD,
    WHILE_TWO_HANDED,
    WITH_ACTIVE_AURA,
    ON_FULL_LIFE,
    ON_LOW_LIFE,
    ON_FULL_ENERGY_SHIELD,
    WITH_SWORD,
    WITH_AXE,
    WITH_MACE,
    WITH_DAGGER,
    WITH_BOW,
    WITH_WAND,
    WITH_STAFF
}
