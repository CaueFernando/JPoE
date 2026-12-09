package com.jpoe.domain;

import com.jpoe.engine.modifier.Modifier;
import lombok.Builder;
import lombok.Value;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Data-driven Aura definition loaded from {@code data/auras.yml}.
 * Uses strictly FLAT mana reservation (no % reservation, no reservation efficiency).
 * Designed to scale via {@code AURA_EFFECT} & {@code AURA_AREA} and share cleanly across LAN party members.
 */
@Value
@Builder
public class AuraDefinition {
    String id;
    String name;
    GemColor gemColor;
    float flatManaReservation;
    float baseRadius;
    String description;

    @Builder.Default
    Set<SkillTag> tags = Collections.emptySet();

    @Builder.Default
    List<Modifier> modifiers = Collections.emptyList();

    /**
     * Produces aura modifiers scaled by the caster's {@code auraEffectMultiplier} (1.0 + AURA_EFFECT).
     */
    public List<Modifier> buildScaledModifiers(float auraEffectMultiplier, String casterSourceId) {
        float scale = Math.max(0.1f, auraEffectMultiplier);
        List<Modifier> out = new ArrayList<>(modifiers.size());
        for (Modifier m : modifiers) {
            Modifier scaled = m.scaled(scale);
            out.add(new Modifier(
                    scaled.stat(), scaled.op(), scaled.value(), scaled.minValue(), scaled.maxValue(),
                    scaled.condition(), scaled.requiredTags(),
                    "aura:" + id + ":" + casterSourceId
            ));
        }
        return out;
    }

    public float computeEffectiveRadius(float auraAreaMultiplier) {
        return baseRadius * Math.max(0.25f, auraAreaMultiplier);
    }
}
