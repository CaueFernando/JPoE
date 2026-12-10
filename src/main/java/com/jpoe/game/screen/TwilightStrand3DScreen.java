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
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute;
import com.badlogic.gdx.graphics.g3d.model.Node;
import com.badlogic.gdx.graphics.g3d.shaders.DepthShader;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Intersector;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Plane;
import com.badlogic.gdx.math.Vector3;
import com.badlogic.gdx.math.collision.Ray;
import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.AreaDefinition;
import com.jpoe.domain.DamageResult;
import com.jpoe.domain.HotbarSlot;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemRarity;
import com.jpoe.domain.MonsterRarity;
import com.jpoe.domain.RunRecord;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SupportGemType;
import com.jpoe.game.JpoeGame;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.game.entity.Enemy;
import com.jpoe.game.entity.EnemyType;
import com.jpoe.game.entity.GroundLoot;
import com.jpoe.game.entity.Player;
import com.jpoe.game.entity.Projectile;
import com.jpoe.game.threeD.EntityActor3D;
import com.jpoe.game.threeD.ModelRegistry3D;
import com.jpoe.game.ui.AreaWaypointOverlay;
import com.jpoe.game.ui.CharacterSheetOverlay;
import com.jpoe.game.ui.InventoryOverlay;
import com.jpoe.game.ui.PassiveTreeOverlay;
import com.jpoe.game.ui.PoeHudRenderer;
import com.jpoe.game.ui.SkillCodexOverlay;
import com.jpoe.game.ui.StashOverlay;
import com.jpoe.game.ui.TownVendorOverlay;
import com.jpoe.game.world.MapProp;
import com.jpoe.game.world.TwilightStrandMap;
import com.jpoe.service.AreaService;
import com.jpoe.service.CharacterSaveService;
import com.jpoe.service.ProgressionService;
import net.mgsx.gltf.scene3d.attributes.FogAttribute;
import net.mgsx.gltf.scene3d.attributes.PBRCubemapAttribute;
import net.mgsx.gltf.scene3d.attributes.PBRFloatAttribute;
import net.mgsx.gltf.scene3d.attributes.PBRTextureAttribute;
import net.mgsx.gltf.scene3d.lights.DirectionalShadowLight;
import net.mgsx.gltf.scene3d.lights.PointLightEx;
import net.mgsx.gltf.scene3d.scene.Scene;
import net.mgsx.gltf.scene3d.scene.SceneManager;
import net.mgsx.gltf.scene3d.shaders.PBRShaderConfig;
import net.mgsx.gltf.scene3d.shaders.PBRShaderProvider;
import net.mgsx.gltf.scene3d.utils.IBLBuilder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 3D Isometric Path of Exile / Mu Online inspired Twilight Strand powered by gdx-gltf PBR.
 * Features:
 * - Real-time PBR lighting, IBL reflections, directional shadows & flickering brazier point lights
 * - Smooth 360-degree animated characters (supports drop-in Hugging Face / Mixamo .glb models!)
 * - Exact ground-plane & enemy-sphere raycasting + mouse wheel zoom
 * - Reuses 100% of Spring Boot CombatService, LootService, RunHistoryService, PoE HUD & SoundBank
 */
public class TwilightStrand3DScreen extends ScreenAdapter {

    private static final float S = ModelRegistry3D.WORLD_SCALE;

    private static class Vfx3D {
        Scene scene;
        float x, y, z, yawDeg, rollDeg, sweepDeg, maxScale, beamLen, life, maxLife, delayTimer;
        boolean expandRing;
        boolean groundDecal;
        boolean beamArc;
        boolean added;
    }

    private static class PlayerProjectile {
        SkillType skill;
        Scene scene;
        float x, y, vx, vy, radius, life, aoeMult;
        boolean piercing;
        int bouncesRemaining;
        final Set<Enemy> alreadyHit = new HashSet<>();
    }

    private static class Particle3D {
        Scene scene;
        float x, y, z;
        float vx, vy, vz;
        float gravity;
        float rotY, rotX, spinY, spinX;
        float baseScale;
        float life, maxLife;
        boolean bounceGround;
    }

    private static class FloatingText3D {
        float wx, wy, wz, life, maxLife, scale;
        String text;
        Color color = new Color();
    }

    private static class PendingSkillHit {
        SkillType skill;
        float timer;
        Enemy targetEnemy;
        float aimX, aimY;
    }

    private final JpoeGame game;
    private final GameBalanceProperties balance;
    private final AreaService areaService;
    private final ProgressionService progressionService;

    // 3D Rendering (gdx-gltf PBR)
    private SceneManager sceneManager;
    private PerspectiveCamera cam3d;
    private DirectionalShadowLight shadowLight;
    private Cubemap diffuseCubemap;
    private Cubemap specularCubemap;
    private Texture brdfLUT;
    private final ModelRegistry3D models = new ModelRegistry3D();

    // Dynamic lights
    private final List<PointLightEx> brazierLights = new ArrayList<>();
    private final List<Vector3> brazierPositions = new ArrayList<>();
    private PointLightEx heroLight;
    private PointLightEx bossRageLight;
    private PointLightEx impactFlashLight;
    private PointLightEx projectileLight;
    private final Vector3 impactFlashPos = new Vector3();
    private final Color impactFlashColor = new Color(1f, 0.8f, 0.35f, 1f);
    private float impactFlashTimer;
    private float impactFlashMax = 0.12f;
    private float impactFlashPeak = 80f;
    private float projectileTrailTimer;

    // 3D Scene bindings
    private Scene activeTerrainScene;
    private Scene oceanScene;
    private Scene foamScene;
    private final List<Scene> biomeStaticScenes = new ArrayList<>();
    private String currentBiomeAreaId = "";
    private boolean biomeHasOcean = true;
    private boolean biomeHasRain = true;
    private float bgClearR = 0.022f, bgClearG = 0.026f, bgClearB = 0.036f;
    private Scene chestScene;
    private Scene gateScene;
    private Scene moveRingScene;
    private Scene telegraphRingScene;
    private EntityActor3D playerActor;
    private Scene equippedWeaponScene;
    private ModelRegistry3D.ModelEntry equippedWeaponEntry;
    private String equippedWeaponKey = "";
    private Scene equippedOffHandScene;
    private ModelRegistry3D.ModelEntry equippedOffHandEntry;
    private String equippedOffHandKey = "";
    private boolean equippedOffHandIsShield = false;
    private final Map<Enemy, EntityActor3D> enemyActors = new HashMap<>();
    private final Map<Enemy, Scene> eliteAuraRings = new HashMap<>();
    private final Map<Enemy, Float> corpseDecayTimers = new HashMap<>();
    private final Map<Projectile, Scene> projectileScenes = new HashMap<>();
    private final Map<GroundLoot, Scene> lootGemScenes = new HashMap<>();
    private final Map<GroundLoot, Scene> lootBeamScenes = new HashMap<>();
    private final List<Vfx3D> activeVfx = new ArrayList<>();
    private final List<Particle3D> activeParticles = new ArrayList<>();
    private final List<PlayerProjectile> playerProjectiles = new ArrayList<>();
    private final List<FloatingText3D> floatingTexts = new ArrayList<>();
    private final List<PendingSkillHit> pendingHits = new ArrayList<>();

    // 2D HUD overlay
    private final SpriteBatch hudBatch = new SpriteBatch();
    private final ShapeRenderer shapes = new ShapeRenderer();
    private final OrthographicCamera hudCam = new OrthographicCamera();
    private final PoeHudRenderer hudRenderer = new PoeHudRenderer();
    private final InventoryOverlay inventoryOverlay = new InventoryOverlay();
    private final CharacterSheetOverlay characterSheetOverlay = new CharacterSheetOverlay();
    private final PassiveTreeOverlay passiveTreeOverlay = new PassiveTreeOverlay();
    private final AreaWaypointOverlay waypointOverlay = new AreaWaypointOverlay();
    private final SkillCodexOverlay skillCodexOverlay = new SkillCodexOverlay();
    private final TownVendorOverlay townVendorOverlay = new TownVendorOverlay();
    private final StashOverlay stashOverlay = new StashOverlay();
    private final GlyphLayout layout = new GlyphLayout();

    // Act 1 Town (Vila do Ednaldo) 3D NPCs, Stash, Waypoint & Coast Exit state
    private enum TownInteractKind { JOSE, AMANDA, CLEIDE, STASH, WAYPOINT, COAST_EXIT }
    private static class TownNpcInstance {
        TownInteractKind kind;
        String displayTitle;
        float x, y, yawDeg;
        EntityActor3D actor;
        Scene propScene;
    }
    private final List<TownNpcInstance> townEntities = new ArrayList<>();
    private TownNpcInstance pendingTownInteract;
    private boolean inSafeTown = false;
    private boolean townVendorOpen = false;
    private boolean stashOpen = false;

    // Gameplay state
    private final TwilightStrandMap map = new TwilightStrandMap();
    private final Plane groundPlane = new Plane(Vector3.Y, 0f);
    private final Vector3 tmpHit = new Vector3();
    private final Vector3 tmpProj = new Vector3();

    private Player player;
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Projectile> projectiles = new ArrayList<>();
    private final List<GroundLoot> groundLoots = new ArrayList<>();

    private Enemy hillock;
    private Enemy hoveredEnemy;
    private Enemy attackTarget;
    private SkillType approachAttackSkill = SkillType.HEAVY_STRIKE;
    private GroundLoot targetLoot;
    private boolean pendingChestInteract;
    private boolean pendingGateInteract;

    // Camera & juice
    private float zoomFactor = 1.0f;
    private float targetZoom = 1.0f;
    private float stateTime;
    private float runDuration;
    private float hitStopTimer;
    private float shakeIntensity;
    private float lightningAlpha;
    private float nextLightningTime = 8.5f;
    private float bannerTimer;
    private String bannerText = "";
    private float gateOpenAnim = 0f;
    private float chestOpenAnim = 0f;

    private float bossSlamStartX;
    private float bossSlamStartY;
    private float bossLeapHeight;

    private int kills;
    private int totalDamageDealt;
    private boolean gateUnlocked;
    private boolean inventoryOpen;
    private boolean characterSheetOpen;
    private boolean passiveTreeOpen;
    private boolean waypointOpen;
    private boolean skillCodexOpen;
    private boolean paused;
    private boolean victory;
    private boolean runRecorded;

    public TwilightStrand3DScreen(JpoeGame game) {
        this(game, null);
    }

    public TwilightStrand3DScreen(JpoeGame game, CharacterSaveService.LoadedCharacter loadedCharacter) {
        this.game = game;
        this.balance = game.getBalance();
        this.areaService = game.getAreaService();
        this.progressionService = game.getProgressionService();
        init3DScene();
        resetRun(loadedCharacter != null ? loadedCharacter.player() : null);
        // Persist initial character snapshot so newly created Marauders immediately show in roster
        game.saveActiveCharacter(player, areaService.getCurrentAreaId());
    }

    private void init3DScene() {
        cam3d = new PerspectiveCamera(36f, Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        cam3d.near = 0.4f;
        cam3d.far = 160f;

        PBRShaderConfig config = PBRShaderProvider.createDefaultConfig();
        config.numDirectionalLights = 1;
        config.numPointLights = 8;
        config.numBones = 76;
        DepthShader.Config depthConfig = PBRShaderProvider.createDefaultDepthConfig();
        depthConfig.numBones = 76;

        sceneManager = new SceneManager(
                PBRShaderProvider.createDefault(config),
                PBRShaderProvider.createDefaultDepth(depthConfig)
        );
        sceneManager.setCamera(cam3d);

        // Dark moody gothic moonlight + crisp directional shadows (Diablo 1 / PoE atmosphere!)
        shadowLight = new DirectionalShadowLight(2048, 2048, 36f, 36f, 1f, 85f);
        shadowLight.set(0.42f, 0.52f, 0.74f, -0.45f, -0.82f, -0.35f);
        shadowLight.intensity = 1.15f;
        sceneManager.environment.add(shadowLight);
        sceneManager.environment.set(new PBRFloatAttribute(PBRFloatAttribute.ShadowBias, 1f / 256f));

        // 3D Gothic Coastal Storm Fog — distant beach, cliffs, and foes emerge from ominous darkness!
        sceneManager.environment.set(ColorAttribute.createFog(0.022f, 0.026f, 0.036f, 1f));
        sceneManager.environment.set(FogAttribute.createFog(17f, 46f, 1.35f));

        // Low-key dark IBL reflections so firelight & hero Light Radius pop dramatically
        IBLBuilder iblBuilder = IBLBuilder.createOutdoor(shadowLight);
        diffuseCubemap = iblBuilder.buildIrradianceMap(128);
        specularCubemap = iblBuilder.buildRadianceMap(8);
        iblBuilder.dispose();

        brdfLUT = new Texture(Gdx.files.classpath("net/mgsx/gltf/shaders/brdfLUT.png"));
        sceneManager.setAmbientLight(0.14f);
        sceneManager.environment.set(new PBRTextureAttribute(PBRTextureAttribute.BRDFLUTTexture, brdfLUT));
        sceneManager.environment.set(PBRCubemapAttribute.createSpecularEnv(specularCubemap));
        sceneManager.environment.set(PBRCubemapAttribute.createDiffuseEnv(diffuseCubemap));

        // Classic Diablo "Light Radius" around the Marauder + Hillock Phase 2 Crimson Rage Light
        heroLight = new PointLightEx();
        heroLight.set(1.0f, 0.64f, 0.34f, 0f, 3.1f, 0f, 36f);
        sceneManager.environment.add(heroLight);

        bossRageLight = new PointLightEx();
        bossRageLight.set(1f, 0.14f, 0.06f, 0f, -20f, 0f, 0f);
        sceneManager.environment.add(bossRageLight);

        impactFlashLight = new PointLightEx();
        impactFlashLight.set(1f, 0.78f, 0.32f, 0f, -20f, 0f, 0f);
        sceneManager.environment.add(impactFlashLight);

        projectileLight = new PointLightEx();
        projectileLight.set(0.35f, 1f, 0.20f, 0f, -20f, 0f, 0f);
        sceneManager.environment.add(projectileLight);

        // Load drop-in .glb models (if present in ./models/) + procedural PBR fallbacks
        models.loadAll(game.getAssets().getSandTileTex(), map);

        // Pre-allocate 4 reusable biome PointLights (braziers / town campfire / cavern crystals / cathedral torches)
        for (int i = 0; i < 4; i++) {
            PointLightEx pl = new PointLightEx();
            pl.set(1.0f, 0.48f, 0.12f, 0f, -25f, 0f, 0f);
            sceneManager.environment.add(pl);
            brazierLights.add(pl);
            brazierPositions.add(new Vector3(0f, -25f, 0f));
        }

        // Reusable ocean & foam scenes (toggled dynamically per biome!)
        oceanScene = new Scene(models.getOceanModel());
        foamScene = new Scene(models.getFoamModel());

        // Reusable ground indicator rings
        moveRingScene = new Scene(models.getRingModel());
        moveRingScene.modelInstance.transform.setToTranslation(0, -10, 0);
        sceneManager.addScene(moveRingScene);

        telegraphRingScene = new Scene(models.getRingModel());
        telegraphRingScene.modelInstance.transform.setToTranslation(0, -10, 0);
        sceneManager.addScene(telegraphRingScene);
    }

    /**
     * Dynamically rebuilds the 3D PBR terrain, architecture, props, lighting, fog, and weather
     * for each of the 5 distinct areas (Twilight Strand Beach, Vila do Ednaldo Medieval Town,
     * Costa Tempestuosa Cliffs, Cavernas da Ira Crystal Dungeon, Santuário da Catedral Gothic Nave)!
     */
    private void rebuildBiomeEnvironment(String areaId) {
        String target = (areaId == null || areaId.isBlank()) ? "twilight_strand" : areaId;
        if (target.equals(currentBiomeAreaId) && activeTerrainScene != null) {
            return;
        }
        currentBiomeAreaId = target;

        if (activeTerrainScene != null) {
            sceneManager.removeScene(activeTerrainScene);
            activeTerrainScene = null;
        }
        sceneManager.removeScene(oceanScene);
        sceneManager.removeScene(foamScene);
        for (Scene s : biomeStaticScenes) {
            sceneManager.removeScene(s);
        }
        biomeStaticScenes.clear();
        chestScene = null;
        gateScene = null;
        for (int i = 0; i < brazierLights.size(); i++) {
            brazierLights.get(i).intensity = 0f;
            brazierPositions.get(i).set(0f, -25f, 0f);
        }

        switch (target) {
            case "act1_town" -> {
                // VILA DO EDNALDO — Coastal Stone Fortress Encampment (Exact Lioneye's Watch Diorama Blueprint!)
                // Elevated stone flagstone promontory by the animated ocean, twin courtyards, ruined arches,
                // timber palisades, circular coastal Waypoint dais + wood bridge, Watchtower with sail,
                // and dramatic Blue-Orange coastal moonlight + campfire/forge lighting!
                activeTerrainScene = new Scene(models.getTownTerrainModel());
                sceneManager.addScene(activeTerrainScene);
                sceneManager.addScene(oceanScene);
                sceneManager.addScene(foamScene);
                biomeHasOcean = true;
                biomeHasRain = false;
                bgClearR = 0.024f; bgClearG = 0.035f; bgClearB = 0.055f;
                shadowLight.set(0.60f, 0.74f, 0.98f, -0.44f, -0.82f, -0.36f);
                shadowLight.intensity = 1.48f;
                sceneManager.setAmbientLight(0.24f);
                sceneManager.environment.set(ColorAttribute.createFog(bgClearR, bgClearG, bgClearB, 1f));
                sceneManager.environment.set(FogAttribute.createFog(24f, 64f, 1.15f));

                // A. South Coastal Waypoint Stone Dais + Wooden Pier Bridges + Waypoint Entry Arch (Diorama 6 & 9!)
                addBiomeEntryProp(models.get("town_waypoint_pad"), 640f, 265f, 0f, 1.05f);
                addBiomeEntryProp(models.get("town_wood_bridge"), 500f, 225f, 24f, 0.92f);
                addBiomeEntryProp(models.get("town_wood_bridge"), 775f, 232f, -18f, 0.88f);
                addBiomeEntryProp(models.get("town_stone_arch"), 640f, 360f, 0f, 0.95f);

                // B. South-West Perimeter: Beach Entry Arch + Timber Palisade Walls (Diorama 1, 2, 8!)
                addBiomeEntryProp(models.get("town_stone_arch"), 415f, 360f, 0f, 1.0f);
                addBiomeEntryProp(models.get("town_palisade_wall"), 295f, 360f, 0f, 0.96f);
                addBiomeEntryProp(models.get("town_palisade_wall"), 530f, 360f, 0f, 0.92f);

                // C. Main Courtyard Encampment: TRELLIS.2 Shelter, Campfire, Noticeboard & Twin North Coast Arches!
                addBiomeEntryProp(models.get("town_shelter"), 485f, 685f, 0f, 1.08f);
                addBiomeEntryProp(models.get("town_shelter"), 315f, 575f, 55f, 0.92f);
                addBiomeEntryProp(models.get("town_campfire"), 430f, 555f, 18f, 1.05f);
                setBiomeLight(0, 430f, 555f, 2.1f); // Blazing warm campfire heart!
                addBiomeEntryProp(models.get("town_noticeboard"), 675f, 635f, -14f, 1.0f);
                addBiomeProp(models.getTownArcaneStandModel(), 425f, 640f, 20f, 0.88f);

                // Twin Ruined Stone Arch Corridor heading North to The Coast (Diorama 3, 4, 6!)
                addBiomeEntryProp(models.get("town_stone_arch"), 765f, 665f, 0f, 0.98f);
                addBiomeEntryProp(models.get("town_stone_arch"), 765f, 755f, 0f, 0.98f);
                addBiomeEntryProp(models.get("town_ruined_wall"), 610f, 710f, 0f, 1.0f);

                // D. East Courtyard: Ruined Dividing Walls, José's TRELLIS.2 Forge & Iconic Coastal Watchtower (Diorama 3, 5, 7!)
                addBiomeEntryProp(models.get("town_ruined_wall"), 825f, 430f, 90f, 0.92f);
                addBiomeEntryProp(models.get("town_ruined_wall"), 825f, 625f, 90f, 0.88f);
                addBiomeEntryProp(models.get("town_ruined_wall"), 955f, 670f, 0f, 1.05f);
                addBiomeEntryProp(models.get("town_palisade_wall"), 945f, 365f, 0f, 0.96f);
                addBiomeEntryProp(models.get("town_palisade_wall"), 1075f, 635f, -45f, 0.92f);
                addBiomeEntryProp(models.get("town_forge"), 1015f, 580f, -42f, 1.02f);
                setBiomeLight(1, 995f, 565f, 2.2f); // Glowing warm Blacksmith Forge!
                addBiomeEntryProp(models.get("town_watchtower"), 1110f, 485f, -30f, 1.05f);

                // E. West Cliff Wall Boulders & Shoreline Rocks (Diorama 6, 8, 9!)
                ModelRegistry3D.ModelEntry rockE = models.get("rock");
                if (rockE != null) {
                    addBiomeEntryProp(rockE, 215f, 445f, 20f, 1.75f);
                    addBiomeEntryProp(rockE, 210f, 595f, -35f, 1.95f);
                    addBiomeEntryProp(rockE, 235f, 735f, 45f, 1.85f);
                    addBiomeEntryProp(rockE, 360f, 775f, -15f, 1.65f);
                    addBiomeEntryProp(rockE, 560f, 240f, 30f, 1.15f);
                    addBiomeEntryProp(rockE, 725f, 250f, -25f, 1.18f);
                    addBiomeEntryProp(rockE, 850f, 280f, 40f, 1.35f);
                    addBiomeEntryProp(rockE, 1085f, 345f, -20f, 1.45f);
                }

                // F. Warm Campfire/Torch Braziers + Electric-Blue Waypoint Glow Light (index 3)
                ModelRegistry3D.ModelEntry brE = models.get("brazier");
                if (brE != null) {
                    addBiomeEntryProp(brE, 365f, 515f, 0f, 0.92f); // Torch beside Stash (Print 1!)
                    addBiomeEntryProp(brE, 580f, 295f, 0f, 0.92f); // Torch beside Waypoint (Print 3!)
                    addBiomeEntryProp(brE, 895f, 595f, 0f, 0.92f); // Torch beside José (Print 2!)
                    setBiomeLight(2, 365f, 515f, 2.2f);
                    setBiomeLight(3, 640f, 265f, 2.0f); // Electric-blue Waypoint glow!
                }
            }
            case "the_coast" -> {
                // COSTA TEMPESTUOSA — Mossy Rocky Crags & Weathered Coastal Ruins!
                activeTerrainScene = new Scene(models.getCoastTerrainModel());
                sceneManager.addScene(activeTerrainScene);
                sceneManager.addScene(oceanScene);
                sceneManager.addScene(foamScene);
                biomeHasOcean = true;
                biomeHasRain = true;
                bgClearR = 0.020f; bgClearG = 0.036f; bgClearB = 0.044f;
                shadowLight.set(0.46f, 0.64f, 0.72f, -0.45f, -0.82f, -0.35f);
                shadowLight.intensity = 1.25f;
                sceneManager.setAmbientLight(0.18f);
                sceneManager.environment.set(ColorAttribute.createFog(bgClearR, bgClearG, bgClearB, 1f));
                sceneManager.environment.set(FogAttribute.createFog(18f, 48f, 1.25f));

                for (float rx = 540f; rx <= 3700f; rx += 460f) {
                    addBiomeEntryProp(models.get("town_stone_arch"), rx, 775f, 12f, 0.92f);
                    addBiomeEntryProp(models.get("town_ruined_wall"), rx + 190f, 255f, -15f, 0.95f);
                }
                addStandardMapProps(false);
            }
            case "caverns_of_wrath" -> {
                // CAVERNAS DA IRA — Subterranean Volcanic Basalt & Glowing Cyan Crystal Dungeon!
                activeTerrainScene = new Scene(models.getCavernTerrainModel());
                sceneManager.addScene(activeTerrainScene);
                biomeHasOcean = false;
                biomeHasRain = false;
                bgClearR = 0.030f; bgClearG = 0.016f; bgClearB = 0.044f;
                shadowLight.set(0.56f, 0.42f, 0.88f, -0.30f, -0.90f, -0.25f);
                shadowLight.intensity = 1.25f;
                sceneManager.setAmbientLight(0.20f);
                sceneManager.environment.set(ColorAttribute.createFog(bgClearR, bgClearG, bgClearB, 1f));
                sceneManager.environment.set(FogAttribute.createFog(15f, 42f, 1.40f));

                ModelRegistry3D.ModelEntry rockE = models.get("rock");
                int lightIdx = 0;
                for (float cx = 420f; cx <= 3950f; cx += 360f) {
                    addBiomeProp(models.getCrystalClusterModel(), cx, 780f, (cx % 70f), 1.15f);
                    addBiomeProp(models.getCrystalClusterModel(), cx + 160f, 240f, -(cx % 50f), 1.05f);
                    if (rockE != null) {
                        addBiomeEntryProp(rockE, cx + 120f, 840f, 25f, 1.55f);
                        addBiomeEntryProp(rockE, cx - 60f, 185f, -35f, 1.45f);
                    }
                    if (lightIdx < 4 && (int) cx % 720 == 420) {
                        setBiomeLight(lightIdx++, cx, 720f, 2.4f);
                    }
                }
                addStandardGateAndChestOnly();
            }
            case "cathedral_sanctum" -> {
                // SANTUÁRIO DA CATEDRAL — Gothic Blood-Moon Marble Nave with Crimson Carpet & Colonnade!
                activeTerrainScene = new Scene(models.getCathedralTerrainModel());
                sceneManager.addScene(activeTerrainScene);
                biomeHasOcean = false;
                biomeHasRain = false;
                bgClearR = 0.040f; bgClearG = 0.015f; bgClearB = 0.026f;
                shadowLight.set(0.86f, 0.56f, 0.66f, -0.35f, -0.88f, -0.30f);
                shadowLight.intensity = 1.40f;
                sceneManager.setAmbientLight(0.24f);
                sceneManager.environment.set(ColorAttribute.createFog(bgClearR, bgClearG, bgClearB, 1f));
                sceneManager.environment.set(FogAttribute.createFog(19f, 52f, 1.20f));

                // Royal Crimson Carpet running down the entire Cathedral nave
                addBiomeProp(models.getCathedralCarpetModel(), 2150f, 520f, 0f, 1.0f);
                ModelRegistry3D.ModelEntry brE = models.get("brazier");
                int lightIdx = 0;
                for (float px = 420f; px <= 3900f; px += 380f) {
                    addBiomeProp(models.getCathedralColumnModel(), px, 745f, 0f, 1.12f);
                    addBiomeProp(models.getCathedralColumnModel(), px, 295f, 180f, 1.12f);
                    if (brE != null && ((int) px % 760 == 420)) {
                        addBiomeEntryProp(brE, px, 640f, 0f, 1.0f);
                        addBiomeEntryProp(brE, px, 400f, 0f, 1.0f);
                        if (lightIdx < 4) setBiomeLight(lightIdx++, px, 520f, 2.6f);
                    }
                }
                addStandardGateAndChestOnly();
            }
            default -> {
                // THE TWILIGHT STRAND — Iconic Stormy Shipwreck Beach!
                activeTerrainScene = new Scene(models.getTerrainModel());
                sceneManager.addScene(activeTerrainScene);
                sceneManager.addScene(oceanScene);
                sceneManager.addScene(foamScene);
                biomeHasOcean = true;
                biomeHasRain = true;
                bgClearR = 0.022f; bgClearG = 0.026f; bgClearB = 0.036f;
                shadowLight.set(0.42f, 0.52f, 0.74f, -0.45f, -0.82f, -0.35f);
                shadowLight.intensity = 1.15f;
                sceneManager.setAmbientLight(0.14f);
                sceneManager.environment.set(ColorAttribute.createFog(bgClearR, bgClearG, bgClearB, 1f));
                sceneManager.environment.set(FogAttribute.createFog(17f, 46f, 1.35f));

                addStandardMapProps(true);
            }
        }
    }

    private void addBiomeProp(com.badlogic.gdx.graphics.g3d.Model model, float x2d, float y2d, float yawDeg, float scale) {
        if (model == null) return;
        Scene sc = new Scene(model);
        sc.modelInstance.transform.idt()
                .translate(x2d * S, 0f, -y2d * S)
                .rotate(Vector3.Y, yawDeg)
                .scale(scale, scale, scale);
        sceneManager.addScene(sc);
        biomeStaticScenes.add(sc);
    }

    private void addBiomeEntryProp(ModelRegistry3D.ModelEntry entry, float x2d, float y2d, float yawDeg, float extraScale) {
        if (entry == null) return;
        Scene sc = entry.createScene();
        float s = entry.normScale() * extraScale;
        sc.modelInstance.transform.idt()
                .translate(x2d * S, entry.normOffsetY() * extraScale, -y2d * S)
                .rotate(Vector3.Y, yawDeg)
                .scale(s, s, s)
                .translate(entry.normOffsetX() / entry.normScale(), 0f, entry.normOffsetZ() / entry.normScale());
        sceneManager.addScene(sc);
        biomeStaticScenes.add(sc);
    }

    private void setBiomeLight(int index, float x2d, float y2d, float heightY) {
        if (index < 0 || index >= brazierPositions.size()) return;
        brazierPositions.get(index).set(x2d * S, heightY, -y2d * S);
    }

    private void addStandardGateAndChestOnly() {
        for (MapProp p : map.getProps()) {
            if (p.getKind() != MapProp.Kind.CHEST && p.getKind() != MapProp.Kind.IRON_GATE) continue;
            String key = p.getKind() == MapProp.Kind.CHEST ? "chest" : "iron_gate";
            ModelRegistry3D.ModelEntry entry = models.get(key);
            if (entry == null) continue;
            Scene propScene = entry.createScene();
            float sc = entry.normScale();
            propScene.modelInstance.transform.idt()
                    .translate(p.getX() * S, entry.normOffsetY(), -p.getY() * S)
                    .scale(sc, sc, sc)
                    .translate(entry.normOffsetX() / entry.normScale(), 0f, entry.normOffsetZ() / entry.normScale());
            sceneManager.addScene(propScene);
            biomeStaticScenes.add(propScene);
            if (p.getKind() == MapProp.Kind.CHEST) chestScene = propScene;
            else gateScene = propScene;
        }
    }

    private void addStandardMapProps(boolean includeShipwreckAndExile) {
        int lightIdx = 0;
        for (MapProp p : map.getProps()) {
            if (!includeShipwreckAndExile && (p.getKind() == MapProp.Kind.SHIPWRECK || p.getKind() == MapProp.Kind.DYING_EXILE)) {
                continue;
            }
            String key = switch (p.getKind()) {
                case ROCK -> "rock";
                case SHIPWRECK -> "shipwreck";
                case BRAZIER -> "brazier";
                case DYING_EXILE -> "dying_exile";
                case CHEST -> "chest";
                case IRON_GATE -> "iron_gate";
            };
            ModelRegistry3D.ModelEntry entry = models.get(key);
            if (entry == null) continue;
            Scene propScene = entry.createScene();
            float px = p.getX() * S;
            float pz = -p.getY() * S;
            float extraScale = (p.getKind() == MapProp.Kind.ROCK) ? (p.getDrawWidth() / 115f) : 1f;
            float sc = entry.normScale() * extraScale;
            propScene.modelInstance.transform.idt()
                    .translate(px, entry.normOffsetY() * extraScale, pz)
                    .scale(sc, sc, sc)
                    .translate(entry.normOffsetX() / entry.normScale(), 0f, entry.normOffsetZ() / entry.normScale());
            sceneManager.addScene(propScene);
            biomeStaticScenes.add(propScene);

            if (p.getKind() == MapProp.Kind.DYING_EXILE) {
                ModelRegistry3D.ModelEntry exileBase = models.get("marauder");
                if (exileBase != null && exileBase.externalGltf()) {
                    EntityActor3D fallenExile = new EntityActor3D(exileBase);
                    fallenExile.poseAsFallenCorpse(p.getX(), p.getY(), 145f);
                    sceneManager.addScene(fallenExile.getScene());
                    biomeStaticScenes.add(fallenExile.getScene());
                }
            } else if (p.getKind() == MapProp.Kind.CHEST) {
                chestScene = propScene;
            } else if (p.getKind() == MapProp.Kind.IRON_GATE) {
                gateScene = propScene;
            } else if (p.getKind() == MapProp.Kind.BRAZIER && lightIdx < brazierLights.size()) {
                brazierPositions.get(lightIdx++).set(px, 2.5f, pz);
            }
        }
    }

    private void resetRun() {
        resetRun(null);
    }

    private void resetRun(Player restoredPlayer) {
        // Remove previous dynamic scenes
        if (playerActor != null) sceneManager.removeScene(playerActor.getScene());
        if (equippedWeaponScene != null) {
            sceneManager.removeScene(equippedWeaponScene);
            equippedWeaponScene = null;
            equippedWeaponKey = "";
        }
        if (equippedOffHandScene != null) {
            sceneManager.removeScene(equippedOffHandScene);
            equippedOffHandScene = null;
            equippedOffHandKey = "";
            equippedOffHandIsShield = false;
        }
        for (EntityActor3D a : enemyActors.values()) sceneManager.removeScene(a.getScene());
        for (Scene s : eliteAuraRings.values()) sceneManager.removeScene(s);
        for (Scene s : projectileScenes.values()) sceneManager.removeScene(s);
        for (Scene s : lootGemScenes.values()) sceneManager.removeScene(s);
        for (Scene s : lootBeamScenes.values()) sceneManager.removeScene(s);
        for (Vfx3D v : activeVfx) {
            if (v.added) sceneManager.removeScene(v.scene);
        }
        for (Particle3D p : activeParticles) sceneManager.removeScene(p.scene);
        for (PlayerProjectile pp : playerProjectiles) sceneManager.removeScene(pp.scene);

        enemyActors.clear();
        eliteAuraRings.clear();
        corpseDecayTimers.clear();
        projectileScenes.clear();
        lootGemScenes.clear();
        lootBeamScenes.clear();
        activeVfx.clear();
        activeParticles.clear();
        playerProjectiles.clear();
        impactFlashTimer = 0f;
        floatingTexts.clear();
        pendingHits.clear();
        enemies.clear();
        projectiles.clear();
        groundLoots.clear();

        if (restoredPlayer != null) {
            player = restoredPlayer;
            player.setX(240f);
            player.setY(470f);
            player.setMoveTargetX(240f);
            player.setMoveTargetY(470f);
            player.setHasMoveTarget(false);
            player.refreshClampedResources();
            player.setLife(player.getMaxLife());
            player.setEnergyShield(player.getMaxEnergyShield());
        } else {
            com.jpoe.domain.CharacterClass chosenClass = game.getActiveCharacterClass() != null
                    ? game.getActiveCharacterClass()
                    : com.jpoe.domain.CharacterClass.PEDREIRO;
            Item starterWeapon = game.getLootService().createStarterWeaponForClass(chosenClass);
            player = new Player(balance, starterWeapon, 240f, 470f, chosenClass);
            player.setEquippedArmor(game.getLootService().createStarterTunic());
            player.refreshClampedResources();
            player.setLife(player.getMaxLife());
            player.setMana(player.getMaxMana());
            // Seed starter Essence Stones & Orbs in the 12x5 grid (R-G-B stones can activate Prismatic Harmony in the Starter Vest!)
            player.getInventoryGrid().autoAdd(game.getLootService().createEssenceStone("crimson_ruby"));
            player.getInventoryGrid().autoAdd(game.getLootService().createEssenceStone("verdant_emerald"));
            player.getInventoryGrid().autoAdd(game.getLootService().createEssenceStone("azure_sapphire"));
            player.getInventoryGrid().autoAdd(game.getLootService().createCurrency("Orb of Transmutation", "Upgrades a Normal item to Magic"));
            player.getInventoryGrid().autoAdd(game.getLootService().createCurrency("Chromatic Orb", "Re-rolls socket colours on empty Gear"));
            player.getInventoryGrid().autoAdd(game.getLootService().createCurrency("Orb of Fusing", "Links all sockets on Gear"));
            player.getInventoryGrid().autoAdd(game.getLootService().createCorruptionStone());
            player.getInventoryGrid().autoAdd(game.getLootService().createPortalScroll());
        }
        String classModelKey = player.getCharacterClass() != null ? player.getCharacterClass().getModelKey() : "marauder";
        ModelRegistry3D.ModelEntry heroModelEntry = models.get(classModelKey);
        playerActor = new EntityActor3D(heroModelEntry != null ? heroModelEntry : models.get("marauder"));
        sceneManager.addScene(playerActor.getScene());

        // Clear previous town NPCs/props before populating current area
        clearTownEntities();
        pendingTownInteract = null;
        townVendorOpen = false;
        stashOpen = false;

        if (map.getShipwreckChest() != null) map.getShipwreckChest().setOpened(false);
        gateOpenAnim = 0f;
        chestOpenAnim = 0f;

        AreaDefinition curAreaCheck = areaService.getCurrentArea();
        rebuildBiomeEnvironment(curAreaCheck != null ? curAreaCheck.getId() : "twilight_strand");
        inSafeTown = curAreaCheck != null && curAreaCheck.isSafeZone();
        if (inSafeTown) {
            // Vila do Ednaldo (Act 1 Safe Town): spawn inside Waypoint arch facing the firelit encampment!
            player.setX(640f);
            player.setY(420f);
            player.setMoveTargetX(640f);
            player.setMoveTargetY(420f);
            player.setHasMoveTarget(false);
            player.setLife(player.getMaxLife());
            player.setMana(player.getAvailableMaxMana());
            player.setEnergyShield(player.getMaxEnergyShield());
            player.setLifeFlaskCharges(balance.getFlasks().getLifeMaxCharges());
            player.setManaFlaskCharges(balance.getFlasks().getManaMaxCharges());
            hillock = null;
            spawnAct1TownCamp();
        } else {
            spawnGroundLoot(game.getLootService().createStarterBeachWeapon(), 325f, 495f, false);

            Enemy firstZombie = spawnEnemy(EnemyType.HUNGRY_CORPSE, 445f, 465f, MonsterRarity.NORMAL);
            firstZombie.setGuaranteedCleaveGem(true);

            spawnEnemy(EnemyType.HUNGRY_CORPSE, 840f, 490f);
            spawnEnemy(EnemyType.HUNGRY_CORPSE, 920f, 545f);
            spawnEnemy(EnemyType.HUNGRY_CORPSE, 1020f, 430f, MonsterRarity.MAGIC);

            spawnEnemy(EnemyType.SAND_SPITTER, 1340f, 610f);
            spawnEnemy(EnemyType.HUNGRY_CORPSE, 1380f, 470f);
            spawnEnemy(EnemyType.HUNGRY_CORPSE, 1470f, 520f);

            spawnEnemy(EnemyType.HUNGRY_CORPSE, 1770f, 490f, MonsterRarity.MAGIC);
            spawnEnemy(EnemyType.SAND_SPITTER, 1860f, 585f);

            spawnEnemy(EnemyType.HUNGRY_CORPSE, 2240f, 460f);
            spawnEnemy(EnemyType.HUNGRY_CORPSE, 2320f, 540f, MonsterRarity.RARE);
            spawnEnemy(EnemyType.SAND_SPITTER, 2420f, 420f);
            spawnEnemy(EnemyType.SAND_SPITTER, 2480f, 650f);

            spawnEnemy(EnemyType.HUNGRY_CORPSE, 2940f, 495f);
            spawnEnemy(EnemyType.HUNGRY_CORPSE, 3020f, 590f);
            spawnEnemy(EnemyType.HUNGRY_CORPSE, 3070f, 455f);
            spawnEnemy(EnemyType.SAND_SPITTER, 3180f, 550f);

            hillock = spawnEnemy(EnemyType.HILLOCK, 3860f, 555f, MonsterRarity.UNIQUE_BOSS);
        }

        hoveredEnemy = null;
        attackTarget = null;
        targetLoot = null;
        pendingChestInteract = false;
        pendingGateInteract = false;
        gateUnlocked = false;
        inventoryOpen = false;
        characterSheetOpen = false;
        passiveTreeOpen = false;
        waypointOpen = false;
        hudRenderer.closeSkillPicker();
        paused = false;
        victory = false;
        runRecorded = false;
        runDuration = 0f;
        kills = 0;
        totalDamageDealt = 0;
        hitStopTimer = 0f;
        shakeIntensity = 0f;
        bossLeapHeight = 0f;

        snapCameraToPlayer();
        AreaDefinition curArea = areaService.getCurrentArea();
        String lanSuffix = (game.getConnectedLanBanner() != null && !game.getConnectedLanBanner().isBlank())
                ? ("  [" + game.getConnectedLanBanner() + "]")
                : "";
        String areaBanner = curArea != null
                ? (curArea.isSafeZone()
                    ? (curArea.getName().toUpperCase() + "  —  ZONA SEGURA (JOSE • AMANDA • CLEIDE • BAU)" + lanSuffix)
                    : (curArea.getName().toUpperCase() + "  (LV " + curArea.getMonsterLevel() + ")  —  BOSS: " + curArea.getBossName().toUpperCase() + lanSuffix))
                : ("3D TWILIGHT STRAND" + lanSuffix);
        showBanner(areaBanner, 4.8f);
    }

    private void clearTownEntities() {
        for (TownNpcInstance inst : townEntities) {
            if (inst.actor != null) sceneManager.removeScene(inst.actor.getScene());
            if (inst.propScene != null) sceneManager.removeScene(inst.propScene);
        }
        townEntities.clear();
    }

    private void spawnAct1TownCamp() {
        // Exact Lioneye's Watch Diorama NPC & Prop Placement (using our 3 Brazilian NPCs!):
        // 1. Amanda — Vendedora Mística (North-West under shipwreck shelter beside campfire — Nessa's spot!)
        spawnTownNpc(TownInteractKind.AMANDA, "Amanda — Vendedora Mistica", "npc_amanda", 495f, 600f, 155f);
        // 2. Cleide — Sábia das Habilidades (North-Center under shelter beside Noticeboard — Bestel's spot!)
        spawnTownNpc(TownInteractKind.CLEIDE, "Cleide — Sabia das Habilidades", "npc_cleide", 595f, 605f, 185f);
        // 3. José — Ferreiro (East Courtyard beside Forge & Watchtower — Tarkleigh's spot!)
        spawnTownNpc(TownInteractKind.JOSE, "Jose — Ferreiro", "npc_jose", 935f, 535f, 228f);

        // 4. 3D Personal Stash Chest (West side beside warm torch & campfire — Print 1!)
        ModelRegistry3D.ModelEntry stashEntry = models.get("stash");
        if (stashEntry != null) {
            TownNpcInstance st = new TownNpcInstance();
            st.kind = TownInteractKind.STASH;
            st.displayTitle = "Bau Pessoal (Stash)";
            st.x = 375f;
            st.y = 480f;
            st.propScene = stashEntry.createScene();
            st.propScene.modelInstance.transform.idt()
                    .translate(st.x * S, stashEntry.normOffsetY(), -st.y * S)
                    .rotate(Vector3.Y, 44f)
                    .scale(stashEntry.normScale(), stashEntry.normScale(), stashEntry.normScale());
            sceneManager.addScene(st.propScene);
            townEntities.add(st);
        }

        // 5. Glowing Electric-Blue Southern Coastal Waypoint Pad (Diorama Images 6 & 9!)
        TownNpcInstance wp = new TownNpcInstance();
        wp.kind = TownInteractKind.WAYPOINT;
        wp.displayTitle = "Waypoint — Viajar [M]";
        wp.x = 640f;
        wp.y = 265f;
        wp.propScene = new Scene(models.getRingBlueModel());
        wp.propScene.modelInstance.transform.idt()
                .translate(wp.x * S, 0.72f, -wp.y * S)
                .scale(1.85f, 1f, 1.85f);
        sceneManager.addScene(wp.propScene);
        townEntities.add(wp);

        // 6. Northern Twin-Arch Exit Portal -> Costa Tempestuosa (The Coast, Print 1 & 2!)
        TownNpcInstance coastExit = new TownNpcInstance();
        coastExit.kind = TownInteractKind.COAST_EXIT;
        coastExit.displayTitle = "A Costa (Costa Tempestuosa Lv 18)";
        coastExit.x = 765f;
        coastExit.y = 705f;
        coastExit.propScene = new Scene(models.getRingBlueModel());
        coastExit.propScene.modelInstance.transform.idt()
                .translate(coastExit.x * S, 0.08f, -coastExit.y * S)
                .scale(1.55f, 1f, 1.55f);
        sceneManager.addScene(coastExit.propScene);
        townEntities.add(coastExit);
    }

    private void spawnTownNpc(TownInteractKind kind, String title, String modelKey, float x, float y, float yawDeg) {
        ModelRegistry3D.ModelEntry entry = models.get(modelKey);
        if (entry == null) return;
        TownNpcInstance inst = new TownNpcInstance();
        inst.kind = kind;
        inst.displayTitle = title;
        inst.x = x;
        inst.y = y;
        inst.yawDeg = yawDeg;
        inst.actor = new EntityActor3D(entry);
        inst.actor.updateTransformAndPose(x, y, 0f,
                MathUtils.sinDeg(yawDeg), -MathUtils.cosDeg(yawDeg),
                false, 0f, 0f, 0f, null, 1f, false, 0, false, true, 0.016f);
        sceneManager.addScene(inst.actor.getScene());
        townEntities.add(inst);
    }

    private TownNpcInstance findTownInteractUnderCursor(float wx, float wy) {
        if (!inSafeTown) return null;
        TownNpcInstance best = null;
        float bestD = 72f;
        for (TownNpcInstance inst : townEntities) {
            float d = dist(wx, wy, inst.x, inst.y);
            if (d < bestD) {
                bestD = d;
                best = inst;
            }
        }
        return best;
    }

    private void openTownInteraction(TownNpcInstance inst) {
        if (inst == null) return;
        passiveTreeOpen = false;
        characterSheetOpen = false;
        waypointOpen = false;
        skillCodexOpen = false;
        townVendorOpen = false;
        stashOpen = false;
        switch (inst.kind) {
            case JOSE -> {
                townVendorOverlay.open(TownVendorOverlay.VendorKind.JOSE_BLACKSMITH, player, game.getLootService());
                townVendorOpen = true;
            }
            case AMANDA -> {
                townVendorOverlay.open(TownVendorOverlay.VendorKind.AMANDA_MYSTIC, player, game.getLootService());
                townVendorOpen = true;
            }
            case CLEIDE -> {
                skillCodexOverlay.openTrainerTab();
                skillCodexOpen = true;
            }
            case STASH -> {
                stashOpen = true;
                inventoryOpen = true;
            }
            case WAYPOINT -> waypointOpen = true;
            case COAST_EXIT -> {
                AreaDefinition coast = progressionService.getArea("the_coast");
                if (coast != null) {
                    game.getActiveUnlockedAreas().add("the_coast");
                    travelToArea(coast);
                }
            }
        }
        game.getAssets().getSounds().play(game.getAssets().getSounds().getGemSocket(), 0.55f);
    }

    private Enemy spawnEnemy(EnemyType type, float x, float y) {
        return spawnEnemy(type, x, y, null);
    }

    private Enemy spawnEnemy(EnemyType type, float x, float y, MonsterRarity forcedRarity) {
        Enemy e = new Enemy(type, x, y, balance);
        AreaDefinition curArea = areaService.getCurrentArea();
        java.util.Random rng = java.util.concurrent.ThreadLocalRandom.current();
        MonsterRarity rarity = forcedRarity != null
                ? forcedRarity
                : (type == EnemyType.HILLOCK ? MonsterRarity.UNIQUE_BOSS : progressionService.rollMonsterRarity(curArea, rng));
        if (curArea != null) {
            progressionService.scaleEnemy(e, rarity, curArea, 1, rng);
        }
        enemies.add(e);
        String key = switch (type) {
            case HUNGRY_CORPSE -> (enemies.size() % 2 == 0 && models.get("zombie2") != null && models.get("zombie2").externalGltf())
                    ? "zombie2" : "zombie";
            case SAND_SPITTER -> "spitter";
            case HILLOCK -> "hillock";
        };
        EntityActor3D actor = new EntityActor3D(models.get(key));
        enemyActors.put(e, actor);
        sceneManager.addScene(actor.getScene());

        // Glowing 3D aura ring beneath Magic (blue) & Rare (gold) elites so players spot them instantly!
        if (rarity == MonsterRarity.MAGIC || rarity == MonsterRarity.RARE) {
            Scene ring = new Scene(rarity == MonsterRarity.RARE ? models.getRingGoldModel() : models.getRingBlueModel());
            ring.modelInstance.transform.idt().translate(x * S, 0.05f, -y * S).scale(0.85f, 1f, 0.85f);
            eliteAuraRings.put(e, ring);
            sceneManager.addScene(ring);
        }
        return e;
    }

    private void travelToArea(AreaDefinition targetArea) {
        if (targetArea == null) return;
        areaService.setCurrentAreaId(targetArea.getId());
        game.getActiveUnlockedAreas().add(targetArea.getId());
        game.saveActiveCharacter(player, targetArea.getId());
        resetRun(player);
    }

    @Override
    public void show() {
        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        snapCameraToPlayer();
        game.getAssets().getSounds().startAmbience();
        Gdx.input.setInputProcessor(new InputAdapter() {
            @Override
            public boolean scrolled(float amountX, float amountY) {
                if (passiveTreeOpen) {
                    passiveTreeOverlay.adjustZoom(-amountY * 0.14f);
                } else if (characterSheetOpen && characterSheetOverlay.handleScroll(amountY,
                        Gdx.input.getX(), Gdx.graphics.getHeight() - Gdx.input.getY())) {
                    return true;
                } else {
                    targetZoom = MathUtils.clamp(targetZoom + amountY * 0.12f, 0.62f, 1.45f);
                }
                return true;
            }
        });
    }

    @Override
    public void hide() {
        Gdx.input.setInputProcessor(null);
    }

    @Override
    public void resize(int width, int height) {
        sceneManager.updateViewport(width, height);
        hudCam.setToOrtho(false, width, height);
    }

    @Override
    public void render(float delta) {
        float dt = Math.min(delta, 0.05f);
        stateTime += dt;

        handleGlobalHotkeys();

        if (passiveTreeOpen && Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
            float sx = Gdx.input.getX();
            float sy = Gdx.graphics.getHeight() - Gdx.input.getY();
            if (!passiveTreeOverlay.handleClick(sx, sy, player, game.getPassiveTreeService(), game.getAssets())) {
                passiveTreeOpen = false;
            }
        }

        if (!paused && !passiveTreeOpen && !victory && player.isAlive()) {
            runDuration += dt;
            if (hitStopTimer > 0f) {
                hitStopTimer -= dt;
                updateCamera(dt * 0.25f);
            } else {
                updateGame(dt);
            }
        } else {
            updateCamera(dt);
            updateVisuals3D(dt * 0.25f);
        }

        if (bannerTimer > 0f) bannerTimer = Math.max(0f, bannerTimer - dt);
        if (lightningAlpha > 0f) {
            lightningAlpha = Math.max(0f, lightningAlpha - dt * 2.2f);
        } else if (stateTime >= nextLightningTime) {
            lightningAlpha = 0.26f;
            nextLightningTime = stateTime + MathUtils.random(12f, 24f);
        }

        // Render 3D PBR World
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);
        Gdx.gl.glClearColor(bgClearR, bgClearG, bgClearB, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT | GL20.GL_DEPTH_BUFFER_BIT);
        sceneManager.update(dt);
        // Sync 3D weapon onto Marauder's RightHand bone AFTER animation controller evaluates current frame bones!
        syncEquippedWeapon3D();
        sceneManager.render();

        // Render 2D PoE HUD & Overlays on top
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);
        renderHudAndOverlays();
    }

    private void handleGlobalHotkeys() {
        if (passiveTreeOpen && passiveTreeOverlay.isSearchFocused()) {
            return;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            if (hudRenderer.isSkillPickerOpen()) hudRenderer.closeSkillPicker();
            else if (townVendorOpen) townVendorOpen = false;
            else if (stashOpen) stashOpen = false;
            else if (skillCodexOpen) skillCodexOpen = false;
            else if (waypointOpen) waypointOpen = false;
            else if (passiveTreeOpen) passiveTreeOpen = false;
            else if (inventoryOpen || characterSheetOpen) {
                if (inventoryOpen) {
                    inventoryOverlay.cancelTransientState(player, dropped -> spawnGroundLoot(dropped, player.getX(), player.getY(), false));
                    inventoryOpen = false;
                }
                characterSheetOpen = false;
            }
            else if (!victory && player.isAlive()) paused = !paused;
            else {
                game.saveActiveCharacter(player, areaService.getCurrentAreaId());
                game.returnToTitle();
            }
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.P) && !paused && !victory && player.isAlive()) {
            hudRenderer.closeSkillPicker();
            passiveTreeOpen = !passiveTreeOpen;
            if (passiveTreeOpen) {
                passiveTreeOverlay.centerOnPlayer(player, game.getPassiveTreeService());
                if (inventoryOpen) {
                    inventoryOverlay.cancelTransientState(player, dropped -> spawnGroundLoot(dropped, player.getX(), player.getY(), false));
                    inventoryOpen = false;
                }
                characterSheetOpen = false;
            }
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.I) && !paused && !victory && player.isAlive()) {
            hudRenderer.closeSkillPicker();
            if (inventoryOpen) {
                inventoryOverlay.cancelTransientState(player, dropped -> spawnGroundLoot(dropped, player.getX(), player.getY(), false));
            }
            inventoryOpen = !inventoryOpen;
            if (inventoryOpen) passiveTreeOpen = false;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.C) && !paused && !victory && player.isAlive()) {
            hudRenderer.closeSkillPicker();
            characterSheetOpen = !characterSheetOpen;
            if (characterSheetOpen) {
                passiveTreeOpen = false;
                waypointOpen = false;
            }
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.M) && !paused && !victory && player.isAlive()) {
            hudRenderer.closeSkillPicker();
            waypointOpen = !waypointOpen;
            if (waypointOpen) {
                passiveTreeOpen = false;
                inventoryOpen = false;
                characterSheetOpen = false;
                skillCodexOpen = false;
            }
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.K) && !paused && !victory && player.isAlive()) {
            hudRenderer.closeSkillPicker();
            skillCodexOpen = !skillCodexOpen;
            if (skillCodexOpen) {
                passiveTreeOpen = false;
                inventoryOpen = false;
                characterSheetOpen = false;
                waypointOpen = false;
            }
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.T) && !paused && !victory && player.isAlive()) {
            // Town Portal shortcut [T] -> Vila do Ednaldo (Act 1 Town)!
            AreaDefinition town = progressionService.getArea("act1_town");
            if (town != null) {
                if (!inSafeTown) {
                    game.getAssets().getSounds().play(game.getAssets().getSounds().getLevelUp(), 0.55f);
                    travelToArea(town);
                } else {
                    AreaDefinition beach = progressionService.getArea("twilight_strand");
                    if (beach != null) travelToArea(beach);
                }
                return;
            }
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.F5) && player != null && player.isAlive()) {
            if (game.saveActiveCharacter(player, areaService.getCurrentAreaId())) {
                showBanner("CHARACTER SAVED  (" + game.getActiveCharacterName() + " Lv " + player.getLevel() + ")", 2.4f);
                game.getAssets().getSounds().play(game.getAssets().getSounds().getGemSocket(), 0.55f);
            }
        }
        if ((victory || !player.isAlive() || paused) && Gdx.input.isKeyJustPressed(Input.Keys.R)) {
            resetRun();
        }
        if (paused && Gdx.input.isKeyJustPressed(Input.Keys.M)) {
            game.saveActiveCharacter(player, areaService.getCurrentAreaId());
            game.returnToTitle();
        }
    }

    private void updateGame(float dt) {
        float mouseScreenX = Gdx.input.getX();
        float mouseScreenY = Gdx.graphics.getHeight() - Gdx.input.getY();

        Ray pickRay = cam3d.getPickRay(Gdx.input.getX(), Gdx.input.getY());
        float mouseWorldX = player.getX();
        float mouseWorldY = player.getY();
        if (Intersector.intersectRayPlane(pickRay, groundPlane, tmpHit)) {
            mouseWorldX = tmpHit.x / S;
            mouseWorldY = -tmpHit.z / S;
        }

        hoveredEnemy = findEnemyUnderRay(pickRay);

        // Flasks [1] / [2]
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1) && player.useLifeFlask()) {
            game.getAssets().getSounds().play(game.getAssets().getSounds().getFlaskGulp(), 0.55f);
            spawnVfxRing(player.getX(), player.getY(), 1.4f, 0.35f);
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_2) && player.useManaFlask()) {
            game.getAssets().getSounds().play(game.getAssets().getSounds().getFlaskGulp(), 0.55f);
            spawnVfxRing(player.getX(), player.getY(), 1.4f, 0.35f);
        }

        boolean mouseOverInv = inventoryOpen && (inventoryOverlay.isPointInside(mouseScreenX, mouseScreenY) || inventoryOverlay.isHoldingItem());
        boolean mouseOverChar = characterSheetOpen && characterSheetOverlay.isPointInside(mouseScreenX, mouseScreenY);
        boolean mouseOverVendor = townVendorOpen && townVendorOverlay.isPointInside(mouseScreenX, mouseScreenY);
        boolean mouseOverStash = stashOpen && stashOverlay.isPointInside(mouseScreenX, mouseScreenY);
        boolean mouseBlockedByUi = mouseOverInv || mouseOverChar || mouseOverVendor || mouseOverStash
                || skillCodexOpen || waypointOpen || passiveTreeOpen || hudRenderer.isSkillPickerOpen();

        if (inventoryOpen && Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT)) {
            if (inventoryOverlay.handleRightClick(mouseScreenX, mouseScreenY, player, game.getAssets())) {
                mouseBlockedByUi = true;
            }
        }
        if (hudRenderer.isSkillPickerOpen() && Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT)) {
            hudRenderer.closeSkillPicker();
            mouseBlockedByUi = true;
        }

        // Authentic PoE Assignable Hotbar Skills: Hold-to-Attack / Channel on RMB, Q, W, E, R (plus Spacebar for Q!)
        if (!mouseBlockedByUi) {
            if (Gdx.input.isButtonPressed(Input.Buttons.RIGHT)) {
                tryCastBoundSlot(HotbarSlot.RMB, mouseWorldX, mouseWorldY, hoveredEnemy);
            }
            if (Gdx.input.isKeyPressed(Input.Keys.Q) || Gdx.input.isKeyPressed(Input.Keys.SPACE)) {
                tryCastBoundSlot(HotbarSlot.Q, mouseWorldX, mouseWorldY, hoveredEnemy);
            }
            if (Gdx.input.isKeyPressed(Input.Keys.W)) {
                tryCastBoundSlot(HotbarSlot.W, mouseWorldX, mouseWorldY, hoveredEnemy);
            }
            if (Gdx.input.isKeyPressed(Input.Keys.E)) {
                tryCastBoundSlot(HotbarSlot.E, mouseWorldX, mouseWorldY, hoveredEnemy);
            }
            if (Gdx.input.isKeyPressed(Input.Keys.R)) {
                tryCastBoundSlot(HotbarSlot.R, mouseWorldX, mouseWorldY, hoveredEnemy);
            }
        }

        if (Gdx.input.isButtonJustPressed(Input.Buttons.LEFT)) {
            if (hudRenderer.isPauseButtonHit(mouseScreenX, mouseScreenY)) {
                hudRenderer.closeSkillPicker();
                paused = !paused;
            } else if (hudRenderer.isPassiveButtonHit(mouseScreenX, mouseScreenY)) {
                hudRenderer.closeSkillPicker();
                if (inventoryOpen) {
                    inventoryOverlay.cancelTransientState(player, dropped -> spawnGroundLoot(dropped, player.getX(), player.getY(), false));
                    inventoryOpen = false;
                }
                characterSheetOpen = false;
                passiveTreeOpen = !passiveTreeOpen;
                if (passiveTreeOpen) {
                    passiveTreeOverlay.centerOnPlayer(player, game.getPassiveTreeService());
                }
            } else if (hudRenderer.isCharButtonHit(mouseScreenX, mouseScreenY)) {
                hudRenderer.closeSkillPicker();
                characterSheetOpen = !characterSheetOpen;
                if (characterSheetOpen) passiveTreeOpen = false;
            } else if (hudRenderer.isInventoryButtonHit(mouseScreenX, mouseScreenY)) {
                hudRenderer.closeSkillPicker();
                if (inventoryOpen) {
                    inventoryOverlay.cancelTransientState(player, dropped -> spawnGroundLoot(dropped, player.getX(), player.getY(), false));
                }
                inventoryOpen = !inventoryOpen;
                if (inventoryOpen) passiveTreeOpen = false;
            } else if (hudRenderer.handleHudSkillClick(mouseScreenX, mouseScreenY, player, game.getAssets())) {
                // Handled by 6-slot assignable skill bar or skill picker popup!
            } else if (townVendorOpen && townVendorOverlay.handleLeftClick(mouseScreenX, mouseScreenY, player, game.getLootService(), game.getAssets())) {
                if (townVendorOverlay.consumeCloseRequested()) {
                    townVendorOpen = false;
                }
            } else if (stashOpen && stashOverlay.handleClick(mouseScreenX, mouseScreenY, player, game.getAssets())) {
                if (stashOverlay.consumeCloseRequested()) {
                    stashOpen = false;
                }
            } else if (skillCodexOpen && skillCodexOverlay.handleLeftClick(mouseScreenX, mouseScreenY, player, game.getAssets())) {
                if (skillCodexOverlay.consumeCloseRequested()) {
                    skillCodexOpen = false;
                }
            } else if (waypointOpen && waypointOverlay.handleLeftClick(mouseScreenX, mouseScreenY,
                    progressionService.getAllAreas(), game.getActiveUnlockedAreas(), areaService.getCurrentAreaId(),
                    game.getAssets(), this::travelToArea)) {
                if (waypointOverlay.consumeCloseRequested()) {
                    waypointOpen = false;
                }
            } else if (characterSheetOpen && characterSheetOverlay.handleLeftClick(mouseScreenX, mouseScreenY, player, game.getAssets())) {
                if (characterSheetOverlay.consumeCloseRequested()) {
                    characterSheetOpen = false;
                }
            } else if (inventoryOpen && inventoryOverlay.handleLeftClick(mouseScreenX, mouseScreenY, player,
                    game.getLootService(), game.getAssets(),
                    dropped -> spawnGroundLoot(dropped, player.getX(), player.getY(), false))) {
                if (inventoryOverlay.consumeCloseRequested()) {
                    inventoryOpen = false;
                }
            } else {
                boolean shiftHeld = Gdx.input.isKeyPressed(Input.Keys.SHIFT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.SHIFT_RIGHT);
                GroundLoot clickedLoot = findLootUnderScreenCursor(mouseScreenX, mouseScreenY);
                TownNpcInstance clickedNpc = findTownInteractUnderCursor(mouseWorldX, mouseWorldY);
                if (clickedNpc != null && !shiftHeld) {
                    pendingTownInteract = clickedNpc;
                    pendingChestInteract = false;
                    pendingGateInteract = false;
                    targetLoot = null;
                    attackTarget = null;
                    player.setMoveTargetX(clickedNpc.x);
                    player.setMoveTargetY(clickedNpc.y - 42f);
                    player.setHasMoveTarget(true);
                } else if (clickedLoot != null && !shiftHeld) {
                    targetLoot = clickedLoot;
                    attackTarget = null;
                    pendingChestInteract = false;
                    pendingGateInteract = false;
                    player.setMoveTargetX(clickedLoot.getX());
                    player.setMoveTargetY(clickedLoot.getY());
                    player.setHasMoveTarget(true);
                } else if (!shiftHeld && isCursorOnChest(mouseWorldX, mouseWorldY)) {
                    pendingChestInteract = true;
                    pendingGateInteract = false;
                    targetLoot = null;
                    attackTarget = null;
                    player.setMoveTargetX(map.getShipwreckChest().getX());
                    player.setMoveTargetY(map.getShipwreckChest().getY());
                    player.setHasMoveTarget(true);
                } else if (!shiftHeld && gateUnlocked && isCursorOnGate(mouseWorldX, mouseWorldY)) {
                    pendingGateInteract = true;
                    pendingChestInteract = false;
                    targetLoot = null;
                    attackTarget = null;
                    player.setMoveTargetX(map.getIronGate().getX() - 75f);
                    player.setMoveTargetY(map.getIronGate().getY());
                    player.setHasMoveTarget(true);
                } else if (shiftHeld) {
                    tryCastBoundSlot(HotbarSlot.LMB, mouseWorldX, mouseWorldY, hoveredEnemy);
                } else if (hoveredEnemy != null) {
                    SkillType lmbSkill = player.getBoundSkill(HotbarSlot.LMB);
                    if (lmbSkill == SkillType.MOVE_ONLY || lmbSkill == null) {
                        attackTarget = null;
                        player.setMoveTargetX(mouseWorldX);
                        player.setMoveTargetY(mouseWorldY);
                        player.setHasMoveTarget(true);
                    } else if (isSingleTargetMeleeStrike(lmbSkill)) {
                        approachAttackSkill = player.isSkillUnlocked(lmbSkill) ? lmbSkill : SkillType.BASIC_ATTACK;
                        attackTarget = hoveredEnemy;
                    } else {
                        tryCastSkill(lmbSkill, hoveredEnemy.getX(), hoveredEnemy.getY(), hoveredEnemy);
                    }
                    targetLoot = null;
                    pendingChestInteract = false;
                    pendingGateInteract = false;
                } else {
                    attackTarget = null;
                    targetLoot = null;
                    pendingChestInteract = false;
                    pendingGateInteract = false;
                    player.setMoveTargetX(mouseWorldX);
                    player.setMoveTargetY(mouseWorldY);
                    player.setHasMoveTarget(true);
                }
            }
        } else if (Gdx.input.isButtonPressed(Input.Buttons.LEFT) && !mouseBlockedByUi && targetLoot == null
                && !pendingChestInteract && !pendingGateInteract) {
            SkillType lmbSkill = player.getBoundSkill(HotbarSlot.LMB);
            if (hoveredEnemy != null && attackTarget == null && lmbSkill != SkillType.MOVE_ONLY && lmbSkill != null) {
                if (isSingleTargetMeleeStrike(lmbSkill)) {
                    approachAttackSkill = player.isSkillUnlocked(lmbSkill) ? lmbSkill : SkillType.BASIC_ATTACK;
                    attackTarget = hoveredEnemy;
                } else {
                    tryCastSkill(lmbSkill, hoveredEnemy.getX(), hoveredEnemy.getY(), hoveredEnemy);
                }
            } else if (attackTarget == null) {
                player.setMoveTargetX(mouseWorldX);
                player.setMoveTargetY(mouseWorldY);
                player.setHasMoveTarget(true);
            }
        }

        player.updateTimers(dt);
        updatePendingSkillHits(dt);
        updatePlayerMovement(dt);
        updatePlayerProjectiles(dt);
        updateEnemies(dt);
        updateProjectiles(dt);
        updateGroundLoot(dt);
        updateVisuals3D(dt);
        updateCamera(dt);
    }

    private void updatePlayerMovement(float dt) {
        if (player.isDashing()) {
            player.setDashElapsed(player.getDashElapsed() + dt);
            float t = MathUtils.clamp(player.getDashElapsed() / Math.max(0.01f, player.getDashDuration()), 0f, 1f);
            float ease = 1f - (1f - t) * (1f - t);
            player.setX(MathUtils.lerp(player.getDashStartX(), player.getDashTargetX(), ease));
            player.setY(MathUtils.lerp(player.getDashStartY(), player.getDashTargetY(), ease));
            float[] pos = {player.getX(), player.getY()};
            map.resolvePropCollisions(pos, player.getRadius());
            player.setX(pos[0]);
            player.setY(pos[1]);
            // Fiery ember wake during Dash!
            if (activeParticles.size() < 95) {
                spawnParticleBurst(models.getCritSparkModel(), player.getX(), player.getY(), 0.95f,
                        -player.getFacingX(), -player.getFacingY(), 2, 2.8f, 1.4f, 0.24f, 0.72f, false);
            }
            if (t >= 1f) {
                player.setDashing(false);
            }
            return;
        }
        if (player.isLeaping()) {
            player.setLeapElapsed(player.getLeapElapsed() + dt);
            float t = MathUtils.clamp(player.getLeapElapsed() / player.getLeapDuration(), 0f, 1f);
            player.setX(MathUtils.lerp(player.getLeapStartX(), player.getLeapTargetX(), t));
            player.setY(MathUtils.lerp(player.getLeapStartY(), player.getLeapTargetY(), t));
            player.setLeapHeight(4f * t * (1f - t) * 165f);
            if (t >= 1f) {
                player.setLeaping(false);
                player.setLeapHeight(0f);
                float[] pos = {player.getX(), player.getY()};
                map.resolvePropCollisions(pos, player.getRadius());
                player.setX(pos[0]);
                player.setY(pos[1]);
                executeLeapSlamImpact();
            }
            return;
        }

        if (Math.abs(player.getKnockVx()) > 1f || Math.abs(player.getKnockVy()) > 1f) {
            player.setX(player.getX() + player.getKnockVx() * dt);
            player.setY(player.getY() + player.getKnockVy() * dt);
            player.setKnockVx(player.getKnockVx() * (float) Math.pow(0.02, dt));
            player.setKnockVy(player.getKnockVy() * (float) Math.pow(0.02, dt));
        }

        if (targetLoot != null) {
            if (targetLoot.isPickedUp()) targetLoot = null;
            else if (dist(player.getX(), player.getY(), targetLoot.getX(), targetLoot.getY()) <= 72f) {
                pickupGroundLoot(targetLoot);
                targetLoot = null;
                player.setHasMoveTarget(false);
            }
        }

        if (pendingChestInteract && map.getShipwreckChest() != null) {
            MapProp chest = map.getShipwreckChest();
            if (chest.isOpened()) pendingChestInteract = false;
            else if (dist(player.getX(), player.getY(), chest.getX(), chest.getY()) <= 98f) {
                openShipwreckChest(chest);
                pendingChestInteract = false;
                player.setHasMoveTarget(false);
            }
        }

        if (pendingTownInteract != null && inSafeTown) {
            if (dist(player.getX(), player.getY(), pendingTownInteract.x, pendingTownInteract.y) <= 115f) {
                player.setHasMoveTarget(false);
                TownNpcInstance target = pendingTownInteract;
                pendingTownInteract = null;
                openTownInteraction(target);
            }
        }
        // Animate 3D Idle NPCs in Vila do Ednaldo!
        if (inSafeTown) {
            for (TownNpcInstance inst : townEntities) {
                if (inst.actor != null) {
                    inst.actor.updateTransformAndPose(inst.x, inst.y, 0f,
                            MathUtils.sinDeg(inst.yawDeg), -MathUtils.cosDeg(inst.yawDeg),
                            false, 0f, 0f, 0f, null, 1f, false, 0, false, true, dt);
                }
            }
        }

        if (pendingGateInteract && gateUnlocked) {
            MapProp gate = map.getIronGate();
            if (dist(player.getX(), player.getY(), gate.getX(), gate.getY()) <= 165f) {
                // Transition straight into Vila do Ednaldo (Act 1 Town) & unlock The Stormy Coast!
                pendingGateInteract = false;
                game.getActiveUnlockedAreas().add("act1_town");
                game.getActiveUnlockedAreas().add("the_coast");
                if (!runRecorded) {
                    runRecorded = true;
                    game.getRunHistoryService().recordRun(RunRecord.of(true, runDuration, kills, player.getLevel(), totalDamageDealt));
                }
                AreaDefinition act1Town = progressionService.getArea("act1_town");
                if (act1Town != null) {
                    game.getAssets().getSounds().play(game.getAssets().getSounds().getLevelUp(), 0.7f);
                    travelToArea(act1Town);
                } else {
                    triggerVictory();
                }
                return;
            }
        }

        if (attackTarget != null) {
            if (!attackTarget.isAlive()) {
                attackTarget = null;
            } else {
                SkillType strike = player.isSkillUnlocked(approachAttackSkill) ? approachAttackSkill : SkillType.BASIC_ATTACK;
                float d = dist(player.getX(), player.getY(), attackTarget.getX(), attackTarget.getY());
                float reach = balance.getSkills().getHeavyStrike().getRange() + attackTarget.getRadius();
                if (d <= reach) {
                    player.setHasMoveTarget(false);
                    faceToward(attackTarget.getX(), attackTarget.getY());
                    if (player.canUseSkill(strike)) {
                        executeSingleTargetStrike(strike, attackTarget, attackTarget.getX(), attackTarget.getY());
                    }
                } else {
                    player.setMoveTargetX(attackTarget.getX());
                    player.setMoveTargetY(attackTarget.getY());
                    player.setHasMoveTarget(true);
                }
            }
        }

        if (player.isHasMoveTarget()) {
            float dx = player.getMoveTargetX() - player.getX();
            float dy = player.getMoveTargetY() - player.getY();
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d < 6f) {
                player.setHasMoveTarget(false);
            } else {
                float step = Math.min(d, player.getTotalMoveSpeed() * dt);
                float nx = dx / d;
                float ny = dy / d;
                player.setX(player.getX() + nx * step);
                player.setY(player.getY() + ny * step);
                player.setFacingX(nx);
                player.setFacingY(ny);
                player.setWalkCycle(player.getWalkCycle() + dt * 11f);
            }
        }

        if (inSafeTown) {
            player.setX(MathUtils.clamp(player.getX(), 295f, 1055f));
            player.setY(MathUtils.clamp(player.getY(), 250f, 715f));
        } else {
            float[] pos = {player.getX(), player.getY()};
            map.resolvePropCollisions(pos, player.getRadius());
            player.setX(pos[0]);
            player.setY(pos[1]);
        }
    }

    private void tryCastBoundSlot(HotbarSlot slot, float aimX, float aimY, Enemy target) {
        SkillType bound = player.getBoundSkill(slot);
        if (bound == null || !bound.isCombatSkill()) return;
        tryCastSkill(bound, aimX, aimY, target);
    }

    private boolean isSingleTargetMeleeStrike(SkillType s) {
        return s == SkillType.HEAVY_STRIKE || s == SkillType.BASIC_ATTACK
                || s == SkillType.DOUBLE_STRIKE || s == SkillType.BONESHATTER
                || s == SkillType.POISON_STRIKE || s == SkillType.WILD_STRIKE;
    }

    private void tryCastSkill(SkillType skill, float aimX, float aimY, Enemy target) {
        if (skill == null || !skill.isCombatSkill()) return;
        if (inSafeTown && !skill.isMobility()) {
            return; // Safe Zone: offensive combat skills disabled inside Vila do Ednaldo!
        }
        switch (skill) {
            case CLEAVE -> tryUseCleave(aimX, aimY);
            case REAVE -> tryUseMeleeArcSkill(SkillType.REAVE, aimX, aimY);
            case SWEEP -> tryUseMeleeArcSkill(SkillType.SWEEP, aimX, aimY);
            case LEAP_SLAM -> tryUseLeapSlam(aimX, aimY);
            case GROUND_SLAM -> tryUseGroundSlam(aimX, aimY);
            case DASH -> tryUseDash(aimX, aimY);
            case CHARGE -> tryUseCharge(aimX, aimY);
            case FLICKER_STRIKE -> tryUseFlickerStrike(aimX, aimY, target);
            case CYCLONE -> tryUseCyclone(aimX, aimY);
            case FIREBOLT, FROSTBOLT, SPARKS, CHAIN_LIGHTNING, ICE_NOVA, SHOCK_NOVA, CHAOS_BOLT ->
                    tryUseSpell(skill, aimX, aimY, target);
            case HEAVY_STRIKE, BASIC_ATTACK, DOUBLE_STRIKE, BONESHATTER, POISON_STRIKE, WILD_STRIKE -> {
                if (target != null && target.isAlive()) {
                    com.jpoe.domain.SkillDefinition sDef = com.jpoe.service.SkillAndAuraRegistry.getDefault().getSkill(skill);
                    float baseReach = (sDef != null && sDef.getRange() > 0f) ? sDef.getRange() : balance.getSkills().getHeavyStrike().getRange();
                    float d = dist(player.getX(), player.getY(), target.getX(), target.getY());
                    float reach = baseReach + target.getRadius();
                    if (d <= reach) {
                        if (player.canUseSkill(skill)) {
                            executeSingleTargetStrike(skill, target, target.getX(), target.getY());
                        }
                    } else {
                        approachAttackSkill = skill;
                        attackTarget = target;
                    }
                } else if (player.canUseSkill(skill)) {
                    // Swing in place toward cursor (Shift+LMB or hotkey cast!)
                    executeSingleTargetStrike(skill, null, aimX, aimY);
                }
            }
            default -> {}
        }
    }

    private void tryUseMeleeArcSkill(SkillType skill, float aimX, float aimY) {
        if (!player.canUseSkill(skill)) return;
        player.startCooldown(skill);
        player.setHasMoveTarget(false);
        attackTarget = null;
        faceToward(aimX, aimY);

        float ias = player.getSkillAttackSpeedMultiplier(skill);
        playerActor.triggerSkillAnimation(skill, ias);

        PendingSkillHit hit = new PendingSkillHit();
        hit.skill = skill;
        hit.timer = playerActor.getHitImpactDelay(skill, ias);
        hit.aimX = aimX;
        hit.aimY = aimY;
        pendingHits.add(hit);
    }

    private void tryUseCharge(float aimX, float aimY) {
        if (!player.canUseSkill(SkillType.CHARGE)) return;
        com.jpoe.domain.SkillDefinition def = com.jpoe.service.SkillAndAuraRegistry.getDefault().getSkill(SkillType.CHARGE);
        float aoeMult = player.getSkillAoEMultiplier(SkillType.CHARGE);
        float maxDist = (def != null && def.getDashDistance() > 0f ? def.getDashDistance() : 255f) * aoeMult;
        float hitRadius = (def != null && def.getBaseRadius() > 0f ? def.getBaseRadius() : 85f) * aoeMult;
        float kb = (def != null && def.getKnockback() > 0f) ? def.getKnockback() : 210f;
        float stunDur = (def != null && def.getStunDuration() > 0f) ? def.getStunDuration() : 0.55f;

        float sx = player.getX(), sy = player.getY();
        float dx = aimX - sx, dy = aimY - sy;
        float d = (float) Math.sqrt(dx * dx + dy * dy);
        float nx = d > 1f ? (dx / d) : player.getFacingX();
        float ny = d > 1f ? (dy / d) : player.getFacingY();
        float distGo = Math.min(maxDist, Math.max(130f, d));
        float tx = map.clampX(sx + nx * distGo, player.getRadius());
        float ty = map.clampY(tx, sy + ny * distGo, player.getRadius());

        player.startCooldown(SkillType.CHARGE);
        player.setHasMoveTarget(false);
        attackTarget = null;
        faceToward(tx, ty);

        player.setDashing(true);
        player.setDashStartX(sx);
        player.setDashStartY(sy);
        player.setDashTargetX(tx);
        player.setDashTargetY(ty);
        player.setDashElapsed(0f);
        player.setDashDuration(def != null && def.getBaseDuration() > 0.05f ? def.getBaseDuration() : 0.18f);
        playerActor.triggerSkillAnimation(SkillType.CHARGE, 1.3f);

        game.getAssets().getSounds().play(game.getAssets().getSounds().getLeapSlam(), 0.65f);
        spawnVfxRing(sx, sy, 1.9f, 0.25f, false);
        spawnVfxRing(tx, ty, hitRadius * S * 1.05f, 0.32f, true);
        spawnParticleBurst(models.getDebrisRockModel(), sx, sy, 0.5f, -nx, -ny, 10, 5.5f, 4.0f, 0.55f, 1.0f, true);
        triggerImpactFlash(tx, ty, 1.0f, 0.36f, 0.14f, 115f, 0.18f);

        // Damage & stun every enemy caught along the Charge path segment!
        float segX = tx - sx, segY = ty - sy;
        float segLenSq = Math.max(1f, segX * segX + segY * segY);
        boolean hitAny = false;
        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;
            float t = MathUtils.clamp(((e.getX() - sx) * segX + (e.getY() - sy) * segY) / segLenSq, 0f, 1f);
            float cx = sx + t * segX, cy = sy + t * segY;
            if (dist(cx, cy, e.getX(), e.getY()) <= hitRadius + e.getRadius()) {
                DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, SkillType.CHARGE);
                applyDamageToEnemy(e, dmg, kb, SkillType.CHARGE);
                e.setStunTimer(Math.max(e.getStunTimer(), e.isBoss() ? stunDur * 0.35f : stunDur));
                hitAny = true;
            }
        }
        if (hitAny) addScreenShake(0.40f);
    }

    private void tryUseFlickerStrike(float aimX, float aimY, Enemy preferred) {
        if (!player.canUseSkill(SkillType.FLICKER_STRIKE)) return;
        com.jpoe.domain.SkillDefinition def = com.jpoe.service.SkillAndAuraRegistry.getDefault().getSkill(SkillType.FLICKER_STRIKE);
        float maxRange = (def != null && def.getRange() > 0f) ? def.getRange() : 330f;
        float kb = (def != null && def.getKnockback() > 0f) ? def.getKnockback() : 75f;
        float stunDur = (def != null) ? def.getStunDuration() : 0.22f;

        Enemy victim = null;
        if (preferred != null && preferred.isAlive()
                && dist(player.getX(), player.getY(), preferred.getX(), preferred.getY()) <= maxRange + preferred.getRadius()) {
            victim = preferred;
        } else {
            float bestD = Float.MAX_VALUE;
            for (Enemy e : enemies) {
                if (!e.isAlive()) continue;
                float dPlayer = dist(player.getX(), player.getY(), e.getX(), e.getY());
                float dCursor = dist(aimX, aimY, e.getX(), e.getY());
                if (dPlayer <= maxRange + e.getRadius() && dCursor < bestD) {
                    bestD = dCursor;
                    victim = e;
                }
            }
        }

        player.startCooldown(SkillType.FLICKER_STRIKE);
        player.setHasMoveTarget(false);
        attackTarget = null;

        float ox = player.getX(), oy = player.getY();
        float tx, ty;
        if (victim != null) {
            float ang = MathUtils.atan2(victim.getY() - oy, victim.getX() - ox);
            float offset = victim.getRadius() + player.getRadius() + 10f;
            tx = map.clampX(victim.getX() - MathUtils.cos(ang) * offset, player.getRadius());
            ty = map.clampY(tx, victim.getY() - MathUtils.sin(ang) * offset, player.getRadius());
            faceToward(victim.getX(), victim.getY());
        } else {
            float ang = MathUtils.atan2(aimY - oy, aimX - ox);
            float d = Math.min(maxRange * 0.72f, Math.max(110f, dist(ox, oy, aimX, aimY)));
            tx = map.clampX(ox + MathUtils.cos(ang) * d, player.getRadius());
            ty = map.clampY(tx, oy + MathUtils.sin(ang) * d, player.getRadius());
            faceToward(tx, ty);
        }

        // Instant shadow-rift blink with emerald afterimage trail!
        spawnVfxRingModel(models.getRingEmeraldModel(), ox, oy, 1.55f, 0.24f);
        for (int step = 1; step <= 3; step++) {
            float frac = step / 4f;
            float mx = MathUtils.lerp(ox, tx, frac);
            float my = MathUtils.lerp(oy, ty, frac);
            spawnVfxRingModel(models.getRingEmeraldModel(), mx, my, 0.85f, 0.18f);
            spawnParticleBurst(models.getCritSparkModel(), mx, my, 1.05f, 0f, 0f, 3, 2.2f, 1.6f, 0.22f, 0.72f, false);
        }
        player.setX(tx);
        player.setY(ty);
        float ias = player.getSkillAttackSpeedMultiplier(SkillType.FLICKER_STRIKE);
        playerActor.triggerSkillAnimation(SkillType.FLICKER_STRIKE, ias);
        game.getAssets().getSounds().play(game.getAssets().getSounds().getCritHit(), 0.62f);

        float yaw = MathUtils.atan2(player.getFacingX(), -player.getFacingY()) * MathUtils.radiansToDegrees;
        spawnVfxSlashModel(models.getSlashEmeraldModel(), tx, ty, yaw - 18f, 22f, 84f, 2.35f, 0.22f, 0f);
        spawnVfxSlashModel(models.getSlashEmeraldModel(), tx, ty, yaw + 18f, -22f, -84f, 2.45f, 0.22f, 0.04f);
        spawnVfxRingModel(models.getRingEmeraldModel(), tx, ty, 2.0f, 0.26f);
        spawnParticleBurst(models.getCritSparkModel(), tx, ty, 1.15f, 0f, 0f, 14, 6.4f, 3.4f, 0.34f, 1.0f, false);
        triggerImpactFlash(tx, ty, 0.24f, 0.98f, 0.58f, 120f, 0.16f);

        if (victim != null && victim.isAlive()) {
            DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, SkillType.FLICKER_STRIKE);
            applyDamageToEnemy(victim, dmg, kb, SkillType.FLICKER_STRIKE);
            if (stunDur > 0f && victim.isAlive()) {
                victim.setStunTimer(Math.max(victim.getStunTimer(), victim.isBoss() ? stunDur * 0.35f : stunDur));
            }
            // Authentic PoE Flicker Strike reset on Crit or Kill (Frenzy chain!)
            if (dmg.critical() || !victim.isAlive()) {
                player.getSkillCooldowns().put(SkillType.FLICKER_STRIKE, 0.18f);
                spawnFloatingText3D(tx, ty, 2.75f, "FRENZY RESET!", new Color(0.32f, 1.0f, 0.64f, 1f), 0.92f);
            }
            addScreenShake(0.32f);
        }
    }

    private void tryUseCyclone(float aimX, float aimY) {
        if (!player.canUseSkill(SkillType.CYCLONE)) return;
        com.jpoe.domain.SkillDefinition def = com.jpoe.service.SkillAndAuraRegistry.getDefault().getSkill(SkillType.CYCLONE);
        float stepDist = (def != null && def.getDashDistance() > 0f) ? def.getDashDistance() : 125f;
        int pulses = (def != null && def.getHitCount() > 1) ? def.getHitCount() : 3;
        float dur = (def != null && def.getBaseDuration() > 0.1f) ? def.getBaseDuration() : 0.36f;

        float sx = player.getX(), sy = player.getY();
        float dx = aimX - sx, dy = aimY - sy;
        float d = (float) Math.sqrt(dx * dx + dy * dy);
        float nx = d > 1f ? (dx / d) : player.getFacingX();
        float ny = d > 1f ? (dy / d) : player.getFacingY();
        float go = Math.min(stepDist, Math.max(45f, d));
        float tx = map.clampX(sx + nx * go, player.getRadius());
        float ty = map.clampY(tx, sy + ny * go, player.getRadius());

        player.startCooldown(SkillType.CYCLONE);
        player.setHasMoveTarget(false);
        attackTarget = null;
        faceToward(tx, ty);

        player.setDashing(true);
        player.setDashStartX(sx);
        player.setDashStartY(sy);
        player.setDashTargetX(tx);
        player.setDashTargetY(ty);
        player.setDashElapsed(0f);
        player.setDashDuration(dur);

        float ias = player.getSkillAttackSpeedMultiplier(SkillType.CYCLONE);
        playerActor.triggerSkillAnimation(SkillType.CYCLONE, ias);
        game.getAssets().getSounds().play(game.getAssets().getSounds().getCleave(), 0.65f);

        for (int p = 0; p < pulses; p++) {
            PendingSkillHit hit = new PendingSkillHit();
            hit.skill = SkillType.CYCLONE;
            hit.timer = (dur / pulses) * p + 0.03f;
            hit.aimX = tx;
            hit.aimY = ty;
            pendingHits.add(hit);
        }
    }

    private void tryUseGroundSlam(float aimX, float aimY) {
        if (!player.canUseSkill(SkillType.GROUND_SLAM)) return;
        player.startCooldown(SkillType.GROUND_SLAM);
        player.setHasMoveTarget(false);
        attackTarget = null;
        faceToward(aimX, aimY);

        float ias = player.getSkillAttackSpeedMultiplier(SkillType.GROUND_SLAM);
        playerActor.triggerSkillAnimation(SkillType.GROUND_SLAM, ias);

        PendingSkillHit hit = new PendingSkillHit();
        hit.skill = SkillType.GROUND_SLAM;
        hit.timer = playerActor.getHitImpactDelay(SkillType.GROUND_SLAM, ias);
        hit.aimX = aimX;
        hit.aimY = aimY;
        pendingHits.add(hit);
    }

    private void tryUseDash(float aimX, float aimY) {
        if (!player.canUseSkill(SkillType.DASH)) return;
        float maxRange = 235f * player.getSkillAoEMultiplier(SkillType.DASH);
        float dx = aimX - player.getX();
        float dy = aimY - player.getY();
        float d = (float) Math.sqrt(dx * dx + dy * dy);
        float nx = d > 1f ? (dx / d) : player.getFacingX();
        float ny = d > 1f ? (dy / d) : player.getFacingY();
        float distGo = Math.min(maxRange, Math.max(115f, d));
        float tx = map.clampX(player.getX() + nx * distGo, player.getRadius());
        float ty = map.clampY(tx, player.getY() + ny * distGo, player.getRadius());

        player.startCooldown(SkillType.DASH);
        player.setHasMoveTarget(false);
        attackTarget = null;
        faceToward(tx, ty);

        player.setDashing(true);
        player.setDashStartX(player.getX());
        player.setDashStartY(player.getY());
        player.setDashTargetX(tx);
        player.setDashTargetY(ty);
        player.setDashElapsed(0f);
        player.setDashDuration(0.14f);
        playerActor.triggerSkillAnimation(SkillType.DASH, 1.2f);

        game.getAssets().getSounds().play(game.getAssets().getSounds().getLeapLaunch(), 0.50f);
        spawnVfxRing(player.getX(), player.getY(), 1.5f, 0.24f, true);
        spawnParticleBurst(models.getCritSparkModel(), player.getX(), player.getY(), 0.9f,
                -nx, -ny, 10, 5.2f, 2.5f, 0.30f, 0.85f, false);
        triggerImpactFlash(player.getX(), player.getY(), 1.0f, 0.54f, 0.16f, 82f, 0.14f);
    }

    private void tryUseSpell(SkillType spell, float aimX, float aimY, Enemy target) {
        if (!player.canUseSkill(spell)) return;
        player.startCooldown(spell);
        player.setHasMoveTarget(false);
        attackTarget = null;
        faceToward(aimX, aimY);

        float ias = player.getSkillAttackSpeedMultiplier(spell);
        playerActor.triggerSkillAnimation(spell, ias);

        PendingSkillHit hit = new PendingSkillHit();
        hit.skill = spell;
        hit.timer = playerActor.getHitImpactDelay(spell, ias);
        hit.targetEnemy = target;
        hit.aimX = aimX;
        hit.aimY = aimY;
        pendingHits.add(hit);
    }

    private void executeSingleTargetStrike(SkillType skill, Enemy target, float aimX, float aimY) {
        player.startCooldown(skill);
        player.setHasMoveTarget(false);
        faceToward(aimX, aimY);
        float ias = player.getSkillAttackSpeedMultiplier(skill);
        playerActor.triggerSkillAnimation(skill, ias);
        game.getAssets().getSounds().play(game.getAssets().getSounds().getSwing(), 0.45f);

        PendingSkillHit hit = new PendingSkillHit();
        hit.skill = skill;
        hit.timer = playerActor.getHitImpactDelay(skill, ias);
        hit.targetEnemy = target;
        hit.aimX = aimX;
        hit.aimY = aimY;
        pendingHits.add(hit);
    }

    private void tryUseCleave(float aimX, float aimY) {
        if (!player.canUseSkill(SkillType.CLEAVE)) return;
        player.startCooldown(SkillType.CLEAVE);
        player.setHasMoveTarget(false);
        attackTarget = null;
        faceToward(aimX, aimY);

        float ias = player.getSkillAttackSpeedMultiplier(SkillType.CLEAVE);
        playerActor.triggerSkillAnimation(SkillType.CLEAVE, ias);

        PendingSkillHit hit = new PendingSkillHit();
        hit.skill = SkillType.CLEAVE;
        hit.timer = playerActor.getHitImpactDelay(SkillType.CLEAVE, ias);
        hit.aimX = aimX;
        hit.aimY = aimY;
        pendingHits.add(hit);
    }

    private void updatePendingSkillHits(float dt) {
        Iterator<PendingSkillHit> it = pendingHits.iterator();
        while (it.hasNext()) {
            PendingSkillHit h = it.next();
            h.timer -= dt;
            if (h.timer > 0f) continue;
            it.remove();
            if (!player.isAlive()) continue;

            if (isSingleTargetMeleeStrike(h.skill)) {
                executeSingleTargetImpact(h);
            } else if (h.skill == SkillType.CLEAVE || h.skill == SkillType.REAVE || h.skill == SkillType.SWEEP) {
                executeMeleeArcOrNovaImpact(h.skill);
            } else if (h.skill == SkillType.CYCLONE) {
                executeCyclonePulse();
            } else if (h.skill == SkillType.GROUND_SLAM) {
                executeGroundSlamImpact();
            } else if (h.skill == SkillType.FIREBOLT) {
                launchFirebolt(h.aimX, h.aimY);
            } else if (h.skill == SkillType.FROSTBOLT) {
                launchFrostbolt(h.aimX, h.aimY);
            } else if (h.skill == SkillType.SPARKS) {
                launchSparks(h.aimX, h.aimY);
            } else if (h.skill == SkillType.CHAIN_LIGHTNING) {
                executeChainLightning(h.aimX, h.aimY, h.targetEnemy);
            } else if (h.skill == SkillType.ICE_NOVA) {
                executeIceNova();
            } else if (h.skill == SkillType.SHOCK_NOVA) {
                executeShockNova();
            } else if (h.skill == SkillType.CHAOS_BOLT) {
                launchChaosBolt(h.aimX, h.aimY);
            }
        }
    }

    private void executeSingleTargetImpact(PendingSkillHit h) {
        com.jpoe.domain.SkillDefinition def = com.jpoe.service.SkillAndAuraRegistry.getDefault().getSkill(h.skill);
        float yaw = MathUtils.atan2(player.getFacingX(), -player.getFacingY()) * MathUtils.radiansToDegrees;
        float baseRange = (def != null && def.getRange() > 0f) ? def.getRange() : balance.getSkills().getHeavyStrike().getRange();
        float kb = (def != null && def.getKnockback() > 0f) ? def.getKnockback()
                : ((h.skill == SkillType.HEAVY_STRIKE) ? balance.getSkills().getHeavyStrike().getKnockback() : 55f);
        float aoeMult = player.getSkillAoEMultiplier(h.skill);

        if (h.skill == SkillType.DOUBLE_STRIKE) {
            spawnVfxSlash(player.getX(), player.getY(), yaw - 14f, 18f, 62f, 1.95f, 0.16f, 0f, false);
            spawnVfxSlash(player.getX(), player.getY(), yaw + 14f, -18f, -62f, 2.05f, 0.16f, 0.07f, true);
        } else {
            spawnVfxSlash(player.getX(), player.getY(), yaw, -20f, 52f,
                    h.skill == SkillType.HEAVY_STRIKE || h.skill == SkillType.BONESHATTER ? 2.15f : 1.85f, 0.18f, 0f,
                    h.skill == SkillType.BONESHATTER);
        }

        Enemy victim = h.targetEnemy;
        if (victim == null || !victim.isAlive()) {
            float bestD = Float.MAX_VALUE;
            for (Enemy e : enemies) {
                if (!e.isAlive()) continue;
                float d = dist(player.getX(), player.getY(), e.getX(), e.getY());
                if (d <= baseRange + e.getRadius() + 20f && d < bestD) {
                    bestD = d;
                    victim = e;
                }
            }
        }
        if (victim == null || !victim.isAlive()) return;
        float reach = baseRange + victim.getRadius() + 30f;
        if (dist(player.getX(), player.getY(), victim.getX(), victim.getY()) > reach) return;

        // Authentic PoE Reave rule: using a non-movement attack/spell other than Reave drops Reave Stages
        if (h.skill != SkillType.REAVE && !h.skill.isMobility()) {
            player.resetReaveStages();
        }
        int hits = (def != null && def.getHitCount() > 1) ? def.getHitCount() : 1;
        boolean targetWasBleeding = victim.getBleedTimer() > 0f;
        for (int k = 0; k < hits; k++) {
            if (!victim.isAlive()) break;
            DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, h.skill);
            // PoE Double Strike bonus: +35% MORE damage against Bleeding targets!
            if (h.skill == SkillType.DOUBLE_STRIKE && targetWasBleeding) {
                dmg = new DamageResult(Math.round(dmg.amount() * 1.35f), Math.round(dmg.physicalAmount() * 1.35f),
                        Math.round(dmg.elementalAmount() * 1.35f), dmg.critical());
            }
            applyDamageToEnemy(victim, dmg, k == hits - 1 ? kb : kb * 0.35f, h.skill);
            if (h.skill == SkillType.DOUBLE_STRIKE && victim.isAlive()) {
                victim.setBleedTimer(4.0f);
                victim.setBleedDps(Math.max(victim.getBleedDps(), dmg.amount() * 0.32f));
            }
            if (h.skill == SkillType.POISON_STRIKE && victim.isAlive()) {
                victim.setPoisonTimer(4.0f);
                victim.setPoisonStacks(Math.min(12, victim.getPoisonStacks() + 1));
                victim.setPoisonDps(victim.getPoisonDps() + Math.max(3f, dmg.amount() * 0.22f));
            }
        }
        if (def != null && def.getStunDuration() > 0f && victim.isAlive()) {
            victim.setStunTimer(Math.max(victim.getStunTimer(), victim.isBoss() ? def.getStunDuration() * 0.35f : def.getStunDuration()));
        }

        // Special secondary skill effects from JSON behavior kind!
        if (h.skill == SkillType.BONESHATTER) {
            // PoE Boneshatter signature Trauma stacking (+10% MORE dmg per stack + Armour-mitigated recoil!)
            player.addTraumaStack();
            int tStacks = player.getTraumaStacks();
            float rawSelf = 3.0f * tStacks;
            float selfDmg = game.getCombatService().calculateEnemyDamageToPlayer(rawSelf, rawSelf, 1f, player);
            if (selfDmg >= 1f && player.getLife() > selfDmg + 2f) {
                player.setLife(player.getLife() - selfDmg);
            }
            float shockRad = (def != null && def.getBaseRadius() > 0f ? def.getBaseRadius() : 135f) * aoeMult * (1f + tStacks * 0.06f);
            game.getAssets().getSounds().play(game.getAssets().getSounds().getLeapSlam(), 0.72f);
            spawnGroundDecal(models.getCraterModel(), victim.getX(), victim.getY(), shockRad * S * 0.90f, 3.2f);
            spawnVfxRing(victim.getX(), victim.getY(), shockRad * S, 0.30f, true);
            spawnVfxRing(victim.getX(), victim.getY(), shockRad * S * 0.62f, 0.22f, false);
            spawnParticleBurst(models.getDebrisRockModel(), victim.getX(), victim.getY(), 0.45f, 0f, 0f, 12 + tStacks, 6.2f, 5.4f, 0.65f, 1.15f, true);
            triggerImpactFlash(victim.getX(), victim.getY(), 1.0f, 0.38f, 0.16f, 130f + tStacks * 8f, 0.18f);
            addScreenShake(0.42f + tStacks * 0.03f);
            for (Enemy other : enemies) {
                if (!other.isAlive() || other == victim) continue;
                if (dist(victim.getX(), victim.getY(), other.getX(), other.getY()) <= shockRad + other.getRadius()) {
                    DamageResult shockDmg = game.getCombatService().calculatePlayerDamage(player, SkillType.BONESHATTER);
                    applyDamageToEnemy(other, shockDmg, kb * 0.75f, SkillType.BONESHATTER);
                }
            }
        } else if (h.skill == SkillType.POISON_STRIKE) {
            float poolRad = (def != null && def.getBaseRadius() > 0f ? def.getBaseRadius() : 92f) * aoeMult;
            spawnGroundDecal(models.getAcidPuddleModel(), victim.getX(), victim.getY(), poolRad * S * 0.95f,
                    def != null && def.getPoisonDuration() > 0f ? def.getPoisonDuration() : 3.5f);
            spawnVfxRingModel(models.getRingEmeraldModel(), victim.getX(), victim.getY(), poolRad * S * 0.95f, 0.32f);
            spawnParticleBurst(models.getVenomDropModel(), victim.getX(), victim.getY(), 0.9f, 0f, 0f, 14, 4.8f, 3.6f, 0.50f, 1.10f, true);
            triggerImpactFlash(victim.getX(), victim.getY(), 0.24f, 0.96f, 0.32f, 105f, 0.16f);
            for (Enemy other : enemies) {
                if (!other.isAlive() || other == victim) continue;
                if (dist(victim.getX(), victim.getY(), other.getX(), other.getY()) <= poolRad + other.getRadius()) {
                    DamageResult splash = game.getCombatService().calculatePlayerDamage(player, SkillType.POISON_STRIKE);
                    applyDamageToEnemy(other, new DamageResult(Math.max(1f, splash.amount() * 0.55f), 0f, Math.round(splash.amount() * 0.55f), false), 20f, SkillType.POISON_STRIKE);
                    if (other.isAlive()) {
                        other.setPoisonTimer(3.5f);
                        other.setPoisonStacks(Math.min(12, other.getPoisonStacks() + 1));
                        other.setPoisonDps(other.getPoisonDps() + Math.max(2f, splash.amount() * 0.16f));
                    }
                }
            }
        } else if (h.skill == SkillType.WILD_STRIKE) {
            float wildRad = (def != null && def.getBaseRadius() > 0f ? def.getBaseRadius() : 135f) * aoeMult;
            int rollElem = MathUtils.random(2); // 0=Fire explosion, 1=3 Fanned Cold Icy Waves, 2=4-Jump Lightning Arc!
            if (rollElem == 0) {
                spawnVfxRing(victim.getX(), victim.getY(), wildRad * S, 0.28f, true);
                spawnVfxRing(victim.getX(), victim.getY(), wildRad * S * 0.65f, 0.22f, false);
                spawnGroundDecal(models.getCraterModel(), victim.getX(), victim.getY(), wildRad * S * 0.65f, 2.2f);
                spawnParticleBurst(models.getCritSparkModel(), victim.getX(), victim.getY(), 1.1f, 0f, 0f, 16, 6.6f, 4.0f, 0.40f, 1.15f, false);
                triggerImpactFlash(victim.getX(), victim.getY(), 1.0f, 0.44f, 0.10f, 125f, 0.16f);
                for (Enemy other : enemies) {
                    if (!other.isAlive() || other == victim) continue;
                    if (dist(victim.getX(), victim.getY(), other.getX(), other.getY()) <= wildRad + other.getRadius()) {
                        DamageResult fireDmg = game.getCombatService().calculatePlayerDamage(player, SkillType.WILD_STRIKE);
                        applyDamageToEnemy(other, fireDmg, 65f, SkillType.WILD_STRIKE);
                    }
                }
            } else if (rollElem == 1) {
                // PoE Cold Wild Strike: fan 3 piercing icy waves forward!
                float baseAng = MathUtils.atan2(player.getFacingY(), player.getFacingX());
                for (int w = -1; w <= 1; w++) {
                    float a = baseAng + w * 0.28f;
                    spawnPlayerProjectile(SkillType.FROSTBOLT, models.getFrostOrbModel(),
                            victim.getX(), victim.getY(),
                            MathUtils.cos(a) * 440f, MathUtils.sin(a) * 440f,
                            20f * aoeMult, 0.85f, aoeMult, true, 0);
                }
                spawnVfxRingBlue(victim.getX(), victim.getY(), wildRad * S * 0.85f, 0.30f);
                spawnParticleBurst(models.getFrostShardModel(), victim.getX(), victim.getY(), 1.1f, 0f, 0f, 14, 5.6f, 3.8f, 0.46f, 1.1f, true);
                triggerImpactFlash(victim.getX(), victim.getY(), 0.28f, 0.84f, 1.0f, 115f, 0.16f);
                float chill = (def != null && def.getChillDuration() > 0f) ? def.getChillDuration() : 2.6f;
                victim.setChillTimer(Math.max(victim.getChillTimer(), chill));
            } else {
                Enemy prev = victim;
                int arcs = 0;
                for (Enemy other : enemies) {
                    if (!other.isAlive() || other == victim || arcs >= 4) continue;
                    if (dist(prev.getX(), prev.getY(), other.getX(), other.getY()) <= wildRad * 1.55f + other.getRadius()) {
                        spawnLightningBeam(prev.getX(), prev.getY(), other.getX(), other.getY(), 0.22f);
                        spawnVfxRingBlue(other.getX(), other.getY(), 1.35f, 0.22f);
                        DamageResult arcDmg = game.getCombatService().calculatePlayerDamage(player, SkillType.WILD_STRIKE);
                        applyDamageToEnemy(other, arcDmg, 35f, SkillType.WILD_STRIKE);
                        prev = other;
                        arcs++;
                    }
                }
                triggerImpactFlash(victim.getX(), victim.getY(), 0.48f, 0.82f, 1.0f, 120f, 0.15f);
            }
        }
    }

    private void executeMeleeArcOrNovaImpact(SkillType skill) {
        if (skill != SkillType.REAVE) {
            player.resetReaveStages();
        }
        com.jpoe.domain.SkillDefinition def = com.jpoe.service.SkillAndAuraRegistry.getDefault().getSkill(skill);
        float aoeMult = player.getSkillAoEMultiplier(skill);
        float baseRange = (def != null && def.getRange() > 0f) ? def.getRange() : balance.getSkills().getCleave().getRange();
        float effectiveRange = baseRange * aoeMult;
        float arcDeg = (def != null && def.getArcDegrees() > 0f) ? def.getArcDegrees() : 145f;
        float kb = (def != null && def.getKnockback() > 0f) ? def.getKnockback() : 115f;
        float stunDur = (def != null) ? def.getStunDuration() : 0f;
        float aimAngle = MathUtils.atan2(player.getFacingY(), player.getFacingX());
        float yaw = MathUtils.atan2(player.getFacingX(), -player.getFacingY()) * MathUtils.radiansToDegrees;

        game.getAssets().getSounds().play(game.getAssets().getSounds().getCleave(), 0.65f);
        float arcRad = effectiveRange * S * 1.08f;
        if (skill == SkillType.REAVE) {
            // PoE Signature Reave: Layered expanding emerald energy waves scaling visually with Stages (1..4)!
            int stage = Math.max(1, player.getReaveStacks() + 1);
            for (int layer = 0; layer < Math.min(4, stage); layer++) {
                float layerScale = arcRad * (0.55f + 0.18f * layer);
                float fwdOff = 14f * layer;
                spawnVfxSlashModel(models.getSlashEmeraldModel(),
                        player.getX() + player.getFacingX() * fwdOff,
                        player.getY() + player.getFacingY() * fwdOff,
                        yaw + (layer % 2 == 0 ? -12f : 12f),
                        layer % 2 == 0 ? 12f : -12f,
                        layer % 2 == 0 ? 74f : -74f,
                        layerScale, 0.24f, layer * 0.032f);
            }
            spawnVfxRingModel(models.getRingEmeraldModel(),
                    player.getX() + player.getFacingX() * (effectiveRange * 0.35f),
                    player.getY() + player.getFacingY() * (effectiveRange * 0.35f),
                    effectiveRange * S * 0.82f, 0.30f);
            triggerImpactFlash(player.getX() + player.getFacingX() * 64f, player.getY() + player.getFacingY() * 64f,
                    0.22f, 1.0f, 0.56f, 92f + stage * 16f, 0.16f);
        } else if (arcDeg >= 350f) {
            // Full 360-degree Sweep!
            spawnVfxSlash(player.getX(), player.getY(), yaw, 10f, 180f, arcRad, 0.26f, 0f, false);
            spawnVfxSlash(player.getX(), player.getY(), yaw + 180f, -10f, 180f, arcRad * 1.04f, 0.26f, 0.03f, true);
            spawnVfxRing(player.getX(), player.getY(), effectiveRange * S * 0.98f, 0.30f, true);
            triggerImpactFlash(player.getX(), player.getY(), 1.0f, 0.38f, 0.18f, 110f, 0.16f);
        } else {
            // Cleave: Twin crimson & fiery steel arcs!
            spawnVfxSlash(player.getX(), player.getY(), yaw - 14f, +18f, 68f, arcRad, 0.25f, 0f, false);
            spawnVfxSlash(player.getX(), player.getY(), yaw + 14f, -18f, -68f, arcRad * 1.05f, 0.25f, 0.045f, true);
            spawnVfxRing(player.getX(), player.getY(), effectiveRange * S * 0.90f, 0.28f, false);
            triggerImpactFlash(player.getX() + player.getFacingX() * 48f, player.getY() + player.getFacingY() * 48f,
                    1.0f, 0.44f, 0.14f, 92f, 0.14f);
        }
        spawnParticleBurst(skill == SkillType.REAVE ? models.getVenomDropModel() : models.getCritSparkModel(),
                player.getX() + player.getFacingX() * 48f, player.getY() + player.getFacingY() * 48f, 1.05f,
                player.getFacingX(), player.getFacingY(), 10, 5.8f, 2.4f, 0.28f, 0.92f, false);

        float halfArc = (arcDeg * 0.5f) * MathUtils.degreesToRadians;
        boolean hitAny = false;
        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;
            float dx = e.getX() - player.getX();
            float dy = e.getY() - player.getY();
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d <= effectiveRange + e.getRadius()) {
                float diff = Math.abs(normalizeAngle(MathUtils.atan2(dy, dx) - aimAngle));
                if (arcDeg >= 350f || diff <= halfArc || d < e.getRadius() + 34f) {
                    DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, skill);
                    applyDamageToEnemy(e, dmg, kb, skill);
                    if (stunDur > 0f) {
                        e.setStunTimer(Math.max(e.getStunTimer(), e.isBoss() ? stunDur * 0.35f : stunDur));
                    }
                    hitAny = true;
                }
            }
        }
        if (skill == SkillType.REAVE) {
            // Gain a Reave Stage on every hit (or refresh if swinging) — max 4 Stages (+100% MORE AoE!)
            if (hitAny || player.getReaveStacks() < 4) {
                int prev = player.getReaveStacks();
                player.addReaveStage();
                if (player.getReaveStacks() > prev) {
                    spawnFloatingText3D(player.getX(), player.getY(), 2.65f,
                            "REAVE STAGE " + player.getReaveStacks() + "/4", new Color(0.28f, 1.0f, 0.58f, 1f), 0.90f);
                }
            }
        }
        if (hitAny) addScreenShake(arcDeg >= 350f ? 0.38f : 0.30f);
    }

    private void executeCyclonePulse() {
        com.jpoe.domain.SkillDefinition def = com.jpoe.service.SkillAndAuraRegistry.getDefault().getSkill(SkillType.CYCLONE);
        float aoeMult = player.getSkillAoEMultiplier(SkillType.CYCLONE);
        float rad = (def != null && def.getBaseRadius() > 0f ? def.getBaseRadius() : 128f) * aoeMult;
        float kb = (def != null && def.getKnockback() > 0f) ? def.getKnockback() : 35f;
        float spinYaw = MathUtils.random(0f, 360f);

        spawnVfxSlashModel(models.getSlashEmeraldModel(), player.getX(), player.getY(), spinYaw, 8f, 180f, rad * S, 0.16f, 0f);
        spawnVfxSlashModel(models.getSlashEmeraldModel(), player.getX(), player.getY(), spinYaw + 180f, -8f, 180f, rad * S * 1.06f, 0.16f, 0.02f);
        spawnVfxRingModel(models.getRingEmeraldModel(), player.getX(), player.getY(), rad * S * 0.96f, 0.18f);
        triggerImpactFlash(player.getX(), player.getY(), 0.24f, 0.96f, 0.58f, 82f, 0.10f);

        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;
            if (dist(player.getX(), player.getY(), e.getX(), e.getY()) <= rad + e.getRadius()) {
                DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, SkillType.CYCLONE);
                applyDamageToEnemy(e, dmg, kb, SkillType.CYCLONE);
            }
        }
    }

    private void executeIceNova() {
        com.jpoe.domain.SkillDefinition def = com.jpoe.service.SkillAndAuraRegistry.getDefault().getSkill(SkillType.ICE_NOVA);
        float aoeMult = player.getSkillAoEMultiplier(SkillType.ICE_NOVA);
        float rad = (def != null && def.getBaseRadius() > 0f ? def.getBaseRadius() : 195f) * aoeMult;
        float chill = (def != null && def.getChillDuration() > 0f) ? def.getChillDuration() : 3.8f;
        float kb = (def != null && def.getKnockback() > 0f) ? def.getKnockback() : 95f;

        game.getAssets().getSounds().play(game.getAssets().getSounds().getSpitterShoot(), 0.65f);
        spawnVfxRingBlue(player.getX(), player.getY(), rad * S, 0.36f);
        spawnVfxRingBlue(player.getX(), player.getY(), rad * S * 0.60f, 0.24f);
        spawnParticleBurst(models.getFrostShardModel(), player.getX(), player.getY(), 1.0f, 0f, 0f, 22, 7.2f, 4.6f, 0.52f, 1.25f, true);
        triggerImpactFlash(player.getX(), player.getY(), 0.28f, 0.84f, 1.0f, 145f, 0.20f);
        addScreenShake(0.34f);

        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;
            if (dist(player.getX(), player.getY(), e.getX(), e.getY()) <= rad + e.getRadius()) {
                DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, SkillType.ICE_NOVA);
                applyDamageToEnemy(e, dmg, kb, SkillType.ICE_NOVA);
                e.setChillTimer(Math.max(e.getChillTimer(), chill));
            }
        }
    }

    private void executeShockNova() {
        com.jpoe.domain.SkillDefinition def = com.jpoe.service.SkillAndAuraRegistry.getDefault().getSkill(SkillType.SHOCK_NOVA);
        float aoeMult = player.getSkillAoEMultiplier(SkillType.SHOCK_NOVA);
        float rad = (def != null && def.getBaseRadius() > 0f ? def.getBaseRadius() : 215f) * aoeMult;
        float kb = (def != null && def.getKnockback() > 0f) ? def.getKnockback() : 70f;
        float stun = (def != null) ? def.getStunDuration() : 0.25f;

        game.getAssets().getSounds().play(game.getAssets().getSounds().getCritHit(), 0.70f);
        spawnVfxRingBlue(player.getX(), player.getY(), rad * S, 0.34f);
        spawnVfxRing(player.getX(), player.getY(), rad * S * 0.88f, 0.28f, true);
        spawnParticleBurst(models.getLightningShardModel(), player.getX(), player.getY(), 1.15f, 0f, 0f, 20, 7.6f, 3.8f, 0.38f, 1.15f, false);
        triggerImpactFlash(player.getX(), player.getY(), 0.45f, 0.78f, 1.0f, 150f, 0.20f);
        addScreenShake(0.36f);

        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;
            float d = dist(player.getX(), player.getY(), e.getX(), e.getY());
            if (d <= rad + e.getRadius()) {
                DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, SkillType.SHOCK_NOVA);
                // Signature Shock Nova outer-ring bonus (+30% damage on outer half of ring!)
                if (d >= rad * 0.45f) {
                    dmg = new DamageResult(Math.round(dmg.amount() * 1.30f), dmg.physicalAmount(),
                            Math.round(dmg.elementalAmount() * 1.30f), dmg.critical());
                }
                spawnLightningBeam(player.getX(), player.getY(), e.getX(), e.getY(), 0.18f);
                applyDamageToEnemy(e, dmg, kb, SkillType.SHOCK_NOVA);
                if (stun > 0f) {
                    e.setStunTimer(Math.max(e.getStunTimer(), e.isBoss() ? stun * 0.3f : stun));
                }
            }
        }
    }

    private void launchChaosBolt(float aimX, float aimY) {
        com.jpoe.domain.SkillDefinition def = com.jpoe.service.SkillAndAuraRegistry.getDefault().getSkill(SkillType.CHAOS_BOLT);
        float ang = MathUtils.atan2(aimY - player.getY(), aimX - player.getX());
        float nx = MathUtils.cos(ang), ny = MathUtils.sin(ang);
        float aoeMult = player.getSkillAoEMultiplier(SkillType.CHAOS_BOLT);
        float spd = (def != null && def.getProjectileSpeed() > 0f) ? def.getProjectileSpeed() : 450f;
        float life = (def != null && def.getBaseDuration() > 0.2f) ? def.getBaseDuration() : 1.60f;
        float rad = (def != null && def.getBaseRadius() > 0f) ? def.getBaseRadius() : 22f;
        int projCount = Math.max(1, player.getProjectileCount(SkillType.CHAOS_BOLT));
        float spread = 0.14f;
        for (int i = 0; i < projCount; i++) {
            float a = ang + (i - (projCount - 1) * 0.5f) * spread;
            float pnx = MathUtils.cos(a), pny = MathUtils.sin(a);
            spawnPlayerProjectile(SkillType.CHAOS_BOLT, models.getChaosOrbModel(),
                    player.getX() + pnx * 28f, player.getY() + pny * 28f,
                    pnx * spd, pny * spd, rad * aoeMult, life, aoeMult, true, 0);
        }
        game.getAssets().getSounds().play(game.getAssets().getSounds().getSpitterShoot(), 0.52f);
        triggerImpactFlash(player.getX() + nx * 28f, player.getY() + ny * 28f, 0.68f, 0.22f, 0.96f, 95f, 0.14f);
    }

    private void executeGroundSlamImpact() {
        float aoeMult = player.getSkillAoEMultiplier(SkillType.GROUND_SLAM);
        float coneRange = 205f * aoeMult;
        float halfCone = 38f * MathUtils.degreesToRadians;
        float aimAngle = MathUtils.atan2(player.getFacingY(), player.getFacingX());
        float nx = MathUtils.cos(aimAngle);
        float ny = MathUtils.sin(aimAngle);

        game.getAssets().getSounds().play(game.getAssets().getSounds().getLeapSlam(), 0.72f);
        addScreenShake(0.45f);

        // Two staggered seismic ground craters erupting along the forward slam cone!
        float c1x = player.getX() + nx * (coneRange * 0.42f);
        float c1y = player.getY() + ny * (coneRange * 0.42f);
        float c2x = player.getX() + nx * (coneRange * 0.82f);
        float c2y = player.getY() + ny * (coneRange * 0.82f);
        spawnGroundDecal(models.getCraterModel(), c1x, c1y, 1.55f * aoeMult, 3.6f);
        spawnGroundDecal(models.getCraterModel(), c2x, c2y, 2.05f * aoeMult, 3.8f);
        spawnVfxRing(c1x, c1y, 2.1f * aoeMult, 0.30f, false);
        spawnVfxRing(c2x, c2y, 2.8f * aoeMult, 0.36f, true);
        spawnParticleBurst(models.getDebrisRockModel(), c1x, c1y, 0.25f, nx, ny, 14, 5.8f, 6.4f, 0.78f, 1.15f, true);
        spawnParticleBurst(models.getCritSparkModel(), c2x, c2y, 0.45f, nx, ny, 10, 6.2f, 4.2f, 0.34f, 1.0f, false);
        triggerImpactFlash(c1x, c1y, 1.0f, 0.48f, 0.14f, 130f, 0.20f);

        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;
            float dx = e.getX() - player.getX();
            float dy = e.getY() - player.getY();
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d <= coneRange + e.getRadius()) {
                float diff = Math.abs(normalizeAngle(MathUtils.atan2(dy, dx) - aimAngle));
                if (diff <= halfCone || d < e.getRadius() + 45f) {
                    DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, SkillType.GROUND_SLAM);
                    applyDamageToEnemy(e, dmg, 185f, SkillType.GROUND_SLAM);
                    e.setStunTimer(Math.max(e.getStunTimer(), e.isBoss() ? 0.18f : 0.50f));
                }
            }
        }
    }

    private void launchFirebolt(float aimX, float aimY) {
        float ang = MathUtils.atan2(aimY - player.getY(), aimX - player.getX());
        float nx = MathUtils.cos(ang), ny = MathUtils.sin(ang);
        float aoeMult = player.getSkillAoEMultiplier(SkillType.FIREBOLT);
        spawnPlayerProjectile(SkillType.FIREBOLT, models.getFireOrbModel(),
                player.getX() + nx * 28f, player.getY() + ny * 28f,
                nx * 470f, ny * 470f, 18f, 1.45f, aoeMult, false, 0);
        game.getAssets().getSounds().play(game.getAssets().getSounds().getSwing(), 0.55f);
        triggerImpactFlash(player.getX() + nx * 28f, player.getY() + ny * 28f, 1.0f, 0.44f, 0.08f, 80f, 0.12f);
    }

    private void launchFrostbolt(float aimX, float aimY) {
        float ang = MathUtils.atan2(aimY - player.getY(), aimX - player.getX());
        float nx = MathUtils.cos(ang), ny = MathUtils.sin(ang);
        float aoeMult = player.getSkillAoEMultiplier(SkillType.FROSTBOLT);
        spawnPlayerProjectile(SkillType.FROSTBOLT, models.getFrostOrbModel(),
                player.getX() + nx * 28f, player.getY() + ny * 28f,
                nx * 420f, ny * 420f, 20f * aoeMult, 1.65f, aoeMult, true, 0);
        game.getAssets().getSounds().play(game.getAssets().getSounds().getSpitterShoot(), 0.45f);
        spawnParticleBurst(models.getFrostShardModel(), player.getX() + nx * 28f, player.getY() + ny * 28f, 1.05f,
                nx, ny, 6, 4.2f, 2.0f, 0.30f, 0.85f, false);
        triggerImpactFlash(player.getX() + nx * 28f, player.getY() + ny * 28f, 0.28f, 0.78f, 1.0f, 76f, 0.13f);
    }

    private void launchSparks(float aimX, float aimY) {
        float baseAng = MathUtils.atan2(aimY - player.getY(), aimX - player.getX());
        float aoeMult = player.getSkillAoEMultiplier(SkillType.SPARKS);
        int count = aoeMult > 1.15f ? 7 : 5;
        float spread = 0.20f;
        for (int i = 0; i < count; i++) {
            float offset = (i - (count - 1) * 0.5f) * spread + MathUtils.random(-0.07f, 0.07f);
            float ang = baseAng + offset;
            float spd = MathUtils.random(390f, 480f);
            spawnPlayerProjectile(SkillType.SPARKS, models.getLightningOrbModel(),
                    player.getX() + MathUtils.cos(ang) * 24f, player.getY() + MathUtils.sin(ang) * 24f,
                    MathUtils.cos(ang) * spd, MathUtils.sin(ang) * spd, 15f, 1.30f, aoeMult, false, 1);
        }
        game.getAssets().getSounds().play(game.getAssets().getSounds().getCritHit(), 0.45f);
        spawnVfxRingBlue(player.getX(), player.getY(), 1.85f, 0.24f);
        triggerImpactFlash(player.getX(), player.getY(), 0.42f, 0.72f, 1.0f, 95f, 0.14f);
    }

    private void executeChainLightning(float aimX, float aimY, Enemy preferred) {
        float aoeMult = player.getSkillAoEMultiplier(SkillType.CHAIN_LIGHTNING);
        int maxTargets = aoeMult > 1.15f ? 6 : 4;
        float castRange = 360f * aoeMult;
        float chainJumpRange = 235f * aoeMult;

        // Pick first target: hovered enemy if in range, otherwise closest living enemy near cursor!
        Enemy first = null;
        if (preferred != null && preferred.isAlive()
                && dist(player.getX(), player.getY(), preferred.getX(), preferred.getY()) <= castRange + preferred.getRadius()) {
            first = preferred;
        } else {
            float bestD = Float.MAX_VALUE;
            for (Enemy e : enemies) {
                if (!e.isAlive()) continue;
                float dPlayer = dist(player.getX(), player.getY(), e.getX(), e.getY());
                float dCursor = dist(aimX, aimY, e.getX(), e.getY());
                if (dPlayer <= castRange + e.getRadius() && dCursor < bestD) {
                    bestD = dCursor;
                    first = e;
                }
            }
        }

        game.getAssets().getSounds().play(game.getAssets().getSounds().getCritHit(), 0.62f);

        if (first == null) {
            // Even on empty ground, fire a crackling blue bolt toward cursor so casting always feels awesome!
            float ang = MathUtils.atan2(aimY - player.getY(), aimX - player.getX());
            float tx = player.getX() + MathUtils.cos(ang) * 190f;
            float ty = player.getY() + MathUtils.sin(ang) * 190f;
            spawnLightningBeam(player.getX(), player.getY(), tx, ty, 0.22f);
            spawnVfxRingBlue(tx, ty, 1.3f, 0.22f);
            triggerImpactFlash(tx, ty, 0.45f, 0.78f, 1.0f, 95f, 0.15f);
            return;
        }

        Set<Enemy> chained = new HashSet<>();
        float prevX = player.getX();
        float prevY = player.getY();
        Enemy cur = first;
        int hops = 0;

        while (cur != null && hops < maxTargets) {
            chained.add(cur);
            hops++;
            spawnLightningBeam(prevX, prevY, cur.getX(), cur.getY(), 0.26f);
            spawnVfxRingBlue(cur.getX(), cur.getY(), cur.isBoss() ? 2.4f : 1.35f, 0.26f);
            spawnParticleBurst(models.getLightningShardModel(), cur.getX(), cur.getY(), 1.25f,
                    0f, 0f, 8, 5.8f, 3.8f, 0.30f, 1.05f, false);

            DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, SkillType.CHAIN_LIGHTNING);
            applyDamageToEnemy(cur, dmg, 45f, SkillType.CHAIN_LIGHTNING);

            prevX = cur.getX();
            prevY = cur.getY();

            // Find closest unchained neighbor within jump range!
            Enemy next = null;
            float bestJump = Float.MAX_VALUE;
            for (Enemy cand : enemies) {
                if (!cand.isAlive() || chained.contains(cand)) continue;
                float jd = dist(prevX, prevY, cand.getX(), cand.getY());
                if (jd <= chainJumpRange + cand.getRadius() && jd < bestJump) {
                    bestJump = jd;
                    next = cand;
                }
            }
            cur = next;
        }

        addScreenShake(0.28f);
        triggerImpactFlash(prevX, prevY, 0.52f, 0.82f, 1.0f, 135f, 0.18f);
    }

    private void spawnPlayerProjectile(SkillType skill, com.badlogic.gdx.graphics.g3d.Model model,
                                       float x, float y, float vx, float vy, float radius, float life,
                                       float aoeMult, boolean piercing, int bounces) {
        PlayerProjectile pp = new PlayerProjectile();
        pp.skill = skill;
        pp.scene = new Scene(model);
        pp.x = x;
        pp.y = y;
        pp.vx = vx;
        pp.vy = vy;
        pp.radius = radius;
        pp.life = life;
        pp.aoeMult = aoeMult;
        pp.piercing = piercing;
        pp.bouncesRemaining = bounces;
        sceneManager.addScene(pp.scene);
        playerProjectiles.add(pp);
    }

    private void updatePlayerProjectiles(float dt) {
        Iterator<PlayerProjectile> it = playerProjectiles.iterator();
        while (it.hasNext()) {
            PlayerProjectile pp = it.next();
            pp.life -= dt;
            if (pp.life <= 0f) {
                if (pp.skill == SkillType.FIREBOLT) {
                    detonateFirebolt(pp);
                }
                sceneManager.removeScene(pp.scene);
                it.remove();
                continue;
            }

            float nextX = pp.x + pp.vx * dt;
            float nextY = pp.y + pp.vy * dt;
            float clampedX = map.clampX(nextX, 12f);
            float clampedY = map.clampY(clampedX, nextY, 12f);
            boolean hitBoundary = (Math.abs(clampedX - nextX) > 0.5f || Math.abs(clampedY - nextY) > 0.5f);
            if (hitBoundary && pp.bouncesRemaining > 0) {
                if (Math.abs(clampedX - nextX) > 0.5f) pp.vx = -pp.vx;
                if (Math.abs(clampedY - nextY) > 0.5f) pp.vy = -pp.vy;
                pp.bouncesRemaining--;
            } else if (hitBoundary) {
                if (pp.skill == SkillType.FIREBOLT) detonateFirebolt(pp);
                sceneManager.removeScene(pp.scene);
                it.remove();
                continue;
            }
            pp.x = clampedX;
            pp.y = clampedY;

            float yaw = MathUtils.atan2(pp.vx, -pp.vy) * MathUtils.radiansToDegrees;
            pp.scene.modelInstance.transform.idt()
                    .translate(pp.x * S, 1.12f, -pp.y * S)
                    .rotate(Vector3.Y, yaw);

            // Elemental trail particles in flight!
            if (activeParticles.size() < 95 && MathUtils.randomBoolean(0.35f)) {
                com.badlogic.gdx.graphics.g3d.Model trailM = switch (pp.skill) {
                    case FIREBOLT -> models.getCritSparkModel();
                    case FROSTBOLT -> models.getFrostShardModel();
                    default -> models.getLightningShardModel();
                };
                spawnParticleBurst(trailM, pp.x, pp.y, 1.10f, 0f, 0f, 1, 0.8f, 0.5f, 0.22f, 0.55f, false);
            }

            // Check enemy collisions
            boolean consumed = false;
            for (Enemy e : enemies) {
                if (!e.isAlive() || pp.alreadyHit.contains(e)) continue;
                if (dist(pp.x, pp.y, e.getX(), e.getY()) <= pp.radius + e.getRadius()) {
                    pp.alreadyHit.add(e);
                    if (pp.skill == SkillType.FIREBOLT) {
                        detonateFirebolt(pp);
                        consumed = true;
                        break;
                    } else if (pp.skill == SkillType.FROSTBOLT) {
                        DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, SkillType.FROSTBOLT);
                        applyDamageToEnemy(e, dmg, 55f, SkillType.FROSTBOLT);
                        // Apply 3.0s Chill (45% move slow!) + crystalline frost shatter burst!
                        e.setChillTimer(Math.max(e.getChillTimer(), 3.0f));
                        spawnParticleBurst(models.getFrostShardModel(), e.getX(), e.getY(), 1.15f,
                                0f, 0f, 9, 4.8f, 3.6f, 0.44f, 1.0f, true);
                        spawnVfxRingBlue(e.getX(), e.getY(), 1.25f, 0.22f);
                        triggerImpactFlash(e.getX(), e.getY(), 0.28f, 0.78f, 1.0f, 75f, 0.12f);
                    } else if (pp.skill == SkillType.CHAOS_BOLT) {
                        DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, SkillType.CHAOS_BOLT);
                        applyDamageToEnemy(e, dmg, 50f, SkillType.CHAOS_BOLT);
                        spawnParticleBurst(models.getVenomDropModel(), e.getX(), e.getY(), 1.15f,
                                0f, 0f, 10, 5.2f, 3.4f, 0.42f, 0.95f, false);
                        spawnVfxRingModel(models.getRingVioletModel(), e.getX(), e.getY(), 1.55f, 0.26f);
                        triggerImpactFlash(e.getX(), e.getY(), 0.78f, 0.24f, 1.0f, 95f, 0.14f);
                    } else {
                        // SPARKS
                        DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, SkillType.SPARKS);
                        applyDamageToEnemy(e, dmg, 35f, SkillType.SPARKS);
                        spawnParticleBurst(models.getLightningShardModel(), e.getX(), e.getY(), 1.15f,
                                0f, 0f, 7, 5.2f, 3.2f, 0.28f, 0.90f, false);
                        triggerImpactFlash(e.getX(), e.getY(), 0.45f, 0.78f, 1.0f, 72f, 0.11f);
                        consumed = true;
                        break;
                    }
                }
            }

            if (consumed) {
                sceneManager.removeScene(pp.scene);
                it.remove();
            }
        }
    }

    private void detonateFirebolt(PlayerProjectile pp) {
        float splashRadius = 102f * pp.aoeMult;
        float radM = splashRadius * S;
        game.getAssets().getSounds().play(game.getAssets().getSounds().getHillockSlam(), 0.42f);
        addScreenShake(0.28f);
        spawnVfxRing(pp.x, pp.y, radM * 1.15f, 0.30f, false);
        spawnVfxRing(pp.x, pp.y, radM * 0.65f, 0.22f, true);
        spawnGroundDecal(models.getCraterModel(), pp.x, pp.y, radM * 0.75f, 2.8f);
        spawnParticleBurst(models.getCritSparkModel(), pp.x, pp.y, 0.85f,
                0f, 0f, 14, 6.4f, 4.8f, 0.40f, 1.10f, false);
        triggerImpactFlash(pp.x, pp.y, 1.0f, 0.42f, 0.08f, 130f, 0.18f);

        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;
            if (dist(pp.x, pp.y, e.getX(), e.getY()) <= splashRadius + e.getRadius()) {
                DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, SkillType.FIREBOLT);
                applyDamageToEnemy(e, dmg, 95f, SkillType.FIREBOLT);
            }
        }
    }

    private void tryUseLeapSlam(float aimX, float aimY) {
        if (!player.canUseSkill(SkillType.LEAP_SLAM)) return;
        var cfg = balance.getSkills().getLeapSlam();
        float dx = aimX - player.getX();
        float dy = aimY - player.getY();
        float d = (float) Math.sqrt(dx * dx + dy * dy);
        float tx = aimX;
        float ty = aimY;
        if (d > cfg.getMaxRange() && d > 0.01f) {
            tx = player.getX() + (dx / d) * cfg.getMaxRange();
            ty = player.getY() + (dy / d) * cfg.getMaxRange();
        }
        tx = map.clampX(tx, player.getRadius());
        ty = map.clampY(tx, ty, player.getRadius());

        player.startCooldown(SkillType.LEAP_SLAM);
        player.setHasMoveTarget(false);
        attackTarget = null;
        faceToward(tx, ty);

        player.setLeaping(true);
        player.setLeapStartX(player.getX());
        player.setLeapStartY(player.getY());
        player.setLeapTargetX(tx);
        player.setLeapTargetY(ty);
        player.setLeapElapsed(0f);
        player.setLeapDuration(cfg.getFlightDuration());
        playerActor.triggerSkillAnimation(SkillType.LEAP_SLAM, player.getTotalAttackSpeedMultiplier());

        game.getAssets().getSounds().play(game.getAssets().getSounds().getLeapLaunch(), 0.55f);
    }

    private void executeLeapSlamImpact() {
        var cfg = balance.getSkills().getLeapSlam();
        game.getAssets().getSounds().play(game.getAssets().getSounds().getLeapSlam(), 0.80f);
        addScreenShake(0.58f);

        float aoeMult = player.getSkillAoEMultiplier(SkillType.LEAP_SLAM);
        float effectiveRadius = cfg.getImpactRadius() * aoeMult;
        float radM = effectiveRadius * S;
        // Double shockwave + cracked ground fissure crater + erupting slate/sand debris + blazing flash!
        spawnVfxRing(player.getX(), player.getY(), radM * 1.18f, 0.38f, false);
        spawnVfxRing(player.getX(), player.getY(), radM * 0.72f, 0.26f, true);
        spawnGroundDecal(models.getCraterModel(), player.getX(), player.getY(), radM * 0.88f, 4.0f);
        spawnParticleBurst(models.getDebrisRockModel(), player.getX(), player.getY(), 0.25f,
                0f, 0f, 15, 5.4f, 6.8f, 0.78f, 1.05f, true);
        spawnParticleBurst(models.getCritSparkModel(), player.getX(), player.getY(), 0.45f,
                0f, 0f, 10, 6.5f, 4.5f, 0.32f, 1.0f, false);
        triggerImpactFlash(player.getX(), player.getY(), 1.0f, 0.56f, 0.16f, 145f, 0.22f);

        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;
            if (dist(player.getX(), player.getY(), e.getX(), e.getY()) <= effectiveRadius + e.getRadius()) {
                DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, SkillType.LEAP_SLAM);
                applyDamageToEnemy(e, dmg, cfg.getKnockback(), SkillType.LEAP_SLAM);
                e.setStunTimer(Math.max(e.getStunTimer(), e.isBoss() ? 0.22f : 0.65f));
            }
        }
    }

    private void applyDamageToEnemy(Enemy enemy, DamageResult dmg, float knockback, SkillType skill) {
        float dx = enemy.getX() - player.getX();
        float dy = enemy.getY() - player.getY();
        float d = Math.max(1f, (float) Math.sqrt(dx * dx + dy * dy));
        float dirX = dx / d;
        float dirY = dy / d;
        enemy.applyDamage(dmg.amount(), dirX * knockback, dirY * knockback);
        player.applyLifeLeech(dmg.amount(), skill);
        totalDamageDealt += Math.round(dmg.amount());

        boolean isScarab = enemy.getType() == EnemyType.SAND_SPITTER;
        float hitY = enemy.isBoss() ? 1.85f : (isScarab ? 0.65f : 1.18f);

        // Directional 3D ballistic gore (dark crimson blood on zombies/boss, toxic green ichor on Scarab!)
        spawnParticleBurst(isScarab ? models.getVenomDropModel() : models.getBloodDropModel(),
                enemy.getX(), enemy.getY(), hitY, dirX, dirY,
                dmg.critical() ? 12 : 7, dmg.critical() ? 5.2f : 3.8f, 3.6f, 0.58f,
                enemy.isBoss() ? 1.35f : 1.0f, true);

        float textH = enemy.isBoss() ? 3.8f : 2.3f;
        if (dmg.critical()) {
            game.getAssets().getSounds().play(game.getAssets().getSounds().getCritHit(), 0.65f);
            spawnFloatingText3D(enemy.getX(), enemy.getY(), textH, Math.round(dmg.amount()) + "!", new Color(1f, 0.90f, 0.24f, 1f), 1.35f);
            // Blazing golden critical spark explosion + dramatic dynamic light flash!
            spawnParticleBurst(models.getCritSparkModel(), enemy.getX(), enemy.getY(), hitY,
                    dirX, dirY, 13, 7.2f, 4.4f, 0.34f, 1.15f, false);
            spawnVfxRing(enemy.getX(), enemy.getY(), enemy.isBoss() ? 2.4f : 1.25f, 0.24f, true);
            triggerImpactFlash(enemy.getX(), enemy.getY(), 1.0f, 0.88f, 0.32f, 120f, 0.16f);
            addScreenShake(0.32f);
            hitStopTimer = 0.032f;
        } else {
            game.getAssets().getSounds().play(game.getAssets().getSounds().getHitMeaty(), 0.55f);
            Color dmgCol = dmg.hasElementalDamage() ? new Color(1f, 0.72f, 0.38f, 1f) : Color.WHITE;
            spawnFloatingText3D(enemy.getX(), enemy.getY(), textH, String.valueOf(Math.round(dmg.amount())), dmgCol, 1.0f);
            spawnParticleBurst(models.getCritSparkModel(), enemy.getX(), enemy.getY(), hitY,
                    dirX, dirY, dmg.hasElementalDamage() ? 7 : 4, 4.8f, 3.0f, 0.24f, dmg.hasElementalDamage() ? 0.92f : 0.72f, false);
            triggerImpactFlash(enemy.getX(), enemy.getY(),
                    dmg.hasElementalDamage() ? 1.0f : (isScarab ? 0.40f : 1.0f),
                    dmg.hasElementalDamage() ? 0.46f : (isScarab ? 1.0f : 0.42f),
                    dmg.hasElementalDamage() ? 0.10f : (isScarab ? 0.20f : 0.16f),
                    dmg.hasElementalDamage() ? 78f : 58f, 0.11f);
            addScreenShake(0.14f);
        }

        if (enemy.isBoss()) player.addFlaskCharges(balance.getFlasks().getChargesOnBossHit());

        if (enemy.isBoss() && enemy.isAlive() && enemy.getBossPhase() == 1
                && enemy.getLifeRatio() <= balance.getEnemies().getHillock().getPhase2Threshold()) {
            triggerHillockPhase2(enemy);
        }
        if (!enemy.isAlive()) onEnemyKilled(enemy);
    }

    private void triggerHillockPhase2(Enemy boss) {
        var cfg = balance.getEnemies().getHillock();
        boss.setBossPhase(2);
        boss.setWindingUpSlam(false);
        bossLeapHeight = 0f;
        boss.setPhaseTransitionTimer(1.15f);
        boss.setMoveSpeed(cfg.getPhase2MoveSpeed());
        float heal = boss.getMaxLife() * cfg.getPhase2HealFraction();
        boss.setLife(Math.min(boss.getMaxLife(), boss.getLife() + heal));

        hitStopTimer = 0.065f;
        addScreenShake(0.65f);
        game.getAssets().getSounds().play(game.getAssets().getSounds().getHillockRoar(), 0.85f);
        spawnVfxRing(boss.getX(), boss.getY(), 5.0f, 0.55f, false);
        spawnParticleBurst(models.getCritSparkModel(), boss.getX(), boss.getY(), 2.0f,
                0f, 0f, 18, 7.5f, 6.0f, 0.52f, 1.35f, false);
        triggerImpactFlash(boss.getX(), boss.getY(), 1f, 0.16f, 0.06f, 170f, 0.35f);
        spawnFloatingText3D(boss.getX(), boss.getY(), 4.2f, "+" + Math.round(heal) + " RAGE!", new Color(1f, 0.32f, 0.20f, 1f), 1.4f);
        showBanner("HILLOCK ENRAGES — PHASE II UNDYING FURY!", 3.8f);
    }

    private void onEnemyKilled(Enemy enemy) {
        kills++;
        player.addFlaskCharges(balance.getFlasks().getChargesOnNormalKill());
        int goldDrop = enemy.isBoss() ? 120
                : (enemy.getRarity() == MonsterRarity.RARE ? 36
                : (enemy.getRarity() == MonsterRarity.MAGIC ? 22 : MathUtils.random(8, 16)));
        player.addGold(goldDrop);
        spawnFloatingText3D(enemy.getX(), enemy.getY(), 2.3f, "+" + goldDrop + " Ouro", new Color(1.0f, 0.88f, 0.34f, 1f), 0.92f);
        EntityActor3D actor = enemyActors.get(enemy);
        if (actor != null) {
            if (actor.hasDeathAnimation()) {
                actor.triggerDeathAnimation();
                // Regular mobs (Zombies & Scarabs!) linger for 6.5s playing full Death, then sink into the sand!
                if (!enemy.isBoss()) {
                    corpseDecayTimers.put(enemy, 6.5f);
                }
            } else {
                enemyActors.remove(enemy);
                sceneManager.removeScene(actor.getScene());
            }
        }
        Scene auraRing = eliteAuraRings.remove(enemy);
        if (auraRing != null) {
            sceneManager.removeScene(auraRing);
        }
        if (enemy.isBoss()) {
            bossLeapHeight = 0f;
        }
        boolean isScarab = enemy.getType() == EnemyType.SAND_SPITTER;
        spawnVfxRing(enemy.getX(), enemy.getY(), enemy.isBoss() ? 5.2f : 1.55f, 0.42f, false);
        if (isScarab) {
            // Toxic Scarab ichor burst + glowing acid pool beneath its flipped armored shell!
            spawnGroundDecal(models.getAcidPuddleModel(), enemy.getX(), enemy.getY(), 1.35f, 4.8f);
            spawnParticleBurst(models.getVenomDropModel(), enemy.getX(), enemy.getY(), 0.75f,
                    0f, 0f, 16, 4.8f, 4.6f, 0.72f, 1.25f, true);
            triggerImpactFlash(enemy.getX(), enemy.getY(), 0.30f, 1.0f, 0.18f, 75f, 0.22f);
        } else {
            spawnParticleBurst(models.getBloodDropModel(), enemy.getX(), enemy.getY(),
                    enemy.isBoss() ? 2.1f : 1.1f, 0f, 0f,
                    enemy.isBoss() ? 24 : 14, enemy.isBoss() ? 6.5f : 4.2f, 4.8f, 0.78f,
                    enemy.isBoss() ? 1.6f : 1.15f, true);
            if (enemy.isBoss()) {
                spawnGroundDecal(models.getCraterModel(), enemy.getX(), enemy.getY(), 3.2f, 6.5f);
                triggerImpactFlash(enemy.getX(), enemy.getY(), 1.0f, 0.28f, 0.10f, 180f, 0.35f);
            }
        }

        if (player.gainXp(enemy.getXpReward())) {
            game.getAssets().getSounds().play(game.getAssets().getSounds().getLevelUp(), 0.72f);
            spawnVfxRing(player.getX(), player.getY(), 3.6f, 0.55f, true);
            spawnParticleBurst(models.getCritSparkModel(), player.getX(), player.getY(), 0.6f,
                    0f, 0f, 18, 3.8f, 7.2f, 0.75f, 1.1f, false);
            triggerImpactFlash(player.getX(), player.getY(), 1.0f, 0.86f, 0.30f, 130f, 0.30f);
            spawnFloatingText3D(player.getX(), player.getY(), 2.8f, "LEVEL " + player.getLevel() + "!", new Color(1f, 0.90f, 0.35f, 1f), 1.45f);
            game.saveActiveCharacter(player, areaService.getCurrentAreaId());
        }

        if (enemy.isGuaranteedCleaveGem()) {
            spawnGroundLoot(game.getLootService().createEssenceStone("volcanic_ember"), enemy.getX(), enemy.getY(), true);
            showBanner("ESSENCE STONE DROPPED! OPEN [I] TO TRIGGER RESONANCES & [K] FOR SKILL CODEX", 4.5f);
        } else if (enemy.isBoss()) {
            hitStopTimer = 0.09f;
            addScreenShake(0.75f);
            gateUnlocked = true;
            AreaDefinition curArea = areaService.getCurrentArea();
            String unlockedMsg = "";
            if (curArea != null && curArea.getNextAreaId() != null && !curArea.getNextAreaId().isBlank()) {
                game.getActiveUnlockedAreas().add(curArea.getNextAreaId());
                AreaDefinition nextArea = progressionService.getArea(curArea.getNextAreaId());
                if (nextArea != null) {
                    unlockedMsg = "  —  UNLOCKED [M]: " + nextArea.getName().toUpperCase();
                }
            }
            game.saveActiveCharacter(player, areaService.getCurrentAreaId());
            game.getAssets().getSounds().play(game.getAssets().getSounds().getGateOpen(), 0.80f);
            for (Item it : game.getLootService().rollHillockLootExplosion()) {
                spawnGroundLoot(it, enemy.getX(), enemy.getY(), true);
            }
            showBanner("BOSS SLAIN!" + unlockedMsg + "  |  IRON GATE OPEN", 5.5f);
        } else {
            AreaDefinition curArea = areaService.getCurrentArea();
            boolean isElite = enemy.getRarity() == MonsterRarity.MAGIC || enemy.getRarity() == MonsterRarity.RARE;
            List<Item> mobDrops = isElite
                    ? game.getLootService().rollScaledMonsterLoot(curArea, enemy.getRarity(), 1, enemy.getType() == EnemyType.SAND_SPITTER)
                    : game.getLootService().rollNormalMobLoot(enemy.getType() == EnemyType.SAND_SPITTER);
            for (Item it : mobDrops) {
                spawnGroundLoot(it, enemy.getX(), enemy.getY(), enemy.getRarity() == MonsterRarity.RARE);
            }
        }
    }

    private void openShipwreckChest(MapProp chest) {
        chest.setOpened(true);
        player.grantBonusPassivePoint();
        game.getAssets().getSounds().play(game.getAssets().getSounds().getLootRare(), 0.70f);
        spawnVfxRing(chest.getX(), chest.getY(), 2.8f, 0.45f, true);
        spawnParticleBurst(models.getCritSparkModel(), chest.getX(), chest.getY(), 0.8f,
                0f, 0f, 14, 3.6f, 6.2f, 0.65f, 1.0f, false);
        triggerImpactFlash(chest.getX(), chest.getY(), 1.0f, 0.84f, 0.32f, 110f, 0.25f);
        spawnFloatingText3D(player.getX(), player.getY(), 3.0f, "+1 PASSIVE POINT!", new Color(0.35f, 0.96f, 0.85f, 1f), 1.25f);
        for (Item item : game.getLootService().rollShipwreckCacheLoot()) {
            spawnGroundLoot(item, chest.getX(), chest.getY(), true);
        }
        showBanner("SHIPWRECK CACHE!  +1 PASSIVE POINT [P]  &  ESSENCE STONES [I]", 4.5f);
    }

    private void spawnGroundLoot(Item item, float x, float y, boolean highValue) {
        float ang = MathUtils.random(0f, MathUtils.PI2);
        float spd = MathUtils.random(55f, 135f);
        GroundLoot gl = new GroundLoot(item, x, y, MathUtils.cos(ang) * spd, MathUtils.sin(ang) * spd * 0.65f);
        groundLoots.add(gl);

        boolean beam = highValue
                || item.getRarity() == ItemRarity.RARE
                || item.getRarity() == ItemRarity.UNIQUE
                || item.getRarity() == ItemRarity.SKILL_GEM;

        Scene gemSc = new Scene(models.getGemModel());
        lootGemScenes.put(gl, gemSc);
        sceneManager.addScene(gemSc);

        if (beam) {
            Scene beamSc = new Scene(models.getBeamModel());
            lootBeamScenes.put(gl, beamSc);
            sceneManager.addScene(beamSc);
        }

        game.getAssets().getSounds().play(
                beam ? game.getAssets().getSounds().getLootRare() : game.getAssets().getSounds().getLootDrop(),
                beam ? 0.58f : 0.40f);
    }

    private void pickupGroundLoot(GroundLoot gl) {
        gl.setPickedUp(true);
        Scene gs = lootGemScenes.remove(gl);
        if (gs != null) sceneManager.removeScene(gs);
        Scene bs = lootBeamScenes.remove(gl);
        if (bs != null) sceneManager.removeScene(bs);

        String msg = player.pickupItem(gl.getItem());
        boolean isGem = gl.getItem().getRarity() == ItemRarity.SKILL_GEM;
        game.getAssets().getSounds().play(
                isGem ? game.getAssets().getSounds().getGemSocket() : game.getAssets().getSounds().getLootPickup(),
                0.65f);
        spawnFloatingText3D(player.getX(), player.getY(), 2.6f, msg, gl.getItem().getRarity().getTextColor(), 1.05f);
        if (isGem) {
            spawnVfxRing(player.getX(), player.getY(), 2.6f, 0.42f, true);
            showBanner(msg, 3.6f);
        }
    }

    private void updateEnemies(float dt) {
        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;
            if (e.getHitFlashTimer() > 0f) e.setHitFlashTimer(Math.max(0f, e.getHitFlashTimer() - dt));
            if (e.getAttackTimer() > 0f) e.setAttackTimer(Math.max(0f, e.getAttackTimer() - dt));
            if (e.getAttackAnimTimer() > 0f) e.setAttackAnimTimer(Math.max(0f, e.getAttackAnimTimer() - dt));
            if (e.getStunTimer() > 0f) e.setStunTimer(Math.max(0f, e.getStunTimer() - dt));
            if (e.getChillTimer() > 0f) e.setChillTimer(Math.max(0f, e.getChillTimer() - dt));
            // Process PoE Bleed & Poison DoT ticks!
            boolean hasDot = e.getBleedTimer() > 0f || e.getPoisonTimer() > 0f;
            if (e.getBleedTimer() > 0f) {
                e.setBleedTimer(Math.max(0f, e.getBleedTimer() - dt));
                if (e.getBleedTimer() <= 0f) e.setBleedDps(0f);
            }
            if (e.getPoisonTimer() > 0f) {
                e.setPoisonTimer(Math.max(0f, e.getPoisonTimer() - dt));
                if (e.getPoisonTimer() <= 0f) {
                    e.setPoisonDps(0f);
                    e.setPoisonStacks(0);
                }
            }
            if (hasDot) {
                e.setDotTickAccum(e.getDotTickAccum() + dt);
                if (e.getDotTickAccum() >= 0.50f) {
                    e.setDotTickAccum(0f);
                    if (e.getBleedDps() > 0f && e.isAlive()) {
                        float tick = Math.max(1f, Math.round(e.getBleedDps() * 0.5f));
                        applyDamageToEnemy(e, new DamageResult(tick, Math.round(tick), 0, false), 0f, SkillType.DOUBLE_STRIKE);
                        spawnParticleBurst(models.getBloodDropModel(), e.getX(), e.getY(), 1.1f, 0f, 0f, 3, 2.2f, 2.0f, 0.35f, 0.7f, true);
                    }
                    if (e.getPoisonDps() > 0f && e.isAlive()) {
                        float tick = Math.max(1f, Math.round(e.getPoisonDps() * 0.5f));
                        applyDamageToEnemy(e, new DamageResult(tick, 0, Math.round(tick), false), 0f, SkillType.POISON_STRIKE);
                        spawnParticleBurst(models.getVenomDropModel(), e.getX(), e.getY(), 1.1f, 0f, 0f, 3, 2.0f, 2.2f, 0.35f, 0.7f, false);
                    }
                    if (!e.isAlive()) continue;
                }
            }

            if (Math.abs(e.getKnockVx()) > 1f || Math.abs(e.getKnockVy()) > 1f) {
                e.setX(e.getX() + e.getKnockVx() * dt);
                e.setY(e.getY() + e.getKnockVy() * dt);
                e.setKnockVx(e.getKnockVx() * (float) Math.pow(0.015, dt));
                e.setKnockVy(e.getKnockVy() * (float) Math.pow(0.015, dt));
            }
            if (e.getPhaseTransitionTimer() > 0f) {
                e.setPhaseTransitionTimer(Math.max(0f, e.getPhaseTransitionTimer() - dt));
                continue;
            }

            float dx = player.getX() - e.getX();
            float dy = player.getY() - e.getY();
            float d = (float) Math.sqrt(dx * dx + dy * dy);

            if (!e.isAggroed() && d <= e.getAggroRange()) {
                e.setAggroed(true);
                if (e.isBoss()) {
                    game.getAssets().getSounds().play(game.getAssets().getSounds().getHillockRoar(), 0.72f);
                    showBanner("HILLOCK, THE BLACKSMITH BLOCKS THE GATE TO LIONEYE'S WATCH!", 3.8f);
                }
            }
            if (!e.isAggroed() || e.getStunTimer() > 0f) {
                resolveEnemyBounds(e);
                continue;
            }

            if (e.isBoss()) {
                updateHillockAI(e, dx, dy, d, dt);
                resolveEnemyBounds(e);
                continue;
            }

            if (e.getType() == EnemyType.SAND_SPITTER) {
                if (d > e.getAttackRange()) moveEnemyToward(e, dx, dy, d, dt);
                else if (d < 120f) moveEnemyToward(e, -dx, -dy, d, dt * 0.55f);
                if (d <= e.getAttackRange() + 35f && e.getAttackTimer() <= 0f) fireSpitterAcid(e, dx, dy, d);
            } else {
                if (d > e.getAttackRange()) moveEnemyToward(e, dx, dy, d, dt);
                else if (e.getAttackTimer() <= 0f) performEnemyMeleeHit(e, 1f);
            }
            resolveEnemyBounds(e);
        }

        // Pack separation
        for (int i = 0; i < enemies.size(); i++) {
            Enemy a = enemies.get(i);
            if (!a.isAlive()) continue;
            for (int j = i + 1; j < enemies.size(); j++) {
                Enemy b = enemies.get(j);
                if (!b.isAlive()) continue;
                float dx = b.getX() - a.getX();
                float dy = b.getY() - a.getY();
                float minD = a.getRadius() + b.getRadius() + 4f;
                float d2 = dx * dx + dy * dy;
                if (d2 < minD * minD && d2 > 0.01f) {
                    float d = (float) Math.sqrt(d2);
                    float push = (minD - d) * 0.45f;
                    if (!a.isBoss()) { a.setX(a.getX() - (dx / d) * push); a.setY(a.getY() - (dy / d) * push); }
                    if (!b.isBoss()) { b.setX(b.getX() + (dx / d) * push); b.setY(b.getY() + (dy / d) * push); }
                }
            }
        }
    }

    private void updateHillockAI(Enemy boss, float dx, float dy, float d, float dt) {
        var cfg = balance.getEnemies().getHillock();
        boss.setSlamCooldownTimer(Math.max(0f, boss.getSlamCooldownTimer() - dt));

        if (boss.isWindingUpSlam()) {
            boss.setSlamWindupTimer(boss.getSlamWindupTimer() - dt);
            float total = Math.max(0.01f, boss.getSlamWindupTotal());
            float progress = 1f - MathUtils.clamp(boss.getSlamWindupTimer() / total, 0f, 1f);

            // First 28% = readable telegraph crouch; remaining 72% = Leap Slam arc right onto the target ring!
            if (progress > 0.28f) {
                float leapT = MathUtils.clamp((progress - 0.28f) / 0.72f, 0f, 1f);
                boss.setX(MathUtils.lerp(bossSlamStartX, boss.getSlamTargetX(), leapT));
                boss.setY(MathUtils.lerp(bossSlamStartY, boss.getSlamTargetY(), leapT));
                bossLeapHeight = 4f * leapT * (1f - leapT) * 115f;
            } else {
                bossLeapHeight = 0f;
            }

            if (boss.getSlamWindupTimer() <= 0f) {
                boss.setWindingUpSlam(false);
                bossLeapHeight = 0f;
                boss.setAttackAnimTimer(0.35f);
                game.getAssets().getSounds().play(game.getAssets().getSounds().getHillockSlam(), 0.85f);
                addScreenShake(0.65f);

                float sx = boss.getSlamTargetX();
                float sy = boss.getSlamTargetY();
                float bossRadM = boss.getSlamRadius() * S;
                spawnVfxRing(sx, sy, bossRadM * 1.18f, 0.48f, false);
                spawnVfxRing(sx, sy, bossRadM * 0.72f, 0.32f, true);
                spawnGroundDecal(models.getCraterModel(), sx, sy, bossRadM * 0.92f, 4.8f);
                spawnParticleBurst(models.getDebrisRockModel(), sx, sy, 0.35f,
                        0f, 0f, 18, 6.2f, 7.8f, 0.88f, 1.35f, true);
                spawnParticleBurst(models.getCritSparkModel(), sx, sy, 0.55f,
                        0f, 0f, 14, 7.4f, 5.2f, 0.42f, 1.25f, false);
                triggerImpactFlash(sx, sy, 1.0f, 0.30f, 0.08f, 165f, 0.28f);

                if (dist(player.getX(), player.getY(), sx, sy) <= boss.getSlamRadius() + player.getRadius()
                        && !player.isLeaping() && !player.isDashing()) {
                    damagePlayer(boss.getMinDamage(), boss.getMaxDamage(), cfg.getSlamDamageMultiplier(), sx, sy, 220f);
                }

                if (boss.getBossPhase() == 2) {
                    float baseAng = MathUtils.atan2(player.getY() - sy, player.getX() - sx);
                    for (int i = -2; i <= 2; i++) {
                        float ang = baseAng + i * 0.26f;
                        spawnProjectile(sx, sy, MathUtils.cos(ang) * 285f, MathUtils.sin(ang) * 285f,
                                15f, boss.getMinDamage() * 0.85f, boss.getMaxDamage() * 0.85f, 1.6f, new Color(1f, 0.24f, 0.12f, 1f));
                    }
                }
            }
            return;
        }

        if (boss.getSlamCooldownTimer() <= 0f && d <= 280f) {
            boss.setWindingUpSlam(true);
            float windup = boss.getBossPhase() == 2 ? cfg.getSlamWindup() * 0.82f : cfg.getSlamWindup();
            boss.setSlamWindupTotal(windup);
            boss.setSlamWindupTimer(windup);
            bossSlamStartX = boss.getX();
            bossSlamStartY = boss.getY();
            bossLeapHeight = 0f;
            boss.setSlamTargetX(map.clampX(player.getX(), boss.getRadius()));
            boss.setSlamTargetY(map.clampY(player.getX(), player.getY(), boss.getRadius()));
            boss.setSlamCooldownTimer(boss.getBossPhase() == 2 ? cfg.getSlamCooldown() * 0.72f : cfg.getSlamCooldown());

            EntityActor3D bossActor = enemyActors.get(boss);
            if (bossActor != null) {
                bossActor.triggerBossSlam(windup);
            }
            return;
        }

        if (d > boss.getAttackRange()) moveEnemyToward(boss, dx, dy, d, dt);
        else if (boss.getAttackTimer() <= 0f) performEnemyMeleeHit(boss, boss.getBossPhase() == 2 ? 1.25f : 1.0f);
    }

    private void moveEnemyToward(Enemy e, float dx, float dy, float d, float dt) {
        if (d < 0.1f) return;
        float speedMult = e.getChillTimer() > 0f ? 0.55f : 1.0f; // Frostbolt Chill slows enemies by 45%!
        e.setX(e.getX() + (dx / d) * e.getMoveSpeed() * speedMult * dt);
        e.setY(e.getY() + (dy / d) * e.getMoveSpeed() * speedMult * dt);
        e.setWalkCycle(e.getWalkCycle() + dt * (e.isBoss() ? 7.5f : 9.5f) * speedMult);
    }

    private void performEnemyMeleeHit(Enemy e, float mult) {
        e.setAttackTimer(e.getAttackCooldown());
        e.setAttackAnimTimer(0.24f);
        EntityActor3D actor = enemyActors.get(e);
        if (actor != null) {
            if (e.isBoss()) {
                actor.triggerBossAttack();
            } else {
                actor.triggerMeleeEnemyAttack();
            }
        }
        if (!player.isLeaping()) {
            damagePlayer(e.getMinDamage(), e.getMaxDamage(), mult, e.getX(), e.getY(), e.isBoss() ? 140f : 65f);
        }
    }

    private void fireSpitterAcid(Enemy e, float dx, float dy, float d) {
        e.setAttackTimer(e.getAttackCooldown());
        e.setAttackAnimTimer(0.45f);
        EntityActor3D actor = enemyActors.get(e);
        if (actor != null) {
            actor.triggerRangedEnemyAttack();
        }
        float spd = balance.getEnemies().getSandSpitter().getProjectileSpeed();
        float nx = dx / Math.max(1f, d);
        float ny = dy / Math.max(1f, d);
        spawnProjectile(e.getX() + nx * 24f, e.getY() + ny * 18f, nx * spd, ny * spd,
                12f, e.getMinDamage(), e.getMaxDamage(), 1.85f, new Color(0.45f, 0.96f, 0.25f, 1f));
        spawnParticleBurst(models.getVenomDropModel(), e.getX() + nx * 24f, e.getY() + ny * 18f, 0.85f,
                nx, ny, 4, 3.2f, 1.8f, 0.32f, 0.65f, false);
        game.getAssets().getSounds().play(game.getAssets().getSounds().getSpitterShoot(), 0.42f);
    }

    private void spawnProjectile(float x, float y, float vx, float vy, float radius, float minDmg, float maxDmg, float life, Color color) {
        Projectile p = new Projectile(x, y, vx, vy, radius, minDmg, maxDmg, life, color);
        projectiles.add(p);
        boolean isFire = color.r > 0.8f && color.g < 0.5f;
        Scene sc = new Scene(isFire ? models.getFireOrbModel() : models.getOrbModel());
        projectileScenes.put(p, sc);
        sceneManager.addScene(sc);
    }

    private void damagePlayer(float minDmg, float maxDmg, float mult, float srcX, float srcY, float kb) {
        float finalDmg = game.getCombatService().calculateEnemyDamageToPlayer(minDmg, maxDmg, mult, player);
        player.takeDamage(finalDmg);
        game.getAssets().getSounds().play(game.getAssets().getSounds().getHitMeaty(), 0.55f);
        addScreenShake(0.28f);

        float dx = player.getX() - srcX;
        float dy = player.getY() - srcY;
        float d = Math.max(1f, (float) Math.sqrt(dx * dx + dy * dy));
        float dirX = dx / d;
        float dirY = dy / d;
        player.setKnockVx(player.getKnockVx() + dirX * kb);
        player.setKnockVy(player.getKnockVy() + dirY * kb);

        spawnParticleBurst(models.getBloodDropModel(), player.getX(), player.getY(), 1.25f,
                dirX, dirY, 7, 3.8f, 3.2f, 0.52f, 0.95f, true);
        triggerImpactFlash(player.getX(), player.getY(), 1.0f, 0.16f, 0.10f, 55f, 0.12f);

        spawnFloatingText3D(player.getX(), player.getY(), 2.6f, "-" + Math.round(finalDmg), new Color(1f, 0.26f, 0.24f, 1f), 1.1f);
        if (!player.isAlive() && !runRecorded) {
            runRecorded = true;
            game.getRunHistoryService().recordRun(RunRecord.of(false, runDuration, kills, player.getLevel(), totalDamageDealt));
        }
    }

    private void updateProjectiles(float dt) {
        projectileTrailTimer -= dt;
        boolean emitTrail = false;
        if (projectileTrailTimer <= 0f) {
            projectileTrailTimer = 0.048f;
            emitTrail = true;
        }
        Iterator<Projectile> it = projectiles.iterator();
        while (it.hasNext()) {
            Projectile p = it.next();
            boolean isFire = p.getColor().r > 0.8f && p.getColor().g < 0.5f;
            p.setLifeTimer(p.getLifeTimer() - dt);
            if (p.getLifeTimer() <= 0f || !p.isAlive()) {
                if (!isFire) {
                    spawnGroundDecal(models.getAcidPuddleModel(), p.getX(), p.getY(), 0.92f, 2.2f);
                    spawnParticleBurst(models.getVenomDropModel(), p.getX(), p.getY(), 0.45f, 0f, 0f, 5, 2.8f, 2.5f, 0.42f, 0.75f, true);
                }
                Scene sc = projectileScenes.remove(p);
                if (sc != null) sceneManager.removeScene(sc);
                it.remove();
                continue;
            }
            p.setX(p.getX() + p.getVx() * dt);
            p.setY(p.getY() + p.getVy() * dt);
            Scene sc = projectileScenes.get(p);
            if (sc != null) {
                sc.modelInstance.transform.idt().translate(p.getX() * S, 1.05f, -p.getY() * S).rotate(Vector3.Y, stateTime * 220f);
            }
            if (emitTrail && activeParticles.size() < 90) {
                spawnParticleBurst(isFire ? models.getCritSparkModel() : models.getVenomDropModel(),
                        p.getX(), p.getY(), 1.02f, 0f, 0f, 1, 0.7f, 0.5f, 0.24f, 0.52f, false);
            }
            if (!player.isLeaping() && !player.isDashing() && dist(p.getX(), p.getY(), player.getX(), player.getY()) <= p.getRadius() + player.getRadius()) {
                damagePlayer(p.getMinDamage(), p.getMaxDamage(), 1f, p.getX(), p.getY(), 55f);
                if (isFire) {
                    spawnParticleBurst(models.getCritSparkModel(), p.getX(), p.getY(), 1.05f, 0f, 0f, 9, 5.2f, 3.8f, 0.34f, 0.95f, false);
                    triggerImpactFlash(p.getX(), p.getY(), 1.0f, 0.38f, 0.08f, 75f, 0.14f);
                } else {
                    spawnGroundDecal(models.getAcidPuddleModel(), p.getX(), p.getY(), 1.05f, 2.6f);
                    spawnParticleBurst(models.getVenomDropModel(), p.getX(), p.getY(), 1.05f, 0f, 0f, 9, 4.2f, 3.4f, 0.50f, 0.90f, true);
                    triggerImpactFlash(p.getX(), p.getY(), 0.30f, 1.0f, 0.18f, 65f, 0.14f);
                }
                if (sc != null) {
                    projectileScenes.remove(p);
                    sceneManager.removeScene(sc);
                }
                it.remove();
            }
        }
    }

    private void updateGroundLoot(float dt) {
        for (GroundLoot gl : groundLoots) {
            if (gl.isPickedUp()) continue;
            gl.update(dt);
            gl.setX(map.clampX(gl.getX(), 18f));
            gl.setY(map.clampY(gl.getX(), gl.getY(), 18f));
            float gx = gl.getX() * S;
            float gz = -gl.getY() * S;
            float gy = (gl.getZ() * S) + 0.35f + MathUtils.sin(stateTime * 3.5f + gl.getX()) * 0.08f;

            Scene gs = lootGemScenes.get(gl);
            if (gs != null) {
                gs.modelInstance.transform.idt().translate(gx, gy, gz).rotate(Vector3.Y, stateTime * 110f);
            }
            Scene bs = lootBeamScenes.get(gl);
            if (bs != null) {
                bs.modelInstance.transform.idt().translate(gx, 0f, gz);
            }
        }
    }

    private String resolveWeapon3DModelKey(Item item) {
        if (item == null) return "";
        com.jpoe.domain.ItemCategory cat = item.resolveCategory();
        if (cat != null) {
            return switch (cat) {
                case SHIELD -> "weapon_shield";
                case ONE_HAND_SWORD -> "weapon_sword";
                case TWO_HAND_SWORD -> "weapon_greatsword";
                case ONE_HAND_AXE, TWO_HAND_AXE -> {
                    String ik = item.getIconKey() != null ? item.getIconKey().toLowerCase() : "";
                    yield ik.contains("cleaver") ? "weapon_cleaver" : "weapon_axe";
                }
                case ONE_HAND_MACE, TWO_HAND_MACE -> "weapon_club";
                case DAGGER -> "weapon_dagger";
                case WAND -> "weapon_wand";
                case STAFF -> "weapon_staff";
                case BOW -> "weapon_bow";
                default -> "";
            };
        }
        String key = item.getIconKey() != null ? item.getIconKey().toLowerCase() : "";
        if (key.contains("shield")) return "weapon_shield";
        if (key.contains("club") || key.contains("mace")) return "weapon_club";
        if (key.contains("cleaver")) return "weapon_cleaver";
        if (key.contains("sword") || key.contains("blade")) return "weapon_sword";
        if (key.contains("dagger")) return "weapon_dagger";
        if (key.contains("wand")) return "weapon_wand";
        if (key.contains("staff")) return "weapon_staff";
        if (key.contains("bow")) return "weapon_bow";
        return "weapon_axe";
    }

    private void syncEquippedWeapon3D() {
        if (playerActor == null) return;

        // 1. Main-Hand Weapon -> Marauder Right Hand bone
        if (playerActor.hasRightHandBone()) {
            Item weapon = player.getEquippedWeapon();
            String desiredKey = resolveWeapon3DModelKey(weapon);

            if (!desiredKey.equals(equippedWeaponKey)) {
                if (equippedWeaponScene != null) {
                    sceneManager.removeScene(equippedWeaponScene);
                    equippedWeaponScene = null;
                }
                equippedWeaponKey = desiredKey;
                if (!desiredKey.isEmpty()) {
                    equippedWeaponEntry = models.get(desiredKey);
                    if (equippedWeaponEntry != null) {
                        equippedWeaponScene = equippedWeaponEntry.createScene();
                        sceneManager.addScene(equippedWeaponScene);
                    }
                }
            }
            if (equippedWeaponScene != null) {
                playerActor.attachWeaponToRightHand(equippedWeaponScene, equippedWeaponEntry);
            }
        }

        // 2. Off-Hand Weapon (Dual Wield!) or Shield -> Marauder Left Hand bone
        if (playerActor.hasLeftHandBone()) {
            Item offHand = player.getEquippedOffHand();
            String desiredOffKey = resolveWeapon3DModelKey(offHand);
            boolean isShield = offHand != null && offHand.resolveCategory() == com.jpoe.domain.ItemCategory.SHIELD;

            if (!desiredOffKey.equals(equippedOffHandKey) || isShield != equippedOffHandIsShield) {
                if (equippedOffHandScene != null) {
                    sceneManager.removeScene(equippedOffHandScene);
                    equippedOffHandScene = null;
                }
                equippedOffHandKey = desiredOffKey;
                equippedOffHandIsShield = isShield;
                if (!desiredOffKey.isEmpty()) {
                    equippedOffHandEntry = models.get(desiredOffKey);
                    if (equippedOffHandEntry != null) {
                        equippedOffHandScene = equippedOffHandEntry.createScene();
                        sceneManager.addScene(equippedOffHandScene);
                    }
                }
            }
            if (equippedOffHandScene != null) {
                if (equippedOffHandIsShield) {
                    playerActor.attachShieldToLeftHand(equippedOffHandScene, equippedOffHandEntry);
                } else {
                    playerActor.attachWeaponToLeftHand(equippedOffHandScene, equippedOffHandEntry);
                }
            }
        }
    }

    private void updateVisuals3D(float dt) {
        // 1. Update Marauder 3D rig
        playerActor.updateTransformAndPose(
                player.getX(), player.getY(), player.getLeapHeight(),
                player.getFacingX(), player.getFacingY(),
                player.isHasMoveTarget(), player.getWalkCycle(),
                player.getAttackAnimTimer(), player.getAttackAnimDuration(),
                player.getLastSkillUsed(), player.getTotalAttackSpeedMultiplier(),
                player.isLeaping(),
                1, false, player.isAlive(), dt
        );

        // 2. Update all 3D Enemy rigs (including fallen corpses lingering & sinking cleanly!)
        Iterator<Map.Entry<Enemy, Float>> decayIt = corpseDecayTimers.entrySet().iterator();
        while (decayIt.hasNext()) {
            Map.Entry<Enemy, Float> entry = decayIt.next();
            float rem = entry.getValue() - dt;
            if (rem <= 0f) {
                EntityActor3D deadActor = enemyActors.remove(entry.getKey());
                if (deadActor != null) sceneManager.removeScene(deadActor.getScene());
                decayIt.remove();
            } else {
                entry.setValue(rem);
            }
        }

        for (Enemy e : enemies) {
            Scene auraRing = eliteAuraRings.get(e);
            if (auraRing != null && e.isAlive()) {
                float pulse = 0.82f + 0.10f * MathUtils.sin(stateTime * 5.5f + e.getX() * 0.05f);
                auraRing.modelInstance.transform.idt()
                        .translate(e.getX() * S, 0.05f, -e.getY() * S)
                        .scale(pulse, 1f, pulse);
            }
            EntityActor3D actor = enemyActors.get(e);
            if (actor == null) continue;
            float fx = e.isWindingUpSlam() ? (e.getSlamTargetX() - e.getX())
                    : (e.isAggroed() ? (player.getX() - e.getX()) : -1f);
            float fy = e.isWindingUpSlam() ? (e.getSlamTargetY() - e.getY())
                    : (e.isAggroed() ? (player.getY() - e.getY()) : 0f);
            float height = (e.isBoss() && e.isAlive() && e.isWindingUpSlam()) ? bossLeapHeight : 0f;
            if (!e.isAlive() && !e.isBoss()) {
                Float rem = corpseDecayTimers.get(e);
                if (rem != null && rem < 1.2f) {
                    // Gently sink corpse beneath the wet beach sand during final 1.2s
                    height = -((1.2f - rem) / 1.2f) * 38f;
                }
            }
            float distToPlayer = dist(e.getX(), e.getY(), player.getX(), player.getY());
            boolean enemyMoving = e.isAlive() && e.isAggroed() && !e.isWindingUpSlam()
                    && e.getStunTimer() <= 0f && e.getPhaseTransitionTimer() <= 0f
                    && (e.getType() == EnemyType.SAND_SPITTER
                        ? (distToPlayer > e.getAttackRange() || distToPlayer < 120f)
                        : (distToPlayer > e.getAttackRange()));
            actor.updateTransformAndPose(
                    e.getX(), e.getY(), height,
                    fx, fy,
                    enemyMoving, e.getWalkCycle(),
                    e.getAttackAnimTimer(), 0.24f,
                    SkillType.HEAVY_STRIKE, 1.0f,
                    false,
                    e.getBossPhase(), e.isWindingUpSlam(), e.isAlive(), dt
            );
        }

        // 3. Ocean wave surge & foam bob (coastal biomes only)
        if (biomeHasOcean) {
            float surge = MathUtils.sin(stateTime * 1.9f) * 0.45f;
            oceanScene.modelInstance.transform.idt().translate(0f, MathUtils.sin(stateTime * 1.4f) * 0.05f, surge * 0.5f);
            foamScene.modelInstance.transform.idt().translate(0f, 0f, surge);
        }

        // 4. Blazing flickering biome lights (braziers / town campfire / forge / cavern crystals!)
        boolean isCavern = "caverns_of_wrath".equals(currentBiomeAreaId);
        for (int i = 0; i < brazierLights.size(); i++) {
            Vector3 bp = brazierPositions.get(i);
            if (bp.y < -10f) {
                brazierLights.get(i).intensity = 0f;
                continue;
            }
            float fl = 0.84f + 0.16f * MathUtils.sin(stateTime * 13.3f + i * 2.3f);
            if (isCavern || (inSafeTown && i == 3)) {
                // Glowing electric-blue light for Cavern Crystals AND Vila do Ednaldo's Waypoint pad!
                brazierLights.get(i).set(0.24f, 0.72f, 1.0f, bp.x, bp.y, bp.z, (inSafeTown ? 78f : 58f) * fl);
            } else {
                brazierLights.get(i).set(1.0f, 0.44f, 0.10f, bp.x, bp.y + 0.2f, bp.z, (inSafeTown ? 86f : 54f) * fl);
            }
        }
        float heroFl = 0.94f + 0.06f * MathUtils.sin(stateTime * 7.2f);
        heroLight.set(1.0f, 0.64f, 0.34f, player.getX() * S, 3.0f + player.getLeapHeight() * S, -player.getY() * S, 35f * heroFl);

        if (hillock != null && hillock.isAlive() && hillock.getBossPhase() >= 2) {
            float pulse = 0.8f + 0.2f * MathUtils.sin(stateTime * 9f);
            bossRageLight.set(1f, 0.14f, 0.06f, hillock.getX() * S, 2.5f, -hillock.getY() * S, 68f * pulse);
        } else {
            bossRageLight.intensity = 0f;
        }

        // Dynamic impact flash light (crits, cleave sparks, leap slam, acid bursts!)
        if (impactFlashTimer > 0f) {
            impactFlashTimer = Math.max(0f, impactFlashTimer - dt);
            float t = impactFlashTimer / Math.max(0.01f, impactFlashMax);
            impactFlashLight.set(impactFlashColor.r, impactFlashColor.g, impactFlashColor.b,
                    impactFlashPos.x, impactFlashPos.y, impactFlashPos.z, impactFlashPeak * t * t);
        } else {
            impactFlashLight.intensity = 0f;
        }

        // Active projectile dynamic glow light across the wet beach (Player Spells + Enemy Acid/Fire)!
        if (!playerProjectiles.isEmpty()) {
            PlayerProjectile pp = playerProjectiles.get(playerProjectiles.size() - 1);
            if (pp.skill == SkillType.FIREBOLT) {
                projectileLight.set(1.0f, 0.42f, 0.08f, pp.x * S, 1.4f, -pp.y * S, 52f);
            } else if (pp.skill == SkillType.FROSTBOLT) {
                projectileLight.set(0.26f, 0.78f, 1.0f, pp.x * S, 1.4f, -pp.y * S, 46f);
            } else {
                projectileLight.set(0.45f, 0.72f, 1.0f, pp.x * S, 1.4f, -pp.y * S, 44f);
            }
        } else if (!projectiles.isEmpty()) {
            Projectile p = projectiles.get(projectiles.size() - 1);
            boolean isFire = p.getColor().r > 0.8f && p.getColor().g < 0.5f;
            projectileLight.set(isFire ? 1.0f : 0.35f, isFire ? 0.36f : 1.0f, isFire ? 0.08f : 0.18f,
                    p.getX() * S, 1.35f, -p.getY() * S, isFire ? 42f : 32f);
        } else {
            projectileLight.intensity = 0f;
        }

        // 5. Move indicator ring & Hillock Slam telegraph ring
        if (player.isHasMoveTarget() && attackTarget == null) {
            float sc = 0.45f + 0.08f * MathUtils.sin(stateTime * 9f);
            moveRingScene.modelInstance.transform.idt()
                    .translate(player.getMoveTargetX() * S, 0.03f, -player.getMoveTargetY() * S)
                    .scale(sc, 1f, sc);
        } else {
            moveRingScene.modelInstance.transform.setToTranslation(0, -10, 0);
        }

        if (hillock != null && hillock.isAlive() && hillock.isWindingUpSlam()) {
            float r = hillock.getSlamRadius() * S;
            float pulse = 0.92f + 0.08f * MathUtils.sin(stateTime * 22f);
            telegraphRingScene.modelInstance.transform.idt()
                    .translate(hillock.getSlamTargetX() * S, 0.05f, -hillock.getSlamTargetY() * S)
                    .scale(r * pulse, 1f, r * pulse);
        } else {
            telegraphRingScene.modelInstance.transform.setToTranslation(0, -10, 0);
        }

        // 6. Animate Shipwreck Chest lid opening & Lioneye's Watch Portcullis rising!
        if (chestScene != null && map.getShipwreckChest() != null && map.getShipwreckChest().isOpened()) {
            chestOpenAnim = Math.min(1f, chestOpenAnim + dt * 3.5f);
            Node lid = chestScene.modelInstance.getNode("lid", true);
            if (lid != null) {
                lid.rotation.setFromAxis(Vector3.X, -110f * chestOpenAnim);
                chestScene.modelInstance.calculateTransforms();
            }
        }
        if (gateScene != null) {
            if (gateUnlocked) gateOpenAnim = Math.min(1f, gateOpenAnim + dt * 0.9f);
            Node portcullis = gateScene.modelInstance.getNode("portcullis", true);
            Node portal = gateScene.modelInstance.getNode("portal", true);
            if (portcullis != null) portcullis.translation.set(0f, 3.4f * gateOpenAnim, 0f);
            if (portal != null) {
                float ps = gateUnlocked ? (0.95f + 0.05f * MathUtils.sin(stateTime * 4f)) : 0.001f;
                portal.scale.set(ps, ps, ps);
            }
            gateScene.modelInstance.calculateTransforms();
        }

        // 7. Update transient 3D VFX (slash arcs, shockwaves, ground craters & acid puddles)
        Iterator<Vfx3D> vi = activeVfx.iterator();
        while (vi.hasNext()) {
            Vfx3D v = vi.next();
            if (v.delayTimer > 0f) {
                v.delayTimer -= dt;
                continue;
            }
            if (!v.added) {
                sceneManager.addScene(v.scene);
                v.added = true;
            }
            v.life -= dt;
            if (v.life <= 0f) {
                sceneManager.removeScene(v.scene);
                vi.remove();
                continue;
            }
            float progress = 1f - (v.life / v.maxLife);
            if (v.beamArc) {
                float thick = Math.max(0.05f, (1f - progress) * 1.45f);
                v.scene.modelInstance.transform.idt()
                        .translate(v.x, v.y, v.z)
                        .rotate(Vector3.Y, v.yawDeg)
                        .scale(thick, thick, v.beamLen);
            } else if (v.groundDecal) {
                // Pop in rapidly, hold steady on the wet sand, then smoothly shrink away during final 30%
                float pop = Math.min(1f, progress / 0.06f);
                float fade = progress > 0.70f ? (1f - (progress - 0.70f) / 0.30f) : 1f;
                float sc = Math.max(0.01f, v.maxScale * pop * fade);
                v.scene.modelInstance.transform.idt()
                        .translate(v.x, v.y, v.z)
                        .rotate(Vector3.Y, v.yawDeg)
                        .scale(sc, 1f, sc);
            } else if (v.expandRing) {
                float ease = 1f - (1f - progress) * (1f - progress);
                float sc = v.maxScale * (0.18f + 0.86f * ease);
                float yFlat = Math.max(0.05f, 1f - progress * 0.85f);
                v.scene.modelInstance.transform.idt()
                        .translate(v.x, v.y, v.z)
                        .rotate(Vector3.Y, v.yawDeg)
                        .scale(sc, yFlat, sc);
            } else {
                // Sweeping blade crescent: expands & rotates briskly along its cut plane, then thins out!
                float sweepYaw = v.yawDeg + (progress - 0.35f) * v.sweepDeg;
                float sc = v.maxScale * (0.72f + 0.38f * progress) * (progress > 0.72f ? (1f - (progress - 0.72f) / 0.28f) : 1f);
                v.scene.modelInstance.transform.idt()
                        .translate(v.x, v.y, v.z)
                        .rotate(Vector3.Y, sweepYaw)
                        .rotate(Vector3.Z, v.rollDeg)
                        .scale(Math.max(0.01f, sc), 1f, Math.max(0.01f, sc));
            }
        }

        // 7b. Update 3D ballistic combat particles (blood droplets, venom ichor, crit sparks, slam debris!)
        Iterator<Particle3D> pi = activeParticles.iterator();
        while (pi.hasNext()) {
            Particle3D p = pi.next();
            p.life -= dt;
            if (p.life <= 0f) {
                sceneManager.removeScene(p.scene);
                pi.remove();
                continue;
            }
            p.vy += p.gravity * dt;
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.z += p.vz * dt;
            if (p.bounceGround && p.y < 0.06f) {
                p.y = 0.06f;
                p.vy = -p.vy * 0.28f;
                p.vx *= 0.58f;
                p.vz *= 0.58f;
            }
            p.rotY += p.spinY * dt;
            p.rotX += p.spinX * dt;
            float t = p.life / p.maxLife;
            float sc = Math.max(0.02f, p.baseScale * (0.25f + 0.75f * t));
            p.scene.modelInstance.transform.idt()
                    .translate(p.x, p.y, p.z)
                    .rotate(Vector3.Y, p.rotY)
                    .rotate(Vector3.X, p.rotX)
                    .scale(sc, sc, sc);
        }

        // 8. Update floating combat numbers
        Iterator<FloatingText3D> fi = floatingTexts.iterator();
        while (fi.hasNext()) {
            FloatingText3D f = fi.next();
            f.life -= dt;
            f.wz += 1.4f * dt;
            if (f.life <= 0f) fi.remove();
        }
    }

    private void triggerImpactFlash(float x2d, float y2d, float r, float g, float b, float peakIntensity, float duration) {
        if (impactFlashTimer > 0f && peakIntensity < impactFlashPeak * 0.65f) return;
        impactFlashPos.set(x2d * S, 1.55f, -y2d * S);
        impactFlashColor.set(r, g, b, 1f);
        impactFlashPeak = peakIntensity;
        impactFlashMax = Math.max(0.04f, duration);
        impactFlashTimer = impactFlashMax;
    }

    private void spawnVfxRing(float x2d, float y2d, float radiusMeters, float duration) {
        spawnVfxRing(x2d, y2d, radiusMeters, duration, false);
    }

    private void spawnVfxRing(float x2d, float y2d, float radiusMeters, float duration, boolean gold) {
        Vfx3D v = new Vfx3D();
        v.scene = new Scene(gold ? models.getRingGoldModel() : models.getRingModel());
        v.x = x2d * S;
        v.y = 0.06f;
        v.z = -y2d * S;
        v.yawDeg = MathUtils.random(0f, 360f);
        v.maxScale = radiusMeters;
        v.maxLife = duration;
        v.life = duration;
        v.expandRing = true;
        v.added = true;
        sceneManager.addScene(v.scene);
        activeVfx.add(v);
    }

    private void spawnVfxRingBlue(float x2d, float y2d, float radiusMeters, float duration) {
        spawnVfxRingModel(models.getRingBlueModel(), x2d, y2d, radiusMeters, duration);
    }

    private void spawnVfxRingModel(com.badlogic.gdx.graphics.g3d.Model ringM, float x2d, float y2d, float radiusMeters, float duration) {
        Vfx3D v = new Vfx3D();
        v.scene = new Scene(ringM);
        v.x = x2d * S;
        v.y = 0.07f;
        v.z = -y2d * S;
        v.yawDeg = MathUtils.random(0f, 360f);
        v.maxScale = radiusMeters;
        v.maxLife = duration;
        v.life = duration;
        v.expandRing = true;
        v.added = true;
        sceneManager.addScene(v.scene);
        activeVfx.add(v);
    }

    private void spawnLightningBeam(float x1, float y1, float x2, float y2, float duration) {
        float sx = x1 * S, sz = -y1 * S;
        float ex = x2 * S, ez = -y2 * S;
        float dx = ex - sx, dz = ez - sz;
        float len = Math.max(0.25f, (float) Math.sqrt(dx * dx + dz * dz));
        float yaw = MathUtils.atan2(dx, dz) * MathUtils.radiansToDegrees;

        Vfx3D v = new Vfx3D();
        v.scene = new Scene(models.getLightningBeamModel());
        v.x = sx;
        v.y = 1.25f;
        v.z = sz;
        v.yawDeg = yaw;
        v.beamLen = len;
        v.maxLife = duration;
        v.life = duration;
        v.beamArc = true;
        v.added = true;
        sceneManager.addScene(v.scene);
        activeVfx.add(v);
    }

    private void spawnVfxSlash(float x2d, float y2d, float yawDeg, float rollDeg, float sweepDeg,
                               float radiusMeters, float duration, float delay, boolean crimson) {
        spawnVfxSlashModel(crimson ? models.getSlashCrimsonModel() : models.getSlashArcModel(),
                x2d, y2d, yawDeg, rollDeg, sweepDeg, radiusMeters, duration, delay);
    }

    private void spawnVfxSlashModel(com.badlogic.gdx.graphics.g3d.Model slashM, float x2d, float y2d,
                                    float yawDeg, float rollDeg, float sweepDeg,
                                    float radiusMeters, float duration, float delay) {
        Vfx3D v = new Vfx3D();
        v.scene = new Scene(slashM);
        v.x = x2d * S;
        v.y = 0.14f;
        v.z = -y2d * S;
        v.yawDeg = yawDeg;
        v.rollDeg = rollDeg;
        v.sweepDeg = sweepDeg;
        v.maxScale = radiusMeters;
        v.maxLife = duration;
        v.life = duration;
        v.delayTimer = delay;
        v.expandRing = false;
        if (delay <= 0f) {
            sceneManager.addScene(v.scene);
            v.added = true;
        }
        activeVfx.add(v);
    }

    private void spawnGroundDecal(com.badlogic.gdx.graphics.g3d.Model decalModel, float x2d, float y2d,
                                  float radiusMeters, float duration) {
        if (decalModel == null) return;
        Vfx3D v = new Vfx3D();
        v.scene = new Scene(decalModel);
        v.x = x2d * S;
        v.y = 0.02f;
        v.z = -y2d * S;
        v.yawDeg = MathUtils.random(0f, 360f);
        v.maxScale = radiusMeters;
        v.maxLife = duration;
        v.life = duration;
        v.groundDecal = true;
        v.added = true;
        sceneManager.addScene(v.scene);
        activeVfx.add(v);
    }

    private void spawnParticleBurst(com.badlogic.gdx.graphics.g3d.Model model,
                                    float x2d, float y2d, float startHeightMeters,
                                    float dirX2d, float dirY2d,
                                    int count, float speed, float upBoost,
                                    float lifeSeconds, float scale, boolean bounce) {
        if (model == null || activeParticles.size() >= 110) return;
        int allowed = Math.min(count, 110 - activeParticles.size());
        boolean directional = (Math.abs(dirX2d) > 0.01f || Math.abs(dirY2d) > 0.01f);
        float baseAng = directional ? MathUtils.atan2(-dirY2d, dirX2d) : 0f;
        float bx = x2d * S;
        float bz = -y2d * S;

        for (int i = 0; i < allowed; i++) {
            Particle3D p = new Particle3D();
            p.scene = new Scene(model);
            float ang = directional
                    ? (baseAng + MathUtils.random(-1.15f, 1.15f))
                    : MathUtils.random(0f, MathUtils.PI2);
            float spd = speed * MathUtils.random(0.45f, 1.15f);
            p.x = bx + MathUtils.random(-0.18f, 0.18f);
            p.y = startHeightMeters + MathUtils.random(-0.14f, 0.18f);
            p.z = bz + MathUtils.random(-0.18f, 0.18f);
            p.vx = MathUtils.cos(ang) * spd;
            p.vz = MathUtils.sin(ang) * spd;
            p.vy = upBoost * MathUtils.random(0.45f, 1.20f);
            p.gravity = bounce ? -17.5f : -9.5f;
            p.rotY = MathUtils.random(0f, 360f);
            p.rotX = MathUtils.random(0f, 360f);
            p.spinY = MathUtils.random(-420f, 420f);
            p.spinX = MathUtils.random(-360f, 360f);
            p.baseScale = scale * MathUtils.random(0.65f, 1.25f);
            p.maxLife = lifeSeconds * MathUtils.random(0.70f, 1.20f);
            p.life = p.maxLife;
            p.bounceGround = bounce;
            p.scene.modelInstance.transform.idt().translate(p.x, p.y, p.z).scale(p.baseScale, p.baseScale, p.baseScale);
            sceneManager.addScene(p.scene);
            activeParticles.add(p);
        }
    }

    private void spawnFloatingText3D(float x2d, float y2d, float hMeters, String text, Color color, float scale) {
        FloatingText3D f = new FloatingText3D();
        f.wx = x2d * S + MathUtils.random(-0.25f, 0.25f);
        f.wy = -y2d * S;
        f.wz = hMeters;
        f.text = text;
        f.color.set(color);
        f.scale = scale;
        f.maxLife = 0.95f;
        f.life = f.maxLife;
        floatingTexts.add(f);
    }

    private void snapCameraToPlayer() {
        float px = player.getX() * S;
        float pz = -player.getY() * S;
        cam3d.position.set(px - 2.4f * zoomFactor, 16.5f * zoomFactor, pz + 15.2f * zoomFactor);
        cam3d.lookAt(px + 1.2f, 0.8f, pz);
        cam3d.up.set(Vector3.Y);
        cam3d.update();
        shadowLight.setCenter(px, 0f, pz);
    }

    private void updateCamera(float dt) {
        zoomFactor = MathUtils.lerp(zoomFactor, targetZoom, Math.min(1f, dt * 8f));
        float px = player.getX() * S;
        float pz = -player.getY() * S;

        float desiredX = px - 2.4f * zoomFactor;
        float desiredY = 16.5f * zoomFactor;
        float desiredZ = pz + 15.2f * zoomFactor;

        float lerp = 1f - (float) Math.pow(0.002, dt);
        float cx = MathUtils.lerp(cam3d.position.x, desiredX, lerp);
        float cy = MathUtils.lerp(cam3d.position.y, desiredY, lerp);
        float cz = MathUtils.lerp(cam3d.position.z, desiredZ, lerp);

        if (shakeIntensity > 0.01f) {
            cx += MathUtils.random(-shakeIntensity, shakeIntensity);
            cy += MathUtils.random(-shakeIntensity * 0.6f, shakeIntensity * 0.6f);
            shakeIntensity = Math.max(0f, shakeIntensity - dt * 1.9f);
        }

        cam3d.position.set(cx, cy, cz);
        cam3d.lookAt(px + 1.1f, 0.85f, pz);
        cam3d.up.set(Vector3.Y);
        cam3d.update();
        shadowLight.setCenter(px, 0f, pz);
    }

    private void renderHudAndOverlays() {
        float sw = Gdx.graphics.getWidth();
        float sh = Gdx.graphics.getHeight();
        float mouseScreenX = Gdx.input.getX();
        float mouseScreenY = sh - Gdx.input.getY();

        hudCam.update();
        hudBatch.setProjectionMatrix(hudCam.combined);
        hudBatch.begin();

        GameAssets assets = game.getAssets();

        // Deep Diablo/PoE gothic storm radial vignette framing the dark beach!
        hudBatch.setColor(1f, 1f, 1f, 0.88f);
        hudBatch.draw(assets.getHudVignetteTex(), 0, 0, sw, sh);

        // Low-life crimson heartbeat vignette pulse
        float lifeFrac = player.getLife() / Math.max(1f, player.getMaxLife());
        if (lifeFrac < 0.35f && player.isAlive()) {
            float pulse = (0.35f - lifeFrac) * 1.3f * (0.65f + 0.35f * MathUtils.sin(stateTime * 7.5f));
            hudBatch.setColor(0.68f, 0.04f, 0.04f, pulse);
            hudBatch.draw(assets.getHudVignetteTex(), 0, 0, sw, sh);
        }

        // Biome-specific weather: Storm rain on coastal areas, rising warm embers in Vila do Ednaldo, crystal dust in Caverns!
        if (biomeHasRain) {
            hudBatch.setColor(0.65f, 0.74f, 0.86f, 0.18f);
            for (int i = 0; i < 85; i++) {
                float rx = ((i * 107f - stateTime * 195f) % (sw + 200f) + (sw + 200f)) % (sw + 200f) - 100f;
                float ry = ((i * 139f - stateTime * 720f) % (sh + 120f) + (sh + 120f)) % (sh + 120f);
                hudBatch.draw(assets.getWhitePixel(), rx, ry, 0, 0, 1.4f, 24f, 1f, 1f, -14f, 0, 0, 2, 2, false, false);
            }
            if (lightningAlpha > 0.01f) {
                hudBatch.setColor(0.78f, 0.88f, 1f, lightningAlpha);
                hudBatch.draw(assets.getWhitePixel(), 0, 0, sw, sh);
            }
        } else if (inSafeTown) {
            hudBatch.setColor(1.0f, 0.68f, 0.24f, 0.28f);
            for (int i = 0; i < 28; i++) {
                float ex = ((i * 157f + MathUtils.sin(stateTime * 1.4f + i) * 28f) % sw + sw) % sw;
                float ey = ((i * 93f + stateTime * 34f) % sh + sh) % sh;
                hudBatch.draw(assets.getWhitePixel(), ex, ey, 2.5f, 2.5f);
            }
        } else if ("caverns_of_wrath".equals(currentBiomeAreaId)) {
            hudBatch.setColor(0.36f, 0.84f, 1.0f, 0.22f);
            for (int i = 0; i < 32; i++) {
                float ex = ((i * 149f + MathUtils.cos(stateTime * 1.1f + i) * 24f) % sw + sw) % sw;
                float ey = ((i * 89f + stateTime * 22f) % sh + sh) % sh;
                hudBatch.draw(assets.getWhitePixel(), ex, ey, 2.5f, 2.5f);
            }
        }
        hudBatch.setColor(Color.WHITE);

        // Projected 3D floating damage numbers
        BitmapFont dmgFont = assets.getDamageFont();
        float baseSx = dmgFont.getData().scaleX;
        float baseSy = dmgFont.getData().scaleY;
        for (FloatingText3D f : floatingTexts) {
            tmpProj.set(f.wx, f.wz, f.wy);
            cam3d.project(tmpProj);
            if (tmpProj.z > 1f) continue;
            float alpha = Math.min(1f, (f.life / f.maxLife) * 1.4f);
            dmgFont.getData().setScale(baseSx * f.scale, baseSy * f.scale);
            dmgFont.setColor(f.color.r, f.color.g, f.color.b, alpha);
            layout.setText(dmgFont, f.text);
            dmgFont.draw(hudBatch, f.text, tmpProj.x - layout.width * 0.5f, tmpProj.y);
        }
        dmgFont.getData().setScale(baseSx, baseSy);
        dmgFont.setColor(Color.WHITE);

        // Projected clickable PoE ground loot plates
        hudRenderer.renderGroundLootLabels3D(hudBatch, assets, cam3d, groundLoots, mouseScreenX, mouseScreenY, S);

        // World badges for Shipwreck Cache & Iron Gate
        renderWorldPrompts3D(hudBatch, assets);

        // Core PoE HUD (Globes, Flasks, Skills, XP, Boss Bar, Quest, Minimap)
        float bannerAlpha = MathUtils.clamp(bannerTimer, 0f, 1f);
        hudRenderer.renderHud(hudBatch, shapes, assets, balance, player, hillock, hoveredEnemy,
                map, enemies, gateUnlocked, currentQuestText(), bannerText, bannerAlpha, stateTime);

        // 3D mode status / external .glb indicator (subtle top-left caption)
        String glbInfo = models.getExternalLoadedNames().isEmpty()
                ? "3D PBR Mode  |  Scroll: Zoom"
                : "3D PBR Mode  |  .glb: " + String.join(", ", models.getExternalLoadedNames());
        assets.getSmallFont().setColor(0.72f, 0.78f, 0.84f, 0.75f);
        assets.getSmallFont().draw(hudBatch, glbInfo, 16f, sh - 16f);

        if (characterSheetOpen) {
            characterSheetOverlay.render(hudBatch, assets, player, game.getCombatService(), mouseScreenX, mouseScreenY);
        }
        if (inventoryOpen) {
            inventoryOverlay.render(hudBatch, assets, player, mouseScreenX, mouseScreenY);
        }
        if (passiveTreeOpen) {
            passiveTreeOverlay.render(hudBatch, shapes, assets, player, game.getPassiveTreeService(), mouseScreenX, mouseScreenY, stateTime);
        }
        if (waypointOpen) {
            waypointOverlay.render(hudBatch, assets, progressionService.getAllAreas(),
                    game.getActiveUnlockedAreas(), areaService.getCurrentAreaId(), mouseScreenX, mouseScreenY);
        }
        if (skillCodexOpen) {
            skillCodexOverlay.render(hudBatch, assets, player, game.getCombatService(), mouseScreenX, mouseScreenY);
        }
        if (townVendorOpen) {
            townVendorOverlay.render(hudBatch, assets, player, game.getLootService(), mouseScreenX, mouseScreenY);
        }
        if (stashOpen) {
            stashOverlay.render(hudBatch, assets, player, mouseScreenX, mouseScreenY);
        }

        if (victory) {
            renderOverlayDialog(hudBatch, assets, sw, sh, "LIONEYE'S WATCH REACHED",
                    new Color(0.95f, 0.80f, 0.40f, 1f),
                    String.format("Hillock has fallen and the 3D portcullis stands open.\nTime: %.1fs   |   Foes Slain: %d   |   Level: %d   |   Damage Dealt: %d",
                            runDuration, kills, player.getLevel(), totalDamageDealt),
                    "Press [R] to Play Again   |   Press [ESC] for Title Screen");
        } else if (!player.isAlive()) {
            renderOverlayDialog(hudBatch, assets, sw, sh, "YOU HAVE DIED",
                    new Color(0.88f, 0.16f, 0.14f, 1f),
                    String.format("Wraeclast claims another exile.\nTime Survived: %.1fs   |   Foes Slain: %d", runDuration, kills),
                    "Press [R] to Wash Ashore Again   |   Press [ESC] for Title Screen");
        } else if (paused) {
            renderOverlayDialog(hudBatch, assets, sw, sh, "PAUSED (3D ISOMETRIC)",
                    new Color(0.90f, 0.82f, 0.62f, 1f),
                    "LMB / RMB / Q / W / E / R: Assignable Skills (Click HUD Slots to Bind!)\n[K] Skill Codex   |   [I] Gear & Essence Sockets   |   [C] Stats   |   [P] Passives   |   [M] Areas",
                    "Press [ESC] to Resume   |   [R] Restart   |   [M] Title Screen");
        }

        hudBatch.end();
    }

    private void renderWorldPrompts3D(SpriteBatch batch, GameAssets assets) {
        BitmapFont small = assets.getSmallFont();
        MapProp chest = map.getShipwreckChest();
        if (chest != null && !chest.isOpened() && dist(player.getX(), player.getY(), chest.getX(), chest.getY()) < 540f) {
            tmpProj.set(chest.getX() * S, 1.8f, -chest.getY() * S);
            cam3d.project(tmpProj);
            if (tmpProj.z < 1f) {
                drawWorldBadge(batch, assets, small, "Shipwreck Cache [Click]", tmpProj.x, tmpProj.y, new Color(0.98f, 0.84f, 0.36f, 1f));
            }
        }
        MapProp gate = map.getIronGate();
        if (inSafeTown) {
            for (TownNpcInstance inst : townEntities) {
                float heightM = inst.actor != null ? 2.45f : 1.75f;
                tmpProj.set(inst.x * S, heightM, -inst.y * S);
                cam3d.project(tmpProj);
                if (tmpProj.z < 1f) {
                    Color badgeCol = switch (inst.kind) {
                        case JOSE -> new Color(1.0f, 0.78f, 0.38f, 1f);
                        case AMANDA -> new Color(0.86f, 0.56f, 1.0f, 1f);
                        case CLEIDE -> new Color(0.46f, 0.96f, 0.80f, 1f);
                        case STASH -> new Color(1.0f, 0.88f, 0.42f, 1f);
                        case WAYPOINT -> new Color(0.42f, 0.82f, 1.0f, 1f);
                        case COAST_EXIT -> new Color(0.98f, 0.72f, 0.34f, 1f);
                    };
                    drawWorldBadge(batch, assets, small, inst.displayTitle + " [Clique]", tmpProj.x, tmpProj.y, badgeCol);
                }
            }
            return;
        }

        if (gate != null && dist(player.getX(), player.getY(), gate.getX(), gate.getY()) < 680f) {
            tmpProj.set(gate.getX() * S, 6.2f, -gate.getY() * S);
            cam3d.project(tmpProj);
            if (tmpProj.z < 1f) {
                String txt = gateUnlocked ? "Entrar na Vila do Ednaldo [Clique]" : "Vila do Ednaldo (Trancado — Derrote Hillock)";
                Color c = gateUnlocked ? new Color(1f, 0.88f, 0.36f, 1f) : new Color(0.76f, 0.72f, 0.68f, 0.9f);
                drawWorldBadge(batch, assets, small, txt, tmpProj.x, tmpProj.y, c);
            }
        }
    }

    private void drawWorldBadge(SpriteBatch batch, GameAssets assets, BitmapFont font, String text, float cx, float y, Color color) {
        layout.setText(font, text);
        float w = layout.width + 18f;
        float h = 24f;
        float x = cx - w * 0.5f;
        batch.setColor(0.05f, 0.05f, 0.06f, 0.88f);
        batch.draw(assets.getWhitePixel(), x, y, w, h);
        batch.setColor(color);
        batch.draw(assets.getWhitePixel(), x, y, w, 1.2f);
        batch.draw(assets.getWhitePixel(), x, y + h - 1.2f, w, 1.2f);
        batch.draw(assets.getWhitePixel(), x, y, 1.2f, h);
        batch.draw(assets.getWhitePixel(), x + w - 1.2f, y, 1.2f, h);
        font.setColor(color);
        font.draw(batch, text, x + 9f, y + 17f);
        font.setColor(Color.WHITE);
        batch.setColor(Color.WHITE);
    }

    private void renderOverlayDialog(SpriteBatch batch, GameAssets assets, float sw, float sh,
                                     String title, Color titleColor, String body, String footer) {
        batch.setColor(0f, 0f, 0f, 0.68f);
        batch.draw(assets.getWhitePixel(), 0, 0, sw, sh);
        float w = 640f, h = 250f, x = (sw - w) * 0.5f, y = (sh - h) * 0.5f;
        batch.setColor(0.06f, 0.055f, 0.055f, 0.96f);
        batch.draw(assets.getWhitePixel(), x, y, w, h);
        batch.setColor(titleColor);
        batch.draw(assets.getWhitePixel(), x, y, w, 2f);
        batch.draw(assets.getWhitePixel(), x, y + h - 2f, w, 2f);
        batch.draw(assets.getWhitePixel(), x, y, 2f, h);
        batch.draw(assets.getWhitePixel(), x + w - 2f, y, 2f, h);

        drawCentered(batch, assets.getTitleFont(), title, sw * 0.5f, y + h - 32f, titleColor);
        float ly = y + h - 110f;
        for (String line : body.split("\n")) {
            drawCentered(batch, assets.getUiFont(), line, sw * 0.5f, ly, new Color(0.90f, 0.88f, 0.84f, 1f));
            ly -= 28f;
        }
        drawCentered(batch, assets.getUiFont(), footer, sw * 0.5f, y + 40f, new Color(0.98f, 0.86f, 0.52f, 1f));
        batch.setColor(Color.WHITE);
    }

    private void drawCentered(SpriteBatch batch, BitmapFont font, String text, float cx, float y, Color color) {
        font.setColor(color);
        layout.setText(font, text);
        font.draw(batch, text, cx - layout.width * 0.5f, y);
        font.setColor(Color.WHITE);
    }

    private Enemy findEnemyUnderRay(Ray ray) {
        Enemy best = null;
        float bestDist2 = Float.MAX_VALUE;
        Vector3 center = new Vector3();
        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;
            float r = e.isBoss() ? 1.85f : 1.05f;
            float h = e.isBoss() ? 1.8f : 1.0f;
            center.set(e.getX() * S, h, -e.getY() * S);
            if (Intersector.intersectRaySphere(ray, center, r, tmpHit)) {
                float d2 = ray.origin.dst2(tmpHit);
                if (d2 < bestDist2) {
                    bestDist2 = d2;
                    best = e;
                }
            }
        }
        return best;
    }

    private GroundLoot findLootUnderScreenCursor(float sx, float sy) {
        for (int i = groundLoots.size() - 1; i >= 0; i--) {
            GroundLoot gl = groundLoots.get(i);
            if (gl.isPickedUp()) continue;
            if (sx >= gl.getLabelScreenX() && sx <= gl.getLabelScreenX() + gl.getLabelScreenW()
                    && sy >= gl.getLabelScreenY() && sy <= gl.getLabelScreenY() + gl.getLabelScreenH()) {
                return gl;
            }
        }
        return null;
    }

    private boolean isCursorOnChest(float wx, float wy) {
        MapProp chest = map.getShipwreckChest();
        return chest != null && !chest.isOpened() && dist(wx, wy, chest.getX(), chest.getY()) < 62f;
    }

    private boolean isCursorOnGate(float wx, float wy) {
        MapProp gate = map.getIronGate();
        return gate != null && dist(wx, wy, gate.getX(), gate.getY()) < 135f;
    }

    private void triggerVictory() {
        victory = true;
        if (!runRecorded) {
            runRecorded = true;
            game.getRunHistoryService().recordRun(RunRecord.of(true, runDuration, kills, player.getLevel(), totalDamageDealt));
        }
        game.getAssets().getSounds().play(game.getAssets().getSounds().getLevelUp(), 0.8f);
    }

    private String currentQuestText() {
        if (!player.isSkillUnlocked(SkillType.CLEAVE)) return "Slay the Hungry Corpse & socket Cleave [RMB]";
        if (map.getShipwreckChest() != null && !map.getShipwreckChest().isOpened()) return "Explore East to the Shipwreck Cache (Leap Slam)";
        if (!gateUnlocked) return "Defeat Hillock, The Blacksmith at the eastern gate";
        return "Enter the open Iron Gate to Lioneye's Watch!";
    }

    private void resolveEnemyBounds(Enemy e) {
        float[] pos = {e.getX(), e.getY()};
        map.resolvePropCollisions(pos, e.getRadius());
        e.setX(pos[0]);
        e.setY(pos[1]);
    }

    private void faceToward(float tx, float ty) {
        float dx = tx - player.getX();
        float dy = ty - player.getY();
        float d = Math.max(0.01f, (float) Math.sqrt(dx * dx + dy * dy));
        player.setFacingX(dx / d);
        player.setFacingY(dy / d);
    }

    private void showBanner(String text, float sec) {
        this.bannerText = text;
        this.bannerTimer = sec;
    }

    private void addScreenShake(float amount) {
        shakeIntensity = Math.min(0.85f, Math.max(shakeIntensity, amount));
    }

    private float dist(float x1, float y1, float x2, float y2) {
        float dx = x2 - x1;
        float dy = y2 - y1;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }

    private float normalizeAngle(float rad) {
        while (rad > MathUtils.PI) rad -= MathUtils.PI2;
        while (rad < -MathUtils.PI) rad += MathUtils.PI2;
        return rad;
    }

    @Override
    public void dispose() {
        try {
            if (Gdx.input != null) Gdx.input.setInputProcessor(null);
            if (sceneManager != null) sceneManager.dispose();
            models.dispose();
            if (diffuseCubemap != null) diffuseCubemap.dispose();
            if (specularCubemap != null) specularCubemap.dispose();
            if (brdfLUT != null) brdfLUT.dispose();
            hudBatch.dispose();
            shapes.dispose();
        } catch (Exception ignored) {
        }
    }
}
