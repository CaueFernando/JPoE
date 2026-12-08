package com.jpoe.engine.modifier;

/**
 * Standard Path of Exile / JPoE modifier operations evaluated in deterministic order:
 * OVERRIDE > (base + sum(FLAT)) * max(0, 1 + sum(INCREASED) - sum(REDUCED)) * prod(1 + MORE) * prod(max(0, 1 - LESS)).
 */
public enum ModifierOp {
    FLAT,
    INCREASED,
    REDUCED,
    MORE,
    LESS,
    OVERRIDE
}
