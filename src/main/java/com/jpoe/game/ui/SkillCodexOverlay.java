package com.jpoe.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.jpoe.domain.SkillCodex;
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
 * Dedicated Skill Codex & Focus Budget UI ([K]):
 * - Torchlight-Infinite-inspired Focus Budget system (no physical skill/support gem clutter!).
 * - Up to 6 Active Skill slots, each with up to 5 Support slots having progressive Focus costs (0/10/25/45/70).
 * - Preserves full skill configuration if Focus drops on gear swap, clearly marking excess supports INACTIVE!
 * - Includes deterministic Level / NPC Trainer tab ("ACQUIRE") so skills & supports unlock cleanly without RNG!
 */
public class SkillCodexOverlay {

    private static final float PANEL_W = 920f;
    private static final float PANEL_H = 640f;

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

    private void computeLayout(Player player) {
        float sw = Gdx.graphics.getWidth();
        float sh = Gdx.graphics.getHeight();
        float px = (sw - PANEL_W) * 0.5f;
        float py = Math.max(92f, (sh - PANEL_H) * 0.5f + 22f);
        panelRect.set(px, py, PANEL_W, PANEL_H);
        closeBtnRect.set(px + PANEL_W - 34f, py + PANEL_H - 34f, 26f, 26f);

        tabConfigureRect.set(px + 20f, py + PANEL_H - 76f, 220f, 28f);
        tabTrainerRect.set(px + 248f, py + PANEL_H - 76f, 260f, 28f);

        // Left column: 6 Active Skill Slots
        activeSlotRowRects.clear();
        float leftX = px + 20f;
        float leftW = 248f;
        float rowH = 66f;
        float rowGap = 8f;
        float startTop = py + PANEL_H - 122f;
        for (int i = 0; i < SkillCodex.MAX_ACTIVE_SLOTS; i++) {
            float ry = startTop - (i + 1) * rowH - i * rowGap;
            activeSlotRowRects.add(new Rectangle(leftX, ry, leftW, rowH));
        }

        // Right column: 5 Progressive Support Slots for selected Active Skill
        supportSlotRects.clear();
        float rightX = px + 286f;
        float rightW = PANEL_W - 306f;
        float sGap = 8f;
        float sW = (rightW - sGap * 4f) / 5f;
        float sY = py + PANEL_H - 284f;
        for (int i = 0; i < SkillCodex.MAX_SUPPORTS_PER_SKILL; i++) {
            supportSlotRects.add(new Rectangle(rightX + i * (sW + sGap), sY, sW, 74f));
        }

        // Learned Skills quick-selector row (up to 21 skills cleanly wrapped!)
        pickSkillRects.clear();
        pickSkillOptions.clear();
        if (player != null) {
            pickSkillOptions.addAll(player.getSkillCodex().getUnlockedSkills());
            float chipW = 94f, chipH = 22f, chipGap = 5f;
            float baseX = rightX;
            float baseY = py + PANEL_H - 324f;
            for (int i = 0; i < pickSkillOptions.size(); i++) {
                int col = i % 6;
                int row = i / 6;
                pickSkillRects.add(new Rectangle(baseX + col * (chipW + chipGap), baseY - row * (chipH + 4f), chipW, chipH));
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
            float supW = 194f, supH = 38f, supGapX = 8f, supGapY = 6f;
            float baseX = rightX;
            float baseY = py + 162f;
            for (int i = 0; i < pickSupportOptions.size() && i < 12; i++) {
                int col = i % 3;
                int row = i / 3;
                pickSupportRects.add(new Rectangle(baseX + col * (supW + supGapX), baseY - row * (supH + supGapY), supW, supH));
            }
        }

        // Trainer / Acquire tab: 3 attribute columns (FORÇA / DESTREZA / INTELIGÊNCIA — 7 skills each!) + Supports below
        trainerSkills.clear();
        trainerSkillRects.clear();
        trainerSupports.clear();
        trainerSupportRects.clear();
        SkillAndAuraRegistry reg = SkillAndAuraRegistry.getDefault();
        com.jpoe.domain.CharacterClass[] colClasses = {
                com.jpoe.domain.CharacterClass.PEDREIRO,
                com.jpoe.domain.CharacterClass.SECRETO,
                com.jpoe.domain.CharacterClass.MACUMBEIRA
        };
        float colW = (PANEL_W - 60f) / 3f;
        float colGap = 10f;
        float cardH = 36f;
        float cardGap = 4f;
        float skillsTopY = py + PANEL_H - 142f;
        for (int c = 0; c < colClasses.length; c++) {
            float colX = px + 20f + c * (colW + colGap);
            List<com.jpoe.domain.SkillDefinition> defs = reg.getSkillsForClass(colClasses[c]);
            for (int r = 0; r < defs.size(); r++) {
                trainerSkills.add(defs.get(r).getSkillType());
                trainerSkillRects.add(new Rectangle(colX, skillsTopY - (r + 1) * cardH - r * cardGap, colW, cardH));
            }
        }

        trainerSupports.addAll(List.of(SupportGemType.values()));
        float sCardW = (PANEL_W - 40f - 24f) / 4f;
        float sCardH = 34f;
        float supBaseY = py + 150f;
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
                    int reqLv = reg.getSkillUnlockLevel(st);
                    if (!codex.isSkillLearned(st) && player.getLevel() >= reqLv) {
                        codex.learnSkill(st);
                        // Auto-assign into first empty active slot if one exists!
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
                    if (!codex.isSupportLearned(sup) && player.getLevel() >= reqLv) {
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
                    assets.getSounds().play(assets.getSounds().getLootPickup(), 0.5f);
                }
                return true;
            }
        }
        for (int i = 0; i < pickSkillRects.size() && i < pickSkillOptions.size(); i++) {
            if (pickSkillRects.get(i).contains(sx, sy)) {
                codex.setActiveSlotSkill(selectedSlotIndex, pickSkillOptions.get(i));
                assets.getSounds().play(assets.getSounds().getGemSocket(), 0.55f);
                return true;
            }
        }
        for (int i = 0; i < pickSupportRects.size() && i < pickSupportOptions.size(); i++) {
            if (pickSupportRects.get(i).contains(sx, sy)) {
                if (codex.addSupportToSlot(selectedSlotIndex, pickSupportOptions.get(i))) {
                    assets.getSounds().play(assets.getSounds().getGemSocket(), 0.65f);
                }
                return true;
            }
        }
        return true;
    }

    public void render(SpriteBatch batch, GameAssets assets, Player player, CombatService combatService,
                       float mx, float my) {
        computeLayout(player);

        batch.setColor(0.95f, 0.94f, 0.92f, 0.97f);
        batch.draw(assets.getHudStoneBgTex(), panelRect.x, panelRect.y, panelRect.width, panelRect.height);
        drawBox(batch, assets, panelRect.x, panelRect.y, panelRect.width, panelRect.height,
                new Color(0.045f, 0.043f, 0.055f, 0.95f), new Color(0.74f, 0.60f, 0.34f, 0.98f), 2f);

        BitmapFont heading = assets.getHeadingFont();
        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        heading.setColor(0.96f, 0.84f, 0.48f, 1f);
        heading.draw(batch, "SKILL  CODEX  &  FOCUS  BUDGET", panelRect.x + 20f, panelRect.y + PANEL_H - 16f);

        // Close button
        boolean hovClose = closeBtnRect.contains(mx, my);
        drawBox(batch, assets, closeBtnRect.x, closeBtnRect.y, closeBtnRect.width, closeBtnRect.height,
                hovClose ? new Color(0.45f, 0.14f, 0.12f, 1f) : new Color(0.16f, 0.08f, 0.08f, 0.95f),
                new Color(0.84f, 0.66f, 0.36f, 1f), 1.4f);
        small.setColor(Color.WHITE);
        small.draw(batch, "X", closeBtnRect.x + 9f, closeBtnRect.y + 19f);

        // Live Focus Budget Meter (Top-Right header!)
        SkillCodex.FocusEvaluation focusEval = player.evaluateCodexFocus();
        float meterX = panelRect.x + 520f;
        float meterY = panelRect.y + PANEL_H - 76f;
        float meterW = 318f;
        float meterH = 28f;
        Color meterBorder = focusEval.overBudget() ? new Color(0.98f, 0.36f, 0.28f, 1f) : new Color(0.42f, 0.78f, 0.96f, 0.95f);
        drawBox(batch, assets, meterX, meterY, meterW, meterH, new Color(0.05f, 0.07f, 0.11f, 0.98f), meterBorder, 1.5f);
        float fillFrac = focusEval.availableFocus() > 0
                ? MathUtils.clamp(focusEval.usedFocus() / (float) focusEval.availableFocus(), 0f, 1f) : 0f;
        batch.setColor(focusEval.overBudget() ? new Color(0.75f, 0.20f, 0.16f, 0.75f) : new Color(0.16f, 0.46f, 0.72f, 0.78f));
        batch.draw(assets.getWhitePixel(), meterX + 2f, meterY + 2f, (meterW - 4f) * fillFrac, meterH - 4f);
        batch.setColor(Color.WHITE);
        String focusText = focusEval.overBudget()
                ? String.format("FOCUS: %d / %d  (NEED %d — OVER BUDGET!)", focusEval.usedFocus(), focusEval.availableFocus(), focusEval.requiredFocus())
                : String.format("FOCUS BUDGET: %d / %d  (Equip Gear for More)", focusEval.usedFocus(), focusEval.availableFocus());
        small.setColor(focusEval.overBudget() ? new Color(1f, 0.72f, 0.66f, 1f) : new Color(0.86f, 0.96f, 1f, 1f));
        layout.setText(small, focusText);
        small.draw(batch, focusText, meterX + (meterW - layout.width) * 0.5f, meterY + 19f);

        // Mode Tabs: [CONFIGURE SKILLS] vs [ACQUIRE (LEVEL / NPC)]
        drawTab(batch, assets, small, tabConfigureRect, "CONFIGURE SKILLS & SUPPORTS", !trainerTabActive, tabConfigureRect.contains(mx, my));
        int newUnlocks = countAcquirable(player);
        String trainerLabel = newUnlocks > 0 ? ("ACQUIRE SKILLS/SUPPORTS (" + newUnlocks + " NEW!)") : "ACQUIRE SKILLS & SUPPORTS";
        drawTab(batch, assets, small, tabTrainerRect, trainerLabel, trainerTabActive, tabTrainerRect.contains(mx, my));

        if (trainerTabActive) {
            renderTrainerTab(batch, assets, ui, small, player, mx, my);
            batch.setColor(Color.WHITE);
            return;
        }

        // Left Column: 6 Active Skill Slots
        SkillCodex codex = player.getSkillCodex();
        for (int i = 0; i < activeSlotRowRects.size(); i++) {
            Rectangle r = activeSlotRowRects.get(i);
            SkillCodex.SlotEvaluation se = focusEval.slots().get(i);
            boolean sel = (i == selectedSlotIndex);
            boolean hov = r.contains(mx, my);
            Color bg = sel ? new Color(0.22f, 0.16f, 0.08f, 0.97f)
                    : (hov ? new Color(0.13f, 0.12f, 0.14f, 0.95f) : new Color(0.065f, 0.062f, 0.075f, 0.95f));
            Color border = se.hasInactiveSupports() ? new Color(0.98f, 0.42f, 0.30f, 1f)
                    : (sel ? new Color(1f, 0.84f, 0.40f, 1f) : new Color(0.42f, 0.36f, 0.24f, 0.90f));
            drawBox(batch, assets, r.x, r.y, r.width, r.height, bg, border, sel ? 2f : 1.3f);

            if (se.skill() != null) {
                Texture icon = assets.getSkillIcon(se.skill());
                if (icon != null) {
                    batch.setColor(Color.WHITE);
                    batch.draw(icon, r.x + 8f, r.y + 11f, 44f, 44f);
                }
                ui.setColor(sel ? new Color(1f, 0.92f, 0.64f, 1f) : Color.WHITE);
                ui.draw(batch, se.skill().getDisplayName(), r.x + 60f, r.y + r.height - 10f);

                int activeCount = se.activeSupports().size();
                int totalCount = se.supports().size();
                String sub = se.hasInactiveSupports()
                        ? String.format("%d/%d Active (LOW FOCUS!)", activeCount, totalCount)
                        : String.format("%d/5 Supports  |  %d Focus", activeCount, se.activeFocusUsed());
                small.setColor(se.hasInactiveSupports() ? new Color(1f, 0.46f, 0.38f, 1f) : new Color(0.56f, 0.86f, 0.96f, 1f));
                small.draw(batch, sub, r.x + 60f, r.y + 22f);
            } else {
                small.setColor(0.56f, 0.54f, 0.50f, 1f);
                small.draw(batch, "Active Slot #" + (i + 1) + "  (Empty)", r.x + 14f, r.y + 38f);
            }
        }

        // Right Column: Selected Active Skill Header + Live DPS / Tags
        float rightX = panelRect.x + 286f;
        float rightW = PANEL_W - 306f;
        SkillCodex.SlotEvaluation selEval = focusEval.slots().get(selectedSlotIndex);
        SkillType selSkill = selEval.skill();

        drawBox(batch, assets, rightX, panelRect.y + PANEL_H - 196f, rightW, 74f,
                new Color(0.06f, 0.058f, 0.072f, 0.96f), new Color(0.52f, 0.42f, 0.26f, 0.94f), 1.4f);

        if (selSkill != null) {
            Texture skTex = assets.getSkillIcon(selSkill);
            if (skTex != null) {
                batch.setColor(Color.WHITE);
                batch.draw(skTex, rightX + 10f, panelRect.y + PANEL_H - 186f, 54f, 54f);
            }
            ui.setColor(0.98f, 0.88f, 0.54f, 1f);
            ui.draw(batch, selSkill.getDisplayName().toUpperCase(), rightX + 74f, panelRect.y + PANEL_H - 132f);

            String tagLine = selSkill.getTags().stream().map(SkillTag::name).collect(Collectors.joining(", "));
            small.setColor(0.62f, 0.82f, 0.98f, 1f);
            small.draw(batch, "Tags: " + tagLine, rightX + 74f, panelRect.y + PANEL_H - 154f);

            SkillSheetStats st = combatService.computeSkillStats(player, selSkill);
            small.setColor(0.88f, 0.86f, 0.78f, 1f);
            small.draw(batch, String.format("DPS: %.1f   |   Mana: %.0f   |   AoE: %.0f%%   |   Projectiles: %d",
                    st.estimatedDps(), st.manaCost(), st.aoeRadiusPercent(), player.getProjectileCount(selSkill)),
                    rightX + 74f, panelRect.y + PANEL_H - 175f);
        } else {
            small.setColor(0.76f, 0.72f, 0.64f, 1f);
            small.draw(batch, "Select a learned Active Skill below to assign into Slot #" + (selectedSlotIndex + 1),
                    rightX + 14f, panelRect.y + PANEL_H - 156f);
        }

        // 5 Progressive Support Slots (0 / 10 / 25 / 45 / 70 Focus)
        List<Integer> costs = SkillAndAuraRegistry.getDefault().getSupportSlotCosts();
        for (int i = 0; i < supportSlotRects.size(); i++) {
            Rectangle r = supportSlotRects.get(i);
            int slotCost = SkillCodex.costForSlot(i, costs);
            SkillCodex.SupportActivation act = (i < selEval.supports().size()) ? selEval.supports().get(i) : null;
            boolean hov = r.contains(mx, my);

            Color bg, border;
            if (act == null) {
                bg = new Color(0.06f, 0.058f, 0.07f, 0.94f);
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
            small.draw(batch, "Slot " + (i + 1) + " (" + slotCost + "F)", r.x + 8f, r.y + r.height - 6f);

            if (act != null) {
                String shortSup = act.support().getDisplayName().replace(" Support", "");
                if (shortSup.length() > 14) shortSup = shortSup.substring(0, 14);
                small.setColor(act.active() ? Color.WHITE : new Color(1f, 0.62f, 0.58f, 1f));
                small.draw(batch, "[" + act.support().getBadgeLetter() + "] " + shortSup, r.x + 6f, r.y + 40f);
                small.setColor(act.active() ? new Color(0.42f, 0.96f, 0.78f, 1f) : new Color(1f, 0.40f, 0.34f, 1f));
                small.draw(batch, act.active() ? "ACTIVE (Click rm)" : "INACTIVE (Focus)", r.x + 6f, r.y + 18f);
            } else {
                small.setColor(0.50f, 0.48f, 0.46f, 0.9f);
                small.draw(batch, "Empty Slot", r.x + 14f, r.y + 32f);
            }
        }

        // Learned Skills Picker Strip
        small.setColor(0.90f, 0.80f, 0.52f, 1f);
        small.draw(batch, "ASSIGN LEARNED SKILL TO SLOT #" + (selectedSlotIndex + 1) + ":", rightX, panelRect.y + PANEL_H - 294f);
        for (int i = 0; i < pickSkillRects.size() && i < pickSkillOptions.size(); i++) {
            Rectangle r = pickSkillRects.get(i);
            SkillType st = pickSkillOptions.get(i);
            boolean isCur = (st == selSkill);
            boolean hov = r.contains(mx, my);
            drawBox(batch, assets, r.x, r.y, r.width, r.height,
                    isCur ? new Color(0.24f, 0.17f, 0.08f, 0.97f) : (hov ? new Color(0.14f, 0.13f, 0.15f, 0.95f) : new Color(0.07f, 0.07f, 0.08f, 0.94f)),
                    isCur ? new Color(1f, 0.84f, 0.40f, 1f) : new Color(0.44f, 0.38f, 0.26f, 0.88f), 1.3f);
            small.setColor(isCur ? new Color(1f, 0.92f, 0.62f, 1f) : Color.WHITE);
            String lbl = st.getDisplayName();
            if (lbl.length() > 11) lbl = lbl.substring(0, 11);
            small.draw(batch, lbl, r.x + 6f, r.y + 18f);
        }

        // Compatible Supports Library (Tag-Filtered!)
        small.setColor(0.56f, 0.86f, 0.98f, 1f);
        small.draw(batch, "COMPATIBLE SUPPORTS (AUTO-FILTERED BY SKILL TAGS — CLICK TO ADD):", rightX, panelRect.y + 216f);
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
            if (sName.length() > 23) sName = sName.substring(0, 23);
            small.draw(batch, sName, r.x + 8f, r.y + r.height - 6f);
            small.setColor(0.74f, 0.72f, 0.66f, 0.92f);
            String eff = sup.getEffectLine();
            if (eff.length() > 27) eff = eff.substring(0, 27);
            small.draw(batch, already ? "Equipped on this Skill" : eff, r.x + 8f, r.y + 14f);
        }

        small.setColor(0.68f, 0.66f, 0.58f, 0.92f);
        small.draw(batch, "Press [K] or [ESC] to close  |  No gem items needed — click HUD Hotbar slots to bind Active Skills!",
                panelRect.x + 20f, panelRect.y + 16f);
        batch.setColor(Color.WHITE);
    }

    private void renderTrainerTab(SpriteBatch batch, GameAssets assets, BitmapFont ui, BitmapFont small,
                                  Player player, float mx, float my) {
        SkillCodex codex = player.getSkillCodex();
        SkillAndAuraRegistry reg = SkillAndAuraRegistry.getDefault();

        ui.setColor(0.96f, 0.82f, 0.46f, 1f);
        ui.draw(batch, "HABILIDADES ATIVAS — QUALQUER CLASSE PODE APRENDER (SEU NIVEL: " + player.getLevel() + ")",
                panelRect.x + 20f, panelRect.y + PANEL_H - 104f);

        float colW = (PANEL_W - 60f) / 3f;
        float colGap = 10f;
        float hdrY = panelRect.y + PANEL_H - 126f;
        small.setColor(0.96f, 0.44f, 0.38f, 1f);
        small.draw(batch, "FORCA (Pedreiro)" + (player.getCharacterClass() == com.jpoe.domain.CharacterClass.PEDREIRO ? "  [SUA CLASSE]" : ""), panelRect.x + 20f, hdrY);
        small.setColor(0.42f, 0.94f, 0.58f, 1f);
        small.draw(batch, "DESTREZA (Secreto)" + (player.getCharacterClass() == com.jpoe.domain.CharacterClass.SECRETO ? "  [SUA CLASSE]" : ""), panelRect.x + 20f + (colW + colGap), hdrY);
        small.setColor(0.46f, 0.76f, 1.0f, 1f);
        small.draw(batch, "INTELIGENCIA (Macumbeira)" + (player.getCharacterClass() == com.jpoe.domain.CharacterClass.MACUMBEIRA ? "  [SUA CLASSE]" : ""), panelRect.x + 20f + 2f * (colW + colGap), hdrY);

        SkillType hoveredTrainerSkill = null;
        for (int i = 0; i < trainerSkillRects.size() && i < trainerSkills.size(); i++) {
            Rectangle r = trainerSkillRects.get(i);
            SkillType st = trainerSkills.get(i);
            com.jpoe.domain.SkillDefinition def = reg.getSkill(st);
            int reqLv = reg.getSkillUnlockLevel(st);
            boolean learned = codex.isSkillLearned(st);
            boolean canLearn = !learned && player.getLevel() >= reqLv;
            boolean hov = r.contains(mx, my);
            if (hov) hoveredTrainerSkill = st;

            Color bg = learned ? new Color(0.08f, 0.16f, 0.14f, 0.94f)
                    : (canLearn ? (hov ? new Color(0.24f, 0.18f, 0.08f, 0.98f) : new Color(0.14f, 0.11f, 0.07f, 0.96f))
                    : new Color(0.055f, 0.055f, 0.062f, 0.85f));
            Color border = learned ? new Color(0.36f, 0.90f, 0.72f, 0.95f)
                    : (canLearn ? new Color(1f, 0.84f, 0.36f, 1f) : new Color(0.32f, 0.28f, 0.26f, 0.75f));
            drawBox(batch, assets, r.x, r.y, r.width, r.height, bg, border, canLearn ? 1.6f : 1.1f);

            Texture ic = assets.getSkillIcon(st);
            if (ic != null) {
                batch.setColor(learned || canLearn ? Color.WHITE : new Color(0.55f, 0.55f, 0.55f, 0.85f));
                batch.draw(ic, r.x + 4f, r.y + 3f, 30f, 30f);
                batch.setColor(Color.WHITE);
            }

            small.setColor(learned ? new Color(0.46f, 0.98f, 0.78f, 1f) : (canLearn ? Color.WHITE : new Color(0.55f, 0.52f, 0.50f, 1f)));
            small.draw(batch, st.getDisplayName(), r.x + 40f, r.y + r.height - 5f);
            small.setColor(learned ? new Color(0.42f, 0.86f, 0.70f, 1f) : (canLearn ? new Color(1f, 0.86f, 0.42f, 1f) : new Color(0.84f, 0.42f, 0.38f, 1f)));
            String sub = (def != null && def.getSubtitle() != null && !def.getSubtitle().isBlank()) ? def.getSubtitle() : "";
            String status = learned ? ("APRENDIDA • " + sub) : (canLearn ? "CLIQUE P/ APRENDER (Nv " + reqLv + ")" : "Requer Nivel " + reqLv);
            if (status.length() > 30) status = status.substring(0, 30);
            small.draw(batch, status, r.x + 40f, r.y + 13f);
        }

        ui.setColor(0.56f, 0.86f, 0.98f, 1f);
        ui.draw(batch, "SUPORTES TATICOS (CLIQUE PARA APRENDER PERMANENTEMENTE)",
                panelRect.x + 20f, panelRect.y + 204f);

        for (int i = 0; i < trainerSupportRects.size() && i < trainerSupports.size(); i++) {
            Rectangle r = trainerSupportRects.get(i);
            SupportGemType sup = trainerSupports.get(i);
            int reqLv = reg.getSupportUnlockLevel(sup);
            boolean learned = codex.isSupportLearned(sup);
            boolean canLearn = !learned && player.getLevel() >= reqLv;
            boolean hov = r.contains(mx, my);

            Color bg = learned ? new Color(0.08f, 0.16f, 0.14f, 0.94f)
                    : (canLearn ? (hov ? new Color(0.22f, 0.17f, 0.08f, 0.98f) : new Color(0.13f, 0.10f, 0.07f, 0.96f))
                    : new Color(0.055f, 0.055f, 0.062f, 0.85f));
            Color border = learned ? new Color(0.36f, 0.90f, 0.72f, 0.95f)
                    : (canLearn ? sup.getColor().getRingColor() : new Color(0.32f, 0.28f, 0.26f, 0.75f));
            drawBox(batch, assets, r.x, r.y, r.width, r.height, bg, border, canLearn ? 1.6f : 1.1f);

            small.setColor(learned ? new Color(0.46f, 0.98f, 0.78f, 1f) : (canLearn ? Color.WHITE : new Color(0.55f, 0.52f, 0.50f, 1f)));
            String nm = "[" + sup.getBadgeLetter() + "] " + sup.getDisplayName().replace(" Support", "");
            if (nm.length() > 24) nm = nm.substring(0, 24);
            small.draw(batch, nm, r.x + 8f, r.y + r.height - 4f);
            small.setColor(learned ? new Color(0.42f, 0.86f, 0.70f, 1f) : (canLearn ? new Color(1f, 0.86f, 0.42f, 1f) : new Color(0.84f, 0.42f, 0.38f, 1f)));
            small.draw(batch, learned ? "APRENDIDO" : (canLearn ? "APRENDER (Nv " + reqLv + ")" : "Nivel " + reqLv),
                    r.x + 8f, r.y + 13f);
        }

        // Hover description footer showing exact JSON description of hovered skill!
        if (hoveredTrainerSkill != null) {
            small.setColor(0.96f, 0.90f, 0.68f, 1f);
            String desc = hoveredTrainerSkill.getDisplayName() + ": " + hoveredTrainerSkill.getDescription();
            if (desc.length() > 118) desc = desc.substring(0, 118) + "...";
            small.draw(batch, desc, panelRect.x + 20f, panelRect.y + 18f);
        }
    }

    private int countAcquirable(Player player) {
        SkillCodex codex = player.getSkillCodex();
        SkillAndAuraRegistry reg = SkillAndAuraRegistry.getDefault();
        int n = 0;
        for (SkillType st : SkillType.values()) {
            if (st.isRequiresGem() && !codex.isSkillLearned(st) && player.getLevel() >= reg.getSkillUnlockLevel(st)) n++;
        }
        for (SupportGemType sup : SupportGemType.values()) {
            if (!codex.isSupportLearned(sup) && player.getLevel() >= reg.getSupportUnlockLevel(sup)) n++;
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
