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
 * - Sculpted Bronze & Glass Crimson Life Globe (bottom-left) & Sapphire Mana Globe (bottom-right)
 * - Animated swirling meniscus surface inside each globe
 * - Dark Basalt Stone & Brass Action Bar with Flasks, 6 Assignable Skill Slots (LMB, RMB, Q, W, E, R)
 *   with PoE Support Gem badges & click-to-assign Skill Picker popup, plus [C], [I], [P] buttons & XP bar
 * - Ornate Top Boss / Target Health Bar, Quest Tracker, Coastal Minimap & Clickable Loot Plates
 */
public class PoeHudRenderer {

    private final GlyphLayout layout = new GlyphLayout();
    private final Vector3 tmpProj = new Vector3();
    private final Rectangle charBtnRect = new Rectangle();
    private final Rectangle inventoryBtnRect = new Rectangle();
    private final Rectangle passiveBtnRect = new Rectangle();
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
        return charBtnRect.contains(screenX, screenY);
    }

    public boolean isInventoryButtonHit(float screenX, float screenY) {
        return inventoryBtnRect.contains(screenX, screenY);
    }

    public boolean isPassiveButtonHit(float screenX, float screenY) {
        return passiveBtnRect.contains(screenX, screenY);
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
            // Clicking a different skill slot switches the picker to that slot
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

        float globeR = 72f;
        float lifeCx = 104f;
        float manaCx = sw - 104f;
        float globeCy = 96f;
        boolean bloodMagic = player.getPassives().bloodMagic();
        float lifeFrac = MathUtils.clamp(player.getLife() / Math.max(1f, player.getMaxLife()), 0f, 1f);
        float manaFrac = bloodMagic ? 0f : MathUtils.clamp(player.getMana() / Math.max(1f, player.getMaxMana()), 0f, 1f);

        // Ambient glow halos behind Life & Mana globes
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        float lowLifeBoost = lifeFrac < 0.35f ? (0.28f + 0.18f * MathUtils.sin(stateTime * 7f)) : 0.16f;
        batch.setColor(0.85f, 0.12f, 0.10f, lowLifeBoost);
        batch.draw(assets.getSoftGlowTex(), lifeCx - 115f, globeCy - 115f, 230f, 230f);
        batch.setColor(bloodMagic ? 0.55f : 0.14f, bloodMagic ? 0.08f : 0.34f, bloodMagic ? 0.08f : 0.92f, 0.16f);
        batch.draw(assets.getSoftGlowTex(), manaCx - 115f, globeCy - 115f, 230f, 230f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);

        // 1. Liquid Fill Pass (ShapeRenderer)
        batch.end();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.setProjectionMatrix(batch.getProjectionMatrix());

        drawGlobeLiquid(shapes, lifeCx, globeCy, globeR, lifeFrac,
                new Color(0.24f, 0.015f, 0.025f, 0.99f), new Color(0.86f, 0.10f, 0.09f, 0.99f),
                player.getLifeFlaskRemaining() > 0f, stateTime, 0f);

        drawGlobeLiquid(shapes, manaCx, globeCy, globeR, manaFrac,
                new Color(0.025f, 0.07f, 0.34f, 0.99f), new Color(0.14f, 0.42f, 0.92f, 0.99f),
                !bloodMagic && player.getManaFlaskRemaining() > 0f, stateTime, 2.2f);

        batch.begin();

        // 2. Sculpted 3D Glass Glare + Ornate Bronze Gothic Frames over each globe!
        float frameSize = globeR * 2.66f;
        batch.setColor(Color.WHITE);
        batch.draw(assets.getHudGlobeGlassTex(), lifeCx - frameSize * 0.5f, globeCy - frameSize * 0.5f, frameSize, frameSize);
        batch.draw(assets.getHudGlobeFrameTex(), lifeCx - frameSize * 0.5f, globeCy - frameSize * 0.5f, frameSize, frameSize);

        batch.draw(assets.getHudGlobeGlassTex(), manaCx - frameSize * 0.5f, globeCy - frameSize * 0.5f, frameSize, frameSize);
        batch.setColor(bloodMagic ? new Color(0.75f, 0.48f, 0.44f, 1f) : Color.WHITE);
        batch.draw(assets.getHudGlobeFrameTex(), manaCx - frameSize * 0.5f, globeCy - frameSize * 0.5f, frameSize, frameSize);
        batch.setColor(Color.WHITE);

        // Globe numbers & gothic labels
        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();
        BitmapFont heading = assets.getHeadingFont();

        drawCenteredText(batch, ui, String.format("%.0f / %.0f", player.getLife(), player.getMaxLife()),
                lifeCx, globeCy + 8f, Color.WHITE);
        drawCenteredText(batch, small, "LIFE", lifeCx, globeCy - 60f, new Color(0.96f, 0.84f, 0.62f, 0.95f));

        if (bloodMagic) {
            drawCenteredText(batch, small, "BLOOD", manaCx, globeCy + 12f, new Color(0.95f, 0.36f, 0.28f, 0.98f));
            drawCenteredText(batch, small, "MAGIC", manaCx, globeCy - 8f, new Color(0.95f, 0.36f, 0.28f, 0.98f));
        } else {
            drawCenteredText(batch, ui, String.format("%.0f / %.0f", player.getMana(), player.getMaxMana()),
                    manaCx, globeCy + 8f, Color.WHITE);
            drawCenteredText(batch, small, "MANA", manaCx, globeCy - 60f, new Color(0.84f, 0.90f, 1f, 0.95f));
        }

        // 3. Ornate Dark Obsidian Stone Action Bar (Bottom Center)
        float barW = 800f;
        float barH = 88f;
        float barX = (sw - barW) * 0.5f;
        float barY = 26f;
        actionBarRect.set(barX, barY, barW, barH);
        drawGothicPanel(batch, assets, barX, barY, barW, barH);

        // Flask Rack (Life [1] & Mana [2])
        drawFlaskSlot(batch, assets, barX + 14f, barY + 12f, 50f, 64f, "1",
                assets.getLifeFlaskTex(),
                (float) player.getLifeFlaskCharges() / balance.getFlasks().getLifeMaxCharges(),
                player.getLifeFlaskCharges(), new Color(0.88f, 0.14f, 0.16f, 0.95f), false);
        drawFlaskSlot(batch, assets, barX + 70f, barY + 12f, 50f, 64f, "2",
                assets.getManaFlaskTex(),
                (float) player.getManaFlaskCharges() / balance.getFlasks().getManaMaxCharges(),
                player.getManaFlaskCharges(), new Color(0.16f, 0.44f, 0.94f, 0.95f), bloodMagic);

        // Ornamental brass pillar divider
        batch.setColor(0.58f, 0.46f, 0.28f, 0.92f);
        batch.draw(assets.getWhitePixel(), barX + 130f, barY + 10f, 3f, barH - 20f);
        batch.setColor(0.14f, 0.10f, 0.08f, 1f);
        batch.draw(assets.getWhitePixel(), barX + 133f, barY + 10f, 1.5f, barH - 20f);
        batch.setColor(Color.WHITE);

        // 6 Assignable PoE Skill Slots: LMB, RMB, Q, W, E, R!
        HotbarSlot[] slots = HotbarSlot.values();
        float slotSize = 58f;
        float slotGap = 7f;
        float slotStartX = barX + 144f;
        float slotY = barY + 15f;
        for (int i = 0; i < slots.length; i++) {
            HotbarSlot slot = slots[i];
            float sx = slotStartX + i * (slotSize + slotGap);
            skillSlotRects.get(slot).set(sx, slotY, slotSize, slotSize);
            drawAssignableSkillSlot(batch, assets, sx, slotY, slotSize, slot, player, stateTime);
        }

        // Brass divider
        batch.setColor(0.58f, 0.46f, 0.28f, 0.92f);
        batch.draw(assets.getWhitePixel(), barX + 538f, barY + 10f, 3f, barH - 20f);
        batch.setColor(Color.WHITE);

        // Character Sheet [C] button
        charBtnRect.set(barX + 550f, barY + 15f, 74f, 58f);
        drawBorderedRect(batch, assets, charBtnRect.x, charBtnRect.y, charBtnRect.width, charBtnRect.height,
                new Color(0.12f, 0.10f, 0.09f, 0.96f), new Color(0.62f, 0.50f, 0.30f, 0.96f), 1.8f);
        drawCenteredText(batch, small, "STATS", charBtnRect.x + 37f, barY + 54f, new Color(0.92f, 0.84f, 0.62f, 1f));
        drawCenteredText(batch, ui, "[ C ]", charBtnRect.x + 37f, barY + 34f, Color.WHITE);

        // Inventory [I] button
        inventoryBtnRect.set(barX + 630f, barY + 15f, 74f, 58f);
        drawBorderedRect(batch, assets, inventoryBtnRect.x, inventoryBtnRect.y, inventoryBtnRect.width, inventoryBtnRect.height,
                new Color(0.12f, 0.10f, 0.09f, 0.96f), new Color(0.62f, 0.50f, 0.30f, 0.96f), 1.8f);
        drawCenteredText(batch, small, "ITEMS", inventoryBtnRect.x + 37f, barY + 54f, new Color(0.92f, 0.84f, 0.62f, 1f));
        drawCenteredText(batch, ui, "[ I ]", inventoryBtnRect.x + 37f, barY + 34f, Color.WHITE);

        // Passives [P] button (pulsing golden-teal aura when points are unspent!)
        passiveBtnRect.set(barX + 710f, barY + 15f, 76f, 58f);
        int pts = player.getUnspentPassivePoints();
        float pulse = pts > 0 ? (0.65f + 0.35f * MathUtils.sin(stateTime * 6f)) : 0f;
        Color pBg = pts > 0
                ? new Color(0.20f + 0.14f * pulse, 0.15f + 0.09f * pulse, 0.06f, 0.98f)
                : new Color(0.12f, 0.10f, 0.09f, 0.96f);
        Color pBorder = pts > 0
                ? new Color(1.0f, 0.86f, 0.36f, 1f)
                : new Color(0.62f, 0.50f, 0.30f, 0.96f);
        drawBorderedRect(batch, assets, passiveBtnRect.x, passiveBtnRect.y, passiveBtnRect.width, passiveBtnRect.height, pBg, pBorder, pts > 0 ? 2.4f : 1.8f);
        drawCenteredText(batch, small, pts > 0 ? ("TREE +" + pts) : "TREE",
                passiveBtnRect.x + 38f, barY + 54f, pts > 0 ? new Color(0.38f, 0.98f, 0.86f, 1f) : new Color(0.92f, 0.84f, 0.62f, 1f));
        drawCenteredText(batch, ui, "[ P ]", passiveBtnRect.x + 38f, barY + 34f, Color.WHITE);

        // 4. Ornate Bottom Experience Bar with segment ticks (just like PoE's 10-segment XP bar!)
        float xpBarY = 6f;
        float xpBarW = Math.min(sw - 380f, 760f);
        float xpBarX = (sw - xpBarW) * 0.5f;
        float xpFrac = MathUtils.clamp((float) player.getXp() / Math.max(1, player.getXpToNextLevel()), 0f, 1f);
        drawBorderedRect(batch, assets, xpBarX, xpBarY, xpBarW, 14f,
                new Color(0.05f, 0.05f, 0.06f, 0.96f), new Color(0.54f, 0.44f, 0.26f, 0.95f), 1.2f);
        batch.setColor(0.82f, 0.68f, 0.26f, 0.94f);
        batch.draw(assets.getWhitePixel(), xpBarX + 1.5f, xpBarY + 1.5f, (xpBarW - 3f) * xpFrac, 11f);
        // 10% segment notch dividers
        batch.setColor(0.08f, 0.06f, 0.05f, 0.72f);
        for (int s = 1; s < 10; s++) {
            batch.draw(assets.getWhitePixel(), xpBarX + (xpBarW * s / 10f), xpBarY + 1f, 1.5f, 12f);
        }
        batch.setColor(Color.WHITE);
        drawCenteredText(batch, small, "Lv " + player.getLevel() + " Marauder   (" + player.getXp() + " / " + player.getXpToNextLevel() + " XP)",
                sw * 0.5f, xpBarY + 12f, new Color(0.98f, 0.95f, 0.86f, 0.98f));

        // 5. Ornate Top Boss / Target Health Bar
        Enemy barTarget = null;
        if (boss != null && boss.isAlive() && (boss.isAggroed() || boss == hoveredEnemy)) {
            barTarget = boss;
        } else if (hoveredEnemy != null && hoveredEnemy.isAlive()) {
            barTarget = hoveredEnemy;
        }
        if (barTarget != null) {
            renderTargetBar(batch, assets, barTarget, sw, sh, stateTime);
        }

        // 6. Top-Left Gothic Quest Tracker
        float qW = 354f;
        float qH = 76f;
        float qX = 18f;
        float qY = sh - qH - 18f;
        drawGothicPanel(batch, assets, qX, qY, qW, qH);
        ui.setColor(0.95f, 0.80f, 0.44f, 1f);
        ui.draw(batch, "ENEMY AT THE GATE", qX + 14f, qY + qH - 13f);
        small.setColor(0.92f, 0.90f, 0.84f, 1f);
        small.draw(batch, questObjective, qX + 14f, qY + qH - 37f);
        small.setColor(0.68f, 0.65f, 0.60f, 0.95f);
        small.draw(batch, "Click Skill Bar to Bind  |  [C] Stats  |  [I] Gear/Gems  |  [P] Tree", qX + 14f, qY + 18f);

        // 7. Top-Right Zone Title & Coastal Minimap
        renderMinimap(batch, assets, player, enemies, map, gateUnlocked, sw, sh);

        // 8. Center Notification Banner
        if (bannerAlpha > 0.01f && bannerText != null && !bannerText.isBlank()) {
            layout.setText(heading, bannerText);
            float bw = layout.width + 54f;
            float bh = 44f;
            float bx = (sw - bw) * 0.5f;
            float by = sh * 0.76f;
            drawBorderedRect(batch, assets, bx, by, bw, bh,
                    new Color(0.06f, 0.05f, 0.045f, 0.90f * bannerAlpha),
                    new Color(0.90f, 0.72f, 0.36f, 0.96f * bannerAlpha), 1.8f);
            heading.setColor(0.98f, 0.88f, 0.58f, bannerAlpha);
            heading.draw(batch, bannerText, bx + 27f, by + 31f);
            heading.setColor(Color.WHITE);
        }

        // 9. PoE Skill Picker Popup (when user clicks any of the 6 skill slots!)
        if (openPickerSlot != null) {
            renderSkillPickerPopup(batch, assets, player);
        }

        batch.setColor(Color.WHITE);
    }

    private void drawGlobeLiquid(ShapeRenderer shapes, float cx, float cy, float r, float fillFrac,
                                 Color deepLiquid, Color brightLiquid, boolean pulsing, float time, float phase) {
        fillFrac = MathUtils.clamp(fillFrac, 0f, 1f);
        shapes.begin(ShapeRenderer.ShapeType.Filled);

        // Dark recessed obsidian interior
        shapes.setColor(0.05f, 0.045f, 0.05f, 0.98f);
        shapes.circle(cx, cy, r, 48);

        // Swirling liquid clipped inside sphere with animated meniscus wave!
        float baseFillTop = (cy - r) + (2f * r * fillFrac);
        float pulse = pulsing ? (0.14f * MathUtils.sin(time * 9.5f)) : 0f;
        int steps = 48;
        float stepH = (2f * r) / steps;
        for (int i = 0; i < steps; i++) {
            float y0 = (cy - r) + i * stepH;
            float wave = (fillFrac > 0.03f && fillFrac < 0.97f)
                    ? MathUtils.sin(time * 3.4f + phase + i * 0.2f) * 2.5f
                    : 0f;
            float top = baseFillTop + wave;
            if (y0 >= top) break;

            float ym = y0 + stepH * 0.5f;
            float dy = ym - cy;
            if (Math.abs(dy) >= r - 1f) continue;
            float halfW = (float) Math.sqrt((r - 1f) * (r - 1f) - dy * dy);
            float t = (float) i / steps;
            // Bright frothy meniscus shimmer near liquid surface
            float surfaceDist = Math.max(0f, top - y0);
            float surfaceGlow = (surfaceDist < 6f && fillFrac > 0.04f) ? 0.22f * (1f - surfaceDist / 6f) : 0f;

            float rr = MathUtils.clamp(MathUtils.lerp(deepLiquid.r, brightLiquid.r, t) + pulse + surfaceGlow, 0f, 1f);
            float gg = MathUtils.clamp(MathUtils.lerp(deepLiquid.g, brightLiquid.g, t) + pulse + surfaceGlow, 0f, 1f);
            float bb = MathUtils.clamp(MathUtils.lerp(deepLiquid.b, brightLiquid.b, t) + pulse + surfaceGlow, 0f, 1f);
            shapes.setColor(rr, gg, bb, 0.98f);
            shapes.rect(cx - halfW, y0, halfW * 2f, Math.min(stepH + 0.8f, top - y0));
        }
        shapes.end();
    }

    private void drawGothicPanel(SpriteBatch batch, GameAssets assets, float x, float y, float w, float h) {
        batch.setColor(0.95f, 0.94f, 0.92f, 0.96f);
        batch.draw(assets.getHudStoneBgTex(), x, y, w, h);

        // Double beveled obsidian + antique bronze border
        batch.setColor(0.06f, 0.05f, 0.045f, 1f);
        drawHollowRect(batch, assets, x - 2f, y - 2f, w + 4f, h + 4f, 2f);
        batch.setColor(0.66f, 0.54f, 0.32f, 0.96f);
        drawHollowRect(batch, assets, x, y, w, h, 2f);
        batch.setColor(0.28f, 0.22f, 0.14f, 0.9f);
        drawHollowRect(batch, assets, x + 3f, y + 3f, w - 6f, h - 6f, 1f);

        // Corner brass studs
        batch.setColor(0.86f, 0.72f, 0.44f, 1f);
        float cs = 5f;
        batch.draw(assets.getWhitePixel(), x + 3f, y + 3f, cs, cs);
        batch.draw(assets.getWhitePixel(), x + w - 3f - cs, y + 3f, cs, cs);
        batch.draw(assets.getWhitePixel(), x + 3f, y + h - 3f - cs, cs, cs);
        batch.draw(assets.getWhitePixel(), x + w - 3f - cs, y + h - 3f - cs, cs, cs);
        batch.setColor(Color.WHITE);
    }

    private void drawFlaskSlot(SpriteBatch batch, GameAssets assets, float x, float y, float w, float h,
                               String key, Texture icon, float fillRatio, int charges, Color liquidColor, boolean disabled) {
        drawBorderedRect(batch, assets, x, y, w, h,
                new Color(0.07f, 0.065f, 0.07f, 0.96f), new Color(0.56f, 0.46f, 0.28f, 0.96f), 1.6f);

        float clampedFill = disabled ? 0f : MathUtils.clamp(fillRatio, 0f, 1f);
        float fillH = (h - 4f) * clampedFill;
        if (fillH > 0f) {
            batch.setColor(liquidColor.r, liquidColor.g, liquidColor.b, 0.34f);
            batch.draw(assets.getWhitePixel(), x + 2f, y + 2f, w - 4f, fillH);
        }
        batch.setColor(disabled ? new Color(0.32f, 0.30f, 0.30f, 0.65f)
                : (charges >= 10 ? Color.WHITE : new Color(0.50f, 0.50f, 0.52f, 0.85f)));
        batch.draw(icon, x + 8f, y + 6f, w - 16f, h - 12f);
        batch.setColor(Color.WHITE);

        BitmapFont small = assets.getSmallFont();
        small.setColor(0.96f, 0.88f, 0.62f, 1f);
        small.draw(batch, key, x + 5f, y + h - 4f);
        small.setColor(disabled ? new Color(0.6f, 0.35f, 0.35f, 0.9f) : Color.WHITE);
        small.draw(batch, disabled ? "--" : String.valueOf(charges), x + w - 21f, y + 15f);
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
                : (unlocked ? new Color(0.76f, 0.62f, 0.38f, 1f) : new Color(0.32f, 0.29f, 0.28f, 0.92f));
        drawBorderedRect(batch, assets, x, y, size, size, new Color(0.055f, 0.055f, 0.065f, 0.98f), border, pickerSelected ? 2.4f : 1.8f);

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

            // Iconic PoE Support Gem badges (M, F, A, E, C, L) in top-right of skill slot!
            if (unlocked) {
                SkillSupportSummary sup = player.getSupportSummary(bound);
                List<SupportGemType> linked = sup.supports();
                for (int i = 0; i < Math.min(3, linked.size()); i++) {
                    SupportGemType s = linked.get(i);
                    float bx = x + size - 15f - i * 13f;
                    float by = y + size - 16f;
                    drawBorderedRect(batch, assets, bx, by, 13f, 14f,
                            s.getColor().getFillColor(), s.getColor().getRingColor(), 1.0f);
                    small.setColor(Color.WHITE);
                    small.draw(batch, s.getBadgeLetter(), bx + 2.5f, by + 12f);
                }
            }
        } else {
            // Subtle "+" hint on empty assignable slots!
            boolean hasUnboundGem = false;
            for (SkillType st : player.getSocketedActiveSkills()) {
                if (!player.isSkillBoundAnywhere(st)) {
                    hasUnboundGem = true;
                    break;
                }
            }
            float p = hasUnboundGem ? (0.55f + 0.45f * MathUtils.sin(stateTime * 5.5f)) : 0.25f;
            drawCenteredText(batch, assets.getUiFont(), "+", x + size * 0.5f, y + size * 0.56f,
                    hasUnboundGem ? new Color(0.42f, 0.96f, 0.80f, p) : new Color(0.45f, 0.42f, 0.38f, 0.55f));
        }

        // Hotkey label (LMB / RMB / Q / W / E / R)
        small.setColor(unlocked ? new Color(0.98f, 0.90f, 0.60f, 1f) : new Color(0.62f, 0.58f, 0.54f, 0.92f));
        small.draw(batch, slot.getLabel(), x + 4f, y + 14f);

        if (bound != null && !unlocked) {
            drawCenteredText(batch, small, "NO GEM", x + size * 0.5f, y + size * 0.56f, new Color(0.95f, 0.32f, 0.30f, 0.98f));
        } else if (bound != null && cd > 0.05f) {
            drawCenteredText(batch, assets.getUiFont(), String.format("%.1f", cd), x + size * 0.5f, y + size * 0.60f, Color.WHITE);
        } else if (bound != null && manaCost > 0f) {
            small.setColor(player.getPassives().bloodMagic()
                    ? new Color(1f, 0.36f, 0.32f, 0.98f)
                    : new Color(0.48f, 0.76f, 1f, 0.98f));
            small.draw(batch, String.format("%.0f", manaCost), x + size - 17f, y + 14f);
        }
    }

    private void renderSkillPickerPopup(SpriteBatch batch, GameAssets assets, Player player) {
        Rectangle anchor = skillSlotRects.get(openPickerSlot);
        List<SkillType> options = player.getAssignableSkills(openPickerSlot);
        boolean allowClear = (openPickerSlot != HotbarSlot.LMB);
        int totalRows = options.size() + (allowClear ? 1 : 0);

        float rowH = 38f;
        float popW = 248f;
        float popH = 34f + totalRows * rowH + 8f;
        float popX = MathUtils.clamp(anchor.x + anchor.width * 0.5f - popW * 0.5f, 16f, Gdx.graphics.getWidth() - popW - 16f);
        float popY = actionBarRect.y + actionBarRect.height + 8f;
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
                for (SupportGemType s : sup.supports()) sb.append("[").append(s.getBadgeLetter()).append("]");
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

        Color border = boss ? new Color(0.88f, 0.54f, 0.22f, 1f) : new Color(0.56f, 0.46f, 0.32f, 0.95f);
        drawBorderedRect(batch, assets, x - 4f, y - 4f, w + 8f, h + 8f,
                new Color(0.05f, 0.035f, 0.035f, 0.95f), border, boss ? 2.4f : 1.5f);

        float ratio = target.getLifeRatio();
        boolean p2 = boss && target.getBossPhase() == 2;
        float rageGlow = p2 ? (0.10f * MathUtils.sin(stateTime * 8f)) : 0f;
        batch.setColor(p2 ? Math.min(1f, 0.92f + rageGlow) : 0.78f, p2 ? 0.14f : 0.11f, 0.10f, 1f);
        batch.draw(assets.getWhitePixel(), x, y, w * ratio, h);
        // Glossy top sheen on health fill
        batch.setColor(1f, 0.65f, 0.55f, 0.24f);
        batch.draw(assets.getWhitePixel(), x, y + h * 0.55f, w * ratio, h * 0.42f);
        batch.setColor(Color.WHITE);

        if (boss) {
            drawCenteredText(batch, assets.getHeadingFont(), target.getType().getDisplayName().toUpperCase(),
                    sw * 0.5f, y + h + 30f, new Color(0.98f, 0.66f, 0.30f, 1f));
            String mods = p2
                    ? "UNIQUE BOSS  •  ENRAGED (PHASE II)  •  BRUTAL SHOCKWAVES"
                    : "UNIQUE BOSS  •  BRUTAL STRIKES  •  UNDYING RAGE";
            drawCenteredText(batch, assets.getSmallFont(), mods, sw * 0.5f, y - 10f, new Color(0.90f, 0.80f, 0.64f, 0.95f));
            drawCenteredText(batch, assets.getSmallFont(),
                    String.format("%.0f / %.0f", target.getLife(), target.getMaxLife()),
                    sw * 0.5f, y + 18f, Color.WHITE);
        } else {
            drawCenteredText(batch, assets.getUiFont(), target.getType().getDisplayName(),
                    sw * 0.5f, y + h + 21f, new Color(0.94f, 0.90f, 0.84f, 1f));
        }
    }

    private void renderMinimap(SpriteBatch batch, GameAssets assets, Player player, List<Enemy> enemies,
                               TwilightStrandMap map, boolean gateUnlocked, float sw, float sh) {
        float mw = 248f;
        float mh = 80f;
        float mx = sw - mw - 18f;
        float my = sh - mh - 42f;

        drawGothicPanel(batch, assets, mx, my, mw, mh);

        assets.getUiFont().setColor(0.92f, 0.82f, 0.58f, 1f);
        assets.getUiFont().draw(batch, "The Twilight Strand", mx + 2f, sh - 16f);

        float sx = mw / TwilightStrandMap.WORLD_WIDTH;
        float sy = mh / TwilightStrandMap.WORLD_HEIGHT;

        batch.setColor(0.28f, 0.25f, 0.21f, 0.55f);
        batch.draw(assets.getWhitePixel(), mx + 5f, my + 18f, mw - 10f, mh - 32f);

        MapProp chest = map.getShipwreckChest();
        if (chest != null && !chest.isOpened()) {
            batch.setColor(0.98f, 0.82f, 0.28f, 1f);
            batch.draw(assets.getWhitePixel(), mx + chest.getX() * sx - 3f, my + chest.getY() * sy - 3f, 6f, 6f);
        }

        MapProp gate = map.getIronGate();
        batch.setColor(gateUnlocked ? new Color(1f, 0.88f, 0.30f, 1f) : new Color(0.55f, 0.55f, 0.60f, 0.9f));
        batch.draw(assets.getWhitePixel(), mx + gate.getX() * sx - 4f, my + gate.getY() * sy - 4f, 8f, 8f);

        for (Enemy e : enemies) {
            if (!e.isAlive()) continue;
            if (e.isBoss()) {
                batch.setColor(1f, 0.38f, 0.14f, 1f);
                batch.draw(assets.getWhitePixel(), mx + e.getX() * sx - 4f, my + e.getY() * sy - 4f, 8f, 8f);
            } else {
                batch.setColor(0.88f, 0.20f, 0.20f, 0.88f);
                batch.draw(assets.getWhitePixel(), mx + e.getX() * sx - 2f, my + e.getY() * sy - 2f, 4f, 4f);
            }
        }

        batch.setColor(0.32f, 0.96f, 0.46f, 1f);
        batch.draw(assets.getWhitePixel(), mx + player.getX() * sx - 3.5f, my + player.getY() * sy - 3.5f, 7f, 7f);
        batch.setColor(Color.WHITE);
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
