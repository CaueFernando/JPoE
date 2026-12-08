package com.jpoe.domain;

import com.badlogic.gdx.graphics.Color;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum GemColor {
    RED("R", "Strength", new Color(0.92f, 0.24f, 0.20f, 1f), new Color(0.32f, 0.06f, 0.06f, 0.96f)),
    GREEN("G", "Dexterity", new Color(0.26f, 0.88f, 0.38f, 1f), new Color(0.06f, 0.26f, 0.10f, 0.96f)),
    BLUE("B", "Intelligence", new Color(0.34f, 0.62f, 1.0f, 1f), new Color(0.08f, 0.16f, 0.36f, 0.96f));

    private final String code;
    private final String attributeName;
    private final Color ringColor;
    private final Color fillColor;
}
