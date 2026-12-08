package com.jpoe.game.world;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MapProp {

    public enum Kind {
        ROCK,
        SHIPWRECK,
        BRAZIER,
        DYING_EXILE,
        CHEST,
        IRON_GATE
    }

    private final Kind kind;
    private final float x;
    private final float y;
    private final float drawWidth;
    private final float drawHeight;
    private final float collisionRadius;
    private final boolean solid;
    private boolean opened;

    public MapProp(Kind kind, float x, float y, float drawWidth, float drawHeight, float collisionRadius, boolean solid) {
        this.kind = kind;
        this.x = x;
        this.y = y;
        this.drawWidth = drawWidth;
        this.drawHeight = drawHeight;
        this.collisionRadius = collisionRadius;
        this.solid = solid;
    }
}
