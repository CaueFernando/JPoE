package com.jpoe.engine.modifier;

import com.jpoe.domain.SkillTag;
import lombok.Builder;
import lombok.Value;

import java.util.Collections;
import java.util.Set;

/**
 * Evaluation context capturing active skill tags, equipment stance, aura state, and resource ratios
 * so conditional and tag-scoped modifiers evaluate deterministically.
 */
@Value
@Builder(toBuilder = true)
public class ModifierContext {
    public static final ModifierContext DEFAULT = ModifierContext.builder().build();

    @Builder.Default
    Set<SkillTag> skillTags = Collections.emptySet();

    boolean dualWielding;
    boolean holdingShield;
    boolean twoHanded;
    int activeAuraCount;

    @Builder.Default
    float lifeRatio = 1.0f;

    @Builder.Default
    float energyShieldRatio = 1.0f;

    @Builder.Default
    String mainHandCategory = "";

    @Builder.Default
    String offHandCategory = "";

    public boolean matches(Modifier mod) {
        if (mod == null) return false;
        if (!matchesCondition(mod.condition())) return false;
        if (!mod.requiredTags().isEmpty()) {
            if (skillTags == null || skillTags.isEmpty()) return false;
            for (SkillTag tag : mod.requiredTags()) {
                if (!skillTags.contains(tag)) return false;
            }
        }
        return true;
    }

    private boolean matchesCondition(ModifierCondition cond) {
        return switch (cond) {
            case ALWAYS -> true;
            case WHILE_DUAL_WIELDING -> dualWielding;
            case WHILE_HOLDING_SHIELD -> holdingShield;
            case WHILE_TWO_HANDED -> twoHanded;
            case WITH_ACTIVE_AURA -> activeAuraCount > 0;
            case ON_FULL_LIFE -> lifeRatio >= 0.999f;
            case ON_LOW_LIFE -> lifeRatio <= 0.50f;
            case ON_FULL_ENERGY_SHIELD -> energyShieldRatio >= 0.999f;
            case WITH_SWORD -> hasWeaponFamily("SWORD");
            case WITH_AXE -> hasWeaponFamily("AXE");
            case WITH_MACE -> hasWeaponFamily("MACE");
            case WITH_DAGGER -> hasWeaponFamily("DAGGER");
            case WITH_BOW -> hasWeaponFamily("BOW");
            case WITH_WAND -> hasWeaponFamily("WAND");
            case WITH_STAFF -> hasWeaponFamily("STAFF");
        };
    }

    private boolean hasWeaponFamily(String token) {
        return (mainHandCategory != null && mainHandCategory.contains(token))
                || (offHandCategory != null && offHandCategory.contains(token));
    }
}
