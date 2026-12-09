package com.jpoe.service;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.AreaDefinition;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemBaseDefinition;
import com.jpoe.domain.ItemRarity;
import com.jpoe.domain.MonsterModDefinition;
import com.jpoe.domain.MonsterRarity;
import com.jpoe.game.entity.Enemy;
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
import java.util.concurrent.ThreadLocalRandom;

/**
 * Data-driven Area Progression, Monster Rarity (Normal/Magic/Rare/Boss), and Party Difficulty/Loot Scaling Service.
 * Designed for shared authoritative use across both Single-Player and LAN Co-op (1–4 players, configurable).
 */
@Slf4j
@Service
public class ProgressionService {

    private final GameBalanceProperties balance;
    private final ItemDataRegistry itemDataRegistry;
    private final CraftingService craftingService;
    private final LootService lootService;

    private final Map<String, AreaDefinition> areasById = new LinkedHashMap<>();
    private final List<MonsterModDefinition> monsterMods = new ArrayList<>();

    public ProgressionService(GameBalanceProperties balance,
                              ItemDataRegistry itemDataRegistry,
                              CraftingService craftingService,
                              LootService lootService) {
        this.balance = balance;
        this.itemDataRegistry = itemDataRegistry;
        this.craftingService = craftingService;
        this.lootService = lootService;
        loadAreas();
        loadMonsterMods();
        log.info("ProgressionService loaded: {} areas, {} monster mods (max LAN party size={})",
                areasById.size(), monsterMods.size(), balance.getNetwork().getMaxPlayers());
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> loadYaml(String path) {
        Yaml yaml = new Yaml();
        try (InputStream in = getClass().getClassLoader().getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("Missing progression resource: " + path);
            Object parsed = yaml.load(in);
            return (parsed instanceof Map<?, ?> m) ? (Map<String, Object>) m : Map.of();
        } catch (Exception e) {
            throw new IllegalStateException("Failed loading " + path + ": " + e.getMessage(), e);
        }
    }

    @SuppressWarnings("unchecked")
    private void loadAreas() {
        Map<String, Object> root = loadYaml("data/areas.yml");
        List<Map<String, Object>> list = (List<Map<String, Object>>) root.getOrDefault("areas", List.of());
        for (Map<String, Object> a : list) {
            AreaDefinition def = AreaDefinition.builder()
                    .id(String.valueOf(a.get("id")))
                    .name(String.valueOf(a.get("name")))
                    .act(asInt(a.get("act"), 1))
                    .monsterLevel(asInt(a.get("monsterLevel"), 1))
                    .magicChance(asFloat(a.get("magicChance"), 0.18f))
                    .rareChance(asFloat(a.get("rareChance"), 0.06f))
                    .lootQuantityMultiplier(asFloat(a.get("lootQuantityMultiplier"), 1.0f))
                    .bossName(String.valueOf(a.getOrDefault("bossName", "")))
                    .nextAreaId(String.valueOf(a.getOrDefault("nextAreaId", "")))
                    .safeZone(Boolean.TRUE.equals(a.get("safeZone")))
                    .build();
            areasById.put(def.getId(), def);
        }
    }

    @SuppressWarnings("unchecked")
    private void loadMonsterMods() {
        Map<String, Object> root = loadYaml("data/monster_mods.yml");
        List<Map<String, Object>> list = (List<Map<String, Object>>) root.getOrDefault("monsterMods", List.of());
        for (Map<String, Object> m : list) {
            monsterMods.add(MonsterModDefinition.builder()
                    .id(String.valueOf(m.get("id")))
                    .name(String.valueOf(m.get("name")))
                    .lifeMultiplier(asFloat(m.get("lifeMultiplier"), 1.0f))
                    .damageMultiplier(asFloat(m.get("damageMultiplier"), 1.0f))
                    .speedMultiplier(asFloat(m.get("speedMultiplier"), 1.0f))
                    .xpBonus(asFloat(m.get("xpBonus"), 0.20f))
                    .build());
        }
    }

    public AreaDefinition getArea(String id) {
        return areasById.get(id);
    }

    public Collection<AreaDefinition> getAllAreas() {
        return Collections.unmodifiableCollection(areasById.values());
    }

    public int clampPartySize(int partySize) {
        int max = Math.max(1, balance.getNetwork().getMaxPlayers());
        return Math.max(1, Math.min(max, partySize));
    }

    public MonsterRarity rollMonsterRarity(AreaDefinition area, Random rng) {
        if (area == null || rng == null) return MonsterRarity.NORMAL;
        double roll = rng.nextDouble();
        if (roll < area.getRareChance()) return MonsterRarity.RARE;
        if (roll < area.getRareChance() + area.getMagicChance()) return MonsterRarity.MAGIC;
        return MonsterRarity.NORMAL;
    }

    /**
     * Scales an enemy's life, damage, speed, XP, and modifiers based on Area Monster Level,
     * Monster Rarity (Normal/Magic/Rare/Unique Boss), and Party Size (1..maxPlayers for LAN Co-op!).
     */
    public void scaleEnemy(Enemy enemy, MonsterRarity rarity, AreaDefinition area, int partySize, Random rng) {
        if (enemy == null) return;
        int clampedParty = clampPartySize(partySize);
        int areaLevel = (area != null) ? Math.max(1, area.getMonsterLevel()) : 1;
        MonsterRarity r = (rarity != null) ? rarity : MonsterRarity.NORMAL;

        enemy.setRarity(r);
        enemy.getMonsterModNames().clear();

        // Area level scaling + Party size scaling (+60% monster life & +12% damage per extra party member)
        float levelScale = 1f + (areaLevel - 1) * 0.08f;
        float partyLifeScale = 1f + (clampedParty - 1) * 0.60f;
        float partyDmgScale = 1f + (clampedParty - 1) * 0.12f;

        float lifeMult = r.getLifeMultiplier() * levelScale * partyLifeScale;
        float dmgMult = r.getDamageMultiplier() * (1f + (areaLevel - 1) * 0.05f) * partyDmgScale;
        float speedMult = 1f;
        float xpMult = r.getXpMultiplier() * (1f + (areaLevel - 1) * 0.06f);

        if (r.getMonsterModCount() > 0 && !monsterMods.isEmpty()) {
            List<MonsterModDefinition> pool = new ArrayList<>(monsterMods);
            Collections.shuffle(pool, rng);
            int picks = Math.min(r.getMonsterModCount(), pool.size());
            for (int i = 0; i < picks; i++) {
                MonsterModDefinition mod = pool.get(i);
                enemy.getMonsterModNames().add(mod.getName());
                lifeMult *= mod.getLifeMultiplier();
                dmgMult *= mod.getDamageMultiplier();
                speedMult *= mod.getSpeedMultiplier();
                xpMult += mod.getXpBonus();
            }
        }

        float newMaxLife = Math.max(10f, Math.round(enemy.getMaxLife() * lifeMult));
        enemy.setMaxLife(newMaxLife);
        enemy.setLife(newMaxLife);
        enemy.setMinDamage(Math.max(1f, Math.round(enemy.getMinDamage() * dmgMult)));
        enemy.setMaxDamage(Math.max(enemy.getMinDamage(), Math.round(enemy.getMaxDamage() * dmgMult)));
        enemy.setMoveSpeed(enemy.getMoveSpeed() * speedMult);
        enemy.setXpReward(Math.max(5, Math.round(enemy.getXpReward() * xpMult)));
    }

    /**
     * Rolls area-appropriate loot whose {@code itemLevel} derives directly from Area Monster Level
     * + Monster Rarity bonus (controlling prefix/suffix capacity brackets 1-44, 45-59, 60+!).
     */
    public List<Item> rollAreaLoot(AreaDefinition area, MonsterRarity rarity, int partySize, Random rng) {
        int clampedParty = clampPartySize(partySize);
        int areaLvl = (area != null) ? Math.max(1, area.getMonsterLevel()) : 1;
        MonsterRarity r = (rarity != null) ? rarity : MonsterRarity.NORMAL;
        int droppedIlvl = areaLvl + r.getItemLevelBonus();

        // Party bonus increases loot quantity (+35% per extra player)
        float qtyMult = (area != null ? area.getLootQuantityMultiplier() : 1f) * (1f + (clampedParty - 1) * 0.35f);
        int baseDrops = switch (r) {
            case NORMAL -> rng.nextDouble() < 0.45 * qtyMult ? 1 : 0;
            case MAGIC -> Math.max(1, Math.round(1.5f * qtyMult));
            case RARE -> Math.max(2, Math.round(2.5f * qtyMult));
            case UNIQUE_BOSS -> Math.max(4, Math.round(5.0f * qtyMult));
        };

        List<ItemBaseDefinition> eligibleBases = itemDataRegistry.getAllBases().stream()
                .filter(b -> b.getRequiredLevel() <= Math.max(12, areaLvl + 8))
                .toList();
        if (eligibleBases.isEmpty()) {
            eligibleBases = new ArrayList<>(itemDataRegistry.getAllBases());
        }

        List<Item> drops = new ArrayList<>(baseDrops);
        for (int i = 0; i < baseDrops; i++) {
            double roll = rng.nextDouble();
            if (roll < 0.16) {
                drops.add(rollCurrencyForArea(areaLvl, rng));
            } else if (roll < 0.24) {
                drops.add(rng.nextBoolean() ? lootService.rollRandomActiveSkillGem() : lootService.rollRandomSupportGem());
            } else {
                ItemBaseDefinition base = eligibleBases.get(rng.nextInt(eligibleBases.size()));
                ItemRarity itemRarity = rollEquipmentRarity(r, rng);
                drops.add(craftingService.createFromBase(base.getId(), itemRarity, droppedIlvl, rng));
            }
        }
        return drops;
    }

    public List<Item> rollAreaLoot(AreaDefinition area, MonsterRarity rarity, int partySize) {
        return rollAreaLoot(area, rarity, partySize, ThreadLocalRandom.current());
    }

    private ItemRarity rollEquipmentRarity(MonsterRarity sourceRarity, Random rng) {
        double p = rng.nextDouble();
        return switch (sourceRarity) {
            case NORMAL -> p < 0.12 ? ItemRarity.RARE : (p < 0.48 ? ItemRarity.MAGIC : ItemRarity.NORMAL);
            case MAGIC -> p < 0.30 ? ItemRarity.RARE : (p < 0.85 ? ItemRarity.MAGIC : ItemRarity.NORMAL);
            case RARE -> p < 0.72 ? ItemRarity.RARE : ItemRarity.MAGIC;
            case UNIQUE_BOSS -> ItemRarity.RARE;
        };
    }

    private Item rollCurrencyForArea(int areaLevel, Random rng) {
        double r = rng.nextDouble();
        if (r < 0.12 && areaLevel >= 12) return lootService.createCorruptionStone();
        if (r < 0.24) return lootService.createCurrency("Chaos Orb", "Reforges a Rare item with new random modifiers");
        if (r < 0.36) return lootService.createCurrency("Orb of Alchemy", "Upgrades a Normal item to Rare");
        if (r < 0.50) return lootService.createCurrency("Orb of Transmutation", "Upgrades a Normal item to Magic");
        if (r < 0.64) return lootService.createCurrency("Orb of Augmentation", "Adds a modifier to a Magic item");
        if (r < 0.76) return lootService.createCurrency("Chromatic Orb", "Re-rolls socket colours on empty Gear");
        if (r < 0.88) return lootService.createCurrency("Orb of Fusing", "Links all sockets on Gear");
        if (r < 0.95) return lootService.createCurrency("Divine Orb", "Rerolls modifier values within their ranges");
        return lootService.createCurrency("Exalted Orb", "Adds a new modifier to a Rare item");
    }

    private int asInt(Object o, int def) { return (o instanceof Number n) ? n.intValue() : def; }
    private float asFloat(Object o, float def) { return (o instanceof Number n) ? n.floatValue() : def; }
}
