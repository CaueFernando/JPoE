package com.jpoe.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.jpoe.domain.PassiveNode;
import com.jpoe.domain.PassiveNodeType;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.game.entity.Player;
import com.jpoe.service.PassiveTreeService;

import java.util.HashSet;
import java.util.Set;

/**
 * Interactive Path of Exile inspired Passive Skill Tree overlay toggled with [P].
 * Renders the constellation graph, glowing connections, Small/Notable/Keystone crests,
 * live stats strip, hover tooltips, and a Respec button.
 */
public class PassiveTreeOverlay {

    private final GlyphLayout layout = new GlyphLayout();
    private final Rectangle respecBtn = new Rectangle();
    private final Rectangle closeBtn = new Rectangle();

    public boolean handleClick(float screenX, float screenY, Player player, PassiveTreeService treeService, GameAssets assets) {
        if (closeBtn.contains(screenX, screenY)) {
            return false; // signals caller to close overlay
        }
        if (respecBtn.contains(screenX, screenY)) {
            if (player.respecAllPassives(treeService)) {
                assets.getSounds().play(assets.getSounds().getLootPickup(), 0.60f);
            }
            return true;
        }

        float sw = Gdx.graphics.getWidth();
        float sh = Gdx.graphics.getHeight();
        float cx = sw * 0.5f;
        float cy = sh * 0.52f;
        float spanX = Math.min(sw * 0.40f, 520f);
        float spanY = Math.min(sh * 0.34f, 275f);

        for (PassiveNode node : treeService.getAllNodes()) {
            float nx = cx + node.getNx() * spanX;
            float ny = cy + node.getNy() * spanY;
            float r = nodeRadius(node.getType()) + 6f;
            float dx = screenX - nx;
            float dy = screenY - ny;
            if (dx * dx + dy * dy <= r * r) {
                if (player.allocatePassive(node.getId(), treeService)) {
                    boolean keystone = node.getType() == PassiveNodeType.KEYSTONE;
                    assets.getSounds().play(
                            keystone ? assets.getSounds().getLevelUp() : assets.getSounds().getGemSocket(),
                            keystone ? 0.72f : 0.62f
                    );
                }
                return true;
            }
        }
        return true;
    }

    public void render(SpriteBatch batch, ShapeRenderer shapes, GameAssets assets,
                       Player player, PassiveTreeService treeService,
                       float mouseX, float mouseY, float stateTime) {

        float sw = Gdx.graphics.getWidth();
        float sh = Gdx.graphics.getHeight();
        float margin = 38f;
        float panelX = margin;
        float panelY = margin + 12f;
        float panelW = sw - margin * 2f;
        float panelH = sh - margin * 2f - 12f;

        float cx = sw * 0.5f;
        float cy = sh * 0.52f;
        float spanX = Math.min(sw * 0.40f, 520f);
        float spanY = Math.min(sh * 0.34f, 275f);

        respecBtn.set(panelX + panelW - 236f, panelY + panelH - 52f, 130f, 34f);
        closeBtn.set(panelX + panelW - 96f, panelY + panelH - 52f, 78f, 34f);

        // Dark cosmic backdrop
        drawBox(batch, assets, panelX, panelY, panelW, panelH,
                new Color(0.035f, 0.035f, 0.048f, 0.95f), new Color(0.64f, 0.52f, 0.30f, 0.96f), 2f);

        // Subtle warm center constellation glow
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.setColor(0.55f, 0.28f, 0.12f, 0.14f);
        batch.draw(assets.getSoftGlowTex(), cx - 340f, cy - 260f, 680f, 520f);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);

        // Determine hovered node
        PassiveNode hoveredNode = null;
        for (PassiveNode node : treeService.getAllNodes()) {
            float nx = cx + node.getNx() * spanX;
            float ny = cy + node.getNy() * spanY;
            float r = nodeRadius(node.getType()) + 6f;
            float dx = mouseX - nx;
            float dy = mouseY - ny;
            if (dx * dx + dy * dy <= r * r) {
                hoveredNode = node;
            }
        }

        // Switch to ShapeRenderer for crisp graph edges and node circles
        batch.end();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.setProjectionMatrix(batch.getProjectionMatrix());

        // 1. Edges between connected nodes
        Set<String> drawnEdges = new HashSet<>();
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        for (PassiveNode a : treeService.getAllNodes()) {
            float ax = cx + a.getNx() * spanX;
            float ay = cy + a.getNy() * spanY;
            for (String bId : a.getNeighbors()) {
                String edgeKey = a.getId().compareTo(bId) < 0 ? a.getId() + "|" + bId : bId + "|" + a.getId();
                if (!drawnEdges.add(edgeKey)) continue;
                PassiveNode b = treeService.getNode(bId);
                if (b == null) continue;
                float bx = cx + b.getNx() * spanX;
                float by = cy + b.getNy() * spanY;

                boolean aAlloc = player.hasPassive(a.getId());
                boolean bAlloc = player.hasPassive(b.getId());
                if (aAlloc && bAlloc) {
                    shapes.setColor(0.95f, 0.76f, 0.28f, 0.95f);
                    shapes.rectLine(ax, ay, bx, by, 4.2f);
                } else if ((aAlloc || bAlloc) && player.getUnspentPassivePoints() > 0) {
                    float pulse = 0.55f + 0.35f * MathUtils.sin(stateTime * 4.5f);
                    shapes.setColor(0.32f, 0.78f, 0.74f, pulse);
                    shapes.rectLine(ax, ay, bx, by, 2.8f);
                } else {
                    shapes.setColor(0.28f, 0.27f, 0.30f, 0.70f);
                    shapes.rectLine(ax, ay, bx, by, 2.0f);
                }
            }
        }

        // 2. Node fills & borders
        for (PassiveNode node : treeService.getAllNodes()) {
            float nx = cx + node.getNx() * spanX;
            float ny = cy + node.getNy() * spanY;
            float r = nodeRadius(node.getType());

            boolean alloc = player.hasPassive(node.getId());
            boolean avail = treeService.canAllocate(node.getId(), player.getAllocatedPassives(), player.getUnspentPassivePoints());
            boolean hov = node == hoveredNode;

            // Pulsing halo on available nodes
            if (avail) {
                float pulse = 1.0f + 0.16f * MathUtils.sin(stateTime * 5.2f + nx);
                shapes.setColor(0.22f, 0.85f, 0.78f, 0.34f);
                shapes.circle(nx, ny, (r + 8f) * pulse, 28);
            } else if (alloc) {
                shapes.setColor(0.96f, 0.72f, 0.20f, 0.24f);
                shapes.circle(nx, ny, r + 7f, 28);
            }

            // Outer ornate ring
            Color rim = alloc
                    ? new Color(0.98f, 0.80f, 0.30f, 1f)
                    : (avail ? new Color(0.38f, 0.90f, 0.84f, 1f)
                    : (hov ? Color.WHITE : new Color(0.40f, 0.38f, 0.36f, 1f)));
            shapes.setColor(rim);
            shapes.circle(nx, ny, r + (hov ? 3.5f : 2.5f), 28);

            // Inner core colored by tier & allocation
            Color core = switch (node.getType()) {
                case START -> new Color(0.76f, 0.18f, 0.14f, 1f);
                case KEYSTONE -> alloc ? new Color(0.84f, 0.26f, 0.12f, 1f) : new Color(0.18f, 0.11f, 0.10f, 1f);
                case NOTABLE -> alloc ? new Color(0.68f, 0.44f, 0.12f, 1f) : new Color(0.14f, 0.13f, 0.14f, 1f);
                case SMALL -> alloc ? new Color(0.46f, 0.30f, 0.12f, 1f) : new Color(0.10f, 0.10f, 0.12f, 1f);
            };
            shapes.setColor(core);
            shapes.circle(nx, ny, r - 1.5f, 28);

            // Inner gem dot for allocated / keystone nodes
            if (node.getType() == PassiveNodeType.KEYSTONE || node.getType() == PassiveNodeType.NOTABLE || alloc) {
                shapes.setColor(alloc ? new Color(1f, 0.92f, 0.56f, 0.95f) : new Color(0.55f, 0.48f, 0.36f, 0.65f));
                shapes.circle(nx, ny, r * 0.34f, 18);
            }
        }
        shapes.end();

        // Resume SpriteBatch for labels, header, live stats & tooltip
        batch.begin();

        BitmapFont heading = assets.getHeadingFont();
        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        // Header & Unspent Points badge
        heading.setColor(0.95f, 0.82f, 0.48f, 1f);
        heading.draw(batch, "PASSIVE SKILL TREE  —  MARAUDER", panelX + 24f, panelY + panelH - 22f);

        Color ptsColor = player.getUnspentPassivePoints() > 0
                ? new Color(0.32f, 0.95f, 0.84f, 1f)
                : new Color(0.70f, 0.68f, 0.62f, 1f);
        ui.setColor(ptsColor);
        ui.draw(batch, "Available Passive Points: " + player.getUnspentPassivePoints()
                + "   (Gain +1 on Level Up & +1 from Shipwreck Cache)", panelX + 24f, panelY + panelH - 52f);

        // Respec & Close buttons
        boolean hovRespec = respecBtn.contains(mouseX, mouseY);
        drawBox(batch, assets, respecBtn.x, respecBtn.y, respecBtn.width, respecBtn.height,
                hovRespec ? new Color(0.28f, 0.14f, 0.10f, 0.96f) : new Color(0.12f, 0.10f, 0.10f, 0.94f),
                new Color(0.75f, 0.58f, 0.32f, 1f), 1.4f);
        drawCentered(batch, small, "RESPEC ALL", respecBtn.x + respecBtn.width * 0.5f, respecBtn.y + 22f, Color.WHITE);

        boolean hovClose = closeBtn.contains(mouseX, mouseY);
        drawBox(batch, assets, closeBtn.x, closeBtn.y, closeBtn.width, closeBtn.height,
                hovClose ? new Color(0.24f, 0.22f, 0.20f, 0.96f) : new Color(0.11f, 0.10f, 0.10f, 0.94f),
                new Color(0.60f, 0.54f, 0.42f, 1f), 1.4f);
        drawCentered(batch, small, "CLOSE [P]", closeBtn.x + closeBtn.width * 0.5f, closeBtn.y + 22f, Color.WHITE);

        // Branch labels & Notable/Keystone titles directly on canvas
        for (PassiveNode node : treeService.getAllNodes()) {
            if (node.getType() == PassiveNodeType.SMALL) continue;
            float nx = cx + node.getNx() * spanX;
            float ny = cy + node.getNy() * spanY;
            float r = nodeRadius(node.getType());
            Color labelCol = switch (node.getType()) {
                case KEYSTONE -> new Color(1f, 0.78f, 0.36f, 1f);
                case NOTABLE -> new Color(0.92f, 0.86f, 0.68f, 1f);
                default -> new Color(0.95f, 0.62f, 0.52f, 1f);
            };
            drawCentered(batch, small, node.getName(), nx, ny - r - 10f, labelCol);
        }

        // Bottom live stats summary bar
        float stripH = 44f;
        drawBox(batch, assets, panelX + 18f, panelY + 14f, panelW - 36f, stripH,
                new Color(0.07f, 0.065f, 0.07f, 0.96f), new Color(0.44f, 0.38f, 0.26f, 0.9f), 1.2f);
        String stats = String.format(
                "Life: %.0f  |  Mana: %s  |  Armour: %.0f  |  +%.0f%% Phys  |  Crit: %.0f%% (x%.2f)  |  Move: %.0f  |  Leech: %.0f%%",
                player.getMaxLife(),
                player.getPassives().bloodMagic() ? "BLOOD MAGIC" : String.format("%.0f", player.getMaxMana()),
                player.getTotalArmor(),
                player.getIncreasedPhysicalDamage() * 100f,
                player.getTotalCritChance() * 100f,
                player.getTotalCritMultiplier(),
                player.getTotalMoveSpeed(),
                player.getLifeLeechPercent() * 100f
        );
        drawCentered(batch, small, stats, sw * 0.5f, panelY + 41f, new Color(0.90f, 0.86f, 0.74f, 1f));

        // Hover Tooltip
        if (hoveredNode != null) {
            renderNodeTooltip(batch, assets, hoveredNode, player, treeService, mouseX, mouseY);
        }

        batch.setColor(Color.WHITE);
    }

    private void renderNodeTooltip(SpriteBatch batch, GameAssets assets, PassiveNode node,
                                   Player player, PassiveTreeService treeService, float mx, float my) {
        boolean alloc = player.hasPassive(node.getId());
        boolean avail = treeService.canAllocate(node.getId(), player.getAllocatedPassives(), player.getUnspentPassivePoints());

        float w = 320f;
        float h = 82f + node.getDescriptionLines().size() * 21f;
        float x = Math.min(Gdx.graphics.getWidth() - w - 18f, mx + 22f);
        float y = Math.min(Gdx.graphics.getHeight() - h - 18f, Math.max(18f, my - h * 0.4f));

        Color border = switch (node.getType()) {
            case KEYSTONE -> new Color(1f, 0.72f, 0.22f, 1f);
            case NOTABLE -> new Color(0.92f, 0.80f, 0.44f, 1f);
            case START -> new Color(0.88f, 0.34f, 0.28f, 1f);
            case SMALL -> new Color(0.62f, 0.58f, 0.48f, 1f);
        };

        drawBox(batch, assets, x, y, w, h, new Color(0.04f, 0.04f, 0.055f, 0.97f), border, 1.8f);

        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        ui.setColor(border);
        ui.draw(batch, node.getName(), x + 12f, y + h - 14f);

        String tier = switch (node.getType()) {
            case KEYSTONE -> "Keystone Passive";
            case NOTABLE -> "Notable Passive";
            case START -> "Class Origin";
            case SMALL -> "Small Passive";
        };
        small.setColor(0.68f, 0.66f, 0.62f, 1f);
        small.draw(batch, tier, x + 12f, y + h - 34f);

        float ly = y + h - 56f;
        small.setColor(0.58f, 0.74f, 1f, 1f);
        for (String line : node.getDescriptionLines()) {
            small.draw(batch, line, x + 12f, ly);
            ly -= 21f;
        }

        String status = alloc ? "ALLOCATED"
                : (avail ? "CLICK TO ALLOCATE (1 Point)"
                : (player.getUnspentPassivePoints() <= 0 ? "No Passive Points Available" : "Connect an adjacent node first"));
        Color statusCol = alloc ? new Color(0.95f, 0.82f, 0.36f, 1f)
                : (avail ? new Color(0.32f, 0.96f, 0.84f, 1f) : new Color(0.62f, 0.52f, 0.50f, 1f));
        small.setColor(statusCol);
        small.draw(batch, status, x + 12f, y + 18f);
    }

    private float nodeRadius(PassiveNodeType type) {
        return switch (type) {
            case START -> 24f;
            case KEYSTONE -> 26f;
            case NOTABLE -> 19f;
            case SMALL -> 13f;
        };
    }

    private void drawCentered(SpriteBatch batch, BitmapFont font, String text, float cx, float y, Color color) {
        font.setColor(color);
        layout.setText(font, text);
        font.draw(batch, text, cx - layout.width * 0.5f, y);
        font.setColor(Color.WHITE);
    }

    private void drawBox(SpriteBatch batch, GameAssets assets, float x, float y, float w, float h,
                         Color bg, Color border, float bw) {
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
