package com.jpoe.domain;

import com.badlogic.gdx.graphics.Color;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ItemRarity {
    NORMAL("Normal", new Color(0.84f, 0.84f, 0.84f, 1f), new Color(0.14f, 0.14f, 0.16f, 0.90f)),
    MAGIC("Magic", new Color(0.53f, 0.53f, 1.00f, 1f), new Color(0.08f, 0.10f, 0.24f, 0.92f)),
    RARE("Rare", new Color(1.00f, 1.00f, 0.47f, 1f), new Color(0.22f, 0.18f, 0.05f, 0.94f)),
    UNIQUE("Unique", new Color(0.69f, 0.38f, 0.15f, 1f), new Color(0.24f, 0.11f, 0.04f, 0.95f)),
    SKILL_GEM("Skill Gem", new Color(0.11f, 0.72f, 0.65f, 1f), new Color(0.04f, 0.18f, 0.18f, 0.95f)),
    CURRENCY("Currency", new Color(0.84f, 0.72f, 0.50f, 1f), new Color(0.18f, 0.15f, 0.09f, 0.94f));

    private final String displayName;
    private final Color textColor;
    private final Color backgroundColor;
}
