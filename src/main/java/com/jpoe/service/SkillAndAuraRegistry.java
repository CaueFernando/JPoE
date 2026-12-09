package com.jpoe.service;

import com.jpoe.domain.AuraDefinition;
import com.jpoe.domain.GemColor;
import com.jpoe.domain.SkillDefinition;
import com.jpoe.domain.SkillTag;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SupportDefinition;
import com.jpoe.domain.SupportGemType;
import com.jpoe.engine.modifier.Modifier;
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

/**
 * Data-driven registry loading {@code data/skills.yml}, {@code data/supports.yml}, and {@code data/auras.yml}.
 * Provides tag-based support compatibility, modifier generation for ModifierEngine,
 * and flat-mana-reservation Aura scaling (ready for single-player and LAN party sharing).
 */
@Slf4j
@Service
public class SkillAndAuraRegistry {

    private static volatile SkillAndAuraRegistry defaultInstance;

    private final Map<SkillType, SkillDefinition> skillsByType = new EnumMap<>(SkillType.class);
    private final Map<SupportGemType, SupportDefinition> supportsByType = new EnumMap<>(SupportGemType.class);
    private final Map<String, SupportDefinition> supportsById = new LinkedHashMap<>();
    private final Map<String, AuraDefinition> aurasById = new LinkedHashMap<>();

    // Data-driven Focus Budget & Deterministic Skill/Support Unlock Progression (data/focus_rules.yml)
    private int baseCharacterFocus = 25;
    private int focusPerLevel = 1;
    private List<Integer> supportSlotCosts = List.of(0, 10, 25, 45, 70);
    private final Map<SkillType, Integer> skillUnlockLevels = new EnumMap<>(SkillType.class);
    private final Map<SupportGemType, Integer> supportUnlockLevels = new EnumMap<>(SupportGemType.class);

    public SkillAndAuraRegistry() {
        loadSkills();
        loadSupports();
        loadAuras();
        loadFocusRules();
        defaultInstance = this;
        log.info("SkillAndAuraRegistry loaded: {} skills, {} supports, {} flat-reservation auras, focus slot costs={}",
                skillsByType.size(), supportsById.size(), aurasById.size(), supportSlotCosts);
    }

    public static SkillAndAuraRegistry getDefault() {
        if (defaultInstance == null) {
            synchronized (SkillAndAuraRegistry.class) {
                if (defaultInstance == null) {
                    defaultInstance = new SkillAndAuraRegistry();
                }
            }
        }
        return defaultInstance;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadYaml(String path) {
        Yaml yaml = new Yaml();
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Missing data file: " + path);
            Object parsed = yaml.load(in);
            return (parsed instanceof Map<?, ?> m) ? (Map<String, Object>) m : Map.of();
        } catch (Exception e) {
            throw new IllegalStateException("Failed loading " + path + ": " + e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private void loadSkills() {
        Map<String, Object> root = loadYaml("data/skills.yml");
        List<Map<String, Object>> list = (List<Map<String, Object>>) root.getOrDefault("skills", List.of());
        for (Map<String, Object> s : list) {
            SkillType st = SkillType.valueOf(String.valueOf(s.get("skillType")));
            SkillDefinition def = SkillDefinition.builder()
                    .id(String.valueOf(s.get("id")))
                    .skillType(st)
                    .name(String.valueOf(s.get("name")))
                    .gemColor(GemColor.valueOf(String.valueOf(s.get("gemColor"))))
                    .manaCost(asFloat(s.get("manaCost"), 0f))
                    .baseCooldown(asFloat(s.get("baseCooldown"), 0.75f))
                    .damageMultiplier(asFloat(s.get("damageMultiplier"), 1.0f))
                    .baseRadius(asFloat(s.get("baseRadius"), 0f))
                    .baseDuration(asFloat(s.get("baseDuration"), 0f))
                    .baseProjectiles(asInt(s.get("baseProjectiles"), 0))
                    .tags(parseTags((List<String>) s.get("tags")))
                    .build();
            skillsByType.put(st, def);
        }
    }

    @SuppressWarnings("unchecked")
    private void loadSupports() {
        Map<String, Object> root = loadYaml("data/supports.yml");
        List<Map<String, Object>> list = (List<Map<String, Object>>) root.getOrDefault("supports", List.of());
        for (Map<String, Object> s : list) {
            String id = String.valueOf(s.get("id"));
            SupportGemType st = s.containsKey("supportType") ? SupportGemType.valueOf(String.valueOf(s.get("supportType"))) : null;
            List<Modifier> mods = parseModifiers((List<Map<String, Object>>) s.get("modifiers"), "support:" + id);
            SupportDefinition def = SupportDefinition.builder()
                    .id(id)
                    .supportType(st)
                    .name(String.valueOf(s.get("name")))
                    .badge(String.valueOf(s.getOrDefault("badge", "?")))
                    .gemColor(GemColor.valueOf(String.valueOf(s.get("gemColor"))))
                    .manaMultiplier(asFloat(s.get("manaMultiplier"), 1.15f))
                    .requiredAllTags(parseTags((List<String>) s.get("requiredAllTags")))
                    .requiredAnyTags(parseTags((List<String>) s.get("requiredAnyTags")))
                    .excludedTags(parseTags((List<String>) s.get("excludedTags")))
                    .modifiers(mods)
                    .build();
            supportsById.put(id, def);
            if (st != null) supportsByType.put(st, def);
        }
    }

    @SuppressWarnings("unchecked")
    private void loadAuras() {
        Map<String, Object> root = loadYaml("data/auras.yml");
        List<Map<String, Object>> list = (List<Map<String, Object>>) root.getOrDefault("auras", List.of());
        for (Map<String, Object> a : list) {
            String id = String.valueOf(a.get("id"));
            List<Modifier> mods = parseModifiers((List<Map<String, Object>>) a.get("modifiers"), "aura:" + id);
            AuraDefinition def = AuraDefinition.builder()
                    .id(id)
                    .name(String.valueOf(a.get("name")))
                    .gemColor(GemColor.valueOf(String.valueOf(a.get("gemColor"))))
                    .flatManaReservation(asFloat(a.get("flatManaReservation"), 100f))
                    .baseRadius(asFloat(a.get("baseRadius"), 360f))
                    .description(String.valueOf(a.getOrDefault("description", "")))
                    .tags(parseTags((List<String>) a.get("tags")))
                    .modifiers(mods)
                    .build();
            aurasById.put(id, def);
        }
    }

    private Set<SkillTag> parseTags(List<String> raw) {
        if (raw == null || raw.isEmpty()) return Collections.emptySet();
        EnumSet<SkillTag> set = EnumSet.noneOf(SkillTag.class);
        for (String t : raw) set.add(SkillTag.valueOf(t));
        return Collections.unmodifiableSet(set);
    }

    private List<Modifier> parseModifiers(List<Map<String, Object>> raw, String src) {
        if (raw == null || raw.isEmpty()) return List.of();
        List<Modifier> out = new ArrayList<>(raw.size());
        for (Map<String, Object> m : raw) {
            StatType st = StatType.valueOf(String.valueOf(m.get("stat")));
            ModifierOp op = ModifierOp.valueOf(String.valueOf(m.get("op")));
            float val = asFloat(m.get("value"), 0f);
            float lo = asFloat(m.get("minValue"), 0f);
            float hi = asFloat(m.get("maxValue"), 0f);
            ModifierCondition cond = m.containsKey("condition")
                    ? ModifierCondition.valueOf(String.valueOf(m.get("condition")))
                    : ModifierCondition.ALWAYS;
            out.add(new Modifier(st, op, hi > 0f ? (lo + hi) * 0.5f : val, lo, hi, cond, Set.of(), src));
        }
        return List.copyOf(out);
    }

    @SuppressWarnings("unchecked")
    private void loadFocusRules() {
        Map<String, Object> root = loadYaml("data/focus_rules.yml");
        Map<String, Object> focusMap = (Map<String, Object>) root.getOrDefault("focus", Map.of());
        baseCharacterFocus = asInt(focusMap.get("baseCharacterFocus"), 25);
        focusPerLevel = asInt(focusMap.get("focusPerLevel"), 1);
        List<?> rawCosts = (List<?>) focusMap.getOrDefault("supportSlotCosts", List.of(0, 10, 25, 45, 70));
        List<Integer> parsedCosts = new ArrayList<>();
        for (Object c : rawCosts) {
            parsedCosts.add(asInt(c, 0));
        }
        if (!parsedCosts.isEmpty()) {
            supportSlotCosts = List.copyOf(parsedCosts);
        }
        Map<String, Object> sUnlocks = (Map<String, Object>) root.getOrDefault("skillUnlocks", Map.of());
        for (var e : sUnlocks.entrySet()) {
            try {
                skillUnlockLevels.put(SkillType.valueOf(e.getKey()), asInt(e.getValue(), 1));
            } catch (IllegalArgumentException ignored) {}
        }
        Map<String, Object> supUnlocks = (Map<String, Object>) root.getOrDefault("supportUnlocks", Map.of());
        for (var e : supUnlocks.entrySet()) {
            try {
                supportUnlockLevels.put(SupportGemType.valueOf(e.getKey()), asInt(e.getValue(), 1));
            } catch (IllegalArgumentException ignored) {}
        }
    }

    public int getBaseCharacterFocus() { return baseCharacterFocus; }
    public int getFocusPerLevel() { return focusPerLevel; }
    public List<Integer> getSupportSlotCosts() { return supportSlotCosts; }

    public int getSkillUnlockLevel(SkillType skill) {
        return skillUnlockLevels.getOrDefault(skill, 1);
    }

    public int getSupportUnlockLevel(SupportGemType support) {
        return supportUnlockLevels.getOrDefault(support, 1);
    }

    public Map<SkillType, Integer> getSkillUnlockLevels() {
        return Collections.unmodifiableMap(skillUnlockLevels);
    }

    public Map<SupportGemType, Integer> getSupportUnlockLevels() {
        return Collections.unmodifiableMap(supportUnlockLevels);
    }

    public SkillDefinition getSkill(SkillType type) {
        return type != null ? skillsByType.get(type) : null;
    }

    public SupportDefinition getSupport(SupportGemType type) {
        return type != null ? supportsByType.get(type) : null;
    }

    public SupportDefinition getSupportById(String id) {
        return id != null ? supportsById.get(id) : null;
    }

    public AuraDefinition getAura(String id) {
        return id != null ? aurasById.get(id) : null;
    }

    public Collection<AuraDefinition> getAllAuras() {
        return Collections.unmodifiableCollection(aurasById.values());
    }

    public Collection<SupportDefinition> getAllSupports() {
        return Collections.unmodifiableCollection(supportsById.values());
    }

    /**
     * Filters linked {@link SupportGemType}s strictly by {@link SkillTag} compatibility for the target skill.
     */
    public List<SupportGemType> filterCompatibleSupports(SkillType skill, List<SupportGemType> linkedSupports) {
        if (skill == null || linkedSupports == null || linkedSupports.isEmpty()) return List.of();
        SkillDefinition def = skillsByType.get(skill);
        Set<SkillTag> tags = (def != null && !def.getTags().isEmpty()) ? def.getTags() : skill.getTags();
        List<SupportGemType> compatible = new ArrayList<>();
        for (SupportGemType sup : linkedSupports) {
            SupportDefinition sDef = supportsByType.get(sup);
            if (sDef == null || sDef.isCompatibleWith(tags)) {
                compatible.add(sup);
            }
        }
        return compatible;
    }

    /**
     * Collects all {@link Modifier}s granted by tag-compatible linked supports for injection into {@code ModifierEngine}.
     */
    public List<Modifier> collectSupportModifiers(SkillType skill, List<SupportGemType> compatibleSupports) {
        if (compatibleSupports == null || compatibleSupports.isEmpty()) return List.of();
        List<Modifier> out = new ArrayList<>();
        for (SupportGemType sup : compatibleSupports) {
            SupportDefinition sDef = supportsByType.get(sup);
            if (sDef != null && sDef.getModifiers() != null) {
                out.addAll(sDef.getModifiers());
            }
        }
        return out;
    }

    /**
     * Computes shareable Aura modifier bundle for a caster (used both locally and for nearby LAN party members!).
     */
    public record PartyAuraBundle(String casterId, String auraId, float effectiveRadius, List<Modifier> modifiers) {}

    public List<PartyAuraBundle> buildShareableAuraBundles(String casterId, Set<String> activeAuraIds,
                                                           float auraEffectMultiplier, float auraAreaMultiplier) {
        if (activeAuraIds == null || activeAuraIds.isEmpty()) return List.of();
        List<PartyAuraBundle> out = new ArrayList<>(activeAuraIds.size());
        for (String auraId : activeAuraIds) {
            AuraDefinition def = aurasById.get(auraId);
            if (def != null) {
                out.add(new PartyAuraBundle(
                        casterId,
                        auraId,
                        def.computeEffectiveRadius(auraAreaMultiplier),
                        def.buildScaledModifiers(auraEffectMultiplier, casterId)
                ));
            }
        }
        return out;
    }

    private int asInt(Object o, int def) { return (o instanceof Number n) ? n.intValue() : def; }
    private float asFloat(Object o, float def) { return (o instanceof Number n) ? n.floatValue() : def; }
}
