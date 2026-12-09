package com.jpoe.domain;

import lombok.Builder;
import lombok.Value;

import java.util.Collections;
import java.util.List;

/**
 * Data-driven Unique Item definition loaded from {@code data/unique_items.yml}.
 * Every Unique has curated fixed modifiers, baseId, iconKey, and flavor text — zero Java hardcoding!
 */
@Value
@Builder
public class UniqueItemDefinition {
    String id;
    String name;
    String baseId;
    String iconKey;
    int requiredLevel;
    int itemLevel;
    String flavorText;

    @Builder.Default
    List<RolledModifier> fixedModifiers = Collections.emptyList();
}
