package com.jpoe.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Camera;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector3;
import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.HotbarSlot;
import com.jpoe.domain.Item;
import com.jpoe.domain.SkillSupportSummary;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SupportGemType;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.game.entity.Enemy;
import com.jpoe.game.entity.GroundLoot;
import com.jpoe.game.entity.Player;
import com.jpoe.game.world.MapProp;
import com.jpoe.game.world.TwilightStrandMap;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Ornate Gothic Path of Exile HUD:
 * - Sculpted Dark-Fantasy Bottom Action Bar (Reaper & Priestess Statues overlapping live swirling
 *   Crimson Life & Sapphire Mana Globes, Twin Flickering Torches, JPoE Griffin Crest)
 * - 6 Assignable Skill Slots (LMB, RMB, Q, W, E, R) with Support Gem badges & Skill Picker Popup
 * - 5-Slot Flask Belt Rack, 6 Sculpted Menu Icons ([C], [P], [I], [ESC]) & Violet-Gold XP Bar
 * - Top-Right Ornate Compass Minimap & Hanging Quests Panel + Boss/Target Health Bar
 */
public class PoeHudRenderer {

    private static final float HUD_TEX_W = 1024f;
    private static final float HUD_TEX_H = 270f;
    private static final float TR_TEX_W = 222f;
    private static final float TR_TEX_H = 314f;

    private final GlyphLayout layout = new GlyphLayout();
    private final Vector3 tmpProj = new Vector3();

    private final Rectangle charBtnRect = new Rectangle();
    private final Rectangle charAltBtnRect = new Rectangle();
    private final Rectangle inventoryBtnRect = new Rectangle();
    private final Rectangle inventoryAltBtnRect = new Rectangle();
    private final Rectangle passiveBtnRect = new Rectangle();
    private final Rectangle pauseBtnRect = new Rectangle();
    private final Rectangle actionBarRect = new Rectangle();
    private final Map<HotbarSlot, Rectangle> skillSlotRects = new EnumMap<>(HotbarSlot.class);

    // Interactive PoE Skill Assignment Popup state
    private HotbarSlot openPickerSlot = null;
    private final List<Rectangle> pickerOptionRects = new ArrayList<>();
    private final List<SkillType> pickerOptionSkills = new ArrayList<>();
    private final Rectangle pickerPanelRect = new Rectangle();

    public PoeHudRenderer() {
        for (HotbarSlot slot : HotbarSlot.values()) {
            skillSlotRects.put(slot, new Rectangle());
        }
    }

    public boolean isCharButtonHit(float screenX, float screenY) {
        return charBtnRect.contains(screenX, screenY) || charAltBtnRect.contains(screenX, screenY);
    }

    public boolean isInventoryButtonHit(float screenX, float screenY) {
        return inventoryBtnRect.contains(screenX, screenY) || inventoryAltBtnRect.contains(screenX, screenY);
    }

    public boolean isPassiveButtonHit(float screenX, float screenY) {
        return passiveBtnRect.contains(screenX, screenY);
    }

    public boolean isPauseButtonHit(float screenX, float screenY) {
        return pauseBtnRect.contains(screenX, screenY);
    }

    public boolean isSkillPickerOpen() {
        return openPickerSlot != null;
    }

    public void closeSkillPicker() {
        openPickerSlot = null;
    }

    /**
     * Handles left-clicks on the 6 assignable Skill Slots or the open Skill Picker Popup.
     * Returns true if the click was consumed by the HUD skill bar / picker!
     */
    public boolean handleHudSkillClick(float screenX, float screenY, Player player, GameAssets assets) {
        if (openPickerSlot != null) {
            for (int i = 0; i < pickerOptionRects.size(); i++) {
                if (pickerOptionRects.get(i).contains(screenX, screenY)) {
                    SkillType chosen = pickerOptionSkills.get(i);
                    player.bindSkill(openPickerSlot, chosen);
                    assets.getSounds().play(assets.getSounds().getGemSocket(), 0.6f);
                    openPickerSlot = null;
                    return true;
                }
            }
            if (pickerPanelRect.contains(screenX, screenY)) {
                return true;
            }
            for (HotbarSlot slot : HotbarSlot.values()) {
                if (skillSlotRects.get(slot).contains(screenX, screenY)) {
                    openPickerSlot = (openPickerSlot == slot) ? null : slot;
                    assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
                    return true;
                }
            }
            openPickerSlot = null;
            return true;
        }

        for (HotbarSlot slot : HotbarSlot.values()) {
            if (skillSlotRects.get(slot).contains(screenX, screenY)) {
                openPickerSlot = slot;
                assets.getSounds().play(assets.getSounds().getLootPickup(), 0.45f);
                return true;
            }
        }
        return actionBarRect.contains(screenX, screenY);
    }

    public void renderGroundLootLabels(SpriteBatch hudBatch, GameAssets assets, OrthographicCamera worldCam,
                                       List<GroundLoot> loots, float mouseX, float mouseY) {
        renderGroundLootLabelsProjected(hudBatch, assets, worldCam, loots, mouseX, mouseY, false, 1f);
    }

    public void renderGroundLootLabels3D(SpriteBatch hudBatch, GameAssets assets, Camera cam3d,
                                         List<GroundLoot> loots, float mouseX, float mouseY, float worldScale) {
        renderGroundLootLabelsProjected(hudBatch, assets, cam3d, loots, mouseX, mouseY, true, worldScale);
    }

    private void renderGroundLootLabelsProjected(SpriteBatch hudBatch, GameAssets assets, Camera cam,
                                                 List<GroundLoot> loots, float mouseX, float mouseY,
                                                 boolean is3D, float worldScale) {
        BitmapFont small = assets.getSmallFont();
        for (GroundLoot gl : loots) {
            if (gl.isPickedUp()) continue;
            if (is3D) {
                tmpProj.set(gl.getX() * worldScale, (gl.getZ() + 42f) * worldScale, -gl.getY() * worldScale);
                cam.project(tmpProj);
                if (tmpProj.z > 1f) continue;
            } else {
                tmpProj.set(gl.getX(), gl.getY() + gl.getZ() + 26f, 0f);
                cam.project(tmpProj);
            }

            String text = gl.getItem().getName();
            layout.setText(small, text);
            float padX = 11f;
            float w = layout.width + padX * 2f;
            float h = 24f;
            float x = tmpProj.x - w * 0.5f;
            float y = tmpProj.y;

            gl.setLabelScreenX(x);
            gl.setLabelScreenY(y);
            gl.setLabelScreenW(w);
            gl.setLabelScreenH(h);

            boolean hovered = mouseX >= x && mouseX <= x + w && mouseY >= y && mouseY <= y + h;
            gl.setHovered(hovered);

            Item item = gl.getItem();
            Color bg = item.getRarity().getBackgroundColor();
            Color fg = item.getRarity().getTextColor();
            if (hovered) {
                drawBorderedRect(hudBatch, assets, x - 1, y - 1, w + 2, h + 2,
                        new Color(Math.min(1f, bg.r + 0.16f), Math.min(1f, bg.g + 0.16f), Math.min(1f, bg.b + 0.16f), 0.98f),
                        Color.WHITE, 1.6f);
            } else {
                drawBorderedRect(hudBatch, assets, x, y, w, h, bg, fg, 1.3f);
            }

            small.setColor(fg);
            small.draw(hudBatch, text, x + padX, y + 17f);
        }
        hudBatch.setColor(Color.WHITE);
    }

    public void renderHud(SpriteBatch batch, ShapeRenderer shapes, GameAssets assets,
                          GameBalanceProperties balance, Player player, Enemy boss, Enemy hoveredEnemy,
                          TwilightStrandMap map, List<Enemy> enemies, boolean gateUnlocked,
                          String questObjective, String bannerText, float bannerAlpha, float stateTime) {

        float sw = Gdx.graphics.getWidth();
        float sh = Gdx.graphics.getHeight();
        float mx = Gdx.input.getX();
        float my = sh - Gdx.input.getY();

        // Compute responsive scaling for our 1024x270 sculpted gothic bottom bar
        float s = Math.min((sw - 12f) / HUD_TEX_W, (sh * 0.295f) / HUD_TEX_H);
        s = MathUtils.clamp(s, 0.62f, 1.16f);
        float hudW = HUD_TEX_W * s;
        float hudH = HUD_TEX_H * s;
        float hudX = (sw - hudW) * 0.5f;
        float hudY = 0f;

        // Interactive action bar bounding box (blocks ground clicks inside bottom HUD)
        actionBarRect.set(hudX + 200f * s, hudY, 624f * s, 210f * s);

        // Globe geometry matching punched transparent orbs in hud_bottom_ornate.png
        float lifeCx = hudX + 150f * s;
        float manaCx = hudX + 874f * s;
        float globeCy = hudY + (HUD_TEX_H - 140f) * s;
        float globeR = 76.5f * s;

        boolean bloodMagic = player.getPassives().bloodMagic();
        float lifeFrac = MathUtils.clamp(player.getLife() / Math.max(1f, player.getMaxLife()), 0f, 1f);
        float manaFrac = bloodMagic ? 0f : MathUtils.clamp(player.getMana() / Math.max(1f, player.getMaxMana()), 0f, 1f);

        // 1. Ambient additive glow halos behind Life & Mana globes
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        float lowLifeBoost = lifeFrac < 0.35f ? (0.30f + 0.18f * MathUtils.sin(stateTime * 7f)) : 0.16f;
        float haloSz = 235f * s;
        batch.setColor(0.88f, 0.12f, 0.10f, lowLifeBoost);
        batch.draw(assets.getSoftGlowTex(), lifeCx - haloSz * 0.5f, globeCy - haloSz * 0.5f, haloSz, haloSz);
        batch.setColor(bloodMagic ? 0.55f : 0.14f, bloodMagic ? 0.08f : 0.36f, bloodMagic ? 0.08f : 0.96f, 0.17f);
        batch.draw(assets.getSoftGlowTex(), manaCx - haloSz * 0.5f, globeCy - haloSz * 0.5f, haloSz, haloSz);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);

        // 2. Live Swirling Liquid Fill Pass (rendered BEHIND the sculpted statues!)
        batch.end();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.setProjectionMatrix(batch.getProjectionMatrix());

        drawGlobeLiquid(shapes, lifeCx, globeCy, globeR, lifeFrac,
                new Color(0.24f, 0.015f, 0.025f, 0.99f), new Color(0.88f, 0.10f, 0.09f, 0.99f),
                player.getLifeFlaskRemaining() > 0f, stateTime, 0f);

        drawGlobeLiquid(shapes, manaCx, globeCy, globeR, manaFrac,
                new Color(0.02f, 0.07f, 0.36f, 0.99f), new Color(0.14f, 0.44f, 0.96f, 0.99f),
                !bloodMagic && player.getManaFlaskRemaining() > 0f, stateTime, 2.2f);

        batch.begin();

        // 3. Spherical Crystal Glare over both globes (still behind statue silhouettes!)
        float glassSz = globeR * 2.15f;
        batch.setColor(1f, 1f, 1f, 0.85f);
        batch.draw(assets.getHudGlobeGlassTex(), lifeCx - glassSz * 0.5f, globeCy - glassSz * 0.5f, glassSz, glassSz);
        batch.draw(assets.getHudGlobeGlassTex(), manaCx - glassSz * 0.5f, globeCy - glassSz * 0.5f, glassSz, glassSz);

        // 4. Sculpted Gothic Bottom Action Bar Overlay (Reaper, Priestess, Griffin JPoE Crest, Torches!)
        batch.setColor(Color.WHITE);
        batch.draw(assets.getHudBottomOrnateTex(), hudX, hudY, hudW, hudH);

        // Animated flickering firelight glow over the twin gothic torches!
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        float torchFlickerL = 0.28f + 0.10f * MathUtils.sin(stateTime * 11.5f) + 0.05f * MathUtils.sin(stateTime * 23f);
        float torchFlickerR = 0.28f + 0.10f * MathUtils.sin(stateTime * 10.8f + 1.4f) + 0.05f * MathUtils.sin(stateTime * 19f);
        float torchSz = 68f * s;
        float torchY = hudY + (HUD_TEX_H - 96f) * s;
        batch.setColor(1.0f, 0.56f, 0.16f, torchFlickerL);
        batch.draw(assets.getSoftGlowTex(), hudX + 250f * s - torchSz * 0.5f, torchY - torchSz * 0.5f, torchSz, torchSz);
        batch.setColor(1.0f, 0.56f, 0.16f, torchFlickerR);
        batch.draw(assets.getSoftGlowTex(), hudX + 774f * s - torchSz * 0.5f, torchY - torchSz * 0.5f, torchSz, torchSz);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);

        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();
        BitmapFont heading = assets.getHeadingFont();

        // 5. Crisp Life, Energy Shield & Mana (with Flat Reservation!) centered on the orbs
        float maxEs = player.getMaxEnergyShield();
        drawCenteredText(batch, small, "Life", lifeCx, globeCy + (maxEs > 0f ? 26f : 20f) * s, new Color(0.98f, 0.90f, 0.80f, 0.95f));
        drawCenteredText(batch, ui, String.format("%.0f / %.0f", player.getLife(), player.getMaxLife()),
                lifeCx, globeCy + (maxEs > 0f ? 8f : 1f) * s, Color.WHITE);
        if (maxEs > 0f) {
            float esBarW = 86f * s;
            float esBarH = 7f * s;
            float esBarX = lifeCx - esBarW * 0.5f;
            float esBarY = globeCy - 24f * s;
            float esFrac = MathUtils.clamp(player.getEnergyShield() / maxEs, 0f, 1f);
            drawBorderedRect(batch, assets, esBarX, esBarY, esBarW, esBarH,
                    new Color(0.04f, 0.08f, 0.14f, 0.92f), new Color(0.46f, 0.82f, 1.0f, 0.95f), 1.1f);
            batch.setColor(0.32f, 0.78f, 1.0f, 0.96f);
            batch.draw(assets.getWhitePixel(), esBarX + 1f, esBarY + 1f, (esBarW - 2f) * esFrac, esBarH - 2f);
            batch.setColor(Color.WHITE);
            drawCenteredText(batch, small, String.format("ES %.0f / %.0f", player.getEnergyShield(), maxEs),
                    lifeCx, esBarY - 3f * s, new Color(0.56f, 0.90f, 1.0f, 0.98f));
        }

        if (bloodMagic) {
            drawCenteredText(batch, small, "BLOOD", manaCx, globeCy + 14f * s, new Color(0.98f, 0.40f, 0.30f, 0.98f));
            drawCenteredText(batch, small, "MAGIC", manaCx, globeCy - 4f * s, new Color(0.98f, 0.40f, 0.30f, 0.98f));
        } else {
            float reserved = player.getReservedMana();
            drawCenteredText(batch, small, "Mana", manaCx, globeCy + (reserved > 0f ? 26f : 20f) * s, new Color(0.86f, 0.93f, 1.0f, 0.95f));
            drawCenteredText(batch, ui, String.format("%.0f / %.0f", player.getMana(), player.getAvailableMaxMana()),
                    manaCx, globeCy + (reserved > 0f ? 8f : 1f) * s, Color.WHITE);
            if (reserved > 0f) {
                drawCenteredText(batch, small, String.format("Res: %.0f / %.0f", reserved, player.getMaxMana()),
                        manaCx, globeCy - 14f * s, new Color(0.76f, 0.64f, 1.0f, 0.96f));
            }
        }

        // Active Aura & PoE Skill Stack Buff Bar above the center Gothic Crest (Reave Stages, Trauma, Auras!)
        {
            var reg = com.jpoe.service.SkillAndAuraRegistry.getDefault();
            int extraBuffs = (player.getReaveStacks() > 0 ? 1 : 0) + (player.getTraumaStacks() > 0 ? 1 : 0);
            int count = player.getActiveAuraIds().size() + extraBuffs;
            if (count > 0) {
                float badgeSz = 36f * s;
                float gap = 6f * s;
                float totalW = count * badgeSz + (count - 1) * gap;
                float bx = (sw - totalW) * 0.5f;
                float by = hudY + hudH * 0.88f;
                int idx = 0;
                if (player.getReaveStacks() > 0) {
                    float ax = bx + idx * (badgeSz + gap);
                    drawBorderedRect(batch, assets, ax, by, badgeSz, badgeSz,
                            new Color(0.08f, 0.36f, 0.22f, 0.96f), new Color(0.32f, 1.0f, 0.58f, 1f), 1.8f);
                    drawCenteredText(batch, small, "RV" + player.getReaveStacks(), ax + badgeSz * 0.5f, by + badgeSz * 0.68f, new Color(0.62f, 1f, 0.78f, 1f));
                    drawCenteredText(batch, small, String.format("%.1fs", player.getReaveStackTimer()), ax + badgeSz * 0.5f, by + 11f * s, Color.WHITE);
                    idx++;
                }
                if (player.getTraumaStacks() > 0) {
                    float ax = bx + idx * (badgeSz + gap);
                    drawBorderedRect(batch, assets, ax, by, badgeSz, badgeSz,
                            new Color(0.42f, 0.10f, 0.08f, 0.96f), new Color(1.0f, 0.52f, 0.24f, 1f), 1.8f);
                    drawCenteredText(batch, small, "TR" + player.getTraumaStacks(), ax + badgeSz * 0.5f, by + badgeSz * 0.68f, new Color(1f, 0.76f, 0.50f, 1f));
                    drawCenteredText(batch, small, String.format("%.1fs", player.getTraumaStackTimer()), ax + badgeSz * 0.5f, by + 11f * s, Color.WHITE);
                    idx++;
                }
                for (String auraId : player.getActiveAuraIds()) {
                    var aura = reg.getAura(auraId);
                    if (aura == null) continue;
                    float ax = bx + idx * (badgeSz + gap);
                    drawBorderedRect(batch, assets, ax, by, badgeSz, badgeSz,
                            aura.getGemColor().getFillColor(), new Color(0.94f, 0.80f, 0.42f, 0.98f), 1.6f);
                    String abbr = aura.getName().length() >= 3 ? aura.getName().substring(0, 3).toUpperCase() : aura.getName().toUpperCase();
                    drawCenteredText(batch, small, abbr, ax + badgeSz * 0.5f, by + badgeSz * 0.64f, Color.WHITE);
                    idx++;
                }
            }
        }

        // 6. 6 Assignable PoE Skill Slots (LMB, RMB, Q, W, E, R) inside the sculpted obsidian skill tray!
        // Tray bounds in 1024x270: x = 292..732 (w=440), y_top = 82..152 (h=70)
        HotbarSlot[] slots = HotbarSlot.values();
        float slotSize = 60f * s;
        float slotGap = 10f * s;
        float totalSlotsW = slots.length * slotSize + (slots.length - 1) * slotGap;
        float trayCenterX = hudX + (292f + 440f * 0.5f) * s;
        float slotStartX = trayCenterX - totalSlotsW * 0.5f;
        float slotY = hudY + (HUD_TEX_H - 152f + 5f) * s;

        for (int i = 0; i < slots.length; i++) {
            HotbarSlot slot = slots[i];
            float sx = slotStartX + i * (slotSize + slotGap);
            skillSlotRects.get(slot).set(sx, slotY, slotSize, slotSize);
            drawAssignableSkillSlot(batch, assets, sx, slotY, slotSize, slot, player, stateTime);
        }
        // Rich PoE Hover Tooltip with Color-Coded SkillTags on Hotbar Slots!
        if (openPickerSlot == null) {
            for (HotbarSlot slot : slots) {
                Rectangle r = skillSlotRects.get(slot);
                if (r.contains(mx, my)) {
                    SkillType bound = player.getBoundSkill(slot);
                    if (bound != null && bound != SkillType.MOVE_ONLY) {
                        renderHotbarSkillTagTooltip(batch, assets, bound, player, r.x + r.width * 0.5f, r.y + r.height + 10f);
                    }
                    break;
                }
            }
        }

        // 7. 5-Flask Belt Rack inside the sculpted flask trough (x = 410..614, y_top = 160..226)
        float flaskW = 36f * s;
        float flaskH = 58f * s;
        float flaskGap = 4f * s;
        float flaskStartX = hudX + 414f * s;
        float flaskY = hudY + (HUD_TEX_H - 226f + 4f) * s;

        drawFlaskSlot(batch, assets, flaskStartX, flaskY, flaskW, flaskH, "1",
                assets.getLifeFlaskTex(),
                (float) player.getLifeFlaskCharges() / balance.getFlasks().getLifeMaxCharges(),
                player.getLifeFlaskCharges(), new Color(0.90f, 0.14f, 0.16f, 0.95f), false);

        drawFlaskSlot(batch, assets, flaskStartX + (flaskW + flaskGap), flaskY, flaskW, flaskH, "2",
                assets.getManaFlaskTex(),
                (float) player.getManaFlaskCharges() / balance.getFlasks().getManaMaxCharges(),
                player.getManaFlaskCharges(), new Color(0.16f, 0.44f, 0.96f, 0.95f), bloodMagic);

        for (int f = 2; f < 5; f++) {
            float fx = flaskStartX + f * (flaskW + flaskGap);
            drawEmptyFlaskSlot(batch, assets, fx, flaskY, flaskW, flaskH, String.valueOf(f + 1));
        }

        // 8. 6 Sculpted Bronze Menu Buttons (integrated directly over the baked icon art!)
        float btnY = hudY + (HUD_TEX_H - 216f) * s;
        float btnW = 34f * s;
        float btnH = 35f * s;

        charBtnRect.set(hudX + 248f * s, btnY, btnW, btnH);          // Helmet -> [C] Stats
        passiveBtnRect.set(hudX + 286f * s, btnY, btnW, btnH);       // Book -> [P] Passive Tree
        inventoryBtnRect.set(hudX + 324f * s, btnY, btnW, btnH);     // Bag/Pillars -> [I] Inventory

        inventoryAltBtnRect.set(hudX + 666f * s, btnY, btnW, btnH);  // Hammer -> [I] Gear/Craft
        charAltBtnRect.set(hudX + 704f * s, btnY, btnW, btnH);       // Scales -> [C] Stats
        pauseBtnRect.set(hudX + 742f * s, btnY, btnW, btnH);         // Gear -> [ESC] Pause Menu

        // Pulsing golden aura + point badge on Passive Tree Book button when points are unspent!
        int pts = player.getUnspentPassivePoints();
        if (pts > 0) {
            float pulse = 0.60f + 0.40f * MathUtils.sin(stateTime * 6.5f);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(1.0f, 0.80f, 0.24f, 0.35f + 0.30f * pulse);
            batch.draw(assets.getSoftGlowTex(), passiveBtnRect.x - 14f * s, passiveBtnRect.y - 14f * s,
                    passiveBtnRect.width + 28f * s, passiveBtnRect.height + 28f * s);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);

            batch.setColor(1.0f, 0.88f, 0.38f, 0.85f + 0.15f * pulse);
            drawHollowRect(batch, assets, passiveBtnRect.x, passiveBtnRect.y, passiveBtnRect.width, passiveBtnRect.height, 2.0f);
            drawCenteredText(batch, small, "+" + pts, passiveBtnRect.x + passiveBtnRect.width * 0.5f,
                    passiveBtnRect.y + passiveBtnRect.height + 13f, new Color(0.42f, 0.98f, 0.86f, 1f));
        }

        // Hover highlights & crisp floating labels on all 6 sculpted menu buttons
        drawMenuButtonHover(batch, assets, charBtnRect, "[C] Stats", mx, my);
        drawMenuButtonHover(batch, assets, passiveBtnRect, pts > 0 ? ("[P] Passives (+" + pts + ")") : "[P] Passive Tree", mx, my);
        drawMenuButtonHover(batch, assets, inventoryBtnRect, "[I] Inventory", mx, my);
        drawMenuButtonHover(batch, assets, inventoryAltBtnRect, "[I] Craft & Gear", mx, my);
        drawMenuButtonHover(batch, assets, charAltBtnRect, "[C] Character", mx, my);
        drawMenuButtonHover(batch, assets, pauseBtnRect, "[ESC] Pause", mx, my);

        // 9. Live Level Badge (x = 22..88, y_top = 236..256) & Violet-Gold Experience Bar (x = 96..976, y_top = 238..253)
        float lvCx = hudX + 55f * s;
        float lvTextY = hudY + (HUD_TEX_H - 239f) * s;
        drawCenteredText(batch, small, "Lv. " + player.getLevel(), lvCx, lvTextY, new Color(0.96f, 0.86f, 0.56f, 1f));

        float xpX = hudX + 97f * s;
        float xpY = hudY + (HUD_TEX_H - 253f) * s;
        float xpW = 878f * s;
        float xpH = 14f * s;
        float xpFrac = MathUtils.clamp((float) player.getXp() / Math.max(1, player.getXpToNextLevel()), 0f, 1f);
        float fillW = xpW * xpFrac;

        if (fillW > 1f) {
            // Royal amethyst-violet base fill matching Image 1
            batch.setColor(0.44f, 0.22f, 0.72f, 0.96f);
            batch.draw(assets.getWhitePixel(), xpX, xpY, fillW, xpH);
            // Bright luminous upper lavender energy band
            batch.setColor(0.74f, 0.54f, 0.98f, 0.72f);
            batch.draw(assets.getWhitePixel(), xpX, xpY + xpH * 0.48f, fillW, xpH * 0.36f);
            // Leading radiant spark tip
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
            batch.setColor(0.95f, 0.84f, 1.0f, 0.55f);
            batch.draw(assets.getSoftGlowTex(), xpX + fillW - 14f * s, xpY - 6f * s, 28f * s, xpH + 12f * s);
            batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        }

        // Subtle 10% PoE segment notches
        batch.setColor(0.08f, 0.05f, 0.10f, 0.55f);
        for (int seg = 1; seg < 10; seg++) {
            batch.draw(assets.getWhitePixel(), xpX + (xpW * seg / 10f), xpY, 1.4f, xpH);
        }
        batch.setColor(Color.WHITE);

        int xpPct = Math.round(xpFrac * 100f);
        drawCenteredText(batch, small,
                "EXP  " + player.getXp() + " / " + player.getXpToNextLevel() + "  (" + xpPct + "%)",
                xpX + xpW * 0.5f, xpY + xpH - 1f, new Color(0.98f, 0.95f, 0.90f, 0.96f));

        // 10. Ornate Top Boss / Target Health Bar
        Enemy barTarget = null;
        if (boss != null && boss.isAlive() && (boss.isAggroed() || boss == hoveredEnemy)) {
            barTarget = boss;
        } else if (hoveredEnemy != null && hoveredEnemy.isAlive()) {
            barTarget = hoveredEnemy;
        }
        if (barTarget != null) {
            renderTargetBar(batch, assets, barTarget, sw, sh, stateTime);
        }

        // 11. Top-Right Ornate Gothic Minimap + Hanging Quests Panel (from Image 1!)
        renderTopRightMinimapAndQuests(batch, assets, player, enemies, map, gateUnlocked, questObjective, sw, sh, stateTime);

        // 12. Center Notification Banner
        if (bannerAlpha > 0.01f && bannerText != null && !bannerText.isBlank()) {
            layout.setText(heading, bannerText);
            float bw = layout.width + 54f;
            float bh = 44f;
            float bx = (sw - bw) * 0.5f;
            float by = sh * 0.76f;
            drawBorderedRect(batch, assets, bx, by, bw, bh,
                    new Color(0.06f, 0.05f, 0.045f, 0.92f * bannerAlpha),
                    new Color(0.90f, 0.72f, 0.36f, 0.96f * bannerAlpha), 1.8f);
            heading.setColor(0.98f, 0.88f, 0.58f, bannerAlpha);
            heading.draw(batch, bannerText, bx + 27f, by + 31f);
            heading.setColor(Color.WHITE);
        }

        // 13. PoE Skill Picker Popup (floats neatly above the sculpted gothic action bar!)
        if (openPickerSlot != null) {
            renderSkillPickerPopup(batch, assets, player, hudY + hudH * 0.82f);
        }

        batch.setColor(Color.WHITE);
    }

    private void drawMenuButtonHover(SpriteBatch batch, GameAssets assets, Rectangle rect, String label, float mx, float my) {
        if (!rect.contains(mx, my)) return;
        batch.setColor(1.0f, 0.88f, 0.52f, 0.22f);
        batch.draw(assets.getWhitePixel(), rect.x, rect.y, rect.width, rect.height);
        batch.setColor(1.0f, 0.88f, 0.52f, 0.95f);
        drawHollowRect(batch, assets, rect.x, rect.y, rect.width, rect.height, 1.8f);

        BitmapFont small = assets.getSmallFont();
        layout.setText(small, label);
        float tw = layout.width + 14f;
        float th = 22f;
        float tx = rect.x + rect.width * 0.5f - tw * 0.5f;
        float ty = rect.y + rect.height + 8f;
        drawBorderedRect(batch, assets, tx, ty, tw, th,
                new Color(0.05f, 0.045f, 0.05f, 0.96f), new Color(0.86f, 0.72f, 0.38f, 0.96f), 1.2f);
        small.setColor(0.98f, 0.90f, 0.64f, 1f);
        small.draw(batch, label, tx + 7f, ty + 15.5f);
        batch.setColor(Color.WHITE);
    }

    private void renderHotbarSkillTagTooltip(SpriteBatch batch, GameAssets assets, SkillType skill, Player player, float cx, float bottomY) {
        var def = com.jpoe.service.SkillAndAuraRegistry.getDefault().getSkill(skill);
        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        String title = def != null ? def.getName() : skill.getDisplayName();
        String weaponLine = (def != null && def.getAllowedWeaponsLabel() != null)
                ? "Armas: " + def.getAllowedWeaponsLabel()
                : "Armas: Qualquer";
        String costLine = String.format("Mana: %.0f  |  Recarga: %.2fs  |  Área: %.0f%%",
                player.getSkillManaCost(skill), player.getSkillMaxCooldown(skill), player.getSkillAoEMultiplier(skill) * 100f);
        String effectLine = (def != null && !def.getDetailedEffects().isEmpty())
                ? def.getDetailedEffects().get(0)
                : (def != null && def.getDescription() != null ? def.getDescription() : "");

        float tw = 350f;
        float th = 108f;
        float sw = Gdx.graphics.getWidth();
        float tx = MathUtils.clamp(cx - tw * 0.5f, 12f, sw - tw - 12f);
        float ty = bottomY;

        drawBorderedRect(batch, assets, tx, ty, tw, th,
                new Color(0.045f, 0.042f, 0.055f, 0.96f), new Color(0.84f, 0.68f, 0.36f, 0.98f), 1.6f);

        ui.setColor(0.98f, 0.88f, 0.56f, 1f);
        ui.draw(batch, title, tx + 10f, ty + th - 9f);

        // Color-coded PoE SkillTag pills row!
        float pillX = tx + 10f;
        float pillY = ty + th - 48f;
        for (com.jpoe.domain.SkillTag tag : skill.getTags()) {
            String tLabel = tag.name();
            layout.setText(small, tLabel);
            float pw = layout.width + 10f;
            if (pillX + pw > tx + tw - 8f) break;
            Color tc = switch (tag) {
                case FIRE -> new Color(0.75f, 0.22f, 0.08f, 0.92f);
                case COLD -> new Color(0.12f, 0.45f, 0.72f, 0.92f);
                case LIGHTNING -> new Color(0.24f, 0.42f, 0.82f, 0.92f);
                case CHAOS -> new Color(0.48f, 0.14f, 0.68f, 0.92f);
                case PHYSICAL, MELEE -> new Color(0.46f, 0.18f, 0.14f, 0.92f);
                case AREA, PROJECTILE, CHANNELING -> new Color(0.14f, 0.44f, 0.28f, 0.92f);
                case SPELL -> new Color(0.18f, 0.28f, 0.62f, 0.92f);
                default -> new Color(0.22f, 0.20f, 0.24f, 0.92f);
            };
            drawBorderedRect(batch, assets, pillX, pillY, pw, 16f, tc, new Color(0.85f, 0.78f, 0.58f, 0.75f), 1f);
            small.setColor(Color.WHITE);
            small.draw(batch, tLabel, pillX + 5f, pillY + 12.5f);
            pillX += pw + 4f;
        }

        small.setColor(0.76f, 0.88f, 1.0f, 0.96f);
        small.draw(batch, costLine, tx + 10f, ty + 46f);
        small.setColor(0.88f, 0.78f, 0.58f, 0.95f);
        small.draw(batch, weaponLine, tx + 10f, ty + 30f);
        small.setColor(0.84f, 0.86f, 0.82f, 0.95f);
        if (effectLine.length() > 54) effectLine = effectLine.substring(0, 51) + "...";
        small.draw(batch, effectLine, tx + 10f, ty + 14f);
        batch.setColor(Color.WHITE);
    }

    private void drawGlobeLiquid(ShapeRenderer shapes, float cx, float cy, float r, float fillFrac,
                                 Color deepLiquid, Color brightLiquid, boolean pulsing, float time, float phase) {
        fillFrac = MathUtils.clamp(fillFrac, 0f, 1f);
        shapes.begin(ShapeRenderer.ShapeType.Filled);

        // Dark recessed obsidian interior
        shapes.setColor(0.05f, 0.04f, 0.05f, 0.99f);
        shapes.circle(cx, cy, r, 52);

        // Swirling liquid clipped inside sphere with animated meniscus wave!
        float baseFillTop = (cy - r) + (2f * r * fillFrac);
        float pulse = pulsing ? (0.14f * MathUtils.sin(time * 9.5f)) : 0f;
        int steps = 52;
        float stepH = (2f * r) / steps;
        for (int i = 0; i < steps; i++) {
            float y0 = (cy - r) + i * stepH;
            float wave = (fillFrac > 0.03f && fillFrac < 0.97f)
                    ? MathUtils.sin(time * 3.4f + phase + i * 0.2f) * 2.6f
                    : 0f;
            float top = baseFillTop + wave;
            if (y0 >= top) break;

            float ym = y0 + stepH * 0.5f;
            float dy = ym - cy;
            if (Math.abs(dy) >= r - 0.8f) continue;
            float halfW = (float) Math.sqrt((r - 0.8f) * (r - 0.8f) - dy * dy);
            float t = (float) i / steps;
            float surfaceDist = Math.max(0f, top - y0);
            float surfaceGlow = (surfaceDist < 6.5f && fillFrac > 0.04f) ? 0.24f * (1f - surfaceDist / 6.5f) : 0f;

            float rr = MathUtils.clamp(MathUtils.lerp(deepLiquid.r, brightLiquid.r, t) + pulse + surfaceGlow, 0f, 1f);
            float gg = MathUtils.clamp(MathUtils.lerp(deepLiquid.g, brightLiquid.g, t) + pulse + surfaceGlow, 0f, 1f);
            float bb = MathUtils.clamp(MathUtils.lerp(deepLiquid.b, brightLiquid.b, t) + pulse + surfaceGlow, 0f, 1f);
            shapes.setColor(rr, gg, bb, 0.99f);
            shapes.rect(cx - halfW, y0, halfW * 2f, Math.min(stepH + 0.9f, top - y0));
        }
        shapes.end();
    }

    private void drawFlaskSlot(SpriteBatch batch, GameAssets assets, float x, float y, float w, float h,
                               String key, Texture icon, float fillRatio, int charges, Color liquidColor, boolean disabled) {
        drawBorderedRect(batch, assets, x, y, w, h,
                new Color(0.06f, 0.055f, 0.065f, 0.96f), new Color(0.58f, 0.46f, 0.28f, 0.96f), 1.4f);

        float clampedFill = disabled ? 0f : MathUtils.clamp(fillRatio, 0f, 1f);
        float fillH = (h - 4f) * clampedFill;
        if (fillH > 0f) {
            batch.setColor(liquidColor.r, liquidColor.g, liquidColor.b, 0.38f);
            batch.draw(assets.getWhitePixel(), x + 2f, y + 2f, w - 4f, fillH);
        }
        batch.setColor(disabled ? new Color(0.32f, 0.30f, 0.30f, 0.65f)
                : (charges >= 10 ? Color.WHITE : new Color(0.50f, 0.50f, 0.52f, 0.85f)));
        batch.draw(icon, x + 3f, y + 5f, w - 6f, h - 10f);
        batch.setColor(Color.WHITE);

        BitmapFont small = assets.getSmallFont();
        small.setColor(0.98f, 0.88f, 0.58f, 1f);
        small.draw(batch, key, x + 3f, y + h - 3f);
        drawCenteredText(batch, small, disabled ? "--" : String.valueOf(charges),
                x + w * 0.5f, y + 13f, disabled ? new Color(0.6f, 0.35f, 0.35f, 0.9f) : Color.WHITE);
    }

    private void drawEmptyFlaskSlot(SpriteBatch batch, GameAssets assets, float x, float y, float w, float h, String key) {
        drawBorderedRect(batch, assets, x, y, w, h,
                new Color(0.05f, 0.048f, 0.055f, 0.88f), new Color(0.36f, 0.30f, 0.20f, 0.85f), 1.2f);
        // Subtle silhouette of an empty glass flask outline
        batch.setColor(0.18f, 0.16f, 0.15f, 0.55f);
        batch.draw(assets.getWhitePixel(), x + w * 0.35f, y + h * 0.68f, w * 0.30f, h * 0.16f);
        batch.draw(assets.getWhitePixel(), x + w * 0.22f, y + h * 0.16f, w * 0.56f, h * 0.50f);
        batch.setColor(Color.WHITE);
        BitmapFont small = assets.getSmallFont();
        small.setColor(0.52f, 0.48f, 0.42f, 0.85f);
        small.draw(batch, key, x + 3f, y + h - 3f);
    }

    private void drawAssignableSkillSlot(SpriteBatch batch, GameAssets assets, float x, float y, float size,
                                         HotbarSlot slot, Player player, float stateTime) {
        SkillType bound = player.getBoundSkill(slot);
        boolean pickerSelected = (openPickerSlot == slot);
        boolean unlocked = bound != null && player.isSkillUnlocked(bound);
        float manaCost = (bound != null && unlocked) ? player.getSkillManaCost(bound) : 0f;
        boolean enoughResource = bound == null || player.canAffordSkillCost(manaCost);
        float cd = (bound != null) ? player.getSkillCooldown(bound) : 0f;
        float maxCd = (bound != null) ? Math.max(0.01f, player.getSkillMaxCooldown(bound)) : 1f;

        Color border = pickerSelected
                ? new Color(1.0f, 0.90f, 0.42f, 1f)
                : (unlocked ? new Color(0.76f, 0.62f, 0.36f, 1f) : new Color(0.36f, 0.30f, 0.24f, 0.92f));
        drawBorderedRect(batch, assets, x, y, size, size, new Color(0.055f, 0.05f, 0.06f, 0.98f), border, pickerSelected ? 2.4f : 1.7f);

        BitmapFont small = assets.getSmallFont();
        if (bound != null) {
            Texture icon = assets.getSkillIcon(bound);
            if (icon != null) {
                if (unlocked) {
                    batch.setColor(enoughResource ? Color.WHITE : new Color(0.45f, 0.55f, 0.85f, 0.85f));
                } else {
                    batch.setColor(0.24f, 0.22f, 0.24f, 0.52f);
                }
                batch.draw(icon, x + 2.5f, y + 2.5f, size - 5f, size - 5f);
                if (unlocked && cd > 0f) {
                    float frac = MathUtils.clamp(cd / maxCd, 0f, 1f);
                    batch.setColor(0f, 0f, 0f, 0.68f);
                    batch.draw(assets.getWhitePixel(), x + 2.5f, y + 2.5f, size - 5f, (size - 5f) * frac);
                }
            }
            batch.setColor(Color.WHITE);

            // Iconic PoE Support Gem badges (M, F, A, E, C, L) in top-right of skill slot
            if (unlocked) {
                SkillSupportSummary sup = player.getSupportSummary(bound);
                List<SupportGemType> linked = sup.supports();
                for (int i = 0; i < Math.min(3, linked.size()); i++) {
                    SupportGemType sGem = linked.get(i);
                    float bx = x + size - 15f - i * 13f;
                    float by = y + size - 16f;
                    drawBorderedRect(batch, assets, bx, by, 13f, 14f,
                            sGem.getColor().getFillColor(), sGem.getColor().getRingColor(), 1.0f);
                    small.setColor(Color.WHITE);
                    small.draw(batch, sGem.getBadgeLetter(), bx + 2.5f, by + 12f);
                }
            }
        } else {
            boolean hasUnboundGem = false;
            for (SkillType st : player.getSocketedActiveSkills()) {
                if (!player.isSkillBoundAnywhere(st)) {
                    hasUnboundGem = true;
                    break;
                }
            }
            float p = hasUnboundGem ? (0.55f + 0.45f * MathUtils.sin(stateTime * 5.5f)) : 0.28f;
            drawCenteredText(batch, assets.getUiFont(), "+", x + size * 0.5f, y + size * 0.58f,
                    hasUnboundGem ? new Color(0.42f, 0.96f, 0.80f, p) : new Color(0.48f, 0.44f, 0.38f, 0.60f));
        }

        // Hotkey label plate (LMB / RMB / Q / W / E / R)
        batch.setColor(0.05f, 0.04f, 0.04f, 0.78f);
        batch.draw(assets.getWhitePixel(), x + 2f, y + 2f, 28f, 14f);
        batch.setColor(Color.WHITE);
        small.setColor(unlocked ? new Color(0.98f, 0.90f, 0.58f, 1f) : new Color(0.62f, 0.58f, 0.54f, 0.92f));
        small.draw(batch, slot.getLabel(), x + 4f, y + 13.5f);

        if (bound != null && !unlocked) {
            drawCenteredText(batch, small, "NO GEM", x + size * 0.5f, y + size * 0.56f, new Color(0.95f, 0.32f, 0.30f, 0.98f));
        } else if (bound != null && cd > 0.05f) {
            drawCenteredText(batch, assets.getUiFont(), String.format("%.1f", cd), x + size * 0.5f, y + size * 0.60f, Color.WHITE);
        } else if (bound != null && manaCost > 0f) {
            small.setColor(player.getPassives().bloodMagic()
                    ? new Color(1f, 0.36f, 0.32f, 0.98f)
                    : new Color(0.48f, 0.78f, 1f, 0.98f));
            small.draw(batch, String.format("%.0f", manaCost), x + size - 17f, y + 13.5f);
        }
    }

    private void renderSkillPickerPopup(SpriteBatch batch, GameAssets assets, Player player, float anchorTopY) {
        Rectangle anchor = skillSlotRects.get(openPickerSlot);
        List<SkillType> options = player.getAssignableSkills(openPickerSlot);
        boolean allowClear = (openPickerSlot != HotbarSlot.LMB);
        int totalRows = options.size() + (allowClear ? 1 : 0);

        float rowH = 38f;
        float popW = 248f;
        float popH = 34f + totalRows * rowH + 8f;
        float popX = MathUtils.clamp(anchor.x + anchor.width * 0.5f - popW * 0.5f, 16f, Gdx.graphics.getWidth() - popW - 16f);
        float popY = anchorTopY + 8f;
        pickerPanelRect.set(popX, popY, popW, popH);

        drawBorderedRect(batch, assets, popX, popY, popW, popH,
                new Color(0.055f, 0.05f, 0.06f, 0.98f), new Color(0.84f, 0.70f, 0.36f, 0.98f), 2.0f);

        BitmapFont small = assets.getSmallFont();
        small.setColor(0.96f, 0.84f, 0.50f, 1f);
        small.draw(batch, "ASSIGN SKILL TO  [" + openPickerSlot.getLabel() + "]", popX + 12f, popY + popH - 11f);

        pickerOptionRects.clear();
        pickerOptionSkills.clear();

        float mx = Gdx.input.getX();
        float my = Gdx.graphics.getHeight() - Gdx.input.getY();
        float ry = popY + popH - 32f - rowH;

        for (SkillType st : options) {
            Rectangle rr = new Rectangle(popX + 8f, ry, popW - 16f, rowH - 4f);
            pickerOptionRects.add(rr);
            pickerOptionSkills.add(st);

            boolean hov = rr.contains(mx, my);
            boolean current = (player.getBoundSkill(openPickerSlot) == st);
            Color bg = hov ? new Color(0.24f, 0.19f, 0.10f, 0.98f)
                    : (current ? new Color(0.14f, 0.16f, 0.12f, 0.95f) : new Color(0.09f, 0.085f, 0.095f, 0.94f));
            drawBorderedRect(batch, assets, rr.x, rr.y, rr.width, rr.height, bg,
                    hov ? Color.WHITE : (current ? new Color(0.45f, 0.92f, 0.55f, 1f) : new Color(0.36f, 0.32f, 0.26f, 0.9f)), 1.2f);

            Texture ic = assets.getSkillIcon(st);
            if (ic != null) {
                batch.setColor(Color.WHITE);
                batch.draw(ic, rr.x + 4f, rr.y + 3f, 28f, 28f);
            }
            small.setColor(hov ? Color.WHITE : new Color(0.92f, 0.88f, 0.80f, 1f));
            small.draw(batch, st.getDisplayName(), rr.x + 38f, rr.y + 22f);

            SkillSupportSummary sup = player.getSupportSummary(st);
            if (!sup.supports().isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (SupportGemType sGem : sup.supports()) sb.append("[").append(sGem.getBadgeLetter()).append("]");
                small.setColor(0.38f, 0.96f, 0.80f, 1f);
                small.draw(batch, sb.toString(), rr.x + rr.width - 10f - sb.length() * 6.5f, rr.y + 22f);
            }
            ry -= rowH;
        }

        if (allowClear) {
            Rectangle rr = new Rectangle(popX + 8f, ry, popW - 16f, rowH - 4f);
            pickerOptionRects.add(rr);
            pickerOptionSkills.add(null);
            boolean hov = rr.contains(mx, my);
            drawBorderedRect(batch, assets, rr.x, rr.y, rr.width, rr.height,
                    hov ? new Color(0.28f, 0.10f, 0.10f, 0.96f) : new Color(0.09f, 0.08f, 0.085f, 0.94f),
                    hov ? new Color(1f, 0.5f, 0.45f, 1f) : new Color(0.35f, 0.26f, 0.26f, 0.9f), 1.2f);
            drawCenteredText(batch, small, "Clear Slot (Unbind)", rr.x + rr.width * 0.5f, rr.y + 22f, new Color(0.90f, 0.58f, 0.54f, 1f));
        }
        batch.setColor(Color.WHITE);
    }

    private void renderTargetBar(SpriteBatch batch, GameAssets assets, Enemy target, float sw, float sh, float stateTime) {
        boolean boss = target.isBoss();
        float w = boss ? 510f : 280f;
        float h = boss ? 26f : 16f;
        float x = (sw - w) * 0.5f;
        float y = sh - (boss ? 70f : 54f);

        Color nameCol = switch (target.getRarity()) {
            case MAGIC -> new Color(0.54f, 0.74f, 1.0f, 1f);
            case RARE -> new Color(1.0f, 0.90f, 0.44f, 1f);
            case UNIQUE_BOSS -> new Color(0.98f, 0.66f, 0.30f, 1f);
            default -> new Color(0.94f, 0.90f, 0.84f, 1f);
        };
        Color border = boss ? new Color(0.88f, 0.54f, 0.22f, 1f)
                : (target.getRarity() == com.jpoe.domain.MonsterRarity.RARE ? new Color(0.95f, 0.82f, 0.32f, 1f)
                : (target.getRarity() == com.jpoe.domain.MonsterRarity.MAGIC ? new Color(0.45f, 0.65f, 0.98f, 1f)
                : new Color(0.56f, 0.46f, 0.32f, 0.95f)));
        drawBorderedRect(batch, assets, x - 4f, y - 4f, w + 8f, h + 8f,
                new Color(0.05f, 0.035f, 0.035f, 0.95f), border, boss ? 2.4f : 1.5f);

        float ratio = target.getLifeRatio();
        boolean p2 = boss && target.getBossPhase() == 2;
        float rageGlow = p2 ? (0.10f * MathUtils.sin(stateTime * 8f)) : 0f;
        batch.setColor(p2 ? Math.min(1f, 0.92f + rageGlow) : 0.78f, p2 ? 0.14f : 0.11f, 0.10f, 1f);
        batch.draw(assets.getWhitePixel(), x, y, w * ratio, h);
        batch.setColor(1f, 0.65f, 0.55f, 0.24f);
        batch.draw(assets.getWhitePixel(), x, y + h * 0.55f, w * ratio, h * 0.42f);
        batch.setColor(Color.WHITE);

        if (boss) {
            drawCenteredText(batch, assets.getHeadingFont(), target.getType().getDisplayName().toUpperCase(),
                    sw * 0.5f, y + h + 30f, nameCol);
            String mods = p2
                    ? "UNIQUE BOSS  •  ENRAGED (PHASE II)  •  BRUTAL SHOCKWAVES"
                    : "UNIQUE BOSS  •  BRUTAL STRIKES  •  UNDYING RAGE";
            drawCenteredText(batch, assets.getSmallFont(), mods, sw * 0.5f, y - 10f, new Color(0.90f, 0.80f, 0.64f, 0.95f));
            drawCenteredText(batch, assets.getSmallFont(),
                    String.format("%.0f / %.0f", target.getLife(), target.getMaxLife()),
                    sw * 0.5f, y + 18f, Color.WHITE);
        } else {
            String title = (target.getDisplayNameOverride() != null && !target.getDisplayNameOverride().isBlank())
                    ? target.getDisplayNameOverride()
                    : target.getType().getDisplayName();
            drawCenteredText(batch, assets.getUiFont(), title, sw * 0.5f, y + h + 21f, nameCol);
            if (!target.getMonsterModNames().isEmpty()) {
                drawCenteredText(batch, assets.getSmallFont(), String.join("  •  ", target.getMonsterModNames()),
                        sw * 0.5f, y - 10f, nameCol);
            }
        }
    }

    /**
     * Renders the sculpted Top-Right Gothic Compass Minimap & Hanging Quests Scroll from Image 1!
     */
    private void renderTopRightMinimapAndQuests(SpriteBatch batch, GameAssets assets, Player player, List<Enemy> enemies,
                                                TwilightStrandMap map, boolean gateUnlocked, String questObjective,
                                                float sw, float sh, float stateTime) {
        float trS = Math.min(1.16f, (sh * 0.44f) / TR_TEX_H);
        float trW = TR_TEX_W * trS;
        float trH = TR_TEX_H * trS;
        float trX = sw - trW - 10f;
        float trY = sh - trH - 6f;

        batch.setColor(Color.WHITE);
        batch.draw(assets.getHudTopRightOrnateTex(), trX, trY, trW, trH);

        // 1. Live Coastal Minimap inside the sculpted upper frame (x = 34..182, y_top = 28..124)
        float mmX = trX + 36f * trS;
        float mmY = trY + (TR_TEX_H - 122f) * trS;
        float mmW = 144f * trS;
        float mmH = 92f * trS;

        // Subtle coastal sand corridor silhouette inside dark obsidian minimap
        batch.setColor(0.24f, 0.21f, 0.18f, 0.62f);
        batch.draw(assets.getWhitePixel(), mmX + 3f, mmY + mmH * 0.22f, mmW - 6f, mmH * 0.54f);
        batch.setColor(0.10f, 0.16f, 0.22f, 0.42f);
        batch.draw(assets.getWhitePixel(), mmX + 3f, mmY + 3f, mmW - 6f, mmH * 0.18f);

        float sx = (mmW - 8f) / TwilightStrandMap.WORLD_WIDTH;
        float sy = (mmH - 16f) / TwilightStrandMap.WORLD_HEIGHT;
        float ox = mmX + 4f;
        float oy = mmY + 12f;

        MapProp chest = map.getShipwreckChest();
        if (chest != null && !chest.isOpened()) {
            batch.setColor(0.98f, 0.82f, 0.28f, 1f);
            batch.draw(assets.getWhitePixel(), ox + chest.getX() * sx - 3f, oy + chest.getY() * sy - 3f, 6f, 6f);
        }

        MapProp gate = map.getIronGate();
        batch.setColor(gateUnlocked ? new Color(1f, 0.88f, 0.30f, 1f) : new Color(0.55f, 0.58f, 0.64f, 0.9f));
        batch.draw(assets.getWhitePixel(), ox + gate.getX() * sx - 3.5f, oy + gate.getY() * sy - 3.5f, 7f, 7f);

        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;
            if (e.isBoss()) {
                float p = 0.72f + 0.28f * MathUtils.sin(stateTime * 6f);
                batch.setColor(1f, 0.38f, 0.14f, p);
                batch.draw(assets.getWhitePixel(), ox + e.getX() * sx - 4f, oy + e.getY() * sy - 4f, 8f, 8f);
            } else {
                batch.setColor(0.88f, 0.22f, 0.20f, 0.88f);
                batch.draw(assets.getWhitePixel(), ox + e.getX() * sx - 2f, oy + e.getY() * sy - 2f, 4f, 4f);
            }
        }

        batch.setColor(0.32f, 0.98f, 0.48f, 1f);
        batch.draw(assets.getWhitePixel(), ox + player.getX() * sx - 3.5f, oy + player.getY() * sy - 3.5f, 7f, 7f);
        batch.setColor(Color.WHITE);

        BitmapFont small = assets.getSmallFont();
        drawCenteredText(batch, small, "The Twilight Strand", mmX + mmW * 0.5f, mmY + 13f, new Color(0.88f, 0.80f, 0.58f, 0.92f));

        // 2. Hanging Quests Panel (inner obsidian canvas: x = 14..204, y_top = 168..286)
        float qX = trX + 20f * trS;
        float qTopY = trY + (TR_TEX_H - 172f) * trS;
        float qBottomY = trY + (TR_TEX_H - 282f) * trS;
        float qMaxW = 178f * trS;

        small.setColor(0.98f, 0.82f, 0.40f, 1f);
        small.draw(batch, "!  Enemy at the Gate", qX, qTopY);

        // Word-wrap the current quest objective neatly inside the hanging scroll
        List<String> lines = wrapText(small, questObjective, qMaxW - 14f);
        float ly = qTopY - 22f;
        for (int i = 0; i < Math.min(3, lines.size()); i++) {
            if (i == 0) {
                batch.setColor(0.86f, 0.74f, 0.44f, 0.95f);
                drawHollowRect(batch, assets, qX + 2f, ly - 10f, 8f, 8f, 1.2f);
                batch.setColor(Color.WHITE);
            }
            small.setColor(0.90f, 0.88f, 0.82f, 0.96f);
            small.draw(batch, lines.get(i), qX + 14f, ly);
            ly -= 16f;
        }

        // Secondary objective / status reminder + compact hotkeys at bottom of quest scroll
        float hintY = Math.max(qBottomY + 26f, ly - 10f);
        small.setColor(0.54f, 0.76f, 0.96f, 0.95f);
        small.draw(batch, "Click Skill Bar to Bind", qX + 2f, hintY);
        small.setColor(0.70f, 0.66f, 0.58f, 0.92f);
        small.draw(batch, "[K] Codex  [I] Gear  [C] Stats  [P] Tree", qX + 2f, hintY - 16f);
        batch.setColor(Color.WHITE);
    }

    private List<String> wrapText(BitmapFont font, String text, float maxW) {
        List<String> out = new ArrayList<>();
        if (text == null || text.isBlank()) return out;
        String[] words = text.split("\\s+");
        StringBuilder cur = new StringBuilder();
        for (String w : words) {
            String candidate = cur.isEmpty() ? w : cur + " " + w;
            layout.setText(font, candidate);
            if (layout.width > maxW && !cur.isEmpty()) {
                out.add(cur.toString());
                cur.setLength(0);
                cur.append(w);
            } else {
                cur.setLength(0);
                cur.append(candidate);
            }
        }
        if (!cur.isEmpty()) out.add(cur.toString());
        return out;
    }

    private void drawCenteredText(SpriteBatch batch, BitmapFont font, String text, float cx, float y, Color color) {
        font.setColor(color);
        layout.setText(font, text);
        font.draw(batch, text, cx - layout.width * 0.5f, y);
        font.setColor(Color.WHITE);
    }

    private void drawHollowRect(SpriteBatch batch, GameAssets assets, float x, float y, float w, float h, float bw) {
        batch.draw(assets.getWhitePixel(), x, y, w, bw);
        batch.draw(assets.getWhitePixel(), x, y + h - bw, w, bw);
        batch.draw(assets.getWhitePixel(), x, y, bw, h);
        batch.draw(assets.getWhitePixel(), x + w - bw, y, bw, h);
    }

    private void drawBorderedRect(SpriteBatch batch, GameAssets assets, float x, float y, float w, float h,
                                  Color bg, Color border, float bw) {
        batch.setColor(bg);
        batch.draw(assets.getWhitePixel(), x, y, w, h);
        batch.setColor(border);
        drawHollowRect(batch, assets, x, y, w, h, bw);
        batch.setColor(Color.WHITE);
    }
}
