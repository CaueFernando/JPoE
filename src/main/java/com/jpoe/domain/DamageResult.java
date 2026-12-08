package com.jpoe.domain;

public record DamageResult(float amount, float physicalAmount, float elementalAmount, boolean critical) {
    public DamageResult(float amount, boolean critical) {
        this(amount, amount, 0f, critical);
    }

    public boolean hasElementalDamage() {
        return elementalAmount > 0.5f;
    }
}
