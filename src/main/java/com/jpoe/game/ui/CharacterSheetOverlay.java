package com.jpoe.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.jpoe.domain.AuraDefinition;
import com.jpoe.domain.SkillSheetStats;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SupportGemType;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.game.entity.Player;
import com.jpoe.service.CombatService;
import com.jpoe.service.SkillAndAuraRegistry;

import java.util.ArrayList;
import java.util.List;

/**
 * Authentic Path of Exile Character Sheet [C] rendered on the left side of the screen
 * (can stay open side-by-side with [I] Inventory to watch DPS, Fire/Elem, Crit, AoE, Auras & Defence update live!).
 */
public class CharacterSheetOverlay {

    private static final float PANEL_W = 440f;
    private static final float PANEL_H = 590f;

    private final GlyphLayout layout = new GlyphLayout();
    private final Rectangle panelRect = new Rectangle();
    private final Rectangle crestRect = new Rectangle();
    private final Rectangle closeBtnRect = new Rectangle();
    private final Rectangle statsModeTab = new Rectangle();
    private final Rectangle aurasModeTab = new Rectangle();
    private final List<Rectangle> skillTabRects = new ArrayList<>();
    private final List<SkillType> displayedSkills = new ArrayList<>();
    private final List<Rectangle> auraCardRects = new ArrayList<>();
    private final List<AuraDefinition> displayedAuras = new ArrayList<>();

    private boolean aurasTabActive = false;
    private SkillType selectedSkill = SkillType.HEAVY_STRIKE;
    private boolean closeRequested = false;

    public boolean consumeCloseRequested() {
        if (closeRequested) {
            closeRequested = false;
            return true;
        }
        return false;
    }

    private void computeLayout(Player player) {
        float sh = Gdx.graphics.getHeight();
        float px = 20f;
        float py = Math.max(212f, (sh - PANEL_H) * 0.5f + 54f);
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

        float modeY = py + PANEL_H - 96f;
        float halfTabW = (PANEL_W - 38f) * 0.5f;
        statsModeTab.set(px + 16f, modeY, halfTabW, 24f);
        aurasModeTab.set(px + 22f + halfTabW, modeY, halfTabW, 24f);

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
        float tabY = py + PANEL_H - 140f;
        for (int i = 0; i < n; i++) {
            skillTabRects.add(new Rectangle(px + 16f + i * (tabW + gap), tabY, tabW, 38f));
        }

        displayedAuras.clear();
        displayedAuras.addAll(SkillAndAuraRegistry.getDefault().getAllAuras());
        auraCardRects.clear();
        float auraStartTop = py + PANEL_H - 144f;
        float cardH = 48f;
        float cardGap = 6f;
        for (int i = 0; i < displayedAuras.size(); i++) {
            float cy = auraStartTop - (i + 1) * cardH - i * cardGap;
            auraCardRects.add(new Rectangle(px + 16f, cy, PANEL_W - 32f, cardH));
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

        if (statsModeTab.contains(sx, sy)) {
            aurasTabActive = false;
            assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
            return true;
        }
        if (aurasModeTab.contains(sx, sy)) {
            aurasTabActive = true;
            assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
            return true;
        }

        if (aurasTabActive) {
            if (player != null) {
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

        // Sculpted Gothic Cathedral Crest crowning the top of Character Sheet
        batch.setColor(Color.WHITE);
        batch.draw(assets.getHudInvCrestTex(), crestRect.x, crestRect.y, crestRect.width, crestRect.height);
        if (closeBtnRect.contains(mouseX, mouseY)) {
            batch.setColor(1f, 0.85f, 0.48f, 0.30f);
            batch.draw(assets.getWhitePixel(), closeBtnRect.x + 2f, closeBtnRect.y + 2f, closeBtnRect.width - 4f, closeBtnRect.height - 4f);
            batch.setColor(Color.WHITE);
        }

        BitmapFont heading = assets.getHeadingFont();
        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        String titleText = "CHARACTER  SHEET";
        heading.setColor(0.96f, 0.88f, 0.66f, 1f);
        layout.setText(heading, titleText);
        heading.draw(batch, titleText,
                crestRect.x + (crestRect.width - layout.width) * 0.5f,
                crestRect.y + crestRect.height * 0.36f);

        // Subtitle: Class, Level, Attributes & Combat Stance (Dual Wield / Shield / 2H)
        String stance = player.isDualWielding() ? "  [DUAL WIELD]"
                : (player.isHoldingShield() ? "  [SHIELD]" : (player.getEquipment().isTwoHanded() ? "  [2H]" : ""));
        small.setColor(0.86f, 0.82f, 0.72f, 1f);
        String clsTitle = player.getCharacterClass() != null ? player.getCharacterClass().getDisplayName() : "Pedreiro";
        small.draw(batch, String.format("Lv %d %s%s   |   STR %d  DEX %d  INT %d",
                player.getLevel(), clsTitle, stance, player.getStrength(), player.getDexterity(), player.getIntelligence()),
                panelRect.x + 18f, panelRect.y + panelRect.height - 54f);

        // Mode Switcher Tabs: [STATS] vs [AURAS (Flat Mana)]
        drawModeTab(batch, assets, small, statsModeTab, "OFFENCE & DEFENCE", !aurasTabActive, statsModeTab.contains(mouseX, mouseY));
        String auraTabLbl = "AURAS (" + player.getActiveAuraIds().size() + " Active)";
        drawModeTab(batch, assets, small, aurasModeTab, auraTabLbl, aurasTabActive, aurasModeTab.contains(mouseX, mouseY));

        if (aurasTabActive) {
            renderAurasTab(batch, assets, ui, small, player, mouseX, mouseY);
            batch.setColor(Color.WHITE);
            return;
        }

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

            float iconSz = r.width >= 76f ? 26f : 30f;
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
                small.draw(batch, shortName, r.x + 35f, r.y + 24f);
            }
        }

        SkillSheetStats stats = combatService.computeSkillStats(player, selectedSkill);

        // 2. OFFENCE SECTION (Selected Skill)
        float offTop = panelRect.y + panelRect.height - 148f;
        float offH = 236f;
        float offY = offTop - offH;
        drawBox(batch, assets, panelRect.x + 16f, offY, PANEL_W - 32f, offH,
                new Color(0.05f, 0.048f, 0.058f, 0.96f), new Color(0.48f, 0.38f, 0.24f, 0.92f), 1.4f);

        float lx = panelRect.x + 28f;
        float rx = panelRect.x + PANEL_W - 28f;
        float cy = offTop - 13f;

        ui.setColor(0.96f, 0.80f, 0.42f, 1f);
        ui.draw(batch, "OFFENCE — " + selectedSkill.getDisplayName().toUpperCase(), lx, cy);
        if (!stats.available()) {
            small.setColor(0.95f, 0.34f, 0.28f, 1f);
            drawRightText(batch, small, "NOT SOCKETED", rx, cy);
        } else {
            ui.setColor(1f, 0.90f, 0.46f, 1f);
            drawRightText(batch, ui, String.format("DPS: %.1f", stats.estimatedDps()), rx, cy);
        }

        cy -= 25f;
        drawStatRow(batch, small, lx, rx, cy, "Combined Damage",
                String.format("%.0f - %.0f", stats.totalMin(), stats.totalMax()), Color.WHITE);
        cy -= 19f;
        drawStatRow(batch, small, lx, rx, cy, "Physical Damage",
                String.format("%.0f - %.0f  (+%.0f%% inc)", stats.physMin(), stats.physMax(), player.getIncreasedPhysicalDamage() * 100f),
                new Color(0.90f, 0.86f, 0.78f, 1f));
        cy -= 19f;
        drawStatRow(batch, small, lx, rx, cy, "Fire Damage",
                stats.fireMax() > 0.1f ? String.format("%.0f - %.0f", stats.fireMin(), stats.fireMax()) : "0",
                stats.fireMax() > 0.1f ? new Color(1.0f, 0.50f, 0.20f, 1f) : new Color(0.45f, 0.44f, 0.44f, 1f));
        cy -= 19f;
        drawStatRow(batch, small, lx, rx, cy, "Cold / Lightning Damage",
                String.format("%.0f-%.0f  /  %.0f-%.0f", stats.coldMin(), stats.coldMax(), stats.lightningMin(), stats.lightningMax()),
                (stats.coldMax() + stats.lightningMax() > 0.1f) ? new Color(0.56f, 0.84f, 1.0f, 1f) : new Color(0.45f, 0.44f, 0.44f, 1f));
        cy -= 19f;
        drawStatRow(batch, small, lx, rx, cy, "Attacks per Second",
                String.format("%.2f /s", stats.attacksPerSecond()), new Color(0.76f, 0.94f, 0.76f, 1f));
        cy -= 19f;
        String critText = player.getPassives().resoluteTechnique()
                ? "0% (Resolute Technique)"
                : String.format("%.1f%%   (x%.0f%% Multi)", stats.critChance() * 100f, stats.critMultiplier() * 100f);
        drawStatRow(batch, small, lx, rx, cy, "Critical Strike", critText, new Color(1.0f, 0.88f, 0.36f, 1f));
        cy -= 19f;
        drawStatRow(batch, small, lx, rx, cy, "Area of Effect / Leech",
                String.format("%.0f%% AoE   |   %.1f%% Leech", stats.aoeRadiusPercent(), stats.lifeLeechPercent()),
                new Color(0.54f, 0.86f, 0.98f, 1f));
        cy -= 19f;
        String costLabel = player.getPassives().bloodMagic() ? "Life Cost (Blood Magic)" : "Mana Cost";
        drawStatRow(batch, small, lx, rx, cy, costLabel,
                String.format("%.0f", stats.manaCost()),
                player.getPassives().bloodMagic() ? new Color(0.96f, 0.36f, 0.30f, 1f) : new Color(0.46f, 0.72f, 1.0f, 1f));

        // Linked Support Gems strip inside Offence box!
        cy -= 22f;
        small.setColor(0.84f, 0.76f, 0.54f, 1f);
        small.draw(batch, "Linked Supports:", lx, cy);
        if (stats.linkedSupports().isEmpty()) {
            small.setColor(0.52f, 0.50f, 0.48f, 1f);
            small.draw(batch, "None (configure in [K] Skill Codex!)", lx + 114f, cy);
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
        float defTop = offY - 10f;
        float defY = panelRect.y + 14f;
        float defH = defTop - defY;
        drawBox(batch, assets, panelRect.x + 16f, defY, PANEL_W - 32f, defH,
                new Color(0.05f, 0.048f, 0.058f, 0.96f), new Color(0.42f, 0.36f, 0.25f, 0.92f), 1.4f);

        cy = defTop - 13f;
        ui.setColor(0.96f, 0.80f, 0.42f, 1f);
        ui.draw(batch, "DEFENCE  &  CHARACTER", lx, cy);

        cy -= 24f;
        drawStatRow(batch, small, lx, rx, cy, "Life / Energy Shield",
                String.format("%.0f (+%.1f/s)  |  ES %.0f", player.getMaxLife(), player.getLifeRegenPerSec(), player.getMaxEnergyShield()),
                new Color(0.98f, 0.52f, 0.48f, 1f));
        cy -= 19f;
        drawStatRow(batch, small, lx, rx, cy, "Mana (Reserved / Regen)",
                player.getPassives().bloodMagic()
                        ? "0 (Blood Magic)"
                        : String.format("%.0f / %.0f  (Res %.0f, +%.1f/s)",
                        player.getAvailableMaxMana(), player.getMaxMana(), player.getReservedMana(), player.getManaRegenPerSec()),
                new Color(0.46f, 0.72f, 1.0f, 1f));
        cy -= 19f;
        drawStatRow(batch, small, lx, rx, cy, "Armour / Evasion / Block",
                String.format("%.0f (%.0f%%)  |  Ev %.0f  |  Blk %.0f%%",
                        player.getTotalArmor(), player.getEstimatedPhysDamageReduction() * 100f,
                        player.getTotalEvasion(), player.getBlockChance()),
                new Color(0.88f, 0.86f, 0.80f, 1f));
        cy -= 19f;
        drawStatRow(batch, small, lx, rx, cy, "Resistances (F / C / L / Ch)",
                String.format("%.0f%% / %.0f%% / %.0f%% / %.0f%%",
                        player.getFireResistance(), player.getColdResistance(),
                        player.getLightningResistance(), player.getChaosResistance()),
                new Color(0.96f, 0.74f, 0.42f, 1f));
        cy -= 19f;
        drawStatRow(batch, small, lx, rx, cy, "Move Speed / Aura Effect",
                String.format("%.0f (+%.0f%%)  |  Aura x%.2f",
                        player.getTotalMoveSpeed(), player.getMoveSpeedBonusPercent() * 100f, player.getAuraEffectMultiplier()),
                new Color(0.76f, 0.94f, 0.76f, 1f));
        cy -= 19f;

        List<String> keystones = new ArrayList<>();
        if (player.getPassives().resoluteTechnique()) keystones.add("Resolute Technique");
        if (player.getPassives().bloodMagic()) keystones.add("Blood Magic");
        if (player.getPassives().vaalPact()) keystones.add("Vaal Pact");
        drawStatRow(batch, small, lx, rx, cy, "Active Keystones",
                keystones.isEmpty() ? "None ([P] Passive Tree)" : String.join(", ", keystones),
                keystones.isEmpty() ? new Color(0.54f, 0.52f, 0.50f, 1f) : new Color(0.36f, 0.96f, 0.82f, 1f));

        batch.setColor(Color.WHITE);
    }

    private void drawModeTab(SpriteBatch batch, GameAssets assets, BitmapFont small, Rectangle r,
                             String label, boolean active, boolean hovered) {
        Color bg = active ? new Color(0.24f, 0.17f, 0.08f, 0.98f)
                : (hovered ? new Color(0.14f, 0.12f, 0.12f, 0.96f) : new Color(0.06f, 0.055f, 0.065f, 0.95f));
        Color border = active ? new Color(0.96f, 0.80f, 0.38f, 1f) : new Color(0.46f, 0.38f, 0.24f, 0.90f);
        drawBox(batch, assets, r.x, r.y, r.width, r.height, bg, border, active ? 1.8f : 1.2f);
        small.setColor(active ? new Color(1f, 0.92f, 0.62f, 1f) : new Color(0.80f, 0.76f, 0.68f, 1f));
        layout.setText(small, label);
        small.draw(batch, label, r.x + (r.width - layout.width) * 0.5f, r.y + (r.height + layout.height) * 0.5f);
    }

    private void renderAurasTab(SpriteBatch batch, GameAssets assets, BitmapFont ui, BitmapFont small,
                                Player player, float mouseX, float mouseY) {
        // Mana Reservation Summary Header (strictly flat mana reservation!)
        float sumY = panelRect.y + panelRect.height - 136f;
        drawBox(batch, assets, panelRect.x + 16f, sumY, PANEL_W - 32f, 34f,
                new Color(0.05f, 0.06f, 0.10f, 0.96f), new Color(0.38f, 0.56f, 0.88f, 0.92f), 1.3f);
        small.setColor(0.70f, 0.88f, 1f, 1f);
        small.draw(batch, String.format("Unreserved Mana: %.0f / %.0f   |   Reserved: %.0f   |   Aura Eff: x%.2f",
                player.getAvailableMaxMana(), player.getMaxMana(), player.getReservedMana(), player.getAuraEffectMultiplier()),
                panelRect.x + 24f, sumY + 22f);

        for (int i = 0; i < displayedAuras.size() && i < auraCardRects.size(); i++) {
            AuraDefinition aura = displayedAuras.get(i);
            Rectangle r = auraCardRects.get(i);
            boolean active = player.isAuraActive(aura.getId());
            boolean canAfford = active || player.getAvailableMaxMana() >= aura.getFlatManaReservation();
            boolean hov = r.contains(mouseX, mouseY);

            Color bg = active ? new Color(0.10f, 0.22f, 0.20f, 0.97f)
                    : (hov ? new Color(0.12f, 0.11f, 0.14f, 0.96f) : new Color(0.055f, 0.052f, 0.065f, 0.95f));
            Color border = active ? new Color(0.36f, 0.96f, 0.78f, 1f)
                    : (canAfford ? new Color(0.46f, 0.39f, 0.26f, 0.90f) : new Color(0.32f, 0.22f, 0.22f, 0.78f));
            drawBox(batch, assets, r.x, r.y, r.width, r.height, bg, border, active ? 1.8f : 1.2f);

            ui.setColor(active ? new Color(0.42f, 1f, 0.84f, 1f)
                    : (canAfford ? new Color(0.94f, 0.86f, 0.66f, 1f) : new Color(0.56f, 0.50f, 0.48f, 1f)));
            ui.draw(batch, aura.getName(), r.x + 12f, r.y + r.height - 8f);

            String statusTag = active ? "ACTIVE  (Click to Disable)"
                    : (canAfford ? String.format("Reserve %.0f Mana", aura.getFlatManaReservation())
                    : String.format("Need %.0f Mana", aura.getFlatManaReservation()));
            small.setColor(active ? new Color(0.36f, 0.98f, 0.76f, 1f)
                    : (canAfford ? new Color(0.52f, 0.78f, 1f, 1f) : new Color(0.92f, 0.38f, 0.34f, 1f)));
            drawRightText(batch, small, statusTag, r.x + r.width - 10f, r.y + r.height - 9f);

            small.setColor(0.78f, 0.76f, 0.70f, 0.95f);
            String desc = aura.getDescription() != null ? aura.getDescription() : ("Flat Reserve: " + Math.round(aura.getFlatManaReservation()) + " Mana");
            small.draw(batch, desc, r.x + 12f, r.y + 16f);
        }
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
