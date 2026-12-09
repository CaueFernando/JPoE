package com.jpoe.game.assets;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.utils.Disposable;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Loads dark-fantasy textures from assets/textures/ (easy to swap with custom
 * Hugging Face / AI models) and creates crisp procedural textures & fonts.
 */
@Slf4j
@Getter
public class GameAssets implements Disposable {

    private final List<Texture> managedTextures = new ArrayList<>();
    private final List<BitmapFont> managedFonts = new ArrayList<>();
    private final Map<String, Texture> dynamicIconCache = new HashMap<>();

    // Character & monster sprites
    private Texture marauderTex;
    private Texture zombieTex;
    private Texture spitterTex;
    private Texture hillockTex;
    private Texture dyingExileTex;

    // Terrain & props
    private Texture sandTileTex;
    private Texture shipwreckTex;
    private Texture ironGateTex;
    private Texture rockTex;
    private Texture brazierTex;
    private Texture chestTex;

    // VFX & UI primitives
    private Texture whitePixel;
    private Texture softGlowTex;
    private Texture shadowEllipseTex;
    private Texture ringTex;
    private Texture acidOrbTex;
    private Texture hudGlobeFrameTex;
    private Texture hudGlobeGlassTex;
    private Texture hudStoneBgTex;
    private Texture hudVignetteTex;
    private Texture hudBottomOrnateTex;
    private Texture hudTopRightOrnateTex;
    private Texture hudInvCrestTex;
    private Texture titleLogoTex;
    private Texture lanLobbyBgTex;
    private Texture charCreationBgTex;

    // Item & Skill icons
    private Texture redGemTex;
    private Texture greenGemTex;
    private Texture blueGemTex;
    private Texture supportRedTex;
    private Texture supportGreenTex;
    private Texture supportBlueTex;
    private Texture lifeFlaskTex;
    private Texture manaFlaskTex;
    private Texture cleaveIconTex;
    private Texture leapSlamIconTex;
    private Texture heavyStrikeIconTex;
    private Texture groundSlamIconTex;
    private Texture dashIconTex;
    private Texture fireboltIconTex;
    private Texture frostboltIconTex;
    private Texture sparksIconTex;
    private Texture chainLightningIconTex;
    private Texture basicAttackIconTex;
    private Texture moveOnlyIconTex;
    private Texture iconClubTex;
    private Texture iconAxeTex;
    private Texture iconBattleaxeTex;
    private Texture iconCleaverTex;
    private Texture iconSwordTex;
    private Texture iconClubUniqueTex;
    private Texture iconAxeUniqueTex;
    private Texture iconBattleaxeUniqueTex;
    private Texture iconCleaverUniqueTex;
    private Texture iconSwordUniqueTex;
    private Texture iconArmorTex;
    private Texture iconArmorLeatherTex;
    private Texture iconArmorChainTex;
    private Texture iconArmorPlateTex;
    private Texture iconArmorProfaneTex;
    private Texture iconArmorElvenTex;
    private Texture iconRingTex;
    private Texture iconScrollTex;
    private Texture iconScrollPortalTex;
    private Texture iconOrbTransTex;
    private Texture iconOrbAugTex;
    private Texture iconOrbAlchTex;
    private Texture iconOrbAltTex;
    private Texture iconOrbDivineTex;
    private Texture iconOrbCorruptionTex;
    private Texture iconOrbChaosTex;
    private Texture iconOrbChromTex;
    private Texture iconOrbFusingTex;
    private Texture iconOrbJewellerTex;

    // Fonts
    private BitmapFont titleFont;
    private BitmapFont headingFont;
    private BitmapFont uiFont;
    private BitmapFont smallFont;
    private BitmapFont damageFont;

    private ProceduralSoundBank sounds;

    public void load() {
        whitePixel = track(createSolidPixel());
        softGlowTex = track(createRadialGlow(128, 1f, 1f, 1f));
        shadowEllipseTex = track(createShadowEllipse(96, 48));
        ringTex = track(createRingTexture(128, 0.78f, 0.96f));
        acidOrbTex = track(createAcidOrb(48));

        // Load external PNG assets (with procedural fallback if user removes a file)
        marauderTex = loadExternalOrFallback("assets/textures/marauder.png", () -> createPlaceholderHero(96, new Color(0.75f, 0.30f, 0.20f, 1f)));
        zombieTex = loadExternalOrFallback("assets/textures/zombie.png", () -> createPlaceholderHero(88, new Color(0.42f, 0.52f, 0.38f, 1f)));
        spitterTex = loadExternalOrFallback("assets/textures/spitter.png", () -> createPlaceholderHero(84, new Color(0.32f, 0.58f, 0.42f, 1f)));
        hillockTex = loadExternalOrFallback("assets/textures/hillock.png", () -> createPlaceholderHero(148, new Color(0.55f, 0.22f, 0.22f, 1f)));
        sandTileTex = loadExternalOrFallback("assets/textures/sand_tile.png", this::createProceduralSandTile);
        sandTileTex.setWrap(Texture.TextureWrap.Repeat, Texture.TextureWrap.Repeat);

        shipwreckTex = loadExternalOrFallback("assets/textures/shipwreck.png", this::createShipwreckFallback);
        ironGateTex = loadExternalOrFallback("assets/textures/iron_gate.png", this::createIronGateFallback);

        // Procedural dark-fantasy props
        dyingExileTex = track(createDyingExileTexture());
        rockTex = track(createCoastalRockTexture());
        brazierTex = track(createBrazierTexture());
        chestTex = track(createChestTexture());

        // High-res Gothic HUD frames & Item/Skill icons (swappable PNGs in assets/textures/ui & icons)
        hudGlobeFrameTex = loadExternalOrFallback("assets/textures/ui/hud_globe_frame.png", () -> createRingTexture(128, 0.85f, 0.98f));
        hudGlobeGlassTex = loadExternalOrFallback("assets/textures/ui/hud_globe_glass.png", () -> createRadialGlow(128, 1f, 1f, 1f));
        hudStoneBgTex = loadExternalOrFallback("assets/textures/ui/hud_stone_bg.png", this::createSolidPixel);
        hudVignetteTex = loadExternalOrFallback("assets/textures/ui/hud_vignette.png", () -> createRadialGlow(128, 0f, 0f, 0f));
        hudBottomOrnateTex = loadExternalOrFallback("assets/textures/ui/hud_bottom_ornate.png", this::createSolidPixel);
        hudTopRightOrnateTex = loadExternalOrFallback("assets/textures/ui/hud_topright_ornate.png", this::createSolidPixel);
        hudInvCrestTex = loadExternalOrFallback("assets/textures/ui/hud_inv_crest.png", this::createSolidPixel);
        titleLogoTex = loadExternalOrFallback("assets/textures/ui/title_logo_jpoe.png", this::createSolidPixel);
        lanLobbyBgTex = loadExternalOrFallback("assets/textures/ui/bg_lan_lobby.jpg", this::createProceduralSandTile);
        charCreationBgTex = loadExternalOrFallback("assets/textures/ui/bg_char_creation.jpg", this::createProceduralSandTile);

        redGemTex = loadExternalOrFallback("assets/textures/icons/icon_gem_red.png", this::createGemTexture);
        greenGemTex = loadExternalOrFallback("assets/textures/icons/icon_gem_green.png", this::createGemTexture);
        blueGemTex = loadExternalOrFallback("assets/textures/icons/icon_gem_blue.png", this::createGemTexture);
        supportRedTex = loadExternalOrFallback("assets/textures/icons/icon_support_red.png", this::createGemTexture);
        supportGreenTex = loadExternalOrFallback("assets/textures/icons/icon_support_green.png", this::createGemTexture);
        supportBlueTex = loadExternalOrFallback("assets/textures/icons/icon_support_blue.png", this::createGemTexture);
        lifeFlaskTex = loadExternalOrFallback("assets/textures/icons/flask_life.png", () -> createFlaskTexture(new Color(0.82f, 0.12f, 0.14f, 1f)));
        manaFlaskTex = loadExternalOrFallback("assets/textures/icons/flask_mana.png", () -> createFlaskTexture(new Color(0.14f, 0.38f, 0.88f, 1f)));
        heavyStrikeIconTex = loadExternalOrFallback("assets/textures/icons/skill_heavy_strike.png", () -> createSkillIcon(new Color(0.70f, 0.42f, 0.22f, 1f), 0));
        cleaveIconTex = loadExternalOrFallback("assets/textures/icons/skill_cleave.png", () -> createSkillIcon(new Color(0.90f, 0.20f, 0.16f, 1f), 1));
        leapSlamIconTex = loadExternalOrFallback("assets/textures/icons/skill_leap_slam.png", () -> createSkillIcon(new Color(0.92f, 0.52f, 0.14f, 1f), 2));
        groundSlamIconTex = loadExternalOrFallback("assets/textures/icons/skill_ground_slam.png", () -> createSkillIcon(new Color(0.88f, 0.34f, 0.16f, 1f), 2));
        dashIconTex = loadExternalOrFallback("assets/textures/icons/skill_dash.png", () -> createSkillIcon(new Color(0.94f, 0.46f, 0.16f, 1f), 1));
        fireboltIconTex = loadExternalOrFallback("assets/textures/icons/skill_firebolt.png", () -> createSkillIcon(new Color(0.96f, 0.38f, 0.10f, 1f), 1));
        frostboltIconTex = loadExternalOrFallback("assets/textures/icons/skill_frostbolt.png", () -> createSkillIcon(new Color(0.24f, 0.72f, 0.98f, 1f), 1));
        sparksIconTex = loadExternalOrFallback("assets/textures/icons/skill_sparks.png", () -> createSkillIcon(new Color(0.38f, 0.58f, 1.0f, 1f), 2));
        chainLightningIconTex = loadExternalOrFallback("assets/textures/icons/skill_chain_lightning.png", () -> createSkillIcon(new Color(0.50f, 0.78f, 1.0f, 1f), 2));
        basicAttackIconTex = loadExternalOrFallback("assets/textures/icons/skill_basic.png", () -> createSkillIcon(new Color(0.55f, 0.52f, 0.48f, 1f), 0));
        moveOnlyIconTex = loadExternalOrFallback("assets/textures/icons/skill_move.png", () -> createSkillIcon(new Color(0.45f, 0.54f, 0.62f, 1f), 2));

        iconClubTex = loadExternalOrFallback("assets/textures/icons/icon_club.png", () -> createSkillIcon(new Color(0.54f, 0.36f, 0.22f, 1f), 0));
        iconAxeTex = loadExternalOrFallback("assets/textures/icons/icon_axe.png", () -> createSkillIcon(new Color(0.65f, 0.42f, 0.28f, 1f), 0));
        iconBattleaxeTex = loadExternalOrFallback("assets/textures/icons/icon_battleaxe.png", () -> iconAxeTex);
        iconCleaverTex = loadExternalOrFallback("assets/textures/icons/icon_cleaver.png", () -> createSkillIcon(new Color(0.70f, 0.32f, 0.26f, 1f), 0));
        iconSwordTex = loadExternalOrFallback("assets/textures/icons/icon_sword.png", () -> createSkillIcon(new Color(0.92f, 0.34f, 0.18f, 1f), 0));
        iconClubUniqueTex = loadExternalOrFallback("assets/textures/icons/icon_club_unique.png", () -> iconClubTex);
        iconAxeUniqueTex = loadExternalOrFallback("assets/textures/icons/icon_axe_unique.png", () -> iconAxeTex);
        iconBattleaxeUniqueTex = loadExternalOrFallback("assets/textures/icons/icon_battleaxe_unique.png", () -> iconBattleaxeTex);
        iconCleaverUniqueTex = loadExternalOrFallback("assets/textures/icons/icon_cleaver_unique.png", () -> iconCleaverTex);
        iconSwordUniqueTex = loadExternalOrFallback("assets/textures/icons/icon_sword_unique.png", () -> iconSwordTex);
        iconArmorTex = loadExternalOrFallback("assets/textures/icons/icon_armor.png", () -> createSkillIcon(new Color(0.50f, 0.52f, 0.58f, 1f), 1));
        iconArmorLeatherTex = loadExternalOrFallback("assets/textures/icons/icon_armor_leather.png", () -> iconArmorTex);
        iconArmorChainTex = loadExternalOrFallback("assets/textures/icons/icon_armor_chain.png", () -> iconArmorTex);
        iconArmorPlateTex = loadExternalOrFallback("assets/textures/icons/icon_armor_plate.png", () -> iconArmorTex);
        iconArmorProfaneTex = loadExternalOrFallback("assets/textures/icons/icon_armor_profane.png", () -> iconArmorTex);
        iconArmorElvenTex = loadExternalOrFallback("assets/textures/icons/icon_armor_elven.png", () -> iconArmorTex);
        iconRingTex = loadExternalOrFallback("assets/textures/icons/icon_ring.png", () -> createSkillIcon(new Color(0.85f, 0.68f, 0.28f, 1f), 2));
        iconScrollTex = loadExternalOrFallback("assets/textures/icons/icon_scroll.png", () -> createSkillIcon(new Color(0.82f, 0.72f, 0.50f, 1f), 1));
        iconScrollPortalTex = loadExternalOrFallback("assets/textures/icons/icon_scroll_portal.png", () -> createSkillIcon(new Color(0.28f, 0.74f, 0.96f, 1f), 1));
        iconOrbTransTex = loadExternalOrFallback("assets/textures/icons/icon_orb_trans.png", () -> createSkillIcon(new Color(0.32f, 0.52f, 0.95f, 1f), 1));
        iconOrbAltTex = loadExternalOrFallback("assets/textures/icons/icon_orb_alt.png", () -> createSkillIcon(new Color(0.28f, 0.62f, 0.98f, 1f), 1));
        iconOrbAugTex = loadExternalOrFallback("assets/textures/icons/icon_orb_aug.png", () -> createSkillIcon(new Color(0.45f, 0.80f, 0.85f, 1f), 1));
        iconOrbAlchTex = loadExternalOrFallback("assets/textures/icons/icon_orb_alch.png", () -> createSkillIcon(new Color(0.92f, 0.74f, 0.24f, 1f), 1));
        iconOrbDivineTex = loadExternalOrFallback("assets/textures/icons/icon_orb_divine.png", () -> createSkillIcon(new Color(0.96f, 0.84f, 0.36f, 1f), 1));
        iconOrbCorruptionTex = loadExternalOrFallback("assets/textures/icons/icon_orb_corruption.png", () -> createSkillIcon(new Color(0.88f, 0.18f, 0.16f, 1f), 1));
        iconOrbChaosTex = loadExternalOrFallback("assets/textures/icons/icon_orb_chaos.png", () -> createSkillIcon(new Color(0.84f, 0.64f, 0.30f, 1f), 1));
        iconOrbChromTex = loadExternalOrFallback("assets/textures/icons/icon_orb_chrom.png", () -> createSkillIcon(new Color(0.75f, 0.55f, 0.85f, 1f), 1));
        iconOrbFusingTex = loadExternalOrFallback("assets/textures/icons/icon_orb_fusing.png", () -> createSkillIcon(new Color(0.88f, 0.78f, 0.52f, 1f), 1));
        iconOrbJewellerTex = loadExternalOrFallback("assets/textures/icons/icon_orb_jeweller.png", () -> createSkillIcon(new Color(0.92f, 0.76f, 0.34f, 1f), 1));

        loadFonts();
        sounds = new ProceduralSoundBank();
    }

    private final java.util.Map<com.jpoe.domain.SkillType, Texture> dynamicSkillIcons = new java.util.EnumMap<>(com.jpoe.domain.SkillType.class);
    private final java.util.Map<com.jpoe.domain.CharacterClass, Texture> classPortraitIcons = new java.util.EnumMap<>(com.jpoe.domain.CharacterClass.class);
    private Texture passiveNodeStrTex;
    private Texture passiveNodeDexTex;
    private Texture passiveNodeIntTex;

    public Texture getClassPortrait(com.jpoe.domain.CharacterClass charClass) {
        com.jpoe.domain.CharacterClass cc = charClass != null ? charClass : com.jpoe.domain.CharacterClass.PEDREIRO;
        Texture cached = classPortraitIcons.get(cc);
        if (cached != null) return cached;
        String path = "assets/textures/icons/classes/class_" + cc.getModelKey() + ".png";
        Texture loaded = loadExternalOrFallback(path, () -> marauderTex);
        classPortraitIcons.put(cc, loaded);
        return loaded;
    }

    public Texture getPassiveAttributeIcon(com.jpoe.domain.GemColor color) {
        if (color == null) return null;
        return switch (color) {
            case RED -> {
                if (passiveNodeStrTex == null) {
                    passiveNodeStrTex = loadExternalOrFallback("assets/textures/icons/passives/node_str.png", () -> redGemTex);
                }
                yield passiveNodeStrTex;
            }
            case GREEN -> {
                if (passiveNodeDexTex == null) {
                    passiveNodeDexTex = loadExternalOrFallback("assets/textures/icons/passives/node_dex.png", () -> greenGemTex);
                }
                yield passiveNodeDexTex;
            }
            case BLUE -> {
                if (passiveNodeIntTex == null) {
                    passiveNodeIntTex = loadExternalOrFallback("assets/textures/icons/passives/node_int.png", () -> blueGemTex);
                }
                yield passiveNodeIntTex;
            }
        };
    }

    public Texture getSkillIcon(com.jpoe.domain.SkillType skill) {
        if (skill == null) return null;
        if (skill == com.jpoe.domain.SkillType.BASIC_ATTACK) return basicAttackIconTex;
        if (skill == com.jpoe.domain.SkillType.MOVE_ONLY) return moveOnlyIconTex;
        Texture cached = dynamicSkillIcons.get(skill);
        if (cached != null) return cached;

        com.jpoe.domain.SkillDefinition def = com.jpoe.service.SkillAndAuraRegistry.getDefault().getSkill(skill);
        String path = (def != null && def.getIconPath() != null && !def.getIconPath().isBlank())
                ? def.getIconPath()
                : "assets/textures/icons/skills/skill_" + skill.name().toLowerCase() + ".png";
        Color fallbackColor = switch (skill.getGemColor()) {
            case RED -> new Color(0.86f, 0.24f, 0.16f, 1f);
            case GREEN -> new Color(0.22f, 0.78f, 0.42f, 1f);
            case BLUE -> new Color(0.26f, 0.56f, 0.96f, 1f);
        };
        Texture loaded = loadExternalOrFallback(path, () -> createSkillIcon(fallbackColor, 1));
        dynamicSkillIcons.put(skill, loaded);
        return loaded;
    }

    public Texture getItemIcon(String iconKey) {
        if (iconKey == null) return iconAxeTex;
        return switch (iconKey) {
            case "sword" -> iconSwordTex;
            case "sword_unique" -> iconSwordUniqueTex;
            case "club" -> iconClubTex;
            case "club_unique" -> iconClubUniqueTex;
            case "axe" -> iconAxeTex;
            case "axe_unique" -> iconAxeUniqueTex;
            case "battleaxe" -> iconBattleaxeTex;
            case "battleaxe_unique" -> iconBattleaxeUniqueTex;
            case "cleaver" -> iconCleaverTex;
            case "cleaver_unique" -> iconCleaverUniqueTex;
            case "armor", "armor_plate" -> iconArmorPlateTex;
            case "armor_leather" -> iconArmorLeatherTex;
            case "armor_chain" -> iconArmorChainTex;
            case "armor_profane" -> iconArmorProfaneTex;
            case "armor_elven" -> iconArmorElvenTex;
            case "ring" -> iconRingTex;
            case "gem", "gem_red" -> redGemTex;
            case "gem_green" -> greenGemTex;
            case "gem_blue" -> blueGemTex;
            case "support_red" -> supportRedTex;
            case "support_green" -> supportGreenTex;
            case "support_blue" -> supportBlueTex;
            case "scroll" -> iconScrollTex;
            case "scroll_portal" -> iconScrollPortalTex;
            case "orb_trans" -> iconOrbTransTex;
            case "orb_alt" -> iconOrbAltTex;
            case "orb_aug" -> iconOrbAugTex;
            case "orb_alch" -> iconOrbAlchTex;
            case "orb_divine" -> iconOrbDivineTex;
            case "orb_corruption", "corruption_stone" -> iconOrbCorruptionTex;
            case "orb_chaos" -> iconOrbChaosTex;
            case "orb_chrom" -> iconOrbChromTex;
            case "orb_fusing" -> iconOrbFusingTex;
            case "orb_jeweller" -> iconOrbJewellerTex;
            default -> resolveDynamicIcon(iconKey);
        };
    }

    /**
     * Dynamically loads & caches any data-driven icon under {@code assets/textures/icons/accessories/}
     * or {@code assets/textures/icons/} so new YAML item bases & uniques work with zero Java edits!
     */
    private Texture resolveDynamicIcon(String iconKey) {
        if (iconKey == null || iconKey.isBlank()) return iconAxeTex;
        Texture cached = dynamicIconCache.get(iconKey);
        if (cached != null) return cached;

        String[] candidates = {
                "assets/textures/icons/weapons/" + iconKey + ".png",
                "assets/textures/icons/armour/" + iconKey + ".png",
                "assets/textures/icons/accessories/" + iconKey + ".png",
                "assets/textures/icons/" + iconKey + ".png"
        };
        for (String path : candidates) {
            try {
                FileHandle fh = Gdx.files.internal(path);
                if (!fh.exists()) fh = Gdx.files.local(path);
                if (fh.exists()) {
                    Texture tex = new Texture(fh, true);
                    tex.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
                    track(tex);
                    dynamicIconCache.put(iconKey, tex);
                    return tex;
                }
            } catch (Exception e) {
                log.warn("Failed loading dynamic icon {}: {}", path, e.getMessage());
            }
        }
        if (iconKey.contains("ring") || iconKey.contains("amulet")) return iconRingTex;
        if (iconKey.contains("belt")) return iconArmorLeatherTex;
        return iconAxeTex;
    }

    private Texture loadExternalOrFallback(String classpathPath, java.util.function.Supplier<Texture> fallback) {
        try {
            FileHandle fh = Gdx.files.internal(classpathPath);
            if (!fh.exists()) {
                fh = Gdx.files.local(classpathPath);
            }
            if (fh.exists()) {
                Texture tex = new Texture(fh, true);
                tex.setFilter(Texture.TextureFilter.MipMapLinearLinear, Texture.TextureFilter.Linear);
                log.info("Loaded texture asset: {}", classpathPath);
                return track(tex);
            }
        } catch (Exception e) {
            log.warn("Could not load texture {}, using procedural fallback: {}", classpathPath, e.getMessage());
        }
        return track(fallback.get());
    }

    private void loadFonts() {
        FileHandle fontFile = findBestFontFile();
        if (fontFile != null) {
            FreeTypeFontGenerator gen = null;
            try {
                gen = new FreeTypeFontGenerator(fontFile);
                titleFont = trackFont(buildFont(gen, 54, new Color(0.88f, 0.78f, 0.56f, 1f), 3, Color.BLACK));
                headingFont = trackFont(buildFont(gen, 24, new Color(0.92f, 0.84f, 0.66f, 1f), 2, Color.BLACK));
                uiFont = trackFont(buildFont(gen, 16, new Color(0.92f, 0.90f, 0.86f, 1f), 1, new Color(0, 0, 0, 0.85f)));
                smallFont = trackFont(buildFont(gen, 13, new Color(0.86f, 0.84f, 0.78f, 1f), 1, new Color(0, 0, 0, 0.85f)));
                damageFont = trackFont(buildFont(gen, 20, Color.WHITE, 2, Color.BLACK));
                return;
            } catch (Exception e) {
                log.warn("FreeType font load failed, falling back to default font: {}", e.getMessage());
            } finally {
                if (gen != null) {
                    gen.dispose();
                }
            }
        }
        titleFont = trackFont(createScaledDefaultFont(2.6f));
        headingFont = trackFont(createScaledDefaultFont(1.5f));
        uiFont = trackFont(createScaledDefaultFont(1.05f));
        smallFont = trackFont(createScaledDefaultFont(0.88f));
        damageFont = trackFont(createScaledDefaultFont(1.25f));
    }

    private FileHandle findBestFontFile() {
        FileHandle bundled = Gdx.files.internal("assets/fonts/font.ttf");
        if (bundled.exists()) {
            return bundled;
        }
        String[] windowsFonts = {
                "C:/Windows/Fonts/georgia.ttf",
                "C:/Windows/Fonts/palab.ttf",
                "C:/Windows/Fonts/pala.ttf",
                "C:/Windows/Fonts/times.ttf",
                "C:/Windows/Fonts/segoeui.ttf"
        };
        for (String path : windowsFonts) {
            File f = new File(path);
            if (f.exists()) {
                return Gdx.files.absolute(path);
            }
        }
        return null;
    }

    private BitmapFont buildFont(FreeTypeFontGenerator gen, int size, Color color, int borderWidth, Color borderColor) {
        FreeTypeFontGenerator.FreeTypeFontParameter p = new FreeTypeFontGenerator.FreeTypeFontParameter();
        p.size = size;
        p.color = color;
        p.borderWidth = borderWidth;
        p.borderColor = borderColor;
        p.shadowOffsetX = 1;
        p.shadowOffsetY = 2;
        p.shadowColor = new Color(0, 0, 0, 0.7f);
        p.minFilter = Texture.TextureFilter.Linear;
        p.magFilter = Texture.TextureFilter.Linear;
        return gen.generateFont(p);
    }

    private BitmapFont createScaledDefaultFont(float scale) {
        BitmapFont font = new BitmapFont();
        font.getData().setScale(scale);
        font.getRegion().getTexture().setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        return font;
    }

    private Texture createSolidPixel() {
        Pixmap pm = new Pixmap(2, 2, Pixmap.Format.RGBA8888);
        pm.setColor(Color.WHITE);
        pm.fill();
        Texture t = new Texture(pm);
        pm.dispose();
        return t;
    }

    private Texture createRadialGlow(int size, float r, float g, float b) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        float half = size / 2f;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = (x - half) / half;
                float dy = (y - half) / half;
                float dist = (float) Math.sqrt(dx * dx + dy * dy);
                float a = Math.max(0f, 1f - dist);
                a = a * a * a;
                pm.setColor(r, g, b, a);
                pm.drawPixel(x, y);
            }
        }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private Texture createShadowEllipse(int w, int h) {
        Pixmap pm = new Pixmap(w, h, Pixmap.Format.RGBA8888);
        float hw = w / 2f;
        float hh = h / 2f;
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float dx = (x - hw) / hw;
                float dy = (y - hh) / hh;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                float a = Math.max(0f, 1f - d);
                a = a * a * 0.58f;
                pm.setColor(0f, 0f, 0f, a);
                pm.drawPixel(x, y);
            }
        }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private Texture createRingTexture(int size, float innerR, float outerR) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        float half = size / 2f;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = (x - half) / half;
                float dy = (y - half) / half;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                if (d >= innerR && d <= outerR) {
                    float mid = (innerR + outerR) * 0.5f;
                    float band = (outerR - innerR) * 0.5f;
                    float a = 1f - Math.abs(d - mid) / band;
                    pm.setColor(1f, 1f, 1f, Math.max(0f, a));
                    pm.drawPixel(x, y);
                }
            }
        }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private Texture createAcidOrb(int size) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        float half = size / 2f;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                float dx = (x - half) / half;
                float dy = (y - half) / half;
                float d = (float) Math.sqrt(dx * dx + dy * dy);
                if (d < 1f) {
                    float core = Math.max(0f, 1f - d * 1.4f);
                    float glow = (1f - d) * (1f - d);
                    pm.setColor(0.45f + 0.55f * core, 0.95f, 0.25f + 0.4f * core, Math.min(1f, glow * 1.3f));
                    pm.drawPixel(x, y);
                }
            }
        }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private Texture createProceduralSandTile() {
        int s = 256;
        Pixmap pm = new Pixmap(s, s, Pixmap.Format.RGBA8888);
        java.util.Random rng = new java.util.Random(7);
        for (int y = 0; y < s; y++) {
            for (int x = 0; x < s; x++) {
                float wave = (float) Math.sin((x + y * 0.4) * 0.08) * 0.025f;
                float grain = (rng.nextFloat() - 0.5f) * 0.04f;
                float r = 0.24f + wave + grain;
                float g = 0.22f + wave + grain;
                float b = 0.19f + wave + grain;
                pm.setColor(r, g, b, 1f);
                pm.drawPixel(x, y);
            }
        }
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private Texture createPlaceholderHero(int size, Color accent) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setColor(accent);
        pm.fillCircle(size / 2, size / 2, size / 3);
        pm.setColor(Color.WHITE);
        pm.drawCircle(size / 2, size / 2, size / 3);
        Texture t = new Texture(pm);
        pm.dispose();
        return t;
    }

    private Texture createShipwreckFallback() {
        Pixmap pm = new Pixmap(180, 110, Pixmap.Format.RGBA8888);
        pm.setColor(0.24f, 0.17f, 0.12f, 1f);
        pm.fillRectangle(18, 30, 144, 52);
        pm.setColor(0.14f, 0.10f, 0.07f, 1f);
        pm.drawRectangle(18, 30, 144, 52);
        Texture t = new Texture(pm);
        pm.dispose();
        return t;
    }

    private Texture createIronGateFallback() {
        Pixmap pm = new Pixmap(160, 190, Pixmap.Format.RGBA8888);
        pm.setColor(0.22f, 0.23f, 0.25f, 1f);
        pm.fillRectangle(12, 10, 32, 175);
        pm.fillRectangle(116, 10, 32, 175);
        pm.fillRectangle(12, 10, 136, 36);
        pm.setColor(0.12f, 0.13f, 0.15f, 1f);
        for (int x = 52; x <= 108; x += 14) {
            pm.fillRectangle(x, 46, 5, 136);
        }
        Texture t = new Texture(pm);
        pm.dispose();
        return t;
    }

    private Texture createDyingExileTexture() {
        Pixmap pm = new Pixmap(84, 64, Pixmap.Format.RGBA8888);
        // Fallen wounded exile lying on the sand
        pm.setColor(0.32f, 0.24f, 0.19f, 1f);
        pm.fillCircle(28, 36, 14);
        pm.fillRectangle(28, 28, 34, 18);
        pm.setColor(0.68f, 0.56f, 0.46f, 1f);
        pm.fillCircle(20, 32, 9);
        pm.setColor(0.55f, 0.08f, 0.08f, 0.85f);
        pm.fillCircle(42, 40, 12);
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private Texture createCoastalRockTexture() {
        Pixmap pm = new Pixmap(96, 80, Pixmap.Format.RGBA8888);
        pm.setColor(0.18f, 0.19f, 0.21f, 1f);
        pm.fillCircle(48, 48, 30);
        pm.fillCircle(30, 52, 20);
        pm.fillCircle(66, 54, 18);
        pm.setColor(0.27f, 0.28f, 0.30f, 1f);
        pm.fillCircle(44, 38, 20);
        pm.setColor(0.11f, 0.12f, 0.13f, 1f);
        pm.drawCircle(48, 48, 30);
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private Texture createBrazierTexture() {
        Pixmap pm = new Pixmap(64, 96, Pixmap.Format.RGBA8888);
        pm.setColor(0.16f, 0.15f, 0.16f, 1f);
        pm.fillRectangle(26, 40, 12, 48);
        pm.fillRectangle(14, 82, 36, 8);
        pm.setColor(0.22f, 0.20f, 0.20f, 1f);
        pm.fillCircle(32, 36, 17);
        pm.setColor(0.95f, 0.42f, 0.08f, 1f);
        pm.fillCircle(32, 26, 12);
        pm.setColor(1.0f, 0.82f, 0.26f, 1f);
        pm.fillCircle(32, 22, 7);
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private Texture createChestTexture() {
        Pixmap pm = new Pixmap(84, 68, Pixmap.Format.RGBA8888);
        pm.setColor(0.32f, 0.20f, 0.11f, 1f);
        pm.fillRectangle(12, 18, 60, 38);
        pm.setColor(0.45f, 0.30f, 0.16f, 1f);
        pm.fillRectangle(14, 14, 56, 14);
        pm.setColor(0.75f, 0.62f, 0.24f, 1f);
        pm.drawRectangle(12, 18, 60, 38);
        pm.fillRectangle(38, 26, 8, 12);
        pm.fillRectangle(12, 28, 60, 4);
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private Texture createGemTexture() {
        Pixmap pm = new Pixmap(48, 48, Pixmap.Format.RGBA8888);
        pm.setColor(0.65f, 0.08f, 0.12f, 1f);
        pm.fillTriangle(24, 4, 42, 24, 24, 44);
        pm.fillTriangle(24, 4, 6, 24, 24, 44);
        pm.setColor(0.98f, 0.25f, 0.28f, 1f);
        pm.fillTriangle(24, 10, 35, 24, 24, 38);
        pm.setColor(1f, 0.78f, 0.78f, 1f);
        pm.fillCircle(20, 18, 4);
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private Texture createFlaskTexture(Color liquid) {
        Pixmap pm = new Pixmap(48, 64, Pixmap.Format.RGBA8888);
        pm.setColor(0.55f, 0.56f, 0.60f, 1f);
        pm.fillRectangle(18, 4, 12, 10);
        pm.setColor(0.18f, 0.19f, 0.22f, 0.92f);
        pm.fillCircle(24, 40, 17);
        pm.fillRectangle(19, 14, 10, 14);
        pm.setColor(liquid);
        pm.fillCircle(24, 41, 13);
        pm.setColor(1f, 1f, 1f, 0.45f);
        pm.fillCircle(19, 34, 4);
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private Texture createSkillIcon(Color tint, int style) {
        Pixmap pm = new Pixmap(64, 64, Pixmap.Format.RGBA8888);
        pm.setColor(0.10f, 0.09f, 0.10f, 1f);
        pm.fill();
        pm.setColor(tint.r * 0.4f, tint.g * 0.4f, tint.b * 0.4f, 1f);
        pm.fillCircle(32, 32, 26);

        pm.setColor(tint);
        if (style == 0) {
            // Heavy Strike diagonal blade
            for (int i = -4; i <= 4; i++) {
                pm.drawLine(14 + i, 50, 50 + i, 14);
            }
            pm.setColor(1f, 0.90f, 0.65f, 1f);
            pm.fillCircle(44, 20, 7);
        } else if (style == 1) {
            // Cleave dual arcs
            pm.drawCircle(24, 34, 20);
            pm.drawCircle(25, 34, 19);
            pm.drawCircle(26, 34, 18);
            pm.setColor(1f, 0.62f, 0.24f, 1f);
            pm.drawCircle(36, 30, 16);
            pm.drawCircle(37, 30, 15);
        } else {
            // Leap Slam shockwave & falling arc
            pm.drawCircle(32, 42, 20);
            pm.drawCircle(32, 42, 14);
            pm.setColor(1f, 0.85f, 0.35f, 1f);
            pm.fillTriangle(32, 10, 20, 36, 44, 36);
        }

        pm.setColor(0.68f, 0.58f, 0.38f, 1f);
        pm.drawRectangle(1, 1, 62, 62);
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    private Texture track(Texture tex) {
        managedTextures.add(tex);
        return tex;
    }

    private BitmapFont trackFont(BitmapFont font) {
        managedFonts.add(font);
        return font;
    }

    @Override
    public void dispose() {
        if (sounds != null) {
            sounds.dispose();
        }
        for (Texture t : managedTextures) {
            t.dispose();
        }
        managedTextures.clear();
        for (BitmapFont f : managedFonts) {
            f.dispose();
        }
        managedFonts.clear();
    }
}
