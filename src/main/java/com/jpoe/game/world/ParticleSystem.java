package com.jpoe.game.world;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.jpoe.game.assets.GameAssets;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Handles ARPG juice: blood & spark bursts, ground blood/scorch decals,
 * glowing Cleave slash arcs, expanding Leap/Hillock shockwaves, storm rain,
 * and floating combat text.
 */
public class ParticleSystem {

    private static class Particle {
        float x, y, z;
        float vx, vy, vz;
        float size, life, maxLife;
        boolean gravity, additive;
        Color color = new Color();
    }

    private static class Decal {
        float x, y, radius, life, maxLife;
        Color color = new Color();
    }

    private static class Shockwave {
        float x, y, maxRadius, life, maxLife;
        Color color = new Color();
    }

    private static class SlashArc {
        float x, y, angleDeg, radius, arcDeg, life, maxLife;
        Color color = new Color();
    }

    private static class FloatingText {
        float x, y, vy, life, maxLife, scale;
        String text;
        Color color = new Color();
    }

    private static class RainDrop {
        float ox, oy, speed, length;
    }

    private final List<Particle> particles = new ArrayList<>();
    private final List<Decal> decals = new ArrayList<>();
    private final List<Shockwave> shockwaves = new ArrayList<>();
    private final List<SlashArc> slashArcs = new ArrayList<>();
    private final List<FloatingText> texts = new ArrayList<>();
    private final List<RainDrop> rainDrops = new ArrayList<>();
    private final GlyphLayout layout = new GlyphLayout();

    public ParticleSystem() {
        for (int i = 0; i < 150; i++) {
            RainDrop r = new RainDrop();
            r.ox = MathUtils.random(-900f, 900f);
            r.oy = MathUtils.random(-560f, 560f);
            r.speed = MathUtils.random(580f, 820f);
            r.length = MathUtils.random(18f, 34f);
            rainDrops.add(r);
        }
    }

    public void clear() {
        particles.clear();
        decals.clear();
        shockwaves.clear();
        slashArcs.clear();
        texts.clear();
    }

    public void spawnBloodBurst(float x, float y, float dirX, float dirY, int count, boolean big) {
        for (int i = 0; i < count; i++) {
            Particle p = new Particle();
            p.x = x + MathUtils.random(-10f, 10f);
            p.y = y + MathUtils.random(-6f, 10f);
            p.z = MathUtils.random(14f, 38f);
            float spread = MathUtils.random(-1.1f, 1.1f);
            float baseAngle = MathUtils.atan2(dirY, dirX) + spread;
            float spd = MathUtils.random(65f, big ? 230f : 155f);
            p.vx = MathUtils.cos(baseAngle) * spd;
            p.vy = MathUtils.sin(baseAngle) * spd * 0.72f;
            p.vz = MathUtils.random(60f, 175f);
            p.size = MathUtils.random(big ? 5f : 3.5f, big ? 11f : 7.5f);
            p.maxLife = MathUtils.random(0.30f, 0.58f);
            p.life = p.maxLife;
            p.gravity = true;
            p.additive = false;
            p.color.set(MathUtils.random(0.45f, 0.78f), 0.04f, 0.05f, 0.95f);
            particles.add(p);
        }
        addDecal(x + MathUtils.random(-12f, 12f), y + MathUtils.random(-8f, 8f),
                big ? MathUtils.random(22f, 34f) : MathUtils.random(12f, 20f),
                new Color(0.32f, 0.03f, 0.04f, 0.58f), 14f);
    }

    public void spawnSparkBurst(float x, float y, Color color, int count, float speed) {
        for (int i = 0; i < count; i++) {
            Particle p = new Particle();
            p.x = x;
            p.y = y;
            p.z = MathUtils.random(10f, 36f);
            float ang = MathUtils.random(0f, MathUtils.PI2);
            float spd = MathUtils.random(speed * 0.4f, speed);
            p.vx = MathUtils.cos(ang) * spd;
            p.vy = MathUtils.sin(ang) * spd * 0.72f;
            p.vz = MathUtils.random(30f, 140f);
            p.size = MathUtils.random(4f, 10f);
            p.maxLife = MathUtils.random(0.22f, 0.52f);
            p.life = p.maxLife;
            p.gravity = true;
            p.additive = true;
            p.color.set(color);
            particles.add(p);
        }
    }

    public void spawnEmber(float x, float y) {
        Particle p = new Particle();
        p.x = x + MathUtils.random(-8f, 8f);
        p.y = y + MathUtils.random(-4f, 4f);
        p.z = MathUtils.random(34f, 46f);
        p.vx = MathUtils.random(-18f, 22f);
        p.vy = MathUtils.random(8f, 28f);
        p.vz = MathUtils.random(25f, 55f);
        p.size = MathUtils.random(3f, 6f);
        p.maxLife = MathUtils.random(0.5f, 1.1f);
        p.life = p.maxLife;
        p.gravity = false;
        p.additive = true;
        p.color.set(1f, MathUtils.random(0.35f, 0.72f), 0.12f, 0.9f);
        particles.add(p);
    }

    public void addDecal(float x, float y, float radius, Color color, float duration) {
        if (decals.size() > 80) {
            decals.remove(0);
        }
        Decal d = new Decal();
        d.x = x;
        d.y = y;
        d.radius = radius;
        d.color.set(color);
        d.maxLife = duration;
        d.life = duration;
        decals.add(d);
    }

    public void spawnShockwave(float x, float y, float maxRadius, Color color, float duration) {
        Shockwave s = new Shockwave();
        s.x = x;
        s.y = y;
        s.maxRadius = maxRadius;
        s.color.set(color);
        s.maxLife = duration;
        s.life = duration;
        shockwaves.add(s);
    }

    public void spawnSlashArc(float x, float y, float angleDeg, float radius, float arcDeg, Color color, float duration) {
        SlashArc arc = new SlashArc();
        arc.x = x;
        arc.y = y;
        arc.angleDeg = angleDeg;
        arc.radius = radius;
        arc.arcDeg = arcDeg;
        arc.color.set(color);
        arc.maxLife = duration;
        arc.life = duration;
        slashArcs.add(arc);
    }

    public void spawnFloatingText(float x, float y, String text, Color color, float scale) {
        FloatingText ft = new FloatingText();
        ft.x = x + MathUtils.random(-14f, 14f);
        ft.y = y + 48f;
        ft.vy = 54f;
        ft.text = text;
        ft.color.set(color);
        ft.scale = scale;
        ft.maxLife = 0.95f;
        ft.life = ft.maxLife;
        texts.add(ft);
    }

    public void update(float dt) {
        Iterator<Particle> pi = particles.iterator();
        while (pi.hasNext()) {
            Particle p = pi.next();
            p.life -= dt;
            if (p.life <= 0f) {
                pi.remove();
                continue;
            }
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.z += p.vz * dt;
            if (p.gravity) {
                p.vz -= 460f * dt;
                if (p.z < 0f) {
                    p.z = 0f;
                    p.vx *= 0.4f;
                    p.vy *= 0.4f;
                    p.vz = 0f;
                }
            }
        }

        Iterator<Decal> di = decals.iterator();
        while (di.hasNext()) {
            Decal d = di.next();
            d.life -= dt;
            if (d.life <= 0f) di.remove();
        }

        Iterator<Shockwave> si = shockwaves.iterator();
        while (si.hasNext()) {
            Shockwave s = si.next();
            s.life -= dt;
            if (s.life <= 0f) si.remove();
        }

        Iterator<SlashArc> ai = slashArcs.iterator();
        while (ai.hasNext()) {
            SlashArc a = ai.next();
            a.life -= dt;
            if (a.life <= 0f) ai.remove();
        }

        Iterator<FloatingText> ti = texts.iterator();
        while (ti.hasNext()) {
            FloatingText t = ti.next();
            t.life -= dt;
            t.y += t.vy * dt;
            t.vy *= 0.96f;
            if (t.life <= 0f) ti.remove();
        }

        for (RainDrop r : rainDrops) {
            r.ox -= r.speed * 0.24f * dt;
            r.oy -= r.speed * dt;
            if (r.oy < -560f) {
                r.oy += 1120f;
                r.ox = MathUtils.random(-900f, 900f);
            }
        }
    }

    public void renderGroundDecalsAndWaves(SpriteBatch batch, GameAssets assets) {
        for (Decal d : decals) {
            float alpha = Math.min(1f, d.life / Math.min(3f, d.maxLife)) * d.color.a;
            batch.setColor(d.color.r, d.color.g, d.color.b, alpha);
            float w = d.radius * 2f;
            float h = d.radius * 1.44f;
            batch.draw(assets.getSoftGlowTex(), d.x - w * 0.5f, d.y - h * 0.5f, w, h);
        }

        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        for (Shockwave s : shockwaves) {
            float progress = 1f - (s.life / s.maxLife);
            float r = s.maxRadius * (0.18f + 0.82f * progress);
            float alpha = (1f - progress) * s.color.a;
            batch.setColor(s.color.r, s.color.g, s.color.b, alpha);
            batch.draw(assets.getRingTex(), s.x - r, s.y - r * 0.72f, r * 2f, r * 1.44f);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    public void renderAirEffects(SpriteBatch batch, GameAssets assets) {
        // Slash arcs rendered as sweeping glowing segments
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        for (SlashArc arc : slashArcs) {
            float progress = 1f - (arc.life / arc.maxLife);
            float alpha = (1f - progress) * arc.color.a;
            int steps = 14;
            float startDeg = arc.angleDeg - arc.arcDeg * 0.5f;
            for (int i = 0; i < steps; i++) {
                float frac = (float) i / (steps - 1);
                float deg = startDeg + frac * arc.arcDeg;
                float rad = deg * MathUtils.degreesToRadians;
                float r = arc.radius * (0.72f + 0.28f * progress);
                float px = arc.x + MathUtils.cos(rad) * r;
                float py = arc.y + MathUtils.sin(rad) * r * 0.72f + 22f;
                float edgeFade = MathUtils.sin(frac * MathUtils.PI);
                float sz = (18f + 16f * edgeFade) * (1f - progress * 0.35f);
                batch.setColor(arc.color.r, arc.color.g, arc.color.b, alpha * (0.35f + 0.65f * edgeFade));
                batch.draw(assets.getSoftGlowTex(), px - sz * 0.5f, py - sz * 0.5f, sz, sz);
            }
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        // Non-additive particles (blood)
        for (Particle p : particles) {
            if (p.additive) continue;
            float alpha = (p.life / p.maxLife) * p.color.a;
            batch.setColor(p.color.r, p.color.g, p.color.b, alpha);
            batch.draw(assets.getSoftGlowTex(), p.x - p.size * 0.5f, p.y + p.z - p.size * 0.5f, p.size, p.size);
        }

        // Additive particles (sparks, embers)
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        for (Particle p : particles) {
            if (!p.additive) continue;
            float alpha = (p.life / p.maxLife) * p.color.a;
            batch.setColor(p.color.r, p.color.g, p.color.b, alpha);
            batch.draw(assets.getSoftGlowTex(), p.x - p.size * 0.5f, p.y + p.z - p.size * 0.5f, p.size, p.size);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    public void renderRain(SpriteBatch batch, GameAssets assets, OrthographicCamera camera) {
        batch.setColor(0.68f, 0.76f, 0.86f, 0.22f);
        float cx = camera.position.x;
        float cy = camera.position.y;
        for (RainDrop r : rainDrops) {
            float rx = cx + r.ox;
            float ry = cy + r.oy;
            batch.draw(assets.getWhitePixel(), rx, ry, 0f, 0f, 1.5f, r.length, 1f, 1f, -14f, 0, 0, 2, 2, false, false);
        }
        batch.setColor(Color.WHITE);
    }

    public void renderFloatingTexts(SpriteBatch batch, GameAssets assets) {
        BitmapFont font = assets.getDamageFont();
        float oldScaleX = font.getData().scaleX;
        float oldScaleY = font.getData().scaleY;
        for (FloatingText ft : texts) {
            float alpha = Math.min(1f, (ft.life / ft.maxLife) * 1.4f);
            font.getData().setScale(oldScaleX * ft.scale, oldScaleY * ft.scale);
            font.setColor(ft.color.r, ft.color.g, ft.color.b, alpha);
            layout.setText(font, ft.text);
            font.draw(batch, ft.text, ft.x - layout.width * 0.5f, ft.y);
        }
        font.getData().setScale(oldScaleX, oldScaleY);
        font.setColor(Color.WHITE);
    }
}
