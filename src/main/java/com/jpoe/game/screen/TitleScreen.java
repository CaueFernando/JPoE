package com.jpoe.game.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.jpoe.domain.RunRecord;
import com.jpoe.game.JpoeGame;
import com.jpoe.game.assets.GameAssets;

import java.util.Optional;

public class TitleScreen extends ScreenAdapter {

    private final JpoeGame game;
    private final SpriteBatch batch;
    private final OrthographicCamera uiCam;
    private final GlyphLayout layout = new GlyphLayout();
    private float stateTime;
    private Rectangle play3dButton;
    private Rectangle play2dButton;
    private Optional<RunRecord> bestRun = Optional.empty();

    public TitleScreen(JpoeGame game) {
        this.game = game;
        this.batch = new SpriteBatch();
        this.uiCam = new OrthographicCamera();
        this.bestRun = game.getRunHistoryService().getBestVictory();
    }

    @Override
    public void show() {
        uiCam.setToOrtho(false, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        bestRun = game.getRunHistoryService().getBestVictory();
        game.getAssets().getSounds().startAmbience();
    }

    @Override
    public void resize(int width, int height) {
        uiCam.setToOrtho(false, width, height);
    }

    @Override
    public void render(float delta) {
        stateTime += delta;
        float sw = Gdx.graphics.getWidth();
        float sh = Gdx.graphics.getHeight();
        play3dButton = new Rectangle(sw * 0.5f - 185f, sh * 0.25f, 370f, 56f);
        play2dButton = new Rectangle(sw * 0.5f - 155f, sh * 0.16f, 310f, 44f);

        float mx = Gdx.input.getX();
        float my = sh - Gdx.input.getY();
        boolean hovered3d = play3dButton.contains(mx, my);
        boolean hovered2d = play2dButton.contains(mx, my);

        if ((Gdx.input.justTouched() && hovered3d)
                || Gdx.input.isKeyJustPressed(Input.Keys.ENTER)
                || Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) {
            game.getAssets().getSounds().play(game.getAssets().getSounds().getGateOpen(), 0.5f);
            game.startTwilightStrand3D();
            return;
        }
        if (Gdx.input.justTouched() && hovered2d) {
            game.getAssets().getSounds().play(game.getAssets().getSounds().getGateOpen(), 0.5f);
            game.startTwilightStrand();
            return;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            Gdx.app.exit();
            return;
        }

        Gdx.gl.glClearColor(0.03f, 0.035f, 0.045f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        uiCam.update();
        batch.setProjectionMatrix(uiCam.combined);
        batch.begin();

        GameAssets assets = game.getAssets();

        // Atmospheric stormy sand backdrop
        batch.setColor(0.24f, 0.23f, 0.25f, 1f);
        float tile = 256f;
        for (float y = 0; y < sh + tile; y += tile) {
            for (float x = 0; x < sw + tile; x += tile) {
                batch.draw(assets.getSandTileTex(), x, y, tile, tile);
            }
        }

        // Dark moody vignette & torchlight center glow
        batch.setColor(0.02f, 0.025f, 0.035f, 0.72f);
        batch.draw(assets.getWhitePixel(), 0, 0, sw, sh);

        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        float pulse = 0.85f + 0.15f * MathUtils.sin(stateTime * 2.4f);
        batch.setColor(0.75f, 0.34f, 0.12f, 0.28f * pulse);
        batch.draw(assets.getSoftGlowTex(), sw * 0.5f - 420f, sh * 0.52f - 320f, 840f, 640f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        // Marauder & Hillock silhouettes flanking the title
        batch.setColor(0.85f, 0.82f, 0.78f, 0.92f);
        batch.draw(assets.getMarauderTex(), sw * 0.15f - 75f, sh * 0.26f, 150f, 230f,
                0, 0, assets.getMarauderTex().getWidth(), assets.getMarauderTex().getHeight(), true, false);
        batch.setColor(0.78f, 0.68f, 0.64f, 0.86f);
        batch.draw(assets.getHillockTex(), sw * 0.84f - 115f, sh * 0.25f, 230f, 250f,
                0, 0, assets.getHillockTex().getWidth(), assets.getHillockTex().getHeight(), true, false);

        // Diagonal rain streaks
        batch.setColor(0.72f, 0.80f, 0.90f, 0.20f);
        for (int i = 0; i < 95; i++) {
            float rx = ((i * 97f - stateTime * 190f) % (sw + 200f) + (sw + 200f)) % (sw + 200f) - 100f;
            float ry = ((i * 131f - stateTime * 680f) % (sh + 100f) + (sh + 100f)) % (sh + 100f);
            batch.draw(assets.getWhitePixel(), rx, ry, 0, 0, 1.5f, 26f, 1f, 1f, -14f, 0, 0, 2, 2, false, false);
        }

        // Title & Subtitle
        drawCentered(assets.getTitleFont(), "JPoE", sw * 0.5f, sh * 0.80f, new Color(0.92f, 0.76f, 0.44f, 1f));
        drawCentered(assets.getHeadingFont(), "ACT I  —  THE TWILIGHT STRAND", sw * 0.5f, sh * 0.70f, new Color(0.86f, 0.82f, 0.74f, 1f));
        drawCentered(assets.getUiFont(), "Class: Marauder   |   JDK 25 + Spring Boot + libGDX Vertical Slice",
                sw * 0.5f, sh * 0.63f, new Color(0.68f, 0.66f, 0.62f, 1f));

        // Controls card
        float cardW = 540f;
        float cardH = 152f;
        float cardX = sw * 0.5f - cardW * 0.5f;
        float cardY = sh * 0.39f;
        drawBox(assets, cardX, cardY, cardW, cardH,
                new Color(0.06f, 0.055f, 0.055f, 0.88f), new Color(0.56f, 0.46f, 0.28f, 0.90f));
        drawCentered(assets.getUiFont(), "CONTROLS", sw * 0.5f, cardY + cardH - 16f, new Color(0.92f, 0.78f, 0.46f, 1f));
        drawCentered(assets.getSmallFont(), "Left Click (Hold): Move / Heavy Strike / Pickup Loot / Open Chest & Gate",
                sw * 0.5f, cardY + cardH - 46f, new Color(0.88f, 0.86f, 0.82f, 1f));
        drawCentered(assets.getSmallFont(), "Right Click: Cleave (Unlocked via Red Skill Gem on the beach)",
                sw * 0.5f, cardY + cardH - 72f, new Color(0.95f, 0.56f, 0.52f, 1f));
        drawCentered(assets.getSmallFont(), "Q or Space: Leap Slam (Unlocked via Shipwreck Cache)   |   1 / 2: Life & Mana Flasks",
                sw * 0.5f, cardY + cardH - 98f, new Color(0.96f, 0.78f, 0.48f, 1f));
        drawCentered(assets.getSmallFont(), "I: Inventory & Sockets   |   P: Passive Skill Tree (Keystones!)   |   Scroll: 3D Zoom",
                sw * 0.5f, cardY + cardH - 124f, new Color(0.74f, 0.80f, 0.88f, 1f));

        // Primary Button: 3D Isometric (gdx-gltf PBR)
        Color btn3dBg = hovered3d ? new Color(0.34f, 0.14f, 0.08f, 0.96f) : new Color(0.18f, 0.09f, 0.06f, 0.94f);
        Color btn3dBorder = hovered3d ? new Color(1f, 0.88f, 0.48f, 1f) : new Color(0.80f, 0.64f, 0.36f, 1f);
        drawBox(assets, play3dButton.x, play3dButton.y, play3dButton.width, play3dButton.height, btn3dBg, btn3dBorder);
        drawCentered(assets.getHeadingFont(), "ENTER WRAECLAST (3D PBR)", sw * 0.5f, play3dButton.y + 38f,
                hovered3d ? Color.WHITE : new Color(0.98f, 0.88f, 0.64f, 1f));

        // Secondary Button: 2.5D Sprite Mode
        Color btn2dBg = hovered2d ? new Color(0.18f, 0.17f, 0.15f, 0.96f) : new Color(0.09f, 0.085f, 0.085f, 0.92f);
        Color btn2dBorder = hovered2d ? new Color(0.92f, 0.84f, 0.64f, 1f) : new Color(0.50f, 0.44f, 0.34f, 0.9f);
        drawBox(assets, play2dButton.x, play2dButton.y, play2dButton.width, play2dButton.height, btn2dBg, btn2dBorder);
        drawCentered(assets.getUiFont(), "PLAY 2.5D SPRITE MODE", sw * 0.5f, play2dButton.y + 29f,
                hovered2d ? Color.WHITE : new Color(0.82f, 0.78f, 0.70f, 1f));

        // Personal best record (persisted via Spring RunHistoryService)
        bestRun.ifPresent(rec -> drawCentered(assets.getSmallFont(),
                String.format("Personal Best Clear: %.1fs  |  Kills: %d  |  Level: %d",
                        rec.durationSeconds(), rec.kills(), rec.playerLevel()),
                sw * 0.5f, play2dButton.y - 22f, new Color(0.78f, 0.74f, 0.54f, 0.95f)));

        batch.end();
    }

    private void drawCentered(BitmapFont font, String text, float cx, float y, Color color) {
        font.setColor(color);
        layout.setText(font, text);
        font.draw(batch, text, cx - layout.width * 0.5f, y);
        font.setColor(Color.WHITE);
    }

    private void drawBox(GameAssets assets, float x, float y, float w, float h, Color bg, Color border) {
        batch.setColor(bg);
        batch.draw(assets.getWhitePixel(), x, y, w, h);
        batch.setColor(border);
        batch.draw(assets.getWhitePixel(), x, y, w, 2f);
        batch.draw(assets.getWhitePixel(), x, y + h - 2f, w, 2f);
        batch.draw(assets.getWhitePixel(), x, y, 2f, h);
        batch.draw(assets.getWhitePixel(), x + w - 2f, y, 2f, h);
        batch.setColor(Color.WHITE);
    }

    @Override
    public void dispose() {
        batch.dispose();
    }
}
