package com.jpoe.game.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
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
import com.jpoe.service.CharacterSaveService;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class TitleScreen extends ScreenAdapter {

    private final JpoeGame game;
    private final SpriteBatch batch;
    private final OrthographicCamera uiCam;
    private final GlyphLayout layout = new GlyphLayout();
    private float stateTime;

    private Rectangle play3dButton;
    private Rectangle createNewButton;
    private Rectangle deleteCharButton;
    private Rectangle play2dButton;
    private Rectangle nameInputRect;
    private final List<Rectangle> charRowRects = new ArrayList<>();

    private List<CharacterSaveService.CharacterSummary> savedCharacters = new ArrayList<>();
    private int selectedCharIndex = -1;
    private boolean creatingNew = false;
    private final StringBuilder newCharName = new StringBuilder("Karui");
    private Optional<RunRecord> bestRun = Optional.empty();

    public TitleScreen(JpoeGame game) {
        this.game = game;
        this.batch = new SpriteBatch();
        this.uiCam = new OrthographicCamera();
        this.bestRun = game.getRunHistoryService().getBestVictory();
    }

    private void refreshSavedCharacters() {
        savedCharacters = new ArrayList<>(game.getCharacterSaveService().listSavedCharacters());
        if (savedCharacters.isEmpty()) {
            selectedCharIndex = -1;
            creatingNew = true;
        } else {
            if (selectedCharIndex < 0 || selectedCharIndex >= savedCharacters.size()) {
                selectedCharIndex = 0;
            }
            creatingNew = false;
        }
    }

    @Override
    public void show() {
        uiCam.setToOrtho(false, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        bestRun = game.getRunHistoryService().getBestVictory();
        refreshSavedCharacters();
        game.getAssets().getSounds().startAmbience();

        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean keyTyped(char character) {
                if (!creatingNew) return false;
                if (character == '\b') {
                    if (!newCharName.isEmpty()) {
                        newCharName.deleteCharAt(newCharName.length() - 1);
                    }
                    return true;
                }
                if ((Character.isLetterOrDigit(character) || character == ' ' || character == '_' || character == '-')
                        && newCharName.length() < 18) {
                    newCharName.append(character);
                    return true;
                }
                return false;
            }
        });
    }

    @Override
    public void hide() {
        Gdx.input.setInputProcessor(null);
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

        float panelW = 660f;
        float panelH = 224f;
        float panelX = sw * 0.5f - panelW * 0.5f;
        float panelY = sh * 0.34f;

        // Character row hitboxes (left column of roster panel)
        charRowRects.clear();
        float listX = panelX + 16f;
        float listW = 304f;
        float rowH = 34f;
        float rowStartTop = panelY + panelH - 42f;
        int visibleRows = Math.min(4, savedCharacters.size());
        for (int i = 0; i < visibleRows; i++) {
            charRowRects.add(new Rectangle(listX, rowStartTop - (i + 1) * rowH - i * 6f, listW, rowH));
        }

        // Right column: Character Creation / Selected Exile actions
        float rightX = panelX + 338f;
        float rightW = panelW - 354f;
        nameInputRect = new Rectangle(rightX, panelY + panelH - 102f, rightW, 34f);
        createNewButton = new Rectangle(rightX, panelY + 18f, rightW - 92f, 34f);
        deleteCharButton = new Rectangle(rightX + rightW - 84f, panelY + 18f, 84f, 34f);

        play3dButton = new Rectangle(sw * 0.5f - 210f, sh * 0.22f, 420f, 54f);
        play2dButton = new Rectangle(sw * 0.5f - 155f, sh * 0.135f, 310f, 40f);

        float mx = Gdx.input.getX();
        float my = sh - Gdx.input.getY();
        boolean hovered3d = play3dButton.contains(mx, my);
        boolean hovered2d = play2dButton.contains(mx, my);
        boolean hoveredNew = createNewButton.contains(mx, my);
        boolean hoveredDel = deleteCharButton.contains(mx, my) && selectedCharIndex >= 0 && selectedCharIndex < savedCharacters.size();

        if (Gdx.input.justTouched()) {
            for (int i = 0; i < charRowRects.size(); i++) {
                if (charRowRects.get(i).contains(mx, my)) {
                    selectedCharIndex = i;
                    creatingNew = false;
                    game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.45f);
                }
            }
            if (nameInputRect.contains(mx, my) || hoveredNew) {
                creatingNew = true;
                selectedCharIndex = -1;
                game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.45f);
            } else if (hoveredDel) {
                var target = savedCharacters.get(selectedCharIndex);
                game.getCharacterSaveService().deleteCharacter(target.characterId());
                game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.45f);
                refreshSavedCharacters();
            } else if (hovered3d) {
                launchSelectedOrNew3D();
                return;
            } else if (hovered2d) {
                game.getAssets().getSounds().play(game.getAssets().getSounds().getGateOpen(), 0.5f);
                game.startTwilightStrand();
                return;
            }
        }

        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
            launchSelectedOrNew3D();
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
        BitmapFont small = assets.getSmallFont();
        BitmapFont ui = assets.getUiFont();

        // Atmospheric stormy sand backdrop
        batch.setColor(0.24f, 0.23f, 0.25f, 1f);
        float tile = 256f;
        for (float y = 0; y < sh + tile; y += tile) {
            for (float x = 0; x < sw + tile; x += tile) {
                batch.draw(assets.getSandTileTex(), x, y, tile, tile);
            }
        }

        // Dark moody vignette & torchlight center glow
        batch.setColor(0.02f, 0.025f, 0.035f, 0.74f);
        batch.draw(assets.getWhitePixel(), 0, 0, sw, sh);

        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        float pulse = 0.85f + 0.15f * MathUtils.sin(stateTime * 2.4f);
        batch.setColor(0.75f, 0.34f, 0.12f, 0.28f * pulse);
        batch.draw(assets.getSoftGlowTex(), sw * 0.5f - 420f, sh * 0.52f - 320f, 840f, 640f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        // Marauder & Hillock silhouettes flanking the title
        batch.setColor(0.85f, 0.82f, 0.78f, 0.90f);
        batch.draw(assets.getMarauderTex(), sw * 0.11f - 70f, sh * 0.24f, 140f, 215f,
                0, 0, assets.getMarauderTex().getWidth(), assets.getMarauderTex().getHeight(), true, false);
        batch.setColor(0.78f, 0.68f, 0.64f, 0.84f);
        batch.draw(assets.getHillockTex(), sw * 0.88f - 105f, sh * 0.23f, 210f, 230f,
                0, 0, assets.getHillockTex().getWidth(), assets.getHillockTex().getHeight(), true, false);

        // Diagonal rain streaks
        batch.setColor(0.72f, 0.80f, 0.90f, 0.20f);
        for (int i = 0; i < 95; i++) {
            float rx = ((i * 97f - stateTime * 190f) % (sw + 200f) + (sw + 200f)) % (sw + 200f) - 100f;
            float ry = ((i * 131f - stateTime * 680f) % (sh + 100f) + (sh + 100f)) % (sh + 100f);
            batch.draw(assets.getWhitePixel(), rx, ry, 0, 0, 1.5f, 26f, 1f, 1f, -14f, 0, 0, 2, 2, false, false);
        }

        // Title & Subtitle
        drawCentered(assets.getTitleFont(), "JPoE", sw * 0.5f, sh * 0.84f, new Color(0.92f, 0.76f, 0.44f, 1f));
        drawCentered(assets.getHeadingFont(), "THE TWILIGHT STRAND  —  OFFLINE & LAN ARPG", sw * 0.5f, sh * 0.74f, new Color(0.86f, 0.82f, 0.74f, 1f));
        drawCentered(small, "649-Node Passive Tree  |  Dual Wield 3D  |  Flat-Mana Auras  |  Corruption Stone  |  Local Character Persistence",
                sw * 0.5f, sh * 0.68f, new Color(0.70f, 0.68f, 0.62f, 1f));

        // Character Selection & Creation Dark-Fantasy Panel
        drawBox(assets, panelX, panelY, panelW, panelH,
                new Color(0.055f, 0.052f, 0.058f, 0.92f), new Color(0.60f, 0.48f, 0.28f, 0.94f));

        // Left Column: Saved Exiles Roster
        ui.setColor(0.92f, 0.78f, 0.46f, 1f);
        ui.draw(batch, "SAVED EXILES (" + savedCharacters.size() + ")", listX, panelY + panelH - 14f);

        if (savedCharacters.isEmpty()) {
            small.setColor(0.62f, 0.58f, 0.54f, 1f);
            small.draw(batch, "No saved Exiles yet.", listX + 6f, panelY + panelH - 64f);
            small.draw(batch, "Create a Marauder on the right!", listX + 6f, panelY + panelH - 86f);
        } else {
            for (int i = 0; i < charRowRects.size(); i++) {
                var cs = savedCharacters.get(i);
                Rectangle r = charRowRects.get(i);
                boolean sel = (!creatingNew && i == selectedCharIndex);
                boolean hov = r.contains(mx, my);
                Color bg = sel ? new Color(0.24f, 0.16f, 0.08f, 0.96f)
                        : (hov ? new Color(0.13f, 0.12f, 0.14f, 0.94f) : new Color(0.08f, 0.075f, 0.085f, 0.92f));
                Color border = sel ? new Color(1f, 0.84f, 0.42f, 1f) : new Color(0.42f, 0.36f, 0.25f, 0.85f);
                drawBox(assets, r.x, r.y, r.width, r.height, bg, border);
                small.setColor(sel ? new Color(1f, 0.94f, 0.72f, 1f) : Color.WHITE);
                small.draw(batch, cs.name() + "  (Lv " + cs.level() + " " + cs.characterClass().getDisplayName() + ")", r.x + 10f, r.y + 22f);
            }
        }

        // Vertical bronze divider
        batch.setColor(0.46f, 0.38f, 0.24f, 0.75f);
        batch.draw(assets.getWhitePixel(), panelX + 328f, panelY + 14f, 1.5f, panelH - 28f);
        batch.setColor(Color.WHITE);

        // Right Column: Create New Marauder + Controls
        ui.setColor(0.92f, 0.78f, 0.46f, 1f);
        ui.draw(batch, creatingNew ? "CREATE NEW MARAUDER" : "CHARACTER DETAILS", rightX, panelY + panelH - 14f);

        small.setColor(0.78f, 0.75f, 0.68f, 1f);
        small.draw(batch, "Class: MARAUDER (Karui Strength)", rightX, panelY + panelH - 46f);

        // Name Input Box
        Color inBg = creatingNew ? new Color(0.14f, 0.12f, 0.10f, 0.98f) : new Color(0.08f, 0.075f, 0.085f, 0.92f);
        Color inBorder = creatingNew ? new Color(0.96f, 0.80f, 0.40f, 1f) : new Color(0.42f, 0.36f, 0.25f, 0.85f);
        drawBox(assets, nameInputRect.x, nameInputRect.y, nameInputRect.width, nameInputRect.height, inBg, inBorder);
        String cursor = (creatingNew && ((int) (stateTime * 2f) % 2 == 0)) ? "_" : "";
        String shownName = creatingNew
                ? (newCharName.toString() + cursor)
                : (selectedCharIndex >= 0 && selectedCharIndex < savedCharacters.size()
                    ? savedCharacters.get(selectedCharIndex).name() + "  [" + savedCharacters.get(selectedCharIndex).currentAreaId() + "]"
                    : newCharName.toString());
        small.setColor(Color.WHITE);
        small.draw(batch, "Name: " + shownName, nameInputRect.x + 10f, nameInputRect.y + 22f);

        // Keybind summary inside right panel
        small.setColor(0.72f, 0.78f, 0.86f, 0.95f);
        small.draw(batch, "[I] 12x5 Gear/Sockets  |  [C] Stats & Auras", rightX, panelY + 98f);
        small.draw(batch, "[P] 649-Node Tree  |  [M] Areas  |  [F5] Save", rightX, panelY + 76f);

        // "+ NEW MARAUDER" & "DELETE" buttons
        drawBox(assets, createNewButton.x, createNewButton.y, createNewButton.width, createNewButton.height,
                hoveredNew || creatingNew ? new Color(0.24f, 0.17f, 0.08f, 0.96f) : new Color(0.11f, 0.10f, 0.11f, 0.94f),
                hoveredNew || creatingNew ? new Color(0.96f, 0.82f, 0.42f, 1f) : new Color(0.48f, 0.40f, 0.26f, 0.9f));
        drawCentered(small, "+ NEW MARAUDER", createNewButton.x + createNewButton.width * 0.5f, createNewButton.y + 22f, Color.WHITE);

        boolean canDel = selectedCharIndex >= 0 && selectedCharIndex < savedCharacters.size();
        drawBox(assets, deleteCharButton.x, deleteCharButton.y, deleteCharButton.width, deleteCharButton.height,
                hoveredDel ? new Color(0.36f, 0.10f, 0.10f, 0.96f) : new Color(0.14f, 0.07f, 0.07f, canDel ? 0.94f : 0.45f),
                hoveredDel ? new Color(1f, 0.45f, 0.42f, 1f) : new Color(0.55f, 0.25f, 0.22f, canDel ? 0.9f : 0.45f));
        drawCentered(small, "DELETE", deleteCharButton.x + deleteCharButton.width * 0.5f, deleteCharButton.y + 22f,
                canDel ? new Color(1f, 0.76f, 0.72f, 1f) : new Color(0.5f, 0.42f, 0.42f, 0.7f));

        // Primary Button: Continue Selected Exile OR Create & Enter Wraeclast (3D PBR)
        String mainLabel = (!creatingNew && selectedCharIndex >= 0 && selectedCharIndex < savedCharacters.size())
                ? ("CONTINUE  " + savedCharacters.get(selectedCharIndex).name().toUpperCase() + "  (3D PBR)")
                : "CREATE & ENTER WRAECLAST (3D PBR)";
        Color btn3dBg = hovered3d ? new Color(0.34f, 0.14f, 0.08f, 0.96f) : new Color(0.18f, 0.09f, 0.06f, 0.94f);
        Color btn3dBorder = hovered3d ? new Color(1f, 0.88f, 0.48f, 1f) : new Color(0.80f, 0.64f, 0.36f, 1f);
        drawBox(assets, play3dButton.x, play3dButton.y, play3dButton.width, play3dButton.height, btn3dBg, btn3dBorder);
        drawCentered(assets.getHeadingFont(), mainLabel, sw * 0.5f, play3dButton.y + 36f,
                hovered3d ? Color.WHITE : new Color(0.98f, 0.88f, 0.64f, 1f));

        // Secondary Button: 2.5D Sprite Mode
        Color btn2dBg = hovered2d ? new Color(0.18f, 0.17f, 0.15f, 0.96f) : new Color(0.09f, 0.085f, 0.085f, 0.92f);
        Color btn2dBorder = hovered2d ? new Color(0.92f, 0.84f, 0.64f, 1f) : new Color(0.50f, 0.44f, 0.34f, 0.9f);
        drawBox(assets, play2dButton.x, play2dButton.y, play2dButton.width, play2dButton.height, btn2dBg, btn2dBorder);
        drawCentered(ui, "PLAY 2.5D SPRITE MODE", sw * 0.5f, play2dButton.y + 27f,
                hovered2d ? Color.WHITE : new Color(0.82f, 0.78f, 0.70f, 1f));

        // Personal best record
        bestRun.ifPresent(rec -> drawCentered(small,
                String.format("Personal Best Clear: %.1fs  |  Kills: %d  |  Level: %d",
                        rec.durationSeconds(), rec.kills(), rec.playerLevel()),
                sw * 0.5f, play2dButton.y - 18f, new Color(0.78f, 0.74f, 0.54f, 0.95f)));

        batch.end();
    }

    private void launchSelectedOrNew3D() {
        game.getAssets().getSounds().play(game.getAssets().getSounds().getGateOpen(), 0.5f);
        if (!creatingNew && selectedCharIndex >= 0 && selectedCharIndex < savedCharacters.size()) {
            game.loadAndStartCharacter3D(savedCharacters.get(selectedCharIndex).characterId());
        } else {
            String name = newCharName.toString().trim();
            game.startNewCharacter3D(name.isEmpty() ? "Marauder" : name);
        }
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
