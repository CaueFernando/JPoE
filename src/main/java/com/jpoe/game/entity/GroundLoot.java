package com.jpoe.game.entity;

import com.jpoe.domain.Item;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class GroundLoot {
    private final Item item;
    private float x;
    private float y;
    private float vx;
    private float vy;
    private float z;
    private float vz;
    private float age;
    private boolean pickedUp;

    // Screen-space label bounds updated each frame for click detection
    private float labelScreenX;
    private float labelScreenY;
    private float labelScreenW;
    private float labelScreenH;
    private boolean hovered;

    public GroundLoot(Item item, float x, float y, float scatterVx, float scatterVy) {
        this.item = item;
        this.x = x;
        this.y = y;
        this.vx = scatterVx;
        this.vy = scatterVy;
        this.z = 12f;
        this.vz = 155f + (float) Math.random() * 75f;
    }

    public void update(float dt) {
        age += dt;
        if (z > 0f || vz > 0f) {
            x += vx * dt;
            y += vy * dt;
            z += vz * dt;
            vz -= 520f * dt;
            if (z <= 0f) {
                z = 0f;
                if (Math.abs(vz) > 45f) {
                    vz = -vz * 0.35f;
                    vx *= 0.45f;
                    vy *= 0.45f;
                } else {
                    vz = 0f;
                    vx = 0f;
                    vy = 0f;
                }
            }
        }
    }
}
