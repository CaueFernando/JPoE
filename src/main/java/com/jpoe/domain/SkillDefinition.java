package com.jpoe.domain;

import lombok.Builder;
import lombok.Value;

import java.util.Collections;
import java.util.Set;

/**
 * Data-driven active skill definition loaded from {@code data/skills.yml}.
 */
@Value
@Builder
public class SkillDefinition {
    String id;
    SkillType skillType;
    String name;
    GemColor gemColor;
    float manaCost;
    float baseCooldown;
    float damageMultiplier;
    float baseRadius;
    float baseDuration;
    int baseProjectiles;

    @Builder.Default
    Set<SkillTag> tags = Collections.emptySet();
}
