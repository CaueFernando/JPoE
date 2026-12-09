package com.jpoe.service;

import com.jpoe.domain.PassiveNode;
import com.jpoe.domain.PassiveNodeType;
import com.jpoe.domain.PassiveTotals;
import com.jpoe.engine.modifier.Modifier;
import com.jpoe.engine.modifier.ModifierCondition;
import com.jpoe.engine.modifier.ModifierOp;
import com.jpoe.engine.modifier.StatType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;

/**
 * Data-driven Passive Skill Tree graph service loading 600+ nodes from {@code data/passive_tree.yml}.
 * Automatically validates graph connectivity, edge symmetry, unique IDs, and modifier integrity on startup.
 */
@Slf4j
@Service
public class PassiveTreeService {

    public static final String START_NODE_ID = "marauder_start";
    public static final String PEDREIRO_START_NODE_ID = START_NODE_ID;
    public static final String SECRETO_START_NODE_ID = "secreto_start";
    public static final String MACUMBEIRA_START_NODE_ID = "macumbeira_start";
    public static final List<String> ALL_CLASS_START_NODE_IDS = List.of(
            PEDREIRO_START_NODE_ID, SECRETO_START_NODE_ID, MACUMBEIRA_START_NODE_ID
    );

    private final Map<String, PassiveNode> nodes = new LinkedHashMap<>();
    private final Set<String> clusters = new LinkedHashSet<>();

    public PassiveTreeService() {
        loadFromYaml("data/passive_tree.yml");
        ValidationReport report = validateGraph();
        if (!report.valid()) {
            throw new IllegalStateException("Passive tree graph validation failed: " + report.errors());
        }
        log.info("PassiveTreeService loaded & validated: {} total nodes ({} allocatable), {} clusters, {} keystones",
                report.totalNodes(), report.allocatableNodes(), clusters.size(), report.keystoneCount());
    }

    public record ValidationReport(
            boolean valid,
            int totalNodes,
            int allocatableNodes,
            int reachableNodes,
            int keystoneCount,
            int notableCount,
            List<String> errors
    ) {}

    @SuppressWarnings("unchecked")
    private void loadFromYaml(String path) {
        Yaml yaml = new Yaml();
        Map<String, Object> root;
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Missing passive tree resource: " + path);
            root = (Map<String, Object>) yaml.load(in);
        } catch (Exception e) {
            throw new IllegalStateException("Failed loading " + path + ": " + e.getMessage(), e);
        }

        List<Map<String, Object>> rawNodes = (List<Map<String, Object>>) root.getOrDefault("nodes", List.of());
        for (Map<String, Object> rn : rawNodes) {
            String id = String.valueOf(rn.get("id"));
            if (nodes.containsKey(id)) {
                throw new IllegalStateException("Duplicate passive node ID in YAML: " + id);
            }
            String name = String.valueOf(rn.get("name"));
            PassiveNodeType type = PassiveNodeType.valueOf(String.valueOf(rn.get("type")));
            String cluster = String.valueOf(rn.getOrDefault("cluster", "core"));
            clusters.add(cluster);

            float nx = asFloat(rn.get("nx"), 0f);
            float ny = asFloat(rn.get("ny"), 0f);
            List<String> neighbors = (List<String>) rn.getOrDefault("neighbors", List.of());
            List<String> desc = (List<String>) rn.getOrDefault("description", List.of());

            List<Modifier> mods = new ArrayList<>();
            List<Map<String, Object>> rawMods = (List<Map<String, Object>>) rn.getOrDefault("modifiers", List.of());
            for (Map<String, Object> rm : rawMods) {
                StatType stat = StatType.valueOf(String.valueOf(rm.get("stat")));
                ModifierOp op = ModifierOp.valueOf(String.valueOf(rm.get("op")));
                float val = asFloat(rm.get("value"), 0f);
                ModifierCondition cond = rm.containsKey("condition")
                        ? ModifierCondition.valueOf(String.valueOf(rm.get("condition")))
                        : ModifierCondition.ALWAYS;
                mods.add(new Modifier(stat, op, val, 0f, 0f, cond, Set.of(), "passive:" + id));
            }

            PassiveNode node = PassiveNode.builder()
                    .id(id)
                    .name(name)
                    .type(type)
                    .cluster(cluster)
                    .nx(nx)
                    .ny(ny)
                    .neighbors(List.copyOf(neighbors))
                    .descriptionLines(List.copyOf(desc))
                    .modifiers(List.copyOf(mods))
                    .build();
            nodes.put(id, node);
        }
    }

    /**
     * Validates structural integrity of the entire Passive Tree graph:
     * - Contains >= 600 allocatable nodes
     * - Start node exists
     * - Every neighbor link points to a valid node and is symmetric (undirected)
     * - 100% of nodes are reachable from {@code marauder_start} via BFS
     */
    public ValidationReport validateGraph() {
        List<String> errors = new ArrayList<>();
        for (String startId : ALL_CLASS_START_NODE_IDS) {
            PassiveNode sn = nodes.get(startId);
            if (sn == null) {
                errors.add("Missing class start node: " + startId);
            } else if (sn.getType() != PassiveNodeType.START) {
                errors.add("Class start node must have type START: " + startId);
            }
        }

        int allocatable = 0;
        int keystones = 0;
        int notables = 0;
        for (PassiveNode n : nodes.values()) {
            if (n.getType() != PassiveNodeType.START) allocatable++;
            if (n.getType() == PassiveNodeType.KEYSTONE) keystones++;
            if (n.getType() == PassiveNodeType.NOTABLE) notables++;

            for (String nbId : n.getNeighbors()) {
                PassiveNode nb = nodes.get(nbId);
                if (nb == null) {
                    errors.add("Broken edge: " + n.getId() + " -> " + nbId);
                } else if (!nb.getNeighbors().contains(n.getId())) {
                    errors.add("Asymmetric edge: " + n.getId() + " -> " + nbId);
                }
            }
        }

        if (allocatable < 600) {
            errors.add("Allocatable nodes below minimum 600: " + allocatable);
        }

        // BFS reachability check from start node
        Set<String> visited = new HashSet<>();
        if (nodes.containsKey(START_NODE_ID)) {
            Queue<String> q = new ArrayDeque<>();
            q.add(START_NODE_ID);
            visited.add(START_NODE_ID);
            while (!q.isEmpty()) {
                PassiveNode cur = nodes.get(q.poll());
                for (String nb : cur.getNeighbors()) {
                    if (nodes.containsKey(nb) && visited.add(nb)) {
                        q.add(nb);
                    }
                }
            }
        }
        if (visited.size() != nodes.size()) {
            errors.add("Disconnected nodes detected: reachable=" + visited.size() + ", total=" + nodes.size());
        }

        return new ValidationReport(errors.isEmpty(), nodes.size(), allocatable, visited.size(), keystones, notables, errors);
    }

    /** Finds shortest path (BFS) between two nodes — useful for UI path preview & automated tests. */
    public List<String> findShortestPath(String fromId, String toId) {
        if (!nodes.containsKey(fromId) || !nodes.containsKey(toId)) return List.of();
        Map<String, String> parent = new LinkedHashMap<>();
        Queue<String> q = new ArrayDeque<>();
        q.add(fromId);
        parent.put(fromId, null);
        while (!q.isEmpty()) {
            String cur = q.poll();
            if (cur.equals(toId)) break;
            for (String nb : nodes.get(cur).getNeighbors()) {
                if (!parent.containsKey(nb)) {
                    parent.put(nb, cur);
                    q.add(nb);
                }
            }
        }
        if (!parent.containsKey(toId)) return List.of();
        List<String> path = new ArrayList<>();
        for (String cur = toId; cur != null; cur = parent.get(cur)) {
            path.add(cur);
        }
        Collections.reverse(path);
        return path;
    }

    /**
     * Multi-source BFS finding the shortest sequence of unallocated nodes connecting the player's
     * currently allocated web to {@code toId} (just like Path of Exile's path-preview & auto-allocation!).
     * Returns only the unallocated nodes in allocation order (including {@code toId}).
     */
    public List<String> findShortestPathFromAllocated(Set<String> allocatedIds, String toId) {
        if (allocatedIds == null || allocatedIds.isEmpty() || !nodes.containsKey(toId) || allocatedIds.contains(toId)) {
            return List.of();
        }
        Map<String, String> parent = new LinkedHashMap<>();
        Queue<String> q = new ArrayDeque<>();
        for (String start : allocatedIds) {
            if (nodes.containsKey(start)) {
                parent.put(start, null);
                q.add(start);
            }
        }
        boolean found = false;
        while (!q.isEmpty()) {
            String cur = q.poll();
            if (cur.equals(toId)) {
                found = true;
                break;
            }
            for (String nb : nodes.get(cur).getNeighbors()) {
                if (!parent.containsKey(nb)) {
                    parent.put(nb, cur);
                    q.add(nb);
                }
            }
        }
        if (!found) return List.of();
        List<String> steps = new ArrayList<>();
        for (String cur = toId; cur != null && !allocatedIds.contains(cur); cur = parent.get(cur)) {
            steps.add(cur);
        }
        Collections.reverse(steps);
        return steps;
    }

    public Collection<PassiveNode> getAllNodes() {
        return Collections.unmodifiableCollection(nodes.values());
    }

    public int getNodeCount() {
        return nodes.size();
    }

    public int getAllocatableNodeCount() {
        return Math.max(0, nodes.size() - 1);
    }

    public Set<String> getClusterNames() {
        return Collections.unmodifiableSet(clusters);
    }

    public PassiveNode getNode(String id) {
        return nodes.get(id);
    }

    public boolean canAllocate(String nodeId, Set<String> allocatedIds, int unspentPoints) {
        if (unspentPoints <= 0 || allocatedIds.contains(nodeId)) {
            return false;
        }
        PassiveNode node = nodes.get(nodeId);
        if (node == null) return false;
        for (String neighbor : node.getNeighbors()) {
            if (allocatedIds.contains(neighbor)) {
                return true;
            }
        }
        return false;
    }

    public PassiveTotals computeTotals(Set<String> allocatedIds) {
        float bonusLife = 0f, lifePct = 0f, bonusMana = 0f, bonusArmor = 0f, bonusLifeRegen = 0f;
        float physPct = 0f, morePhys = 0f, ias = 0f, ms = 0f;
        float critChance = 0f, critMult = 0f, leech = 0f;
        boolean rt = false, bm = false, vp = false;
        List<Modifier> collectedMods = new ArrayList<>();

        for (String id : allocatedIds) {
            PassiveNode n = nodes.get(id);
            if (n == null) continue;
            List<Modifier> nodeMods = n.toModifiers();
            collectedMods.addAll(nodeMods);

            for (Modifier m : nodeMods) {
                switch (m.stat()) {
                    case MAX_LIFE -> {
                        if (m.op() == ModifierOp.FLAT) bonusLife += m.value();
                        else if (m.op() == ModifierOp.INCREASED) lifePct += m.value();
                    }
                    case MAX_MANA -> { if (m.op() == ModifierOp.FLAT) bonusMana += m.value(); }
                    case ARMOUR -> { if (m.op() == ModifierOp.FLAT) bonusArmor += m.value(); }
                    case LIFE_REGEN -> { if (m.op() == ModifierOp.FLAT) bonusLifeRegen += m.value(); }
                    case PHYSICAL_DAMAGE -> {
                        if (m.op() == ModifierOp.INCREASED) physPct += m.value();
                        else if (m.op() == ModifierOp.MORE) morePhys += m.value();
                    }
                    case ATTACK_SPEED -> { if (m.op() == ModifierOp.INCREASED) ias += m.value(); }
                    case MOVEMENT_SPEED -> { if (m.op() == ModifierOp.INCREASED) ms += m.value(); }
                    case CRIT_CHANCE -> { if (m.op() == ModifierOp.FLAT) critChance += m.value(); }
                    case CRIT_MULTIPLIER -> { if (m.op() == ModifierOp.FLAT) critMult += m.value(); }
                    case LIFE_LEECH -> { if (m.op() == ModifierOp.FLAT) leech += m.value(); }
                    case RESOLUTE_TECHNIQUE -> rt = true;
                    case BLOOD_MAGIC -> bm = true;
                    case VAAL_PACT -> vp = true;
                    default -> {}
                }
            }
        }

        return new PassiveTotals(
                bonusLife, lifePct, bonusMana, bonusArmor, bonusLifeRegen,
                physPct, morePhys, ias, ms, critChance, critMult, leech,
                rt, bm, vp, List.copyOf(collectedMods)
        );
    }

    private float asFloat(Object o, float def) {
        return (o instanceof Number n) ? n.floatValue() : def;
    }
}
