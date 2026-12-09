package com.jpoe.domain;

import lombok.Getter;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Classic Diablo / Path of Exile 2D Matrix ("Tetris") Inventory Grid.
 * Each Item occupies [gridWidth x gridHeight] contiguous cells.
 */
public class InventoryGrid {

    public static final int DEFAULT_COLS = 12;
    public static final int DEFAULT_ROWS = 5;

    public record PlacedItem(Item item, int col, int row) {}

    @Getter
    private final int cols;
    @Getter
    private final int rows;
    private final PlacedItem[][] cells;
    @Getter
    private final List<PlacedItem> items = new ArrayList<>();

    public InventoryGrid() {
        this(DEFAULT_COLS, DEFAULT_ROWS);
    }

    public InventoryGrid(int cols, int rows) {
        this.cols = cols;
        this.rows = rows;
        this.cells = new PlacedItem[cols][rows];
    }

    public void clear() {
        items.clear();
        for (int c = 0; c < cols; c++) {
            for (int r = 0; r < rows; r++) {
                cells[c][r] = null;
            }
        }
    }

    public boolean isInBounds(int col, int row, int w, int h) {
        return col >= 0 && row >= 0 && col + w <= cols && row + h <= rows;
    }

    public PlacedItem getAt(int col, int row) {
        if (col < 0 || row < 0 || col >= cols || row >= rows) return null;
        return cells[col][row];
    }

    /** Returns all unique placed items overlapping the rectangle [col..col+w-1, row..row+h-1]. */
    public List<PlacedItem> getOverlapping(int col, int row, int w, int h) {
        Set<PlacedItem> found = new LinkedHashSet<>();
        if (!isInBounds(col, row, w, h)) return List.of();
        for (int c = col; c < col + w; c++) {
            for (int r = row; r < row + h; r++) {
                if (cells[c][r] != null) {
                    found.add(cells[c][r]);
                }
            }
        }
        return new ArrayList<>(found);
    }

    public boolean canPlaceEmpty(int col, int row, int w, int h) {
        return isInBounds(col, row, w, h) && getOverlapping(col, row, w, h).isEmpty();
    }

    /**
     * Auto-places an item in the first available top-left (column-major like PoE) slot.
     * For stackable Currency Orbs (max 999 per slot), merges automatically into existing compatible stacks first!
     */
    public boolean autoAdd(Item item) {
        if (item == null) return false;
        if (item.isStackable()) {
            int maxStack = item.getEffectiveMaxStackSize();
            for (PlacedItem pi : items) {
                Item existing = pi.item();
                if (existing.canStackWith(item) && existing.getStackCount() < maxStack) {
                    int space = maxStack - existing.getStackCount();
                    int transfer = Math.min(space, item.getStackCount());
                    existing.setStackCount(existing.getStackCount() + transfer);
                    item.setStackCount(item.getStackCount() - transfer);
                    if (item.getStackCount() <= 0) {
                        return true;
                    }
                }
            }
        }
        int w = Math.max(1, item.getGridWidth());
        int h = Math.max(1, item.getGridHeight());
        for (int c = 0; c <= cols - w; c++) {
            for (int r = 0; r <= rows - h; r++) {
                if (canPlaceEmpty(c, r, w, h)) {
                    placeAt(item, c, r);
                    return true;
                }
            }
        }
        return false;
    }

    public void placeAt(Item item, int col, int row) {
        int w = Math.max(1, item.getGridWidth());
        int h = Math.max(1, item.getGridHeight());
        PlacedItem placed = new PlacedItem(item, col, row);
        items.add(placed);
        for (int c = col; c < col + w; c++) {
            for (int r = row; r < row + h; r++) {
                cells[c][r] = placed;
            }
        }
    }

    public boolean contains(Item item) {
        for (PlacedItem p : items) {
            if (p.item() == item) return true;
        }
        return false;
    }

    public boolean remove(Item item) {
        PlacedItem target = null;
        for (PlacedItem p : items) {
            if (p.item() == item) {
                target = p;
                break;
            }
        }
        if (target == null) return false;
        removePlaced(target);
        return true;
    }

    public void removePlaced(PlacedItem target) {
        items.remove(target);
        int w = Math.max(1, target.item().getGridWidth());
        int h = Math.max(1, target.item().getGridHeight());
        for (int c = target.col(); c < target.col() + w; c++) {
            for (int r = target.row(); r < target.row() + h; r++) {
                if (c >= 0 && c < cols && r >= 0 && r < rows && cells[c][r] == target) {
                    cells[c][r] = null;
                }
            }
        }
    }

    /**
     * PoE-style place-or-swap:
     * - If 0 items overlap -> places item and returns null (cursor now empty)
     * - If 1 item overlaps -> removes that item, places new item, and returns the displaced item (now on cursor!)
     * - If out of bounds or 2+ items overlap -> returns the original item unchanged (cannot place)
     */
    public Item placeOrSwap(Item incoming, int col, int row) {
        int w = Math.max(1, incoming.getGridWidth());
        int h = Math.max(1, incoming.getGridHeight());
        if (!isInBounds(col, row, w, h)) return incoming;

        List<PlacedItem> overlaps = getOverlapping(col, row, w, h);
        if (overlaps.isEmpty()) {
            placeAt(incoming, col, row);
            return null;
        }
        if (overlaps.size() == 1) {
            PlacedItem displaced = overlaps.get(0);
            Item target = displaced.item();
            // Merge compatible Currency Orb stacks up to 999 instead of swapping!
            if (target.canStackWith(incoming)) {
                int maxStack = target.getEffectiveMaxStackSize();
                int space = maxStack - target.getStackCount();
                if (space > 0) {
                    int transfer = Math.min(space, incoming.getStackCount());
                    target.setStackCount(target.getStackCount() + transfer);
                    incoming.setStackCount(incoming.getStackCount() - transfer);
                    return incoming.getStackCount() <= 0 ? null : incoming;
                }
            }
            removePlaced(displaced);
            placeAt(incoming, col, row);
            return target;
        }
        return incoming;
    }
}
