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
import com.jpoe.domain.ItemRarity;
import com.jpoe.domain.ItemType;
import com.jpoe.domain.SkillType;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.game.entity.Player;
import com.jpoe.service.LootService;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Authentic Diablo / Path of Exile Matrix Inventory & Paper-Doll Equipment UI [I]:
 * - 10x5 Matrix Grid where items occupy real [gridW x gridH] blocks (1x1, 1x3, 2x3)
 * - Left-Click to pick up onto cursor, drag/place with live green/amber/red footprint preview,
 *   1-item swap, or click outside panel to drop back onto the beach floor!
 * - Right-Click gear to quick-equip, or Right-Click Currency Orbs (Transmutation, Alchemy,
 *   Augmentation, Chaos Orb) to craft/reroll gear live!
 */
public class InventoryOverlay {

    private static final float CELL_SIZE = 44f;
    private static final float PANEL_W = 492f;
    private static final float PANEL_H = 608f;

    private final GlyphLayout layout = new GlyphLayout();
    private final Rectangle panelRect = new Rectangle();
    private final Rectangle gridRect = new Rectangle();
    private final Rectangle weaponSlotRect = new Rectangle();
    private final Rectangle armorSlotRect = new Rectangle();
    private final Rectangle ringSlotRect = new Rectangle();

    private Item heldItem;
    private Item activeCraftingOrb;
    private String statusBanner = "";
    private float statusBannerTimer = 0f;

    public boolean isHoldingItem() {
        return heldItem != null || activeCraftingOrb != null;
    }

    public void cancelTransientState(Player player, Consumer<Item> onDropToGround) {
        activeCraftingOrb = null;
        if (heldItem != null) {
            if (!player.getInventoryGrid().autoAdd(heldItem) && onDropToGround != null) {
                onDropToGround.accept(heldItem);
            }
            heldItem = null;
        }
    }

    private void computeLayout() {
        float sw = Gdx.graphics.getWidth();
        float sh = Gdx.graphics.getHeight();
        float px = sw - PANEL_W - 22f;
        float py = Math.max(122f, (sh - PANEL_H) * 0.5f + 34f);
        panelRect.set(px, py, PANEL_W, PANEL_H);

        float gw = InventoryGrid.DEFAULT_COLS * CELL_SIZE;
        float gh = InventoryGrid.DEFAULT_ROWS * CELL_SIZE;
        gridRect.set(px + (PANEL_W - gw) * 0.5f, py + 22f, gw, gh);

        // Paper-doll equipment slots in upper half (proportional to 2x3, 2x3, 1x1!)
        float equipTop = py + PANEL_H - 64f;
        weaponSlotRect.set(px + 42f, equipTop - 134f, 88f, 132f);
        armorSlotRect.set(px + 184f, equipTop - 134f, 96f, 132f);
        ringSlotRect.set(px + 330f, equipTop - 60f, 52f, 52f);
    }

    public boolean handleLeftClick(float sx, float sy, Player player, LootService lootService,
                                   GameAssets assets, Consumer<Item> onDropToGround) {
        computeLayout();

        // Clicking outside the inventory panel while holding an item drops it onto the ground!
        if (!panelRect.contains(sx, sy)) {
            if (activeCraftingOrb != null) {
                activeCraftingOrb = null;
                return true;
            }
            if (heldItem != null) {
                Item dropped = heldItem;
                heldItem = null;
                if (onDropToGround != null) {
                    onDropToGround.accept(dropped);
                }
                assets.getSounds().play(assets.getSounds().getLootDrop(), 0.5f);
                return true;
            }
            return false;
        }

        // If Currency Crafting mode is active -> apply orb to clicked gear!
        if (activeCraftingOrb != null) {
            return handleCraftApplyClick(sx, sy, player, lootService, assets);
        }

        // 1. Check Equipment Slots (Weapon / Armor / Ring)
        if (weaponSlotRect.contains(sx, sy)) {
            return interactEquipSlot(ItemType.WEAPON, player, assets);
        }
        if (armorSlotRect.contains(sx, sy)) {
            return interactEquipSlot(ItemType.ARMOR, player, assets);
        }
        if (ringSlotRect.contains(sx, sy)) {
            return interactEquipSlot(ItemType.RING, player, assets);
        }

        // 2. Check 10x5 Matrix Grid
        if (gridRect.contains(sx, sy)) {
            InventoryGrid grid = player.getInventoryGrid();
            if (heldItem == null) {
                int col = (int) ((sx - gridRect.x) / CELL_SIZE);
                int row = (int) ((gridRect.y + gridRect.height - sy) / CELL_SIZE);
                InventoryGrid.PlacedItem hit = grid.getAt(col, row);
                if (hit != null) {
                    grid.removePlaced(hit);
                    heldItem = hit.item();
                    assets.getSounds().play(assets.getSounds().getLootPickup(), 0.45f);
                }
            } else {
                int[] targetCell = computeDropCell(sx, sy, heldItem);
                Item result = grid.placeOrSwap(heldItem, targetCell[0], targetCell[1]);
                if (result != heldItem) {
                    heldItem = result; // null if placed cleanly, or swapped item now on cursor!
                    assets.getSounds().play(assets.getSounds().getLootPickup(), 0.55f);
                }
            }
            return true;
        }

        return true;
    }

    public boolean handleRightClick(float sx, float sy, Player player, GameAssets assets) {
        computeLayout();
        if (!panelRect.contains(sx, sy)) {
            if (activeCraftingOrb != null) {
                activeCraftingOrb = null;
                return true;
            }
            return false;
        }

        if (activeCraftingOrb != null) {
            activeCraftingOrb = null;
            return true;
        }
        if (heldItem != null) {
            return true;
        }

        if (gridRect.contains(sx, sy)) {
            int col = (int) ((sx - gridRect.x) / CELL_SIZE);
            int row = (int) ((gridRect.y + gridRect.height - sy) / CELL_SIZE);
            InventoryGrid.PlacedItem hit = player.getInventoryGrid().getAt(col, row);
            if (hit != null) {
                Item item = hit.item();
                if (item.isCraftingOrb()) {
                    activeCraftingOrb = item;
                    setStatus("CRAFTING: Left-Click compatible gear to apply " + item.getName(), 4f);
                    assets.getSounds().play(assets.getSounds().getGemSocket(), 0.55f);
                } else if (item.isEquippable()) {
                    if (player.quickEquipFromGrid(item)) {
                        assets.getSounds().play(assets.getSounds().getLootPickup(), 0.6f);
                        setStatus("Equipped " + item.getName(), 2.2f);
                    }
                }
            }
        }
        return true;
    }

    private boolean handleCraftApplyClick(float sx, float sy, Player player, LootService lootService, GameAssets assets) {
        Item target = null;
        InventoryGrid.PlacedItem gridTarget = null;
        boolean equippedTarget = false;

        if (weaponSlotRect.contains(sx, sy)) { target = player.getEquippedWeapon(); equippedTarget = true; }
        else if (armorSlotRect.contains(sx, sy)) { target = player.getEquippedArmor(); equippedTarget = true; }
        else if (ringSlotRect.contains(sx, sy)) { target = player.getEquippedRing(); equippedTarget = true; }
        else if (gridRect.contains(sx, sy)) {
            int col = (int) ((sx - gridRect.x) / CELL_SIZE);
            int row = (int) ((gridRect.y + gridRect.height - sy) / CELL_SIZE);
            gridTarget = player.getInventoryGrid().getAt(col, row);
            if (gridTarget != null) target = gridTarget.item();
        }

        if (target == null) {
            activeCraftingOrb = null;
            return true;
        }

        Optional<Item> craftedOpt = lootService.applyCurrencyOrb(activeCraftingOrb, target);
        if (craftedOpt.isPresent()) {
            Item crafted = craftedOpt.get();
            player.getInventoryGrid().remove(activeCraftingOrb);
            if (equippedTarget) {
                player.replaceEquippedItem(target, crafted);
            } else if (gridTarget != null) {
                int c = gridTarget.col();
                int r = gridTarget.row();
                player.getInventoryGrid().removePlaced(gridTarget);
                player.getInventoryGrid().placeAt(crafted, c, r);
            }
            assets.getSounds().play(assets.getSounds().getLootRare(), 0.72f);
            setStatus("CRAFTED: " + crafted.getName() + "!", 3.2f);
            activeCraftingOrb = null;
        } else {
            setStatus("Cannot apply " + activeCraftingOrb.getName() + " to " + target.getRarity().getDisplayName() + " item!", 2.5f);
        }
        return true;
    }

    private boolean interactEquipSlot(ItemType slotType, Player player, GameAssets assets) {
        Item current = switch (slotType) {
            case WEAPON -> player.getEquippedWeapon();
            case ARMOR -> player.getEquippedArmor();
            case RING -> player.getEquippedRing();
            default -> null;
        };

        if (heldItem == null) {
            if (current != null) {
                heldItem = current;
                setEquipped(player, slotType, null);
                assets.getSounds().play(assets.getSounds().getLootPickup(), 0.45f);
            }
        } else if (heldItem.getType() == slotType) {
            Item prev = current;
            setEquipped(player, slotType, heldItem);
            heldItem = prev;
            assets.getSounds().play(assets.getSounds().getLootPickup(), 0.60f);
        }
        return true;
    }

    private void setEquipped(Player player, ItemType slotType, Item item) {
        switch (slotType) {
            case WEAPON -> player.setEquippedWeapon(item);
            case ARMOR -> player.setEquippedArmor(item);
            case RING -> player.setEquippedRing(item);
            default -> {}
        }
        player.refreshClampedResources();
    }

    private int[] computeDropCell(float sx, float sy, Item item) {
        float wPx = item.getGridWidth() * CELL_SIZE;
        float hPx = item.getGridHeight() * CELL_SIZE;
        float leftX = sx - wPx * 0.5f;
        float topY = sy + hPx * 0.5f;
        int col = Math.round((leftX - gridRect.x) / CELL_SIZE);
        int row = Math.round(((gridRect.y + gridRect.height) - topY) / CELL_SIZE);
        return new int[]{col, row};
    }

    private void setStatus(String msg, float duration) {
        this.statusBanner = msg;
        this.statusBannerTimer = duration;
    }

    public void render(SpriteBatch batch, GameAssets assets, Player player, float mouseX, float mouseY) {
        computeLayout();
        if (statusBannerTimer > 0f) {
            statusBannerTimer = Math.max(0f, statusBannerTimer - Gdx.graphics.getDeltaTime());
        }

        // 1. Dark Basalt Stone Panel + Double Beveled Antique Gold Frame
        batch.setColor(0.95f, 0.94f, 0.92f, 0.97f);
        batch.draw(assets.getHudStoneBgTex(), panelRect.x, panelRect.y, panelRect.width, panelRect.height);
        drawDoubleFrame(batch, assets, panelRect.x, panelRect.y, panelRect.width, panelRect.height,
                new Color(0.68f, 0.56f, 0.34f, 0.98f));

        BitmapFont heading = assets.getHeadingFont();
        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        heading.setColor(0.94f, 0.82f, 0.54f, 1f);
        heading.draw(batch, "INVENTORY  &  GEAR", panelRect.x + 22f, panelRect.y + panelRect.height - 18f);
        small.setColor(0.66f, 0.63f, 0.58f, 1f);
        small.draw(batch, "[I] Close", panelRect.x + panelRect.width - 74f, panelRect.y + panelRect.height - 22f);

        Item hoveredItem = null;

        // 2. Paper-Doll Equipment Slots
        if (renderEquipSlot(batch, assets, weaponSlotRect, "WEAPON", player.getEquippedWeapon(),
                ItemType.WEAPON, mouseX, mouseY, player, true)) {
            hoveredItem = player.getEquippedWeapon();
        }
        if (renderEquipSlot(batch, assets, armorSlotRect, "ARMOUR", player.getEquippedArmor(),
                ItemType.ARMOR, mouseX, mouseY, player, false)) {
            hoveredItem = player.getEquippedArmor();
        }
        if (renderEquipSlot(batch, assets, ringSlotRect, "RING", player.getEquippedRing(),
                ItemType.RING, mouseX, mouseY, player, false)) {
            hoveredItem = player.getEquippedRing();
        }

        // Socketed Active Skill Gems Display (Right side below Ring)
        float gemBoxX = ringSlotRect.x - 16f;
        float gemBoxY = weaponSlotRect.y;
        drawBox(batch, assets, gemBoxX, gemBoxY, 152f, 62f,
                new Color(0.06f, 0.055f, 0.06f, 0.94f), new Color(0.42f, 0.36f, 0.24f, 0.9f), 1.2f);
        small.setColor(0.74f, 0.68f, 0.54f, 1f);
        small.draw(batch, "SOCKETED GEMS", gemBoxX + 10f, gemBoxY + 54f);
        drawGemBadge(batch, assets, gemBoxX + 12f, gemBoxY + 10f, "RMB", player.isSkillUnlocked(SkillType.CLEAVE));
        drawGemBadge(batch, assets, gemBoxX + 82f, gemBoxY + 10f, "Q", player.isSkillUnlocked(SkillType.LEAP_SLAM));

        // 3. Compact Character Stats Strip
        float statY = weaponSlotRect.y - 68f;
        drawBox(batch, assets, gridRect.x, statY, gridRect.width, 54f,
                new Color(0.06f, 0.055f, 0.06f, 0.96f), new Color(0.42f, 0.36f, 0.25f, 0.92f), 1.3f);
        small.setColor(0.90f, 0.86f, 0.76f, 1f);
        small.draw(batch, String.format("Lv %d Marauder   |   Life: %.0f   |   Armour: %.0f   |   Leech: %.0f%%",
                player.getLevel(), player.getMaxLife(), player.getTotalArmor(), player.getLifeLeechPercent() * 100f),
                gridRect.x + 12f, statY + 42f);
        small.setColor(0.76f, 0.80f, 0.88f, 1f);
        small.draw(batch, String.format("Dmg: %.0f-%.0f (+%.0f%%)   |   Crit: %.0f%%   |   APS: %.2f",
                player.getWeaponMinDamage(), player.getWeaponMaxDamage(),
                player.getIncreasedPhysicalDamage() * 100f,
                player.getTotalCritChance() * 100f,
                1f / player.getSkillMaxCooldown(SkillType.HEAVY_STRIKE)),
                gridRect.x + 12f, statY + 20f);

        // Status / Crafting Prompt Line above Grid
        String hint = (activeCraftingOrb != null)
                ? "CRAFT MODE (" + activeCraftingOrb.getName() + "): Left-Click gear  |  Right-Click cancel"
                : (statusBannerTimer > 0f ? statusBanner : "LMB: Drag / Swap / Drop outside   |   RMB: Quick-Equip or Use Orb");
        small.setColor(activeCraftingOrb != null ? new Color(1f, 0.86f, 0.34f, 1f) : new Color(0.74f, 0.70f, 0.62f, 0.95f));
        small.draw(batch, hint, gridRect.x, gridRect.y + gridRect.height + 20f);

        // 4. 10x5 Diablo / Path of Exile Matrix Grid
        drawBox(batch, assets, gridRect.x - 2f, gridRect.y - 2f, gridRect.width + 4f, gridRect.height + 4f,
                new Color(0.04f, 0.04f, 0.045f, 0.98f), new Color(0.56f, 0.46f, 0.28f, 0.96f), 1.8f);

        InventoryGrid grid = player.getInventoryGrid();
        // Individual recessed matrix cells
        for (int c = 0; c < grid.getCols(); c++) {
            for (int r = 0; r < grid.getRows(); r++) {
                float cx = gridRect.x + c * CELL_SIZE;
                float cy = gridRect.y + gridRect.height - (r + 1) * CELL_SIZE;
                drawBox(batch, assets, cx + 1f, cy + 1f, CELL_SIZE - 2f, CELL_SIZE - 2f,
                        new Color(0.075f, 0.072f, 0.078f, 0.94f), new Color(0.18f, 0.17f, 0.16f, 0.85f), 1f);
            }
        }

        // Render placed multi-cell item blocks!
        for (InventoryGrid.PlacedItem pi : grid.getItems()) {
            Item item = pi.item();
            float ix = gridRect.x + pi.col() * CELL_SIZE;
            float iw = item.getGridWidth() * CELL_SIZE;
            float ih = item.getGridHeight() * CELL_SIZE;
            float iy = gridRect.y + gridRect.height - (pi.row() + item.getGridHeight()) * CELL_SIZE;

            boolean hov = heldItem == null
                    && mouseX >= ix && mouseX <= ix + iw && mouseY >= iy && mouseY <= iy + ih;
            if (hov) hoveredItem = item;

            Color tint = rarityCellFill(item.getRarity(), hov);
            Color border = (activeCraftingOrb == item) ? Color.GOLD : (hov ? Color.WHITE : item.getRarity().getTextColor());
            drawBox(batch, assets, ix + 2f, iy + 2f, iw - 4f, ih - 4f, tint, border, hov ? 2.0f : 1.3f);

            drawItemIconFit(batch, assets.getItemIcon(item.getIconKey()), ix + 4f, iy + 4f, iw - 8f, ih - 8f);

            // Overlay red sockets on weapons/armor in grid
            if (item.getRedSockets() > 0 && item.getGridHeight() >= 2) {
                drawSocketDot(batch, assets, ix + iw * 0.5f - 6f, iy + ih * 0.5f + 8f, false);
                if (item.getRedSockets() >= 2) {
                    drawSocketDot(batch, assets, ix + iw * 0.5f - 6f, iy + ih * 0.5f - 14f, false);
                }
            }
        }

        // 5. Live Placement Footprint Preview when holding an item over the 10x5 Grid!
        if (heldItem != null && gridRect.contains(mouseX, mouseY)) {
            int[] cell = computeDropCell(mouseX, mouseY, heldItem);
            int c = cell[0];
            int r = cell[1];
            int w = heldItem.getGridWidth();
            int h = heldItem.getGridHeight();
            boolean inBounds = grid.isInBounds(c, r, w, h);
            List<InventoryGrid.PlacedItem> overlaps = inBounds ? grid.getOverlapping(c, r, w, h) : List.of();

            Color previewCol;
            if (!inBounds || overlaps.size() > 1) {
                previewCol = new Color(0.92f, 0.16f, 0.14f, 0.36f); // Red = blocked
            } else if (overlaps.size() == 1) {
                previewCol = new Color(0.96f, 0.72f, 0.16f, 0.36f); // Amber = 1-item PoE swap
            } else {
                previewCol = new Color(0.18f, 0.88f, 0.42f, 0.34f); // Emerald = clean fit
            }

            for (int dc = 0; dc < w; dc++) {
                for (int dr = 0; dr < h; dr++) {
                    int cc = c + dc;
                    int rr = r + dr;
                    if (cc >= 0 && cc < grid.getCols() && rr >= 0 && rr < grid.getRows()) {
                        float cx = gridRect.x + cc * CELL_SIZE;
                        float cy = gridRect.y + gridRect.height - (rr + 1) * CELL_SIZE;
                        batch.setColor(previewCol);
                        batch.draw(assets.getWhitePixel(), cx + 2f, cy + 2f, CELL_SIZE - 4f, CELL_SIZE - 4f);
                    }
                }
            }
            batch.setColor(Color.WHITE);
        }

        // 6. Held Item or Crafting Orb following Cursor!
        if (heldItem != null) {
            float iw = heldItem.getGridWidth() * CELL_SIZE;
            float ih = heldItem.getGridHeight() * CELL_SIZE;
            drawBox(batch, assets, mouseX - iw * 0.5f, mouseY - ih * 0.5f, iw, ih,
                    rarityCellFill(heldItem.getRarity(), true), heldItem.getRarity().getTextColor(), 1.8f);
            drawItemIconFit(batch, assets.getItemIcon(heldItem.getIconKey()),
                    mouseX - iw * 0.5f + 4f, mouseY - ih * 0.5f + 4f, iw - 8f, ih - 8f);
        } else if (activeCraftingOrb != null) {
            batch.setColor(1f, 0.96f, 0.80f, 0.95f);
            batch.draw(assets.getItemIcon(activeCraftingOrb.getIconKey()), mouseX - 20f, mouseY - 20f, 40f, 40f);
            batch.setColor(Color.WHITE);
        }

        // 7. Ornate Path of Exile Hover Tooltip (when cursor isn't carrying an item)
        if (heldItem == null && hoveredItem != null) {
            renderTooltip(batch, assets, hoveredItem, mouseX, mouseY);
        }

        batch.setColor(Color.WHITE);
    }

    private boolean renderEquipSlot(SpriteBatch batch, GameAssets assets, Rectangle rect, String label,
                                    Item item, ItemType expectedType, float mx, float my, Player player, boolean showWeaponLinks) {
        boolean hov = rect.contains(mx, my);
        boolean validDropHighlight = heldItem != null && heldItem.getType() == expectedType;

        Color bg = item != null ? rarityCellFill(item.getRarity(), hov) : new Color(0.06f, 0.055f, 0.065f, 0.96f);
        if (validDropHighlight && hov) {
            bg = new Color(0.16f, 0.52f, 0.24f, 0.72f);
        }
        Color border = validDropHighlight
                ? new Color(0.32f, 0.95f, 0.56f, 1f)
                : (item != null ? item.getRarity().getTextColor() : new Color(0.38f, 0.33f, 0.25f, 0.92f));

        drawBox(batch, assets, rect.x, rect.y, rect.width, rect.height, bg, hov ? Color.WHITE : border, hov ? 2.0f : 1.5f);

        BitmapFont small = assets.getSmallFont();
        small.setColor(0.76f, 0.70f, 0.56f, 0.95f);
        layout.setText(small, label);
        small.draw(batch, label, rect.x + (rect.width - layout.width) * 0.5f, rect.y + rect.height + 16f);

        if (item != null) {
            drawItemIconFit(batch, assets.getItemIcon(item.getIconKey()),
                    rect.x + 6f, rect.y + 6f, rect.width - 12f, rect.height - 12f);

            // Visual Linked Red Gem Sockets right over Weapon!
            if (showWeaponLinks) {
                boolean hasCleave = player.isSkillUnlocked(SkillType.CLEAVE);
                boolean hasLeap = player.isSkillUnlocked(SkillType.LEAP_SLAM);
                float sx = rect.x + rect.width * 0.5f - 8f;
                float sy1 = rect.y + rect.height * 0.58f;
                float sy2 = rect.y + rect.height * 0.28f;
                batch.setColor(0.85f, 0.72f, 0.38f, 0.95f);
                batch.draw(assets.getWhitePixel(), sx + 6.5f, sy2 + 12f, 3f, sy1 - sy2 - 12f);
                drawSocketDot(batch, assets, sx, sy1, hasCleave);
                drawSocketDot(batch, assets, sx, sy2, hasLeap);
                batch.setColor(Color.WHITE);
            }
        }
        return hov && item != null;
    }

    private void drawGemBadge(SpriteBatch batch, GameAssets assets, float x, float y, String hotkey, boolean active) {
        drawBox(batch, assets, x, y, 58f, 28f,
                active ? new Color(0.24f, 0.06f, 0.08f, 0.95f) : new Color(0.08f, 0.08f, 0.09f, 0.9f),
                active ? new Color(0.95f, 0.34f, 0.30f, 1f) : new Color(0.32f, 0.28f, 0.28f, 0.8f), 1.2f);
        if (active) {
            batch.draw(assets.getRedGemTex(), x + 4f, y + 4f, 20f, 20f);
        }
        assets.getSmallFont().setColor(active ? Color.WHITE : new Color(0.45f, 0.42f, 0.40f, 0.9f));
        assets.getSmallFont().draw(batch, hotkey, x + 28f, y + 19f);
    }

    private void drawSocketDot(SpriteBatch batch, GameAssets assets, float x, float y, boolean filled) {
        drawBox(batch, assets, x, y, 16f, 16f,
                filled ? new Color(0.86f, 0.12f, 0.16f, 0.98f) : new Color(0.14f, 0.06f, 0.07f, 0.94f),
                filled ? new Color(1f, 0.56f, 0.44f, 1f) : new Color(0.76f, 0.30f, 0.28f, 0.95f), 1.5f);
    }

    private void drawItemIconFit(SpriteBatch batch, Texture tex, float x, float y, float boxW, float boxH) {
        float aspect = (float) tex.getWidth() / Math.max(1, tex.getHeight());
        float drawW = boxW;
        float drawH = drawW / aspect;
        if (drawH > boxH) {
            drawH = boxH;
            drawW = drawH * aspect;
        }
        batch.setColor(Color.WHITE);
        batch.draw(tex, x + (boxW - drawW) * 0.5f, y + (boxH - drawH) * 0.5f, drawW, drawH);
    }

    private Color rarityCellFill(ItemRarity rarity, boolean hovered) {
        float boost = hovered ? 0.12f : 0f;
        return switch (rarity) {
            case NORMAL -> new Color(0.14f + boost, 0.14f + boost, 0.16f + boost, 0.86f);
            case MAGIC -> new Color(0.08f + boost, 0.12f + boost, 0.30f + boost, 0.88f);
            case RARE -> new Color(0.28f + boost, 0.22f + boost, 0.05f + boost, 0.88f);
            case UNIQUE -> new Color(0.32f + boost, 0.13f + boost, 0.04f + boost, 0.90f);
            case SKILL_GEM -> new Color(0.04f + boost, 0.24f + boost, 0.24f + boost, 0.90f);
            case CURRENCY -> new Color(0.22f + boost, 0.18f + boost, 0.10f + boost, 0.88f);
        };
    }

    private void renderTooltip(SpriteBatch batch, GameAssets assets, Item item, float mx, float my) {
        float w = 310f;
        float lineH = 20f;
        boolean hasBaseStats = item.getType() == ItemType.WEAPON || item.getBonusArmor() > 0f;
        float h = 84f + (hasBaseStats ? 22f : 0f) + item.getAffixes().size() * lineH;
        float x = Math.max(14f, panelRect.x - w - 16f);
        float y = Math.min(Gdx.graphics.getHeight() - h - 14f, Math.max(120f, my - h * 0.5f));

        Color rarityCol = item.getRarity().getTextColor();
        drawBox(batch, assets, x, y, w, h, new Color(0.035f, 0.035f, 0.045f, 0.97f), rarityCol, 1.8f);

        // PoE-style tinted header banner
        Color hdrBg = item.getRarity().getBackgroundColor();
        batch.setColor(hdrBg.r, hdrBg.g, hdrBg.b, 0.95f);
        batch.draw(assets.getWhitePixel(), x + 2f, y + h - 46f, w - 4f, 44f);
        batch.setColor(rarityCol);
        batch.draw(assets.getWhitePixel(), x + 2f, y + h - 47f, w - 4f, 1.4f);
        batch.setColor(Color.WHITE);

        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        ui.setColor(rarityCol);
        layout.setText(ui, item.getName());
        ui.draw(batch, item.getName(), x + (w - layout.width) * 0.5f, y + h - 10f);

        small.setColor(0.80f, 0.78f, 0.74f, 1f);
        String sub = item.getRarity().getDisplayName() + " " + item.getBaseType()
                + "  [" + item.getGridWidth() + "x" + item.getGridHeight() + "]";
        layout.setText(small, sub);
        small.draw(batch, sub, x + (w - layout.width) * 0.5f, y + h - 30f);

        float cy = y + h - 62f;
        if (item.getType() == ItemType.WEAPON) {
            small.setColor(0.92f, 0.90f, 0.84f, 1f);
            small.draw(batch, String.format("Physical Damage: %.0f - %.0f", item.getMinDamage(), item.getMaxDamage()), x + 14f, cy);
            cy -= 22f;
        } else if (item.getBonusArmor() > 0f) {
            small.setColor(0.92f, 0.90f, 0.84f, 1f);
            small.draw(batch, String.format("Armour: %.0f", item.getBonusArmor()), x + 14f, cy);
            cy -= 22f;
        }

        small.setColor(item.getRarity() == ItemRarity.UNIQUE ? new Color(0.95f, 0.62f, 0.34f, 1f) : new Color(0.56f, 0.70f, 1f, 1f));
        for (String affix : item.getAffixes()) {
            small.draw(batch, affix, x + 14f, cy);
            cy -= lineH;
        }

        small.setColor(0.68f, 0.66f, 0.58f, 0.92f);
        String footer = item.isCraftingOrb()
                ? "Right-Click to Craft  |  Left-Click to Move"
                : (item.isEquippable() ? "Right-Click to Quick-Equip  |  Left-Click to Pick Up" : "Left-Click to Move");
        small.draw(batch, footer, x + 14f, y + 18f);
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
