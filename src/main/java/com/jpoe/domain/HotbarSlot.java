package com.jpoe.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Authentic Path of Exile assignable skill bar slots: Left Mouse, Right Mouse, Q, W, E, R.
 */
@Getter
@RequiredArgsConstructor
public enum HotbarSlot {
    LMB("LMB"),
    RMB("RMB"),
    Q("Q"),
    W("W"),
    E("E"),
    R("R");

    private final String label;
}
