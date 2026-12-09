package com.jpoe.domain;

import lombok.Builder;
import lombok.Value;

import java.util.Collections;
import java.util.Set;

/**
 * Fully data-driven active skill definition loaded from individual JSON files
 * under {@code src/main/resources/data/skills/<id>.json}.
 * Any title, description, class affinity, unlock level, NPC price, or combat behavior
 * balance tweak (buff/nerf) can be changed directly in JSON without modifying Java code!
 */
@Value
@Builder
public class SkillDefinition {
    String id;
    SkillType skillType;
    String name;
    String subtitle;
    String description;
    String iconPath;
    GemColor gemColor;
    CharacterClass preferredClass;
    boolean starterForPreferredClass;
    int unlockLevel;
    int npcPrice;
    String hotkey;

    // Combat behavior parameters (from JSON "behavior" block)
    String behaviorKind;
    float manaCost;
    float baseCooldown;
    float damageMultiplier;
    float range;
    float baseRadius;
    float arcDegrees;
    float knockback;
    int hitCount;
    int baseProjectiles;
    float projectileSpeed;
    boolean piercing;
    int bounces;
    float baseDuration;
    float dashDistance;
    float stunDuration;
    float chillDuration;
    float poisonDuration;
    float critBonusChance;
    float physToChaosConversion;
    boolean randomElementalConversion;
    float spellBaseDamageMin;
    float spellBaseDamageMax;
    String spellDamageType;

    @Builder.Default
    Set<SkillTag> tags = Collections.emptySet();
}
