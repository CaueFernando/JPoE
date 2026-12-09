package com.jpoe.service;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.AffixCategory;
import com.jpoe.domain.CharacterClass;
import com.jpoe.domain.EquipmentSlot;
import com.jpoe.domain.GemColor;
import com.jpoe.domain.HotbarSlot;
import com.jpoe.domain.InventoryGrid;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemCategory;
import com.jpoe.domain.ItemRarity;
import com.jpoe.domain.ItemSocket;
import com.jpoe.domain.ItemType;
import com.jpoe.domain.RolledModifier;
import com.jpoe.domain.SkillTag;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SupportGemType;
import com.jpoe.engine.modifier.ModifierCondition;
import com.jpoe.engine.modifier.ModifierOp;
import com.jpoe.engine.modifier.StatType;
import com.jpoe.game.entity.Player;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Atomic Character Persistence Service shared between Single-Player and LAN Co-op sessions.
 *
 * Guarantees:
 * - Full fidelity serialization of Character class, level, XP, passives (649-node tree),
 *   active flat-reservation auras, hotbar bindings, unlocked areas, all 10 equipped slots,
 *   10x5 matrix inventory grid, sockets/links/gems, natural implicits, corruption implicits,
 *   and exact original base affix rolls.
 * - Atomic temp-file write + move to prevent save corruption on abrupt disconnects.
 * - Anti-duplication item UUID invariant check on save and load!
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CharacterSaveService {

    private final GameBalanceProperties balance;
    private final PassiveTreeService passiveTreeService;

    public record CharacterSummary(String characterId, String name, CharacterClass characterClass, int level, String currentAreaId) {}

    public record LoadedCharacter(
            String characterId,
            String name,
            CharacterClass characterClass,
            String currentAreaId,
            Set<String> unlockedAreas,
            Player player
    ) {}

    public Path getSavesDirectory() {
        return Path.of(balance.getSaves().getDirectory());
    }

    public Path saveCharacter(String characterId, String name, CharacterClass charClass,
                              String currentAreaId, Set<String> unlockedAreas, Player player) throws IOException {
        return saveCharacterToDir(getSavesDirectory(), characterId, name, charClass, currentAreaId, unlockedAreas, player);
    }

    public Path saveCharacterToDir(Path dir, String characterId, String name, CharacterClass charClass,
                                   String currentAreaId, Set<String> unlockedAreas, Player player) throws IOException {
        validateNoDuplicateItems(player);
        Files.createDirectories(dir);

        String safeId = sanitizeId(characterId);
        Map<String, Object> root = new LinkedHashMap<>();
        root.put("schemaVersion", 2);
        root.put("characterId", safeId);
        root.put("name", name != null ? name : "Exile");
        root.put("characterClass", (charClass != null ? charClass : CharacterClass.PEDREIRO).name());
        root.put("level", player.getLevel());
        root.put("xp", player.getXp());
        root.put("xpToNextLevel", player.getXpToNextLevel());
        root.put("unspentPassivePoints", player.getUnspentPassivePoints());
        root.put("gold", player.getGold());
        root.put("currentAreaId", currentAreaId != null ? currentAreaId : "twilight_strand");
        root.put("unlockedAreas", new ArrayList<>(unlockedAreas != null ? unlockedAreas : Set.of("twilight_strand")));
        root.put("allocatedPassives", new ArrayList<>(player.getAllocatedPassives()));
        root.put("activeAuras", new ArrayList<>(player.getActiveAuraIds()));

        Map<String, String> hotbar = new LinkedHashMap<>();
        for (HotbarSlot slot : HotbarSlot.values()) {
            SkillType st = player.getBoundSkill(slot);
            if (st != null) hotbar.put(slot.name(), st.name());
        }
        root.put("hotbar", hotbar);

        // Persist Skill Codex (learned skills/supports + configured 6 active slots & their supports)
        com.jpoe.domain.SkillCodex codex = player.getSkillCodex();
        if (codex != null) {
            Map<String, Object> codexMap = new LinkedHashMap<>();
            codexMap.put("unlockedSkills", codex.getUnlockedSkills().stream().map(Enum::name).toList());
            codexMap.put("unlockedSupports", codex.getUnlockedSupports().stream().map(Enum::name).toList());
            List<Map<String, Object>> slotMaps = new ArrayList<>();
            for (com.jpoe.domain.SkillCodex.ActiveSkillSlot slot : codex.getActiveSlots()) {
                Map<String, Object> sm = new LinkedHashMap<>();
                if (slot.getSkill() != null) sm.put("skill", slot.getSkill().name());
                sm.put("supports", slot.getSupports().stream().map(Enum::name).toList());
                slotMaps.add(sm);
            }
            codexMap.put("activeSlots", slotMaps);
            root.put("skillCodex", codexMap);
        }

        Map<String, Object> equipped = new LinkedHashMap<>();
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            Item it = player.getEquipped(slot);
            if (it != null) equipped.put(slot.name(), serializeItem(it));
        }
        root.put("equipped", equipped);

        List<Map<String, Object>> gridList = new ArrayList<>();
        for (InventoryGrid.PlacedItem pi : player.getInventoryGrid().getItems()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("col", pi.col());
            entry.put("row", pi.row());
            entry.put("item", serializeItem(pi.item()));
            gridList.add(entry);
        }
        root.put("inventory", gridList);

        List<Map<String, Object>> stashList = new ArrayList<>();
        for (InventoryGrid.PlacedItem pi : player.getStashGrid().getItems()) {
            Map<String, Object> entry = new LinkedHashMap<>();
            entry.put("col", pi.col());
            entry.put("row", pi.row());
            entry.put("item", serializeItem(pi.item()));
            stashList.add(entry);
        }
        root.put("stash", stashList);

        DumperOptions opts = new DumperOptions();
        opts.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opts.setPrettyFlow(true);
        Yaml yaml = new Yaml(opts);

        Path targetFile = dir.resolve(safeId + ".yml");
        Path tempFile = dir.resolve(safeId + ".yml.tmp");
        Files.writeString(tempFile, yaml.dump(root), StandardCharsets.UTF_8);
        try {
            Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException atomicUnsupported) {
            Files.move(tempFile, targetFile, StandardCopyOption.REPLACE_EXISTING);
        }
        return targetFile;
    }

    public Optional<LoadedCharacter> loadCharacter(String characterId) {
        return loadCharacterFromDir(getSavesDirectory(), characterId);
    }

    public boolean deleteCharacter(String characterId) {
        return deleteCharacterFromDir(getSavesDirectory(), characterId);
    }

    public boolean deleteCharacterFromDir(Path dir, String characterId) {
        try {
            Path file = dir.resolve(sanitizeId(characterId) + ".yml");
            return Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Failed to delete character {}: {}", characterId, e.getMessage());
            return false;
        }
    }

    @SuppressWarnings("unchecked")
    public Optional<LoadedCharacter> loadCharacterFromDir(Path dir, String characterId) {
        Path file = dir.resolve(sanitizeId(characterId) + ".yml");
        if (!Files.exists(file)) return Optional.empty();
        try {
            Yaml yaml = new Yaml();
            Map<String, Object> root = (Map<String, Object>) yaml.load(Files.readString(file, StandardCharsets.UTF_8));
            if (root == null) return Optional.empty();

            String id = String.valueOf(root.get("characterId"));
            String name = String.valueOf(root.getOrDefault("name", "Exile"));
            CharacterClass charClass = CharacterClass.fromSaveName(String.valueOf(root.getOrDefault("characterClass", "PEDREIRO")));
            String currentArea = String.valueOf(root.getOrDefault("currentAreaId", "twilight_strand"));
            Set<String> unlocked = new LinkedHashSet<>((List<String>) root.getOrDefault("unlockedAreas", List.of("twilight_strand")));

            Player player = new Player(balance, null, 240f, 320f, charClass);
            player.setLevel(asInt(root.get("level"), 1));
            player.setXp(asInt(root.get("xp"), 0));
            player.setXpToNextLevel(asInt(root.get("xpToNextLevel"), 80));
            player.setUnspentPassivePoints(asInt(root.get("unspentPassivePoints"), 0));
            player.setGold(asInt(root.get("gold"), 80));

            // Restore 12x8 Stash grid
            List<Map<String, Object>> stashList = (List<Map<String, Object>>) root.getOrDefault("stash", List.of());
            for (Map<String, Object> entry : stashList) {
                int col = asInt(entry.get("col"), 0);
                int row = asInt(entry.get("row"), 0);
                Item item = deserializeItem((Map<String, Object>) entry.get("item"));
                if (item != null) {
                    if (player.getStashGrid().canPlaceEmpty(col, row, item.getGridWidth(), item.getGridHeight())) {
                        player.getStashGrid().placeAt(item, col, row);
                    } else {
                        player.getStashGrid().autoAdd(item);
                    }
                }
            }

            // Restore allocated passives and recompute PassiveTotals
            player.getAllocatedPassives().clear();
            List<String> allocList = (List<String>) root.getOrDefault("allocatedPassives", List.of(PassiveTreeService.START_NODE_ID));
            for (String nodeId : allocList) {
                if (passiveTreeService.getNode(nodeId) != null) {
                    player.getAllocatedPassives().add(nodeId);
                }
            }
            if (player.getAllocatedPassives().isEmpty()) {
                player.getAllocatedPassives().add(charClass.getStartPassiveNodeId());
            }
            player.setPassives(passiveTreeService.computeTotals(player.getAllocatedPassives()));

            // Restore all 10 equipped slots
            Map<String, Map<String, Object>> eqMap = (Map<String, Map<String, Object>>) root.getOrDefault("equipped", Map.of());
            for (Map.Entry<String, Map<String, Object>> e : eqMap.entrySet()) {
                EquipmentSlot slot = EquipmentSlot.valueOf(e.getKey());
                player.getEquipment().setRaw(slot, deserializeItem(e.getValue()));
            }

            // Restore 10x5 matrix inventory grid
            List<Map<String, Object>> invList = (List<Map<String, Object>>) root.getOrDefault("inventory", List.of());
            for (Map<String, Object> entry : invList) {
                int col = asInt(entry.get("col"), 0);
                int row = asInt(entry.get("row"), 0);
                Item item = deserializeItem((Map<String, Object>) entry.get("item"));
                if (player.getInventoryGrid().canPlaceEmpty(col, row, item.getGridWidth(), item.getGridHeight())) {
                    player.getInventoryGrid().placeAt(item, col, row);
                } else {
                    player.getInventoryGrid().autoAdd(item);
                }
            }

            // Restore Hotbar bindings
            player.getHotbarBindings().clear();
            Map<String, String> hbMap = (Map<String, String>) root.getOrDefault("hotbar", Map.of());
            for (Map.Entry<String, String> e : hbMap.entrySet()) {
                player.bindSkill(HotbarSlot.valueOf(e.getKey()), SkillType.valueOf(e.getValue()));
            }

            // Restore Skill Codex (if present; schemaVersion 1 saves keep default starter Codex)
            if (root.containsKey("skillCodex") && root.get("skillCodex") instanceof Map<?, ?> rawCodex) {
                Map<String, Object> codexMap = (Map<String, Object>) rawCodex;
                com.jpoe.domain.SkillCodex codex = player.getSkillCodex();
                codex.clearAll();
                for (String s : (List<String>) codexMap.getOrDefault("unlockedSkills", List.of())) {
                    codex.learnSkill(SkillType.valueOf(s));
                }
                for (String s : (List<String>) codexMap.getOrDefault("unlockedSupports", List.of())) {
                    codex.learnSupport(SupportGemType.valueOf(s));
                }
                List<Map<String, Object>> slotMaps = (List<Map<String, Object>>) codexMap.getOrDefault("activeSlots", List.of());
                for (int i = 0; i < slotMaps.size() && i < com.jpoe.domain.SkillCodex.MAX_ACTIVE_SLOTS; i++) {
                    Map<String, Object> sm = slotMaps.get(i);
                    if (sm.containsKey("skill") && sm.get("skill") != null) {
                        codex.setActiveSlotSkill(i, SkillType.valueOf(String.valueOf(sm.get("skill"))));
                        for (String supName : (List<String>) sm.getOrDefault("supports", List.of())) {
                            codex.addSupportToSlot(i, SupportGemType.valueOf(supName));
                        }
                    }
                }
            }

            // Restore Active Flat-Reservation Auras (re-validated against max mana!)
            List<String> auras = (List<String>) root.getOrDefault("activeAuras", List.of());
            for (String auraId : auras) {
                player.activateAura(auraId);
            }

            // Refill resources cleanly & verify zero item duplication
            player.setLife(player.getMaxLife());
            player.setMana(player.getAvailableMaxMana());
            player.setEnergyShield(player.getMaxEnergyShield());
            validateNoDuplicateItems(player);

            return Optional.of(new LoadedCharacter(id, name, charClass, currentArea, unlocked, player));
        } catch (Exception e) {
            log.error("Failed to load character {}: {}", characterId, e.getMessage(), e);
            return Optional.empty();
        }
    }

    public List<CharacterSummary> listSavedCharacters() {
        return listSavedCharacters(getSavesDirectory());
    }

    public List<CharacterSummary> listSavedCharacters(Path dir) {
        if (!Files.exists(dir)) return List.of();
        List<CharacterSummary> out = new ArrayList<>();
        try (var stream = Files.list(dir)) {
            stream.filter(p -> p.toString().endsWith(".yml")).forEach(p -> {
                String id = p.getFileName().toString().replace(".yml", "");
                loadCharacterFromDir(dir, id).ifPresent(lc -> out.add(new CharacterSummary(
                        lc.characterId(), lc.name(), lc.characterClass(), lc.player().getLevel(), lc.currentAreaId()
                )));
            });
        } catch (IOException e) {
            log.warn("Could not list save directory {}: {}", dir, e.getMessage());
        }
        return out;
    }

    /** Anti-duplication check: ensures no two equipped, socketed, or inventory items share an ID! */
    public void validateNoDuplicateItems(Player player) {
        Set<String> seen = new HashSet<>();
        for (Item eq : player.getEquippedItems()) {
            registerUniqueItemId(eq, seen);
        }
        for (InventoryGrid.PlacedItem pi : player.getInventoryGrid().getItems()) {
            registerUniqueItemId(pi.item(), seen);
        }
        for (InventoryGrid.PlacedItem pi : player.getStashGrid().getItems()) {
            registerUniqueItemId(pi.item(), seen);
        }
    }

    private void registerUniqueItemId(Item item, Set<String> seen) {
        if (item == null) return;
        if (item.getId() == null || item.getId().isBlank()) {
            item.setId(UUID.randomUUID().toString().substring(0, 8));
        }
        if (!seen.add(item.getId())) {
            throw new IllegalStateException("Duplicate item UUID detected (anti-duplication guard): " + item.getId());
        }
        if (item.getSockets() != null) {
            for (ItemSocket s : item.getSockets()) {
                if (!s.isEmpty()) registerUniqueItemId(s.getSocketedGem(), seen);
            }
        }
    }

    private Map<String, Object> serializeItem(Item item) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", item.getId());
        m.put("name", item.getName());
        m.put("baseType", item.getBaseType());
        if (item.getBaseId() != null) m.put("baseId", item.getBaseId());
        if (item.getType() != null) m.put("type", item.getType().name());
        if (item.resolveCategory() != null) m.put("category", item.resolveCategory().name());
        if (item.getRarity() != null) m.put("rarity", item.getRarity().name());
        m.put("itemLevel", item.getItemLevel());
        m.put("requiredLevel", item.getRequiredLevel());
        m.put("reqStr", item.getReqStr());
        m.put("reqDex", item.getReqDex());
        m.put("reqInt", item.getReqInt());
        m.put("iconKey", item.getIconKey());
        m.put("gridWidth", item.getGridWidth());
        m.put("gridHeight", item.getGridHeight());
        if (item.getStackCount() > 1 || item.isStackable()) {
            m.put("stackCount", Math.max(1, item.getStackCount()));
            m.put("maxStackSize", item.getEffectiveMaxStackSize());
        }
        m.put("minDamage", item.getMinDamage());
        m.put("maxDamage", item.getMaxDamage());
        m.put("baseArmour", item.getBaseArmour());
        m.put("baseEvasion", item.getBaseEvasion());
        m.put("baseEnergyShield", item.getBaseEnergyShield());
        m.put("baseBlockChance", item.getBaseBlockChance());
        m.put("baseFocus", item.getBaseFocus());
        m.put("maxSockets", item.getMaxSockets());
        if (item.getEssenceStoneId() != null) m.put("essenceStoneId", item.getEssenceStoneId());
        if (item.getGrantedSkill() != null) m.put("grantedSkill", item.getGrantedSkill().name());
        if (item.getSupportGemType() != null) m.put("supportGemType", item.getSupportGemType().name());
        if (item.getGemColor() != null) m.put("gemColor", item.getGemColor().name());

        if (item.getNaturalImplicits() != null && !item.getNaturalImplicits().isEmpty()) {
            m.put("naturalImplicits", item.getNaturalImplicits().stream().map(this::serializeMod).toList());
        }
        if (item.getCorruptionImplicit() != null) {
            m.put("corruptionImplicit", serializeMod(item.getCorruptionImplicit()));
        }
        if (item.getExplicitModifiers() != null && !item.getExplicitModifiers().isEmpty()) {
            m.put("explicitModifiers", item.getExplicitModifiers().stream().map(this::serializeMod).toList());
        }
        if (item.getSockets() != null && !item.getSockets().isEmpty()) {
            List<Map<String, Object>> sList = new ArrayList<>();
            for (ItemSocket s : item.getSockets()) {
                Map<String, Object> sm = new LinkedHashMap<>();
                sm.put("color", s.getColor().name());
                sm.put("linkedToNext", s.isLinkedToNext());
                if (!s.isEmpty()) sm.put("gem", serializeItem(s.getSocketedGem()));
                sList.add(sm);
            }
            m.put("sockets", sList);
        }
        if (item.getAffixes() != null && !item.getAffixes().isEmpty()) {
            m.put("affixes", new ArrayList<>(item.getAffixes()));
        }
        return m;
    }

    @SuppressWarnings("unchecked")
    private Item deserializeItem(Map<String, Object> m) {
        Item.ItemBuilder b = Item.builder()
                .id(String.valueOf(m.get("id")))
                .name(String.valueOf(m.get("name")))
                .baseType(String.valueOf(m.getOrDefault("baseType", "")))
                .baseId(m.containsKey("baseId") ? String.valueOf(m.get("baseId")) : null)
                .type(m.containsKey("type") ? ItemType.valueOf(String.valueOf(m.get("type"))) : ItemType.ARMOR)
                .category(m.containsKey("category") ? ItemCategory.valueOf(String.valueOf(m.get("category"))) : null)
                .rarity(m.containsKey("rarity") ? ItemRarity.valueOf(String.valueOf(m.get("rarity"))) : ItemRarity.NORMAL)
                .itemLevel(asInt(m.get("itemLevel"), 1))
                .requiredLevel(asInt(m.get("requiredLevel"), 1))
                .reqStr(asInt(m.get("reqStr"), 0))
                .reqDex(asInt(m.get("reqDex"), 0))
                .reqInt(asInt(m.get("reqInt"), 0))
                .iconKey(String.valueOf(m.getOrDefault("iconKey", "axe")))
                .gridWidth(asInt(m.get("gridWidth"), 1))
                .gridHeight(asInt(m.get("gridHeight"), 1))
                .stackCount(Math.max(1, asInt(m.get("stackCount"), 1)))
                .maxStackSize(asInt(m.get("maxStackSize"),
                        m.containsKey("type") && "CURRENCY".equals(String.valueOf(m.get("type")))
                                ? Item.CURRENCY_MAX_STACK : 1))
                .minDamage(asFloat(m.get("minDamage"), 0f))
                .maxDamage(asFloat(m.get("maxDamage"), 0f))
                .baseArmour(asFloat(m.get("baseArmour"), 0f))
                .baseEvasion(asFloat(m.get("baseEvasion"), 0f))
                .baseEnergyShield(asFloat(m.get("baseEnergyShield"), 0f))
                .baseBlockChance(asFloat(m.get("baseBlockChance"), 0f))
                .baseFocus(asFloat(m.get("baseFocus"), 0f))
                .maxSockets(asInt(m.get("maxSockets"), 0))
                .essenceStoneId(m.containsKey("essenceStoneId") ? String.valueOf(m.get("essenceStoneId")) : null)
                .grantedSkill(m.containsKey("grantedSkill") ? SkillType.valueOf(String.valueOf(m.get("grantedSkill"))) : null)
                .supportGemType(m.containsKey("supportGemType") ? SupportGemType.valueOf(String.valueOf(m.get("supportGemType"))) : null)
                .gemColor(m.containsKey("gemColor") ? GemColor.valueOf(String.valueOf(m.get("gemColor"))) : null);

        List<RolledModifier> natImps = new ArrayList<>();
        for (Map<String, Object> rm : (List<Map<String, Object>>) m.getOrDefault("naturalImplicits", List.of())) {
            natImps.add(deserializeMod(rm));
        }
        b.naturalImplicits(natImps);

        if (m.containsKey("corruptionImplicit")) {
            b.corruptionImplicit(deserializeMod((Map<String, Object>) m.get("corruptionImplicit")));
        }

        List<RolledModifier> expMods = new ArrayList<>();
        for (Map<String, Object> rm : (List<Map<String, Object>>) m.getOrDefault("explicitModifiers", List.of())) {
            expMods.add(deserializeMod(rm));
        }
        b.explicitModifiers(expMods);

        List<ItemSocket> sockets = new ArrayList<>();
        for (Map<String, Object> sm : (List<Map<String, Object>>) m.getOrDefault("sockets", List.of())) {
            GemColor col = GemColor.valueOf(String.valueOf(sm.get("color")));
            boolean linked = Boolean.TRUE.equals(sm.get("linkedToNext"));
            Item gem = sm.containsKey("gem") ? deserializeItem((Map<String, Object>) sm.get("gem")) : null;
            sockets.add(new ItemSocket(col, gem, linked));
        }
        b.sockets(sockets);

        List<String> aff = (List<String>) m.getOrDefault("affixes", List.of());
        b.affixes(new ArrayList<>(aff));

        return b.build();
    }

    private Map<String, Object> serializeMod(RolledModifier rm) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("affixId", rm.affixId());
        m.put("name", rm.name());
        m.put("category", rm.category().name());
        m.put("stat", rm.stat().name());
        m.put("op", rm.op().name());
        m.put("baseValue", rm.baseValue());
        m.put("baseMin", rm.baseMin());
        m.put("baseMax", rm.baseMax());
        m.put("condition", rm.condition().name());
        if (rm.exclusivityGroup() != null) m.put("exclusivityGroup", rm.exclusivityGroup());
        if (!rm.requiredTags().isEmpty()) {
            m.put("requiredTags", rm.requiredTags().stream().map(Enum::name).toList());
        }
        return m;
    }

    @SuppressWarnings("unchecked")
    private RolledModifier deserializeMod(Map<String, Object> m) {
        Set<SkillTag> tags = EnumSet.noneOf(SkillTag.class);
        for (String t : (List<String>) m.getOrDefault("requiredTags", List.of())) {
            tags.add(SkillTag.valueOf(t));
        }
        return new RolledModifier(
                String.valueOf(m.get("affixId")),
                String.valueOf(m.get("name")),
                AffixCategory.valueOf(String.valueOf(m.get("category"))),
                StatType.valueOf(String.valueOf(m.get("stat"))),
                ModifierOp.valueOf(String.valueOf(m.get("op"))),
                asFloat(m.get("baseValue"), 0f),
                asFloat(m.get("baseMin"), 0f),
                asFloat(m.get("baseMax"), 0f),
                ModifierCondition.valueOf(String.valueOf(m.getOrDefault("condition", "ALWAYS"))),
                tags,
                m.containsKey("exclusivityGroup") ? String.valueOf(m.get("exclusivityGroup")) : null
        );
    }

    private String sanitizeId(String id) {
        if (id == null || id.isBlank()) return "exile_default";
        return id.replaceAll("[^a-zA-Z0-9_\\-]", "_");
    }

    private int asInt(Object o, int def) { return (o instanceof Number n) ? n.intValue() : def; }
    private float asFloat(Object o, float def) { return (o instanceof Number n) ? n.floatValue() : def; }
}
