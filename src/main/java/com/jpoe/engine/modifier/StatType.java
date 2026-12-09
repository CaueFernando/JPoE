package com.jpoe.engine.modifier;

/**
 * Centralized catalog of all character, combat, defensive, aura, conversion,
 * and keystone rule stats evaluated by the shared {@link ModifierEngine}.
 */
public enum StatType {
    // Core Attributes
    STRENGTH,
    DEXTERITY,
    INTELLIGENCE,

    // Resource Pools & Recovery
    MAX_LIFE,
    MAX_MANA,
    MAX_ENERGY_SHIELD,
    LIFE_REGEN,
    MANA_REGEN,
    ENERGY_SHIELD_REGEN,
    LIFE_LEECH,
    MANA_LEECH,

    // Defences & Resistances
    ARMOUR,
    EVASION,
    BLOCK_CHANCE,
    FIRE_RESISTANCE,
    COLD_RESISTANCE,
    LIGHTNING_RESISTANCE,
    CHAOS_RESISTANCE,
    ALL_ELEMENTAL_RESISTANCES,
    MAX_FIRE_RESISTANCE,
    MAX_COLD_RESISTANCE,
    MAX_LIGHTNING_RESISTANCE,
    MAX_CHAOS_RESISTANCE,

    // Damage & Scaling
    PHYSICAL_DAMAGE,
    FIRE_DAMAGE,
    COLD_DAMAGE,
    LIGHTNING_DAMAGE,
    CHAOS_DAMAGE,
    ELEMENTAL_DAMAGE,
    MELEE_DAMAGE,
    SPELL_DAMAGE,
    PROJECTILE_DAMAGE,
    ALL_DAMAGE,

    // Speed, Crit & Utility
    ATTACK_SPEED,
    CAST_SPEED,
    CRIT_CHANCE,
    CRIT_MULTIPLIER,
    MOVEMENT_SPEED,
    AREA_OF_EFFECT,
    PROJECTILE_SPEED,
    PROJECTILE_COUNT,
    PROJECTILE_PIERCE,
    PROJECTILE_CHAIN,
    SKILL_DURATION,

    // Damage Conversion & Extra Damage (values as decimals: 0.50 = 50%)
    PHYS_TO_FIRE_CONVERSION,
    PHYS_TO_COLD_CONVERSION,
    PHYS_TO_LIGHTNING_CONVERSION,
    PHYS_TO_CHAOS_CONVERSION,
    LIGHTNING_TO_COLD_CONVERSION,
    COLD_TO_FIRE_CONVERSION,
    FIRE_TO_CHAOS_CONVERSION,
    PHYS_AS_EXTRA_FIRE,
    PHYS_AS_EXTRA_COLD,
    PHYS_AS_EXTRA_LIGHTNING,
    PHYS_AS_EXTRA_CHAOS,
    ELEMENTAL_AS_EXTRA_CHAOS,

    // Auras (Flat Mana Reservation builds)
    AURA_EFFECT,
    AURA_AREA,

    // Skill Codex Focus Budget (grows mainly via equipment progression + modest character base)
    FOCUS,

    // Local Item Meta-Amplification (NEVER amplified recursively!)
    PREFIX_MODIFIER_EFFECT,
    SUFFIX_MODIFIER_EFFECT,

    // Keystone & Rule Override Flags (value >= 1.0 means active)
    RESOLUTE_TECHNIQUE,
    BLOOD_MAGIC,
    VAAL_PACT,
    CHAOS_INOCULATION,
    IRON_REFLEXES,
    ACROBATICS,
    MIND_OVER_MATTER,
    ZEALOTS_OATH,
    ELEMENTAL_OVERLOAD,
    POINT_BLANK,
    UNWAVERING_STANCE,
    AURA_SOVEREIGN;

    public boolean isMetaAmplification() {
        return this == PREFIX_MODIFIER_EFFECT || this == SUFFIX_MODIFIER_EFFECT;
    }

    public boolean isKeystoneFlag() {
        return ordinal() >= RESOLUTE_TECHNIQUE.ordinal();
    }
}
