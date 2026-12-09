package com.jpoe.service;

import com.jpoe.domain.EssenceStoneDefinition;
import com.jpoe.domain.GemColor;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemSocket;
import com.jpoe.domain.SocketResonanceDefinition;
import com.jpoe.domain.SocketResonanceDefinition.ActiveResonance;
import com.jpoe.engine.modifier.ModifierOp;
import com.jpoe.engine.modifier.StatType;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Central YAML-driven registry for Essence Stones (data/essence_stones.yml)
 * and Link Resonances (data/socket_resonances.yml), plus connected-socket Resonance resolution.
 */
@Slf4j
@Service
public class SocketSystemRegistry {

    private static volatile SocketSystemRegistry defaultInstance;

    private final Map<String, EssenceStoneDefinition> stonesById = new LinkedHashMap<>();
    private final Map<String, SocketResonanceDefinition> resonancesById = new LinkedHashMap<>();
    private final List<SocketResonanceDefinition> resonances = new ArrayList<>();

    public static SocketSystemRegistry getDefault() {
        if (defaultInstance == null) {
            synchronized (SocketSystemRegistry.class) {
                if (defaultInstance == null) {
                    SocketSystemRegistry reg = new SocketSystemRegistry();
                    reg.loadAll();
                    defaultInstance = reg;
                }
            }
        }
        return defaultInstance;
    }

    @PostConstruct
    public void loadAll() {
        stonesById.clear();
        resonancesById.clear();
        resonances.clear();
        loadEssenceStones();
        loadResonances();
        defaultInstance = this;
        log.info("Loaded {} Essence Stones and {} Link Resonances from YAML.",
                stonesById.size(), resonances.size());
    }

    @SuppressWarnings("unchecked")
    private void loadEssenceStones() {
        Map<String, Object> root = readYaml("data/essence_stones.yml");
        if (root == null) return;
        List<Map<String, Object>> list = (List<Map<String, Object>>) root.get("stones");
        if (list == null) return;

        for (Map<String, Object> m : list) {
            String id = str(m.get("id"));
            if (id.isBlank()) continue;
            EssenceStoneDefinition def = EssenceStoneDefinition.builder()
                    .id(id)
                    .name(str(m.get("name")))
                    .color(GemColor.valueOf(str(m.get("color"))))
                    .iconKey(str(m.get("iconKey")))
                    .lore(str(m.get("lore")))
                    .weaponModifiers(parseStoneSpecs((List<Map<String, Object>>) m.get("weaponModifiers")))
                    .armourModifiers(parseStoneSpecs((List<Map<String, Object>>) m.get("armourModifiers")))
                    .shieldModifiers(parseStoneSpecs((List<Map<String, Object>>) m.get("shieldModifiers")))
                    .build();
            stonesById.put(id, def);
        }
    }

    @SuppressWarnings("unchecked")
    private void loadResonances() {
        Map<String, Object> root = readYaml("data/socket_resonances.yml");
        if (root == null) return;
        List<Map<String, Object>> list = (List<Map<String, Object>>) root.get("resonances");
        if (list == null) return;

        for (Map<String, Object> m : list) {
            String id = str(m.get("id"));
            if (id.isBlank()) continue;
            SocketResonanceDefinition def = SocketResonanceDefinition.builder()
                    .id(id)
                    .name(str(m.get("name")))
                    .pattern(str(m.get("pattern")))
                    .description(str(m.get("description")))
                    .redCount(intVal(m.get("redCount")))
                    .greenCount(intVal(m.get("greenCount")))
                    .blueCount(intVal(m.get("blueCount")))
                    .modifiers(parseResonanceSpecs((List<Map<String, Object>>) m.get("modifiers")))
                    .build();
            resonancesById.put(id, def);
            resonances.add(def);
        }
    }

    private List<EssenceStoneDefinition.StoneModSpec> parseStoneSpecs(List<Map<String, Object>> list) {
        if (list == null || list.isEmpty()) return List.of();
        List<EssenceStoneDefinition.StoneModSpec> out = new ArrayList<>(list.size());
        for (Map<String, Object> m : list) {
            out.add(EssenceStoneDefinition.StoneModSpec.builder()
                    .stat(StatType.valueOf(str(m.get("stat"))))
                    .op(ModifierOp.valueOf(str(m.get("op"))))
                    .value(floatVal(m.get("value")))
                    .maxValue(floatVal(m.get("maxValue")))
                    .label(str(m.get("label")))
                    .build());
        }
        return out;
    }

    private List<SocketResonanceDefinition.ResonanceModSpec> parseResonanceSpecs(List<Map<String, Object>> list) {
        if (list == null || list.isEmpty()) return List.of();
        List<SocketResonanceDefinition.ResonanceModSpec> out = new ArrayList<>(list.size());
        for (Map<String, Object> m : list) {
            out.add(SocketResonanceDefinition.ResonanceModSpec.builder()
                    .stat(StatType.valueOf(str(m.get("stat"))))
                    .op(ModifierOp.valueOf(str(m.get("op"))))
                    .value(floatVal(m.get("value")))
                    .maxValue(floatVal(m.get("maxValue")))
                    .label(str(m.get("label")))
                    .build());
        }
        return out;
    }

    public EssenceStoneDefinition getStone(String id) {
        return id != null ? stonesById.get(id) : null;
    }

    public Collection<EssenceStoneDefinition> getAllStones() {
        return Collections.unmodifiableCollection(stonesById.values());
    }

    public List<EssenceStoneDefinition> getStonesByColor(GemColor color) {
        List<EssenceStoneDefinition> out = new ArrayList<>();
        for (EssenceStoneDefinition def : stonesById.values()) {
            if (def.getColor() == color) out.add(def);
        }
        return out;
    }

    public EssenceStoneDefinition pickRandomStone(Random rng) {
        if (stonesById.isEmpty()) return null;
        List<EssenceStoneDefinition> list = new ArrayList<>(stonesById.values());
        return list.get(rng.nextInt(list.size()));
    }

    public SocketResonanceDefinition getResonance(String id) {
        return id != null ? resonancesById.get(id) : null;
    }

    public List<SocketResonanceDefinition> getAllResonances() {
        return Collections.unmodifiableList(resonances);
    }

    public SocketResonanceDefinition matchResonance(int red, int green, int blue) {
        for (SocketResonanceDefinition def : resonances) {
            if (def.matchesCounts(red, green, blue)) {
                return def;
            }
        }
        return null;
    }

    /**
     * Evaluates all independent connected socket groups on {@code item} and returns every
     * activated Link Resonance (requires EVERY socket in the linked group to hold an Essence Stone).
     */
    public List<ActiveResonance> evaluateActiveResonances(Item item) {
        if (item == null || !item.hasSockets()) return List.of();
        List<ItemSocket> sockets = item.getSockets();
        List<ActiveResonance> active = new ArrayList<>();

        int i = 0;
        while (i < sockets.size()) {
            int start = i;
            int end = i;
            while (end < sockets.size() - 1 && sockets.get(end).isLinkedToNext()) {
                end++;
            }
            int groupSize = end - start + 1;
            if (groupSize >= 2) {
                boolean allFilledWithStones = true;
                int red = 0, green = 0, blue = 0;
                for (int k = start; k <= end; k++) {
                    ItemSocket sock = sockets.get(k);
                    Item inserted = sock.getSocketedGem();
                    if (inserted == null || !inserted.isEssenceStone()) {
                        allFilledWithStones = false;
                        break;
                    }
                    switch (sock.getColor()) {
                        case RED -> red++;
                        case GREEN -> green++;
                        case BLUE -> blue++;
                    }
                }
                if (allFilledWithStones) {
                    SocketResonanceDefinition match = matchResonance(red, green, blue);
                    if (match != null) {
                        active.add(new ActiveResonance(match, start, end));
                    }
                }
            }
            i = end + 1;
        }
        return active;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> readYaml(String path) {
        try (InputStream is = getClass().getClassLoader().getResourceAsStream(path)) {
            if (is == null) {
                log.warn("Missing YAML resource: {}", path);
                return null;
            }
            return new Yaml().load(is);
        } catch (Exception e) {
            log.error("Failed loading {}: {}", path, e.getMessage());
            return null;
        }
    }

    private String str(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private int intVal(Object o) {
        return o instanceof Number n ? n.intValue() : 0;
    }

    private float floatVal(Object o) {
        return o instanceof Number n ? n.floatValue() : 0f;
    }
}
