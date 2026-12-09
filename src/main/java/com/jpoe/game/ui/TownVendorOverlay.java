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
import com.jpoe.domain.ItemCategory;
import com.jpoe.domain.ItemRarity;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.game.entity.Player;
import com.jpoe.service.LootService;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Interactive Act 1 Town NPC Shop Overlay for:
 * - José — Ferreiro (Weapons, Shields, Armour with sockets & links + Buyback/Sell)
 * - Amanda — Vendedora Mística (Currency Orbs, Scroll of Portal, Corruption Stone, Essence Stones + Sell)
 */
public class TownVendorOverlay {

    public enum VendorKind {
        JOSE_BLACKSMITH("JOSE — FERREIRO", "Armas, Escudos e Armaduras forjadas para o combate."),
        AMANDA_MYSTIC("AMANDA — VENDEDORA MISTICA", "Orbes de Crafting, Pergaminhos de Portal e Pedras de Essencia.");

        public final String title;
        public final String subtitle;
        VendorKind(String title, String subtitle) { this.title = title; this.subtitle = subtitle; }
    }

    public record ShopOffer(Item item, int goldPrice, boolean infiniteStock) {}

    private static final float PANEL_W = 880f;
    private static final float PANEL_H = 580f;

    private final GlyphLayout layout = new GlyphLayout();
    private final Rectangle panelRect = new Rectangle();
    private final Rectangle closeBtnRect = new Rectangle();
    private final Rectangle refreshBtnRect = new Rectangle();
    private final List<Rectangle> offerRects = new ArrayList<>();
    private final List<Rectangle> sellRects = new ArrayList<>();
    private final List<Item> sellableItems = new ArrayList<>();

    private VendorKind activeVendor = VendorKind.JOSE_BLACKSMITH;
    private final List<ShopOffer> joseStock = new ArrayList<>();
    private final List<ShopOffer> amandaStock = new ArrayList<>();
    private String statusBanner = "";
    private boolean closeRequested = false;

    public void open(VendorKind kind, Player player, LootService lootService) {
        this.activeVendor = kind;
        this.statusBanner = "";
        if (kind == VendorKind.JOSE_BLACKSMITH && joseStock.isEmpty()) {
            restockJose(player, lootService);
        } else if (kind == VendorKind.AMANDA_MYSTIC && amandaStock.isEmpty()) {
            restockAmanda(lootService);
        }
    }

    public void restockJose(Player player, LootService lootService) {
        joseStock.clear();
        int ilvl = Math.max(2, player != null ? player.getLevel() * 2 + 2 : 4);
        ItemCategory[] cats = {
                ItemCategory.ONE_HAND_SWORD, ItemCategory.ONE_HAND_AXE, ItemCategory.ONE_HAND_MACE,
                ItemCategory.DAGGER, ItemCategory.WAND, ItemCategory.SHIELD,
                ItemCategory.BODY_ARMOUR, ItemCategory.HELMET, ItemCategory.GLOVES, ItemCategory.BOOTS
        };
        for (int i = 0; i < 8; i++) {
            ItemCategory cat = cats[i % cats.length];
            ItemRarity rar = (i < 2) ? ItemRarity.RARE : (i < 5 ? ItemRarity.MAGIC : ItemRarity.NORMAL);
            Item gear;
            if (cat == ItemCategory.WAND || cat == ItemCategory.SHIELD || cat == ItemCategory.ONE_HAND_MACE || cat == ItemCategory.DAGGER) {
                gear = lootService.rollDataWeaponOrShield(cat, rar, ilvl);
            } else if (cat == ItemCategory.BODY_ARMOUR || cat == ItemCategory.HELMET || cat == ItemCategory.GLOVES || cat == ItemCategory.BOOTS) {
                gear = lootService.rollDataAccessory(cat, rar, ilvl);
            } else {
                gear = lootService.rollWeapon(rar);
            }
            int price = Math.max(30, lootService.estimateSellValueGold(gear) * 2);
            joseStock.add(new ShopOffer(gear, price, false));
        }
    }

    public void restockAmanda(LootService lootService) {
        amandaStock.clear();
        amandaStock.add(new ShopOffer(lootService.createPortalScroll(), 15, true));
        amandaStock.add(new ShopOffer(lootService.createCurrency("Scroll of Wisdom", "Identifies items or sells for wisdom"), 10, true));
        amandaStock.add(new ShopOffer(lootService.createCurrency("Orb of Transmutation", "Upgrades Normal gear to Magic"), 25, true));
        amandaStock.add(new ShopOffer(lootService.createCurrency("Orb of Alteration", "Reforges Magic gear with new affixes"), 30, true));
        amandaStock.add(new ShopOffer(lootService.createCurrency("Orb of Alchemy", "Upgrades Normal gear directly to Rare"), 55, true));
        amandaStock.add(new ShopOffer(lootService.createCurrency("Chaos Orb", "Reforges Rare gear with new random affixes"), 75, true));
        amandaStock.add(new ShopOffer(lootService.createCurrency("Chromatic Orb", "Reforges socket colors (R/G/B)"), 35, true));
        amandaStock.add(new ShopOffer(lootService.createCurrency("Orb of Fusing", "Reforges links between sockets"), 45, true));
        amandaStock.add(new ShopOffer(lootService.createCurrency("Divine Orb", "Rerolls numeric values of explicit modifiers"), 160, true));
        amandaStock.add(new ShopOffer(lootService.createCorruptionStone(), 110, true));
        amandaStock.add(new ShopOffer(lootService.createEssenceStone("crimson_ruby"), 65, true));
        amandaStock.add(new ShopOffer(lootService.createEssenceStone("verdant_emerald"), 65, true));
        amandaStock.add(new ShopOffer(lootService.createEssenceStone("azure_sapphire"), 65, true));
        amandaStock.add(new ShopOffer(lootService.createEssenceStone("focus_prism"), 90, true));
    }

    public boolean consumeCloseRequested() {
        if (closeRequested) {
            closeRequested = false;
            return true;
        }
        return false;
    }

    private List<ShopOffer> currentStock() {
        return activeVendor == VendorKind.JOSE_BLACKSMITH ? joseStock : amandaStock;
    }

    private void computeLayout(Player player) {
        float sw = Gdx.graphics.getWidth();
        float sh = Gdx.graphics.getHeight();
        float px = (sw - PANEL_W) * 0.5f;
        float py = Math.max(92f, (sh - PANEL_H) * 0.5f + 22f);
        panelRect.set(px, py, PANEL_W, PANEL_H);
        closeBtnRect.set(px + PANEL_W - 34f, py + PANEL_H - 34f, 26f, 26f);
        refreshBtnRect.set(px + 20f, py + 16f, 220f, 30f);

        offerRects.clear();
        List<ShopOffer> stock = currentStock();
        float leftX = px + 20f;
        float cardW = 248f;
        float cardH = 54f;
        float topY = py + PANEL_H - 116f;
        for (int i = 0; i < stock.size() && i < 14; i++) {
            int col = i % 2;
            int row = i / 2;
            offerRects.add(new Rectangle(leftX + col * (cardW + 10f), topY - (row + 1) * cardH - row * 6f, cardW, cardH));
        }

        sellRects.clear();
        sellableItems.clear();
        if (player != null) {
            for (InventoryGrid.PlacedItem pi : player.getInventoryGrid().getItems()) {
                sellableItems.add(pi.item());
            }
        }
        float rightX = px + 556f;
        float rightW = PANEL_W - 576f;
        float sRowH = 38f;
        for (int i = 0; i < sellableItems.size() && i < 10; i++) {
            sellRects.add(new Rectangle(rightX, topY - (i + 1) * sRowH - i * 4f, rightW, sRowH));
        }
    }

    public boolean isPointInside(float sx, float sy) {
        return panelRect.contains(sx, sy);
    }

    public boolean handleLeftClick(float sx, float sy, Player player, LootService lootService, GameAssets assets) {
        computeLayout(player);
        if (closeBtnRect.contains(sx, sy)) {
            closeRequested = true;
            assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
            return true;
        }
        if (!panelRect.contains(sx, sy)) return false;

        if (activeVendor == VendorKind.JOSE_BLACKSMITH && refreshBtnRect.contains(sx, sy)) {
            if (player.spendGold(15)) {
                restockJose(player, lootService);
                statusBanner = "Estoque do Ferreiro renovado (-15 Ouro)!";
                assets.getSounds().play(assets.getSounds().getGemSocket(), 0.6f);
            } else {
                statusBanner = "Ouro insuficiente para renovar estoque (precisa 15g).";
            }
            return true;
        }

        List<ShopOffer> stock = currentStock();
        for (int i = 0; i < offerRects.size() && i < stock.size(); i++) {
            if (offerRects.get(i).contains(sx, sy)) {
                ShopOffer offer = stock.get(i);
                if (player.getGold() < offer.goldPrice()) {
                    statusBanner = "Ouro insuficiente! Precisa de " + offer.goldPrice() + " Ouro.";
                    return true;
                }
                Item toGive = offer.infiniteStock() ? cloneTemplateItem(offer.item(), lootService) : offer.item();
                if (!player.getInventoryGrid().autoAdd(toGive)) {
                    statusBanner = "Inventario cheio! Libere espaco ou guarde no Bau (Stash).";
                    return true;
                }
                player.spendGold(offer.goldPrice());
                if (!offer.infiniteStock()) {
                    stock.remove(i);
                }
                statusBanner = "Comprou " + toGive.getName() + " por " + offer.goldPrice() + " Ouro!";
                assets.getSounds().play(assets.getSounds().getGemSocket(), 0.7f);
                return true;
            }
        }

        for (int i = 0; i < sellRects.size() && i < sellableItems.size(); i++) {
            if (sellRects.get(i).contains(sx, sy)) {
                Item item = sellableItems.get(i);
                int value = lootService.estimateSellValueGold(item);
                if (player.getInventoryGrid().remove(item)) {
                    player.addGold(value);
                    statusBanner = "Vendeu " + item.getName() + " por +" + value + " Ouro!";
                    assets.getSounds().play(assets.getSounds().getLootPickup(), 0.65f);
                }
                return true;
            }
        }
        return true;
    }

    private Item cloneTemplateItem(Item template, LootService lootService) {
        if (template.getEssenceStoneId() != null) {
            return lootService.createEssenceStone(template.getEssenceStoneId());
        }
        if ("Scroll of Portal".equals(template.getName())) {
            return lootService.createPortalScroll();
        }
        if ("Corruption Stone".equals(template.getName())) {
            return lootService.createCorruptionStone();
        }
        String desc = (template.getAffixes() != null && !template.getAffixes().isEmpty())
                ? template.getAffixes().get(0) : "Currency item";
        return lootService.createCurrency(template.getName(), desc);
    }

    public void render(SpriteBatch batch, GameAssets assets, Player player, LootService lootService, float mx, float my) {
        computeLayout(player);

        drawBox(batch, assets, panelRect.x, panelRect.y, panelRect.width, panelRect.height,
                new Color(0.050f, 0.046f, 0.054f, 0.975f), new Color(0.76f, 0.60f, 0.32f, 0.96f), 2.2f);

        BitmapFont heading = assets.getHeadingFont();
        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        heading.setColor(0.98f, 0.85f, 0.48f, 1f);
        heading.draw(batch, activeVendor.title, panelRect.x + 20f, panelRect.y + PANEL_H - 16f);
        small.setColor(0.78f, 0.75f, 0.68f, 1f);
        small.draw(batch, activeVendor.subtitle, panelRect.x + 20f, panelRect.y + PANEL_H - 46f);

        // Player Gold readout
        String gTxt = "SEU OURO: " + player.getGold() + "g";
        layout.setText(ui, gTxt);
        ui.setColor(1f, 0.88f, 0.36f, 1f);
        ui.draw(batch, gTxt, panelRect.x + PANEL_W - layout.width - 54f, panelRect.y + PANEL_H - 22f);

        // Close [X]
        boolean hovClose = closeBtnRect.contains(mx, my);
        drawBox(batch, assets, closeBtnRect.x, closeBtnRect.y, closeBtnRect.width, closeBtnRect.height,
                hovClose ? new Color(0.45f, 0.12f, 0.12f, 0.96f) : new Color(0.14f, 0.08f, 0.08f, 0.95f),
                new Color(0.86f, 0.52f, 0.38f, 1f), 1.4f);
        small.setColor(Color.WHITE);
        small.draw(batch, "X", closeBtnRect.x + 9f, closeBtnRect.y + 19f);

        // Column headers
        ui.setColor(0.95f, 0.82f, 0.48f, 1f);
        ui.draw(batch, "LOJA — CLIQUE PARA COMPRAR", panelRect.x + 20f, panelRect.y + PANEL_H - 92f);
        ui.setColor(0.54f, 0.88f, 0.98f, 1f);
        ui.draw(batch, "VENDER DO INVENTARIO", panelRect.x + 556f, panelRect.y + PANEL_H - 92f);

        // Left: Shop Stock
        List<ShopOffer> stock = currentStock();
        Item hoveredItem = null;
        for (int i = 0; i < offerRects.size() && i < stock.size(); i++) {
            Rectangle r = offerRects.get(i);
            ShopOffer offer = stock.get(i);
            Item it = offer.item();
            boolean canAfford = player.getGold() >= offer.goldPrice();
            boolean hov = r.contains(mx, my);
            if (hov) hoveredItem = it;

            drawBox(batch, assets, r.x, r.y, r.width, r.height,
                    hov ? new Color(0.18f, 0.14f, 0.09f, 0.97f) : new Color(0.08f, 0.075f, 0.085f, 0.95f),
                    canAfford ? it.getRarity().getTextColor() : new Color(0.35f, 0.28f, 0.28f, 0.8f), hov ? 1.8f : 1.2f);

            Texture tex = assets.getItemIcon(it.getIconKey());
            if (tex != null) {
                batch.setColor(Color.WHITE);
                batch.draw(tex, r.x + 6f, r.y + 6f, 42f, 42f);
            }

            small.setColor(it.getRarity().getTextColor());
            String nm = it.getName();
            if (nm.length() > 24) nm = nm.substring(0, 24);
            small.draw(batch, nm, r.x + 54f, r.y + r.height - 6f);

            small.setColor(0.76f, 0.74f, 0.68f, 0.95f);
            int sockCount = it.getSockets() != null ? it.getSockets().size() : 0;
            String sub = it.getBaseType() + (sockCount > 0 ? (" • " + sockCount + "S") : "");
            if (sub.length() > 26) sub = sub.substring(0, 26);
            small.draw(batch, sub, r.x + 54f, r.y + 28f);

            small.setColor(canAfford ? new Color(1f, 0.88f, 0.36f, 1f) : new Color(0.96f, 0.38f, 0.34f, 1f));
            small.draw(batch, offer.goldPrice() + " Ouro", r.x + 54f, r.y + 13f);
        }

        // Right: Sell from Inventory
        if (sellableItems.isEmpty()) {
            small.setColor(0.62f, 0.60f, 0.56f, 1f);
            small.draw(batch, "Seu inventario esta vazio.", panelRect.x + 556f, panelRect.y + PANEL_H - 134f);
        } else {
            for (int i = 0; i < sellRects.size() && i < sellableItems.size(); i++) {
                Rectangle r = sellRects.get(i);
                Item it = sellableItems.get(i);
                int val = lootService.estimateSellValueGold(it);
                boolean hov = r.contains(mx, my);
                if (hov) hoveredItem = it;
                drawBox(batch, assets, r.x, r.y, r.width, r.height,
                        hov ? new Color(0.22f, 0.14f, 0.08f, 0.96f) : new Color(0.075f, 0.072f, 0.082f, 0.94f),
                        hov ? new Color(1f, 0.84f, 0.36f, 1f) : new Color(0.38f, 0.34f, 0.28f, 0.85f), 1.2f);
                Texture tex = assets.getItemIcon(it.getIconKey());
                if (tex != null) {
                    batch.setColor(Color.WHITE);
                    batch.draw(tex, r.x + 5f, r.y + 4f, 30f, 30f);
                }
                small.setColor(it.getRarity().getTextColor());
                String nm = it.getName() + (it.getStackCount() > 1 ? " x" + it.getStackCount() : "");
                if (nm.length() > 22) nm = nm.substring(0, 22);
                small.draw(batch, nm, r.x + 40f, r.y + 25f);
                String pTxt = "+" + val + "g";
                layout.setText(small, pTxt);
                small.setColor(0.46f, 0.96f, 0.62f, 1f);
                small.draw(batch, pTxt, r.x + r.width - layout.width - 8f, r.y + 25f);
            }
        }

        // Refresh button for José
        if (activeVendor == VendorKind.JOSE_BLACKSMITH) {
            boolean hovRef = refreshBtnRect.contains(mx, my);
            drawBox(batch, assets, refreshBtnRect.x, refreshBtnRect.y, refreshBtnRect.width, refreshBtnRect.height,
                    hovRef ? new Color(0.24f, 0.17f, 0.08f, 0.96f) : new Color(0.11f, 0.09f, 0.07f, 0.94f),
                    new Color(0.92f, 0.76f, 0.38f, 0.95f), 1.4f);
            small.setColor(1f, 0.90f, 0.56f, 1f);
            small.draw(batch, "RENOVAR FORJA (15 Ouro)", refreshBtnRect.x + 18f, refreshBtnRect.y + 20f);
        }

        if (!statusBanner.isEmpty()) {
            small.setColor(0.46f, 0.96f, 0.78f, 1f);
            small.draw(batch, statusBanner, panelRect.x + 260f, panelRect.y + 34f);
        }

        // Compact hover tooltip for inspected shop/sell item
        if (hoveredItem != null) {
            List<String> lines = new ArrayList<>();
            lines.add(hoveredItem.getName() + "  (" + hoveredItem.getBaseType() + ")");
            if (hoveredItem.getAffixes() != null) {
                for (int k = 0; k < Math.min(4, hoveredItem.getAffixes().size()); k++) {
                    lines.add(hoveredItem.getAffixes().get(k));
                }
            }
            float tw = 340f;
            float th = 20f + lines.size() * 18f;
            float tx = Math.min(Gdx.graphics.getWidth() - tw - 12f, mx + 16f);
            float ty = Math.max(12f, my - th - 10f);
            drawBox(batch, assets, tx, ty, tw, th,
                    new Color(0.04f, 0.04f, 0.055f, 0.98f), hoveredItem.getRarity().getTextColor(), 1.6f);
            for (int k = 0; k < lines.size(); k++) {
                small.setColor(k == 0 ? hoveredItem.getRarity().getTextColor() : new Color(0.86f, 0.88f, 0.94f, 1f));
                String l = lines.get(k);
                if (l.length() > 46) l = l.substring(0, 46);
                small.draw(batch, l, tx + 10f, ty + th - 12f - k * 18f);
            }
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
