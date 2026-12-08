package com.jpoe.game.world;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.jpoe.game.assets.GameAssets;
import lombok.Getter;

import java.util.ArrayList;
import java.util.List;

/**
 * The Twilight Strand coastal beach map:
 * - Southern animated stormy ocean with rolling foam & dark wet shoreline
 * - Northern weathered cliff wall
 * - Landmarks: Dying Exile at spawn, Shipwreck & Cache mid-beach, Braziers, Lioneye's Watch Iron Gate
 */
@Getter
public class TwilightStrandMap {

    public static final float WORLD_WIDTH = 4450f;
    public static final float WORLD_HEIGHT = 1120f;

    private final List<MapProp> props = new ArrayList<>();
    private MapProp shipwreckChest;
    private MapProp ironGate;
    private MapProp dyingExile;

    public TwilightStrandMap() {
        buildProps();
    }

    private void buildProps() {
        props.clear();

        // Spawn landmark: Dying Exile & flickering coastal brazier
        dyingExile = new MapProp(MapProp.Kind.DYING_EXILE, 340f, 445f, 84f, 64f, 18f, false);
        props.add(dyingExile);
        props.add(new MapProp(MapProp.Kind.BRAZIER, 240f, 540f, 52f, 84f, 18f, true));

        // Coastal rocks along north cliff wall and scattered obstacles
        float[][] rocks = {
                {460, 790, 118}, {760, 815, 130}, {1140, 840, 140}, {1480, 825, 124},
                {1940, 855, 145}, {2380, 835, 130}, {2840, 845, 138}, {3260, 860, 140},
                {3740, 880, 150}, {4100, 865, 145},
                // Mid-beach tactical rocks (give cover vs Sand Spitters)
                {980, 560, 88}, {1820, 490, 92}, {2520, 620, 96}, {3140, 520, 90}
        };
        for (float[] r : rocks) {
            props.add(new MapProp(MapProp.Kind.ROCK, r[0], r[1], r[2], r[2] * 0.82f, r[2] * 0.34f, true));
        }

        // Mid-beach iconic Shipwreck + Cache Chest (holds Leap Slam Skill Gem!)
        props.add(new MapProp(MapProp.Kind.SHIPWRECK, 1580f, 340f, 320f, 270f, 66f, true));
        shipwreckChest = new MapProp(MapProp.Kind.CHEST, 1690f, 465f, 76f, 62f, 24f, true);
        props.add(shipwreckChest);

        // Path braziers illuminating the dark stormy beach
        props.add(new MapProp(MapProp.Kind.BRAZIER, 1080f, 660f, 52f, 84f, 18f, true));
        props.add(new MapProp(MapProp.Kind.BRAZIER, 2180f, 640f, 52f, 84f, 18f, true));
        props.add(new MapProp(MapProp.Kind.BRAZIER, 3180f, 680f, 52f, 84f, 18f, true));

        // Hillock's clearing & Lioneye's Watch Gate braziers
        props.add(new MapProp(MapProp.Kind.BRAZIER, 4050f, 705f, 56f, 92f, 18f, true));
        props.add(new MapProp(MapProp.Kind.BRAZIER, 4050f, 415f, 56f, 92f, 18f, true));

        // Lioneye's Watch Iron Gate (end of The Twilight Strand)
        ironGate = new MapProp(MapProp.Kind.IRON_GATE, 4220f, 565f, 215f, 308f, 64f, true);
        props.add(ironGate);
    }

    public float getWaterLineY(float x) {
        return 225f + MathUtils.sin(x * 0.0022f) * 52f + MathUtils.cos(x * 0.0054f) * 18f;
    }

    public float getCliffLineY(float x) {
        return 840f + MathUtils.sin(x * 0.0018f + 1.1f) * 44f;
    }

    public float clampX(float x, float radius) {
        return MathUtils.clamp(x, 90f + radius, 4165f - radius);
    }

    public float clampY(float x, float y, float radius) {
        float minY = getWaterLineY(x) + 18f + radius;
        float maxY = getCliffLineY(x) - 18f - radius;
        return MathUtils.clamp(y, minY, maxY);
    }

    public void resolvePropCollisions(float[] pos, float entityRadius) {
        pos[0] = clampX(pos[0], entityRadius);
        pos[1] = clampY(pos[0], pos[1], entityRadius);

        for (MapProp p : props) {
            if (!p.isSolid()) continue;
            float dx = pos[0] - p.getX();
            float dy = (pos[1] - p.getY()) / 0.72f; // 2.5D elliptical footprint
            float minDist = entityRadius + p.getCollisionRadius();
            float dist2 = dx * dx + dy * dy;
            if (dist2 < minDist * minDist && dist2 > 0.0001f) {
                float dist = (float) Math.sqrt(dist2);
                float push = minDist - dist;
                pos[0] += (dx / dist) * push;
                pos[1] += (dy / dist) * push * 0.72f;
            }
        }
    }

    public void renderTerrain(SpriteBatch batch, GameAssets assets, OrthographicCamera camera, float stateTime) {
        float viewLeft = camera.position.x - camera.viewportWidth * 0.6f;
        float viewRight = camera.position.x + camera.viewportWidth * 0.6f;
        float viewBottom = camera.position.y - camera.viewportHeight * 0.6f;
        float viewTop = camera.position.y + camera.viewportHeight * 0.6f;

        // 1. Tiled dark wet beach sand
        Texture sand = assets.getSandTileTex();
        float tileSize = 256f;
        int startTileX = (int) Math.floor(viewLeft / tileSize) - 1;
        int endTileX = (int) Math.ceil(viewRight / tileSize) + 1;
        int startTileY = (int) Math.floor(viewBottom / tileSize) - 1;
        int endTileY = (int) Math.ceil(viewTop / tileSize) + 1;

        batch.setColor(0.68f, 0.66f, 0.63f, 1f);
        for (int ty = startTileY; ty <= endTileY; ty++) {
            for (int tx = startTileX; tx <= endTileX; tx++) {
                batch.draw(sand, tx * tileSize, ty * tileSize, tileSize, tileSize);
            }
        }

        // 2. Subtle dirt road leading toward Lioneye's Watch
        Texture glow = assets.getSoftGlowTex();
        batch.setColor(0.14f, 0.12f, 0.10f, 0.22f);
        for (float rx = 250f; rx <= 4200f; rx += 130f) {
            if (rx < viewLeft - 200f || rx > viewRight + 200f) continue;
            float ry = 540f + MathUtils.sin(rx * 0.0024f) * 65f;
            batch.draw(glow, rx - 150f, ry - 95f, 300f, 190f);
        }

        // 3. Animated stormy southern ocean + wet sand band + rolling white foam
        Texture px = assets.getWhitePixel();
        float step = 28f;
        float xStart = Math.max(-200f, (float) Math.floor(viewLeft / step) * step - step);
        float xEnd = Math.min(WORLD_WIDTH + 300f, viewRight + step * 2f);

        for (float x = xStart; x < xEnd; x += step) {
            float waterY = getWaterLineY(x);
            float surge = MathUtils.sin(stateTime * 2.1f + x * 0.011f) * 14f
                    + MathUtils.cos(stateTime * 1.4f - x * 0.019f) * 7f;
            float foamY = waterY + surge;

            // Dark wet sand edge
            batch.setColor(0.09f, 0.10f, 0.12f, 0.55f);
            batch.draw(px, x, foamY - 12f, step + 2f, 52f);

            // Shallow slate-teal water
            batch.setColor(0.08f, 0.16f, 0.20f, 0.92f);
            batch.draw(px, x, foamY - 95f, step + 2f, 100f);

            // Deep dark stormy sea
            batch.setColor(0.04f, 0.08f, 0.12f, 0.98f);
            batch.draw(px, x, viewBottom - 100f, step + 2f, Math.max(0f, (foamY - 90f) - (viewBottom - 100f)));

            // Animated sea foam crest
            float foamAlpha = 0.25f + 0.18f * MathUtils.sin(stateTime * 2.7f + x * 0.025f);
            batch.setColor(0.75f, 0.84f, 0.88f, foamAlpha);
            batch.draw(px, x, foamY - 5f, step + 2f, 10f);
            batch.setColor(0.65f, 0.78f, 0.84f, foamAlpha * 0.5f);
            batch.draw(px, x, foamY - 38f + MathUtils.sin(stateTime * 1.9f + x * 0.015f) * 8f, step + 2f, 6f);

            // Northern dark cliff wall strip
            float cliffY = getCliffLineY(x);
            batch.setColor(0.08f, 0.08f, 0.09f, 0.88f);
            batch.draw(px, x, cliffY, step + 2f, Math.max(0f, (viewTop + 120f) - cliffY));
            batch.setColor(0.14f, 0.14f, 0.16f, 0.65f);
            batch.draw(px, x, cliffY - 14f, step + 2f, 24f);
        }

        // 4. Warm flickering ambient ground glow under braziers & gate
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        for (MapProp p : props) {
            if (p.getKind() == MapProp.Kind.BRAZIER) {
                float flicker = 0.86f + 0.14f * MathUtils.sin(stateTime * 11.3f + p.getX());
                batch.setColor(0.95f, 0.44f, 0.12f, 0.24f * flicker);
                float r = 240f * flicker;
                batch.draw(glow, p.getX() - r, p.getY() - r * 0.72f, r * 2f, r * 1.44f);
            } else if (p.getKind() == MapProp.Kind.CHEST && !p.isOpened()) {
                float pulse = 0.65f + 0.35f * MathUtils.sin(stateTime * 3.8f);
                batch.setColor(0.92f, 0.74f, 0.25f, 0.22f * pulse);
                batch.draw(glow, p.getX() - 90f, p.getY() - 65f, 180f, 130f);
            }
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    public void renderProp(SpriteBatch batch, GameAssets assets, MapProp p, float stateTime, boolean gateUnlocked) {
        // Ground contact shadow
        float shW = p.getDrawWidth() * 0.82f;
        float shH = p.getDrawWidth() * 0.32f;
        batch.setColor(1f, 1f, 1f, 0.85f);
        batch.draw(assets.getShadowEllipseTex(), p.getX() - shW * 0.5f, p.getY() - shH * 0.5f, shW, shH);

        Texture tex = switch (p.getKind()) {
            case ROCK -> assets.getRockTex();
            case SHIPWRECK -> assets.getShipwreckTex();
            case BRAZIER -> assets.getBrazierTex();
            case DYING_EXILE -> assets.getDyingExileTex();
            case CHEST -> assets.getChestTex();
            case IRON_GATE -> assets.getIronGateTex();
        };

        if (p.getKind() == MapProp.Kind.CHEST && p.isOpened()) {
            batch.setColor(0.48f, 0.45f, 0.42f, 0.9f);
        } else if (p.getKind() == MapProp.Kind.IRON_GATE && gateUnlocked) {
            batch.setColor(1f, 0.95f, 0.82f, 1f);
        } else {
            batch.setColor(0.92f, 0.90f, 0.88f, 1f);
        }

        batch.draw(tex, p.getX() - p.getDrawWidth() * 0.5f, p.getY() - p.getDrawHeight() * 0.14f,
                p.getDrawWidth(), p.getDrawHeight());

        // Additive fire / portal glow
        if (p.getKind() == MapProp.Kind.BRAZIER) {
            float flicker = 0.85f + 0.15f * MathUtils.sin(stateTime * 14f + p.getX());
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(1f, 0.52f, 0.12f, 0.65f * flicker);
            float sz = 78f * flicker;
            batch.draw(assets.getSoftGlowTex(), p.getX() - sz * 0.5f, p.getY() + p.getDrawHeight() * 0.52f - sz * 0.5f, sz, sz);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        } else if (p.getKind() == MapProp.Kind.IRON_GATE && gateUnlocked) {
            float pulse = 0.78f + 0.22f * MathUtils.sin(stateTime * 4.2f);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(1f, 0.82f, 0.34f, 0.55f * pulse);
            float sz = 210f * pulse;
            batch.draw(assets.getSoftGlowTex(), p.getX() - sz * 0.5f, p.getY() + 85f - sz * 0.5f, sz, sz);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }
        batch.setColor(Color.WHITE);
    }
}
