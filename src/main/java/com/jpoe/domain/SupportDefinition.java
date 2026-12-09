package com.jpoe.domain;

import com.jpoe.engine.modifier.Modifier;
import lombok.Builder;
import lombok.Value;

import java.util.Collections;
import java.util.List;
import java.util.Set;

/**
 * Tag-driven Support Gem definition loaded from {@code data/supports.yml}.
 * Determines compatibility strictly from {@link SkillTag} sets and emits standard {@link Modifier}s.
 */
@Value
@Builder
public class SupportDefinition {
    String id;
    SupportGemType supportType;
    String name;
    String badge;
    GemColor gemColor;
    float manaMultiplier;

    @Builder.Default
    Set<SkillTag> requiredAllTags = Collections.emptySet();

    @Builder.Default
    Set<SkillTag> requiredAnyTags = Collections.emptySet();

    @Builder.Default
    Set<SkillTag> excludedTags = Collections.emptySet();

    @Builder.Default
    List<Modifier> modifiers = Collections.emptyList();

    public boolean isCompatibleWith(Set<SkillTag> skillTags) {
        if (skillTags == null || skillTags.isEmpty()) return false;
        if (excludedTags != null) {
            for (SkillTag ex : excludedTags) {
                if (skillTags.contains(ex)) return false;
            }
        }
        if (requiredAllTags != null) {
            for (SkillTag req : requiredAllTags) {
                if (!skillTags.contains(req)) return false;
            }
        }
        if (requiredAnyTags != null && !requiredAnyTags.isEmpty()) {
            boolean matchedAny = false;
            for (SkillTag req : requiredAnyTags) {
                if (skillTags.contains(req)) {
                    matchedAny = true;
                    break;
                }
            }
            if (!matchedAny) return false;
        }
        return true;
    }
}
