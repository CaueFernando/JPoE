package com.jpoe.service;

import com.jpoe.domain.AffixCategory;
import com.jpoe.domain.AffixDefinition;
import com.jpoe.domain.ItemBaseDefinition;
import com.jpoe.domain.ItemCategory;
import com.jpoe.domain.ItemRarity;
import com.jpoe.domain.RolledModifier;
import com.jpoe.domain.UniqueItemDefinition;
import com.jpoe.engine.modifier.ModifierCondition;
import com.jpoe.engine.modifier.ModifierOp;
import com.jpoe.engine.modifier.StatType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Data-driven registry loading {@code item_level_rules.yml}, {@code item_bases.yml},
 * {@code affixes.yml}, and {@code corruption_implicits.yml} via SnakeYAML.
 */
@Slf4j
@Service
public class ItemDataRegistry {

    public record ItemLevelBracket(int minLevel, int maxLevel, int maxPrefixes, int maxSuffixes) {
        public boolean contains(int ilvl) {
            return ilvl >= minLevel && ilvl <= maxLevel;
        }
    }

    public record RarityCapacity(int maxPrefixes, int maxSuffixes, int minTotal) {}

    private final List<ItemLevelBracket> brackets = new ArrayList<>();
    private final Map<ItemRarity, RarityCapacity> rarityCaps = new EnumMap<>(ItemRarity.class);
    private final Map<String, ItemBaseDefinition> basesById = new LinkedHashMap<>();
    private final Map<String, ItemBaseDefinition> basesByName = new LinkedHashMap<>();
    private final Map<String, AffixDefinition> affixesById = new LinkedHashMap<>();
    private final List<AffixDefinition> prefixes = new ArrayList<>();
    private final List<AffixDefinition> suffixes = new ArrayList<>();
    private final List<AffixDefinition> corruptionImplicits = new ArrayList<>();
    private final Map<String, UniqueItemDefinition> uniquesById = new LinkedHashMap<>();

    public ItemDataRegistry() {
        loadItemLevelRules();
        loadItemBases();
        loadAffixes();
        loadCorruptionImplicits();
        loadUniqueItems();
        log.info("ItemDataRegistry loaded: {} bases, {} uniques, {} prefixes, {} suffixes, {} corruption implicits, {} ilvl brackets",
                basesById.size(), uniquesById.size(), prefixes.size(), suffixes.size(), corruptionImplicits.size(), brackets.size());
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadYamlResource(String path) {
        Yaml yaml = new Yaml();
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(path)) {
            if (in == null) {
                throw new IllegalStateException("Missing required data resource: " + path);
            }
            Object parsed = yaml.load(in);
            return (parsed instanceof Map<?, ?> map) ? (Map<String, Object>) map : Map.of();
        } catch (Exception e) {
            throw new IllegalStateException("Failed to load YAML resource " + path + ": " + e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private void loadItemLevelRules() {
        Map<String, Object> root = loadYamlResource("data/item_level_rules.yml");
        List<Map<String, Object>> list = (List<Map<String, Object>>) root.getOrDefault("brackets", List.of());
        for (Map<String, Object> b : list) {
            brackets.add(new ItemLevelBracket(
                    asInt(b.get("minLevel"), 1),
                    asInt(b.get("maxLevel"), 999),
                    asInt(b.get("maxPrefixes"), 2),
                    asInt(b.get("maxSuffixes"), 2)
            ));
        }
        Map<String, Map<String, Object>> caps = (Map<String, Map<String, Object>>) root.getOrDefault("rarityCaps", Map.of());
        for (Map.Entry<String, Map<String, Object>> e : caps.entrySet()) {
            ItemRarity rarity = ItemRarity.valueOf(e.getKey());
            Map<String, Object> v = e.getValue();
            rarityCaps.put(rarity, new RarityCapacity(
                    asInt(v.get("maxPrefixes"), 0),
                    asInt(v.get("maxSuffixes"), 0),
                    asInt(v.get("minTotal"), 0)
            ));
        }
    }

    @SuppressWarnings("unchecked")
    private void loadItemBases() {
        Map<String, Object> root = loadYamlResource("data/item_bases.yml");
        List<Map<String, Object>> list = (List<Map<String, Object>>) root.getOrDefault("bases", List.of());
        for (Map<String, Object> b : list) {
            ItemCategory cat = ItemCategory.valueOf(String.valueOf(b.get("category")));
            List<RolledModifier> implicits = new ArrayList<>();
            List<Map<String, Object>> rawImps = (List<Map<String, Object>>) b.getOrDefault("implicits", List.of());
            for (int i = 0; i < rawImps.size(); i++) {
                Map<String, Object> imp = rawImps.get(i);
                StatType st = StatType.valueOf(String.valueOf(imp.get("stat")));
                ModifierOp op = ModifierOp.valueOf(String.valueOf(imp.get("op")));
                float val = asFloat(imp.get("value"), 0f);
                float lo = asFloat(imp.get("minValue"), 0f);
                float hi = asFloat(imp.get("maxValue"), 0f);
                String impName = String.valueOf(imp.getOrDefault("name", st.name()));
                implicits.add(new RolledModifier(
                        b.get("id") + "_imp_" + i, impName, AffixCategory.IMPLICIT,
                        st, op, hi > 0f ? (lo + hi) * 0.5f : val, lo, hi,
                        ModifierCondition.ALWAYS, Set.of(), null
                ));
            }
            int reqLv = asInt(b.get("requiredLevel"), 1);
            float explicitFocus = asFloat(b.get("baseFocus"), -1f);
            float resolvedFocus = explicitFocus >= 0f ? explicitFocus : computeDefaultBaseFocus(cat, reqLv);
            ItemBaseDefinition def = ItemBaseDefinition.builder()
                    .id(String.valueOf(b.get("id")))
                    .name(String.valueOf(b.get("name")))
                    .category(cat)
                    .iconKey(String.valueOf(b.getOrDefault("iconKey", "axe")))
                    .gridWidth(asInt(b.get("gridWidth"), cat.getDefaultGridWidth()))
                    .gridHeight(asInt(b.get("gridHeight"), cat.getDefaultGridHeight()))
                    .requiredLevel(reqLv)
                    .reqStr(asInt(b.get("reqStr"), 0))
                    .reqDex(asInt(b.get("reqDex"), 0))
                    .reqInt(asInt(b.get("reqInt"), 0))
                    .baseMinDamage(asFloat(b.get("baseMinDamage"), 0f))
                    .baseMaxDamage(asFloat(b.get("baseMaxDamage"), 0f))
                    .baseAttackSpeed(asFloat(b.get("baseAttackSpeed"), 1.3f))
                    .baseCritChance(asFloat(b.get("baseCritChance"), 0.05f))
                    .baseArmour(asFloat(b.get("baseArmour"), 0f))
                    .baseEvasion(asFloat(b.get("baseEvasion"), 0f))
                    .baseEnergyShield(asFloat(b.get("baseEnergyShield"), 0f))
                    .baseBlockChance(asFloat(b.get("baseBlockChance"), 0f))
                    .baseFocus(resolvedFocus)
                    .maxSockets(asInt(b.get("maxSockets"), cat.getMaxSockets()))
                    .naturalImplicits(List.copyOf(implicits))
                    .build();
            basesById.put(def.getId(), def);
            basesByName.put(def.getName().toLowerCase(), def);
        }
    }

    @SuppressWarnings("unchecked")
    private void loadAffixes() {
        Map<String, Object> root = loadYamlResource("data/affixes.yml");
        List<Map<String, Object>> list = (List<Map<String, Object>>) root.getOrDefault("affixes", List.of());
        for (Map<String, Object> a : list) {
            AffixDefinition def = parseAffix(a, null);
            affixesById.put(def.getId(), def);
            if (def.getCategory() == AffixCategory.PREFIX) {
                prefixes.add(def);
            } else if (def.getCategory() == AffixCategory.SUFFIX) {
                suffixes.add(def);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private void loadCorruptionImplicits() {
        Map<String, Object> root = loadYamlResource("data/corruption_implicits.yml");
        List<Map<String, Object>> list = (List<Map<String, Object>>) root.getOrDefault("corruptionImplicits", List.of());
        for (Map<String, Object> a : list) {
            AffixDefinition def = parseAffix(a, AffixCategory.CORRUPTION_IMPLICIT);
            affixesById.put(def.getId(), def);
            corruptionImplicits.add(def);
        }
    }

    @SuppressWarnings("unchecked")
    private void loadUniqueItems() {
        Map<String, Object> root = loadYamlResource("data/unique_items.yml");
        List<Map<String, Object>> list = (List<Map<String, Object>>) root.getOrDefault("uniques", List.of());
        for (Map<String, Object> u : list) {
            String id = String.valueOf(u.get("id"));
            List<RolledModifier> fixedMods = new ArrayList<>();
            List<Map<String, Object>> rawMods = (List<Map<String, Object>>) u.getOrDefault("modifiers", List.of());
            for (int i = 0; i < rawMods.size(); i++) {
                Map<String, Object> m = rawMods.get(i);
                StatType st = StatType.valueOf(String.valueOf(m.get("stat")));
                ModifierOp op = ModifierOp.valueOf(String.valueOf(m.get("op")));
                float val = asFloat(m.get("value"), 0f);
                float lo = asFloat(m.get("minValue"), 0f);
                float hi = asFloat(m.get("maxValue"), 0f);
                ModifierCondition cond = m.containsKey("condition")
                        ? ModifierCondition.valueOf(String.valueOf(m.get("condition")))
                        : ModifierCondition.ALWAYS;
                fixedMods.add(new RolledModifier(
                        id + "_mod_" + i, id, AffixCategory.UNIQUE_EXPLICIT,
                        st, op, hi > 0f ? (lo + hi) * 0.5f : val, lo, hi,
                        cond, Set.of(), null
                ));
            }
            UniqueItemDefinition def = UniqueItemDefinition.builder()
                    .id(id)
                    .name(String.valueOf(u.get("name")))
                    .baseId(String.valueOf(u.get("baseId")))
                    .iconKey(String.valueOf(u.get("iconKey")))
                    .requiredLevel(asInt(u.get("requiredLevel"), 1))
                    .itemLevel(asInt(u.get("itemLevel"), 45))
                    .flavorText(String.valueOf(u.getOrDefault("flavorText", "")))
                    .fixedModifiers(List.copyOf(fixedMods))
                    .build();
            uniquesById.put(id, def);
        }
    }

    public UniqueItemDefinition getUniqueById(String id) {
        return id != null ? uniquesById.get(id) : null;
    }

    public Collection<UniqueItemDefinition> getAllUniques() {
        return Collections.unmodifiableCollection(uniquesById.values());
    }

    @SuppressWarnings("unchecked")
    private AffixDefinition parseAffix(Map<String, Object> a, AffixCategory forcedCategory) {
        AffixCategory cat = forcedCategory != null
                ? forcedCategory
                : AffixCategory.valueOf(String.valueOf(a.get("category")));
        Set<ItemCategory> cats = EnumSet.noneOf(ItemCategory.class);
        List<String> rawCats = (List<String>) a.getOrDefault("categories", List.of());
        for (String c : rawCats) {
            cats.add(ItemCategory.valueOf(c));
        }
        ModifierCondition cond = a.containsKey("condition")
                ? ModifierCondition.valueOf(String.valueOf(a.get("condition")))
                : ModifierCondition.ALWAYS;

        return AffixDefinition.builder()
                .id(String.valueOf(a.get("id")))
                .name(String.valueOf(a.get("name")))
                .category(cat)
                .stat(StatType.valueOf(String.valueOf(a.get("stat"))))
                .op(ModifierOp.valueOf(String.valueOf(a.get("op"))))
                .minValue(asFloat(a.get("minValue"), 0f))
                .maxValue(asFloat(a.get("maxValue"), 0f))
                .secondaryMin(asFloat(a.get("secondaryMin"), 0f))
                .secondaryMax(asFloat(a.get("secondaryMax"), 0f))
                .weight(asInt(a.get("weight"), 500))
                .exclusivityGroup(a.containsKey("exclusivityGroup") ? String.valueOf(a.get("exclusivityGroup")) : null)
                .compatibleCategories(Collections.unmodifiableSet(cats))
                .condition(cond)
                .build();
    }

    public ItemLevelBracket getBracketForItemLevel(int itemLevel) {
        int clamped = Math.max(1, itemLevel);
        for (ItemLevelBracket b : brackets) {
            if (b.contains(clamped)) return b;
        }
        return brackets.isEmpty() ? new ItemLevelBracket(1, 999, 2, 2) : brackets.get(brackets.size() - 1);
    }

    public int getMaxPrefixes(ItemRarity rarity, int itemLevel) {
        ItemLevelBracket b = getBracketForItemLevel(itemLevel);
        RarityCapacity rc = rarityCaps.getOrDefault(rarity, new RarityCapacity(0, 0, 0));
        return Math.min(b.maxPrefixes(), rc.maxPrefixes());
    }

    public int getMaxSuffixes(ItemRarity rarity, int itemLevel) {
        ItemLevelBracket b = getBracketForItemLevel(itemLevel);
        RarityCapacity rc = rarityCaps.getOrDefault(rarity, new RarityCapacity(0, 0, 0));
        return Math.min(b.maxSuffixes(), rc.maxSuffixes());
    }

    public RarityCapacity getRarityCapacity(ItemRarity rarity) {
        return rarityCaps.getOrDefault(rarity, new RarityCapacity(0, 0, 0));
    }

    public ItemBaseDefinition getBaseById(String id) {
        return id != null ? basesById.get(id) : null;
    }

    public ItemBaseDefinition getBaseByName(String name) {
        return name != null ? basesByName.get(name.toLowerCase()) : null;
    }

    public Collection<ItemBaseDefinition> getAllBases() {
        return Collections.unmodifiableCollection(basesById.values());
    }

    public List<ItemBaseDefinition> getBasesByCategory(ItemCategory category) {
        List<ItemBaseDefinition> out = new ArrayList<>();
        for (ItemBaseDefinition b : basesById.values()) {
            if (b.getCategory() == category) out.add(b);
        }
        return out;
    }

    public AffixDefinition getAffixById(String id) {
        return id != null ? affixesById.get(id) : null;
    }

    public List<AffixDefinition> getEligiblePrefixes(ItemCategory cat) {
        return prefixes.stream().filter(a -> a.supportsCategory(cat)).toList();
    }

    public List<AffixDefinition> getEligibleSuffixes(ItemCategory cat) {
        return suffixes.stream().filter(a -> a.supportsCategory(cat)).toList();
    }

    public List<AffixDefinition> getEligibleCorruptionImplicits(ItemCategory cat) {
        return corruptionImplicits.stream().filter(a -> a.supportsCategory(cat)).toList();
    }

    public AffixDefinition pickWeighted(List<AffixDefinition> pool, java.util.Random rng) {
        if (pool == null || pool.isEmpty()) return null;
        int totalWeight = 0;
        for (AffixDefinition def : pool) totalWeight += Math.max(1, def.getWeight());
        int roll = rng.nextInt(totalWeight);
        int acc = 0;
        for (AffixDefinition def : pool) {
            acc += Math.max(1, def.getWeight());
            if (roll < acc) return def;
        }
        return pool.get(pool.size() - 1);
    }

    public AffixDefinition pickWeighted(List<AffixDefinition> pool) {
        return pickWeighted(pool, ThreadLocalRandom.current());
    }

    private float computeDefaultBaseFocus(ItemCategory cat, int reqLv) {
        int lv = Math.max(1, reqLv);
        return switch (cat) {
            case BODY_ARMOUR, TWO_HAND_SWORD, TWO_HAND_AXE, TWO_HAND_MACE, STAFF, BOW ->
                    Math.round(12f + (lv - 1) * 0.65f);
            case HELMET, AMULET, SHIELD, ONE_HAND_SWORD, ONE_HAND_AXE, ONE_HAND_MACE, DAGGER, WAND ->
                    Math.round(8f + (lv - 1) * 0.40f);
            case GLOVES, BOOTS, BELT, RING ->
                    Math.round(5f + (lv - 1) * 0.28f);
        };
    }

    private int asInt(Object o, int def) {
        return (o instanceof Number n) ? n.intValue() : def;
    }

    private float asFloat(Object o, float def) {
        return (o instanceof Number n) ? n.floatValue() : def;
    }
}
