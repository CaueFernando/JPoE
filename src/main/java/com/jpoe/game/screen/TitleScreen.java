package com.jpoe.game.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Cubemap;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.PerspectiveCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g3d.utils.DepthShaderProvider;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector3;
import com.jpoe.domain.CharacterClass;
import com.jpoe.domain.RunRecord;
import com.jpoe.game.JpoeGame;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.game.threeD.EntityActor3D;
import com.jpoe.game.threeD.ModelRegistry3D;
import com.jpoe.service.CharacterSaveService;
import net.mgsx.gltf.scene3d.attributes.PBRCubemapAttribute;
import net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute;
import net.mgsx.gltf.scene3d.lights.DirectionalLightEx;
import net.mgsx.gltf.scene3d.lights.PointLightEx;
import net.mgsx.gltf.scene3d.scene.Scene;
import net.mgsx.gltf.scene3d.scene.SceneManager;
import net.mgsx.gltf.scene3d.shaders.PBRShaderConfig;
import net.mgsx.gltf.scene3d.shaders.PBRShaderProvider;
import net.mgsx.gltf.scene3d.utils.IBLBuilder;

import java.util.EnumMap;
import java.util.Map;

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

    // Live 3D Idle Character Preview Stage (shows real animated Pedreiro / Secreto / Macumbeira!)
    private SceneManager previewSceneManager;
    private PerspectiveCamera previewCam;
    private ModelRegistry3D previewModels;
    private Cubemap previewDiffuseCube;
    private Cubemap previewSpecularCube;
    private Texture previewBrdfLUT;
    private final Map<CharacterClass, EntityActor3D> previewActors = new EnumMap<>(CharacterClass.class);
    private final Map<CharacterClass, Scene> previewWeapons = new EnumMap<>(CharacterClass.class);
    private final Map<CharacterClass, ModelRegistry3D.ModelEntry> previewWeaponEntries = new EnumMap<>(CharacterClass.class);
    private CharacterClass activePreviewClass = null;
    private float previewYawOffset = 0f;
    private boolean draggingPreview = false;
    private float lastDragX = 0f;
    private Rectangle previewStageRect = new Rectangle();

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
        init3DPreviewStage();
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
        if (previewCam != null) {
            previewCam.viewportWidth = width;
            previewCam.viewportHeight = height;
            previewCam.update();
        }
    }

    private void init3DPreviewStage() {
        if (previewSceneManager != null) return;
        try {
            previewCam = new PerspectiveCamera(33f, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
            previewCam.position.set(0f, 1.15f, 5.75f);
            previewCam.lookAt(0f, 0.88f, 0f);
            previewCam.near = 0.2f;
            previewCam.far = 40f;
            previewCam.update();

            PBRShaderConfig config = PBRShaderProvider.createDefaultConfig();
            config.numDirectionalLights = 2;
            config.numPointLights = 2;
            config.numBones = 76;
            com.badlogic.gdx.graphics.g3d.shaders.DepthShader.Config depthConfig = PBRShaderProvider.createDefaultDepthConfig();
            depthConfig.numBones = 76;

            previewSceneManager = new SceneManager(
                    PBRShaderProvider.createDefault(config),
                    PBRShaderProvider.createDefaultDepth(depthConfig)
            );
            previewSceneManager.setCamera(previewCam);

            // Warm campfire key light + cool twilight rim light so characters look dramatic!
            DirectionalLightEx keyLight = new DirectionalLightEx();
            keyLight.set(1.0f, 0.78f, 0.56f, -0.35f, -0.55f, -0.75f);
            keyLight.intensity = 2.6f;
            previewSceneManager.environment.add(keyLight);

            DirectionalLightEx rimLight = new DirectionalLightEx();
            rimLight.set(0.45f, 0.62f, 0.95f, 0.55f, -0.25f, 0.80f);
            rimLight.intensity = 1.6f;
            previewSceneManager.environment.add(rimLight);

            PointLightEx campfireGlow = new PointLightEx();
            campfireGlow.set(1.0f, 0.52f, 0.16f, 1.45f, 0.75f, 1.65f, 14f);
            previewSceneManager.environment.add(campfireGlow);

            IBLBuilder ibl = IBLBuilder.createOutdoor(keyLight);
            previewDiffuseCube = ibl.buildIrradianceMap(64);
            previewSpecularCube = ibl.buildRadianceMap(6);
            ibl.dispose();

            previewBrdfLUT = new Texture(Gdx.files.classpath("net/mgsx/gltf/shaders/brdfLUT.png"));
            previewSceneManager.setAmbientLight(0.32f);
            previewSceneManager.environment.set(new PBRTextureAttribute(PBRTextureAttribute.BRDFLUTTexture, previewBrdfLUT));
            previewSceneManager.environment.set(PBRCubemapAttribute.createSpecularEnv(previewSpecularCube));
            previewSceneManager.environment.set(PBRCubemapAttribute.createDiffuseEnv(previewDiffuseCube));

            previewModels = new ModelRegistry3D();
            previewModels.loadCharacterShowcaseOnly();

            for (CharacterClass cc : CharacterClass.values()) {
                ModelRegistry3D.ModelEntry me = previewModels.get(cc.getModelKey());
                if (me != null) {
                    EntityActor3D actor = new EntityActor3D(me);
                    previewActors.put(cc, actor);
                    String wKey = switch (cc) {
                        case SECRETO -> "weapon_dagger";
                        case MACUMBEIRA -> "weapon_wand";
                        case PEDREIRO -> "weapon_club";
                    };
                    ModelRegistry3D.ModelEntry we = previewModels.get(wKey);
                    if (we != null) {
                        previewWeapons.put(cc, we.createScene());
                        previewWeaponEntries.put(cc, we);
                    }
                }
            }
        } catch (Exception ignored) {
            previewSceneManager = null;
        }
    }

    private void syncAndRender3DPreview(float delta, CharacterClass desiredClass, float mx, float my) {
        if (previewSceneManager == null || desiredClass == null) return;

        // Interactive click-drag rotation on center stage!
        if (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT) && previewStageRect.contains(mx, my)) {
            draggingPreview = true;
            lastDragX = mx;
        }
        if (!Gdx.input.isButtonPressed(Input.Buttons.LEFT)) {
            draggingPreview = false;
        }
        if (draggingPreview) {
            previewYawOffset += (mx - lastDragX) * 0.65f;
            lastDragX = mx;
        }

        if (activePreviewClass != desiredClass) {
            if (activePreviewClass != null) {
                EntityActor3D prevA = previewActors.get(activePreviewClass);
                if (prevA != null) previewSceneManager.removeScene(prevA.getScene());
                Scene prevW = previewWeapons.get(activePreviewClass);
                if (prevW != null) previewSceneManager.removeScene(prevW);
            }
            activePreviewClass = desiredClass;
            EntityActor3D nextA = previewActors.get(desiredClass);
            if (nextA != null) previewSceneManager.addScene(nextA.getScene());
            Scene nextW = previewWeapons.get(desiredClass);
            if (nextW != null) previewSceneManager.addScene(nextW);
        }

        EntityActor3D actor = previewActors.get(activePreviewClass);
        if (actor == null) return;

        // Play live Idle animation with gentle heroic presence sway + user drag rotation!
        float yawDeg = 14f + MathUtils.sin(stateTime * 0.65f) * 14f + previewYawOffset;
        actor.updateTransformAndPose(0f, 0f, 0f,
                MathUtils.sinDeg(yawDeg), -MathUtils.cosDeg(yawDeg),
                false, 0f, 0f, 0f, null, 1f, false, 0, false, true, delta);
        // Override transform cleanly onto the beach sand pedestal (grounded right above Saved Exiles box!)
        float sc = actor.getEntry().normScale() * 0.90f;
        actor.getScene().modelInstance.transform.idt()
                .translate(0f, -0.22f, 0f)
                .rotate(Vector3.Y, yawDeg)
                .scale(sc, sc, sc);

        previewSceneManager.update(delta);

        Scene weaponScene = previewWeapons.get(activePreviewClass);
        if (weaponScene != null) {
            actor.attachWeaponToRightHand(weaponScene, previewWeaponEntries.get(activePreviewClass));
        }

        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT);
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        previewCam.update();
        previewSceneManager.render();
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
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
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);

        GameAssets assets = game.getAssets();
        uiCam.update();
        batch.setProjectionMatrix(uiCam.combined);

        // Pass 1: Atmospheric dark-fantasy backdrop
        batch.begin();
        renderBackdrop(assets, sw, sh);
        batch.end();

        // Pass 2: LIVE 3D Animated Idle Character Preview in center stage!
        CharacterClass previewClass = (!creatingNew && selectedSavedIndex >= 0 && selectedSavedIndex < savedCharacters.size())
                ? savedCharacters.get(selectedSavedIndex).characterClass()
                : getSelectedPlayableClass();
        syncAndRender3DPreview(delta, previewClass, mx, my);

        // Pass 3: Crisp UI Panels, Ornate Class Portraits, Roster & Action Buttons on top!
        batch.begin();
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
        int savedClickCount = Math.min(savedRowRects.size(), savedCharacters.size());
        for (int i = 0; i < savedClickCount; i++) {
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
            computeLayout(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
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

            // Ornate Class Portrait (Pedreiro / Secreto / Macumbeira)
            Texture icon = cc.playable()
                    ? assets.getClassPortrait(cc.playableClass())
                    : assets.getIconSwordTex();
            drawBox(assets, r.x + 5f, r.y + 5f, 38f, 38f, new Color(0.04f, 0.04f, 0.05f, 1f), border);
            batch.setColor(cc.playable() ? Color.WHITE : new Color(0.50f, 0.50f, 0.54f, 0.72f));
            batch.draw(icon, r.x + 6f, r.y + 6f, 36f, 36f);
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

        // Interactive 3D Idle Hero Showcase stage bounds (drag horizontally to rotate!)
        float stageH = Math.min(340f, sh * 0.42f);
        float stageW = Math.min(360f, Math.max(240f, centerW - 40f));
        float stageY = panelBottom + 178f;
        previewStageRect.set(sw * 0.5f - stageW * 0.5f, stageY, stageW, stageH);

        // Fallback to static sprite ONLY if 3D preview failed to initialize
        if (previewSceneManager == null) {
            Texture heroTex = assets.getMarauderTex();
            float heroH = Math.min(280f, sh * 0.33f);
            float heroW = heroH * ((float) heroTex.getWidth() / Math.max(1, heroTex.getHeight()));
            batch.setColor(1f, 0.96f, 0.92f, 0.98f);
            batch.draw(heroTex, sw * 0.5f - heroW * 0.5f, stageY, heroW, heroH);
            batch.setColor(Color.WHITE);
        }

        // Active Exile nameplate cleanly above the 3D hero's head + subtle drag-to-rotate hint above roster
        CharacterClass previewClass = (!creatingNew && selectedSavedIndex >= 0 && selectedSavedIndex < savedCharacters.size())
                ? savedCharacters.get(selectedSavedIndex).characterClass()
                : getSelectedPlayableClass();
        String activeName = (!creatingNew && selectedSavedIndex >= 0 && selectedSavedIndex < savedCharacters.size())
                ? savedCharacters.get(selectedSavedIndex).name() + "  (Lv " + savedCharacters.get(selectedSavedIndex).level()
                  + " " + savedCharacters.get(selectedSavedIndex).characterClass().getDisplayName() + ")"
                : ((charNameInput.isEmpty() ? "Novo Exilado" : charNameInput.toString()) + "  (Lv 1 " + previewClass.getDisplayName() + ")");
        drawCentered(assets.getUiFont(), activeName, sw * 0.5f, Math.min(sh - 166f, stageY + stageH + 44f), new Color(0.98f, 0.88f, 0.62f, 1f));
        drawCentered(assets.getSmallFont(), "Arraste o personagem para girar 360°", sw * 0.5f, panelBottom + 186f, new Color(0.76f, 0.72f, 0.62f, 0.82f));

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
            int visibleCount = Math.min(savedRowRects.size(), savedCharacters.size());
            for (int i = 0; i < visibleCount; i++) {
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
        if (previewSceneManager != null) {
            previewSceneManager.dispose();
            previewSceneManager = null;
        }
        if (previewModels != null) {
            previewModels.dispose();
            previewModels = null;
        }
        if (previewDiffuseCube != null) previewDiffuseCube.dispose();
        if (previewSpecularCube != null) previewSpecularCube.dispose();
        if (previewBrdfLUT != null) previewBrdfLUT.dispose();
    }
}
