package com.jpoe.game.assets;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Disposable;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Generates punchy ARPG sound effects in PCM WAV format at runtime so the game
 * has rich audio feedback out-of-the-box without requiring external audio packs.
 */
@Slf4j
@Getter
public class ProceduralSoundBank implements Disposable {

    private static final int SAMPLE_RATE = 44100;

    private final List<Sound> allSounds = new ArrayList<>();
    private final Path tempDir;

    private Sound swing;
    private Sound hitMeaty;
    private Sound critHit;
    private Sound cleave;
    private Sound leapLaunch;
    private Sound leapSlam;
    private Sound flaskGulp;
    private Sound lootDrop;
    private Sound lootRare;
    private Sound lootPickup;
    private Sound gemSocket;
    private Sound spitterShoot;
    private Sound hillockRoar;
    private Sound hillockSlam;
    private Sound levelUp;
    private Sound gateOpen;
    private Sound rainLoop;

    private long rainLoopId = -1L;

    public ProceduralSoundBank() {
        Path dir = null;
        try {
            dir = Files.createTempDirectory("jpoe-sfx");
            dir.toFile().deleteOnExit();
        } catch (IOException e) {
            log.warn("Could not create temp SFX dir", e);
        }
        this.tempDir = dir;
        if (dir != null) {
            initSounds();
        }
    }

    private void initSounds() {
        swing = loadWav("swing", synthWhoosh(0.16f, 520f, 180f, 0.35f));
        hitMeaty = loadWav("hit_meaty", synthThud(0.14f, 155f, 45f, 0.60f));
        critHit = loadWav("crit_hit", synthCrit(0.24f));
        cleave = loadWav("cleave", synthCleave(0.26f));
        leapLaunch = loadWav("leap_launch", synthWhoosh(0.22f, 200f, 620f, 0.40f));
        leapSlam = loadWav("leap_slam", synthImpactBoom(0.42f, 115f, 0.78f));
        flaskGulp = loadWav("flask_gulp", synthFlask(0.28f));
        lootDrop = loadWav("loot_drop", synthBell(0.22f, 880f, 0.30f));
        lootRare = loadWav("loot_rare", synthRareFilterChime(0.65f));
        lootPickup = loadWav("loot_pickup", synthBell(0.14f, 660f, 0.25f));
        gemSocket = loadWav("gem_socket", synthGemSocket(0.40f));
        spitterShoot = loadWav("spitter_shoot", synthSpit(0.18f));
        hillockRoar = loadWav("hillock_roar", synthRoar(0.85f));
        hillockSlam = loadWav("hillock_slam", synthImpactBoom(0.55f, 85f, 0.88f));
        levelUp = loadWav("level_up", synthLevelUp(0.95f));
        gateOpen = loadWav("gate_open", synthGateOpen(1.0f));
        rainLoop = loadWav("rain_loop", synthRainSurf(2.6f));
    }

    public void startAmbience() {
        if (rainLoop != null && rainLoopId < 0) {
            rainLoopId = rainLoop.loop(0.13f);
        }
    }

    public void stopAmbience() {
        if (rainLoop != null && rainLoopId >= 0) {
            rainLoop.stop(rainLoopId);
            rainLoopId = -1L;
        }
    }

    public void play(Sound sound, float volume) {
        if (sound != null) {
            float pitch = 0.94f + (float) Math.random() * 0.12f;
            sound.play(volume, pitch, 0f);
        }
    }

    private Sound loadWav(String name, short[] samples) {
        try {
            Path file = tempDir.resolve(name + ".wav");
            Files.write(file, encodeWav(samples));
            file.toFile().deleteOnExit();
            Sound s = Gdx.audio.newSound(new FileHandle(file.toFile()));
            allSounds.add(s);
            return s;
        } catch (Exception e) {
            log.warn("Failed to synthesize sound {}: {}", name, e.getMessage());
            return null;
        }
    }

    private short[] synthWhoosh(float duration, float startFreq, float endFreq, float amp) {
        int n = (int) (SAMPLE_RATE * duration);
        short[] out = new short[n];
        Random rng = new Random(42);
        double lp = 0;
        double phase = 0;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float env = (float) Math.sin(Math.PI * t);
            float freq = startFreq + (endFreq - startFreq) * t;
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            double noise = rng.nextDouble() * 2.0 - 1.0;
            lp = lp * 0.85 + noise * 0.15;
            double v = (lp * 0.75 + Math.sin(phase) * 0.25) * env * amp;
            out[i] = clampSample(v);
        }
        return out;
    }

    private short[] synthThud(float duration, float startFreq, float endFreq, float amp) {
        int n = (int) (SAMPLE_RATE * duration);
        short[] out = new short[n];
        Random rng = new Random(13);
        double phase = 0;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float env = (float) Math.pow(1f - t, 2.2);
            float freq = startFreq + (endFreq - startFreq) * (float) Math.sqrt(t);
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            double noise = (rng.nextDouble() * 2.0 - 1.0) * Math.max(0, 1.0 - t * 4.5);
            double v = (Math.sin(phase) * 0.75 + noise * 0.45) * env * amp;
            out[i] = clampSample(v);
        }
        return out;
    }

    private short[] synthCrit(float duration) {
        int n = (int) (SAMPLE_RATE * duration);
        short[] out = new short[n];
        Random rng = new Random(99);
        double p1 = 0, p2 = 0;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float env = (float) Math.pow(1f - t, 1.8);
            p1 += 2.0 * Math.PI * (190 - 120 * t) / SAMPLE_RATE;
            p2 += 2.0 * Math.PI * (920 + 260 * t) / SAMPLE_RATE;
            double crunch = (rng.nextDouble() * 2.0 - 1.0) * Math.max(0, 1.0 - t * 3.5);
            double v = (Math.sin(p1) * 0.55 + Math.sin(p2) * 0.35 + crunch * 0.4) * env * 0.72;
            out[i] = clampSample(v);
        }
        return out;
    }

    private short[] synthCleave(float duration) {
        int n = (int) (SAMPLE_RATE * duration);
        short[] out = new short[n];
        Random rng = new Random(77);
        double lp = 0;
        double phase = 0;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float env = (float) Math.sin(Math.PI * Math.pow(t, 0.7));
            float freq = 360f - 230f * t;
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            double noise = rng.nextDouble() * 2.0 - 1.0;
            lp = lp * 0.75 + noise * 0.25;
            double metallic = Math.sin(phase * 3.1) * 0.25 * (1f - t);
            double v = (lp * 0.65 + Math.sin(phase) * 0.3 + metallic) * env * 0.62;
            out[i] = clampSample(v);
        }
        return out;
    }

    private short[] synthImpactBoom(float duration, float baseFreq, float amp) {
        int n = (int) (SAMPLE_RATE * duration);
        short[] out = new short[n];
        Random rng = new Random(123);
        double lp = 0;
        double phase = 0;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float env = (float) Math.pow(1f - t, 1.9);
            float freq = baseFreq * (1f - 0.68f * (float) Math.sqrt(t));
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            double noise = rng.nextDouble() * 2.0 - 1.0;
            lp = lp * 0.88 + noise * 0.12;
            double v = (Math.sin(phase) * 0.72 + lp * 0.65) * env * amp;
            out[i] = clampSample(v);
        }
        return out;
    }

    private short[] synthFlask(float duration) {
        int n = (int) (SAMPLE_RATE * duration);
        short[] out = new short[n];
        double phase = 0;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float bubble = (float) Math.sin(t * Math.PI * 6.0);
            float freq = 340f + 220f * t + bubble * 90f;
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            float env = (float) Math.sin(Math.PI * t);
            out[i] = clampSample(Math.sin(phase) * env * 0.36);
        }
        return out;
    }

    private short[] synthBell(float duration, float freq, float amp) {
        int n = (int) (SAMPLE_RATE * duration);
        short[] out = new short[n];
        for (int i = 0; i < n; i++) {
            float t = (float) i / SAMPLE_RATE;
            float env = (float) Math.exp(-t * 14.0);
            double v = (Math.sin(2 * Math.PI * freq * t)
                    + 0.45 * Math.sin(2 * Math.PI * freq * 2.02 * t)
                    + 0.2 * Math.sin(2 * Math.PI * freq * 3.01 * t)) * env * amp;
            out[i] = clampSample(v);
        }
        return out;
    }

    private short[] synthRareFilterChime(float duration) {
        // Iconic PoE loot filter "SHING!" chord
        int n = (int) (SAMPLE_RATE * duration);
        short[] out = new short[n];
        double[] freqs = {587.33, 880.0, 1174.66, 1760.0};
        for (int i = 0; i < n; i++) {
            float t = (float) i / SAMPLE_RATE;
            float env = (float) Math.exp(-t * 4.5);
            double sum = 0;
            for (int f = 0; f < freqs.length; f++) {
                sum += Math.sin(2 * Math.PI * freqs[f] * t) / (f + 1.0);
            }
            out[i] = clampSample(sum * env * 0.48);
        }
        return out;
    }

    private short[] synthGemSocket(float duration) {
        int n = (int) (SAMPLE_RATE * duration);
        short[] out = new short[n];
        for (int i = 0; i < n; i++) {
            float t = (float) i / SAMPLE_RATE;
            float env = (float) Math.exp(-t * 6.5);
            double v = (Math.sin(2 * Math.PI * 523.25 * t) * 0.5
                    + Math.sin(2 * Math.PI * 783.99 * t) * 0.45
                    + Math.sin(2 * Math.PI * 1046.5 * t) * 0.35) * env * 0.50;
            out[i] = clampSample(v);
        }
        return out;
    }

    private short[] synthSpit(float duration) {
        int n = (int) (SAMPLE_RATE * duration);
        short[] out = new short[n];
        Random rng = new Random(55);
        double phase = 0;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float freq = 760f - 520f * t;
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            float env = (float) Math.sin(Math.PI * t);
            double v = (Math.sin(phase) * 0.45 + (rng.nextDouble() * 2 - 1) * 0.35) * env * 0.35;
            out[i] = clampSample(v);
        }
        return out;
    }

    private short[] synthRoar(float duration) {
        int n = (int) (SAMPLE_RATE * duration);
        short[] out = new short[n];
        Random rng = new Random(666);
        double lp = 0;
        double phase = 0;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float env = (float) Math.sin(Math.PI * Math.pow(t, 0.65));
            float freq = 92f - 32f * t + 8f * (float) Math.sin(t * 42f);
            phase += 2.0 * Math.PI * freq / SAMPLE_RATE;
            double noise = rng.nextDouble() * 2.0 - 1.0;
            lp = lp * 0.90 + noise * 0.10;
            double saw = 2.0 * ((phase / (2 * Math.PI)) % 1.0) - 1.0;
            double v = (saw * 0.45 + Math.sin(phase) * 0.35 + lp * 0.55) * env * 0.65;
            out[i] = clampSample(v);
        }
        return out;
    }

    private short[] synthLevelUp(float duration) {
        int n = (int) (SAMPLE_RATE * duration);
        short[] out = new short[n];
        double[] notes = {293.66, 369.99, 440.0, 587.33};
        for (int i = 0; i < n; i++) {
            float t = (float) i / SAMPLE_RATE;
            double sum = 0;
            for (int k = 0; k < notes.length; k++) {
                float start = k * 0.09f;
                if (t >= start) {
                    float dt = t - start;
                    float env = (float) Math.exp(-dt * 3.5);
                    sum += Math.sin(2 * Math.PI * notes[k] * dt) * env * 0.32;
                }
            }
            out[i] = clampSample(sum);
        }
        return out;
    }

    private short[] synthGateOpen(float duration) {
        int n = (int) (SAMPLE_RATE * duration);
        short[] out = new short[n];
        Random rng = new Random(321);
        double lp = 0;
        double p = 0;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            float env = (float) Math.sin(Math.PI * t);
            p += 2.0 * Math.PI * (78 + 18 * Math.sin(t * 25)) / SAMPLE_RATE;
            lp = lp * 0.92 + (rng.nextDouble() * 2 - 1) * 0.08;
            out[i] = clampSample((Math.sin(p) * 0.5 + lp * 0.6) * env * 0.6);
        }
        return out;
    }

    private short[] synthRainSurf(float duration) {
        int n = (int) (SAMPLE_RATE * duration);
        short[] out = new short[n];
        Random rng = new Random(2026);
        double lp1 = 0, lp2 = 0;
        for (int i = 0; i < n; i++) {
            float t = (float) i / n;
            // Smooth seamless loop crossfade envelope
            double noise = rng.nextDouble() * 2.0 - 1.0;
            lp1 = lp1 * 0.965 + noise * 0.035; // ocean rumble
            lp2 = lp2 * 0.55 + noise * 0.45;   // rain hiss
            double wave = 0.6 + 0.4 * Math.sin(2.0 * Math.PI * t);
            double v = (lp1 * 1.45 * wave + lp2 * 0.22) * 0.55;
            out[i] = clampSample(v);
        }
        return out;
    }

    private short clampSample(double v) {
        v = Math.max(-0.98, Math.min(0.98, v));
        return (short) (v * Short.MAX_VALUE);
    }

    private byte[] encodeWav(short[] samples) throws IOException {
        int byteRate = SAMPLE_RATE * 2;
        int dataSize = samples.length * 2;
        ByteArrayOutputStream baos = new ByteArrayOutputStream(44 + dataSize);
        ByteBuffer hdr = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN);
        hdr.put("RIFF".getBytes());
        hdr.putInt(36 + dataSize);
        hdr.put("WAVE".getBytes());
        hdr.put("fmt ".getBytes());
        hdr.putInt(16);
        hdr.putShort((short) 1); // PCM
        hdr.putShort((short) 1); // Mono
        hdr.putInt(SAMPLE_RATE);
        hdr.putInt(byteRate);
        hdr.putShort((short) 2);
        hdr.putShort((short) 16);
        hdr.put("data".getBytes());
        hdr.putInt(dataSize);
        baos.write(hdr.array());

        ByteBuffer data = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN);
        for (short s : samples) {
            data.putShort(s);
        }
        baos.write(data.array());
        return baos.toByteArray();
    }

    @Override
    public void dispose() {
        stopAmbience();
        for (Sound s : allSounds) {
            try {
                s.dispose();
            } catch (Exception ignored) {
            }
        }
        allSounds.clear();
    }
}
