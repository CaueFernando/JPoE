package com.jpoe.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.jpoe.domain.CharacterClass;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemCategory;
import com.jpoe.domain.SkillCodex;
import com.jpoe.domain.SkillDefinition;
import com.jpoe.domain.SkillSheetStats;
import com.jpoe.domain.SkillTag;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SupportGemType;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.game.entity.Player;
import com.jpoe.service.CombatService;
import com.jpoe.service.SkillAndAuraRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Torchlight: Infinite-inspired Skill Codex & Focus Budget UI ([K]):
 * - Left column: 6 visual Active Skill Chains (large ornate skill icon + 5 linked Support nodes at a glance).
 * - Right column: Full JSON Skill Detail Card (clear Portuguese effect bullets, Allowed Weapons validation,
 *   Tags, live DPS/Mana/Cooldown), 5 progressive Focus support slots, and one-click Support & Skill pickers!
 * - Secondary "BIBLIOTECA (CLEIDE)" tab shows all 21 STR/DEX/INT skills & 14 Supports with Gold prices
 *   (buying in-world happens with Cleide in Vila do Ednaldo, or directly here once Level & Gold are met!).
 */
public class SkillCodexOverlay {

    private static final float PANEL_W = 980f;
    private static final float PANEL_H = 660f;

    private final GlyphLayout layout = new GlyphLayout();
    private final Rectangle panelRect = new Rectangle();
    private final Rectangle closeBtnRect = new Rectangle();
    private final Rectangle tabConfigureRect = new Rectangle();
    private final Rectangle tabTrainerRect = new Rectangle();

    private final List<Rectangle> activeSlotRowRects = new ArrayList<>();
    private final List<Rectangle> supportSlotRects = new ArrayList<>();
    private final List<Rectangle> pickSkillRects = new ArrayList<>();
    private final List<SkillType> pickSkillOptions = new ArrayList<>();
    private final List<Rectangle> pickSupportRects = new ArrayList<>();
    private final List<SupportGemType> pickSupportOptions = new ArrayList<>();

    private final List<Rectangle> trainerSkillRects = new ArrayList<>();
    private final List<SkillType> trainerSkills = new ArrayList<>();
    private final List<Rectangle> trainerSupportRects = new ArrayList<>();
    private final List<SupportGemType> trainerSupports = new ArrayList<>();

    private int selectedSlotIndex = 0;
    private boolean trainerTabActive = false;
    private boolean closeRequested = false;

    public boolean consumeCloseRequested() {
        if (closeRequested) {
            closeRequested = false;
            return true;
        }
        return false;
    }

    public void openTrainerTab() {
        this.trainerTabActive = true;
    }

    private void computeLayout(Player player) {
        float sw = Gdx.graphics.getWidth();
        float sh = Gdx.graphics.getHeight();
        float px = (sw - PANEL_W) * 0.5f;
        float py = Math.max(82f, (sh - PANEL_H) * 0.5f + 16f);
        panelRect.set(px, py, PANEL_W, PANEL_H);
        closeBtnRect.set(px + PANEL_W - 34f, py + PANEL_H - 34f, 26f, 26f);

        tabConfigureRect.set(px + 20f, py + PANEL_H - 76f, 260f, 28f);
        tabTrainerRect.set(px + 288f, py + PANEL_H - 76f, 280f, 28f);

        // Left column: 6 Torchlight-style Active Skill Chains (Icon + 5 linked mini support circles!)
        activeSlotRowRects.clear();
        float leftX = px + 20f;
        float leftW = 312f;
        float rowH = 78f;
        float rowGap = 7f;
        float startTop = py + PANEL_H - 118f;
        for (int i = 0; i < SkillCodex.MAX_ACTIVE_SLOTS; i++) {
            float ry = startTop - (i + 1) * rowH - i * rowGap;
            activeSlotRowRects.add(new Rectangle(leftX, ry, leftW, rowH));
        }

        // Right column: Detailed Skill Card (top), 5 Progressive Support Slots (mid), Skill & Support Pickers (bottom)
        float rightX = px + 348f;
        float rightW = PANEL_W - 368f;

        supportSlotRects.clear();
        float sGap = 8f;
        float sW = (rightW - sGap * 4f) / 5f;
        float sY = py + PANEL_H - 348f;
        for (int i = 0; i < SkillCodex.MAX_SUPPORTS_PER_SKILL; i++) {
            supportSlotRects.add(new Rectangle(rightX + i * (sW + sGap), sY, sW, 64f));
        }

        // Learned Skills quick-selector strip (up to 21 skills cleanly wrapped in rows of 6)
        pickSkillRects.clear();
        pickSkillOptions.clear();
        if (player != null) {
            pickSkillOptions.addAll(player.getSkillCodex().getUnlockedSkills());
            float chipW = (rightW - 25f) / 6f;
            float chipH = 22f;
            float baseX = rightX;
            float baseY = py + PANEL_H - 394f;
            for (int i = 0; i < pickSkillOptions.size() && i < 18; i++) {
                int col = i % 6;
                int row = i / 6;
                pickSkillRects.add(new Rectangle(baseX + col * (chipW + 5f), baseY - row * (chipH + 4f), chipW, chipH));
            }
        }

        // Compatible Supports Library (auto-filtered by SkillTags of selected skill!)
        pickSupportRects.clear();
        pickSupportOptions.clear();
        if (player != null) {
            SkillType selSkill = player.getSkillCodex().getActiveSlots().get(selectedSlotIndex).getSkill();
            List<SupportGemType> learned = new ArrayList<>(player.getSkillCodex().getUnlockedSupports());
            if (selSkill != null) {
                pickSupportOptions.addAll(SkillAndAuraRegistry.getDefault().filterCompatibleSupports(selSkill, learned));
            }
            float supW = (rightW - 16f) / 3f;
            float supH = 38f;
            float baseX = rightX;
            float baseY = py + 150f;
            for (int i = 0; i < pickSupportOptions.size() && i < 12; i++) {
                int col = i % 3;
                int row = i / 3;
                pickSupportRects.add(new Rectangle(baseX + col * (supW + 8f), baseY - row * (supH + 5f), supW, supH));
            }
        }

        // Trainer / Cleide Catalog tab: 3 attribute columns (FORÇA / DESTREZA / INTELIGÊNCIA — 7 skills each!)
        trainerSkills.clear();
        trainerSkillRects.clear();
        trainerSupports.clear();
        trainerSupportRects.clear();
        SkillAndAuraRegistry reg = SkillAndAuraRegistry.getDefault();
        CharacterClass[] colClasses = {CharacterClass.PEDREIRO, CharacterClass.SECRETO, CharacterClass.MACUMBEIRA};
        float colW = (PANEL_W - 60f) / 3f;
        float colGap = 10f;
        float cardH = 38f;
        float cardGap = 4f;
        float skillsTopY = py + PANEL_H - 142f;
        for (int c = 0; c < colClasses.length; c++) {
            float colX = px + 20f + c * (colW + colGap);
            List<SkillDefinition> defs = reg.getSkillsForClass(colClasses[c]);
            for (int r = 0; r < defs.size(); r++) {
                trainerSkills.add(defs.get(r).getSkillType());
                trainerSkillRects.add(new Rectangle(colX, skillsTopY - (r + 1) * cardH - r * cardGap, colW, cardH));
            }
        }

        trainerSupports.addAll(List.of(SupportGemType.values()));
        float sCardW = (PANEL_W - 40f - 24f) / 4f;
        float sCardH = 34f;
        float supBaseY = py + 152f;
        for (int i = 0; i < trainerSupports.size(); i++) {
            int col = i % 4;
            int row = i / 4;
            trainerSupportRects.add(new Rectangle(px + 20f + col * (sCardW + 8f), supBaseY - row * (sCardH + 5f), sCardW, sCardH));
        }
    }

    public boolean isPointInside(float sx, float sy) {
        return panelRect.contains(sx, sy);
    }

    public boolean handleLeftClick(float sx, float sy, Player player, GameAssets assets) {
        computeLayout(player);
        if (closeBtnRect.contains(sx, sy)) {
            closeRequested = true;
            assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
            return true;
        }
        if (!panelRect.contains(sx, sy)) return false;

        if (tabConfigureRect.contains(sx, sy)) {
            trainerTabActive = false;
            assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
            return true;
        }
        if (tabTrainerRect.contains(sx, sy)) {
            trainerTabActive = true;
            assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
            return true;
        }

        SkillCodex codex = player.getSkillCodex();
        SkillAndAuraRegistry reg = SkillAndAuraRegistry.getDefault();

        if (trainerTabActive) {
            for (int i = 0; i < trainerSkillRects.size() && i < trainerSkills.size(); i++) {
                if (trainerSkillRects.get(i).contains(sx, sy)) {
                    SkillType st = trainerSkills.get(i);
                    SkillDefinition def = reg.getSkill(st);
                    int reqLv = reg.getSkillUnlockLevel(st);
                    int price = def != null ? def.getNpcPrice() : 30;
                    if (!codex.isSkillLearned(st) && player.getLevel() >= reqLv && player.spendGold(price)) {
                        codex.learnSkill(st);
                        for (int s = 0; s < SkillCodex.MAX_ACTIVE_SLOTS; s++) {
                            if (codex.getActiveSlots().get(s).getSkill() == null) {
                                codex.setActiveSlotSkill(s, st);
                                break;
                            }
                        }
                        assets.getSounds().play(assets.getSounds().getGemSocket(), 0.7f);
                    }
                    return true;
                }
            }
            for (int i = 0; i < trainerSupportRects.size() && i < trainerSupports.size(); i++) {
                if (trainerSupportRects.get(i).contains(sx, sy)) {
                    SupportGemType sup = trainerSupports.get(i);
                    int reqLv = reg.getSupportUnlockLevel(sup);
                    int price = 25 + reqLv * 10;
                    if (!codex.isSupportLearned(sup) && player.getLevel() >= reqLv && player.spendGold(price)) {
                        codex.learnSupport(sup);
                        assets.getSounds().play(assets.getSounds().getGemSocket(), 0.7f);
                    }
                    return true;
                }
            }
            return true;
        }

        // Configure tab clicks
        for (int i = 0; i < activeSlotRowRects.size(); i++) {
            if (activeSlotRowRects.get(i).contains(sx, sy)) {
                selectedSlotIndex = i;
                assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
                return true;
            }
        }

        for (int i = 0; i < supportSlotRects.size(); i++) {
            if (supportSlotRects.get(i).contains(sx, sy)) {
                if (codex.removeSupportFromSlot(selectedSlotIndex, i)) {
                    assets.getSounds().play(assets.getSounds().getLootPickup(), 0.55f);
                }
                return true;
            }
        }

        for (int i = 0; i < pickSkillRects.size() && i < pickSkillOptions.size(); i++) {
            if (pickSkillRects.get(i).contains(sx, sy)) {
                SkillType chosen = pickSkillOptions.get(i);
                codex.setActiveSlotSkill(selectedSlotIndex, chosen);
                assets.getSounds().play(assets.getSounds().getGemSocket(), 0.65f);
                return true;
            }
        }

        for (int i = 0; i < pickSupportRects.size() && i < pickSupportOptions.size(); i++) {
            if (pickSupportRects.get(i).contains(sx, sy)) {
                SupportGemType sup = pickSupportOptions.get(i);
                if (codex.addSupportToSlot(selectedSlotIndex, sup)) {
                    assets.getSounds().play(assets.getSounds().getGemSocket(), 0.7f);
                }
                return true;
            }
        }
        return true;
    }

    public boolean handleRightClick(float sx, float sy, Player player, GameAssets assets) {
        computeLayout(player);
        if (!panelRect.contains(sx, sy) || trainerTabActive) return false;
        SkillCodex codex = player.getSkillCodex();
        for (int i = 0; i < supportSlotRects.size(); i++) {
            if (supportSlotRects.get(i).contains(sx, sy)) {
                if (codex.removeSupportFromSlot(selectedSlotIndex, i)) {
                    assets.getSounds().play(assets.getSounds().getLootPickup(), 0.5f);
                }
                return true;
            }
        }
        for (int i = 0; i < activeSlotRowRects.size(); i++) {
            if (activeSlotRowRects.get(i).contains(sx, sy)) {
                codex.setActiveSlotSkill(i, null);
                assets.getSounds().play(assets.getSounds().getLootPickup(), 0.5f);
                return true;
            }
        }
        return true;
    }

    public void render(SpriteBatch batch, GameAssets assets, Player player, CombatService combatService,
                       float mx, float my) {
        computeLayout(player);
        SkillCodex.FocusEvaluation focusEval = player.evaluateCodexFocus();

        // Dark Torchlight-Infinite-inspired obsidian & gold frame
        drawBox(batch, assets, panelRect.x, panelRect.y, panelRect.width, panelRect.height,
                new Color(0.042f, 0.044f, 0.056f, 0.975f), new Color(0.76f, 0.62f, 0.34f, 0.96f), 2.2f);
        drawBox(batch, assets, panelRect.x + 4f, panelRect.y + 4f, panelRect.width - 8f, panelRect.height - 8f,
                new Color(0f, 0f, 0f, 0f), new Color(0.30f, 0.25f, 0.18f, 0.85f), 1.0f);

        BitmapFont heading = assets.getHeadingFont();
        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        heading.setColor(0.96f, 0.84f, 0.50f, 1f);
        heading.draw(batch, "CODEX DE HABILIDADES  [K]", panelRect.x + 20f, panelRect.y + PANEL_H - 14f);

        // Close [X]
        boolean hovClose = closeBtnRect.contains(mx, my);
        drawBox(batch, assets, closeBtnRect.x, closeBtnRect.y, closeBtnRect.width, closeBtnRect.height,
                hovClose ? new Color(0.45f, 0.12f, 0.12f, 0.96f) : new Color(0.14f, 0.08f, 0.08f, 0.95f),
                new Color(0.86f, 0.52f, 0.38f, 1f), 1.4f);
        small.setColor(Color.WHITE);
        small.draw(batch, "X", closeBtnRect.x + 9f, closeBtnRect.y + 19f);

        // Focus Budget Bar + Gold badge (top right)
        float barX = panelRect.x + 584f;
        float barY = panelRect.y + PANEL_H - 74f;
        float barW = 240f;
        float barH = 24f;
        drawBox(batch, assets, barX, barY, barW, barH,
                new Color(0.06f, 0.06f, 0.08f, 0.96f),
                focusEval.overBudget() ? new Color(1f, 0.32f, 0.28f, 1f) : new Color(0.32f, 0.86f, 0.92f, 0.95f), 1.5f);
        float fillFrac = focusEval.availableFocus() > 0
                ? MathUtils.clamp(focusEval.usedFocus() / (float) focusEval.availableFocus(), 0f, 1f) : 0f;
        batch.setColor(focusEval.overBudget() ? new Color(0.86f, 0.22f, 0.18f, 0.78f) : new Color(0.18f, 0.62f, 0.78f, 0.78f));
        batch.draw(assets.getWhitePixel(), barX + 2f, barY + 2f, (barW - 4f) * fillFrac, barH - 4f);
        batch.setColor(Color.WHITE);
        String focusTxt = "FOCUS: " + focusEval.usedFocus() + " / " + focusEval.availableFocus();
        layout.setText(small, focusTxt);
        small.setColor(Color.WHITE);
        small.draw(batch, focusTxt, barX + (barW - layout.width) * 0.5f, barY + 17f);

        // Gold badge
        float goldX = barX + barW + 8f;
        float goldW = panelRect.x + PANEL_W - 20f - goldX;
        drawBox(batch, assets, goldX, barY, goldW, barH,
                new Color(0.12f, 0.09f, 0.04f, 0.96f), new Color(0.95f, 0.78f, 0.30f, 0.95f), 1.4f);
        String goldTxt = player.getGold() + " Ouro";
        layout.setText(small, goldTxt);
        small.setColor(1f, 0.88f, 0.38f, 1f);
        small.draw(batch, goldTxt, goldX + (goldW - layout.width) * 0.5f, barY + 17f);

        // Tabs
        drawTab(batch, assets, small, tabConfigureRect, "CADEIA DE SKILLS & SUPORTES", !trainerTabActive, tabConfigureRect.contains(mx, my));
        drawTab(batch, assets, small, tabTrainerRect, "APRENDER SKILLS (CLEIDE) [" + countAcquirable(player) + "]", trainerTabActive, tabTrainerRect.contains(mx, my));

        if (trainerTabActive) {
            renderTrainerTab(batch, assets, ui, small, player, mx, my);
            return;
        }

        // ==================== TORCHLIGHT-STYLE LEFT COLUMN: 6 SKILL CHAINS ====================
        SkillCodex codex = player.getSkillCodex();
        Item equippedMain = player.getEquippedWeapon();
        ItemCategory mainCat = equippedMain != null ? equippedMain.resolveCategory() : null;
        SkillAndAuraRegistry reg = SkillAndAuraRegistry.getDefault();

        small.setColor(0.84f, 0.76f, 0.54f, 1f);
        small.draw(batch, "SLOTS DE SKILLS ATIVAS (CLIQUE P/ EDITAR)", panelRect.x + 20f, panelRect.y + PANEL_H - 94f);

        for (int i = 0; i < activeSlotRowRects.size(); i++) {
            Rectangle r = activeSlotRowRects.get(i);
            SkillCodex.SlotEvaluation se = focusEval.slots().get(i);
            SkillType st = se.skill();
            boolean sel = (i == selectedSlotIndex);
            boolean hov = r.contains(mx, my);
            boolean weaponOk = (st == null) || player.getEquipment().canUseSkill(st);

            Color bg = sel ? new Color(0.16f, 0.13f, 0.08f, 0.98f)
                    : (hov ? new Color(0.10f, 0.10f, 0.13f, 0.95f) : new Color(0.065f, 0.068f, 0.084f, 0.94f));
            Color border = sel ? new Color(1f, 0.84f, 0.38f, 1f)
                    : (!weaponOk ? new Color(0.92f, 0.28f, 0.24f, 0.92f)
                    : (se.hasInactiveSupports() ? new Color(0.95f, 0.42f, 0.32f, 0.92f) : new Color(0.36f, 0.32f, 0.26f, 0.88f)));
            drawBox(batch, assets, r.x, r.y, r.width, r.height, bg, border, sel ? 2.0f : 1.2f);

            // Large Active Skill Icon (Torchlight style)
            float icSz = 56f;
            float icX = r.x + 8f;
            float icY = r.y + (r.height - icSz) * 0.5f;
            drawBox(batch, assets, icX - 1f, icY - 1f, icSz + 2f, icSz + 2f,
                    new Color(0.03f, 0.03f, 0.04f, 1f), border, 1.2f);
            if (st != null) {
                Texture tex = assets.getSkillIcon(st);
                if (tex != null) {
                    batch.setColor(weaponOk ? Color.WHITE : new Color(1f, 0.55f, 0.55f, 0.9f));
                    batch.draw(tex, icX, icY, icSz, icSz);
                    batch.setColor(Color.WHITE);
                }
            }

            float tx = r.x + 74f;
            if (st != null) {
                ui.setColor(sel ? new Color(1f, 0.92f, 0.60f, 1f) : Color.WHITE);
                ui.draw(batch, st.getDisplayName(), tx, r.y + r.height - 8f);

                // Weapon compatibility + Focus used badge
                if (!weaponOk) {
                    small.setColor(1f, 0.38f, 0.34f, 1f);
                    small.draw(batch, "ARMA INCOMPATIVEL!", tx, r.y + r.height - 30f);
                } else {
                    small.setColor(se.hasInactiveSupports() ? new Color(1f, 0.46f, 0.38f, 1f) : new Color(0.56f, 0.92f, 0.82f, 1f));
                    small.draw(batch, "Focus: " + se.activeFocusUsed() + "F  (" + se.activeSupports().size() + "/5 suportes)",
                            tx, r.y + r.height - 30f);
                }

                // 5 Connected Support Chain Nodes (Torchlight signature horizontal link visual!)
                float nodeY = r.y + 10f;
                float nodeSz = 22f;
                float nodeGap = 14f;
                for (int s = 0; s < SkillCodex.MAX_SUPPORTS_PER_SKILL; s++) {
                    float nx = tx + s * (nodeSz + nodeGap);
                    if (s > 0) {
                        boolean linkActive = s < se.supports().size() && se.supports().get(s).active();
                        batch.setColor(linkActive ? new Color(0.32f, 0.94f, 0.80f, 0.95f) : new Color(0.28f, 0.26f, 0.28f, 0.7f));
                        batch.draw(assets.getWhitePixel(), nx - nodeGap, nodeY + nodeSz * 0.5f - 1.5f, nodeGap, 3f);
                        batch.setColor(Color.WHITE);
                    }
                    SkillCodex.SupportActivation sa = s < se.supports().size() ? se.supports().get(s) : null;
                    Color nBg = sa == null ? new Color(0.04f, 0.04f, 0.05f, 0.95f)
                            : (sa.active() ? new Color(0.10f, 0.28f, 0.24f, 0.98f) : new Color(0.32f, 0.09f, 0.09f, 0.98f));
                    Color nBd = sa == null ? new Color(0.32f, 0.30f, 0.28f, 0.85f)
                            : (sa.active() ? sa.support().getColor().getRingColor() : new Color(1f, 0.34f, 0.30f, 1f));
                    drawBox(batch, assets, nx, nodeY, nodeSz, nodeSz, nBg, nBd, 1.4f);
                    if (sa != null) {
                        small.setColor(sa.active() ? Color.WHITE : new Color(1f, 0.62f, 0.58f, 1f));
                        String letter = sa.support().getBadgeLetter();
                        layout.setText(small, letter);
                        small.draw(batch, letter, nx + (nodeSz - layout.width) * 0.5f, nodeY + 16f);
                    }
                }
            } else {
                ui.setColor(0.54f, 0.52f, 0.48f, 1f);
                ui.draw(batch, "Slot #" + (i + 1) + " — Vazio", tx, r.y + r.height - 16f);
                small.setColor(0.46f, 0.44f, 0.42f, 0.9f);
                small.draw(batch, "Selecione e escolha uma skill a direita", tx, r.y + 22f);
            }
        }

        // ==================== RIGHT COLUMN: TORCHLIGHT SKILL DETAIL CARD ====================
        float rightX = panelRect.x + 348f;
        float rightW = PANEL_W - 368f;
        SkillCodex.SlotEvaluation selEval = focusEval.slots().get(selectedSlotIndex);
        SkillType selSkill = selEval.skill();
        SkillDefinition selDef = selSkill != null ? reg.getSkill(selSkill) : null;

        float detailH = 166f;
        float detailY = panelRect.y + PANEL_H - 110f - detailH;
        drawBox(batch, assets, rightX, detailY, rightW, detailH,
                new Color(0.062f, 0.060f, 0.078f, 0.96f), new Color(0.58f, 0.48f, 0.28f, 0.94f), 1.6f);

        if (selSkill != null) {
            Texture skTex = assets.getSkillIcon(selSkill);
            if (skTex != null) {
                batch.setColor(Color.WHITE);
                batch.draw(skTex, rightX + 12f, detailY + detailH - 76f, 64f, 64f);
            }
            ui.setColor(0.98f, 0.88f, 0.52f, 1f);
            ui.draw(batch, selSkill.getDisplayName().toUpperCase(), rightX + 86f, detailY + detailH - 14f);

            // Weapon Compatibility Pill (crystal clear green/red!)
            boolean canCastWep = player.getEquipment().canUseSkill(selSkill);
            String wepLabel = (selDef != null && selDef.getAllowedWeaponsLabel() != null)
                    ? selDef.getAllowedWeaponsLabel() : "Qualquer arma";
            small.setColor(canCastWep ? new Color(0.42f, 0.96f, 0.64f, 1f) : new Color(1f, 0.40f, 0.36f, 1f));
            small.draw(batch, (canCastWep ? "Armas OK: " : "REQUER ARMA: ") + wepLabel,
                    rightX + 86f, detailY + detailH - 36f);

            // Tags line
            String tagLine = selSkill.getTags().stream().map(SkillTag::name).collect(Collectors.joining(" • "));
            small.setColor(0.56f, 0.82f, 1.0f, 1f);
            small.draw(batch, "Tags: " + tagLine, rightX + 86f, detailY + detailH - 54f);

            // Live Combat Stats Strip
            SkillSheetStats st = combatService.computeSkillStats(player, selSkill);
            small.setColor(0.96f, 0.92f, 0.78f, 1f);
            small.draw(batch, String.format("DPS: %.1f  |  Mana: %.0f  |  Recarga: %.2fs  |  Crit: %.1f%%  |  Area: %.0f%%",
                    st.estimatedDps(), st.manaCost(), player.getSkillMaxCooldown(selSkill),
                    st.critChance() * 100f, st.aoeRadiusPercent()),
                    rightX + 86f, detailY + detailH - 72f);

            // Detailed Effect Bullets straight from the skill's JSON!
            float by = detailY + detailH - 96f;
            List<String> effects = (selDef != null && !selDef.getDetailedEffects().isEmpty())
                    ? selDef.getDetailedEffects()
                    : List.of(selSkill.getDescription());
            small.setColor(0.86f, 0.88f, 0.82f, 1f);
            for (int e = 0; e < Math.min(3, effects.size()); e++) {
                String line = "• " + effects.get(e);
                if (line.length() > 84) line = line.substring(0, 84) + "...";
                small.draw(batch, line, rightX + 14f, by - e * 20f);
            }
        } else {
            small.setColor(0.76f, 0.72f, 0.64f, 1f);
            small.draw(batch, "Escolha uma Habilidade aprendida abaixo para equipar no Slot #" + (selectedSlotIndex + 1),
                    rightX + 16f, detailY + detailH * 0.5f + 6f);
        }

        // 5 Progressive Support Slots (0 / 10 / 25 / 45 / 70 Focus)
        List<Integer> costs = reg.getSupportSlotCosts();
        for (int i = 0; i < supportSlotRects.size(); i++) {
            Rectangle r = supportSlotRects.get(i);
            int slotCost = SkillCodex.costForSlot(i, costs);
            SkillCodex.SupportActivation act = (i < selEval.supports().size()) ? selEval.supports().get(i) : null;
            boolean hov = r.contains(mx, my);

            Color bg, border;
            if (act == null) {
                bg = new Color(0.055f, 0.058f, 0.072f, 0.94f);
                border = new Color(0.36f, 0.32f, 0.24f, 0.85f);
            } else if (act.active()) {
                bg = hov ? new Color(0.14f, 0.24f, 0.20f, 0.97f) : new Color(0.08f, 0.17f, 0.16f, 0.96f);
                border = new Color(0.36f, 0.96f, 0.76f, 1f);
            } else {
                bg = new Color(0.24f, 0.08f, 0.08f, 0.96f);
                border = new Color(0.98f, 0.34f, 0.28f, 1f);
            }
            drawBox(batch, assets, r.x, r.y, r.width, r.height, bg, border, act != null ? 1.8f : 1.2f);

            small.setColor(0.86f, 0.80f, 0.56f, 1f);
            small.draw(batch, "Suporte " + (i + 1) + " (" + slotCost + "F)", r.x + 7f, r.y + r.height - 5f);

            if (act != null) {
                String shortSup = act.support().getDisplayName().replace(" Support", "");
                if (shortSup.length() > 15) shortSup = shortSup.substring(0, 15);
                small.setColor(act.active() ? Color.WHITE : new Color(1f, 0.62f, 0.58f, 1f));
                small.draw(batch, "[" + act.support().getBadgeLetter() + "] " + shortSup, r.x + 7f, r.y + 34f);
                small.setColor(act.active() ? new Color(0.42f, 0.96f, 0.78f, 1f) : new Color(1f, 0.40f, 0.34f, 1f));
                small.draw(batch, act.active() ? "ATIVO (Clique rm)" : "SEM FOCUS", r.x + 7f, r.y + 15f);
            } else {
                small.setColor(0.48f, 0.46f, 0.44f, 0.9f);
                small.draw(batch, "Slot Vazio", r.x + 14f, r.y + 28f);
            }
        }

        // Learned Skills Picker Strip
        small.setColor(0.90f, 0.80f, 0.52f, 1f);
        small.draw(batch, "EQUIPAR SKILL APRENDIDA NO SLOT #" + (selectedSlotIndex + 1) + ":", rightX, panelRect.y + PANEL_H - 356f);
        for (int i = 0; i < pickSkillRects.size() && i < pickSkillOptions.size(); i++) {
            Rectangle r = pickSkillRects.get(i);
            SkillType st = pickSkillOptions.get(i);
            boolean isCur = (st == selSkill);
            boolean hov = r.contains(mx, my);
            drawBox(batch, assets, r.x, r.y, r.width, r.height,
                    isCur ? new Color(0.24f, 0.17f, 0.08f, 0.97f) : (hov ? new Color(0.14f, 0.13f, 0.15f, 0.95f) : new Color(0.07f, 0.07f, 0.08f, 0.94f)),
                    isCur ? new Color(1f, 0.84f, 0.40f, 1f) : new Color(0.44f, 0.38f, 0.26f, 0.88f), 1.2f);
            small.setColor(isCur ? new Color(1f, 0.92f, 0.62f, 1f) : Color.WHITE);
            String lbl = st.getDisplayName();
            if (lbl.length() > 12) lbl = lbl.substring(0, 12);
            small.draw(batch, lbl, r.x + 6f, r.y + 16f);
        }

        // Compatible Supports Library (Tag-Filtered!)
        small.setColor(0.56f, 0.86f, 0.98f, 1f);
        small.draw(batch, "SUPORTES COMPATIVEIS (FILTRADOS POR TAG — CLIQUE P/ ENCAIXAR):", rightX, panelRect.y + 206f);
        for (int i = 0; i < pickSupportRects.size() && i < pickSupportOptions.size(); i++) {
            Rectangle r = pickSupportRects.get(i);
            SupportGemType sup = pickSupportOptions.get(i);
            boolean already = codex.getActiveSlots().get(selectedSlotIndex).getSupports().contains(sup);
            boolean hov = r.contains(mx, my);
            drawBox(batch, assets, r.x, r.y, r.width, r.height,
                    already ? new Color(0.10f, 0.16f, 0.14f, 0.90f)
                            : (hov ? new Color(0.16f, 0.14f, 0.18f, 0.97f) : new Color(0.07f, 0.068f, 0.082f, 0.95f)),
                    already ? new Color(0.32f, 0.78f, 0.60f, 0.90f) : sup.getColor().getRingColor(), 1.4f);
            small.setColor(already ? new Color(0.56f, 0.92f, 0.76f, 1f) : Color.WHITE);
            String sName = "[" + sup.getBadgeLetter() + "] " + sup.getDisplayName().replace(" Support", "");
            if (sName.length() > 24) sName = sName.substring(0, 24);
            small.draw(batch, sName, r.x + 8f, r.y + r.height - 5f);
            small.setColor(0.74f, 0.72f, 0.66f, 0.92f);
            String eff = sup.getEffectLine();
            if (eff.length() > 29) eff = eff.substring(0, 29);
            small.draw(batch, already ? "Ja equipado nesta Skill" : eff, r.x + 8f, r.y + 13f);
        }

        small.setColor(0.68f, 0.66f, 0.58f, 0.92f);
        small.draw(batch, "[K]/[ESC] Fechar  |  Botao Direito remove slot  |  Fale com Cleide na Vila do Ednaldo p/ novas Skills!",
                panelRect.x + 20f, panelRect.y + 16f);
        batch.setColor(Color.WHITE);
    }

    private void renderTrainerTab(SpriteBatch batch, GameAssets assets, BitmapFont ui, BitmapFont small,
                                  Player player, float mx, float my) {
        SkillCodex codex = player.getSkillCodex();
        SkillAndAuraRegistry reg = SkillAndAuraRegistry.getDefault();

        ui.setColor(0.96f, 0.82f, 0.46f, 1f);
        ui.draw(batch, "CLEIDE — SABIA DAS HABILIDADES  |  QUALQUER CLASSE PODE APRENDER (NIVEL " + player.getLevel() + "  •  " + player.getGold() + " OURO)",
                panelRect.x + 20f, panelRect.y + PANEL_H - 104f);

        float colW = (PANEL_W - 60f) / 3f;
        float colGap = 10f;
        float hdrY = panelRect.y + PANEL_H - 126f;
        small.setColor(0.96f, 0.44f, 0.38f, 1f);
        small.draw(batch, "FORCA (Pedreiro)" + (player.getCharacterClass() == CharacterClass.PEDREIRO ? "  [SUA CLASSE]" : ""), panelRect.x + 20f, hdrY);
        small.setColor(0.42f, 0.94f, 0.58f, 1f);
        small.draw(batch, "DESTREZA (Secreto)" + (player.getCharacterClass() == CharacterClass.SECRETO ? "  [SUA CLASSE]" : ""), panelRect.x + 20f + (colW + colGap), hdrY);
        small.setColor(0.46f, 0.76f, 1.0f, 1f);
        small.draw(batch, "INTELIGENCIA (Macumbeira)" + (player.getCharacterClass() == CharacterClass.MACUMBEIRA ? "  [SUA CLASSE]" : ""), panelRect.x + 20f + 2f * (colW + colGap), hdrY);

        SkillType hoveredTrainerSkill = null;
        for (int i = 0; i < trainerSkillRects.size() && i < trainerSkills.size(); i++) {
            Rectangle r = trainerSkillRects.get(i);
            SkillType st = trainerSkills.get(i);
            SkillDefinition def = reg.getSkill(st);
            int reqLv = reg.getSkillUnlockLevel(st);
            int price = def != null ? def.getNpcPrice() : 30;
            boolean learned = codex.isSkillLearned(st);
            boolean canBuy = !learned && player.getLevel() >= reqLv && player.getGold() >= price;
            boolean hov = r.contains(mx, my);
            if (hov) hoveredTrainerSkill = st;

            Color bg = learned ? new Color(0.08f, 0.16f, 0.14f, 0.94f)
                    : (canBuy ? (hov ? new Color(0.24f, 0.18f, 0.08f, 0.98f) : new Color(0.14f, 0.11f, 0.07f, 0.96f))
                    : new Color(0.055f, 0.055f, 0.062f, 0.85f));
            Color border = learned ? new Color(0.36f, 0.90f, 0.72f, 0.95f)
                    : (canBuy ? new Color(1f, 0.84f, 0.36f, 1f) : new Color(0.32f, 0.28f, 0.26f, 0.75f));
            drawBox(batch, assets, r.x, r.y, r.width, r.height, bg, border, canBuy ? 1.6f : 1.1f);

            Texture ic = assets.getSkillIcon(st);
            if (ic != null) {
                batch.setColor(learned || canBuy ? Color.WHITE : new Color(0.55f, 0.55f, 0.55f, 0.85f));
                batch.draw(ic, r.x + 4f, r.y + 3f, 32f, 32f);
                batch.setColor(Color.WHITE);
            }

            small.setColor(learned ? new Color(0.46f, 0.98f, 0.78f, 1f) : (canBuy ? Color.WHITE : new Color(0.60f, 0.56f, 0.54f, 1f)));
            small.draw(batch, st.getDisplayName(), r.x + 42f, r.y + r.height - 5f);
            small.setColor(learned ? new Color(0.42f, 0.86f, 0.70f, 1f) : (canBuy ? new Color(1f, 0.86f, 0.38f, 1f) : new Color(0.86f, 0.46f, 0.40f, 1f)));
            String status = learned ? "APRENDIDA"
                    : (player.getLevel() < reqLv ? "Requer Nv " + reqLv + " (" + price + "g)"
                    : (player.getGold() < price ? "Precisa " + price + " Ouro" : "COMPRAR • " + price + " Ouro (Nv " + reqLv + ")"));
            small.draw(batch, status, r.x + 42f, r.y + 13f);
        }

        ui.setColor(0.56f, 0.86f, 0.98f, 1f);
        ui.draw(batch, "SUPORTES TATICOS (COMPRE PERMANENTEMENTE PARA SEU CODEX)",
                panelRect.x + 20f, panelRect.y + 206f);

        for (int i = 0; i < trainerSupportRects.size() && i < trainerSupports.size(); i++) {
            Rectangle r = trainerSupportRects.get(i);
            SupportGemType sup = trainerSupports.get(i);
            int reqLv = reg.getSupportUnlockLevel(sup);
            int price = 25 + reqLv * 10;
            boolean learned = codex.isSupportLearned(sup);
            boolean canBuy = !learned && player.getLevel() >= reqLv && player.getGold() >= price;
            boolean hov = r.contains(mx, my);

            Color bg = learned ? new Color(0.08f, 0.16f, 0.14f, 0.94f)
                    : (canBuy ? (hov ? new Color(0.22f, 0.17f, 0.08f, 0.98f) : new Color(0.13f, 0.10f, 0.07f, 0.96f))
                    : new Color(0.055f, 0.055f, 0.062f, 0.85f));
            Color border = learned ? new Color(0.36f, 0.90f, 0.72f, 0.95f)
                    : (canBuy ? sup.getColor().getRingColor() : new Color(0.32f, 0.28f, 0.26f, 0.75f));
            drawBox(batch, assets, r.x, r.y, r.width, r.height, bg, border, canBuy ? 1.6f : 1.1f);

            small.setColor(learned ? new Color(0.46f, 0.98f, 0.78f, 1f) : (canBuy ? Color.WHITE : new Color(0.58f, 0.54f, 0.52f, 1f)));
            String nm = "[" + sup.getBadgeLetter() + "] " + sup.getDisplayName().replace(" Support", "");
            if (nm.length() > 26) nm = nm.substring(0, 26);
            small.draw(batch, nm, r.x + 8f, r.y + r.height - 4f);
            small.setColor(learned ? new Color(0.42f, 0.86f, 0.70f, 1f) : (canBuy ? new Color(1f, 0.86f, 0.42f, 1f) : new Color(0.84f, 0.44f, 0.38f, 1f)));
            small.draw(batch, learned ? "APRENDIDO" : (canBuy ? "COMPRAR • " + price + "g (Nv " + reqLv + ")" : "Nv " + reqLv + " • " + price + "g"),
                    r.x + 8f, r.y + 13f);
        }

        if (hoveredTrainerSkill != null) {
            SkillDefinition hDef = reg.getSkill(hoveredTrainerSkill);
            small.setColor(0.96f, 0.90f, 0.68f, 1f);
            String wep = hDef != null && hDef.getAllowedWeaponsLabel() != null ? ("  [Armas: " + hDef.getAllowedWeaponsLabel() + "]") : "";
            String desc = hoveredTrainerSkill.getDisplayName() + ": " + hoveredTrainerSkill.getDescription() + wep;
            if (desc.length() > 128) desc = desc.substring(0, 128) + "...";
            small.draw(batch, desc, panelRect.x + 20f, panelRect.y + 18f);
        }
    }

    private int countAcquirable(Player player) {
        SkillCodex codex = player.getSkillCodex();
        SkillAndAuraRegistry reg = SkillAndAuraRegistry.getDefault();
        int n = 0;
        for (SkillType st : SkillType.values()) {
            SkillDefinition def = reg.getSkill(st);
            int price = def != null ? def.getNpcPrice() : 30;
            if (st.isRequiresGem() && !codex.isSkillLearned(st)
                    && player.getLevel() >= reg.getSkillUnlockLevel(st) && player.getGold() >= price) n++;
        }
        for (SupportGemType sup : SupportGemType.values()) {
            int reqLv = reg.getSupportUnlockLevel(sup);
            if (!codex.isSupportLearned(sup) && player.getLevel() >= reqLv && player.getGold() >= (25 + reqLv * 10)) n++;
        }
        return n;
    }

    private void drawTab(SpriteBatch batch, GameAssets assets, BitmapFont small, Rectangle r, String text, boolean active, boolean hov) {
        drawBox(batch, assets, r.x, r.y, r.width, r.height,
                active ? new Color(0.24f, 0.17f, 0.08f, 0.98f) : (hov ? new Color(0.14f, 0.13f, 0.15f, 0.96f) : new Color(0.07f, 0.068f, 0.08f, 0.95f)),
                active ? new Color(1f, 0.84f, 0.40f, 1f) : new Color(0.48f, 0.40f, 0.26f, 0.90f), active ? 1.8f : 1.2f);
        small.setColor(active ? new Color(1f, 0.92f, 0.62f, 1f) : new Color(0.84f, 0.80f, 0.72f, 1f));
        layout.setText(small, text);
        small.draw(batch, text, r.x + (r.width - layout.width) * 0.5f, r.y + (r.height + layout.height) * 0.5f);
    }

    private void drawBox(SpriteBatch batch, GameAssets assets, float x, float y, float w, float h, Color bg, Color border, float bw) {
        batch.setColor(bg);
        batch.draw(assets.getWhitePixel(), x, y, w, h);
        batch.setColor(border);
        batch.draw(assets.getWhitePixel(), x, y, w, bw);
        batch.draw(assets.getWhitePixel(), x, y + h - bw, w, bw);
        batch.draw(assets.getWhitePixel(), x, y, bw, h);
        batch.draw(assets.getWhitePixel(), x + w - bw, y, bw, h);
        batch.setColor(Color.WHITE);
    }
}
