package com.jpoe.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.jpoe.domain.SkillSheetStats;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SupportGemType;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.game.entity.Player;
import com.jpoe.service.CombatService;

import java.util.ArrayList;
import java.util.List;

/**
 * Authentic Path of Exile Character Sheet [C] rendered on the left side of the screen
 * (can stay open side-by-side with [I] Inventory to watch DPS, Fire/Elem, Crit, AoE & Defence update live!).
 */
public class CharacterSheetOverlay {

    private static final float PANEL_W = 428f;
    private static final float PANEL_H = 616f;

    private final GlyphLayout layout = new GlyphLayout();
    private final Rectangle panelRect = new Rectangle();
    private final List<Rectangle> skillTabRects = new ArrayList<>();
    private final List<SkillType> displayedSkills = new ArrayList<>();

    private SkillType selectedSkill = SkillType.HEAVY_STRIKE;

    private void computeLayout(Player player) {
        float sh = Gdx.graphics.getHeight();
        float px = 20f;
        float py = Math.max(122f, (sh - PANEL_H) * 0.5f + 34f);
        panelRect.set(px, py, PANEL_W, PANEL_H);

        displayedSkills.clear();
        if (player != null) {
            for (SkillType st : player.getSocketedActiveSkills()) {
                if (displayedSkills.size() < 6) displayedSkills.add(st);
            }
        }
        if (displayedSkills.size() < 6) {
            displayedSkills.add(SkillType.BASIC_ATTACK);
        }
        if (!displayedSkills.contains(selectedSkill) && !displayedSkills.isEmpty()) {
            selectedSkill = displayedSkills.get(0);
        }

        skillTabRects.clear();
        int n = Math.max(1, displayedSkills.size());
        float gap = 4f;
        float tabW = (PANEL_W - 32f - gap * (n - 1)) / n;
        float tabY = py + PANEL_H - 118f;
        for (int i = 0; i < n; i++) {
            skillTabRects.add(new Rectangle(px + 16f + i * (tabW + gap), tabY, tabW, 42f));
        }
    }

    public boolean isPointInside(float sx, float sy) {
        computeLayout(null);
        return panelRect.contains(sx, sy);
    }

    public boolean handleLeftClick(float sx, float sy, GameAssets assets) {
        if (!panelRect.contains(sx, sy)) return false;

        for (int i = 0; i < skillTabRects.size() && i < displayedSkills.size(); i++) {
            if (skillTabRects.get(i).contains(sx, sy)) {
                selectedSkill = displayedSkills.get(i);
                assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
                return true;
            }
        }
        return true;
    }

    public void render(SpriteBatch batch, GameAssets assets, Player player, CombatService combatService,
                       float mouseX, float mouseY) {
        computeLayout(player);

        // Dark Obsidian Stone Panel + Double Antique Gold Border
        batch.setColor(0.95f, 0.94f, 0.92f, 0.97f);
        batch.draw(assets.getHudStoneBgTex(), panelRect.x, panelRect.y, panelRect.width, panelRect.height);
        drawDoubleFrame(batch, assets, panelRect.x, panelRect.y, panelRect.width, panelRect.height,
                new Color(0.68f, 0.56f, 0.34f, 0.98f));

        BitmapFont heading = assets.getHeadingFont();
        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        heading.setColor(0.94f, 0.82f, 0.54f, 1f);
        heading.draw(batch, "CHARACTER  SHEET", panelRect.x + 20f, panelRect.y + panelRect.height - 18f);
        small.setColor(0.66f, 0.63f, 0.58f, 1f);
        small.draw(batch, "[C] Close", panelRect.x + panelRect.width - 74f, panelRect.y + panelRect.height - 22f);

        // Subtitle: Class, Level, Attributes
        small.setColor(0.84f, 0.80f, 0.72f, 1f);
        small.draw(batch, String.format("Lv %d Marauder   |   STR %d   DEX %d   INT %d",
                player.getLevel(), player.getStrength(), player.getDexterity(), player.getIntelligence()),
                panelRect.x + 20f, panelRect.y + panelRect.height - 52f);

        // 1. Dynamic Skill Selector Tabs for ALL currently socketed Active Skill Gems!
        for (int i = 0; i < displayedSkills.size() && i < skillTabRects.size(); i++) {
            SkillType st = displayedSkills.get(i);
            Rectangle r = skillTabRects.get(i);
            boolean active = (st == selectedSkill);
            boolean unlocked = player.isSkillUnlocked(st);
            boolean hov = r.contains(mouseX, mouseY);

            Color bg = active ? new Color(0.22f, 0.16f, 0.08f, 0.98f)
                    : (hov ? new Color(0.14f, 0.12f, 0.11f, 0.96f) : new Color(0.06f, 0.055f, 0.065f, 0.95f));
            Color border = active ? new Color(0.96f, 0.80f, 0.38f, 1f)
                    : (unlocked ? new Color(0.46f, 0.38f, 0.24f, 0.92f) : new Color(0.25f, 0.22f, 0.22f, 0.75f));
            drawBox(batch, assets, r.x, r.y, r.width, r.height, bg, border, active ? 2.0f : 1.2f);

            float iconSz = r.width >= 76f ? 28f : 32f;
            float iconX = r.width >= 76f ? (r.x + 5f) : (r.x + (r.width - iconSz) * 0.5f);
            batch.setColor(unlocked ? Color.WHITE : new Color(0.35f, 0.35f, 0.38f, 0.85f));
            batch.draw(assets.getSkillIcon(st), iconX, r.y + (r.height - iconSz) * 0.5f, iconSz, iconSz);
            batch.setColor(Color.WHITE);

            if (r.width >= 76f) {
                String shortName = switch (st) {
                    case HEAVY_STRIKE -> "Heavy";
                    case CLEAVE -> "Cleave";
                    case LEAP_SLAM -> "Leap";
                    case GROUND_SLAM -> "Slam";
                    case DASH -> "Dash";
                    case FIREBOLT -> "Fire";
                    case FROSTBOLT -> "Frost";
                    case SPARKS -> "Spark";
                    case CHAIN_LIGHTNING -> "Chain";
                    case BASIC_ATTACK -> "Basic";
                    default -> st.getDisplayName();
                };
                small.setColor(unlocked ? (active ? new Color(1f, 0.92f, 0.62f, 1f) : Color.WHITE) : new Color(0.50f, 0.46f, 0.44f, 1f));
                small.draw(batch, shortName, r.x + 36f, r.y + 27f);
            }
        }

        SkillSheetStats stats = combatService.computeSkillStats(player, selectedSkill);

        // 2. OFFENCE SECTION (Selected Skill)
        float offTop = panelRect.y + panelRect.height - 132f;
        float offH = 266f;
        float offY = offTop - offH;
        drawBox(batch, assets, panelRect.x + 16f, offY, PANEL_W - 32f, offH,
                new Color(0.05f, 0.048f, 0.058f, 0.96f), new Color(0.48f, 0.38f, 0.24f, 0.92f), 1.4f);

        float lx = panelRect.x + 28f;
        float rx = panelRect.x + PANEL_W - 28f;
        float cy = offTop - 16f;

        ui.setColor(0.96f, 0.80f, 0.42f, 1f);
        ui.draw(batch, "OFFENCE — " + selectedSkill.getDisplayName().toUpperCase(), lx, cy);
        if (!stats.available()) {
            small.setColor(0.95f, 0.34f, 0.28f, 1f);
            drawRightText(batch, small, "NOT SOCKETED", rx, cy);
        } else {
            ui.setColor(1f, 0.90f, 0.46f, 1f);
            drawRightText(batch, ui, String.format("DPS: %.1f", stats.estimatedDps()), rx, cy);
        }

        cy -= 28f;
        drawStatRow(batch, small, lx, rx, cy, "Combined Damage",
                String.format("%.0f - %.0f", stats.totalMin(), stats.totalMax()), Color.WHITE);
        cy -= 21f;
        drawStatRow(batch, small, lx, rx, cy, "Physical Damage",
                String.format("%.0f - %.0f  (+%.0f%% inc)", stats.physMin(), stats.physMax(), player.getIncreasedPhysicalDamage() * 100f),
                new Color(0.90f, 0.86f, 0.78f, 1f));
        cy -= 21f;
        drawStatRow(batch, small, lx, rx, cy, "Fire Damage",
                stats.fireMax() > 0.1f ? String.format("%.0f - %.0f", stats.fireMin(), stats.fireMax()) : "0",
                stats.fireMax() > 0.1f ? new Color(1.0f, 0.50f, 0.20f, 1f) : new Color(0.45f, 0.44f, 0.44f, 1f));
        cy -= 21f;
        drawStatRow(batch, small, lx, rx, cy, "Cold / Lightning Damage",
                String.format("%.0f-%.0f  /  %.0f-%.0f", stats.coldMin(), stats.coldMax(), stats.lightningMin(), stats.lightningMax()),
                (stats.coldMax() + stats.lightningMax() > 0.1f) ? new Color(0.56f, 0.84f, 1.0f, 1f) : new Color(0.45f, 0.44f, 0.44f, 1f));
        cy -= 21f;
        drawStatRow(batch, small, lx, rx, cy, "Attacks per Second",
                String.format("%.2f /s", stats.attacksPerSecond()), new Color(0.76f, 0.94f, 0.76f, 1f));
        cy -= 21f;
        String critText = player.getPassives().resoluteTechnique()
                ? "0% (Resolute Technique)"
                : String.format("%.1f%%   (x%.0f%% Multi)", stats.critChance() * 100f, stats.critMultiplier() * 100f);
        drawStatRow(batch, small, lx, rx, cy, "Critical Strike", critText, new Color(1.0f, 0.88f, 0.36f, 1f));
        cy -= 21f;
        drawStatRow(batch, small, lx, rx, cy, "Area of Effect / Leech",
                String.format("%.0f%% AoE   |   %.1f%% Leech", stats.aoeRadiusPercent(), stats.lifeLeechPercent()),
                new Color(0.54f, 0.86f, 0.98f, 1f));
        cy -= 21f;
        String costLabel = player.getPassives().bloodMagic() ? "Life Cost (Blood Magic)" : "Mana Cost";
        drawStatRow(batch, small, lx, rx, cy, costLabel,
                String.format("%.0f", stats.manaCost()),
                player.getPassives().bloodMagic() ? new Color(0.96f, 0.36f, 0.30f, 1f) : new Color(0.46f, 0.72f, 1.0f, 1f));

        // Linked Support Gems strip inside Offence box!
        cy -= 24f;
        small.setColor(0.84f, 0.76f, 0.54f, 1f);
        small.draw(batch, "Linked Supports:", lx, cy);
        if (stats.linkedSupports().isEmpty()) {
            small.setColor(0.52f, 0.50f, 0.48f, 1f);
            small.draw(batch, "None (link gems in [I] Gear!)", lx + 114f, cy);
        } else {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < stats.linkedSupports().size(); i++) {
                SupportGemType sup = stats.linkedSupports().get(i);
                if (i > 0) sb.append(", ");
                sb.append("[").append(sup.getBadgeLetter()).append("] ").append(sup.getDisplayName().replace(" Support", ""));
            }
            small.setColor(0.36f, 0.96f, 0.78f, 1f);
            small.draw(batch, sb.toString(), lx + 112f, cy);
        }

        // 3. DEFENCE & SURVIVABILITY SECTION
        float defTop = offY - 12f;
        float defH = defTop - (panelRect.y + 18f);
        float defY = panelRect.y + 18f;
        drawBox(batch, assets, panelRect.x + 16f, defY, PANEL_W - 32f, defH,
                new Color(0.05f, 0.048f, 0.058f, 0.96f), new Color(0.42f, 0.36f, 0.25f, 0.92f), 1.4f);

        cy = defTop - 16f;
        ui.setColor(0.96f, 0.80f, 0.42f, 1f);
        ui.draw(batch, "DEFENCE  &  CHARACTER", lx, cy);

        cy -= 26f;
        drawStatRow(batch, small, lx, rx, cy, "Maximum Life",
                String.format("%.0f  (+%.1f/s regen)", player.getMaxLife(), player.getLifeRegenPerSec()),
                new Color(0.98f, 0.44f, 0.40f, 1f));
        cy -= 21f;
        drawStatRow(batch, small, lx, rx, cy, "Maximum Mana",
                player.getPassives().bloodMagic()
                        ? "0 (Blood Magic)"
                        : String.format("%.0f  (+%.1f/s regen)", player.getMaxMana(), player.getManaRegenPerSec()),
                new Color(0.46f, 0.72f, 1.0f, 1f));
        cy -= 21f;
        drawStatRow(batch, small, lx, rx, cy, "Armour (Est. Phys DR)",
                String.format("%.0f  (%.0f%% reduction)", player.getTotalArmor(), player.getEstimatedPhysDamageReduction() * 100f),
                new Color(0.88f, 0.86f, 0.80f, 1f));
        cy -= 21f;
        drawStatRow(batch, small, lx, rx, cy, "Elemental Resistances",
                String.format("Fire %.0f%%  |  Cold %.0f%%  |  Light %.0f%%",
                        player.getFireResistance(), player.getColdResistance(), player.getLightningResistance()),
                new Color(0.96f, 0.74f, 0.42f, 1f));
        cy -= 21f;
        drawStatRow(batch, small, lx, rx, cy, "Movement Speed",
                String.format("%.0f  (+%.0f%%)", player.getTotalMoveSpeed(), player.getMoveSpeedBonusPercent() * 100f),
                new Color(0.76f, 0.94f, 0.76f, 1f));
        cy -= 21f;

        List<String> keystones = new ArrayList<>();
        if (player.getPassives().resoluteTechnique()) keystones.add("Resolute Technique");
        if (player.getPassives().bloodMagic()) keystones.add("Blood Magic");
        if (player.getPassives().vaalPact()) keystones.add("Vaal Pact");
        drawStatRow(batch, small, lx, rx, cy, "Active Keystones",
                keystones.isEmpty() ? "None ([P] Passive Tree)" : String.join(", ", keystones),
                keystones.isEmpty() ? new Color(0.54f, 0.52f, 0.50f, 1f) : new Color(0.36f, 0.96f, 0.82f, 1f));

        batch.setColor(Color.WHITE);
    }

    private void drawStatRow(SpriteBatch batch, BitmapFont font, float lx, float rx, float y,
                             String label, String value, Color valCol) {
        font.setColor(0.74f, 0.72f, 0.68f, 1f);
        font.draw(batch, label, lx, y);
        font.setColor(valCol);
        drawRightText(batch, font, value, rx, y);
    }

    private void drawRightText(SpriteBatch batch, BitmapFont font, String text, float rightX, float y) {
        layout.setText(font, text);
        font.draw(batch, text, rightX - layout.width, y);
    }

    private void drawDoubleFrame(SpriteBatch batch, GameAssets assets, float x, float y, float w, float h, Color border) {
        batch.setColor(0.05f, 0.04f, 0.04f, 1f);
        drawHollowRect(batch, assets, x - 2f, y - 2f, w + 4f, h + 4f, 2f);
        batch.setColor(border);
        drawHollowRect(batch, assets, x, y, w, h, 2f);
        batch.setColor(0.28f, 0.22f, 0.14f, 0.9f);
        drawHollowRect(batch, assets, x + 4f, y + 4f, w - 8f, h - 8f, 1f);
        batch.setColor(Color.WHITE);
    }

    private void drawHollowRect(SpriteBatch batch, GameAssets assets, float x, float y, float w, float h, float bw) {
        batch.draw(assets.getWhitePixel(), x, y, w, bw);
        batch.draw(assets.getWhitePixel(), x, y + h - bw, w, bw);
        batch.draw(assets.getWhitePixel(), x, y, bw, h);
        batch.draw(assets.getWhitePixel(), x + w - bw, y, bw, h);
    }

    private void drawBox(SpriteBatch batch, GameAssets assets, float x, float y, float w, float h, Color bg, Color border, float bw) {
        batch.setColor(bg);
        batch.draw(assets.getWhitePixel(), x, y, w, h);
        batch.setColor(border);
        drawHollowRect(batch, assets, x, y, w, h, bw);
        batch.setColor(Color.WHITE);
    }
}
