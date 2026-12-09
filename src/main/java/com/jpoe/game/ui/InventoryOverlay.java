package com.jpoe.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.jpoe.domain.EquipmentLoadout;
import com.jpoe.domain.EquipmentSlot;
import com.jpoe.domain.GemColor;
import com.jpoe.domain.InventoryGrid;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemRarity;
import com.jpoe.domain.ItemSocket;
import com.jpoe.domain.ItemType;
import com.jpoe.domain.RolledModifier;
import com.jpoe.domain.SkillSupportSummary;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SupportGemType;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.game.entity.Player;
import com.jpoe.service.LootService;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * Authentic Diablo / Path of Exile Matrix Inventory, Equipment & Live Gem Socketing UI [I]:
 * - 10x5 Matrix Grid where items occupy real [gridW x gridH] blocks (1x1, 1x3, 2x3)
 * - Real colored & linked Sockets (R/G/B) directly on equipped Weapon & Body Armour!
 * - Left-Click a Gem onto a matching socket to socket/swap; Right-Click a socketed Gem to unsocket;
 *   Right-Click a Gem in the grid to quick-socket into matching equipped gear!
 * - Right-Click Currency Orbs (Transmutation, Alchemy, Augmentation, Chaos, Chromatic, Fusing) to craft gear live!
 */
public class InventoryOverlay {

    private static final float CELL_SIZE = 42f;
    private static final float PANEL_W = 506f;
    private static final float PANEL_H = 574f;

    private final GlyphLayout layout = new GlyphLayout();
    private final Rectangle panelRect = new Rectangle();
    private final Rectangle crestRect = new Rectangle();
    private final Rectangle closeBtnRect = new Rectangle();
    private final Rectangle activeLinksRect = new Rectangle();
    private final Rectangle gridRect = new Rectangle();
    private final Map<EquipmentSlot, Rectangle> slotRects = new EnumMap<>(EquipmentSlot.class);

    public InventoryOverlay() {
        for (EquipmentSlot s : EquipmentSlot.values()) {
            slotRects.put(s, new Rectangle());
        }
    }

    private Item heldItem;
    private Item activeCraftingOrb;
    private String statusBanner = "";
    private float statusBannerTimer = 0f;
    private float animTime = 0f;
    private int activeLinkPageIndex = 0;
    private boolean closeRequested = false;

    public boolean isHoldingItem() {
        return heldItem != null || activeCraftingOrb != null;
    }

    public boolean consumeCloseRequested() {
        if (closeRequested) {
            closeRequested = false;
            return true;
        }
        return false;
    }

    public boolean isPointInside(float sx, float sy) {
        computeLayout();
        return panelRect.contains(sx, sy) || closeBtnRect.contains(sx, sy);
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
        float px = sw - PANEL_W - 20f;
        float py = Math.max(212f, (sh - PANEL_H) * 0.5f + 54f);
        panelRect.set(px, py, PANEL_W, PANEL_H);

        // Ornate Gothic Cathedral Crest crowning the Inventory window (from Image 2!)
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

        float gw = InventoryGrid.DEFAULT_COLS * CELL_SIZE;
        float gh = InventoryGrid.DEFAULT_ROWS * CELL_SIZE;
        gridRect.set(px + (PANEL_W - gw) * 0.5f, py + 16f, gw, gh);

        // Full 10-slot Gothic Paper-Doll Layout matching Image 2!
        float topY = py + PANEL_H - 72f;
        float row1Bot = topY - 114f;
        float row2Bot = row1Bot - 52f;

        slotRects.get(EquipmentSlot.MAIN_HAND).set(px + 18f, row1Bot, 66f, 114f);
        slotRects.get(EquipmentSlot.OFF_HAND).set(px + 92f, row1Bot, 60f, 114f);

        slotRects.get(EquipmentSlot.HELMET).set(px + 164f, topY - 46f, 54f, 46f);
        slotRects.get(EquipmentSlot.BODY_ARMOUR).set(px + 160f, row1Bot, 62f, 62f);

        slotRects.get(EquipmentSlot.AMULET).set(px + 230f, topY - 34f, 36f, 34f);
        slotRects.get(EquipmentSlot.RING_LEFT).set(px + 230f, topY - 74f, 36f, 34f);
        slotRects.get(EquipmentSlot.RING_RIGHT).set(px + 230f, row1Bot, 36f, 34f);

        slotRects.get(EquipmentSlot.GLOVES).set(px + 18f, row2Bot, 68f, 42f);
        slotRects.get(EquipmentSlot.BELT).set(px + 94f, row2Bot + 4f, 100f, 34f);
        slotRects.get(EquipmentSlot.BOOTS).set(px + 202f, row2Bot, 64f, 42f);

        activeLinksRect.set(px + 278f, row2Bot, 210f, 166f);
    }

    /** Computes PoE zig-zag socket rectangles inside an item slot (size 24px for equipped, 12px for grid). */
    private List<Rectangle> computeSocketRects(Rectangle itemRect, int count, float size) {
        List<Rectangle> rects = new ArrayList<>(count);
        if (count <= 0) return rects;
        float cx = itemRect.x + itemRect.width * 0.5f;
        float cy = itemRect.y + itemRect.height * 0.5f;
        float dx = Math.min(size * 0.85f, itemRect.width * 0.24f);
        float dy = Math.min(size * 0.90f, itemRect.height * 0.22f);

        if (count == 1) {
            rects.add(new Rectangle(cx - size * 0.5f, cy - size * 0.5f, size, size));
        } else if (count == 2) {
            rects.add(new Rectangle(cx - size * 0.5f, cy + dy - size * 0.5f, size, size));
            rects.add(new Rectangle(cx - size * 0.5f, cy - dy - size * 0.5f, size, size));
        } else if (count == 3) {
            // Classic PoE 3-socket zig-zag (0 top-left -> 1 top-right -> 2 bottom-right)
            rects.add(new Rectangle(cx - dx - size * 0.5f, cy + dy - size * 0.5f, size, size));
            rects.add(new Rectangle(cx + dx - size * 0.5f, cy + dy - size * 0.5f, size, size));
            rects.add(new Rectangle(cx + dx - size * 0.5f, cy - dy - size * 0.5f, size, size));
        } else {
            // Classic PoE 4-socket zig-zag (0 top-left -> 1 top-right -> 2 bottom-right -> 3 bottom-left)
            rects.add(new Rectangle(cx - dx - size * 0.5f, cy + dy - size * 0.5f, size, size));
            rects.add(new Rectangle(cx + dx - size * 0.5f, cy + dy - size * 0.5f, size, size));
            rects.add(new Rectangle(cx + dx - size * 0.5f, cy - dy - size * 0.5f, size, size));
            rects.add(new Rectangle(cx - dx - size * 0.5f, cy - dy - size * 0.5f, size, size));
        }
        return rects;
    }

    public boolean handleLeftClick(float sx, float sy, Player player, LootService lootService,
                                   GameAssets assets, Consumer<Item> onDropToGround) {
        computeLayout();

        // Sculpted [X] close button on the Gothic Cathedral Crest!
        if (closeBtnRect.contains(sx, sy)) {
            cancelTransientState(player, onDropToGround);
            closeRequested = true;
            assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
            return true;
        }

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

        if (activeCraftingOrb != null) {
            return handleCraftApplyClick(sx, sy, player, lootService, assets);
        }

        // Clicking the ACTIVE LINKS showcase card cycles through socketed Active Skill Gems!
        if (activeLinksRect.contains(sx, sy) && heldItem == null) {
            List<SkillType> activeSkills = player.getSocketedActiveSkills();
            if (activeSkills.size() > 1) {
                activeLinkPageIndex = (activeLinkPageIndex + 1) % activeSkills.size();
                assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
            }
            return true;
        }

        // 1. Check all 10 Equipment Slots (including direct Gem Socketing when holding a Gem!)
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            Rectangle r = slotRects.get(slot);
            if (r.contains(sx, sy)) {
                Item equipped = player.getEquipped(slot);
                if (heldItem != null && heldItem.isGem() && equipped != null) {
                    return trySocketHeldGemIntoGear(sx, sy, r, equipped, player, assets);
                }
                return interactEquipSlot(slot, player, assets);
            }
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
                    heldItem = result;
                    assets.getSounds().play(assets.getSounds().getLootPickup(), 0.55f);
                }
            }
            return true;
        }

        return true;
    }

    private boolean trySocketHeldGemIntoGear(float sx, float sy, Rectangle slotRect, Item gear, Player player, GameAssets assets) {
        if (!gear.hasSockets()) {
            setStatus(gear.getName() + " has no Gem Sockets!", 2.5f);
            return true;
        }
        List<Rectangle> sRects = computeSocketRects(slotRect, gear.getSockets().size(), 26f);
        int clickedIdx = -1;
        for (int i = 0; i < sRects.size(); i++) {
            Rectangle r = sRects.get(i);
            // Slightly generous hit area around each socket circle
            if (sx >= r.x - 4f && sx <= r.x + r.width + 4f && sy >= r.y - 4f && sy <= r.y + r.height + 4f) {
                clickedIdx = i;
                break;
            }
        }
        // If user clicked the gear generally, pick first matching empty socket automatically!
        if (clickedIdx < 0) {
            clickedIdx = gear.findFirstMatchingEmptySocket(heldItem);
        }
        if (clickedIdx < 0) {
            setStatus("Needs a " + heldItem.getGemColor().name() + " socket (or use Chromatic Orb)!", 2.8f);
            return true;
        }
        if (!gear.canSocketGemAt(clickedIdx, heldItem)) {
            GemColor needed = gear.getSockets().get(clickedIdx).getColor();
            setStatus("Socket #" + (clickedIdx + 1) + " requires a " + needed.name() + " Gem!", 2.6f);
            return true;
        }

        Item gem = heldItem;
        Item swapped = gear.socketGemAt(clickedIdx, gem);
        heldItem = swapped;
        assets.getSounds().play(assets.getSounds().getGemSocket(), 0.72f);

        if (gem.isSkillGem() && !player.isSkillBoundAnywhere(gem.getGrantedSkill())) {
            setStatus("Socketed " + gem.getName() + "! Click LMB/RMB/Q/W/E/R on HUD to assign!", 4.2f);
        } else if (gem.isSupportGem()) {
            setStatus("Linked " + gem.getName() + " into " + gear.getName() + "!", 3.2f);
        } else {
            setStatus("Socketed " + gem.getName() + "!", 2.5f);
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

        // 1. Authentic PoE: Right-Click a socketed gem on ANY Equipped Gear slot to UNSOCKET it!
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            Rectangle r = slotRects.get(slot);
            Item eq = player.getEquipped(slot);
            if (eq != null && r.contains(sx, sy)) {
                if (tryUnsocketFromGear(sx, sy, r, eq, player, assets)) {
                    return true;
                }
            }
        }

        // 2. Right-Click inside 10x5 Matrix Grid (Craft Orb / Quick-Socket Gem / Quick-Equip Gear)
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
                } else if (item.isGem()) {
                    String msg = player.quickSocketGemFromGrid(item);
                    if (msg != null) {
                        assets.getSounds().play(assets.getSounds().getGemSocket(), 0.72f);
                        if (item.isSkillGem() && !player.isSkillBoundAnywhere(item.getGrantedSkill())) {
                            setStatus(msg + " — Click HUD skill slot to assign!", 4.0f);
                        } else {
                            setStatus(msg, 3.0f);
                        }
                    } else {
                        setStatus("No empty " + item.getGemColor().name() + " socket on equipped Gear!", 2.8f);
                    }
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

    private boolean tryUnsocketFromGear(float sx, float sy, Rectangle slotRect, Item gear, Player player, GameAssets assets) {
        if (!gear.hasSockets()) return false;
        List<Rectangle> sRects = computeSocketRects(slotRect, gear.getSockets().size(), 26f);
        for (int i = 0; i < sRects.size(); i++) {
            Rectangle r = sRects.get(i);
            if (sx >= r.x - 4f && sx <= r.x + r.width + 4f && sy >= r.y - 4f && sy <= r.y + r.height + 4f) {
                Item removed = gear.unsocketGemAt(i);
                if (removed != null) {
                    if (!player.getInventoryGrid().autoAdd(removed)) {
                        heldItem = removed;
                    }
                    assets.getSounds().play(assets.getSounds().getLootPickup(), 0.55f);
                    setStatus("Unsocketed " + removed.getName(), 2.4f);
                    return true;
                }
            }
        }
        return false;
    }

    private boolean handleCraftApplyClick(float sx, float sy, Player player, LootService lootService, GameAssets assets) {
        Item target = null;
        InventoryGrid.PlacedItem gridTarget = null;
        boolean equippedTarget = false;

        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slotRects.get(slot).contains(sx, sy)) {
                target = player.getEquipped(slot);
                equippedTarget = true;
                break;
            }
        }
        if (target == null && gridRect.contains(sx, sy)) {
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
            if (crafted != target) {
                if (equippedTarget) {
                    player.replaceEquippedItem(target, crafted);
                } else if (gridTarget != null) {
                    int c = gridTarget.col();
                    int r = gridTarget.row();
                    player.getInventoryGrid().removePlaced(gridTarget);
                    player.getInventoryGrid().placeAt(crafted, c, r);
                }
            }
            assets.getSounds().play(assets.getSounds().getLootRare(), 0.72f);
            setStatus("CRAFTED: " + crafted.getName() + (crafted.hasSockets() ? " [" + crafted.getSocketString() + "]" : "") + "!", 3.2f);
            activeCraftingOrb = null;
        } else {
            if (activeCraftingOrb.getName().contains("Chromatic") && target.hasAnySocketedGem()) {
                setStatus("Unsocket gems first (RMB) before using Chromatic Orb!", 3.0f);
            } else {
                setStatus("Cannot apply " + activeCraftingOrb.getName() + " to " + target.getName() + "!", 2.5f);
            }
        }
        return true;
    }

    private boolean interactEquipSlot(EquipmentSlot slot, Player player, GameAssets assets) {
        Item current = player.getEquipped(slot);
        if (heldItem == null) {
            if (current != null) {
                EquipmentLoadout.EquipResult res = player.equipItem(slot, null);
                if (res.success()) {
                    heldItem = current;
                    assets.getSounds().play(assets.getSounds().getLootPickup(), 0.45f);
                }
            }
            return true;
        }
        EquipmentLoadout.EquipResult res = player.equipItem(slot, heldItem);
        if (res.success()) {
            heldItem = null;
            for (int i = 0; i < res.unequippedItems().size(); i++) {
                Item removed = res.unequippedItems().get(i);
                if (i == 0) {
                    heldItem = removed;
                } else {
                    player.getInventoryGrid().autoAdd(removed);
                }
            }
            assets.getSounds().play(assets.getSounds().getLootPickup(), 0.60f);
        } else {
            setStatus(res.message(), 2.8f);
        }
        return true;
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
        float dt = Gdx.graphics.getDeltaTime();
        animTime += dt;
        if (statusBannerTimer > 0f) {
            statusBannerTimer = Math.max(0f, statusBannerTimer - dt);
        }

        // 1. Dark Obsidian Stone Panel + Double Beveled Antique Gold Frame
        batch.setColor(0.95f, 0.94f, 0.92f, 0.97f);
        batch.draw(assets.getHudStoneBgTex(), panelRect.x, panelRect.y, panelRect.width, panelRect.height);
        drawDoubleFrame(batch, assets, panelRect.x, panelRect.y, panelRect.width, panelRect.height,
                new Color(0.68f, 0.56f, 0.34f, 0.98f));

        // Sculpted Gothic Cathedral Crest crowning the top of the Inventory window (from Image 2!)
        batch.setColor(Color.WHITE);
        batch.draw(assets.getHudInvCrestTex(), crestRect.x, crestRect.y, crestRect.width, crestRect.height);
        if (closeBtnRect.contains(mouseX, mouseY)) {
            batch.setColor(1f, 0.85f, 0.48f, 0.30f);
            batch.draw(assets.getWhitePixel(), closeBtnRect.x + 2f, closeBtnRect.y + 2f, closeBtnRect.width - 4f, closeBtnRect.height - 4f);
            batch.setColor(Color.WHITE);
        }

        BitmapFont heading = assets.getHeadingFont();
        BitmapFont small = assets.getSmallFont();

        String titleText = "INVENTORY  &  SOCKETS";
        heading.setColor(0.96f, 0.88f, 0.66f, 1f);
        layout.setText(heading, titleText);
        heading.draw(batch, titleText,
                crestRect.x + (crestRect.width - layout.width) * 0.5f,
                crestRect.y + crestRect.height * 0.35f);

        Item hoveredItem = null;

        // 2. Full 10-Slot Paper-Doll Equipment WITH Interactive Colored Sockets & Golden Links!
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            Item hovSlot = renderEquipSlot(batch, assets, slotRects.get(slot), slot, player.getEquipped(slot), mouseX, mouseY);
            if (hovSlot != null) hoveredItem = hovSlot;
        }

        // Live Image-2 Style ACTIVE LINKS Showcase Card (Skill Icon + Linked Colored Gem Orbs + Description!)
        renderActiveLinksCard(batch, assets, player, mouseX, mouseY);

        // 3. Compact Character Summary Strip (pointing to full [C] Character Sheet!)
        float statY = gridRect.y + gridRect.height + 28f;
        drawBox(batch, assets, gridRect.x, statY, gridRect.width, 44f,
                new Color(0.055f, 0.05f, 0.06f, 0.96f), new Color(0.46f, 0.38f, 0.24f, 0.94f), 1.3f);
        small.setColor(0.92f, 0.88f, 0.78f, 1f);
        small.draw(batch, String.format("Lv %d Marauder  |  Life %.0f  |  ES %.0f  |  Armour %.0f  |  Res %d/%d/%d%%",
                player.getLevel(), player.getMaxLife(), player.getMaxEnergyShield(), player.getTotalArmor(),
                Math.round(player.getFireResistance()), Math.round(player.getColdResistance()), Math.round(player.getLightningResistance())),
                gridRect.x + 8f, statY + 34f);
        small.setColor(0.68f, 0.82f, 0.96f, 1f);
        small.draw(batch, "Drag Gems to R/G/B sockets  |  Hold [ALT] on Item = Base Rolls  |  [C] Stats",
                gridRect.x + 8f, statY + 15f);

        // Status / Crafting Prompt Line above Grid
        String hint = (activeCraftingOrb != null)
                ? "CRAFT MODE (" + activeCraftingOrb.getName() + "): Left-Click gear  |  RMB cancel"
                : (statusBannerTimer > 0f ? statusBanner : "LMB: Drag/Socket/Drop  |  RMB: Quick-Socket Gem, Equip, or Orb");
        small.setColor(activeCraftingOrb != null ? new Color(1f, 0.86f, 0.34f, 1f)
                : (statusBannerTimer > 0f ? new Color(0.42f, 0.96f, 0.78f, 1f) : new Color(0.74f, 0.70f, 0.62f, 0.95f)));
        small.draw(batch, hint, gridRect.x, gridRect.y + gridRect.height + 19f);

        // 4. 10x5 Diablo / Path of Exile Matrix Grid
        drawBox(batch, assets, gridRect.x - 2f, gridRect.y - 2f, gridRect.width + 4f, gridRect.height + 4f,
                new Color(0.04f, 0.04f, 0.045f, 0.98f), new Color(0.56f, 0.46f, 0.28f, 0.96f), 1.8f);

        InventoryGrid grid = player.getInventoryGrid();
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

            // Tiny badge letter on Support Gems in grid so you spot M/F/A/E/C/L instantly!
            if (item.isSupportGem()) {
                small.setColor(Color.WHITE);
                small.draw(batch, item.getSupportGemType().getBadgeLetter(), ix + iw - 14f, iy + 15f);
            }

            // Miniature Sockets & Links overlay on weapons/armour inside grid!
            if (item.hasSockets()) {
                drawSocketsOverlay(batch, assets, new Rectangle(ix + 2f, iy + 2f, iw - 4f, ih - 4f), item, 13f, -1, -1, false);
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
                previewCol = new Color(0.92f, 0.16f, 0.14f, 0.36f);
            } else if (overlaps.size() == 1) {
                previewCol = new Color(0.96f, 0.72f, 0.16f, 0.36f);
            } else {
                previewCol = new Color(0.18f, 0.88f, 0.42f, 0.34f);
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

        // 7. Ornate Path of Exile Hover Tooltip (Socketed Gem OR Gear item!)
        if (heldItem == null && hoveredItem != null) {
            renderTooltip(batch, assets, hoveredItem, mouseX, mouseY);
        }

        batch.setColor(Color.WHITE);
    }

    /**
     * Renders the Image-2 styled ACTIVE LINKS Showcase Card (Skill Icon + Horizontal Linked Gem Orbs + Description).
     */
    private void renderActiveLinksCard(SpriteBatch batch, GameAssets assets, Player player, float mx, float my) {
        Rectangle r = activeLinksRect;
        boolean hov = r.contains(mx, my);
        drawBox(batch, assets, r.x, r.y, r.width, r.height,
                new Color(0.052f, 0.048f, 0.058f, 0.97f),
                hov ? new Color(0.86f, 0.72f, 0.40f, 1f) : new Color(0.56f, 0.45f, 0.26f, 0.96f), 1.6f);
        // Subtle inner ornate bronze hairline
        batch.setColor(0.28f, 0.22f, 0.14f, 0.85f);
        drawHollowRect(batch, assets, r.x + 3f, r.y + 3f, r.width - 6f, r.height - 6f, 1f);

        BitmapFont small = assets.getSmallFont();
        List<SkillType> activeSkills = player.getSocketedActiveSkills();

        String hdr = activeSkills.size() > 1
                ? "ACTIVE LINKS (" + ((activeLinkPageIndex % activeSkills.size()) + 1) + "/" + activeSkills.size() + ")"
                : "ACTIVE LINKS";
        small.setColor(0.92f, 0.80f, 0.50f, 1f);
        layout.setText(small, hdr);
        small.draw(batch, hdr, r.x + (r.width - layout.width) * 0.5f, r.y + r.height - 8f);

        // Ornamental horizontal gold divider under title
        batch.setColor(0.54f, 0.43f, 0.24f, 0.85f);
        batch.draw(assets.getWhitePixel(), r.x + 14f, r.y + r.height - 23f, r.width - 28f, 1.2f);
        batch.setColor(Color.WHITE);

        if (activeSkills.isEmpty()) {
            small.setColor(0.62f, 0.58f, 0.52f, 1f);
            String msg = "No Active Skill Gem";
            layout.setText(small, msg);
            small.draw(batch, msg, r.x + (r.width - layout.width) * 0.5f, r.y + r.height * 0.52f);
            String sub = "Socket a Gem into Gear!";
            layout.setText(small, sub);
            small.draw(batch, sub, r.x + (r.width - layout.width) * 0.5f, r.y + r.height * 0.34f);
            return;
        }

        activeLinkPageIndex = activeLinkPageIndex % activeSkills.size();
        SkillType st = activeSkills.get(activeLinkPageIndex);
        SkillSupportSummary sum = player.getSupportSummary(st);

        // Skill Icon (40x40) on left side of card
        float iconSz = 40f;
        float iconX = r.x + 12f;
        float iconY = r.y + r.height - 70f;
        drawBox(batch, assets, iconX - 1f, iconY - 1f, iconSz + 2f, iconSz + 2f,
                new Color(0.08f, 0.07f, 0.08f, 1f), new Color(0.84f, 0.68f, 0.36f, 0.98f), 1.5f);
        Texture skillTex = assets.getSkillIcon(st);
        if (skillTex != null) {
            batch.setColor(Color.WHITE);
            batch.draw(skillTex, iconX, iconY, iconSz, iconSz);
        }

        // Horizontal linked colored socket chain to the right of the skill icon!
        List<GemColor> chainColors = new ArrayList<>();
        List<String> chainBadges = new ArrayList<>();
        chainColors.add(st.getGemColor());
        chainBadges.add("");
        for (SupportGemType sup : sum.supports()) {
            if (chainColors.size() >= 4) break;
            chainColors.add(sup.getColor());
            chainBadges.add(sup.getBadgeLetter());
        }

        float gemSz = 21f;
        float gemGap = 7f;
        float chainStartX = iconX + iconSz + 11f;
        float gemY = iconY + (iconSz - gemSz) * 0.5f;

        // Draw golden metallic horizontal link bars FIRST
        batch.setColor(0.92f, 0.78f, 0.36f, 0.98f);
        for (int i = 0; i < chainColors.size() - 1; i++) {
            float x1 = chainStartX + i * (gemSz + gemGap) + gemSz * 0.5f;
            float x2 = chainStartX + (i + 1) * (gemSz + gemGap) + gemSz * 0.5f;
            batch.draw(assets.getWhitePixel(), x1, gemY + gemSz * 0.5f - 2.5f, x2 - x1, 5f);
        }

        // Draw each colored gem socket node
        for (int i = 0; i < chainColors.size(); i++) {
            float gx = chainStartX + i * (gemSz + gemGap);
            GemColor gc = chainColors.get(i);
            drawBox(batch, assets, gx, gemY, gemSz, gemSz,
                    new Color(0.06f, 0.06f, 0.07f, 0.98f), gc.getRingColor(), 1.8f);
            Texture gemTex = (i == 0)
                    ? switch (gc) {
                        case RED -> assets.getRedGemTex();
                        case GREEN -> assets.getGreenGemTex();
                        case BLUE -> assets.getBlueGemTex();
                    }
                    : switch (gc) {
                        case RED -> assets.getSupportRedTex();
                        case GREEN -> assets.getSupportGreenTex();
                        case BLUE -> assets.getSupportBlueTex();
                    };
            drawItemIconFit(batch, gemTex, gx + 2f, gemY + 2f, gemSz - 4f, gemSz - 4f);
            if (!chainBadges.get(i).isEmpty()) {
                small.setColor(Color.WHITE);
                small.draw(batch, chainBadges.get(i), gx + gemSz - 9f, gemY + 11f);
            }
        }
        batch.setColor(Color.WHITE);

        // Skill Name + (Linked) badge centered below
        String nameLine = st.getDisplayName() + (sum.supports().isEmpty() ? "" : " (Linked)");
        small.setColor(sum.supports().isEmpty() ? new Color(0.94f, 0.90f, 0.80f, 1f) : new Color(0.42f, 0.96f, 0.80f, 1f));
        layout.setText(small, nameLine);
        small.draw(batch, nameLine, r.x + (r.width - layout.width) * 0.5f, iconY - 9f);

        // Compact 2-line wrapped description (or support summary)
        String desc = st.getDescription();
        float maxW = r.width - 20f;
        float dy = iconY - 27f;
        String[] words = desc.split("\\s+");
        StringBuilder line = new StringBuilder();
        int linesDrawn = 0;
        for (String w : words) {
            String cand = line.isEmpty() ? w : line + " " + w;
            layout.setText(small, cand);
            if (layout.width > maxW && !line.isEmpty()) {
                small.setColor(0.76f, 0.72f, 0.65f, 0.95f);
                layout.setText(small, line.toString());
                small.draw(batch, line.toString(), r.x + (r.width - layout.width) * 0.5f, dy);
                dy -= 15f;
                linesDrawn++;
                if (linesDrawn >= 2) break;
                line.setLength(0);
                line.append(w);
            } else {
                line.setLength(0);
                line.append(cand);
            }
        }
        if (linesDrawn < 2 && !line.isEmpty()) {
            small.setColor(0.76f, 0.72f, 0.65f, 0.95f);
            layout.setText(small, line.toString());
            small.draw(batch, line.toString(), r.x + (r.width - layout.width) * 0.5f, dy);
        }
        batch.setColor(Color.WHITE);
    }

    /** Renders an Equipment Slot + its interactive Sockets & Links; returns hovered Gem or Gear for tooltip! */
    private Item renderEquipSlot(SpriteBatch batch, GameAssets assets, Rectangle rect, EquipmentSlot slot,
                                 Item item, float mx, float my) {
        boolean hov = rect.contains(mx, my);
        boolean validGearHighlight = heldItem != null && heldItem.resolveCategory() != null
                && heldItem.resolveCategory().getCompatibleSlots().contains(slot);
        boolean validGemHighlight = heldItem != null && heldItem.isGem() && item != null && item.hasSockets();

        Color bg = item != null ? rarityCellFill(item.getRarity(), hov) : new Color(0.06f, 0.055f, 0.065f, 0.96f);
        if (validGearHighlight && hov) {
            bg = new Color(0.16f, 0.52f, 0.24f, 0.72f);
        }
        Color border = validGearHighlight
                ? new Color(0.32f, 0.95f, 0.56f, 1f)
                : (item != null ? item.getRarity().getTextColor() : new Color(0.38f, 0.33f, 0.25f, 0.92f));

        drawBox(batch, assets, rect.x, rect.y, rect.width, rect.height, bg, hov ? Color.WHITE : border, hov ? 2.0f : 1.4f);

        BitmapFont small = assets.getSmallFont();
        String shortLabel = switch (slot) {
            case MAIN_HAND -> "MAIN";
            case OFF_HAND -> "OFF";
            case HELMET -> "HELM";
            case BODY_ARMOUR -> "BODY";
            case GLOVES -> "GLOVE";
            case BOOTS -> "BOOTS";
            case AMULET -> "AMUL";
            case RING_LEFT -> "R(L)";
            case RING_RIGHT -> "R(R)";
            case BELT -> "BELT";
        };
        if (item == null) {
            small.setColor(0.56f, 0.52f, 0.44f, 0.80f);
            layout.setText(small, shortLabel);
            small.draw(batch, shortLabel, rect.x + (rect.width - layout.width) * 0.5f, rect.y + (rect.height + layout.height) * 0.5f);
        }

        Item hoveredSocketGem = null;
        if (item != null) {
            drawItemIconFit(batch, assets.getItemIcon(item.getIconKey()),
                    rect.x + 4f, rect.y + 4f, rect.width - 8f, rect.height - 8f);

            if (item.hasSockets()) {
                float sockSz = Math.min(22f, Math.min(rect.width, rect.height) * 0.34f);
                hoveredSocketGem = drawSocketsOverlay(batch, assets, rect, item, sockSz, mx, my, validGemHighlight);
            }
        }
        if (hoveredSocketGem != null) return hoveredSocketGem;
        return (hov && item != null) ? item : null;
    }

    private Item drawSocketsOverlay(SpriteBatch batch, GameAssets assets, Rectangle rect, Item item,
                                    float sockSize, float mx, float my, boolean highlightForHeldGem) {
        List<ItemSocket> sockets = item.getSockets();
        List<Rectangle> rects = computeSocketRects(rect, sockets.size(), sockSize);

        // 1. Draw golden metallic PoE Link Bars FIRST so sockets sit cleanly on top!
        for (int i = 0; i < sockets.size() - 1; i++) {
            if (!sockets.get(i).isLinkedToNext()) continue;
            Rectangle a = rects.get(i);
            Rectangle b = rects.get(i + 1);
            float ax = a.x + a.width * 0.5f;
            float ay = a.y + a.height * 0.5f;
            float bx = b.x + b.width * 0.5f;
            float by = b.y + b.height * 0.5f;
            float barThick = Math.max(3f, sockSize * 0.22f);

            batch.setColor(0.92f, 0.78f, 0.36f, 0.98f);
            if (Math.abs(ax - bx) > Math.abs(ay - by)) {
                float minX = Math.min(ax, bx);
                batch.draw(assets.getWhitePixel(), minX, ay - barThick * 0.5f, Math.abs(bx - ax), barThick);
            } else {
                float minY = Math.min(ay, by);
                batch.draw(assets.getWhitePixel(), ax - barThick * 0.5f, minY, barThick, Math.abs(by - ay));
            }
        }

        // 2. Draw colored Socket Rings & Socketed Gems!
        Item hoveredGem = null;
        float pulse = 0.65f + 0.35f * MathUtils.sin(animTime * 8f);
        for (int i = 0; i < sockets.size(); i++) {
            ItemSocket s = sockets.get(i);
            Rectangle r = rects.get(i);
            boolean hovSock = mx >= 0 && r.contains(mx, my);
            boolean matchingHeld = highlightForHeldGem && heldItem != null && s.acceptsGem(heldItem);

            Color ringCol = matchingHeld
                    ? new Color(1f, 0.94f, 0.54f, 0.85f + 0.15f * pulse)
                    : (hovSock ? Color.WHITE : s.getColor().getRingColor());
            Color fillCol = s.isEmpty() ? s.getColor().getFillColor() : new Color(0.06f, 0.06f, 0.07f, 0.96f);

            drawBox(batch, assets, r.x, r.y, r.width, r.height, fillCol, ringCol, matchingHeld ? 2.4f : (sockSize >= 20f ? 2.0f : 1.2f));

            if (!s.isEmpty()) {
                Item gem = s.getSocketedGem();
                float pad = Math.max(1.5f, sockSize * 0.10f);
                drawItemIconFit(batch, assets.getItemIcon(gem.getIconKey()), r.x + pad, r.y + pad, r.width - pad * 2f, r.height - pad * 2f);
                if (hovSock) {
                    hoveredGem = gem;
                }
            } else if (sockSize >= 20f) {
                BitmapFont small = assets.getSmallFont();
                small.setColor(s.getColor().getRingColor());
                small.draw(batch, s.getColor().getCode(), r.x + r.width * 0.5f - 4f, r.y + r.height * 0.5f + 5f);
            }
        }
        batch.setColor(Color.WHITE);
        return hoveredGem;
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
        boolean showOriginal = Gdx.input.isKeyPressed(Input.Keys.ALT_LEFT) || Gdx.input.isKeyPressed(Input.Keys.ALT_RIGHT);
        List<RolledModifier> natImps = item.getNaturalImplicits() != null ? item.getNaturalImplicits() : List.of();
        RolledModifier corruptImp = item.getCorruptionImplicit();
        List<String> explicitLines = item.getEffectiveAffixLines(showOriginal);

        float w = 356f;
        float lineH = 19f;
        boolean hasBaseStats = item.getMaxDamage() > 0f || item.getBonusArmor() > 0f || item.getBaseArmour() > 0f
                || item.getBaseEvasion() > 0f || item.getBaseEnergyShield() > 0f || item.getBaseBlockChance() > 0f;
        boolean hasReqs = item.isEquippable() && (item.getRequiredLevel() > 1 || item.getReqStr() > 0 || item.getReqDex() > 0 || item.getReqInt() > 0);
        boolean hasSockets = item.hasSockets();

        float h = 92f
                + (hasBaseStats ? 20f : 0f)
                + (hasReqs ? 20f : 0f)
                + (hasSockets ? 20f : 0f)
                + (!natImps.isEmpty() ? (natImps.size() * lineH + 8f) : 0f)
                + (corruptImp != null ? (lineH + 10f) : 0f)
                + explicitLines.size() * lineH;

        float x = Math.max(14f, panelRect.x - w - 16f);
        float y = Math.min(Gdx.graphics.getHeight() - h - 14f, Math.max(120f, my - h * 0.5f));

        Color rarityCol = item.getRarity().getTextColor();
        drawBox(batch, assets, x, y, w, h, new Color(0.035f, 0.035f, 0.045f, 0.97f), rarityCol, 1.8f);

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
        String ilvlTag = item.isEquippable() ? ("  —  ilvl " + item.getItemLevel()) : ("  [" + item.getGridWidth() + "x" + item.getGridHeight() + "]");
        String sub = item.getBaseType() + ilvlTag;
        layout.setText(small, sub);
        small.draw(batch, sub, x + (w - layout.width) * 0.5f, y + h - 30f);

        float cy = y + h - 60f;
        if (hasBaseStats) {
            StringBuilder bs = new StringBuilder();
            if (item.getMaxDamage() > 0f) bs.append(String.format("Phys: %.0f-%.0f  ", item.getMinDamage(), item.getMaxDamage()));
            float arm = Math.max(item.getBaseArmour(), item.getBonusArmor());
            if (arm > 0f) bs.append(String.format("Armour: %.0f  ", arm));
            if (item.getBaseEvasion() > 0f) bs.append(String.format("Evasion: %.0f  ", item.getBaseEvasion()));
            if (item.getBaseEnergyShield() > 0f) bs.append(String.format("ES: %.0f  ", item.getBaseEnergyShield()));
            if (item.getBaseBlockChance() > 0f) bs.append(String.format("Block: %.0f%%", item.getBaseBlockChance()));
            small.setColor(0.92f, 0.90f, 0.84f, 1f);
            small.draw(batch, bs.toString().trim(), x + 14f, cy);
            cy -= 20f;
        }
        if (hasReqs) {
            StringBuilder rq = new StringBuilder("Requires Lv " + item.getRequiredLevel());
            if (item.getReqStr() > 0) rq.append("  STR ").append(item.getReqStr());
            if (item.getReqDex() > 0) rq.append("  DEX ").append(item.getReqDex());
            if (item.getReqInt() > 0) rq.append("  INT ").append(item.getReqInt());
            small.setColor(0.78f, 0.76f, 0.72f, 0.95f);
            small.draw(batch, rq.toString(), x + 14f, cy);
            cy -= 20f;
        }
        if (hasSockets) {
            small.setColor(0.94f, 0.82f, 0.44f, 1f);
            small.draw(batch, "Sockets: " + item.getSocketString(), x + 14f, cy);
            cy -= 20f;
        }

        // Natural Base Implicits (e.g. "50% increased Effect of Prefix Modifiers")
        if (!natImps.isEmpty()) {
            batch.setColor(0.42f, 0.46f, 0.62f, 0.65f);
            batch.draw(assets.getWhitePixel(), x + 12f, cy + 4f, w - 24f, 1f);
            cy -= 4f;
            small.setColor(0.58f, 0.72f, 1.0f, 1f);
            for (RolledModifier imp : natImps) {
                small.draw(batch, imp.formatLine(1.0f, false), x + 14f, cy);
                cy -= lineH;
            }
            batch.setColor(0.42f, 0.46f, 0.62f, 0.55f);
            batch.draw(assets.getWhitePixel(), x + 12f, cy + 8f, w - 24f, 1f);
            cy -= 4f;
        }

        // Dedicated Corruption Stone Implicit (does not lock crafting!)
        if (corruptImp != null) {
            small.setColor(0.96f, 0.36f, 0.64f, 1f);
            small.draw(batch, "[Corrupted] " + corruptImp.formatLine(1.0f, false), x + 14f, cy);
            cy -= lineH;
            batch.setColor(0.75f, 0.24f, 0.46f, 0.55f);
            batch.draw(assets.getWhitePixel(), x + 12f, cy + 8f, w - 24f, 1f);
            cy -= 6f;
        }

        // Explicit Prefixes & Suffixes (effective amplified values, + base rolls when holding ALT!)
        small.setColor(item.isGem()
                ? new Color(0.42f, 0.94f, 0.84f, 1f)
                : (item.getRarity() == ItemRarity.UNIQUE ? new Color(0.95f, 0.62f, 0.34f, 1f) : new Color(0.68f, 0.78f, 1f, 1f)));
        for (String line : explicitLines) {
            small.draw(batch, line, x + 14f, cy);
            cy -= lineH;
        }

        small.setColor(0.68f, 0.66f, 0.58f, 0.92f);
        String footer;
        if (item.isCraftingOrb()) {
            footer = "Right-Click to Craft  |  Left-Click to Move";
        } else if (item.isGem()) {
            footer = "RMB in Grid: Quick-Socket  |  RMB in Gear: Unsocket";
        } else if (item.hasAmplificationImplicit()) {
            footer = showOriginal ? "Showing Base Rolls (Amplified Dynamically)" : "Hold [ALT] to view Original Base Rolls";
        } else if (item.isEquippable()) {
            footer = "RMB: Quick-Equip  |  Drop Gems on Sockets";
        } else {
            footer = "Left-Click to Move";
        }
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
