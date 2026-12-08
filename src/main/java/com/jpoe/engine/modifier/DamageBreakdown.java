package com.jpoe.engine.modifier;

/**
 * Deterministic result of evaluating base damage through the full JPoE damage conversion,
 * gain-as-extra, and multi-tag scaling pipeline.
 */
public record DamageBreakdown(
        float physMin, float physMax,
        float fireMin, float fireMax,
        float coldMin, float coldMax,
        float lightningMin, float lightningMax,
        float chaosMin, float chaosMax
) {
    public float totalMin() {
        return physMin + fireMin + coldMin + lightningMin + chaosMin;
    }

    public float totalMax() {
        return physMax + fireMax + coldMax + lightningMax + chaosMax;
    }

    public float elementalMin() {
        return fireMin + coldMin + lightningMin;
    }

    public float elementalMax() {
        return fireMax + coldMax + lightningMax;
    }
}
