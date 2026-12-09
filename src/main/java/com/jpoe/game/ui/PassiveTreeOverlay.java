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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Authentic Path of Exile-style Celestial Passive Skill Tree ([P]):
 * - Engraved concentric golden astrolabe rings, 3-sector STR/DEX/INT cosmic glow, starfield & Cluster Wheel halos
 * - Multi-ring ornate sockets for Small Passives, Notables, Keystones & Class Origins
 * - Multi-source shortest-path preview on hover + One-Click multi-node path allocation!
 * - Live Keyword Search Bar (highlights matching nodes across all 660+ passives with pulsing beacons)
 * - Smooth Right/Middle/Left-drag & WASD panning, scroll/button zoom, and quick sector jump buttons!
 */
public class PassiveTreeOverlay {

    private record ClusterHalo(String cluster, float cx, float cy, float radius) {}

    private final GlyphLayout layout = new GlyphLayout();
    private final Rectangle respecBtn = new Rectangle();
    private final Rectangle centerBtn = new Rectangle();
    private final Rectangle zoomInBtn = new Rectangle();
    private final Rectangle zoomOutBtn = new Rectangle();
    private final Rectangle closeBtn = new Rectangle();
    private final Rectangle searchBoxRect = new Rectangle();
    private final Rectangle searchClearRect = new Rectangle();
    private final Rectangle jumpPedRect = new Rectangle();
    private final Rectangle jumpSecRect = new Rectangle();
    private final Rectangle jumpMacRect = new Rectangle();

    private float panX = 0f;
    private float panY = 0f;
    private float zoom = 0.72f;
    private boolean dragging = false;
    private float lastDragX;
    private float lastDragY;
    private float dragAccum = 0f;
    private boolean draggedDistance = false;

    private final StringBuilder searchQuery = new StringBuilder();
    private boolean searchFocused = false;
    private List<ClusterHalo> cachedHalos = null;

    public void adjustZoom(float delta) {
        zoom = MathUtils.clamp(zoom + delta, 0.22f, 2.0f);
    }

    public void resetView() {
        panX = 0f;
        panY = 0f;
        zoom = 0.72f;
    }

    public boolean isSearchFocused() {
        return searchFocused;
    }

    /** Centers the Passive Tree camera directly on the active character class's starting node! */
    public void centerOnPlayer(Player player, PassiveTreeService treeService) {
        String startId = (player != null && player.getCharacterClass() != null)
                ? player.getCharacterClass().getStartPassiveNodeId()
                : PassiveTreeService.START_NODE_ID;
        centerOnNode(startId, treeService, 0.78f);
    }

    private void centerOnNode(String nodeId, PassiveTreeService treeService, float targetZoom) {
        zoom = targetZoom;
        PassiveNode target = treeService != null ? treeService.getNode(nodeId) : null;
        if (target != null) {
            float unitSpan = 340f * zoom;
            panX = -target.getNx() * unitSpan;
            panY = -target.getNy() * unitSpan;
        } else {
            panX = 0f;
            panY = 0f;
        }
    }

    private void ensureClusterHalos(PassiveTreeService treeService) {
        if (cachedHalos != null) return;
        Map<String, List<PassiveNode>> byCluster = new HashMap<>();
        for (PassiveNode n : treeService.getAllNodes()) {
            if (n.getCluster() == null || n.getCluster().startsWith("highway")) continue;
            byCluster.computeIfAbsent(n.getCluster(), k -> new ArrayList<>()).add(n);
        }
        List<ClusterHalo> list = new ArrayList<>();
        for (var e : byCluster.entrySet()) {
            List<PassiveNode> group = e.getValue();
            if (group.size() < 3) continue;
            float sx = 0f, sy = 0f;
            for (PassiveNode n : group) {
                sx += n.getNx();
                sy += n.getNy();
            }
            float cx = sx / group.size();
            float cy = sy / group.size();
            float maxR = 0.08f;
            for (PassiveNode n : group) {
                float d = (float) Math.hypot(n.getNx() - cx, n.getNy() - cy);
                if (d > maxR) maxR = d;
            }
            if (maxR <= 0.75f) {
                list.add(new ClusterHalo(e.getKey(), cx, cy, maxR + 0.04f));
            }
        }
        cachedHalos = list;
    }

    public boolean handleClick(float screenX, float screenY, Player player, PassiveTreeService treeService, GameAssets assets) {
        if (draggedDistance) {
            draggedDistance = false;
            return true;
        }
        if (closeBtn.contains(screenX, screenY)) {
            searchFocused = false;
            return false;
        }
        if (searchClearRect.contains(screenX, screenY) && searchQuery.length() > 0) {
            searchQuery.setLength(0);
            searchFocused = false;
            return true;
        }
        if (searchBoxRect.contains(screenX, screenY)) {
            searchFocused = true;
            return true;
        }
        searchFocused = false;

        if (centerBtn.contains(screenX, screenY)) {
            centerOnPlayer(player, treeService);
            assets.getSounds().play(assets.getSounds().getLootPickup(), 0.4f);
            return true;
        }
        if (jumpPedRect.contains(screenX, screenY)) {
            centerOnNode(PassiveTreeService.START_NODE_ID, treeService, 0.78f);
            return true;
        }
        if (jumpSecRect.contains(screenX, screenY)) {
            centerOnNode(PassiveTreeService.SECRETO_START_NODE_ID, treeService, 0.78f);
            return true;
        }
        if (jumpMacRect.contains(screenX, screenY)) {
            centerOnNode(PassiveTreeService.MACUMBEIRA_START_NODE_ID, treeService, 0.78f);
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
        float cy = sh * 0.50f + panY;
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
                } else if (!player.hasPassive(node.getId()) && player.getUnspentPassivePoints() > 0) {
                    // Authentic PoE One-Click Multi-Node Path Allocation!
                    List<String> path = treeService.findShortestPathFromAllocated(player.getAllocatedPassives(), node.getId());
                    if (!path.isEmpty() && path.size() <= player.getUnspentPassivePoints()) {
                        boolean allocatedAny = false;
                        for (String stepId : path) {
                            if (player.allocatePassive(stepId, treeService)) {
                                allocatedAny = true;
                            }
                        }
                        if (allocatedAny) {
                            boolean keystone = node.getType() == PassiveNodeType.KEYSTONE;
                            assets.getSounds().play(
                                    keystone ? assets.getSounds().getLevelUp() : assets.getSounds().getGemSocket(),
                                    keystone ? 0.75f : 0.65f
                            );
                        }
                    }
                }
                return true;
            }
        }
        return true;
    }

    private void pollSearchTyping() {
        if (!searchFocused) return;
        if (Gdx.input.isKeyJustPressed(Input.Keys.BACKSPACE) && searchQuery.length() > 0) {
            searchQuery.deleteCharAt(searchQuery.length() - 1);
            return;
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER) || Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) {
            searchFocused = false;
            return;
        }
        if (searchQuery.length() >= 22) return;
        for (int k = Input.Keys.A; k <= Input.Keys.Z; k++) {
            if (Gdx.input.isKeyJustPressed(k)) {
                searchQuery.append((char) ('a' + (k - Input.Keys.A)));
            }
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE) && searchQuery.length() > 0) {
            searchQuery.append(' ');
        }
    }

    private boolean matchesSearch(PassiveNode node, String q) {
        if (q == null || q.isBlank()) return false;
        if (node.getName() != null && node.getName().toLowerCase(Locale.ROOT).contains(q)) return true;
        if (node.getCluster() != null && node.getCluster().toLowerCase(Locale.ROOT).replace('_', ' ').contains(q)) return true;
        for (String line : node.getDescriptionLines()) {
            if (line != null && line.toLowerCase(Locale.ROOT).contains(q)) return true;
        }
        return false;
    }

    private void updatePanAndZoomControls(float mouseX, float mouseY) {
        pollSearchTyping();

        float dt = Gdx.graphics.getDeltaTime();
        float panSpeed = 520f * dt;
        if (!searchFocused) {
            if (Gdx.input.isKeyPressed(Input.Keys.LEFT) || Gdx.input.isKeyPressed(Input.Keys.A)) panX += panSpeed;
            if (Gdx.input.isKeyPressed(Input.Keys.RIGHT) || Gdx.input.isKeyPressed(Input.Keys.D)) panX -= panSpeed;
            if (Gdx.input.isKeyPressed(Input.Keys.UP) || Gdx.input.isKeyPressed(Input.Keys.W)) panY -= panSpeed;
            if (Gdx.input.isKeyPressed(Input.Keys.DOWN) || Gdx.input.isKeyPressed(Input.Keys.S)) panY += panSpeed;
            if (Gdx.input.isKeyJustPressed(Input.Keys.PLUS) || Gdx.input.isKeyJustPressed(Input.Keys.EQUALS)) adjustZoom(0.16f);
            if (Gdx.input.isKeyJustPressed(Input.Keys.MINUS)) adjustZoom(-0.16f);
        }

        boolean dragHeld = Gdx.input.isButtonPressed(Input.Buttons.RIGHT)
                || Gdx.input.isButtonPressed(Input.Buttons.MIDDLE)
                || Gdx.input.isButtonPressed(Input.Buttons.LEFT);
        if (dragHeld) {
            if (!dragging) {
                dragging = true;
                lastDragX = mouseX;
                lastDragY = mouseY;
                dragAccum = 0f;
                draggedDistance = false;
            } else {
                float dx = mouseX - lastDragX;
                float dy = mouseY - lastDragY;
                dragAccum += Math.abs(dx) + Math.abs(dy);
                if (dragAccum > 7f) {
                    panX = MathUtils.clamp(panX + dx, -2200f, 2200f);
                    panY = MathUtils.clamp(panY + dy, -2200f, 2200f);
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

        ensureClusterHalos(treeService);
        updatePanAndZoomControls(mouseX, mouseY);

        float sw = Gdx.graphics.getWidth();
        float sh = Gdx.graphics.getHeight();
        float margin = 24f;
        float panelX = margin;
        float panelY = margin + 6f;
        float panelW = sw - margin * 2f;
        float panelH = sh - margin * 2f - 6f;

        float cx = sw * 0.5f + panX;
        float cy = sh * 0.50f + panY;
        float unitSpan = 340f * zoom;
        float nodeScale = MathUtils.clamp(zoom, 0.45f, 1.32f);

        float btnY = panelY + panelH - 46f;
        closeBtn.set(panelX + panelW - 88f, btnY, 74f, 30f);
        respecBtn.set(closeBtn.x - 108f, btnY, 100f, 30f);
        centerBtn.set(respecBtn.x - 78f, btnY, 72f, 30f);
        zoomInBtn.set(centerBtn.x - 34f, btnY, 28f, 30f);
        zoomOutBtn.set(zoomInBtn.x - 32f, btnY, 28f, 30f);

        jumpMacRect.set(zoomOutBtn.x - 52f, btnY, 44f, 30f);
        jumpSecRect.set(jumpMacRect.x - 48f, btnY, 44f, 30f);
        jumpPedRect.set(jumpSecRect.x - 48f, btnY, 44f, 30f);

        float searchW = Math.min(220f, Math.max(140f, jumpPedRect.x - (panelX + 360f)));
        searchBoxRect.set(jumpPedRect.x - searchW - 14f, btnY, searchW, 30f);
        searchClearRect.set(searchBoxRect.x + searchBoxRect.width - 24f, btnY + 3f, 20f, 24f);

        float clipLeft = panelX + 10f;
        float clipRight = panelX + panelW - 10f;
        float clipBottom = panelY + 56f;
        float clipTop = panelY + panelH - 60f;

        // 1. Deep Celestial Obsidian Backdrop (Authentic PoE Starry Slate Canvas!)
        drawBox(batch, assets, panelX, panelY, panelW, panelH,
                new Color(0.024f, 0.026f, 0.038f, 0.98f), new Color(0.72f, 0.58f, 0.32f, 0.98f), 2.2f);

        // 3-Sector STR (Crimson) / DEX (Emerald) / INT (Sapphire) Atmospheric Nebula Glows
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
        drawSectorGlow(batch, assets, cx, cy, 780f * zoom, 0.65f, 0.22f, 0.12f, 0.14f); // Center Pedreiro STR
        PassiveNode secOrigin = treeService.getNode(PassiveTreeService.SECRETO_START_NODE_ID);
        if (secOrigin != null) {
            drawSectorGlow(batch, assets, cx + secOrigin.getNx() * unitSpan, cy + secOrigin.getNy() * unitSpan,
                    820f * zoom, 0.12f, 0.62f, 0.30f, 0.14f);
        }
        PassiveNode macOrigin = treeService.getNode(PassiveTreeService.MACUMBEIRA_START_NODE_ID);
        if (macOrigin != null) {
            drawSectorGlow(batch, assets, cx + macOrigin.getNx() * unitSpan, cy + macOrigin.getNy() * unitSpan,
                    820f * zoom, 0.16f, 0.38f, 0.85f, 0.15f);
        }
        batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        batch.setColor(Color.WHITE);

        // Determine hovered visible node & live multi-source shortest path preview!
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

        List<String> previewPath = (hoveredNode != null && !player.hasPassive(hoveredNode.getId()))
                ? treeService.findShortestPathFromAllocated(player.getAllocatedPassives(), hoveredNode.getId())
                : List.of();
        Set<String> previewPathSet = new HashSet<>(previewPath);
        Set<String> previewPathEdges = new HashSet<>();
        if (!previewPath.isEmpty()) {
            // Connect first unallocated step back to its allocated neighbor
            PassiveNode firstStep = treeService.getNode(previewPath.get(0));
            if (firstStep != null) {
                for (String nb : firstStep.getNeighbors()) {
                    if (player.hasPassive(nb)) {
                        previewPathEdges.add(edgeKey(nb, firstStep.getId()));
                        break;
                    }
                }
            }
            for (int i = 0; i < previewPath.size() - 1; i++) {
                previewPathEdges.add(edgeKey(previewPath.get(i), previewPath.get(i + 1)));
            }
        }

        String qLower = searchQuery.toString().trim().toLowerCase(Locale.ROOT);
        int searchHits = 0;
        Set<String> matchedIds = new HashSet<>();
        if (!qLower.isEmpty()) {
            for (PassiveNode n : treeService.getAllNodes()) {
                if (matchesSearch(n, qLower)) {
                    matchedIds.add(n.getId());
                    searchHits++;
                }
            }
        }

        // Switch to ShapeRenderer for Astrolabe Rings, Cluster Wheel Halos, Graph Edges & Ornate Multi-Ring Sockets!
        batch.end();
        Gdx.gl.glEnable(GL20.GL_BLEND);
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
        shapes.setProjectionMatrix(batch.getProjectionMatrix());

        // 1a. Faint Engraved PoE Concentric Astrolabe Orbits & Cluster Wheel Rings (Line pass)
        shapes.begin(ShapeRenderer.ShapeType.Line);
        float[] astrolabeRings = {0.95f, 1.85f, 2.85f, 3.85f, 4.55f};
        for (float ar : astrolabeRings) {
            shapes.setColor(0.56f, 0.46f, 0.28f, 0.14f);
            shapes.circle(cx, cy, ar * unitSpan, 96);
        }
        // Subtle 60° celestial compass spokes
        for (int s = 0; s < 6; s++) {
            float ang = s * 60f * MathUtils.degreesToRadians;
            float ex = cx + MathUtils.cos(ang) * (4.65f * unitSpan);
            float ey = cy + MathUtils.sin(ang) * (4.65f * unitSpan);
            shapes.setColor(0.50f, 0.42f, 0.26f, 0.08f);
            shapes.line(cx, cy, ex, ey);
        }
        // Subtle Cluster Wheel Orbits around each thematic passive group!
        for (ClusterHalo h : cachedHalos) {
            float hx = cx + h.cx * unitSpan;
            float hy = cy + h.cy * unitSpan;
            float hr = h.radius * unitSpan;
            if (hx + hr < clipLeft || hx - hr > clipRight || hy + hr < clipBottom || hy - hr > clipTop) continue;
            shapes.setColor(0.46f, 0.39f, 0.28f, 0.20f);
            shapes.circle(hx, hy, hr, 36);
        }
        shapes.end();

        // 1b. Starlight specks, Graph Edges & Ornate Sockets (Filled pass)
        shapes.begin(ShapeRenderer.ShapeType.Filled);
        // Subtle cosmic starfield inside viewport
        for (int st = 0; st < 70; st++) {
            float sx = clipLeft + ((st * 173.3f + panX * 0.18f) % (clipRight - clipLeft) + (clipRight - clipLeft)) % (clipRight - clipLeft);
            float sy = clipBottom + ((st * 97.7f + panY * 0.18f) % (clipTop - clipBottom) + (clipTop - clipBottom)) % (clipTop - clipBottom);
            float tw = 0.20f + 0.18f * MathUtils.sin(stateTime * 2.2f + st);
            shapes.setColor(0.85f, 0.88f, 1f, tw);
            shapes.circle(sx, sy, (st % 3 == 0) ? 1.5f : 1.0f, 6);
        }

        // Edges between connected nodes
        Set<String> drawnEdges = new HashSet<>();
        for (PassiveNode a : treeService.getAllNodes()) {
            float ax = cx + a.getNx() * unitSpan;
            float ay = cy + a.getNy() * unitSpan;
            boolean aIn = ax >= clipLeft - 90f && ax <= clipRight + 90f && ay >= clipBottom - 90f && ay <= clipTop + 90f;
            for (String bId : a.getNeighbors()) {
                String ek = edgeKey(a.getId(), bId);
                if (!drawnEdges.add(ek)) continue;
                PassiveNode b = treeService.getNode(bId);
                if (b == null) continue;
                float bx = cx + b.getNx() * unitSpan;
                float by = cy + b.getNy() * unitSpan;
                boolean bIn = bx >= clipLeft - 90f && bx <= clipRight + 90f && by >= clipBottom - 90f && by <= clipTop + 90f;
                if (!aIn && !bIn) continue;
                if ((ax < clipLeft && bx < clipLeft) || (ax > clipRight && bx > clipRight)
                        || (ay < clipBottom && by < clipBottom) || (ay > clipTop && by > clipTop)) continue;

                boolean aAlloc = player.hasPassive(a.getId());
                boolean bAlloc = player.hasPassive(b.getId());
                boolean onPreview = previewPathEdges.contains(ek);
                if (aAlloc && bAlloc) {
                    // Glowing golden PoE allocated conduit (outer halo + bright gold core)
                    shapes.setColor(0.96f, 0.70f, 0.18f, 0.34f);
                    shapes.rectLine(ax, ay, bx, by, Math.max(4.5f, 7.2f * nodeScale));
                    shapes.setColor(1.0f, 0.86f, 0.40f, 0.98f);
                    shapes.rectLine(ax, ay, bx, by, Math.max(2.2f, 3.6f * nodeScale));
                } else if (onPreview) {
                    boolean canAffordPath = previewPath.size() <= player.getUnspentPassivePoints();
                    float pulse = 0.70f + 0.30f * MathUtils.sin(stateTime * 7.5f);
                    shapes.setColor(canAffordPath ? 0.30f : 0.95f, canAffordPath ? 0.96f : 0.44f, canAffordPath ? 0.92f : 0.28f, pulse);
                    shapes.rectLine(ax, ay, bx, by, Math.max(2.6f, 4.2f * nodeScale));
                } else if ((aAlloc || bAlloc) && player.getUnspentPassivePoints() > 0) {
                    float pulse = 0.55f + 0.35f * MathUtils.sin(stateTime * 4.5f);
                    shapes.setColor(0.32f, 0.82f, 0.78f, pulse);
                    shapes.rectLine(ax, ay, bx, by, Math.max(1.8f, 2.8f * nodeScale));
                } else {
                    shapes.setColor(0.28f, 0.26f, 0.30f, 0.62f);
                    shapes.rectLine(ax, ay, bx, by, Math.max(1.2f, 2.0f * nodeScale));
                }
            }
        }

        // 2. Visible Node Ornate Multi-Ring Sockets
        for (PassiveNode node : treeService.getAllNodes()) {
            float nx = cx + node.getNx() * unitSpan;
            float ny = cy + node.getNy() * unitSpan;
            if (nx < clipLeft || nx > clipRight || ny < clipBottom || ny > clipTop) continue;

            float r = nodeRadius(node.getType()) * nodeScale;
            boolean alloc = player.hasPassive(node.getId());
            boolean avail = treeService.canAllocate(node.getId(), player.getAllocatedPassives(), player.getUnspentPassivePoints());
            boolean onPreview = previewPathSet.contains(node.getId());
            boolean matched = matchedIds.contains(node.getId());
            boolean hov = node == hoveredNode;

            // Search Highlight Beacon Ring (classic PoE crimson-gold search pulse!)
            if (matched) {
                float sp = 1.0f + 0.24f * MathUtils.sin(stateTime * 7.0f + nx * 0.05f);
                shapes.setColor(1.0f, 0.28f, 0.20f, 0.48f);
                shapes.circle(nx, ny, (r + 12f * nodeScale) * sp, 24);
                shapes.setColor(1.0f, 0.84f, 0.30f, 0.75f);
                shapes.circle(nx, ny, (r + 7f * nodeScale) * sp, 24);
            }

            if (onPreview) {
                boolean canAfford = previewPath.size() <= player.getUnspentPassivePoints();
                shapes.setColor(canAfford ? 0.28f : 0.96f, canAfford ? 0.96f : 0.42f, canAfford ? 0.92f : 0.26f, 0.42f);
                shapes.circle(nx, ny, r + 8f * nodeScale, 22);
            } else if (avail) {
                float pulse = 1.0f + 0.16f * MathUtils.sin(stateTime * 5.2f + nx);
                shapes.setColor(0.22f, 0.85f, 0.78f, 0.34f);
                shapes.circle(nx, ny, (r + 6f) * pulse, 20);
            } else if (alloc) {
                shapes.setColor(0.96f, 0.72f, 0.20f, 0.28f);
                shapes.circle(nx, ny, r + 6f, 22);
            }

            // Monumental Outer Pedestal Ring for Keystones & Notables
            if (node.getType() == PassiveNodeType.KEYSTONE) {
                shapes.setColor(alloc ? new Color(1.0f, 0.78f, 0.28f, 0.95f) : new Color(0.56f, 0.46f, 0.30f, 0.88f));
                shapes.circle(nx, ny, r + 6.5f * nodeScale, 8); // Octagonal PoE Keystone bezel!
                shapes.setColor(0.06f, 0.05f, 0.07f, 1f);
                shapes.circle(nx, ny, r + 3.5f * nodeScale, 8);
            } else if (node.getType() == PassiveNodeType.NOTABLE) {
                shapes.setColor(alloc ? new Color(0.98f, 0.82f, 0.34f, 0.95f) : new Color(0.50f, 0.43f, 0.28f, 0.86f));
                shapes.circle(nx, ny, r + 4.2f * nodeScale, 12);
                shapes.setColor(0.07f, 0.06f, 0.08f, 1f);
                shapes.circle(nx, ny, r + 2.0f * nodeScale, 12);
            }

            Color rim = alloc
                    ? new Color(1.0f, 0.84f, 0.34f, 1f)
                    : (onPreview ? new Color(0.44f, 1.0f, 0.95f, 1f)
                    : (avail ? new Color(0.38f, 0.90f, 0.84f, 1f)
                    : (hov ? Color.WHITE : new Color(0.46f, 0.41f, 0.34f, 1f))));
            shapes.setColor(rim);
            shapes.circle(nx, ny, r + (hov ? 3f : 1.8f), 20);

            Color core = switch (node.getType()) {
                case START -> {
                    if (PassiveTreeService.SECRETO_START_NODE_ID.equals(node.getId())) {
                        yield new Color(0.14f, 0.72f, 0.34f, 1f);
                    } else if (PassiveTreeService.MACUMBEIRA_START_NODE_ID.equals(node.getId())) {
                        yield new Color(0.18f, 0.44f, 0.90f, 1f);
                    }
                    yield new Color(0.76f, 0.18f, 0.14f, 1f);
                }
                case KEYSTONE -> alloc ? new Color(0.88f, 0.30f, 0.12f, 1f) : new Color(0.22f, 0.11f, 0.12f, 1f);
                case NOTABLE -> alloc ? new Color(0.74f, 0.48f, 0.12f, 1f) : new Color(0.16f, 0.13f, 0.16f, 1f);
                case SMALL -> alloc ? new Color(0.50f, 0.33f, 0.12f, 1f) : new Color(0.09f, 0.09f, 0.12f, 1f);
            };
            shapes.setColor(core);
            shapes.circle(nx, ny, Math.max(2f, r - 1.2f), 20);

            if (node.getType() == PassiveNodeType.KEYSTONE || node.getType() == PassiveNodeType.NOTABLE || alloc) {
                shapes.setColor(alloc ? new Color(1f, 0.94f, 0.62f, 0.95f) : new Color(0.62f, 0.54f, 0.38f, 0.68f));
                shapes.circle(nx, ny, Math.max(1.5f, r * 0.36f), 14);
            }
        }
        shapes.end();

        // Resume SpriteBatch for attribute medallions, class portraits, labels, header, search bar & tooltip
        batch.begin();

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
                    float sz = r * 1.98f;
                    batch.setColor(alloc ? Color.WHITE : new Color(0.78f, 0.78f, 0.78f, 0.94f));
                    batch.draw(portrait, nx - sz * 0.5f, ny - sz * 0.5f, sz, sz);
                    batch.setColor(Color.WHITE);
                }
            } else if (node.getType() == PassiveNodeType.SMALL && r >= 5.2f) {
                GemColor attrColor = detectAttributeMedallionColor(node);
                if (attrColor != null) {
                    Texture med = assets.getPassiveAttributeIcon(attrColor);
                    if (med != null) {
                        float sz = r * 2.48f;
                        if (alloc) batch.setColor(1f, 1f, 1f, 1f);
                        else if (avail) batch.setColor(0.90f, 0.96f, 1f, 0.96f);
                        else batch.setColor(0.56f, 0.56f, 0.62f, 0.90f);
                        batch.draw(med, nx - sz * 0.5f, ny - sz * 0.5f, sz, sz);
                        batch.setColor(Color.WHITE);
                    }
                }
            }
        }

        BitmapFont heading = assets.getHeadingFont();
        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();

        // Keystone, Notable & Start titles directly on constellation canvas
        for (PassiveNode node : treeService.getAllNodes()) {
            if (node.getType() == PassiveNodeType.SMALL) continue;
            if (node.getType() == PassiveNodeType.NOTABLE && zoom < 0.52f) continue;
            float nx = cx + node.getNx() * unitSpan;
            float ny = cy + node.getNy() * unitSpan;
            if (nx < clipLeft + 24f || nx > clipRight - 24f || ny < clipBottom + 18f || ny > clipTop - 14f) continue;
            float r = nodeRadius(node.getType()) * nodeScale;
            Color labelCol = switch (node.getType()) {
                case KEYSTONE -> new Color(1f, 0.80f, 0.36f, 1f);
                case NOTABLE -> new Color(0.94f, 0.88f, 0.70f, 0.94f);
                default -> new Color(0.98f, 0.78f, 0.56f, 1f);
            };
            drawCentered(batch, small, node.getName(), nx, ny - r - 8f, labelCol);
        }

        // Mask top header & bottom bar cleanly so zoomed nodes never bleed over UI
        batch.setColor(0.028f, 0.028f, 0.042f, 0.98f);
        batch.draw(assets.getWhitePixel(), panelX + 2f, clipTop, panelW - 4f, (panelY + panelH) - clipTop - 2f);
        batch.draw(assets.getWhitePixel(), panelX + 2f, panelY + 2f, panelW - 4f, clipBottom - panelY - 2f);
        batch.setColor(0.62f, 0.50f, 0.28f, 0.70f);
        batch.draw(assets.getWhitePixel(), panelX + 2f, clipTop, panelW - 4f, 1.5f);
        batch.draw(assets.getWhitePixel(), panelX + 2f, clipBottom, panelW - 4f, 1.5f);
        batch.setColor(Color.WHITE);

        heading.setColor(0.96f, 0.84f, 0.48f, 1f);
        String clsName = player.getCharacterClass() != null ? player.getCharacterClass().getDisplayName().toUpperCase() : "PEDREIRO";
        heading.draw(batch, "ÁRVORE DE PASSIVAS — " + clsName + " (" + treeService.getAllocatableNodeCount() + " NÓS)",
                panelX + 18f, panelY + panelH - 12f);

        Color ptsColor = player.getUnspentPassivePoints() > 0
                ? new Color(0.32f, 0.96f, 0.84f, 1f)
                : new Color(0.72f, 0.70f, 0.64f, 1f);
        small.setColor(ptsColor);
        small.draw(batch, String.format("Pontos: %d  |  Alocados: %d  |  Zoom: %.0f%%  |  Arraste ou WASD p/ navegar  |  Clique em nó distante aloca caminho!",
                player.getUnspentPassivePoints(), Math.max(0, player.getAllocatedPassives().size() - 1), zoom * 100f),
                panelX + 18f, panelY + panelH - 42f);

        // Live PoE Keyword Search Bar
        drawBox(batch, assets, searchBoxRect.x, searchBoxRect.y, searchBoxRect.width, searchBoxRect.height,
                searchFocused ? new Color(0.12f, 0.11f, 0.16f, 0.98f) : new Color(0.06f, 0.06f, 0.08f, 0.95f),
                searchFocused ? new Color(0.98f, 0.82f, 0.36f, 1f) : new Color(0.54f, 0.45f, 0.28f, 0.90f), 1.4f);
        String searchDisp = searchQuery.length() == 0
                ? (searchFocused ? "Digite: life, crit, fire..." : "Buscar: life, crit, axe...")
                : searchQuery.toString() + (searchFocused && ((int) (stateTime * 2.5f) % 2 == 0) ? "_" : "")
                  + " (" + searchHits + ")";
        small.setColor(searchQuery.length() == 0 ? new Color(0.55f, 0.54f, 0.52f, 0.90f) : new Color(1f, 0.92f, 0.58f, 1f));
        small.draw(batch, searchDisp, searchBoxRect.x + 8f, searchBoxRect.y + 20f);
        if (searchQuery.length() > 0) {
            drawBtn(batch, assets, small, searchClearRect, "X", mouseX, mouseY);
        }

        drawBtn(batch, assets, small, jumpPedRect, "PED", mouseX, mouseY);
        drawBtn(batch, assets, small, jumpSecRect, "SEC", mouseX, mouseY);
        drawBtn(batch, assets, small, jumpMacRect, "MAC", mouseX, mouseY);
        drawBtn(batch, assets, small, zoomOutBtn, "-", mouseX, mouseY);
        drawBtn(batch, assets, small, zoomInBtn, "+", mouseX, mouseY);
        drawBtn(batch, assets, small, centerBtn, "CENTRO", mouseX, mouseY);
        drawBtn(batch, assets, small, respecBtn, "RESETAR", mouseX, mouseY);
        drawBtn(batch, assets, small, closeBtn, "FECHAR", mouseX, mouseY);

        // Bottom live stats summary bar
        float stripH = 38f;
        drawBox(batch, assets, panelX + 14f, panelY + 10f, panelW - 28f, stripH,
                new Color(0.06f, 0.058f, 0.072f, 0.96f), new Color(0.46f, 0.38f, 0.24f, 0.92f), 1.2f);
        String stats = String.format(
                "Vida: %.0f  |  ES: %.0f  |  Mana: %s  |  Armadura: %.0f  |  Evasão: %.0f  |  Crítico: %.0f%% (x%.2f)  |  STR %d / DEX %d / INT %d",
                player.getMaxLife(),
                player.getMaxEnergyShield(),
                player.getPassives().bloodMagic() ? "BLOOD MAGIC" : String.format("%.0f", player.getMaxMana()),
                player.getTotalArmor(),
                player.getTotalEvasion(),
                player.getTotalCritChance() * 100f,
                player.getTotalCritMultiplier(),
                player.getStrength(),
                player.getDexterity(),
                player.getIntelligence()
        );
        drawCentered(batch, small, stats, sw * 0.5f, panelY + 33f, new Color(0.92f, 0.88f, 0.74f, 1f));

        if (hoveredNode != null) {
            renderNodeTooltip(batch, assets, hoveredNode, player, treeService, previewPath, mouseX, mouseY);
        }
        batch.setColor(Color.WHITE);
    }

    private void drawSectorGlow(SpriteBatch batch, GameAssets assets, float x, float y, float sz, float r, float g, float b, float a) {
        batch.setColor(r, g, b, a);
        batch.draw(assets.getSoftGlowTex(), x - sz * 0.5f, y - sz * 0.5f, sz, sz);
    }

    private String edgeKey(String a, String b) {
        return a.compareTo(b) < 0 ? a + "|" + b : b + "|" + a;
    }

    private void drawBtn(SpriteBatch batch, GameAssets assets, BitmapFont small, Rectangle rect, String text, float mx, float my) {
        boolean hov = rect.contains(mx, my);
        drawBox(batch, assets, rect.x, rect.y, rect.width, rect.height,
                hov ? new Color(0.28f, 0.19f, 0.10f, 0.96f) : new Color(0.10f, 0.095f, 0.11f, 0.95f),
                hov ? new Color(0.98f, 0.82f, 0.42f, 1f) : new Color(0.58f, 0.48f, 0.30f, 0.92f), 1.3f);
        drawCentered(batch, small, text, rect.x + rect.width * 0.5f, rect.y + 20f, Color.WHITE);
    }

    private void renderNodeTooltip(SpriteBatch batch, GameAssets assets, PassiveNode node,
                                   Player player, PassiveTreeService treeService,
                                   List<String> previewPath, float mx, float my) {
        float w = 365f;
        float lineH = 20f;
        float h = 92f + node.getDescriptionLines().size() * lineH;
        float x = Math.min(Gdx.graphics.getWidth() - w - 18f, mx + 22f);
        float y = Math.max(66f, Math.min(Gdx.graphics.getHeight() - h - 18f, my - h * 0.5f));

        Color accent = switch (node.getType()) {
            case KEYSTONE -> new Color(0.98f, 0.62f, 0.24f, 1f);
            case NOTABLE -> new Color(0.94f, 0.82f, 0.44f, 1f);
            case START -> new Color(0.92f, 0.34f, 0.30f, 1f);
            default -> new Color(0.62f, 0.78f, 0.98f, 1f);
        };
        drawBox(batch, assets, x, y, w, h, new Color(0.038f, 0.038f, 0.055f, 0.97f), accent, 1.8f);

        BitmapFont ui = assets.getUiFont();
        BitmapFont small = assets.getSmallFont();
        ui.setColor(accent);
        ui.draw(batch, node.getName(), x + 14f, y + h - 12f);

        small.setColor(0.72f, 0.70f, 0.66f, 1f);
        small.draw(batch, node.getType().name() + "  •  Setor: " + node.getCluster().replace('_', ' '),
                x + 14f, y + h - 34f);

        float cy = y + h - 56f;
        small.setColor(0.92f, 0.92f, 0.88f, 1f);
        for (String line : node.getDescriptionLines()) {
            small.draw(batch, line, x + 14f, cy);
            cy -= lineH;
        }

        boolean alloc = player.hasPassive(node.getId());
        boolean avail = treeService.canAllocate(node.getId(), player.getAllocatedPassives(), player.getUnspentPassivePoints());
        String status;
        Color sCol;
        if (alloc) {
            status = "Alocado";
            sCol = new Color(0.96f, 0.82f, 0.34f, 1f);
        } else if (avail) {
            status = "Clique para Alocar (1 Ponto)";
            sCol = new Color(0.32f, 0.96f, 0.84f, 1f);
        } else if (!previewPath.isEmpty()) {
            int cost = previewPath.size();
            boolean canAfford = cost <= player.getUnspentPassivePoints();
            status = canAfford
                    ? "Caminho mais curto: " + cost + " pontos (Clique p/ alocar trajeto!)"
                    : "Caminho mais curto: " + cost + " pontos (Faltam " + (cost - player.getUnspentPassivePoints()) + " pts)";
            sCol = canAfford ? new Color(0.38f, 0.96f, 0.92f, 1f) : new Color(0.92f, 0.56f, 0.44f, 1f);
        } else {
            status = "Requer nó conectado alocado";
            sCol = new Color(0.65f, 0.50f, 0.48f, 1f);
        }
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
        if (hasStr && !hasDex && !hasInt && node.getModifiers().size() <= 2) return GemColor.RED;
        if (hasDex && !hasStr && !hasInt && node.getModifiers().size() <= 2) return GemColor.GREEN;
        if (hasInt && !hasStr && !hasDex && node.getModifiers().size() <= 2) return GemColor.BLUE;
        return null;
    }

    private float nodeRadius(PassiveNodeType type) {
        return switch (type) {
            case START -> 23f;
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
