package com.jpoe.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.jpoe.domain.AuraDefinition;
import com.jpoe.domain.GemColor;
import com.jpoe.domain.SkillSheetStats;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SocketResonanceDefinition;
import com.jpoe.domain.SupportGemType;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.game.entity.Player;
import com.jpoe.service.CombatService;
import com.jpoe.service.SkillAndAuraRegistry;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Authentic Path of Exile Character Sheet [C] rendered on the left side of the screen:
 * - Class Portrait + Level medallion + Name / Class / Life / Mana / Energy Shield / Focus
 * - Glowing STR / DEX / INT Attribute Triad using the ornate attribute medallions
 * - Horizontal Active Skill Icon bar (click any skill to inspect its live Offence breakdown!)
 * - Four PoE tabs: Offence | Defence | Misc | Auras (with striped scrollable stat rows)
 */
public class CharacterSheetOverlay {

    private static final float PANEL_W = 468f;
    private static final float PANEL_H = 616f;
    private static final float ROW_H = 22f;

    private enum SheetTab {
        OFFENCE("Offence"),
        DEFENCE("Defence"),
        MISC("Misc"),
        AURAS("Auras");

        final String label;
        SheetTab(String label) { this.label = label; }
    }

    private record StatRow(String label, String value, Color valueColor) {
        StatRow(String label, String value) {
            this(label, value, new Color(0.95f, 0.90f, 0.78f, 1f));
        }
    }

    private final GlyphLayout layout = new GlyphLayout();
    private final Rectangle panelRect = new Rectangle();
    private final Rectangle crestRect = new Rectangle();
    private final Rectangle closeBtnRect = new Rectangle();
    private final Rectangle headerBoxRect = new Rectangle();
    private final Rectangle skillBarRect = new Rectangle();
    private final Rectangle tableRect = new Rectangle();
    private final Rectangle scrollTrackRect = new Rectangle();

    private final List<Rectangle> tabRects = new ArrayList<>();
    private final List<Rectangle> skillIconRects = new ArrayList<>();
    private final List<SkillType> displayedSkills = new ArrayList<>();
    private final List<Rectangle> auraCardRects = new ArrayList<>();
    private final List<AuraDefinition> displayedAuras = new ArrayList<>();

    private SheetTab activeTab = SheetTab.OFFENCE;
    private SkillType selectedSkill = SkillType.HEAVY_STRIKE;
    private int scrollOffset = 0;
    private int lastTotalRows = 0;
    private int lastVisibleRows = 12;
    private boolean closeRequested = false;

    public boolean consumeCloseRequested() {
        if (closeRequested) {
            closeRequested = false;
            return true;
        }
        return false;
    }

    public boolean handleScroll(float amountY, float sx, float sy) {
        computeLayout(null);
        if (!panelRect.contains(sx, sy)) return false;
        int maxScroll = Math.max(0, lastTotalRows - lastVisibleRows);
        scrollOffset = MathUtils.clamp(scrollOffset + (amountY > 0 ? 1 : -1), 0, maxScroll);
        return true;
    }

    private void computeLayout(Player player) {
        float sh = Gdx.graphics.getHeight();
        float px = 18f;
        float py = Math.max(182f, (sh - PANEL_H) * 0.5f + 42f);
        panelRect.set(px, py, PANEL_W, PANEL_H);

        // Matching Gothic Cathedral Crest crowning the Character Sheet window
        float crestW = PANEL_W + 24f;
        float crestH = crestW * (84f / 396f);
        float crestX = px - 12f;
        float crestY = py + PANEL_H - crestH * 0.48f;
        crestRect.set(crestX, crestY, crestW, crestH);
        closeBtnRect.set(
                crestX + (358f / 396f) * crestW,
                crestY + ((84f - 80f) / 84f) * crestH,
                (30f / 396f) * crestW,
                (30f / 84f) * crestH);

        // Upper Character Identity + Attribute Triad section (like PoE Character screen!)
        headerBoxRect.set(px + 12f, py + PANEL_H - 196f, PANEL_W - 24f, 140f);

        // Active Skills horizontal icon strip
        skillBarRect.set(px + 12f, py + PANEL_H - 266f, PANEL_W - 24f, 60f);

        displayedSkills.clear();
        displayedSkills.add(SkillType.BASIC_ATTACK);
        if (player != null) {
            for (SkillType st : player.getSocketedActiveSkills()) {
                if (st != SkillType.BASIC_ATTACK && displayedSkills.size() < 7) {
                    displayedSkills.add(st);
                }
            }
        }
        if (!displayedSkills.contains(selectedSkill) && !displayedSkills.isEmpty()) {
            selectedSkill = displayedSkills.size() > 1 ? displayedSkills.get(1) : displayedSkills.get(0);
        }

        skillIconRects.clear();
        float iconSize = 46f;
        float iconGap = 9f;
        float sx0 = skillBarRect.x + 12f;
        float sy0 = skillBarRect.y + (skillBarRect.height - iconSize) * 0.5f;
        for (int i = 0; i < displayedSkills.size(); i++) {
            skillIconRects.add(new Rectangle(sx0 + i * (iconSize + iconGap), sy0, iconSize, iconSize));
        }

        // 4 PoE Tabs: Offence | Defence | Misc | Auras
        tabRects.clear();
        float tabY = skillBarRect.y - 34f;
        float tabW = 86f;
        float tabGap = 4f;
        for (int i = 0; i < SheetTab.values().length; i++) {
            tabRects.add(new Rectangle(px + 14f + i * (tabW + tabGap), tabY, tabW, 26f));
        }

        // Scrollable striped stat table
        tableRect.set(px + 12f, py + 14f, PANEL_W - 24f, tabY - (py + 14f) - 2f);
        scrollTrackRect.set(tableRect.x + tableRect.width - 14f, tableRect.y + 6f, 10f, tableRect.height - 12f);

        // Aura toggle cards inside Auras tab
        displayedAuras.clear();
        displayedAuras.addAll(SkillAndAuraRegistry.getDefault().getAllAuras());
        auraCardRects.clear();
        float cardH = 38f;
        float cardGap = 4f;
        float auraTop = tableRect.y + tableRect.height - 32f;
        for (int i = 0; i < displayedAuras.size(); i++) {
            float cy = auraTop - (i + 1) * cardH - i * cardGap;
            auraCardRects.add(new Rectangle(tableRect.x + 8f, cy, tableRect.width - 16f, cardH));
        }
    }

    public boolean isPointInside(float sx, float sy) {
        computeLayout(null);
        return panelRect.contains(sx, sy) || closeBtnRect.contains(sx, sy);
    }

    public boolean handleLeftClick(float sx, float sy, GameAssets assets) {
        return handleLeftClick(sx, sy, null, assets);
    }

    public boolean handleLeftClick(float sx, float sy, Player player, GameAssets assets) {
        computeLayout(player);
        if (closeBtnRect.contains(sx, sy)) {
            closeRequested = true;
            assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
            return true;
        }
        if (!panelRect.contains(sx, sy)) return false;

        // Tab clicks
        SheetTab[] tabs = SheetTab.values();
        for (int i = 0; i < tabRects.size() && i < tabs.length; i++) {
            if (tabRects.get(i).contains(sx, sy)) {
                activeTab = tabs[i];
                scrollOffset = 0;
                assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
                return true;
            }
        }

        // Skill bar icon clicks
        for (int i = 0; i < skillIconRects.size() && i < displayedSkills.size(); i++) {
            if (skillIconRects.get(i).contains(sx, sy)) {
                selectedSkill = displayedSkills.get(i);
                if (activeTab == SheetTab.AURAS) {
                    activeTab = SheetTab.OFFENCE;
                }
                scrollOffset = 0;
                assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
                return true;
            }
        }

        // Scrollbar click
        if (activeTab != SheetTab.AURAS && scrollTrackRect.contains(sx, sy)) {
            int maxScroll = Math.max(0, lastTotalRows - lastVisibleRows);
            if (maxScroll > 0) {
                float fracFromTop = 1f - MathUtils.clamp((sy - scrollTrackRect.y) / scrollTrackRect.height, 0f, 1f);
                scrollOffset = MathUtils.clamp(Math.round(fracFromTop * maxScroll), 0, maxScroll);
            }
            return true;
        }

        // Auras toggle clicks
        if (activeTab == SheetTab.AURAS && player != null) {
            for (int i = 0; i < auraCardRects.size() && i < displayedAuras.size(); i++) {
                if (auraCardRects.get(i).contains(sx, sy)) {
                    String auraId = displayedAuras.get(i).getId();
                    boolean changed = player.toggleAura(auraId);
                    assets.getSounds().play(changed ? assets.getSounds().getGemSocket() : assets.getSounds().getLootPickup(),
                            changed ? 0.65f : 0.35f);
                    return true;
                }
            }
        }
        return true;
    }

    public void render(SpriteBatch batch, GameAssets assets, Player player, CombatService combatService,
                       float mouseX, float mouseY) {
        computeLayout(player);

        // Main dark stone gothic panel frame
        batch.setColor(0.24f, 0.21f, 0.19f, 0.96f);
        batch.draw(assets.getHudStoneBgTex(), panelRect.x, panelRect.y, panelRect.width, panelRect.height);
        drawBorder(batch, assets, panelRect.x, panelRect.y, panelRect.width, panelRect.height,
                new Color(0.56f, 0.45f, 0.28f, 0.96f), 2.2f);
        drawBorder(batch, assets, panelRect.x + 4f, panelRect.y + 4f, panelRect.width - 8f, panelRect.height - 8f,
                new Color(0.24f, 0.19f, 0.14f, 0.92f), 1.0f);

        // Crowning Gothic Crest + "CHARACTER" banner
        batch.setColor(Color.WHITE);
        batch.draw(assets.getHudInvCrestTex(), crestRect.x, crestRect.y, crestRect.width, crestRect.height);

        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        String title = "CHARACTER";
        layout.setText(ui, title);
        float tx = panelRect.x + (panelRect.width - layout.width) * 0.5f;
        float ty = panelRect.y + PANEL_H - 12f;
        ui.setColor(0.06f, 0.04f, 0.03f, 0.95f);
        ui.draw(batch, title, tx + 1.5f, ty - 1.5f);
        ui.setColor(0.95f, 0.84f, 0.56f, 1f);
        ui.draw(batch, title, tx, ty);

        // 1. HEADER IDENTITY CARD + ATTRIBUTE TRIAD (PoE Style!)
        renderHeaderAndTriad(batch, assets, ui, small, player);

        // 2. ACTIVE SKILL ICON STRIP
        renderSkillIconStrip(batch, assets, small, mouseX, mouseY);

        // 3. FOUR POE TABS (Offence | Defence | Misc | Auras)
        renderTabs(batch, assets, small, mouseX, mouseY);

        // 4. TAB BODY (Striped Scrollable Table OR Interactive Auras)
        drawBox(batch, assets, tableRect.x, tableRect.y, tableRect.width, tableRect.height,
                new Color(0.065f, 0.058f, 0.052f, 0.96f), new Color(0.50f, 0.40f, 0.25f, 0.92f), 1.5f);

        if (activeTab == SheetTab.AURAS) {
            renderAurasPanel(batch, assets, small, player, mouseX, mouseY);
        } else {
            List<StatRow> rows = buildRowsForTab(activeTab, player, combatService);
            renderStripedTable(batch, assets, small, rows);
        }

        batch.setColor(Color.WHITE);
    }

    private void renderHeaderAndTriad(SpriteBatch batch, GameAssets assets, BitmapFont ui, BitmapFont small, Player player) {
        drawBox(batch, assets, headerBoxRect.x, headerBoxRect.y, headerBoxRect.width, headerBoxRect.height,
                new Color(0.085f, 0.072f, 0.060f, 0.95f), new Color(0.52f, 0.41f, 0.25f, 0.92f), 1.5f);

        // Left: Ornate Class Portrait + Level Badge underneath (matching PoE screenshot!)
        float portSize = 72f;
        float portX = headerBoxRect.x + 10f;
        float portY = headerBoxRect.y + headerBoxRect.height - portSize - 10f;
        Texture portrait = assets.getClassPortrait(player.getCharacterClass());
        if (portrait != null) {
            batch.setColor(Color.WHITE);
            batch.draw(portrait, portX, portY, portSize, portSize);
        }
        drawBorder(batch, assets, portX, portY, portSize, portSize, new Color(0.76f, 0.62f, 0.36f, 0.95f), 1.6f);

        // Level Medallion Box directly below portrait
        float lvW = portSize;
        float lvH = 38f;
        float lvY = headerBoxRect.y + 10f;
        drawBox(batch, assets, portX, lvY, lvW, lvH,
                new Color(0.11f, 0.085f, 0.068f, 0.98f), new Color(0.68f, 0.54f, 0.32f, 0.95f), 1.4f);
        String lvTxt = String.valueOf(player.getLevel());
        layout.setText(ui, lvTxt);
        ui.setColor(0.98f, 0.92f, 0.72f, 1f);
        ui.draw(batch, lvTxt, portX + (lvW - layout.width) * 0.5f, lvY + lvH * 0.5f + layout.height * 0.5f + 5f);
        small.setColor(0.66f, 0.60f, 0.50f, 1f);
        String lvSub = "LEVEL";
        layout.setText(small, lvSub);
        small.draw(batch, lvSub, portX + (lvW - layout.width) * 0.5f, lvY + 12f);

        // Middle: Character Name, Class subtitle, and Life / Mana / Energy Shield / Focus readout
        float infoX = portX + portSize + 12f;
        float infoW = 186f;
        ui.setColor(0.96f, 0.86f, 0.58f, 1f);
        ui.draw(batch, player.getCharacterClass().getDisplayName(), infoX, headerBoxRect.y + headerBoxRect.height - 12f);

        small.setColor(0.70f, 0.66f, 0.58f, 1f);
        small.draw(batch, player.getCharacterClass().getAttributeSubtitle(), infoX, headerBoxRect.y + headerBoxRect.height - 34f);

        // Subtle divider line
        batch.setColor(0.42f, 0.34f, 0.22f, 0.65f);
        batch.draw(assets.getWhitePixel(), infoX, headerBoxRect.y + headerBoxRect.height - 46f, infoW, 1f);
        batch.setColor(Color.WHITE);

        float ry = headerBoxRect.y + headerBoxRect.height - 58f;
        drawMiniKeyVal(batch, small, infoX, infoW, ry, "Life", String.format("%.0f", player.getMaxLife()), new Color(0.98f, 0.54f, 0.48f, 1f));
        ry -= 19f;
        drawMiniKeyVal(batch, small, infoX, infoW, ry, "Mana", String.format("%.0f", player.getMaxMana()), new Color(0.52f, 0.78f, 1f, 1f));
        ry -= 19f;
        drawMiniKeyVal(batch, small, infoX, infoW, ry, "Energy Shield", String.format("%.0f", player.getMaxEnergyShield()), new Color(0.62f, 0.90f, 1f, 1f));
        ry -= 19f;
        var focusEval = player.evaluateCodexFocus();
        drawMiniKeyVal(batch, small, infoX, infoW, ry, "Focus", focusEval.usedFocus() + " / " + focusEval.availableFocus(),
                focusEval.overBudget() ? new Color(1f, 0.40f, 0.34f, 1f) : new Color(0.46f, 0.96f, 0.82f, 1f));

        // Right: PoE Attribute Triad (INT top-blue, STR bottom-left-red, DEX bottom-right-green)
        float triadX = headerBoxRect.x + headerBoxRect.width - 152f;
        float triadY = headerBoxRect.y + 6f;
        float triadW = 144f;
        float triadH = headerBoxRect.height - 12f;
        drawBox(batch, assets, triadX, triadY, triadW, triadH,
                new Color(0.055f, 0.048f, 0.052f, 0.94f), new Color(0.46f, 0.36f, 0.24f, 0.85f), 1.2f);

        float cx = triadX + triadW * 0.5f;
        // Top orb: Intelligence (Blue)
        drawAttributeOrb(batch, assets, ui, small, GemColor.BLUE, cx, triadY + triadH - 36f, 44f,
                String.valueOf(player.getIntelligence()), "Intelligence", true);
        // Bottom-left orb: Strength (Red)
        drawAttributeOrb(batch, assets, ui, small, GemColor.RED, triadX + 36f, triadY + 38f, 44f,
                String.valueOf(player.getStrength()), "Strength", false);
        // Bottom-right orb: Dexterity (Green)
        drawAttributeOrb(batch, assets, ui, small, GemColor.GREEN, triadX + triadW - 36f, triadY + 38f, 44f,
                String.valueOf(player.getDexterity()), "Dexterity", false);
    }

    private void drawAttributeOrb(SpriteBatch batch, GameAssets assets, BitmapFont ui, BitmapFont small,
                                  GemColor color, float cx, float cy, float size,
                                  String number, String label, boolean labelAbove) {
        Texture orbTex = assets.getPassiveAttributeIcon(color);
        if (orbTex != null) {
            // Subtle dim behind the number so the white attribute value pops crisply!
            batch.setColor(0.76f, 0.76f, 0.76f, 1f);
            batch.draw(orbTex, cx - size * 0.5f, cy - size * 0.5f, size, size);
            batch.setColor(Color.WHITE);
        }
        // Dark central scrim circle for ultra-crisp number readability
        batch.setColor(0.04f, 0.04f, 0.06f, 0.62f);
        float core = size * 0.52f;
        batch.draw(assets.getWhitePixel(), cx - core * 0.5f, cy - core * 0.5f, core, core);
        batch.setColor(Color.WHITE);

        layout.setText(small, number);
        small.setColor(0.04f, 0.04f, 0.04f, 0.95f);
        small.draw(batch, number, cx - layout.width * 0.5f + 1f, cy + layout.height * 0.5f - 1f);
        small.setColor(Color.WHITE);
        small.draw(batch, number, cx - layout.width * 0.5f, cy + layout.height * 0.5f);

        Color lblCol = switch (color) {
            case RED -> new Color(0.96f, 0.48f, 0.42f, 1f);
            case GREEN -> new Color(0.46f, 0.94f, 0.58f, 1f);
            case BLUE -> new Color(0.54f, 0.78f, 1.0f, 1f);
        };
        layout.setText(small, label);
        float ly = labelAbove ? (cy + size * 0.5f + 11f) : (cy - size * 0.5f - 2f);
        small.setColor(lblCol);
        small.draw(batch, label, cx - layout.width * 0.5f, ly);
    }

    private void drawMiniKeyVal(SpriteBatch batch, BitmapFont small, float x, float w, float y,
                                String key, String val, Color valColor) {
        small.setColor(0.82f, 0.75f, 0.60f, 1f);
        small.draw(batch, key, x, y);
        layout.setText(small, val);
        small.setColor(valColor);
        small.draw(batch, val, x + w - layout.width, y);
    }

    private void renderSkillIconStrip(SpriteBatch batch, GameAssets assets, BitmapFont small, float mx, float my) {
        drawBox(batch, assets, skillBarRect.x, skillBarRect.y, skillBarRect.width, skillBarRect.height,
                new Color(0.055f, 0.050f, 0.048f, 0.96f), new Color(0.46f, 0.37f, 0.24f, 0.90f), 1.4f);

        for (int i = 0; i < skillIconRects.size() && i < displayedSkills.size(); i++) {
            Rectangle r = skillIconRects.get(i);
            SkillType st = displayedSkills.get(i);
            boolean sel = (st == selectedSkill);
            boolean hov = r.contains(mx, my);

            if (sel) {
                // Radiant golden PoE selection frame around active skill icon!
                drawBox(batch, assets, r.x - 3f, r.y - 3f, r.width + 6f, r.height + 6f,
                        new Color(0.28f, 0.19f, 0.07f, 0.95f), new Color(1.0f, 0.86f, 0.42f, 1f), 2.2f);
            } else {
                drawBox(batch, assets, r.x - 1f, r.y - 1f, r.width + 2f, r.height + 2f,
                        new Color(0.08f, 0.07f, 0.06f, 0.92f),
                        hov ? new Color(0.84f, 0.72f, 0.44f, 0.95f) : new Color(0.36f, 0.30f, 0.22f, 0.85f), 1.2f);
            }

            Texture tex = assets.getSkillIcon(st);
            if (tex != null) {
                batch.setColor(sel || hov ? Color.WHITE : new Color(0.82f, 0.82f, 0.82f, 1f));
                batch.draw(tex, r.x, r.y, r.width, r.height);
                batch.setColor(Color.WHITE);
            }
        }
    }

    private void renderTabs(SpriteBatch batch, GameAssets assets, BitmapFont small, float mx, float my) {
        SheetTab[] tabs = SheetTab.values();
        for (int i = 0; i < tabRects.size() && i < tabs.length; i++) {
            Rectangle r = tabRects.get(i);
            boolean sel = (tabs[i] == activeTab);
            boolean hov = r.contains(mx, my);
            Color bg = sel ? new Color(0.24f, 0.17f, 0.10f, 0.98f)
                    : (hov ? new Color(0.15f, 0.12f, 0.09f, 0.95f) : new Color(0.09f, 0.075f, 0.065f, 0.92f));
            Color border = sel ? new Color(0.95f, 0.78f, 0.42f, 1f) : new Color(0.46f, 0.37f, 0.25f, 0.88f);
            drawBox(batch, assets, r.x, r.y, r.width, r.height, bg, border, sel ? 1.8f : 1.2f);
            small.setColor(sel ? new Color(1.0f, 0.92f, 0.66f, 1f) : new Color(0.76f, 0.70f, 0.58f, 1f));
            layout.setText(small, tabs[i].label);
            small.draw(batch, tabs[i].label, r.x + (r.width - layout.width) * 0.5f, r.y + (r.height + layout.height) * 0.5f);
        }
    }

    private List<StatRow> buildRowsForTab(SheetTab tab, Player player, CombatService combatService) {
        List<StatRow> rows = new ArrayList<>();
        SkillSheetStats st = combatService.computeSkillStats(player, selectedSkill);

        switch (tab) {
            case OFFENCE -> {
                rows.add(new StatRow("Selected Skill", selectedSkill.getDisplayName(), new Color(1.0f, 0.88f, 0.46f, 1f)));
                rows.add(new StatRow("Damage per Second", String.format("%.1f", st.estimatedDps()), new Color(1.0f, 0.90f, 0.42f, 1f)));
                rows.add(new StatRow(selectedSkill.isSpell() ? "Casts per Second" : "Attacks per Second",
                        String.format("%.2f", st.attacksPerSecond())));
                rows.add(new StatRow("Total Combined Damage",
                        String.format("%.0f - %.0f", st.totalMin(), st.totalMax())));
                if (st.physMax() > 0f) {
                    rows.add(new StatRow("Physical Damage", String.format("%.0f - %.0f", st.physMin(), st.physMax())));
                }
                if (st.fireMax() > 0f) {
                    rows.add(new StatRow("Fire Damage", String.format("%.0f - %.0f", st.fireMin(), st.fireMax()),
                            new Color(1.0f, 0.54f, 0.24f, 1f)));
                }
                if (st.coldMax() > 0f) {
                    rows.add(new StatRow("Cold Damage", String.format("%.0f - %.0f", st.coldMin(), st.coldMax()),
                            new Color(0.42f, 0.82f, 1.0f, 1f)));
                }
                if (st.lightningMax() > 0f) {
                    rows.add(new StatRow("Lightning Damage", String.format("%.0f - %.0f", st.lightningMin(), st.lightningMax()),
                            new Color(0.86f, 0.88f, 1.0f, 1f)));
                }
                if (st.chaosMax() > 0f) {
                    rows.add(new StatRow("Chaos Damage", String.format("%.0f - %.0f", st.chaosMin(), st.chaosMax()),
                            new Color(0.86f, 0.42f, 0.96f, 1f)));
                }
                float speedPct = (player.getSkillAttackSpeedMultiplier(selectedSkill) - 1f) * 100f;
                rows.add(new StatRow(selectedSkill.isSpell() ? "Cast Speed Modifier" : "Attack Speed Modifier",
                        String.format("%+.0f%%", speedPct)));
                rows.add(new StatRow("Critical Strike Chance", String.format("%.1f%%", st.critChance() * 100f),
                        new Color(1.0f, 0.86f, 0.44f, 1f)));
                rows.add(new StatRow("Critical Strike Multiplier", String.format("%.0f%%", st.critMultiplier() * 100f),
                        new Color(1.0f, 0.86f, 0.44f, 1f)));
                rows.add(new StatRow("Area of Effect", String.format("%.0f%%", st.aoeRadiusPercent())));
                int proj = player.getProjectileCount(selectedSkill);
                if (proj > 0) {
                    rows.add(new StatRow("Projectiles", String.valueOf(proj)));
                }
                rows.add(new StatRow("Life Leech", String.format("%.1f%%", st.lifeLeechPercent()),
                        new Color(0.96f, 0.48f, 0.48f, 1f)));
                rows.add(new StatRow("Mana Cost", String.format("%.0f", st.manaCost()),
                        new Color(0.54f, 0.78f, 1.0f, 1f)));
                String supStr = st.linkedSupports().isEmpty() ? "None"
                        : st.linkedSupports().stream().map(SupportGemType::getDisplayName)
                        .map(n -> n.replace(" Support", "")).collect(Collectors.joining(", "));
                rows.add(new StatRow("Linked Supports", supStr, new Color(0.46f, 0.96f, 0.78f, 1f)));
            }
            case DEFENCE -> {
                rows.add(new StatRow("Armour", String.format("%.0f", player.getTotalArmor())));
                float estDr = Math.min(90f, (player.getTotalArmor() / (player.getTotalArmor() + 250f)) * 100f);
                rows.add(new StatRow("Est. Physical Damage Reduction", String.format("%.0f%%", estDr)));
                rows.add(new StatRow("Evasion Rating", String.format("%.0f", player.getTotalEvasion())));
                float estEvade = Math.min(75f, (player.getTotalEvasion() / (player.getTotalEvasion() + 300f)) * 100f);
                rows.add(new StatRow("Chance to Evade Attacks", String.format("%.0f%%", estEvade)));
                rows.add(new StatRow("Block Chance", String.format("%.0f%%", player.getBlockChance() * 100f)));
                rows.add(new StatRow("Maximum Life", String.format("%.0f", player.getMaxLife()),
                        new Color(0.98f, 0.52f, 0.48f, 1f)));
                rows.add(new StatRow("Life Regeneration per Second", String.format("%.1f", player.getLifeRegenPerSec())));
                rows.add(new StatRow("Maximum Energy Shield", String.format("%.0f", player.getMaxEnergyShield()),
                        new Color(0.62f, 0.90f, 1.0f, 1f)));
                rows.add(new StatRow("Maximum Mana", String.format("%.0f", player.getMaxMana()),
                        new Color(0.54f, 0.78f, 1.0f, 1f)));
                rows.add(new StatRow("Mana Regeneration per Second", String.format("%.1f", player.getManaRegenPerSec())));
                rows.add(new StatRow("Fire Resistance", String.format("%.0f%% (Cap 75%%)", player.getFireResistance()),
                        new Color(1.0f, 0.48f, 0.28f, 1f)));
                rows.add(new StatRow("Cold Resistance", String.format("%.0f%% (Cap 75%%)", player.getColdResistance()),
                        new Color(0.44f, 0.82f, 1.0f, 1f)));
                rows.add(new StatRow("Lightning Resistance", String.format("%.0f%% (Cap 75%%)", player.getLightningResistance()),
                        new Color(0.92f, 0.92f, 0.44f, 1f)));
                rows.add(new StatRow("Chaos Resistance", String.format("%.0f%% (Cap 75%%)", player.getChaosResistance()),
                        new Color(0.86f, 0.44f, 0.96f, 1f)));
            }
            case MISC -> {
                rows.add(new StatRow("Class", player.getCharacterClass().getDisplayName(), new Color(1f, 0.88f, 0.48f, 1f)));
                rows.add(new StatRow("Character Level", String.valueOf(player.getLevel())));
                rows.add(new StatRow("Experience", player.getXp() + " / " + player.getXpToNextLevel()));
                rows.add(new StatRow("Movement Speed", String.format("%.0f (%+.0f%%)", player.getTotalMoveSpeed(), player.getMoveSpeedBonusPercent())));
                var fEval = player.evaluateCodexFocus();
                rows.add(new StatRow("Total Focus Budget", fEval.usedFocus() + " / " + fEval.availableFocus(),
                        fEval.overBudget() ? new Color(1f, 0.40f, 0.34f, 1f) : new Color(0.46f, 0.96f, 0.82f, 1f)));
                rows.add(new StatRow("Allocated Passive Nodes", String.valueOf(player.getAllocatedPassives().size())));
                rows.add(new StatRow("Unspent Passive Points", String.valueOf(player.getUnspentPassivePoints()),
                        player.getUnspentPassivePoints() > 0 ? new Color(1f, 0.88f, 0.36f, 1f) : Color.WHITE));
                rows.add(new StatRow("Dual Wielding", player.getEquipment().isDualWielding() ? "Active (+10% IAS, +15% Block)" : "No"));
                rows.add(new StatRow("Mana Reserved (Flat Auras)", String.format("%.0f / %.0f", player.getReservedMana(), player.getMaxMana()),
                        new Color(0.54f, 0.78f, 1.0f, 1f)));
                List<SocketResonanceDefinition.ActiveResonance> resList = player.getActiveEquipmentResonances();
                if (resList.isEmpty()) {
                    rows.add(new StatRow("Active Link Resonances", "None"));
                } else {
                    for (var ar : resList) {
                        rows.add(new StatRow("Resonance: " + ar.definition().getName(),
                                ar.definition().getPattern(), new Color(0.44f, 0.96f, 0.80f, 1f)));
                    }
                }
            }
            case AURAS -> {}
        }
        return rows;
    }

    private void renderStripedTable(SpriteBatch batch, GameAssets assets, BitmapFont small, List<StatRow> rows) {
        float innerX = tableRect.x + 6f;
        float innerW = tableRect.width - 24f;
        float topY = tableRect.y + tableRect.height - 6f;
        int visible = Math.max(1, (int) ((tableRect.height - 12f) / ROW_H));
        lastTotalRows = rows.size();
        lastVisibleRows = visible;
        int maxScroll = Math.max(0, rows.size() - visible);
        scrollOffset = MathUtils.clamp(scrollOffset, 0, maxScroll);

        for (int i = 0; i < visible && (i + scrollOffset) < rows.size(); i++) {
            StatRow row = rows.get(i + scrollOffset);
            float ry = topY - (i + 1) * ROW_H;
            // Classic PoE zebra-striped stat rows!
            batch.setColor((i + scrollOffset) % 2 == 0
                    ? new Color(0.115f, 0.100f, 0.088f, 0.92f)
                    : new Color(0.080f, 0.070f, 0.064f, 0.92f));
            batch.draw(assets.getWhitePixel(), innerX, ry, innerW, ROW_H);
            batch.setColor(Color.WHITE);

            float textY = ry + 16f;
            small.setColor(0.84f, 0.76f, 0.58f, 1f);
            String lbl = row.label();
            if (lbl.length() > 34) lbl = lbl.substring(0, 34);
            small.draw(batch, lbl, innerX + 8f, textY);

            String val = row.value();
            if (val.length() > 26) val = val.substring(0, 26);
            layout.setText(small, val);
            small.setColor(row.valueColor());
            small.draw(batch, val, innerX + innerW - layout.width - 8f, textY);
        }

        // Scrollbar track & bronze thumb (just like PoE!)
        drawBox(batch, assets, scrollTrackRect.x, scrollTrackRect.y, scrollTrackRect.width, scrollTrackRect.height,
                new Color(0.05f, 0.045f, 0.042f, 0.95f), new Color(0.42f, 0.34f, 0.22f, 0.85f), 1.0f);
        float thumbFrac = rows.isEmpty() ? 1f : Math.min(1f, visible / (float) rows.size());
        float thumbH = Math.max(24f, (scrollTrackRect.height - 4f) * thumbFrac);
        float travel = Math.max(0f, (scrollTrackRect.height - 4f) - thumbH);
        float thumbY = scrollTrackRect.y + 2f + travel * (maxScroll == 0 ? 1f : (1f - (scrollOffset / (float) maxScroll)));
        batch.setColor(0.68f, 0.44f, 0.24f, 0.95f);
        batch.draw(assets.getWhitePixel(), scrollTrackRect.x + 2f, thumbY, scrollTrackRect.width - 4f, thumbH);
        batch.setColor(Color.WHITE);
    }

    private void renderAurasPanel(SpriteBatch batch, GameAssets assets, BitmapFont small,
                                  Player player, float mx, float my) {
        float yTop = tableRect.y + tableRect.height - 10f;
        small.setColor(0.58f, 0.82f, 1.0f, 1f);
        small.draw(batch, String.format("FLAT MANA RESERVATION  |  Reserved: %.0f  |  Available: %.0f / %.0f",
                player.getReservedMana(), player.getAvailableMaxMana(), player.getMaxMana()),
                tableRect.x + 10f, yTop);

        for (int i = 0; i < auraCardRects.size() && i < displayedAuras.size(); i++) {
            Rectangle r = auraCardRects.get(i);
            if (r.y < tableRect.y + 4f) continue;
            AuraDefinition aura = displayedAuras.get(i);
            boolean active = player.isAuraActive(aura.getId());
            boolean canAfford = active || player.getAvailableMaxMana() >= aura.getFlatManaReservation();
            boolean hov = r.contains(mx, my);

            Color bg = active ? new Color(0.11f, 0.19f, 0.24f, 0.96f)
                    : (hov && canAfford ? new Color(0.16f, 0.13f, 0.10f, 0.95f) : new Color(0.08f, 0.072f, 0.068f, 0.92f));
            Color border = active ? new Color(0.38f, 0.88f, 1.0f, 1f)
                    : (canAfford ? new Color(0.46f, 0.38f, 0.26f, 0.88f) : new Color(0.32f, 0.24f, 0.24f, 0.72f));
            drawBox(batch, assets, r.x, r.y, r.width, r.height, bg, border, active ? 1.8f : 1.2f);

            small.setColor(active ? new Color(0.52f, 0.96f, 1.0f, 1f) : (canAfford ? Color.WHITE : new Color(0.56f, 0.50f, 0.50f, 1f)));
            small.draw(batch, aura.getName() + (active ? "  [ACTIVE]" : ""), r.x + 10f, r.y + r.height - 5f);

            String costTxt = String.format("Reserves %.0f Mana", aura.getFlatManaReservation());
            layout.setText(small, costTxt);
            small.setColor(canAfford ? new Color(0.56f, 0.80f, 1.0f, 1f) : new Color(0.95f, 0.42f, 0.38f, 1f));
            small.draw(batch, costTxt, r.x + r.width - layout.width - 10f, r.y + r.height - 5f);

            String desc = aura.getDescription();
            if (desc.length() > 54) desc = desc.substring(0, 54) + "...";
            small.setColor(0.76f, 0.72f, 0.64f, 0.95f);
            small.draw(batch, desc, r.x + 10f, r.y + 13f);
        }
    }

    private void drawBox(SpriteBatch batch, GameAssets assets, float x, float y, float w, float h,
                         Color bg, Color border, float bw) {
        batch.setColor(bg);
        batch.draw(assets.getWhitePixel(), x, y, w, h);
        drawBorder(batch, assets, x, y, w, h, border, bw);
        batch.setColor(Color.WHITE);
    }

    private void drawBorder(SpriteBatch batch, GameAssets assets, float x, float y, float w, float h,
                            Color border, float bw) {
        batch.setColor(border);
        batch.draw(assets.getWhitePixel(), x, y, w, bw);
        batch.draw(assets.getWhitePixel(), x, y + h - bw, w, bw);
        batch.draw(assets.getWhitePixel(), x, y, bw, h);
        batch.draw(assets.getWhitePixel(), x + w - bw, y, bw, h);
        batch.setColor(Color.WHITE);
    }
}
