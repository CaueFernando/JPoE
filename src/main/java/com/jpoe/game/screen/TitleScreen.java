package com.jpoe.game.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.jpoe.domain.CharacterClass;
import com.jpoe.domain.RunRecord;
import com.jpoe.game.JpoeGame;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.service.CharacterSaveService;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Dark-fantasy Character Creation & Selection entry screen for J-Path Of Ednaldo (JPoE),
 * supporting seamless entry into Offline Single-Player (3D/2.5D) or the LAN Multiplayer Lobby.
 */
public class TitleScreen extends ScreenAdapter {

    private record ClassCard(String name, String subtitle, String description, CharacterClass playableClass) {
        boolean playable() { return playableClass != null; }
    }

    private static final List<ClassCard> CLASSES = List.of(
            new ClassCard("Pedreiro", "Força (STR) — Corpo-a-Corpo",
                    CharacterClass.PEDREIRO.getDescription(), CharacterClass.PEDREIRO),
            new ClassCard("Secreto", "Destreza (DEX) — Assassino",
                    CharacterClass.SECRETO.getDescription(), CharacterClass.SECRETO),
            new ClassCard("Macumbeira", "Inteligência (INT) — Maga",
                    CharacterClass.MACUMBEIRA.getDescription(), CharacterClass.MACUMBEIRA),
            new ClassCard("Duelista", "FOR / DES — Em breve",
                    "Em breve: Combate com duas armas (Dual Wield), bloqueio ágil e sangramento.", null),
            new ClassCard("Templário", "FOR / INT — Em breve",
                    "Em breve: Golpes elementais, auras amplificadas e defesa híbrida.", null),
            new ClassCard("Herdeira", "Híbrida — Em breve",
                    "Em breve: Classe versátil conectada ao centro da Árvore de Passivas.", null)
    );

    private final JpoeGame game;
    private final SpriteBatch batch;
    private final OrthographicCamera uiCam;
    private final GlyphLayout layout = new GlyphLayout();
    private float stateTime;

    // Interactive layout rectangles
    private final List<Rectangle> classRowRects = new ArrayList<>();
    private final List<Rectangle> savedRowRects = new ArrayList<>();
    private Rectangle nameInputRect = new Rectangle();
    private Rectangle cbStandardRect = new Rectangle();
    private Rectangle cbHardcoreRect = new Rectangle();
    private Rectangle cbSsfRect = new Rectangle();
    private Rectangle privacyToggleRect = new Rectangle();
    private Rectangle cbTradeRect = new Rectangle();
    private Rectangle newCharBtnRect = new Rectangle();
    private Rectangle deleteCharBtnRect = new Rectangle();
    private Rectangle startSoloBtnRect = new Rectangle();
    private Rectangle lanLobbyBtnRect = new Rectangle();
    private Rectangle exitBtnRect = new Rectangle();

    // Character & Mode state
    private List<CharacterSaveService.CharacterSummary> savedCharacters = new ArrayList<>();
    private int selectedClassIndex = 0;
    private int selectedSavedIndex = -1;
    private boolean creatingNew = true;
    private final StringBuilder charNameInput = new StringBuilder("Pedreiro_LAN");
    private boolean hardcoreMode = false;
    private boolean ssfMode = false;
    private boolean lanVisible = true;
    private boolean lanTradingEnabled = true;
    private String noticeText = "";
    private float noticeTimer = 0f;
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
            selectedSavedIndex = -1;
            creatingNew = true;
        } else {
            if (selectedSavedIndex < 0 || selectedSavedIndex >= savedCharacters.size()) {
                selectedSavedIndex = 0;
            }
            creatingNew = false;
        }
    }

    private void showNotice(String msg) {
        this.noticeText = msg;
        this.noticeTimer = 3.2f;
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
                    if (!charNameInput.isEmpty()) {
                        charNameInput.deleteCharAt(charNameInput.length() - 1);
                    }
                    return true;
                }
                if ((Character.isLetterOrDigit(character) || character == '_' || character == '-' || character == ' ')
                        && charNameInput.length() < 18) {
                    charNameInput.append(character);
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
        if (noticeTimer > 0f) noticeTimer = Math.max(0f, noticeTimer - delta);

        float sw = Gdx.graphics.getWidth();
        float sh = Gdx.graphics.getHeight();
        computeLayout(sw, sh);

        float mx = Gdx.input.getX();
        float my = sh - Gdx.input.getY();

        if (handleInput(mx, my)) {
            return;
        }

        Gdx.gl.glClearColor(0.025f, 0.028f, 0.036f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        uiCam.update();
        batch.setProjectionMatrix(uiCam.combined);
        batch.begin();

        GameAssets assets = game.getAssets();
        renderBackdrop(assets, sw, sh);
        renderTopLogo(assets, sw, sh);
        renderLeftClassesPanel(assets, sw, sh, mx, my);
        renderCenterStageAndRoster(assets, sw, sh, mx, my);
        renderRightConfigPanel(assets, sw, sh, mx, my);
        renderBottomButtons(assets, sw, sh, mx, my);

        batch.end();
    }

    private void computeLayout(float sw, float sh) {
        float sideMargin = Math.max(22f, sw * 0.025f);
        float sideW = Math.min(340f, sw * 0.245f);
        float panelBottom = 104f;
        float panelTop = sh - 152f;
        float panelH = Math.max(420f, panelTop - panelBottom);

        // Left: Classes list hitboxes
        classRowRects.clear();
        float lx = sideMargin + 14f;
        float rowW = sideW - 28f;
        float rowH = 48f;
        float startY = panelBottom + panelH - 54f;
        for (int i = 0; i < CLASSES.size(); i++) {
            classRowRects.add(new Rectangle(lx, startY - (i + 1) * rowH - i * 8f, rowW, rowH));
        }

        // Center bottom: Saved Exiles roster (compact 3-slot strip below hero showcase)
        savedRowRects.clear();
        float centerX = sideMargin + sideW + 22f;
        float centerW = sw - 2f * (sideMargin + sideW + 22f);
        float rosterW = Math.min(480f, Math.max(300f, centerW - 12f));
        float rosterX = sw * 0.5f - rosterW * 0.5f;
        float rosterBaseY = panelBottom + 48f;
        int visibleSaved = Math.min(3, savedCharacters.size());
        for (int i = 0; i < visibleSaved; i++) {
            savedRowRects.add(new Rectangle(rosterX + 10f, rosterBaseY + 86f - i * 34f, rosterW - 20f, 30f));
        }
        newCharBtnRect.set(rosterX + 10f, panelBottom + 8f, rosterW * 0.62f - 14f, 32f);
        deleteCharBtnRect.set(rosterX + rosterW * 0.62f + 4f, panelBottom + 8f, rosterW * 0.38f - 14f, 32f);

        // Right: Character Local/LAN Configuration hitboxes
        float rx = sw - sideMargin - sideW + 16f;
        float rw = sideW - 32f;
        float ryTop = panelBottom + panelH - 54f;
        nameInputRect.set(rx, ryTop - 52f, rw, 36f);
        cbStandardRect.set(rx, ryTop - 102f, rw, 28f);
        cbHardcoreRect.set(rx, ryTop - 134f, rw, 28f);
        cbSsfRect.set(rx, ryTop - 166f, rw, 28f);
        privacyToggleRect.set(rx, ryTop - 228f, rw, 34f);
        cbTradeRect.set(rx, ryTop - 270f, rw, 28f);

        // Bottom primary action bar (Solo 3D + LAN Lobby + Exit)
        float btnY = 28f;
        float mainW = 310f;
        float lanW = 290f;
        float exitW = 136f;
        float gap = 16f;
        float totalW = mainW + lanW + exitW + gap * 2f;
        float bx = sw * 0.5f - totalW * 0.5f;
        startSoloBtnRect.set(bx, btnY, mainW, 54f);
        lanLobbyBtnRect.set(bx + mainW + gap, btnY, lanW, 54f);
        exitBtnRect.set(bx + mainW + lanW + gap * 2f, btnY + 7f, exitW, 40f);
    }

    /** Returns true if a screen transition or app exit occurred so render() aborts before touching disposed Batch. */
    private boolean handleInput(float mx, float my) {
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            Gdx.app.exit();
            return true;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
            launchSolo3D();
            return true;
        }
        if (!Gdx.input.justTouched()) return false;

        // Left: Class selection
        for (int i = 0; i < classRowRects.size(); i++) {
            if (classRowRects.get(i).contains(mx, my)) {
                selectedClassIndex = i;
                game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.45f);
                ClassCard picked = CLASSES.get(i);
                if (!picked.playable()) {
                    showNotice(picked.name() + " chega em breve! Escolha Pedreiro, Secreto ou Macumbeira.");
                } else {
                    creatingNew = true;
                    selectedSavedIndex = -1;
                    String cur = charNameInput.toString();
                    if (cur.isEmpty() || cur.equals("Pedreiro_LAN") || cur.equals("Secreto_LAN") || cur.equals("Macumbeira_LAN")) {
                        charNameInput.setLength(0);
                        charNameInput.append(picked.name()).append("_LAN");
                    }
                    showNotice("Classe selecionada: " + picked.name() + " (" + picked.subtitle() + ")");
                }
                return false;
            }
        }

        // Center: Saved Exiles list
        for (int i = 0; i < savedRowRects.size(); i++) {
            if (savedRowRects.get(i).contains(mx, my)) {
                selectedSavedIndex = i;
                creatingNew = false;
                game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.45f);
                return false;
            }
        }
        if (newCharBtnRect.contains(mx, my) || nameInputRect.contains(mx, my)) {
            creatingNew = true;
            selectedSavedIndex = -1;
            game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.45f);
            return false;
        }
        if (deleteCharBtnRect.contains(mx, my) && !creatingNew && selectedSavedIndex >= 0 && selectedSavedIndex < savedCharacters.size()) {
            var target = savedCharacters.get(selectedSavedIndex);
            game.getCharacterSaveService().deleteCharacter(target.characterId());
            game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.45f);
            showNotice("Exilado '" + target.name() + "' removido.");
            refreshSavedCharacters();
            return false;
        }

        // Right: Mode checkboxes
        if (cbStandardRect.contains(mx, my)) {
            hardcoreMode = false;
            ssfMode = false;
            lanTradingEnabled = true;
            game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.4f);
            return false;
        }
        if (cbHardcoreRect.contains(mx, my)) {
            hardcoreMode = !hardcoreMode;
            game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.4f);
            return false;
        }
        if (cbSsfRect.contains(mx, my)) {
            ssfMode = !ssfMode;
            if (ssfMode) lanTradingEnabled = false;
            game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.4f);
            return false;
        }
        if (privacyToggleRect.contains(mx, my)) {
            lanVisible = !lanVisible;
            game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.4f);
            return false;
        }
        if (cbTradeRect.contains(mx, my) && !ssfMode) {
            lanTradingEnabled = !lanTradingEnabled;
            game.getAssets().getSounds().play(game.getAssets().getSounds().getLootPickup(), 0.4f);
            return false;
        }

        // Bottom actions
        if (startSoloBtnRect.contains(mx, my)) {
            launchSolo3D();
            return true;
        } else if (lanLobbyBtnRect.contains(mx, my)) {
            launchLanLobby();
            return true;
        } else if (exitBtnRect.contains(mx, my)) {
            Gdx.app.exit();
            return true;
        }
        return false;
    }

    private CharacterClass getSelectedPlayableClass() {
        ClassCard cc = CLASSES.get(Math.max(0, Math.min(selectedClassIndex, CLASSES.size() - 1)));
        return cc.playable() ? cc.playableClass() : CharacterClass.PEDREIRO;
    }

    private void launchSolo3D() {
        game.getAssets().getSounds().play(game.getAssets().getSounds().getGateOpen(), 0.55f);
        game.configureCharacterMode(hardcoreMode, ssfMode, lanTradingEnabled);
        if (!creatingNew && selectedSavedIndex >= 0 && selectedSavedIndex < savedCharacters.size()) {
            game.loadAndStartCharacter3D(savedCharacters.get(selectedSavedIndex).characterId());
        } else {
            CharacterClass chosen = getSelectedPlayableClass();
            String name = charNameInput.toString().trim();
            game.startNewCharacter3D(name.isEmpty() ? chosen.getDisplayName() : name, chosen);
        }
    }

    private void launchLanLobby() {
        game.getAssets().getSounds().play(game.getAssets().getSounds().getGateOpen(), 0.55f);
        String savedId = (!creatingNew && selectedSavedIndex >= 0 && selectedSavedIndex < savedCharacters.size())
                ? savedCharacters.get(selectedSavedIndex).characterId()
                : null;
        CharacterClass chosen = getSelectedPlayableClass();
        String name = charNameInput.toString().trim();
        game.openLanLobby(savedId, name.isEmpty() ? (chosen.getDisplayName() + "_LAN") : name,
                chosen, hardcoreMode, ssfMode, lanTradingEnabled);
    }

    private void renderBackdrop(GameAssets assets, float sw, float sh) {
        Texture bg = assets.getCharCreationBgTex();
        batch.setColor(0.94f, 0.92f, 0.90f, 1f);
        drawCover(bg, sw, sh);

        // Subtle dark atmospheric scrim so panels & logo pop crisply
        batch.setColor(0.02f, 0.025f, 0.035f, 0.34f);
        batch.draw(assets.getWhitePixel(), 0, 0, sw, sh);

        // Warm flickering campfire aura
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        float flicker = 0.85f + 0.15f * MathUtils.sin(stateTime * 6.2f) * MathUtils.cos(stateTime * 2.9f);
        batch.setColor(1.0f, 0.46f, 0.14f, 0.26f * flicker);
        batch.draw(assets.getSoftGlowTex(), sw * 0.52f - 240f, sh * 0.14f - 140f, 480f, 340f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        // Animated coastal storm rain
        batch.setColor(0.75f, 0.84f, 0.94f, 0.16f);
        for (int i = 0; i < 80; i++) {
            float rx = ((i * 107f - stateTime * 210f) % (sw + 200f) + (sw + 200f)) % (sw + 200f) - 100f;
            float ry = ((i * 149f - stateTime * 720f) % (sh + 100f) + (sh + 100f)) % (sh + 100f);
            batch.draw(assets.getWhitePixel(), rx, ry, 0, 0, 1.3f, 24f, 1f, 1f, -14f, 0, 0, 2, 2, false, false);
        }
        batch.setColor(Color.WHITE);
    }

    private void renderTopLogo(GameAssets assets, float sw, float sh) {
        Texture logo = assets.getTitleLogoTex();
        float logoH = Math.min(138f, sh * 0.165f);
        float aspect = (float) logo.getWidth() / Math.max(1, logo.getHeight());
        float logoW = logoH * aspect;
        batch.setColor(Color.WHITE);
        batch.draw(logo, sw * 0.5f - logoW * 0.5f, sh - logoH - 6f, logoW, logoH);

        // Gothic engraved subtitle ribbon
        float ribW = 470f;
        float ribH = 26f;
        float ribX = sw * 0.5f - ribW * 0.5f;
        float ribY = sh - logoH - 28f;
        drawBox(assets, ribX, ribY, ribW, ribH,
                new Color(0.055f, 0.048f, 0.042f, 0.92f), new Color(0.68f, 0.54f, 0.28f, 0.95f));
        drawCentered(assets.getSmallFont(),
                "CRIAÇÃO & SELEÇÃO DE PERSONAGEM  —  SOLO & LAN MULTIPLAYER",
                sw * 0.5f, ribY + 18f, new Color(0.95f, 0.84f, 0.56f, 1f));
    }

    private void renderLeftClassesPanel(GameAssets assets, float sw, float sh, float mx, float my) {
        float sideMargin = Math.max(22f, sw * 0.025f);
        float sideW = Math.min(340f, sw * 0.245f);
        float panelBottom = 104f;
        float panelH = Math.max(420f, sh - 152f - panelBottom);

        drawPanelFrame(assets, sideMargin, panelBottom, sideW, panelH, "CLASSES DISPONÍVEIS");

        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        for (int i = 0; i < CLASSES.size(); i++) {
            ClassCard cc = CLASSES.get(i);
            Rectangle r = classRowRects.get(i);
            boolean sel = (i == selectedClassIndex);
            boolean hov = r.contains(mx, my);

            Color bg = sel ? new Color(0.28f, 0.16f, 0.06f, 0.95f)
                    : (hov ? new Color(0.14f, 0.12f, 0.11f, 0.92f) : new Color(0.07f, 0.065f, 0.068f, 0.90f));
            Color border = sel ? new Color(1.0f, 0.82f, 0.36f, 1f)
                    : (cc.playable() ? new Color(0.55f, 0.44f, 0.26f, 0.92f) : new Color(0.32f, 0.28f, 0.24f, 0.72f));
            drawBox(assets, r.x, r.y, r.width, r.height, bg, border);

            // Small class emblem square (Red = Pedreiro, Green = Secreto, Blue = Macumbeira)
            Texture icon = (i == 0) ? assets.getIconAxeTex()
                    : (i == 1 ? assets.getGreenGemTex()
                    : (i == 2 ? assets.getBlueGemTex() : assets.getIconSwordTex()));
            drawBox(assets, r.x + 6f, r.y + 6f, 36f, 36f, new Color(0.04f, 0.04f, 0.05f, 1f), border);
            batch.setColor(cc.playable() ? Color.WHITE : new Color(0.55f, 0.55f, 0.58f, 0.75f));
            batch.draw(icon, r.x + 9f, r.y + 9f, 30f, 30f);
            batch.setColor(Color.WHITE);

            ui.setColor(sel ? new Color(1f, 0.92f, 0.62f, 1f) : (cc.playable() ? Color.WHITE : new Color(0.68f, 0.66f, 0.62f, 0.88f)));
            ui.draw(batch, cc.name(), r.x + 50f, r.y + 39f);

            small.setColor(cc.playable() ? new Color(0.82f, 0.76f, 0.62f, 1f) : new Color(0.58f, 0.56f, 0.54f, 0.85f));
            small.draw(batch, cc.subtitle(), r.x + 50f, r.y + 18f);

            // Status pill on right edge
            String badge = cc.playable() ? "ATIVO" : "BREVE";
            small.setColor(cc.playable() ? new Color(0.38f, 0.95f, 0.54f, 1f) : new Color(0.62f, 0.58f, 0.52f, 0.85f));
            layout.setText(small, badge);
            small.draw(batch, badge, r.x + r.width - layout.width - 10f, r.y + 29f);
        }

        // Selected class description box at bottom of left panel
        ClassCard chosen = CLASSES.get(selectedClassIndex);
        float descY = panelBottom + 14f;
        float descH = Math.max(76f, classRowRects.get(classRowRects.size() - 1).y - descY - 12f);
        drawBox(assets, sideMargin + 14f, descY, sideW - 28f, descH,
                new Color(0.045f, 0.042f, 0.045f, 0.92f), new Color(0.45f, 0.36f, 0.22f, 0.85f));
        small.setColor(0.95f, 0.82f, 0.46f, 1f);
        small.draw(batch, chosen.name().toUpperCase() + (chosen.playable() ? "  —  PRONTO" : "  —  FUTURO"),
                sideMargin + 22f, descY + descH - 10f);
        drawWrappedText(small, chosen.description(), sideMargin + 22f, descY + descH - 30f, sideW - 44f,
                new Color(0.82f, 0.80f, 0.74f, 0.95f));
    }

    private void renderCenterStageAndRoster(GameAssets assets, float sw, float sh, float mx, float my) {
        float sideMargin = Math.max(22f, sw * 0.025f);
        float sideW = Math.min(340f, sw * 0.245f);
        float panelBottom = 104f;
        float centerW = sw - 2f * (sideMargin + sideW + 22f);

        // Hero Marauder standing on the beach stage
        Texture heroTex = assets.getMarauderTex();
        float heroH = Math.min(280f, sh * 0.33f);
        float heroW = heroH * ((float) heroTex.getWidth() / Math.max(1, heroTex.getHeight()));
        float heroX = sw * 0.5f - heroW * 0.5f;
        float heroY = panelBottom + 178f;

        batch.setColor(0f, 0f, 0f, 0.45f);
        batch.draw(assets.getShadowEllipseTex(), sw * 0.5f - heroW * 0.48f, heroY - 12f, heroW * 0.96f, 34f);
        batch.setColor(1f, 0.96f, 0.92f, 0.98f);
        batch.draw(heroTex, heroX, heroY, heroW, heroH);
        batch.setColor(Color.WHITE);

        // Active Exile nameplate above hero
        CharacterClass previewClass = getSelectedPlayableClass();
        String activeName = (!creatingNew && selectedSavedIndex >= 0 && selectedSavedIndex < savedCharacters.size())
                ? savedCharacters.get(selectedSavedIndex).name() + "  (Lv " + savedCharacters.get(selectedSavedIndex).level()
                  + " " + savedCharacters.get(selectedSavedIndex).characterClass().getDisplayName() + ")"
                : ((charNameInput.isEmpty() ? "Novo Exilado" : charNameInput.toString()) + "  (Lv 1 " + previewClass.getDisplayName() + ")");
        drawCentered(assets.getUiFont(), activeName, sw * 0.5f, heroY + heroH + 22f, new Color(0.98f, 0.88f, 0.62f, 1f));

        // Compact Saved Exiles Roster Panel right below hero feet
        float rosterW = Math.min(480f, Math.max(300f, centerW - 12f));
        float rosterX = sw * 0.5f - rosterW * 0.5f;
        float rosterH = 166f;
        drawPanelFrame(assets, rosterX, panelBottom, rosterW, rosterH,
                "EXILADOS SALVOS LOCALMENTE (" + savedCharacters.size() + ")");

        BitmapFont small = assets.getSmallFont();
        if (savedCharacters.isEmpty()) {
            drawCentered(small, "Nenhum personagem salvo ainda. Digite seu nome à direita!",
                    sw * 0.5f, panelBottom + 104f, new Color(0.74f, 0.72f, 0.66f, 1f));
        } else {
            for (int i = 0; i < savedRowRects.size(); i++) {
                var cs = savedCharacters.get(i);
                Rectangle r = savedRowRects.get(i);
                boolean sel = !creatingNew && i == selectedSavedIndex;
                boolean hov = r.contains(mx, my);
                drawBox(assets, r.x, r.y, r.width, r.height,
                        sel ? new Color(0.28f, 0.17f, 0.06f, 0.96f) : (hov ? new Color(0.14f, 0.13f, 0.14f, 0.92f) : new Color(0.07f, 0.068f, 0.075f, 0.90f)),
                        sel ? new Color(1f, 0.84f, 0.38f, 1f) : new Color(0.42f, 0.35f, 0.24f, 0.85f));
                small.setColor(sel ? new Color(1f, 0.95f, 0.74f, 1f) : Color.WHITE);
                small.draw(batch, cs.name() + "  —  Lv " + cs.level() + " " + cs.characterClass().getDisplayName()
                        + "  [" + cs.currentAreaId() + "]", r.x + 10f, r.y + 20f);
            }
        }

        // "+ NOVO EXILADO" & "DELETAR" buttons
        boolean hovNew = newCharBtnRect.contains(mx, my);
        drawBox(assets, newCharBtnRect.x, newCharBtnRect.y, newCharBtnRect.width, newCharBtnRect.height,
                creatingNew || hovNew ? new Color(0.26f, 0.18f, 0.07f, 0.96f) : new Color(0.10f, 0.09f, 0.10f, 0.94f),
                creatingNew || hovNew ? new Color(0.98f, 0.82f, 0.40f, 1f) : new Color(0.48f, 0.40f, 0.26f, 0.90f));
        drawCentered(small, "+ CRIAR NOVO EXILADO", newCharBtnRect.x + newCharBtnRect.width * 0.5f, newCharBtnRect.y + 21f, Color.WHITE);

        boolean canDel = !creatingNew && selectedSavedIndex >= 0 && selectedSavedIndex < savedCharacters.size();
        boolean hovDel = canDel && deleteCharBtnRect.contains(mx, my);
        drawBox(assets, deleteCharBtnRect.x, deleteCharBtnRect.y, deleteCharBtnRect.width, deleteCharBtnRect.height,
                hovDel ? new Color(0.40f, 0.10f, 0.10f, 0.96f) : new Color(0.15f, 0.07f, 0.07f, canDel ? 0.92f : 0.45f),
                hovDel ? new Color(1f, 0.46f, 0.42f, 1f) : new Color(0.55f, 0.26f, 0.24f, canDel ? 0.90f : 0.45f));
        drawCentered(small, "DELETAR", deleteCharBtnRect.x + deleteCharBtnRect.width * 0.5f, deleteCharBtnRect.y + 21f,
                canDel ? new Color(1f, 0.78f, 0.74f, 1f) : new Color(0.50f, 0.44f, 0.44f, 0.7f));

        if (noticeTimer > 0f && !noticeText.isEmpty()) {
            drawCentered(small, noticeText, sw * 0.5f, panelBottom + rosterH + 18f, new Color(1f, 0.86f, 0.42f, 1f));
        }
    }

    private void renderRightConfigPanel(GameAssets assets, float sw, float sh, float mx, float my) {
        float sideMargin = Math.max(22f, sw * 0.025f);
        float sideW = Math.min(340f, sw * 0.245f);
        float panelBottom = 104f;
        float panelH = Math.max(420f, sh - 152f - panelBottom);
        float panelX = sw - sideMargin - sideW;

        drawPanelFrame(assets, panelX, panelBottom, sideW, panelH, "CONFIGURAÇÕES (LOCAL & LAN)");

        BitmapFont small = assets.getSmallFont();
        float rx = panelX + 16f;

        // Player / Exile Name Input
        small.setColor(0.84f, 0.78f, 0.64f, 1f);
        small.draw(batch, "NOME DO JOGADOR / EXILADO:", rx, nameInputRect.y + nameInputRect.height + 16f);
        drawBox(assets, nameInputRect.x, nameInputRect.y, nameInputRect.width, nameInputRect.height,
                creatingNew ? new Color(0.14f, 0.11f, 0.08f, 0.98f) : new Color(0.07f, 0.068f, 0.075f, 0.92f),
                creatingNew ? new Color(0.98f, 0.80f, 0.36f, 1f) : new Color(0.45f, 0.38f, 0.26f, 0.90f));
        String cursor = (creatingNew && ((int) (stateTime * 2f) % 2 == 0)) ? "_" : "";
        String shown = creatingNew
                ? (charNameInput.toString() + cursor)
                : (selectedSavedIndex >= 0 && selectedSavedIndex < savedCharacters.size()
                    ? savedCharacters.get(selectedSavedIndex).name() : charNameInput.toString());
        assets.getUiFont().setColor(Color.WHITE);
        assets.getUiFont().draw(batch, shown, nameInputRect.x + 10f, nameInputRect.y + 25f);

        // Mode checkboxes (matching Image 2!)
        boolean isStandard = !hardcoreMode && !ssfMode;
        drawCheckbox(assets, cbStandardRect, isStandard, "Modo Padrão (LAN Standard)", cbStandardRect.contains(mx, my));
        drawCheckbox(assets, cbHardcoreRect, hardcoreMode, "Modo Hardcore (Morte Permanente)", cbHardcoreRect.contains(mx, my));
        drawCheckbox(assets, cbSsfRect, ssfMode, "Autossuficiente (LAN SSF / Sem Trocas)", cbSsfRect.contains(mx, my));

        // Privacy selector
        small.setColor(0.84f, 0.78f, 0.64f, 1f);
        small.draw(batch, "PRIVACIDADE NA REDE:", rx, privacyToggleRect.y + privacyToggleRect.height + 16f);
        boolean hovPriv = privacyToggleRect.contains(mx, my);
        drawBox(assets, privacyToggleRect.x, privacyToggleRect.y, privacyToggleRect.width, privacyToggleRect.height,
                hovPriv ? new Color(0.16f, 0.14f, 0.12f, 0.96f) : new Color(0.08f, 0.075f, 0.08f, 0.94f),
                hovPriv ? new Color(0.96f, 0.80f, 0.40f, 1f) : new Color(0.48f, 0.40f, 0.26f, 0.90f));
        small.setColor(lanVisible ? new Color(0.46f, 0.94f, 0.74f, 1f) : new Color(0.86f, 0.78f, 0.56f, 1f));
        small.draw(batch, lanVisible ? "Visível na Rede Local (LAN)" : "Somente Single-Player Offline",
                privacyToggleRect.x + 10f, privacyToggleRect.y + 22f);

        drawCheckbox(assets, cbTradeRect, !ssfMode && lanTradingEnabled, "Habilitar Trocas na LAN",
                !ssfMode && cbTradeRect.contains(mx, my));

        // Local Save Profile & Readiness summary card
        float cardY = panelBottom + 14f;
        float cardH = Math.max(106f, cbTradeRect.y - cardY - 14f);
        drawBox(assets, rx, cardY, sideW - 32f, cardH,
                new Color(0.045f, 0.044f, 0.052f, 0.94f), new Color(0.48f, 0.39f, 0.24f, 0.88f));
        small.setColor(0.95f, 0.84f, 0.50f, 1f);
        small.draw(batch, "PERFIL LOCAL (OFFLINE + LAN)", rx + 10f, cardY + cardH - 12f);
        small.setColor(0.76f, 0.82f, 0.88f, 1f);
        small.draw(batch, "Save: ./saves/  (Mesmo herói Solo & LAN)", rx + 10f, cardY + cardH - 34f);
        small.draw(batch, "Atalhos: [K] Codex  [I] Gear  [P] Árvore  [C] Stats", rx + 10f, cardY + cardH - 54f);
        small.setColor(0.42f, 0.94f, 0.64f, 1f);
        small.draw(batch, lanVisible ? "● Pronto para entrar na rede local." : "● Pronto para campanha Single-Player.",
                rx + 10f, cardY + cardH - 76f);
        bestRun.ifPresent(rec -> {
            small.setColor(0.84f, 0.76f, 0.48f, 0.95f);
            small.draw(batch, String.format("Recorde: %.1fs | Kills: %d | Lv %d",
                    rec.durationSeconds(), rec.kills(), rec.playerLevel()), rx + 10f, cardY + 18f);
        });
    }

    private void renderBottomButtons(GameAssets assets, float sw, float sh, float mx, float my) {
        // 1. Primary: INICIAR JORNADA (SOLO 3D)
        boolean hSolo = startSoloBtnRect.contains(mx, my);
        drawActionButton(assets, startSoloBtnRect,
                creatingNew ? "INICIAR JORNADA (SOLO 3D)" : "CONTINUAR JORNADA (3D)",
                "CAMPANHA OFFLINE 3D PBR",
                hSolo, new Color(0.36f, 0.16f, 0.06f, 0.96f), new Color(0.20f, 0.10f, 0.05f, 0.94f),
                new Color(1f, 0.86f, 0.44f, 1f));

        // 2. Highlight: LOBBY LAN (MULTIPLAYER)
        boolean hLan = lanLobbyBtnRect.contains(mx, my);
        drawActionButton(assets, lanLobbyBtnRect,
                "LOBBY LAN (MULTIPLAYER)",
                "HOSPEDAR OU ENTRAR VIA REDE LOCAL",
                hLan, new Color(0.12f, 0.24f, 0.36f, 0.96f), new Color(0.08f, 0.14f, 0.22f, 0.94f),
                new Color(0.56f, 0.86f, 1.0f, 1f));

        // 3. Secondary: SAIR
        boolean hExit = exitBtnRect.contains(mx, my);
        drawBox(assets, exitBtnRect.x, exitBtnRect.y, exitBtnRect.width, exitBtnRect.height,
                hExit ? new Color(0.34f, 0.10f, 0.10f, 0.95f) : new Color(0.11f, 0.07f, 0.07f, 0.92f),
                hExit ? new Color(1f, 0.48f, 0.44f, 1f) : new Color(0.52f, 0.28f, 0.26f, 0.90f));
        drawCentered(assets.getSmallFont(), "SAIR [ESC]", exitBtnRect.x + exitBtnRect.width * 0.5f, exitBtnRect.y + 25f,
                new Color(1f, 0.84f, 0.80f, 1f));
    }

    private void drawActionButton(GameAssets assets, Rectangle r, String title, String sub,
                                  boolean hovered, Color hoverBg, Color baseBg, Color accent) {
        drawBox(assets, r.x, r.y, r.width, r.height, hovered ? hoverBg : baseBg, hovered ? Color.WHITE : accent);
        drawCentered(assets.getUiFont(), title, r.x + r.width * 0.5f, r.y + 39f, hovered ? Color.WHITE : accent);
        drawCentered(assets.getSmallFont(), sub, r.x + r.width * 0.5f, r.y + 18f, new Color(0.84f, 0.82f, 0.76f, 0.92f));
    }

    private void drawCheckbox(GameAssets assets, Rectangle r, boolean checked, String label, boolean hovered) {
        float boxSz = 18f;
        float bx = r.x;
        float by = r.y + (r.height - boxSz) * 0.5f;
        drawBox(assets, bx, by, boxSz, boxSz,
                checked ? new Color(0.38f, 0.24f, 0.08f, 0.98f) : new Color(0.08f, 0.075f, 0.08f, 0.95f),
                hovered || checked ? new Color(0.98f, 0.80f, 0.38f, 1f) : new Color(0.48f, 0.40f, 0.28f, 0.90f));
        if (checked) {
            batch.setColor(1f, 0.86f, 0.42f, 1f);
            batch.draw(assets.getWhitePixel(), bx + 4f, by + 4f, boxSz - 8f, boxSz - 8f);
            batch.setColor(Color.WHITE);
        }
        assets.getSmallFont().setColor(hovered ? Color.WHITE : new Color(0.86f, 0.84f, 0.78f, 1f));
        assets.getSmallFont().draw(batch, label, bx + boxSz + 10f, r.y + 19f);
    }

    private void drawPanelFrame(GameAssets assets, float x, float y, float w, float h, String title) {
        drawBox(assets, x, y, w, h, new Color(0.045f, 0.042f, 0.046f, 0.90f), new Color(0.62f, 0.50f, 0.28f, 0.95f));
        batch.setColor(0.11f, 0.085f, 0.055f, 0.96f);
        batch.draw(assets.getWhitePixel(), x + 2f, y + h - 36f, w - 4f, 34f);
        batch.setColor(0.62f, 0.50f, 0.28f, 0.88f);
        batch.draw(assets.getWhitePixel(), x + 2f, y + h - 37f, w - 4f, 1.5f);
        batch.setColor(Color.WHITE);
        drawCentered(assets.getSmallFont(), title, x + w * 0.5f, y + h - 13f, new Color(0.96f, 0.84f, 0.52f, 1f));
    }

    private void drawCover(Texture tex, float sw, float sh) {
        float imgAspect = (float) tex.getWidth() / Math.max(1, tex.getHeight());
        float scrAspect = sw / Math.max(1f, sh);
        float drawW, drawH;
        if (scrAspect > imgAspect) {
            drawW = sw;
            drawH = sw / imgAspect;
        } else {
            drawH = sh;
            drawW = sh * imgAspect;
        }
        batch.draw(tex, (sw - drawW) * 0.5f, (sh - drawH) * 0.5f, drawW, drawH);
    }

    private void drawWrappedText(BitmapFont font, String text, float x, float y, float maxWidth, Color color) {
        font.setColor(color);
        String[] words = text.split(" ");
        StringBuilder line = new StringBuilder();
        float cy = y;
        for (String w : words) {
            String candidate = line.isEmpty() ? w : line + " " + w;
            layout.setText(font, candidate);
            if (layout.width > maxWidth && !line.isEmpty()) {
                font.draw(batch, line.toString(), x, cy);
                cy -= 18f;
                line = new StringBuilder(w);
            } else {
                line = new StringBuilder(candidate);
            }
        }
        if (!line.isEmpty()) {
            font.draw(batch, line.toString(), x, cy);
        }
        font.setColor(Color.WHITE);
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
