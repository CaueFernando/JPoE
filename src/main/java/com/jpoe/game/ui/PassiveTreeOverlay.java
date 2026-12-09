package com.jpoe.game.ui;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Rectangle;
import com.jpoe.domain.CharacterClass;
import com.jpoe.domain.GemColor;
import com.jpoe.domain.PassiveNode;
import com.jpoe.domain.PassiveNodeType;
import com.jpoe.engine.modifier.Modifier;
import com.jpoe.engine.modifier.StatType;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.game.entity.Player;
import com.jpoe.service.PassiveTreeService;

import java.util.HashSet;
import java.util.Set;

/**
 * Interactive, Zoomable & Pannable Path of Exile Passive Skill Tree overlay toggled with [P].
 * Renders the 600+ node constellation smoothly with viewport culling, click-drag panning,
 * keyboard/button/scroll zoom, glowing allocation paths, Notables, Keystones, and Respec!
 */
public class PassiveTreeOverlay {

    private final GlyphLayout layout = new GlyphLayout();
    private final Rectangle respecBtn = new Rectangle();
    private final Rectangle centerBtn = new Rectangle();
    private final Rectangle zoomInBtn = new Rectangle();
    private final Rectangle zoomOutBtn = new Rectangle();
    private final Rectangle closeBtn = new Rectangle();

    // Camera pan & zoom state for navigating the 649-node constellation
    private float panX = 0f;
    private float panY = 0f;
    private float zoom = 0.85f;
    private boolean dragging = false;
    private float lastDragX;
    private float lastDragY;
    private boolean draggedDistance = false;

    public void adjustZoom(float delta) {
        zoom = MathUtils.clamp(zoom + delta, 0.22f, 2.0f);
    }

    public void resetView() {
        panX = 0f;
        panY = 0f;
        zoom = 0.85f;
    }

    /** Centers the Passive Tree camera directly on the active character class's starting node! */
    public void centerOnPlayer(Player player, PassiveTreeService treeService) {
        zoom = 0.85f;
        if (player == null || treeService == null) {
            panX = 0f;
            panY = 0f;
            return;
        }
        String startId = player.getCharacterClass() != null
                ? player.getCharacterClass().getStartPassiveNodeId()
                : PassiveTreeService.START_NODE_ID;
        PassiveNode startNode = treeService.getNode(startId);
        if (startNode != null) {
            float unitSpan = 340f * zoom;
            panX = -startNode.getNx() * unitSpan;
            panY = -startNode.getNy() * unitSpan;
        } else {
            panX = 0f;
            panY = 0f;
        }
    }

    public boolean handleClick(float screenX, float screenY, Player player, PassiveTreeService treeService, GameAssets assets) {
        if (draggedDistance) {
            draggedDistance = false;
            return true;
        }
        if (closeBtn.contains(screenX, screenY)) {
            return false; // signals caller to close overlay
        }
        if (centerBtn.contains(screenX, screenY)) {
            centerOnPlayer(player, treeService);
            assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
            return true;
        }
        if (zoomInBtn.contains(screenX, screenY)) {
            adjustZoom(0.18f);
            return true;
        }
        if (zoomOutBtn.contains(screenX, screenY)) {
            adjustZoom(-0.18f);
            return true;
        }
        if (respecBtn.contains(screenX, screenY)) {
            if (player.respecAllPassives(treeService)) {
                assets.getSounds().play(assets.getSounds().getLootPickup(), 0.60f);
            }
            return true;
        }

        float sw = Gdx.graphics.getWidth();
        float sh = Gdx.graphics.getHeight();
        float cx = sw * 0.5f + panX;
        float cy = sh * 0.52f + panY;
        float unitSpan = 340f * zoom;

        for (PassiveNode node : treeService.getAllNodes()) {
            float nx = cx + node.getNx() * unitSpan;
            float ny = cy + node.getNy() * unitSpan;
            float r = nodeRadius(node.getType()) * MathUtils.clamp(zoom, 0.55f, 1.35f) + 6f;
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

    private void updatePanAndZoomControls(float mouseX, float mouseY) {
        // Keyboard pan & zoom shortcuts (+/-/WASD/Arrows)
        float dt = Gdx.graphics.getDeltaTime();
        float panSpeed = 480f * dt;
        if (Gdx.input.isKeyPressed(Input.Keys.LEFT) || Gdx.input.isKeyPressed(Input.Keys.A)) panX += panSpeed;
        if (Gdx.input.isKeyPressed(Input.Keys.RIGHT) || Gdx.input.isKeyPressed(Input.Keys.D)) panX -= panSpeed;
        if (Gdx.input.isKeyPressed(Input.Keys.UP) || Gdx.input.isKeyPressed(Input.Keys.W)) panY -= panSpeed;
        if (Gdx.input.isKeyPressed(Input.Keys.DOWN) || Gdx.input.isKeyPressed(Input.Keys.S)) panY += panSpeed;
        if (Gdx.input.isKeyJustPressed(Input.Keys.PLUS) || Gdx.input.isKeyJustPressed(Input.Keys.EQUALS)) adjustZoom(0.16f);
        if (Gdx.input.isKeyJustPressed(Input.Keys.MINUS)) adjustZoom(-0.16f);

        // Right-click OR middle-click OR left-drag panning across the 649-node constellation!
        boolean dragHeld = Gdx.input.isButtonPressed(Input.Buttons.RIGHT) || Gdx.input.isButtonPressed(Input.Buttons.MIDDLE);
        if (dragHeld) {
            if (!dragging) {
                dragging = true;
                lastDragX = mouseX;
                lastDragY = mouseY;
                draggedDistance = false;
            } else {
                float dx = mouseX - lastDragX;
                float dy = mouseY - lastDragY;
                if (Math.abs(dx) > 1f || Math.abs(dy) > 1f) {
                    panX = MathUtils.clamp(panX + dx, -1800f, 1800f);
                    panY = MathUtils.clamp(panY + dy, -1800f, 1800f);
                    draggedDistance = true;
                }
                lastDragX = mouseX;
                lastDragY = mouseY;
            }
        } else {
            dragging = false;
        }
    }

    public void render(SpriteBatch batch, ShapeRenderer shapes, GameAssets assets,
                       Player player, PassiveTreeService treeService,
                       float mouseX, float mouseY, float stateTime) {

        updatePanAndZoomControls(mouseX, mouseY);

        float sw = Gdx.graphics.getWidth();
        float sh = Gdx.graphics.getHeight();
        float margin = 32f;
        float panelX = margin;
        float panelY = margin + 10f;
        float panelW = sw - margin * 2f;
        float panelH = sh - margin * 2f - 10f;

        float cx = sw * 0.5f + panX;
        float cy = sh * 0.52f + panY;
        float unitSpan = 340f * zoom;
        float nodeScale = MathUtils.clamp(zoom, 0.45f, 1.30f);

        float btnY = panelY + panelH - 50f;
        closeBtn.set(panelX + panelW - 92f, btnY, 76f, 32f);
        respecBtn.set(closeBtn.x - 116f, btnY, 108f, 32f);
        centerBtn.set(respecBtn.x - 92f, btnY, 84f, 32f);
        zoomInBtn.set(centerBtn.x - 38f, btnY, 32f, 32f);
        zoomOutBtn.set(zoomInBtn.x - 36f, btnY, 32f, 32f);

        float clipLeft = panelX + 12f;
        float clipRight = panelX + panelW - 12f;
        float clipBottom = panelY + 64f;
        float clipTop = panelY + panelH - 68f;

        // Dark cosmic backdrop
        drawBox(batch, assets, panelX, panelY, panelW, panelH,
                new Color(0.032f, 0.032f, 0.045f, 0.96f), new Color(0.64f, 0.52f, 0.30f, 0.96f), 2f);

        // Subtle warm center constellation glow
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        batch.setColor(0.55f, 0.28f, 0.12f, 0.14f);
        float glowSz = 560f * zoom;
        batch.draw(assets.getSoftGlowTex(), cx - glowSz * 0.5f, cy - glowSz * 0.5f, glowSz, glowSz);
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);

        // Determine hovered visible node
        PassiveNode hoveredNode = null;
        for (PassiveNode node : treeService.getAllNodes()) {
            float nx = cx + node.getNx() * unitSpan;
            float ny = cy + node.getNy() * unitSpan;
            if (nx < clipLeft || nx > clipRight || ny < clipBottom || ny > clipTop) continue;
            float r = nodeRadius(node.getType()) * nodeScale + 6f;
            float dx = mouseX - nx;
            float dy = mouseY - ny;
            if (dx * dx + dy * dy <= r * r) {
                hoveredNode = node;
            }
        }

        // Switch to ShapeRenderer for crisp graph edges and node circles (with viewport culling!)
        batch.end();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.setProjectionMatrix(batch.getProjectionMatrix());

        // 1. Edges between connected nodes
        Set<String> drawnEdges = new HashSet<>();
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        for (PassiveNode a : treeService.getAllNodes()) {
            float ax = cx + a.getNx() * unitSpan;
            float ay = cy + a.getNy() * unitSpan;
            boolean aIn = ax >= clipLeft - 80f && ax <= clipRight + 80f && ay >= clipBottom - 80f && ay <= clipTop + 80f;
            for (String bId : a.getNeighbors()) {
                String edgeKey = a.getId().compareTo(bId) < 0 ? a.getId() + "|" + bId : bId + "|" + a.getId();
                if (!drawnEdges.add(edgeKey)) continue;
                PassiveNode b = treeService.getNode(bId);
                if (b == null) continue;
                float bx = cx + b.getNx() * unitSpan;
                float by = cy + b.getNy() * unitSpan;
                boolean bIn = bx >= clipLeft - 80f && bx <= clipRight + 80f && by >= clipBottom - 80f && by <= clipTop + 80f;
                if (!aIn && !bIn) continue;

                // Keep segments strictly inside canvas band
                if ((ax < clipLeft && bx < clipLeft) || (ax > clipRight && bx > clipRight)
                        || (ay < clipBottom && by < clipBottom) || (ay > clipTop && by > clipTop)) continue;

                boolean aAlloc = player.hasPassive(a.getId());
                boolean bAlloc = player.hasPassive(b.getId());
                if (aAlloc && bAlloc) {
                    shapes.setColor(0.95f, 0.76f, 0.28f, 0.96f);
                    shapes.rectLine(ax, ay, bx, by, Math.max(2f, 3.8f * nodeScale));
                } else if ((aAlloc || bAlloc) && player.getUnspentPassivePoints() > 0) {
                    float pulse = 0.55f + 0.35f * MathUtils.sin(stateTime * 4.5f);
                    shapes.setColor(0.32f, 0.78f, 0.74f, pulse);
                    shapes.rectLine(ax, ay, bx, by, Math.max(1.6f, 2.5f * nodeScale));
                } else {
                    shapes.setColor(0.28f, 0.27f, 0.32f, 0.65f);
                    shapes.rectLine(ax, ay, bx, by, Math.max(1.2f, 1.8f * nodeScale));
                }
            }
        }

        // 2. Visible Node fills & borders
        for (PassiveNode node : treeService.getAllNodes()) {
            float nx = cx + node.getNx() * unitSpan;
            float ny = cy + node.getNy() * unitSpan;
            if (nx < clipLeft || nx > clipRight || ny < clipBottom || ny > clipTop) continue;

            float r = nodeRadius(node.getType()) * nodeScale;
            boolean alloc = player.hasPassive(node.getId());
            boolean avail = treeService.canAllocate(node.getId(), player.getAllocatedPassives(), player.getUnspentPassivePoints());
            boolean hov = node == hoveredNode;

            if (avail) {
                float pulse = 1.0f + 0.16f * MathUtils.sin(stateTime * 5.2f + nx);
                shapes.setColor(0.22f, 0.85f, 0.78f, 0.34f);
                shapes.circle(nx, ny, (r + 6f) * pulse, 20);
            } else if (alloc) {
                shapes.setColor(0.96f, 0.72f, 0.20f, 0.24f);
                shapes.circle(nx, ny, r + 5f, 20);
            }

            Color rim = alloc
                    ? new Color(0.98f, 0.80f, 0.30f, 1f)
                    : (avail ? new Color(0.38f, 0.90f, 0.84f, 1f)
                    : (hov ? Color.WHITE : new Color(0.40f, 0.38f, 0.36f, 1f)));
            shapes.setColor(rim);
            shapes.circle(nx, ny, r + (hov ? 3f : 2f), 20);

            Color core = switch (node.getType()) {
                case START -> {
                    if (PassiveTreeService.SECRETO_START_NODE_ID.equals(node.getId())) {
                        yield new Color(0.14f, 0.72f, 0.34f, 1f); // Verde — Secreto (DEX)
                    } else if (PassiveTreeService.MACUMBEIRA_START_NODE_ID.equals(node.getId())) {
                        yield new Color(0.18f, 0.44f, 0.90f, 1f); // Azul — Macumbeira (INT)
                    }
                    yield new Color(0.76f, 0.18f, 0.14f, 1f);     // Vermelho — Pedreiro (STR)
                }
                case KEYSTONE -> alloc ? new Color(0.84f, 0.26f, 0.12f, 1f) : new Color(0.24f, 0.13f, 0.11f, 1f);
                case NOTABLE -> alloc ? new Color(0.68f, 0.44f, 0.12f, 1f) : new Color(0.16f, 0.14f, 0.17f, 1f);
                case SMALL -> alloc ? new Color(0.46f, 0.30f, 0.12f, 1f) : new Color(0.10f, 0.10f, 0.12f, 1f);
            };
            shapes.setColor(core);
            shapes.circle(nx, ny, Math.max(2f, r - 1.2f), 20);

            if (node.getType() == PassiveNodeType.KEYSTONE || node.getType() == PassiveNodeType.NOTABLE || alloc) {
                shapes.setColor(alloc ? new Color(1f, 0.92f, 0.56f, 0.95f) : new Color(0.55f, 0.48f, 0.36f, 0.65f));
                shapes.circle(nx, ny, Math.max(1.5f, r * 0.34f), 14);
            }
        }
        shapes.end();

        // Resume SpriteBatch for attribute medallions, class portraits, labels, header, controls & tooltip
        batch.begin();

        // Draw ornate STR / DEX / INT medallions on attribute small passives + Class Portraits on the 3 START nodes!
        for (PassiveNode node : treeService.getAllNodes()) {
            float nx = cx + node.getNx() * unitSpan;
            float ny = cy + node.getNy() * unitSpan;
            if (nx < clipLeft || nx > clipRight || ny < clipBottom || ny > clipTop) continue;

            float r = nodeRadius(node.getType()) * nodeScale;
            boolean alloc = player.hasPassive(node.getId());
            boolean avail = treeService.canAllocate(node.getId(), player.getAllocatedPassives(), player.getUnspentPassivePoints());

            if (node.getType() == PassiveNodeType.START) {
                CharacterClass startCls = PassiveTreeService.SECRETO_START_NODE_ID.equals(node.getId())
                        ? CharacterClass.SECRETO
                        : (PassiveTreeService.MACUMBEIRA_START_NODE_ID.equals(node.getId())
                        ? CharacterClass.MACUMBEIRA : CharacterClass.PEDREIRO);
                Texture portrait = assets.getClassPortrait(startCls);
                if (portrait != null) {
                    float sz = r * 1.92f;
                    batch.setColor(alloc ? Color.WHITE : new Color(0.75f, 0.75f, 0.75f, 0.92f));
                    batch.draw(portrait, nx - sz * 0.5f, ny - sz * 0.5f, sz, sz);
                    batch.setColor(Color.WHITE);
                }
            } else if (node.getType() == PassiveNodeType.SMALL && r >= 5.5f) {
                GemColor attrColor = detectAttributeMedallionColor(node);
                if (attrColor != null) {
                    Texture med = assets.getPassiveAttributeIcon(attrColor);
                    if (med != null) {
                        float sz = r * 2.45f;
                        if (alloc) {
                            batch.setColor(1f, 1f, 1f, 1f);
                        } else if (avail) {
                            batch.setColor(0.88f, 0.96f, 1f, 0.96f);
                        } else {
                            batch.setColor(0.54f, 0.54f, 0.58f, 0.88f);
                        }
                        batch.draw(med, nx - sz * 0.5f, ny - sz * 0.5f, sz, sz);
                        batch.setColor(Color.WHITE);
                    }
                }
            }
        }

        BitmapFont heading = assets.getHeadingFont();
        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        // Mask top header strip cleanly so zoomed nodes never bleed over buttons
        batch.setColor(0.032f, 0.032f, 0.045f, 0.96f);
        batch.draw(assets.getWhitePixel(), panelX + 2f, clipTop, panelW - 4f, (panelY + panelH) - clipTop - 2f);
        batch.draw(assets.getWhitePixel(), panelX + 2f, panelY + 2f, panelW - 4f, clipBottom - panelY - 2f);
        batch.setColor(Color.WHITE);

        heading.setColor(0.95f, 0.82f, 0.48f, 1f);
        String clsName = player.getCharacterClass() != null ? player.getCharacterClass().getDisplayName().toUpperCase() : "PEDREIRO";
        heading.draw(batch, "PASSIVE SKILL TREE — " + clsName + "  (" + treeService.getAllocatableNodeCount() + " NODES)",
                panelX + 22f, panelY + panelH - 18f);

        Color ptsColor = player.getUnspentPassivePoints() > 0
                ? new Color(0.32f, 0.95f, 0.84f, 1f)
                : new Color(0.70f, 0.68f, 0.62f, 1f);
        ui.setColor(ptsColor);
        ui.draw(batch, String.format("Points: %d   |   Zoom: %.0f%%   |   Right-Drag / WASD: Pan   |   +/-: Zoom",
                player.getUnspentPassivePoints(), zoom * 100f), panelX + 22f, panelY + panelH - 46f);

        drawBtn(batch, assets, small, zoomOutBtn, "-", mouseX, mouseY);
        drawBtn(batch, assets, small, zoomInBtn, "+", mouseX, mouseY);
        drawBtn(batch, assets, small, centerBtn, "CENTER", mouseX, mouseY);
        drawBtn(batch, assets, small, respecBtn, "RESPEC ALL", mouseX, mouseY);
        drawBtn(batch, assets, small, closeBtn, "CLOSE [P]", mouseX, mouseY);

        // Keystone & Notable titles directly on canvas (scales cleanly with zoom!)
        for (PassiveNode node : treeService.getAllNodes()) {
            if (node.getType() == PassiveNodeType.SMALL) continue;
            if (node.getType() == PassiveNodeType.NOTABLE && zoom < 0.55f) continue;
            float nx = cx + node.getNx() * unitSpan;
            float ny = cy + node.getNy() * unitSpan;
            if (nx < clipLeft + 24f || nx > clipRight - 24f || ny < clipBottom + 18f || ny > clipTop - 14f) continue;
            float r = nodeRadius(node.getType()) * nodeScale;
            Color labelCol = switch (node.getType()) {
                case KEYSTONE -> new Color(1f, 0.78f, 0.36f, 1f);
                case NOTABLE -> new Color(0.92f, 0.86f, 0.68f, 0.92f);
                default -> new Color(0.95f, 0.62f, 0.52f, 1f);
            };
            drawCentered(batch, small, node.getName(), nx, ny - r - 6f, labelCol);
        }

        // Bottom live stats summary bar
        float stripH = 42f;
        drawBox(batch, assets, panelX + 18f, panelY + 12f, panelW - 36f, stripH,
                new Color(0.07f, 0.065f, 0.07f, 0.96f), new Color(0.44f, 0.38f, 0.26f, 0.9f), 1.2f);
        String stats = String.format(
                "Life: %.0f  |  ES: %.0f  |  Mana: %s  |  Armour: %.0f  |  Ev: %.0f  |  Crit: %.0f%% (x%.2f)  |  Move: %.0f  |  Aura: x%.2f",
                player.getMaxLife(),
                player.getMaxEnergyShield(),
                player.getPassives().bloodMagic() ? "BLOOD MAGIC" : String.format("%.0f", player.getMaxMana()),
                player.getTotalArmor(),
                player.getTotalEvasion(),
                player.getTotalCritChance() * 100f,
                player.getTotalCritMultiplier(),
                player.getTotalMoveSpeed(),
                player.getAuraEffectMultiplier()
        );
        drawCentered(batch, small, stats, sw * 0.5f, panelY + 38f, new Color(0.90f, 0.86f, 0.74f, 1f));

        if (hoveredNode != null) {
            renderNodeTooltip(batch, assets, hoveredNode, player, treeService, mouseX, mouseY);
        }
        batch.setColor(Color.WHITE);
    }

    private void drawBtn(SpriteBatch batch, GameAssets assets, BitmapFont small, Rectangle rect, String text, float mx, float my) {
        boolean hov = rect.contains(mx, my);
        drawBox(batch, assets, rect.x, rect.y, rect.width, rect.height,
                hov ? new Color(0.26f, 0.18f, 0.11f, 0.96f) : new Color(0.11f, 0.10f, 0.10f, 0.94f),
                hov ? new Color(0.94f, 0.78f, 0.42f, 1f) : new Color(0.62f, 0.52f, 0.34f, 1f), 1.4f);
        drawCentered(batch, small, text, rect.x + rect.width * 0.5f, rect.y + 21f, Color.WHITE);
    }

    private void renderNodeTooltip(SpriteBatch batch, GameAssets assets, PassiveNode node,
                                   Player player, PassiveTreeService treeService, float mx, float my) {
        float w = 345f;
        float lineH = 20f;
        float h = 84f + node.getDescriptionLines().size() * lineH;
        float x = Math.min(Gdx.graphics.getWidth() - w - 18f, mx + 20f);
        float y = Math.max(70f, Math.min(Gdx.graphics.getHeight() - h - 18f, my - h * 0.5f));

        Color accent = switch (node.getType()) {
            case KEYSTONE -> new Color(0.98f, 0.62f, 0.24f, 1f);
            case NOTABLE -> new Color(0.94f, 0.82f, 0.44f, 1f);
            case START -> new Color(0.92f, 0.34f, 0.30f, 1f);
            default -> new Color(0.62f, 0.76f, 0.96f, 1f);
        };
        drawBox(batch, assets, x, y, w, h, new Color(0.04f, 0.04f, 0.055f, 0.97f), accent, 1.8f);

        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();
        ui.setColor(accent);
        ui.draw(batch, node.getName(), x + 14f, y + h - 12f);

        small.setColor(0.72f, 0.70f, 0.66f, 1f);
        small.draw(batch, node.getType().name() + "  •  Cluster: " + node.getCluster().replace('_', ' '),
                x + 14f, y + h - 34f);

        float cy = y + h - 56f;
        small.setColor(0.90f, 0.90f, 0.86f, 1f);
        for (String line : node.getDescriptionLines()) {
            small.draw(batch, line, x + 14f, cy);
            cy -= lineH;
        }

        boolean alloc = player.hasPassive(node.getId());
        boolean avail = treeService.canAllocate(node.getId(), player.getAllocatedPassives(), player.getUnspentPassivePoints());
        String status = alloc ? "Allocated" : (avail ? "Left-Click to Allocate (1 Point)" : "Requires connected allocated node");
        Color sCol = alloc ? new Color(0.96f, 0.80f, 0.34f, 1f)
                : (avail ? new Color(0.32f, 0.96f, 0.84f, 1f) : new Color(0.65f, 0.50f, 0.48f, 1f));
        small.setColor(sCol);
        small.draw(batch, status, x + 14f, y + 18f);
    }

    private GemColor detectAttributeMedallionColor(PassiveNode node) {
        if (node == null || node.getModifiers() == null || node.getModifiers().isEmpty()) return null;
        boolean hasStr = false, hasDex = false, hasInt = false;
        for (Modifier m : node.getModifiers()) {
            if (m.stat() == StatType.STRENGTH) hasStr = true;
            else if (m.stat() == StatType.DEXTERITY) hasDex = true;
            else if (m.stat() == StatType.INTELLIGENCE) hasInt = true;
        }
        // Pure attribute travel / boost nodes get the iconic STR / DEX / INT medallions!
        if (hasStr && !hasDex && !hasInt && node.getModifiers().size() <= 2) return GemColor.RED;
        if (hasDex && !hasStr && !hasInt && node.getModifiers().size() <= 2) return GemColor.GREEN;
        if (hasInt && !hasStr && !hasDex && node.getModifiers().size() <= 2) return GemColor.BLUE;
        return null;
    }

    private float nodeRadius(PassiveNodeType type) {
        return switch (type) {
            case START -> 22f;
            case KEYSTONE -> 20f;
            case NOTABLE -> 15f;
            case SMALL -> 10f;
        };
    }

    private void drawCentered(SpriteBatch batch, BitmapFont font, String text, float cx, float y, Color color) {
        font.setColor(color);
        layout.setText(font, text);
        font.draw(batch, text, cx - layout.width * 0.5f, y);
        font.setColor(Color.WHITE);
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
