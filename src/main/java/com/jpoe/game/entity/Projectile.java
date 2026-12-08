package com.jpoe.game.entity;

import com.badlogic.gdx.graphics.Color;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class Projectile {
    private float x;
    private float y;
    private float vx;
    private float vy;
    private float radius;
    private float minDamage;
    private float maxDamage;
    private float lifeTimer;
    private Color color;
    private boolean alive = true;

    public Projectile(float x, float y, float vx, float vy, float radius, float minDamage, float maxDamage, float lifeTimer, Color color) {
        this.x = x;
        this.y = y;
        this.vx = vx;
        this.vy = vy;
        this.radius = radius;
        this.minDamage = minDamage;
        this.maxDamage = maxDamage;
        this.lifeTimer = lifeTimer;
        this.color = color;
    }
}
