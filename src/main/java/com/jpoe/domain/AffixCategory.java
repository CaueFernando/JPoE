package com.jpoe.domain;

/**
 * Classification of modifiers attached to an Item.
 * Amplification implicits (PREFIX_MODIFIER_EFFECT / SUFFIX_MODIFIER_EFFECT) apply ONLY
 * to explicit PREFIX or SUFFIX modifiers — NEVER to IMPLICIT, CORRUPTION_IMPLICIT, or themselves.
 */
public enum AffixCategory {
    IMPLICIT,
    PREFIX,
    SUFFIX,
    CORRUPTION_IMPLICIT,
    UNIQUE_EXPLICIT
}
