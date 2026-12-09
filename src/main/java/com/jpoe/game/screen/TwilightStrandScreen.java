package com.jpoe.game.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector3;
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
import com.jpoe.game.ui.CharacterSheetOverlay;
import com.jpoe.game.ui.InventoryOverlay;
import com.jpoe.game.ui.PassiveTreeOverlay;
import com.jpoe.game.ui.PoeHudRenderer;
import com.jpoe.game.world.ParticleSystem;
import com.jpoe.game.world.MapProp;
import com.jpoe.game.world.TwilightStrandMap;
import com.jpoe.service.AreaService;
import com.jpoe.service.ProgressionService;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Main playable vertical slice: Act I — The Twilight Strand.
 * Handles 2.5D depth-sorted rendering, ARPG click-to-move & combat,
 * Marauder skills (Heavy Strike, Cleave, Leap Slam), enemy packs,
 * Hillock two-phase boss fight, loot drops, flasks, and Lioneye's Watch exit.
 */
public class TwilightStrandScreen extends ScreenAdapter {

    private record RenderItem(float sortY, Runnable draw) {}

    private final JpoeGame game;
    private final GameBalanceProperties balance;
    private final SpriteBatch worldBatch = new SpriteBatch();
    private final SpriteBatch hudBatch = new SpriteBatch();
    private final ShapeRenderer shapes = new ShapeRenderer();
    private final OrthographicCamera worldCam = new OrthographicCamera();
    private final OrthographicCamera hudCam = new OrthographicCamera();
    private final Vector3 mouseWorld = new Vector3();
    private final GlyphLayout layout = new GlyphLayout();

    private final TwilightStrandMap map = new TwilightStrandMap();
    private final ParticleSystem particles = new ParticleSystem();
    private final PoeHudRenderer hudRenderer = new PoeHudRenderer();
    private final InventoryOverlay inventoryOverlay = new InventoryOverlay();
    private final CharacterSheetOverlay characterSheetOverlay = new CharacterSheetOverlay();
    private final PassiveTreeOverlay passiveTreeOverlay = new PassiveTreeOverlay();

    private final AreaService areaService;
    private final ProgressionService progressionService;

    private Player player;
    private final List<Enemy> enemies = new ArrayList<>();
    private final List<Projectile> projectiles = new ArrayList<>();
    private final List<GroundLoot> groundLoots = new ArrayList<>();
    private final List<RenderItem> renderQueue = new ArrayList<>();

    private Enemy hillock;
    private Enemy hoveredEnemy;
    private Enemy attackTarget;
    private GroundLoot targetLoot;
    private boolean pendingChestInteract;
    private boolean pendingGateInteract;

    // Atmosphere & juice
    private float stateTime;
    private float runDuration;
    private float hitStopTimer;
    private float shakeIntensity;
    private float lightningAlpha;
    private float nextLightningTime = 7.5f;
    private float emberTimer;
    private float bannerTimer;
    private String bannerText = "";

    // Run stats & state
    private int kills;
    private int totalDamageDealt;
    private boolean gateUnlocked;
    private boolean inventoryOpen;
    private boolean characterSheetOpen;
    private boolean passiveTreeOpen;
    private boolean paused;
    private boolean victory;
    private boolean runRecorded;

    public TwilightStrandScreen(JpoeGame game) {
        this.game = game;
        this.balance = game.getBalance();
        this.areaService = game.getAreaService();
        this.progressionService = game.getProgressionService();
        resetRun();
    }

    private void resetRun() {
        enemies.clear();
        projectiles.clear();
        groundLoots.clear();
        particles.clear();

        Item starterClub = game.getLootService().createStarterClub();
        player = new Player(balance, starterClub, 240f, 470f);
        player.getInventoryGrid().autoAdd(game.getLootService().createCurrency("Orb of Transmutation", "Upgrades a Normal item to Magic"));
        player.getInventoryGrid().autoAdd(game.getLootService().createCurrency("Scroll of Wisdom", "Identifies items in Wraeclast"));

        // Reset props
        if (map.getShipwreckChest() != null) {
            map.getShipwreckChest().setOpened(false);
        }

        // Drop a starter magic hatchet near the Dying Exile
        spawnGroundLoot(game.getLootService().createStarterBeachWeapon(), 325f, 495f, false);

        // 1. First iconic Hungry Corpse right next to the Dying Exile (drops Cleave Skill Gem!)
        Enemy firstZombie = new Enemy(EnemyType.HUNGRY_CORPSE, 445f, 465f, balance);
        firstZombie.setGuaranteedCleaveGem(true);
        enemies.add(firstZombie);

        // 2. Beach packs leading East toward the Shipwreck
        spawnEnemy(EnemyType.HUNGRY_CORPSE, 840f, 490f);
        spawnEnemy(EnemyType.HUNGRY_CORPSE, 920f, 545f);
        spawnEnemy(EnemyType.HUNGRY_CORPSE, 1020f, 430f);

        spawnEnemy(EnemyType.SAND_SPITTER, 1340f, 610f);
        spawnEnemy(EnemyType.HUNGRY_CORPSE, 1380f, 470f);
        spawnEnemy(EnemyType.HUNGRY_CORPSE, 1470f, 520f);

        // Guarding the Shipwreck Cache
        spawnEnemy(EnemyType.HUNGRY_CORPSE, 1770f, 490f);
        spawnEnemy(EnemyType.SAND_SPITTER, 1860f, 585f);

        // Mid-East stormy shoreline ambush
        spawnEnemy(EnemyType.HUNGRY_CORPSE, 2240f, 460f);
        spawnEnemy(EnemyType.HUNGRY_CORPSE, 2320f, 540f);
        spawnEnemy(EnemyType.SAND_SPITTER, 2420f, 420f);
        spawnEnemy(EnemyType.SAND_SPITTER, 2480f, 650f);

        // Final undead pack before Hillock's clearing
        spawnEnemy(EnemyType.HUNGRY_CORPSE, 2940f, 495f);
        spawnEnemy(EnemyType.HUNGRY_CORPSE, 3020f, 590f);
        spawnEnemy(EnemyType.HUNGRY_CORPSE, 3070f, 455f);
        spawnEnemy(EnemyType.SAND_SPITTER, 3180f, 550f);

        // Boss: Hillock, The Blacksmith guarding Lioneye's Watch Gate!
        hillock = new Enemy(EnemyType.HILLOCK, 3860f, 555f, balance);
        enemies.add(hillock);

        hoveredEnemy = null;
        attackTarget = null;
        targetLoot = null;
        pendingChestInteract = false;
        pendingGateInteract = false;
        gateUnlocked = false;
        inventoryOpen = false;
        passiveTreeOpen = false;
        paused = false;
        victory = false;
        runRecorded = false;
        runDuration = 0f;
        kills = 0;
        totalDamageDealt = 0;
        hitStopTimer = 0f;
        shakeIntensity = 0f;

        worldCam.position.set(player.getX() + 120f, player.getY() + 20f, 0f);
        showBanner("THE TWILIGHT STRAND  —  SLAY THE CORPSE FOR YOUR FIRST SKILL GEM", 4.6f);
    }

    private void spawnEnemy(EnemyType type, float x, float y) {
        Enemy enemy = new Enemy(type, x, y, balance);
        // Get current area based on player position or game state
        AreaDefinition currentArea = areaService.getCurrentArea();
        if (currentArea != null) {
            progressionService.scaleEnemy(enemy, MonsterRarity.NORMAL, currentArea, 1, ThreadLocalRandom.current());
        }
        enemies.add(enemy);
    }

    @Override
    public void show() {
        resize(Gdx.graphics.getWidth(), Gdx.graphics.getHeight());
        worldCam.position.set(player.getX() + 120f, player.getY() + 20f, 0f);
        worldCam.update();
        game.getAssets().getSounds().startAmbience();
    }

    @Override
    public void resize(int width, int height) {
        worldCam.setToOrtho(false, width, height);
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
            particles.update(dt * 0.5f);
        }

        if (bannerTimer > 0f) {
            bannerTimer = Math.max(0f, bannerTimer - dt);
        }
        if (lightningAlpha > 0f) {
            lightningAlpha = Math.max(0f, lightningAlpha - dt * 2.2f);
        } else if (stateTime >= nextLightningTime) {
            lightningAlpha = 0.28f;
            nextLightningTime = stateTime + MathUtils.random(11f, 22f);
        }

        renderWorld();
        renderHudAndOverlays();
    }

    private void handleGlobalHotkeys() {
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            if (hudRenderer.isSkillPickerOpen()) {
                hudRenderer.closeSkillPicker();
            } else if (passiveTreeOpen) {
                passiveTreeOpen = false;
            } else if (inventoryOpen || characterSheetOpen) {
                if (inventoryOpen) {
                    inventoryOverlay.cancelTransientState(player, dropped -> spawnGroundLoot(dropped, player.getX(), player.getY(), false));
                    inventoryOpen = false;
                }
                characterSheetOpen = false;
            } else if (!victory && player.isAlive()) {
                paused = !paused;
            } else {
                game.returnToTitle();
            }
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.P) && !paused && !victory && player.isAlive()) {
            hudRenderer.closeSkillPicker();
            passiveTreeOpen = !passiveTreeOpen;
            if (passiveTreeOpen) {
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
            if (characterSheetOpen) passiveTreeOpen = false;
        }
        if ((victory || !player.isAlive() || paused) && Gdx.input.isKeyJustPressed(Input.Keys.R)) {
            resetRun();
        }
        if (paused && Gdx.input.isKeyJustPressed(Input.Keys.M)) {
            game.returnToTitle();
        }
    }

    private void updateGame(float dt) {
        float mouseScreenX = Gdx.input.getX();
        float mouseScreenY = Gdx.graphics.getHeight() - Gdx.input.getY();
        mouseWorld.set(Gdx.input.getX(), Gdx.input.getY(), 0f);
        worldCam.unproject(mouseWorld);

        hoveredEnemy = findEnemyUnderCursor(mouseWorld.x, mouseWorld.y);

        // Input: Flasks
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1)) {
            if (player.useLifeFlask()) {
                game.getAssets().getSounds().play(game.getAssets().getSounds().getFlaskGulp(), 0.55f);
                particles.spawnSparkBurst(player.getX(), player.getY() + 12f, new Color(0.95f, 0.18f, 0.18f, 1f), 10, 80f);
            }
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_2)) {
            if (player.useManaFlask()) {
                game.getAssets().getSounds().play(game.getAssets().getSounds().getFlaskGulp(), 0.55f);
                particles.spawnSparkBurst(player.getX(), player.getY() + 12f, new Color(0.24f, 0.56f, 1f, 1f), 10, 80f);
            }
        }

        // Input: Skills (RMB, Q, W, E, R via assignable PoE Hotbar!)
        boolean mouseOverInv = inventoryOpen && (inventoryOverlay.isPointInside(mouseScreenX, mouseScreenY) || inventoryOverlay.isHoldingItem());
        boolean mouseOverChar = characterSheetOpen && characterSheetOverlay.isPointInside(mouseScreenX, mouseScreenY);
        boolean mouseBlockedByUi = mouseOverInv || mouseOverChar || hudRenderer.isSkillPickerOpen();

        if (inventoryOpen && Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT)) {
            if (inventoryOverlay.handleRightClick(mouseScreenX, mouseScreenY, player, game.getAssets())) {
                mouseBlockedByUi = true;
            }
        }
        if (hudRenderer.isSkillPickerOpen() && Gdx.input.isButtonJustPressed(Input.Buttons.RIGHT)) {
            hudRenderer.closeSkillPicker();
            mouseBlockedByUi = true;
        }

        if (!mouseBlockedByUi) {
            if (Gdx.input.isButtonPressed(Input.Buttons.RIGHT)) {
                castSlot2D(HotbarSlot.RMB, mouseWorld.x, mouseWorld.y);
            }
            if (Gdx.input.isKeyJustPressed(Input.Keys.Q) || Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) {
                castSlot2D(HotbarSlot.Q, mouseWorld.x, mouseWorld.y);
            }
            if (Gdx.input.isKeyJustPressed(Input.Keys.W)) {
                castSlot2D(HotbarSlot.W, mouseWorld.x, mouseWorld.y);
            }
            if (Gdx.input.isKeyJustPressed(Input.Keys.E)) {
                castSlot2D(HotbarSlot.E, mouseWorld.x, mouseWorld.y);
            }
            if (Gdx.input.isKeyJustPressed(Input.Keys.R)) {
                castSlot2D(HotbarSlot.R, mouseWorld.x, mouseWorld.y);
            }
        }

        // Input: Left Click (HUD Buttons -> Skill Bar -> Character Sheet -> Inventory -> World)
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
                // Handled by HUD skill bar / picker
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
                GroundLoot clickedLoot = findLootUnderScreenCursor(mouseScreenX, mouseScreenY);
                if (clickedLoot != null) {
                    targetLoot = clickedLoot;
                    attackTarget = null;
                    pendingChestInteract = false;
                    pendingGateInteract = false;
                    player.setMoveTargetX(clickedLoot.getX());
                    player.setMoveTargetY(clickedLoot.getY());
                    player.setHasMoveTarget(true);
                } else if (isCursorOnChest(mouseWorld.x, mouseWorld.y)) {
                    pendingChestInteract = true;
                    pendingGateInteract = false;
                    targetLoot = null;
                    attackTarget = null;
                    player.setMoveTargetX(map.getShipwreckChest().getX());
                    player.setMoveTargetY(map.getShipwreckChest().getY());
                    player.setHasMoveTarget(true);
                } else if (gateUnlocked && isCursorOnGate(mouseWorld.x, mouseWorld.y)) {
                    pendingGateInteract = true;
                    pendingChestInteract = false;
                    targetLoot = null;
                    attackTarget = null;
                    player.setMoveTargetX(map.getIronGate().getX() - 75f);
                    player.setMoveTargetY(map.getIronGate().getY());
                    player.setHasMoveTarget(true);
                } else if (hoveredEnemy != null) {
                    attackTarget = hoveredEnemy;
                    targetLoot = null;
                    pendingChestInteract = false;
                    pendingGateInteract = false;
                } else {
                    attackTarget = null;
                    targetLoot = null;
                    pendingChestInteract = false;
                    pendingGateInteract = false;
                    player.setMoveTargetX(mouseWorld.x);
                    player.setMoveTargetY(mouseWorld.y);
                    player.setHasMoveTarget(true);
                }
            }
        } else if (Gdx.input.isButtonPressed(Input.Buttons.LEFT) && !mouseBlockedByUi && targetLoot == null
                && !pendingChestInteract && !pendingGateInteract) {
            if (hoveredEnemy != null && attackTarget == null) {
                attackTarget = hoveredEnemy;
            } else if (attackTarget == null) {
                player.setMoveTargetX(mouseWorld.x);
                player.setMoveTargetY(mouseWorld.y);
                player.setHasMoveTarget(true);
            }
        }

        player.updateTimers(dt);
        updatePlayerMovementAndActions(dt);
        updateEnemies(dt);
        updateProjectiles(dt);
        updateGroundLoot(dt);
        particles.update(dt);

        // Ambient brazier embers
        emberTimer -= dt;
        if (emberTimer <= 0f) {
            emberTimer = 0.08f;
            for (MapProp p : map.getProps()) {
                if (p.getKind() == MapProp.Kind.BRAZIER && Math.abs(p.getX() - player.getX()) < 900f) {
                    particles.spawnEmber(p.getX(), p.getY());
                }
            }
        }

        updateCamera(dt);
    }

    private void updatePlayerMovementAndActions(float dt) {
        // Handle Leap Slam flight arc
        if (player.isLeaping()) {
            player.setLeapElapsed(player.getLeapElapsed() + dt);
            float t = MathUtils.clamp(player.getLeapElapsed() / player.getLeapDuration(), 0f, 1f);
            float nx = MathUtils.lerp(player.getLeapStartX(), player.getLeapTargetX(), t);
            float ny = MathUtils.lerp(player.getLeapStartY(), player.getLeapTargetY(), t);
            player.setX(nx);
            player.setY(ny);
            player.setLeapHeight(4f * t * (1f - t) * 145f);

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

        // Apply knockback damping
        if (Math.abs(player.getKnockVx()) > 1f || Math.abs(player.getKnockVy()) > 1f) {
            player.setX(player.getX() + player.getKnockVx() * dt);
            player.setY(player.getY() + player.getKnockVy() * dt);
            player.setKnockVx(player.getKnockVx() * (float) Math.pow(0.02, dt));
            player.setKnockVy(player.getKnockVy() * (float) Math.pow(0.02, dt));
        }

        // Check pending loot pickup
        if (targetLoot != null) {
            if (targetLoot.isPickedUp()) {
                targetLoot = null;
            } else if (dist(player.getX(), player.getY(), targetLoot.getX(), targetLoot.getY()) <= 68f) {
                pickupGroundLoot(targetLoot);
                targetLoot = null;
                player.setHasMoveTarget(false);
            }
        }

        // Check pending shipwreck chest open
        if (pendingChestInteract && map.getShipwreckChest() != null) {
            MapProp chest = map.getShipwreckChest();
            if (chest.isOpened()) {
                pendingChestInteract = false;
            } else if (dist(player.getX(), player.getY(), chest.getX(), chest.getY()) <= 95f) {
                openShipwreckChest(chest);
                pendingChestInteract = false;
                player.setHasMoveTarget(false);
            }
        }

        // Check pending Lioneye's Watch Gate entry
        if (pendingGateInteract && gateUnlocked) {
            MapProp gate = map.getIronGate();
            if (dist(player.getX(), player.getY(), gate.getX(), gate.getY()) <= 155f) {
                triggerVictory();
                return;
            }
        }

        // Check enemy attack target
        if (attackTarget != null) {
            if (!attackTarget.isAlive()) {
                attackTarget = null;
            } else {
                float d = dist(player.getX(), player.getY(), attackTarget.getX(), attackTarget.getY());
                float reach = balance.getSkills().getHeavyStrike().getRange() + attackTarget.getRadius();
                if (d <= reach) {
                    player.setHasMoveTarget(false);
                    faceToward(attackTarget.getX(), attackTarget.getY());
                    if (player.canUseSkill(SkillType.HEAVY_STRIKE)) {
                        executeHeavyStrike(attackTarget);
                    }
                } else {
                    player.setMoveTargetX(attackTarget.getX());
                    player.setMoveTargetY(attackTarget.getY());
                    player.setHasMoveTarget(true);
                }
            }
        }

        // Move toward target
        if (player.isHasMoveTarget()) {
            float dx = player.getMoveTargetX() - player.getX();
            float dy = player.getMoveTargetY() - player.getY();
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d < 6f) {
                player.setHasMoveTarget(false);
            } else {
                float speed = player.getTotalMoveSpeed();
                float step = Math.min(d, speed * dt);
                float nx = dx / d;
                float ny = dy / d;
                player.setX(player.getX() + nx * step);
                player.setY(player.getY() + ny * step);
                player.setFacingX(nx);
                player.setFacingY(ny);
                if (Math.abs(nx) > 0.08f) {
                    player.setFacingRight(nx > 0f);
                }
                player.setWalkCycle(player.getWalkCycle() + dt * 11f);
            }
        }

        float[] pos = {player.getX(), player.getY()};
        map.resolvePropCollisions(pos, player.getRadius());
        player.setX(pos[0]);
        player.setY(pos[1]);
    }

    private void executeHeavyStrike(Enemy target) {
        player.startCooldown(SkillType.HEAVY_STRIKE);
        faceToward(target.getX(), target.getY());
        game.getAssets().getSounds().play(game.getAssets().getSounds().getSwing(), 0.45f);

        float angDeg = MathUtils.atan2(player.getFacingY(), player.getFacingX()) * MathUtils.radiansToDegrees;
        particles.spawnSlashArc(player.getX(), player.getY(), angDeg, 68f, 82f, new Color(0.95f, 0.88f, 0.72f, 0.82f), 0.16f);

        DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, SkillType.HEAVY_STRIKE);
        applyDamageToEnemy(target, dmg, balance.getSkills().getHeavyStrike().getKnockback());
    }

    private void tryUseCleave(float aimX, float aimY) {
        if (!player.isSkillUnlocked(SkillType.CLEAVE)) return;
        if (!player.canUseSkill(SkillType.CLEAVE)) return;

        player.startCooldown(SkillType.CLEAVE);
        player.setHasMoveTarget(false);
        attackTarget = null;
        faceToward(aimX, aimY);

        var cfg = balance.getSkills().getCleave();
        float aimAngle = MathUtils.atan2(player.getFacingY(), player.getFacingX());
        float aimDeg = aimAngle * MathUtils.radiansToDegrees;

        game.getAssets().getSounds().play(game.getAssets().getSounds().getCleave(), 0.62f);
        particles.spawnSlashArc(player.getX(), player.getY(), aimDeg, cfg.getRange() * 0.92f, cfg.getArcDegrees(),
                new Color(1.0f, 0.24f, 0.12f, 0.95f), 0.24f);
        particles.spawnSlashArc(player.getX(), player.getY(), aimDeg, cfg.getRange() * 0.68f, cfg.getArcDegrees() * 0.85f,
                new Color(1.0f, 0.70f, 0.25f, 0.88f), 0.20f);

        float halfArcRad = (cfg.getArcDegrees() * 0.5f) * MathUtils.degreesToRadians;
        boolean hitAny = false;
        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;
            float dx = e.getX() - player.getX();
            float dy = e.getY() - player.getY();
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d <= cfg.getRange() + e.getRadius()) {
                float eAngle = MathUtils.atan2(dy, dx);
                float diff = Math.abs(normalizeAngle(eAngle - aimAngle));
                if (diff <= halfArcRad || d < e.getRadius() + 26f) {
                    DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, SkillType.CLEAVE);
                    applyDamageToEnemy(e, dmg, cfg.getKnockback());
                    hitAny = true;
                }
            }
        }
        if (hitAny) {
            addScreenShake(7f);
        }
    }

    private void tryUseLeapSlam(float aimX, float aimY) {
        if (!player.isSkillUnlocked(SkillType.LEAP_SLAM)) return;
        if (!player.canUseSkill(SkillType.LEAP_SLAM)) return;

        var cfg = balance.getSkills().getLeapSlam();
        float dx = aimX - player.getX();
        float dy = aimY - player.getY();
        float d = (float) Math.sqrt(dx * dx + dy * dy);
        float maxR = cfg.getMaxRange();
        float tx = aimX;
        float ty = aimY;
        if (d > maxR && d > 0.01f) {
            tx = player.getX() + (dx / d) * maxR;
            ty = player.getY() + (dy / d) * maxR;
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

        game.getAssets().getSounds().play(game.getAssets().getSounds().getLeapLaunch(), 0.55f);
        particles.spawnSparkBurst(player.getX(), player.getY(), new Color(0.85f, 0.72f, 0.52f, 0.8f), 10, 95f);
    }

    private void executeLeapSlamImpact() {
        var cfg = balance.getSkills().getLeapSlam();
        game.getAssets().getSounds().play(game.getAssets().getSounds().getLeapSlam(), 0.78f);
        addScreenShake(15f);

        particles.spawnShockwave(player.getX(), player.getY(), cfg.getImpactRadius() * 1.18f,
                new Color(1.0f, 0.58f, 0.18f, 0.95f), 0.36f);
        particles.spawnShockwave(player.getX(), player.getY(), cfg.getImpactRadius() * 0.72f,
                new Color(1.0f, 0.90f, 0.55f, 0.90f), 0.25f);
        particles.spawnSparkBurst(player.getX(), player.getY(), new Color(1f, 0.65f, 0.22f, 1f), 22, 195f);
        particles.addDecal(player.getX(), player.getY(), 46f, new Color(0.08f, 0.06f, 0.05f, 0.55f), 10f);

        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;
            float d = dist(player.getX(), player.getY(), e.getX(), e.getY());
            if (d <= cfg.getImpactRadius() + e.getRadius()) {
                DamageResult dmg = game.getCombatService().calculatePlayerDamage(player, SkillType.LEAP_SLAM);
                applyDamageToEnemy(e, dmg, cfg.getKnockback());
                e.setStunTimer(Math.max(e.getStunTimer(), e.isBoss() ? 0.22f : 0.65f));
            }
        }
    }

    private void applyDamageToEnemy(Enemy enemy, DamageResult dmg, float knockback) {
        float dx = enemy.getX() - player.getX();
        float dy = enemy.getY() - player.getY();
        float d = Math.max(1f, (float) Math.sqrt(dx * dx + dy * dy));
        float kbX = (dx / d) * knockback;
        float kbY = (dy / d) * knockback;

        enemy.applyDamage(dmg.amount(), kbX, kbY);
        player.applyLifeLeech(dmg.amount());
        totalDamageDealt += Math.round(dmg.amount());

        if (dmg.critical()) {
            game.getAssets().getSounds().play(game.getAssets().getSounds().getCritHit(), 0.65f);
            particles.spawnFloatingText(enemy.getX(), enemy.getY() + 18f,
                    Math.round(dmg.amount()) + "!", new Color(1f, 0.90f, 0.24f, 1f), 1.32f);
            particles.spawnSparkBurst(enemy.getX(), enemy.getY() + 16f, new Color(1f, 0.85f, 0.30f, 1f), 10, 150f);
            addScreenShake(8f);
            hitStopTimer = 0.032f;
        } else {
            game.getAssets().getSounds().play(game.getAssets().getSounds().getHitMeaty(), 0.55f);
            particles.spawnFloatingText(enemy.getX(), enemy.getY() + 12f,
                    String.valueOf(Math.round(dmg.amount())), Color.WHITE, 1.0f);
            addScreenShake(3.2f);
        }

        particles.spawnBloodBurst(enemy.getX(), enemy.getY(), dx / d, dy / d, dmg.critical() ? 14 : 8, dmg.critical());

        if (enemy.isBoss()) {
            player.addFlaskCharges(balance.getFlasks().getChargesOnBossHit());
        }

        // Check Hillock Phase 2 transition (pulls the greatsword from his chest!)
        if (enemy.isBoss() && enemy.isAlive() && enemy.getBossPhase() == 1
                && enemy.getLifeRatio() <= balance.getEnemies().getHillock().getPhase2Threshold()) {
            triggerHillockPhase2(enemy);
        }

        if (!enemy.isAlive()) {
            onEnemyKilled(enemy);
        }
    }

    private void triggerHillockPhase2(Enemy boss) {
        var cfg = balance.getEnemies().getHillock();
        boss.setBossPhase(2);
        boss.setWindingUpSlam(false);
        boss.setPhaseTransitionTimer(1.15f);
        boss.setMoveSpeed(cfg.getPhase2MoveSpeed());
        float heal = boss.getMaxLife() * cfg.getPhase2HealFraction();
        boss.setLife(Math.min(boss.getMaxLife(), boss.getLife() + heal));

        hitStopTimer = 0.065f;
        addScreenShake(18f);
        game.getAssets().getSounds().play(game.getAssets().getSounds().getHillockRoar(), 0.85f);
        particles.spawnShockwave(boss.getX(), boss.getY(), 190f, new Color(0.95f, 0.14f, 0.10f, 0.95f), 0.55f);
        particles.spawnFloatingText(boss.getX(), boss.getY() + 70f,
                "+" + Math.round(heal) + " RAGE!", new Color(1f, 0.35f, 0.25f, 1f), 1.35f);
        showBanner("HILLOCK PULLS THE GREATSWORD FROM HIS CHEST!", 3.8f);
    }

    private void onEnemyKilled(Enemy enemy) {
        kills++;
        player.addFlaskCharges(balance.getFlasks().getChargesOnNormalKill());
        particles.spawnBloodBurst(enemy.getX(), enemy.getY(), 0f, 1f, enemy.isBoss() ? 36 : 16, true);

        if (player.gainXp(enemy.getXpReward())) {
            game.getAssets().getSounds().play(game.getAssets().getSounds().getLevelUp(), 0.72f);
            particles.spawnShockwave(player.getX(), player.getY(), 150f, new Color(1f, 0.86f, 0.35f, 0.95f), 0.55f);
            particles.spawnSparkBurst(player.getX(), player.getY() + 18f, new Color(1f, 0.88f, 0.42f, 1f), 26, 175f);
            particles.spawnFloatingText(player.getX(), player.getY() + 52f,
                    "LEVEL " + player.getLevel() + "!", new Color(1f, 0.90f, 0.38f, 1f), 1.45f);
        }

        if (enemy.isGuaranteedCleaveGem()) {
            spawnGroundLoot(game.getLootService().createEssenceStone("volcanic_ember"), enemy.getX(), enemy.getY(), true);
            showBanner("ESSENCE STONE DROPPED! OPEN [I] TO SOCKET FOR LINK RESONANCES", 4.2f);
        } else if (enemy.isBoss()) {
            hitStopTimer = 0.09f;
            addScreenShake(22f);
            gateUnlocked = true;
            game.getAssets().getSounds().play(game.getAssets().getSounds().getGateOpen(), 0.80f);
            List<Item> bossLoot = game.getLootService().rollHillockLootExplosion();
            for (Item it : bossLoot) {
                spawnGroundLoot(it, enemy.getX(), enemy.getY(), true);
            }
            showBanner("HILLOCK SLAIN!  COLLECT YOUR LOOT & ENTER LIONEYE'S WATCH", 5.5f);
        } else {
            List<Item> drops = game.getLootService().rollNormalMobLoot(enemy.getType() == EnemyType.SAND_SPITTER);
            for (Item it : drops) {
                spawnGroundLoot(it, enemy.getX(), enemy.getY(), false);
            }
        }
    }

    private void openShipwreckChest(MapProp chest) {
        chest.setOpened(true);
        player.grantBonusPassivePoint();
        game.getAssets().getSounds().play(game.getAssets().getSounds().getLootRare(), 0.70f);
        particles.spawnSparkBurst(chest.getX(), chest.getY() + 14f, new Color(1f, 0.84f, 0.32f, 1f), 24, 160f);
        particles.spawnFloatingText(player.getX(), player.getY() + 45f, "+1 PASSIVE POINT!", new Color(0.35f, 0.96f, 0.85f, 1f), 1.25f);
        for (Item item : game.getLootService().rollShipwreckCacheLoot()) {
            spawnGroundLoot(item, chest.getX(), chest.getY(), true);
        }
        showBanner("SHIPWRECK CACHE!  +1 PASSIVE POINT [P]  &  [LEAP SLAM] GEM", 4.5f);
    }

    private void spawnGroundLoot(Item item, float x, float y, boolean highValue) {
        float ang = MathUtils.random(0f, MathUtils.PI2);
        float spd = MathUtils.random(55f, 135f);
        groundLoots.add(new GroundLoot(item, x, y, MathUtils.cos(ang) * spd, MathUtils.sin(ang) * spd * 0.65f));
        boolean rareSound = highValue
                || item.getRarity() == ItemRarity.RARE
                || item.getRarity() == ItemRarity.UNIQUE
                || item.getRarity() == ItemRarity.SKILL_GEM;
        game.getAssets().getSounds().play(
                rareSound ? game.getAssets().getSounds().getLootRare() : game.getAssets().getSounds().getLootDrop(),
                rareSound ? 0.58f : 0.40f);
    }

    private void pickupGroundLoot(GroundLoot gl) {
        gl.setPickedUp(true);
        String msg = player.pickupItem(gl.getItem());
        boolean isGem = gl.getItem().getRarity() == ItemRarity.SKILL_GEM;
        game.getAssets().getSounds().play(
                isGem ? game.getAssets().getSounds().getGemSocket() : game.getAssets().getSounds().getLootPickup(),
                0.65f);
        particles.spawnFloatingText(player.getX(), player.getY() + 34f, msg, gl.getItem().getRarity().getTextColor(), 1.05f);
        if (isGem) {
            particles.spawnShockwave(player.getX(), player.getY(), 110f, new Color(0.18f, 0.88f, 0.80f, 0.9f), 0.42f);
            showBanner(msg, 3.6f);
        }
    }

    private void updateEnemies(float dt) {
        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;

            if (e.getHitFlashTimer() > 0f) e.setHitFlashTimer(Math.max(0f, e.getHitFlashTimer() - dt));
            if (e.getAttackTimer() > 0f) e.setAttackTimer(Math.max(0f, e.getAttackTimer() - dt));
            if (e.getAttackAnimTimer() > 0f) e.setAttackAnimTimer(Math.max(0f, e.getAttackAnimTimer() - dt));
            if (e.getStunTimer() > 0f) {
                e.setStunTimer(Math.max(0f, e.getStunTimer() - dt));
            }

            // Apply knockback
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

            if (Math.abs(dx) > 4f) {
                e.setFacingRight(dx > 0f);
            }

            // Hillock Boss AI (Telegraphed Ground Slam + Phase 2 Shockwaves!)
            if (e.isBoss()) {
                updateHillockAI(e, dx, dy, d, dt);
                resolveEnemyBounds(e);
                continue;
            }

            // Normal Enemy AI
            if (e.getType() == EnemyType.SAND_SPITTER) {
                if (d > e.getAttackRange()) {
                    moveEnemyToward(e, dx, dy, d, dt);
                } else if (d < 120f) {
                    // Slight kite backward if player gets too close
                    moveEnemyToward(e, -dx, -dy, d, dt * 0.55f);
                }
                if (d <= e.getAttackRange() + 35f && e.getAttackTimer() <= 0f) {
                    fireSpitterAcid(e, dx, dy, d);
                }
            } else {
                // Hungry Corpse melee shamble
                if (d > e.getAttackRange()) {
                    moveEnemyToward(e, dx, dy, d, dt);
                } else if (e.getAttackTimer() <= 0f) {
                    performEnemyMeleeHit(e, 1f);
                }
            }

            resolveEnemyBounds(e);
        }

        // Soft separation between enemies so packs fan out nicely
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
                    float nx = dx / d;
                    float ny = dy / d;
                    if (!a.isBoss()) {
                        a.setX(a.getX() - nx * push);
                        a.setY(a.getY() - ny * push);
                    }
                    if (!b.isBoss()) {
                        b.setX(b.getX() + nx * push);
                        b.setY(b.getY() + ny * push);
                    }
                }
            }
        }
    }

    private void updateHillockAI(Enemy boss, float dx, float dy, float d, float dt) {
        var cfg = balance.getEnemies().getHillock();
        boss.setSlamCooldownTimer(Math.max(0f, boss.getSlamCooldownTimer() - dt));

        if (boss.isWindingUpSlam()) {
            boss.setSlamWindupTimer(boss.getSlamWindupTimer() - dt);
            if (boss.getSlamWindupTimer() <= 0f) {
                boss.setWindingUpSlam(false);
                boss.setAttackAnimTimer(0.35f);
                game.getAssets().getSounds().play(game.getAssets().getSounds().getHillockSlam(), 0.85f);
                addScreenShake(18f);

                float sx = boss.getSlamTargetX();
                float sy = boss.getSlamTargetY();
                particles.spawnShockwave(sx, sy, boss.getSlamRadius() * 1.15f, new Color(0.96f, 0.20f, 0.10f, 0.95f), 0.45f);
                particles.spawnSparkBurst(sx, sy, new Color(1f, 0.36f, 0.14f, 1f), 26, 210f);
                particles.addDecal(sx, sy, 58f, new Color(0.12f, 0.05f, 0.04f, 0.62f), 14f);

                if (dist(player.getX(), player.getY(), sx, sy) <= boss.getSlamRadius() + player.getRadius() && !player.isLeaping()) {
                    damagePlayer(boss.getMinDamage(), boss.getMaxDamage(), cfg.getSlamDamageMultiplier(), sx, sy, 220f);
                }

                // Phase 2 bonus: radial fiery crimson shockwave orbs!
                if (boss.getBossPhase() == 2) {
                    int count = 5;
                    float baseAng = MathUtils.atan2(player.getY() - sy, player.getX() - sx);
                    for (int i = -2; i <= 2; i++) {
                        float ang = baseAng + i * 0.26f;
                        projectiles.add(new Projectile(
                                sx, sy,
                                MathUtils.cos(ang) * 285f,
                                MathUtils.sin(ang) * 285f,
                                15f,
                                boss.getMinDamage() * 0.85f,
                                boss.getMaxDamage() * 0.85f,
                                1.6f,
                                new Color(1f, 0.24f, 0.12f, 1f)
                        ));
                    }
                }
            }
            return;
        }

        // Start telegraphed slam if in medium range and cooldown ready
        if (boss.getSlamCooldownTimer() <= 0f && d <= 230f) {
            boss.setWindingUpSlam(true);
            float windup = boss.getBossPhase() == 2 ? cfg.getSlamWindup() * 0.80f : cfg.getSlamWindup();
            boss.setSlamWindupTotal(windup);
            boss.setSlamWindupTimer(windup);
            boss.setSlamTargetX(player.getX());
            boss.setSlamTargetY(player.getY());
            boss.setSlamCooldownTimer(boss.getBossPhase() == 2 ? cfg.getSlamCooldown() * 0.72f : cfg.getSlamCooldown());
            return;
        }

        if (d > boss.getAttackRange()) {
            moveEnemyToward(boss, dx, dy, d, dt);
        } else if (boss.getAttackTimer() <= 0f) {
            performEnemyMeleeHit(boss, boss.getBossPhase() == 2 ? 1.25f : 1.0f);
        }
    }

    private void moveEnemyToward(Enemy e, float dx, float dy, float d, float dt) {
        if (d < 0.1f) return;
        e.setX(e.getX() + (dx / d) * e.getMoveSpeed() * dt);
        e.setY(e.getY() + (dy / d) * e.getMoveSpeed() * dt);
        e.setWalkCycle(e.getWalkCycle() + dt * (e.isBoss() ? 7.5f : 9.5f));
    }

    private void performEnemyMeleeHit(Enemy e, float multiplier) {
        e.setAttackTimer(e.getAttackCooldown());
        e.setAttackAnimTimer(0.24f);
        if (!player.isLeaping()) {
            damagePlayer(e.getMinDamage(), e.getMaxDamage(), multiplier, e.getX(), e.getY(), e.isBoss() ? 140f : 65f);
        }
    }

    private void fireSpitterAcid(Enemy e, float dx, float dy, float d) {
        e.setAttackTimer(e.getAttackCooldown());
        e.setAttackAnimTimer(0.25f);
        float spd = balance.getEnemies().getSandSpitter().getProjectileSpeed();
        float nx = dx / Math.max(1f, d);
        float ny = dy / Math.max(1f, d);
        projectiles.add(new Projectile(
                e.getX() + nx * 20f, e.getY() + ny * 14f,
                nx * spd, ny * spd,
                12f, e.getMinDamage(), e.getMaxDamage(),
                1.85f, new Color(0.45f, 0.96f, 0.25f, 1f)
        ));
        game.getAssets().getSounds().play(game.getAssets().getSounds().getSpitterShoot(), 0.42f);
    }

    private void damagePlayer(float minDmg, float maxDmg, float mult, float srcX, float srcY, float kb) {
        float finalDmg = game.getCombatService().calculateEnemyDamageToPlayer(minDmg, maxDmg, mult, player);
        player.takeDamage(finalDmg);
        game.getAssets().getSounds().play(game.getAssets().getSounds().getHitMeaty(), 0.55f);
        addScreenShake(7f);

        float dx = player.getX() - srcX;
        float dy = player.getY() - srcY;
        float d = Math.max(1f, (float) Math.sqrt(dx * dx + dy * dy));
        player.setKnockVx(player.getKnockVx() + (dx / d) * kb);
        player.setKnockVy(player.getKnockVy() + (dy / d) * kb);

        particles.spawnBloodBurst(player.getX(), player.getY(), dx / d, dy / d, 8, false);
        particles.spawnFloatingText(player.getX(), player.getY() + 26f,
                "-" + Math.round(finalDmg), new Color(1f, 0.26f, 0.24f, 1f), 1.1f);

        if (!player.isAlive() && !runRecorded) {
            runRecorded = true;
            game.getRunHistoryService().recordRun(RunRecord.of(false, runDuration, kills, player.getLevel(), totalDamageDealt));
        }
    }

    private void updateProjectiles(float dt) {
        Iterator<Projectile> it = projectiles.iterator();
        while (it.hasNext()) {
            Projectile p = it.next();
            p.setLifeTimer(p.getLifeTimer() - dt);
            if (p.getLifeTimer() <= 0f || !p.isAlive()) {
                it.remove();
                continue;
            }
            p.setX(p.getX() + p.getVx() * dt);
            p.setY(p.getY() + p.getVy() * dt);

            if (!player.isLeaping() && dist(p.getX(), p.getY(), player.getX(), player.getY()) <= p.getRadius() + player.getRadius()) {
                damagePlayer(p.getMinDamage(), p.getMaxDamage(), 1f, p.getX(), p.getY(), 55f);
                particles.spawnSparkBurst(p.getX(), p.getY(), p.getColor(), 10, 120f);
                it.remove();
            }
        }
    }

    private void updateGroundLoot(float dt) {
        for (GroundLoot gl : groundLoots) {
            if (!gl.isPickedUp()) {
                gl.update(dt);
                gl.setX(map.clampX(gl.getX(), 18f));
                gl.setY(map.clampY(gl.getX(), gl.getY(), 18f));
            }
        }
    }

    private void resolveEnemyBounds(Enemy e) {
        float[] pos = {e.getX(), e.getY()};
        map.resolvePropCollisions(pos, e.getRadius());
        e.setX(pos[0]);
        e.setY(pos[1]);
    }

    private void updateCamera(float dt) {
        float targetX = MathUtils.clamp(player.getX() + 65f, worldCam.viewportWidth * 0.45f,
                TwilightStrandMap.WORLD_WIDTH - worldCam.viewportWidth * 0.35f);
        float targetY = MathUtils.clamp(player.getY() + 18f, worldCam.viewportHeight * 0.42f,
                TwilightStrandMap.WORLD_HEIGHT - worldCam.viewportHeight * 0.38f);

        float lerp = 1f - (float) Math.pow(0.002, dt);
        float cx = MathUtils.lerp(worldCam.position.x, targetX, lerp);
        float cy = MathUtils.lerp(worldCam.position.y, targetY, lerp);

        if (shakeIntensity > 0.1f) {
            cx += MathUtils.random(-shakeIntensity, shakeIntensity);
            cy += MathUtils.random(-shakeIntensity, shakeIntensity);
            shakeIntensity = Math.max(0f, shakeIntensity - dt * 42f);
        }

        worldCam.position.set(cx, cy, 0f);
        worldCam.update();
    }

    private void renderWorld() {
        Gdx.gl.glClearColor(0.03f, 0.05f, 0.07f, 1f);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

        GameAssets assets = game.getAssets();
        worldBatch.setProjectionMatrix(worldCam.combined);
        worldBatch.begin();

        // 1. Terrain, animated waves, wet sand, cliff, ambient lights
        map.renderTerrain(worldBatch, assets, worldCam, stateTime);

        // 2. Ground decals & shockwaves
        particles.renderGroundDecalsAndWaves(worldBatch, assets);

        // 3. Hillock's telegraphed danger circle on the beach!
        if (hillock != null && hillock.isAlive() && hillock.isWindingUpSlam()) {
            renderSlamTelegraph(worldBatch, assets, hillock);
        }

        // 4. Move target ground indicator ring
        if (player.isHasMoveTarget() && attackTarget == null) {
            float pulse = 0.7f + 0.3f * MathUtils.sin(stateTime * 10f);
            worldBatch.setColor(0.88f, 0.80f, 0.56f, 0.45f * pulse);
            worldBatch.draw(assets.getRingTex(),
                    player.getMoveTargetX() - 18f, player.getMoveTargetY() - 13f, 36f, 26f);
            worldBatch.setColor(Color.WHITE);
        }

        // 5. Build 2.5D Y-sorted render queue (higher Y drawn first = behind!)
        renderQueue.clear();
        for (MapProp p : map.getProps()) {
            renderQueue.add(new RenderItem(p.getY(), () -> map.renderProp(worldBatch, assets, p, stateTime, gateUnlocked)));
        }
        for (GroundLoot gl : groundLoots) {
            if (!gl.isPickedUp()) {
                renderQueue.add(new RenderItem(gl.getY(), () -> renderGroundLootBeam(worldBatch, assets, gl)));
            }
        }
        for (Enemy e : enemies) {
            if (e.isAlive()) {
                renderQueue.add(new RenderItem(e.getY(), () -> renderEnemy(worldBatch, assets, e)));
            }
        }
        renderQueue.add(new RenderItem(player.getY(), () -> renderPlayer(worldBatch, assets)));

        renderQueue.sort(Comparator.comparingDouble(RenderItem::sortY).reversed());
        for (RenderItem item : renderQueue) {
            item.draw().run();
        }

        // 6. Projectiles
        worldBatch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        for (Projectile p : projectiles) {
            worldBatch.setColor(p.getColor());
            float sz = p.getRadius() * 2.8f;
            worldBatch.draw(assets.getAcidOrbTex(), p.getX() - sz * 0.5f, p.getY() + 20f - sz * 0.5f, sz, sz);
        }
        worldBatch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        worldBatch.setColor(Color.WHITE);

        // 7. Air VFX (slash arcs, blood, sparks), storm rain & floating combat numbers
        particles.renderAirEffects(worldBatch, assets);
        particles.renderRain(worldBatch, assets, worldCam);
        particles.renderFloatingTexts(worldBatch, assets);

        worldBatch.end();
    }

    private void renderSlamTelegraph(SpriteBatch batch, GameAssets assets, Enemy boss) {
        float progress = 1f - (boss.getSlamWindupTimer() / Math.max(0.01f, boss.getSlamWindupTotal()));
        float r = boss.getSlamRadius();
        float x = boss.getSlamTargetX();
        float y = boss.getSlamTargetY();

        batch.setColor(0.85f, 0.08f, 0.06f, 0.25f + 0.30f * progress);
        batch.draw(assets.getSoftGlowTex(), x - r, y - r * 0.72f, r * 2f, r * 1.44f);

        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.setColor(1f, 0.22f, 0.10f, 0.85f);
        batch.draw(assets.getRingTex(), x - r, y - r * 0.72f, r * 2f, r * 1.44f);
        float innerR = r * progress;
        batch.setColor(1f, 0.58f, 0.18f, 0.90f);
        batch.draw(assets.getRingTex(), x - innerR, y - innerR * 0.72f, innerR * 2f, innerR * 1.44f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);
    }

    private void renderGroundLootBeam(SpriteBatch batch, GameAssets assets, GroundLoot gl) {
        Color c = gl.getItem().getRarity().getTextColor();
        boolean beam = gl.getItem().getRarity() == ItemRarity.RARE
                || gl.getItem().getRarity() == ItemRarity.UNIQUE
                || gl.getItem().getRarity() == ItemRarity.SKILL_GEM;

        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.setColor(c.r, c.g, c.b, beam ? 0.55f : 0.32f);
        batch.draw(assets.getSoftGlowTex(), gl.getX() - 26f, gl.getY() - 18f, 52f, 36f);
        if (beam) {
            float flicker = 0.85f + 0.15f * MathUtils.sin(stateTime * 6f + gl.getX());
            batch.setColor(c.r, c.g, c.b, 0.36f * flicker);
            batch.draw(assets.getWhitePixel(), gl.getX() - 4f, gl.getY(), 8f, 155f);
            batch.setColor(1f, 1f, 1f, 0.45f * flicker);
            batch.draw(assets.getWhitePixel(), gl.getX() - 1.5f, gl.getY(), 3f, 145f);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        if (gl.getItem().getRarity() == ItemRarity.SKILL_GEM) {
            batch.setColor(Color.WHITE);
            batch.draw(assets.getRedGemTex(), gl.getX() - 12f, gl.getY() + gl.getZ() - 4f, 24f, 24f);
        }
        batch.setColor(Color.WHITE);
    }

    private void renderPlayer(SpriteBatch batch, GameAssets assets) {
        // Ground contact shadow shrinks slightly while leaping
        float shadowScale = MathUtils.clamp(1f - player.getLeapHeight() / 240f, 0.45f, 1f);
        batch.setColor(1f, 1f, 1f, 0.90f * shadowScale);
        batch.draw(assets.getShadowEllipseTex(),
                player.getX() - 38f * shadowScale, player.getY() - 16f * shadowScale,
                76f * shadowScale, 32f * shadowScale);

        // Subtle warm player hero rim-light on dark beach
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.setColor(0.85f, 0.62f, 0.35f, 0.16f);
        batch.draw(assets.getSoftGlowTex(), player.getX() - 75f, player.getY() - 52f, 150f, 104f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

        Texture tex = assets.getMarauderTex();
        float drawW = 82f;
        float drawH = 124f;
        float bob = player.isHasMoveTarget() ? Math.abs(MathUtils.sin(player.getWalkCycle())) * 6f : MathUtils.sin(stateTime * 2.5f) * 1.8f;
        float tilt = 0f;
        if (player.getAttackAnimTimer() > 0f) {
            float swingFrac = player.getAttackAnimTimer() / player.getAttackAnimDuration();
            tilt = (player.isFacingRight() ? -16f : 16f) * MathUtils.sin(swingFrac * MathUtils.PI);
        } else if (player.isHasMoveTarget()) {
            tilt = MathUtils.sin(player.getWalkCycle()) * 4f;
        }

        if (!player.isAlive()) {
            batch.setColor(0.55f, 0.18f, 0.18f, 0.85f);
            tilt = 82f;
        } else if (player.getHitFlashTimer() > 0f) {
            batch.setColor(1f, 0.45f, 0.45f, 1f);
        } else {
            batch.setColor(Color.WHITE);
        }

        boolean flipX = player.isFacingRight();
        batch.draw(tex,
                player.getX() - drawW * 0.5f,
                player.getY() - 12f + bob + player.getLeapHeight(),
                drawW * 0.5f, 18f,
                drawW, drawH,
                1f, 1f, tilt,
                0, 0, tex.getWidth(), tex.getHeight(),
                flipX, false);
        batch.setColor(Color.WHITE);
    }

    private void renderEnemy(SpriteBatch batch, GameAssets assets, Enemy e) {
        Texture tex = switch (e.getType()) {
            case HUNGRY_CORPSE -> assets.getZombieTex();
            case SAND_SPITTER -> assets.getSpitterTex();
            case HILLOCK -> assets.getHillockTex();
        };

        float drawW = switch (e.getType()) {
            case HUNGRY_CORPSE -> 92f;
            case SAND_SPITTER -> 96f;
            case HILLOCK -> 190f;
        };
        float drawH = switch (e.getType()) {
            case HUNGRY_CORPSE -> 102f;
            case SAND_SPITTER -> 82f;
            case HILLOCK -> 206f;
        };

        // Ground shadow
        float shW = drawW * 0.72f;
        float shH = drawW * 0.30f;
        batch.setColor(1f, 1f, 1f, 0.9f);
        batch.draw(assets.getShadowEllipseTex(), e.getX() - shW * 0.5f, e.getY() - shH * 0.5f, shW, shH);

        // Boss Phase 2 crimson rage aura
        if (e.isBoss() && e.getBossPhase() == 2) {
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            float pulse = 0.78f + 0.22f * MathUtils.sin(stateTime * 8f);
            batch.setColor(0.95f, 0.16f, 0.08f, 0.42f * pulse);
            batch.draw(assets.getSoftGlowTex(), e.getX() - 120f, e.getY() - 60f, 240f, 180f);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }

        // Hover ring highlight
        if (e == hoveredEnemy) {
            batch.setColor(1f, 0.25f, 0.18f, 0.75f);
            batch.draw(assets.getRingTex(), e.getX() - e.getRadius() * 1.4f, e.getY() - e.getRadius() * 0.95f,
                    e.getRadius() * 2.8f, e.getRadius() * 1.9f);
        }

        float bob = Math.abs(MathUtils.sin(e.getWalkCycle())) * (e.isBoss() ? 7f : 4.5f);
        float tilt = e.getAttackAnimTimer() > 0f
                ? (e.isFacingRight() ? -14f : 14f) * (e.getAttackAnimTimer() / 0.24f)
                : MathUtils.sin(e.getWalkCycle()) * 3.5f;

        if (e.getHitFlashTimer() > 0f) {
            batch.setColor(1.0f, 0.82f, 0.82f, 1f);
        } else if (e.isBoss() && e.getBossPhase() == 2) {
            batch.setColor(1.0f, 0.74f, 0.68f, 1f);
        } else {
            batch.setColor(0.94f, 0.94f, 0.94f, 1f);
        }

        // Zombie & Spitter art faces left by default; Hillock faces right by default
        boolean defaultFacesRight = e.isBoss();
        boolean flipX = defaultFacesRight != e.isFacingRight();

        batch.draw(tex,
                e.getX() - drawW * 0.5f,
                e.getY() - 10f + bob,
                drawW * 0.5f, 16f,
                drawW, drawH,
                1f, 1f, tilt,
                0, 0, tex.getWidth(), tex.getHeight(),
                flipX, false);

        // Overhead mini health bar for damaged normal mobs
        if (!e.isBoss() && e.getLife() < e.getMaxLife()) {
            float bw = 48f;
            float bh = 5f;
            float bx = e.getX() - bw * 0.5f;
            float by = e.getY() + drawH - 6f;
            batch.setColor(0.06f, 0.04f, 0.04f, 0.88f);
            batch.draw(assets.getWhitePixel(), bx - 1f, by - 1f, bw + 2f, bh + 2f);
            batch.setColor(0.84f, 0.14f, 0.14f, 1f);
            batch.draw(assets.getWhitePixel(), bx, by, bw * e.getLifeRatio(), bh);
        }
        batch.setColor(Color.WHITE);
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

        // Subtle atmospheric storm edge vignette & lightning flash
        renderScreenAtmosphere(hudBatch, assets, sw, sh);

        // Ground loot clickable plates
        hudRenderer.renderGroundLootLabels(hudBatch, assets, worldCam, groundLoots, mouseScreenX, mouseScreenY);

        // World prompt labels for Shipwreck Chest & Unlocked Gate
        renderWorldPrompts(hudBatch, assets);

        // Core PoE HUD (Globes, Flasks, Skills, XP, Boss Bar, Quest, Minimap)
        float bannerAlpha = MathUtils.clamp(bannerTimer, 0f, 1f);
        hudRenderer.renderHud(hudBatch, shapes, assets, balance, player, hillock, hoveredEnemy,
                map, enemies, gateUnlocked, currentQuestText(), bannerText, bannerAlpha, stateTime);

        // Character Sheet [C], Inventory [I] & Passive Skill Tree [P]
        if (characterSheetOpen) {
            characterSheetOverlay.render(hudBatch, assets, player, game.getCombatService(), mouseScreenX, mouseScreenY);
        }
        if (inventoryOpen) {
            inventoryOverlay.render(hudBatch, assets, player, mouseScreenX, mouseScreenY);
        }
        if (passiveTreeOpen) {
            passiveTreeOverlay.render(hudBatch, shapes, assets, player, game.getPassiveTreeService(), mouseScreenX, mouseScreenY, stateTime);
        }

        // End/Pause overlays
        if (victory) {
            renderOverlayDialog(hudBatch, assets, sw, sh,
                    "LIONEYE'S WATCH REACHED",
                    new Color(0.95f, 0.80f, 0.40f, 1f),
                    String.format("Hillock has fallen and the gate stands open.\nTime: %.1fs   |   Foes Slain: %d   |   Level: %d   |   Damage Dealt: %d",
                            runDuration, kills, player.getLevel(), totalDamageDealt),
                    "Press [R] to Play Again   |   Press [ESC] for Title Screen");
        } else if (!player.isAlive()) {
            renderOverlayDialog(hudBatch, assets, sw, sh,
                    "YOU HAVE DIED",
                    new Color(0.88f, 0.16f, 0.14f, 1f),
                    String.format("Wraeclast claims another exile.\nTime Survived: %.1fs   |   Foes Slain: %d", runDuration, kills),
                    "Press [R] to Wash Ashore Again   |   Press [ESC] for Title Screen");
        } else if (paused) {
            renderOverlayDialog(hudBatch, assets, sw, sh,
                    "PAUSED",
                    new Color(0.90f, 0.82f, 0.62f, 1f),
                    "LMB: Move / Attack / Loot   |   RMB: Cleave   |   Q / Space: Leap Slam\n1 / 2: Life & Mana Flasks   |   I: Inventory & Gem Sockets",
                    "Press [ESC] to Resume   |   [R] Restart   |   [M] Title Screen");
        }

        hudBatch.end();
    }

    private void renderScreenAtmosphere(SpriteBatch batch, GameAssets assets, float sw, float sh) {
        // Dark gothic edge framing
        batch.setColor(0f, 0f, 0.02f, 0.34f);
        batch.draw(assets.getWhitePixel(), 0, sh - 70f, sw, 70f);
        batch.draw(assets.getWhitePixel(), 0, 0, sw, 52f);
        batch.draw(assets.getWhitePixel(), 0, 0, 48f, sh);
        batch.draw(assets.getWhitePixel(), sw - 48f, 0, 48f, sh);

        // Low-life crimson screen edge pulse!
        float lifeFrac = player.getLife() / Math.max(1f, player.getMaxLife());
        if (lifeFrac < 0.35f && player.isAlive()) {
            float pulse = (0.35f - lifeFrac) * (0.65f + 0.35f * MathUtils.sin(stateTime * 7f));
            batch.setColor(0.75f, 0.04f, 0.04f, pulse);
            batch.draw(assets.getWhitePixel(), 0, 0, sw, 26f);
            batch.draw(assets.getWhitePixel(), 0, sh - 26f, sw, 26f);
            batch.draw(assets.getWhitePixel(), 0, 0, 26f, sh);
            batch.draw(assets.getWhitePixel(), sw - 26f, 0, 26f, sh);
        }

        // Distant storm lightning flash
        if (lightningAlpha > 0.01f) {
            batch.setColor(0.78f, 0.88f, 1f, lightningAlpha);
            batch.draw(assets.getWhitePixel(), 0, 0, sw, sh);
        }
        batch.setColor(Color.WHITE);
    }

    private void renderWorldPrompts(SpriteBatch batch, GameAssets assets) {
        BitmapFont small = assets.getSmallFont();
        MapProp chest = map.getShipwreckChest();
        if (chest != null && !chest.isOpened() && dist(player.getX(), player.getY(), chest.getX(), chest.getY()) < 520f) {
            Vector3 p = worldCam.project(new Vector3(chest.getX(), chest.getY() + 68f, 0f));
            drawWorldBadge(batch, assets, small, "Shipwreck Cache [Click]", p.x, p.y, new Color(0.98f, 0.84f, 0.36f, 1f));
        }

        MapProp gate = map.getIronGate();
        if (gate != null && dist(player.getX(), player.getY(), gate.getX(), gate.getY()) < 650f) {
            Vector3 p = worldCam.project(new Vector3(gate.getX(), gate.getY() + 210f, 0f));
            String txt = gateUnlocked ? "Enter Lioneye's Watch [Click]" : "Lioneye's Watch (Locked — Slay Hillock)";
            Color c = gateUnlocked ? new Color(1f, 0.88f, 0.36f, 1f) : new Color(0.76f, 0.72f, 0.68f, 0.9f);
            drawWorldBadge(batch, assets, small, txt, p.x, p.y, c);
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

        float w = 640f;
        float h = 250f;
        float x = (sw - w) * 0.5f;
        float y = (sh - h) * 0.5f;
        batch.setColor(0.06f, 0.055f, 0.055f, 0.96f);
        batch.draw(assets.getWhitePixel(), x, y, w, h);
        batch.setColor(titleColor);
        batch.draw(assets.getWhitePixel(), x, y, w, 2f);
        batch.draw(assets.getWhitePixel(), x, y + h - 2f, w, 2f);
        batch.draw(assets.getWhitePixel(), x, y, 2f, h);
        batch.draw(assets.getWhitePixel(), x + w - 2f, y, 2f, h);

        drawCentered(batch, assets.getTitleFont(), title, sw * 0.5f, y + h - 32f, titleColor);

        String[] lines = body.split("\n");
        float ly = y + h - 110f;
        for (String line : lines) {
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

    private void triggerVictory() {
        victory = true;
        if (!runRecorded) {
            runRecorded = true;
            game.getRunHistoryService().recordRun(RunRecord.of(true, runDuration, kills, player.getLevel(), totalDamageDealt));
        }
        game.getAssets().getSounds().play(game.getAssets().getSounds().getLevelUp(), 0.8f);
    }

    private String currentQuestText() {
        if (!player.isSkillUnlocked(SkillType.CLEAVE)) {
            return "Slay the Hungry Corpse & socket Cleave [RMB]";
        }
        if (map.getShipwreckChest() != null && !map.getShipwreckChest().isOpened()) {
            return "Explore East to the Shipwreck Cache (Leap Slam)";
        }
        if (!gateUnlocked) {
            return "Defeat Hillock, The Blacksmith at the eastern gate";
        }
        return "Enter the open Iron Gate to Lioneye's Watch!";
    }

    private Enemy findEnemyUnderCursor(float wx, float wy) {
        Enemy best = null;
        float bestDist = Float.MAX_VALUE;
        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;
            float hitH = e.isBoss() ? 130f : 72f;
            float hitR = e.getRadius() * 1.45f;
            float dx = wx - e.getX();
            float dy = wy - (e.getY() + hitH * 0.42f);
            float d = (float) Math.sqrt(dx * dx + dy * dy);
            if (d <= hitR + 18f && d < bestDist) {
                bestDist = d;
                best = e;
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
        return chest != null && !chest.isOpened() && dist(wx, wy, chest.getX(), chest.getY() + 22f) < 54f;
    }

    private boolean isCursorOnGate(float wx, float wy) {
        MapProp gate = map.getIronGate();
        return gate != null && dist(wx, wy, gate.getX(), gate.getY() + 90f) < 125f;
    }

    private void castSlot2D(HotbarSlot slot, float aimX, float aimY) {
        SkillType bound = player.getBoundSkill(slot);
        if (bound == SkillType.CLEAVE) {
            tryUseCleave(aimX, aimY);
        } else if (bound == SkillType.LEAP_SLAM) {
            tryUseLeapSlam(aimX, aimY);
        } else if ((bound == SkillType.HEAVY_STRIKE || bound == SkillType.BASIC_ATTACK) && hoveredEnemy != null) {
            attackTarget = hoveredEnemy;
        }
    }

    private void faceToward(float tx, float ty) {
        float dx = tx - player.getX();
        float dy = ty - player.getY();
        float d = Math.max(0.01f, (float) Math.sqrt(dx * dx + dy * dy));
        player.setFacingX(dx / d);
        player.setFacingY(dy / d);
        if (Math.abs(dx) > 2f) {
            player.setFacingRight(dx > 0f);
        }
    }

    private void showBanner(String text, float seconds) {
        this.bannerText = text;
        this.bannerTimer = seconds;
    }

    private void addScreenShake(float amount) {
        shakeIntensity = Math.min(24f, Math.max(shakeIntensity, amount));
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
        worldBatch.dispose();
        hudBatch.dispose();
        shapes.dispose();
    }
}
