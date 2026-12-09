package com.jpoe.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.jpoe.domain.AreaDefinition;
import com.jpoe.game.assets.GameAssets;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Interactive Dark-Fantasy Area Waypoint & World Map Selector ([M] or Iron Gate):
 * Displays all data-driven Areas from data/areas.yml with Monster Level, dropped ilvl affix tier hints,
 * Boss name, and Unlock/Travel actions!
 */
public class AreaWaypointOverlay {

    private static final float PANEL_W = 580f;
    private static final float PANEL_H = 500f;

    private final GlyphLayout layout = new GlyphLayout();
    private final Rectangle panelRect = new Rectangle();
    private final Rectangle closeBtnRect = new Rectangle();
    private final List<Rectangle> areaRowRects = new ArrayList<>();
    private final List<AreaDefinition> displayedAreas = new ArrayList<>();

    private boolean closeRequested = false;

    public boolean consumeCloseRequested() {
        if (closeRequested) {
            closeRequested = false;
            return true;
        }
        return false;
    }

    private void computeLayout(Collection<AreaDefinition> areas) {
        float sw = Gdx.graphics.getWidth();
        float sh = Gdx.graphics.getHeight();
        float px = (sw - PANEL_W) * 0.5f;
        float py = (sh - PANEL_H) * 0.5f + 24f;
        panelRect.set(px, py, PANEL_W, PANEL_H);
        closeBtnRect.set(px + PANEL_W - 34f, py + PANEL_H - 34f, 26f, 26f);

        displayedAreas.clear();
        if (areas != null) displayedAreas.addAll(areas);

        areaRowRects.clear();
        float rowTop = py + PANEL_H - 86f;
        float rowH = 68f;
        float gap = 10f;
        for (int i = 0; i < displayedAreas.size(); i++) {
            float ry = rowTop - (i + 1) * rowH - i * gap;
            areaRowRects.add(new Rectangle(px + 20f, ry, PANEL_W - 40f, rowH));
        }
    }

    public boolean isPointInside(float sx, float sy) {
        return panelRect.contains(sx, sy);
    }

    public boolean handleLeftClick(float sx, float sy, Collection<AreaDefinition> areas, Set<String> unlockedAreas,
                                   String currentAreaId, GameAssets assets, Consumer<AreaDefinition> onTravel) {
        computeLayout(areas);
        if (closeBtnRect.contains(sx, sy) || !panelRect.contains(sx, sy)) {
            closeRequested = true;
            return panelRect.contains(sx, sy);
        }
        for (int i = 0; i < areaRowRects.size() && i < displayedAreas.size(); i++) {
            if (areaRowRects.get(i).contains(sx, sy)) {
                AreaDefinition target = displayedAreas.get(i);
                boolean unlocked = unlockedAreas == null || unlockedAreas.contains(target.getId()) || i == 0;
                if (unlocked && onTravel != null) {
                    assets.getSounds().play(assets.getSounds().getGateOpen(), 0.65f);
                    onTravel.accept(target);
                    closeRequested = true;
                } else {
                    assets.getSounds().play(assets.getSounds().getLootPickup(), 0.35f);
                }
                return true;
            }
        }
        return true;
    }

    public void render(SpriteBatch batch, GameAssets assets, Collection<AreaDefinition> areas,
                       Set<String> unlockedAreas, String currentAreaId, float mx, float my) {
        computeLayout(areas);

        batch.setColor(0.95f, 0.94f, 0.92f, 0.97f);
        batch.draw(assets.getHudStoneBgTex(), panelRect.x, panelRect.y, panelRect.width, panelRect.height);
        drawBox(batch, assets, panelRect.x, panelRect.y, panelRect.width, panelRect.height,
                new Color(0.05f, 0.048f, 0.058f, 0.95f), new Color(0.76f, 0.62f, 0.34f, 0.98f), 2f);

        BitmapFont heading = assets.getHeadingFont();
        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        heading.setColor(0.96f, 0.84f, 0.48f, 1f);
        String title = "WORLD  WAYPOINT  —  AREA  PROGRESSION";
        layout.setText(heading, title);
        heading.draw(batch, title, panelRect.x + (PANEL_W - layout.width) * 0.5f, panelRect.y + PANEL_H - 18f);

        small.setColor(0.74f, 0.72f, 0.66f, 1f);
        String sub = "Slay each area's Boss to unlock higher Monster Levels & ilvl 45+/60+ Affix Capacities!";
        layout.setText(small, sub);
        small.draw(batch, sub, panelRect.x + (PANEL_W - layout.width) * 0.5f, panelRect.y + PANEL_H - 52f);

        // Close [X] button
        boolean hovClose = closeBtnRect.contains(mx, my);
        drawBox(batch, assets, closeBtnRect.x, closeBtnRect.y, closeBtnRect.width, closeBtnRect.height,
                hovClose ? new Color(0.45f, 0.14f, 0.12f, 1f) : new Color(0.16f, 0.08f, 0.08f, 0.95f),
                new Color(0.84f, 0.66f, 0.36f, 1f), 1.4f);
        small.setColor(Color.WHITE);
        small.draw(batch, "X", closeBtnRect.x + 9f, closeBtnRect.y + 19f);

        for (int i = 0; i < displayedAreas.size() && i < areaRowRects.size(); i++) {
            AreaDefinition area = displayedAreas.get(i);
            Rectangle r = areaRowRects.get(i);
            boolean current = area.getId().equals(currentAreaId);
            boolean unlocked = unlockedAreas == null || unlockedAreas.contains(area.getId()) || i == 0;
            boolean hov = r.contains(mx, my);

            Color bg = current ? new Color(0.16f, 0.22f, 0.14f, 0.97f)
                    : (unlocked && hov ? new Color(0.22f, 0.16f, 0.09f, 0.97f)
                    : (unlocked ? new Color(0.08f, 0.075f, 0.088f, 0.95f) : new Color(0.05f, 0.048f, 0.054f, 0.80f)));
            Color border = current ? new Color(0.42f, 0.96f, 0.68f, 1f)
                    : (unlocked ? new Color(0.68f, 0.56f, 0.32f, 0.96f) : new Color(0.30f, 0.26f, 0.24f, 0.70f));
            drawBox(batch, assets, r.x, r.y, r.width, r.height, bg, border, current || hov ? 2f : 1.3f);

            ui.setColor(unlocked ? (current ? new Color(0.48f, 1f, 0.74f, 1f) : new Color(0.98f, 0.88f, 0.62f, 1f))
                    : new Color(0.50f, 0.48f, 0.46f, 0.85f));
            ui.draw(batch, "Act " + area.getAct() + " — " + area.getName(), r.x + 14f, r.y + r.height - 10f);

            String capHint = area.getMonsterLevel() >= 60 ? "ilvl 60+ (4P/4S)"
                    : (area.getMonsterLevel() >= 45 ? "ilvl 45+ (3P/3S)" : "ilvl 1-44 (2P/2S)");
            String rightTag;
            if (current) {
                rightTag = area.isSafeZone() ? "CIDADE ATUAL" : "ÁREA ATUAL (Clique p/ Resetar)";
            } else if (unlocked) {
                rightTag = area.isSafeZone() ? "VIAJAR  [ZONA SEGURA]" : "VIAJAR  [Monstros Lv " + area.getMonsterLevel() + "]";
            } else {
                rightTag = "BLOQUEADA  (Derrote o Boss Anterior)";
            }
            small.setColor(current ? new Color(0.42f, 0.98f, 0.74f, 1f)
                    : (unlocked ? (area.isSafeZone() ? new Color(0.44f, 0.88f, 1f, 1f) : new Color(0.96f, 0.82f, 0.44f, 1f))
                    : new Color(0.84f, 0.36f, 0.34f, 0.9f)));
            layout.setText(small, rightTag);
            small.draw(batch, rightTag, r.x + r.width - layout.width - 12f, r.y + r.height - 12f);

            small.setColor(unlocked ? new Color(0.78f, 0.76f, 0.72f, 0.95f) : new Color(0.46f, 0.44f, 0.42f, 0.80f));
            String infoLine = area.isSafeZone()
                    ? "Zona Segura  |  NPCs: José (Ferreiro), Amanda (Mística), Cleide (Habilidades)  |  Baú Pessoal (Stash)"
                    : String.format("Monstros Lv %d  |  Boss: %s  |  Loot: %s (x%.2f Qty)",
                            area.getMonsterLevel(), area.getBossName(), capHint, area.getLootQuantityMultiplier());
            small.draw(batch, infoLine, r.x + 14f, r.y + 20f);
        }

        small.setColor(0.68f, 0.66f, 0.60f, 0.9f);
        small.draw(batch, "Press [M] or [ESC] to close Waypoint  |  Character gear, level & passives carry over!",
                panelRect.x + 20f, panelRect.y + 18f);
        batch.setColor(Color.WHITE);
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
