package com.jpoe.domain;

import com.jpoe.engine.modifier.Modifier;
import com.jpoe.engine.modifier.StatType;
import lombok.Builder;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Getter
@Builder
public class PassiveNode {
    private final String id;
    private final String name;
    private final PassiveNodeType type;

    /** Optional thematic cluster identifier (e.g. "marauder_life", "fire_mastery", "aura_sovereignty"). */
    @Builder.Default
    private final String cluster = "core";

    /** Normalized coordinates relative to the passive tree canvas center. */
    private final float nx;
    private final float ny;

    private final List<String> neighbors;
    private final List<String> descriptionLines;

    /** Unified Modifier Engine payload (used by data-driven YAML passive tree nodes). */
    @Builder.Default
    private final List<Modifier> modifiers = List.of();

    // Legacy typed fields (automatically converted to Modifiers so existing builders remain 100% compatible)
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

    /**
     * Emits all modifiers contributed by this passive node into the unified Modifier Engine.
     */
    public List<Modifier> toModifiers() {
        if (modifiers != null && !modifiers.isEmpty()) {
            return modifiers;
        }
        String src = "passive:" + id;
        List<Modifier> list = new ArrayList<>();
        if (bonusLife != 0f) list.add(Modifier.flat(StatType.MAX_LIFE, bonusLife, src));
        if (lifePercent != 0f) list.add(Modifier.increased(StatType.MAX_LIFE, lifePercent, src));
        if (bonusMana != 0f) list.add(Modifier.flat(StatType.MAX_MANA, bonusMana, src));
        if (bonusArmor != 0f) list.add(Modifier.flat(StatType.ARMOUR, bonusArmor, src));
        if (bonusLifeRegen != 0f) list.add(Modifier.flat(StatType.LIFE_REGEN, bonusLifeRegen, src));
        if (physicalDamagePercent != 0f) list.add(Modifier.increased(StatType.PHYSICAL_DAMAGE, physicalDamagePercent, src));
        if (morePhysicalMultiplier != 0f) list.add(Modifier.more(StatType.PHYSICAL_DAMAGE, morePhysicalMultiplier, Set.of(), src));
        if (attackSpeedPercent != 0f) list.add(Modifier.increased(StatType.ATTACK_SPEED, attackSpeedPercent, src));
        if (moveSpeedPercent != 0f) list.add(Modifier.increased(StatType.MOVEMENT_SPEED, moveSpeedPercent, src));
        if (critChanceBonus != 0f) list.add(Modifier.flat(StatType.CRIT_CHANCE, critChanceBonus, src));
        if (critMultiplierBonus != 0f) list.add(Modifier.flat(StatType.CRIT_MULTIPLIER, critMultiplierBonus, src));
        if (lifeLeechPercent != 0f) list.add(Modifier.flat(StatType.LIFE_LEECH, lifeLeechPercent, src));
        if (resoluteTechnique) list.add(Modifier.flag(StatType.RESOLUTE_TECHNIQUE, src));
        if (bloodMagic) list.add(Modifier.flag(StatType.BLOOD_MAGIC, src));
        if (vaalPact) list.add(Modifier.flag(StatType.VAAL_PACT, src));
        return list;
    }
}
