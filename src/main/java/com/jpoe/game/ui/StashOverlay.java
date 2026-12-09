package com.jpoe.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Rectangle;
import com.jpoe.domain.InventoryGrid;
import com.jpoe.domain.Item;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.game.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Personal 12x8 Persistent Stash Overlay opened from the 3D Stash Chest in Vila do Ednaldo (Act 1 Town).
 * Opens cleanly on the left side so players can keep [I] Inventory open side-by-side!
 * - Left/Right-Click item in Stash -> withdraws to Inventory!
 * - Quick-Deposit strip at bottom (or Right-Click in Inventory while Stash is open) -> stores safely in Stash!
 */
public class StashOverlay {

    private static final int COLS = 12;
    private static final int ROWS = 8;
    private static final float CELL = 36f;
    private static final float PANEL_W = COLS * CELL + 36f;
    private static final float PANEL_H = ROWS * CELL + 190f;

    private final GlyphLayout layout = new GlyphLayout();
    private final Rectangle panelRect = new Rectangle();
    private final Rectangle closeBtnRect = new Rectangle();
    private final Rectangle gridRect = new Rectangle();
    private final List<Rectangle> depositChipRects = new ArrayList<>();
    private final List<Item> depositCandidates = new ArrayList<>();

    private String statusText = "Clique em um item no Bau para retirar, ou abaixo para guardar!";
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
        float px = 22f;
        float py = Math.max(150f, (sh - PANEL_H) * 0.5f + 26f);
        panelRect.set(px, py, PANEL_W, PANEL_H);
        closeBtnRect.set(px + PANEL_W - 32f, py + PANEL_H - 32f, 24f, 24f);
        gridRect.set(px + 18f, py + PANEL_H - 64f - ROWS * CELL, COLS * CELL, ROWS * CELL);

        depositChipRects.clear();
        depositCandidates.clear();
        if (player != null) {
            for (InventoryGrid.PlacedItem pi : player.getInventoryGrid().getItems()) {
                depositCandidates.add(pi.item());
            }
        }
        float chipW = (PANEL_W - 44f) / 3f;
        float chipH = 26f;
        float baseY = py + 84f;
        for (int i = 0; i < depositCandidates.size() && i < 9; i++) {
            int col = i % 3;
            int row = i / 3;
            depositChipRects.add(new Rectangle(px + 18f + col * (chipW + 4f), baseY - row * (chipH + 4f), chipW, chipH));
        }
    }

    public boolean isPointInside(float sx, float sy) {
        return panelRect.contains(sx, sy);
    }

    public boolean handleClick(float sx, float sy, Player player, GameAssets assets) {
        computeLayout(player);
        if (closeBtnRect.contains(sx, sy)) {
            closeRequested = true;
            assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
            return true;
        }
        if (!panelRect.contains(sx, sy)) return false;

        // Click inside 12x8 Stash grid -> withdraw to Inventory!
        if (gridRect.contains(sx, sy)) {
            int col = (int) ((sx - gridRect.x) / CELL);
            int row = (ROWS - 1) - (int) ((sy - gridRect.y) / CELL);
            InventoryGrid.PlacedItem hit = player.getStashGrid().getAt(col, row);
            if (hit != null) {
                Item item = hit.item();
                if (player.getInventoryGrid().autoAdd(item)) {
                    player.getStashGrid().remove(item);
                    statusText = "Retirou " + item.getName() + " para o inventario!";
                    assets.getSounds().play(assets.getSounds().getLootPickup(), 0.6f);
                } else {
                    statusText = "Inventario cheio! Libere espaco primeiro.";
                }
            }
            return true;
        }

        // Quick-Deposit chips from Inventory -> Stash
        for (int i = 0; i < depositChipRects.size() && i < depositCandidates.size(); i++) {
            if (depositChipRects.get(i).contains(sx, sy)) {
                Item item = depositCandidates.get(i);
                if (player.getStashGrid().autoAdd(item)) {
                    player.getInventoryGrid().remove(item);
                    statusText = "Guardou " + item.getName() + " no Bau (salvo no disco)!";
                    assets.getSounds().play(assets.getSounds().getGemSocket(), 0.6f);
                } else {
                    statusText = "Bau cheio!";
                }
                return true;
            }
        }
        return true;
    }

    public void render(SpriteBatch batch, GameAssets assets, Player player, float mx, float my) {
        computeLayout(player);

        drawBox(batch, assets, panelRect.x, panelRect.y, panelRect.width, panelRect.height,
                new Color(0.052f, 0.045f, 0.044f, 0.97f), new Color(0.76f, 0.60f, 0.32f, 0.96f), 2.2f);

        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        ui.setColor(0.98f, 0.86f, 0.48f, 1f);
        ui.draw(batch, "BAU PESSOAL (STASH — 12x8)", panelRect.x + 18f, panelRect.y + PANEL_H - 16f);

        boolean hovClose = closeBtnRect.contains(mx, my);
        drawBox(batch, assets, closeBtnRect.x, closeBtnRect.y, closeBtnRect.width, closeBtnRect.height,
                hovClose ? new Color(0.45f, 0.12f, 0.12f, 0.96f) : new Color(0.14f, 0.08f, 0.08f, 0.95f),
                new Color(0.86f, 0.52f, 0.38f, 1f), 1.3f);
        small.setColor(Color.WHITE);
        small.draw(batch, "X", closeBtnRect.x + 8f, closeBtnRect.y + 18f);

        // 12x8 Stash Grid cells
        drawBox(batch, assets, gridRect.x, gridRect.y, gridRect.width, gridRect.height,
                new Color(0.035f, 0.032f, 0.036f, 0.98f), new Color(0.48f, 0.39f, 0.24f, 0.90f), 1.5f);
        for (int c = 0; c < COLS; c++) {
            for (int r = 0; r < ROWS; r++) {
                float cx = gridRect.x + c * CELL;
                float cy = gridRect.y + (ROWS - 1 - r) * CELL;
                drawBox(batch, assets, cx, cy, CELL, CELL,
                        new Color(0.055f, 0.052f, 0.060f, 0.85f), new Color(0.22f, 0.19f, 0.16f, 0.72f), 1f);
            }
        }

        // Placed items inside Stash
        Item hovered = null;
        for (InventoryGrid.PlacedItem pi : player.getStashGrid().getItems()) {
            Item it = pi.item();
            float ix = gridRect.x + pi.col() * CELL;
            float iw = it.getGridWidth() * CELL;
            float ih = it.getGridHeight() * CELL;
            float iy = gridRect.y + (ROWS - pi.row() - it.getGridHeight()) * CELL;
            boolean hov = mx >= ix && mx <= ix + iw && my >= iy && my <= iy + ih;
            if (hov) hovered = it;

            drawBox(batch, assets, ix + 1f, iy + 1f, iw - 2f, ih - 2f,
                    hov ? new Color(0.20f, 0.16f, 0.10f, 0.95f) : new Color(0.10f, 0.09f, 0.11f, 0.92f),
                    it.getRarity().getTextColor(), hov ? 1.8f : 1.2f);
            Texture tex = assets.getItemIcon(it.getIconKey());
            if (tex != null) {
                batch.setColor(Color.WHITE);
                batch.draw(tex, ix + 3f, iy + 3f, iw - 6f, ih - 6f);
            }
            if (it.getStackCount() > 1) {
                small.setColor(Color.WHITE);
                small.draw(batch, String.valueOf(it.getStackCount()), ix + 4f, iy + ih - 4f);
            }
        }

        // Quick-Deposit Inventory bar
        small.setColor(0.56f, 0.88f, 0.98f, 1f);
        small.draw(batch, "GUARDAR DO INVENTARIO (CLIQUE P/ DEPOSITAR NO BAU):", panelRect.x + 18f, panelRect.y + 124f);
        for (int i = 0; i < depositChipRects.size() && i < depositCandidates.size(); i++) {
            Rectangle r = depositChipRects.get(i);
            Item it = depositCandidates.get(i);
            boolean hov = r.contains(mx, my);
            drawBox(batch, assets, r.x, r.y, r.width, r.height,
                    hov ? new Color(0.20f, 0.15f, 0.08f, 0.96f) : new Color(0.08f, 0.075f, 0.088f, 0.94f),
                    it.getRarity().getTextColor(), 1.2f);
            small.setColor(it.getRarity().getTextColor());
            String nm = it.getName();
            if (nm.length() > 16) nm = nm.substring(0, 16);
            small.draw(batch, nm, r.x + 6f, r.y + 18f);
        }

        small.setColor(0.84f, 0.80f, 0.62f, 1f);
        small.draw(batch, statusText, panelRect.x + 18f, panelRect.y + 16f);

        if (hovered != null) {
            float tw = 290f;
            float th = 46f;
            float tx = Math.min(Gdx.graphics.getWidth() - tw - 12f, mx + 14f);
            float ty = Math.max(12f, my - th - 8f);
            drawBox(batch, assets, tx, ty, tw, th,
                    new Color(0.04f, 0.04f, 0.055f, 0.98f), hovered.getRarity().getTextColor(), 1.5f);
            small.setColor(hovered.getRarity().getTextColor());
            small.draw(batch, hovered.getName(), tx + 10f, ty + th - 10f);
            small.setColor(0.80f, 0.80f, 0.76f, 1f);
            small.draw(batch, "Clique para retirar ao Inventario", tx + 10f, ty + 14f);
        }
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
