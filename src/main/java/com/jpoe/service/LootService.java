package com.jpoe.service;

import com.jpoe.domain.GemColor;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemRarity;
import com.jpoe.domain.ItemSocket;
import com.jpoe.domain.ItemType;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SupportGemType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class LootService {

    private final CraftingService craftingService;
    private final ItemDataRegistry itemDataRegistry;

    @Autowired
    public LootService(CraftingService craftingService, ItemDataRegistry itemDataRegistry) {
        this.craftingService = craftingService;
        this.itemDataRegistry = itemDataRegistry;
    }

    /** Convenience no-arg constructor for standalone unit tests. */
    public LootService() {
        this.itemDataRegistry = new ItemDataRegistry();
        this.craftingService = new CraftingService(this.itemDataRegistry);
    }

    private static final String[] RARE_PREFIXES = {
            "Bramble", "Viper", "Blood", "Rift", "Gloom", "Woe", "Grim", "Dread", "Storm", "Ash"
    };
    private static final String[] RARE_WEAPON_SUFFIXES = {
            "Cleaver", "Fang", "Edge", "Reaver", "Bite", "Sever", "Bane", "Maul"
    };
    private static final String[] RARE_ARMOR_SUFFIXES = {
            "Carapace", "Shell", "Hide", "Shroud", "Guard", "Mantle"
    };
    private static final String[] RARE_RING_SUFFIXES = {
            "Band", "Coil", "Loop", "Knot", "Circle", "Gyre"
    };

    private List<ItemSocket> makeSockets(boolean allLinked, GemColor... colors) {
        List<ItemSocket> list = new ArrayList<>(colors.length);
        for (int i = 0; i < colors.length; i++) {
            boolean link = allLinked && (i < colors.length - 1);
            list.add(new ItemSocket(colors[i], null, link));
        }
        return list;
    }

    private List<ItemSocket> rollGearSockets(ItemType type, ItemRarity rarity) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        int count = (type == ItemType.ARMOR)
                ? (rarity == ItemRarity.RARE ? (4 + rng.nextInt(3)) : (2 + rng.nextInt(3)))
                : (rarity == ItemRarity.RARE ? 3 : (rng.nextDouble() < 0.55 ? 3 : 2));

        List<ItemSocket> sockets = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            GemColor col;
            if (i == 0) {
                col = GemColor.RED; // Marauder gear favors at least one Red Strength socket!
            } else {
                double r = rng.nextDouble();
                col = r < 0.45 ? GemColor.RED : (r < 0.72 ? GemColor.GREEN : GemColor.BLUE);
            }
            boolean linked = (i < count - 1) && (i == 0 || rng.nextDouble() < 0.78);
            sockets.add(new ItemSocket(col, null, linked));
        }
        return sockets;
    }

    public Item createStarterWeaponForClass(com.jpoe.domain.CharacterClass charClass) {
        if (charClass == com.jpoe.domain.CharacterClass.SECRETO) {
            List<ItemSocket> sockets = makeSockets(true, GemColor.GREEN, GemColor.GREEN);
            return Item.builder()
                    .id(nextId())
                    .name("Adaga do Secreto")
                    .baseType("Glass Shank")
                    .type(ItemType.WEAPON)
                    .category(com.jpoe.domain.ItemCategory.DAGGER)
                    .rarity(ItemRarity.NORMAL)
                    .iconKey("dagger_iron_dirk")
                    .gridWidth(1)
                    .gridHeight(3)
                    .minDamage(8f)
                    .maxDamage(14f)
                    .baseFocus(8f)
                    .attackSpeedBonus(0.10f)
                    .critChanceBonus(0.03f)
                    .sockets(sockets)
                    .affixes(new ArrayList<>(List.of("+10% increased Attack Speed", "+3% Critical Strike Chance")))
                    .build();
        }
        if (charClass == com.jpoe.domain.CharacterClass.MACUMBEIRA) {
            List<ItemSocket> sockets = makeSockets(true, GemColor.BLUE, GemColor.BLUE);
            return Item.builder()
                    .id(nextId())
                    .name("Varinha do Terreiro")
                    .baseType("Driftwood Wand")
                    .type(ItemType.WEAPON)
                    .category(com.jpoe.domain.ItemCategory.WAND)
                    .rarity(ItemRarity.NORMAL)
                    .iconKey("wand_quartz_twig")
                    .gridWidth(1)
                    .gridHeight(3)
                    .minDamage(7f)
                    .maxDamage(12f)
                    .baseFocus(12f)
                    .bonusMana(18f)
                    .sockets(sockets)
                    .affixes(new ArrayList<>(List.of("+18 to Maximum Mana", "+12 to Maximum Focus")))
                    .build();
        }
        return createStarterClub();
    }

    public Item createStarterClub() {
        List<ItemSocket> sockets = makeSockets(true, GemColor.RED, GemColor.RED);
        return Item.builder()
                .id(nextId())
                .name("Driftwood Club")
                .baseType("Driftwood Club")
                .type(ItemType.WEAPON)
                .rarity(ItemRarity.NORMAL)
                .iconKey("club_gnarled_driftwood")
                .gridWidth(1)
                .gridHeight(3)
                .minDamage(9f)
                .maxDamage(15f)
                .baseFocus(8f)
                .sockets(sockets)
                .redSockets(2)
                .affixes(new ArrayList<>(List.of("10% reduced Enemy Stun Threshold")))
                .build();
    }

    /** Starter R-G-B 3-Link Exile's Vest ready for Essence Stones and the Prismatic Harmony [R-G-B] Resonance! */
    public Item createStarterTunic() {
        List<ItemSocket> sockets = makeSockets(true, GemColor.RED, GemColor.GREEN, GemColor.BLUE);
        return Item.builder()
                .id(nextId())
                .name("Exile's Weathered Vest")
                .baseType("Reinforced Leather")
                .type(ItemType.ARMOR)
                .category(com.jpoe.domain.ItemCategory.BODY_ARMOUR)
                .rarity(ItemRarity.NORMAL)
                .iconKey("armor_leather")
                .gridWidth(2)
                .gridHeight(3)
                .maxSockets(6)
                .bonusArmor(10f)
                .bonusLife(12f)
                .baseFocus(14f)
                .sockets(sockets)
                .redSockets(3)
                .affixes(new ArrayList<>(List.of("+12 to Maximum Life", "+10 Armour")))
                .build();
    }

    public Item createStarterBeachWeapon() {
        List<ItemSocket> sockets = makeSockets(true, GemColor.RED, GemColor.RED, GemColor.GREEN);
        return Item.builder()
                .id(nextId())
                .name("Rusted Hatchet")
                .baseType("Rusted Hatchet")
                .type(ItemType.WEAPON)
                .rarity(ItemRarity.MAGIC)
                .iconKey("axe")
                .gridWidth(1)
                .gridHeight(3)
                .minDamage(13f)
                .maxDamage(22f)
                .baseFocus(10f)
                .attackSpeedBonus(0.08f)
                .bonusFireMin(2f)
                .bonusFireMax(5f)
                .sockets(sockets)
                .redSockets(2)
                .affixes(new ArrayList<>(List.of("+8% increased Attack Speed", "Adds 2 to 5 Fire Damage")))
                .build();
    }

    /**
     * Instantiates a data-driven Essence Stone from {@code data/essence_stones.yml}
     * to socket into matching R/G/B gear sockets and activate Link Resonances.
     */
    public Item createEssenceStone(String stoneId) {
        com.jpoe.domain.EssenceStoneDefinition def = SocketSystemRegistry.getDefault().getStone(stoneId);
        if (def == null) {
            def = SocketSystemRegistry.getDefault().getStone("crimson_ruby");
        }
        return Item.builder()
                .id(nextId())
                .name(def.getName())
                .baseType("Essence Stone (" + def.getColor().getAttributeName() + ")")
                .type(ItemType.ESSENCE_STONE)
                .rarity(ItemRarity.SKILL_GEM)
                .iconKey(def.getIconKey())
                .essenceStoneId(def.getId())
                .gemColor(def.getColor())
                .gridWidth(1)
                .gridHeight(1)
                .affixes(new ArrayList<>(List.of(def.getLore())))
                .build();
    }

    public Item rollRandomEssenceStone() {
        com.jpoe.domain.EssenceStoneDefinition def =
                SocketSystemRegistry.getDefault().pickRandomStone(ThreadLocalRandom.current());
        return createEssenceStone(def != null ? def.getId() : "crimson_ruby");
    }

    public Item createSkillGem(SkillType skillType) {
        String iconKey = switch (skillType.getGemColor()) {
            case RED -> "gem_red";
            case GREEN -> "gem_green";
            case BLUE -> "gem_blue";
        };
        return Item.builder()
                .id(nextId())
                .name(skillType.getDisplayName())
                .baseType("Active Skill Gem (" + skillType.getGemColor().getAttributeName() + ")")
                .type(ItemType.SKILL_GEM)
                .rarity(ItemRarity.SKILL_GEM)
                .iconKey(iconKey)
                .gemColor(skillType.getGemColor())
                .gridWidth(1)
                .gridHeight(1)
                .grantedSkill(skillType)
                .affixes(new ArrayList<>(List.of(
                        skillType.getDescription(),
                        "Socket into a " + skillType.getGemColor().name() + " slot in Gear [I]",
                        "Then assign to LMB / RMB / Q / W / E / R!"
                )))
                .build();
    }

    public Item createSupportGem(SupportGemType support) {
        return Item.builder()
                .id(nextId())
                .name(support.getDisplayName())
                .baseType("Support Gem (" + support.getColor().getAttributeName() + ")")
                .type(ItemType.SUPPORT_GEM)
                .rarity(ItemRarity.SKILL_GEM)
                .iconKey(support.getIconKey())
                .gemColor(support.getColor())
                .gridWidth(1)
                .gridHeight(1)
                .supportGemType(support)
                .affixes(new ArrayList<>(List.of(
                        support.getEffectLine(),
                        support.getCostLine(),
                        "Link with an Active Skill Gem in Gear [I]"
                )))
                .build();
    }

    public Item rollRandomSupportGem() {
        SupportGemType[] all = SupportGemType.values();
        return createSupportGem(all[ThreadLocalRandom.current().nextInt(all.length)]);
    }

    public Item rollRandomActiveSkillGem() {
        SkillType[] pool = {
                SkillType.GROUND_SLAM, SkillType.DASH,
                SkillType.FIREBOLT, SkillType.FROSTBOLT,
                SkillType.SPARKS, SkillType.CHAIN_LIGHTNING
        };
        return createSkillGem(pool[ThreadLocalRandom.current().nextInt(pool.length)]);
    }

    public Item createCorruptionStone() {
        return createCurrency("Corruption Stone",
                "Adds or replaces 1 dedicated Corruption Implicit (never locks crafting!)");
    }

    public Item createFromDataBase(String baseId, ItemRarity rarity, int itemLevel) {
        return craftingService.createFromBase(baseId, rarity, itemLevel);
    }

    public Item createUniqueItem(String uniqueId) {
        return craftingService.createUnique(uniqueId);
    }

    public Item rollRandomUniqueAccessory() {
        return craftingService.rollRandomUnique(ThreadLocalRandom.current());
    }

    public Item rollDataAccessory(com.jpoe.domain.ItemCategory cat, ItemRarity rarity, int itemLevel) {
        var pool = itemDataRegistry.getBasesByCategory(cat);
        if (pool.isEmpty()) return rollRing(rarity);
        var chosen = pool.get(ThreadLocalRandom.current().nextInt(pool.size()));
        Item item = craftingService.createFromBase(chosen.getId(), rarity, itemLevel);
        // Keep Act 1 beach drops equippable early by capping Req Lv for low ilvl drops
        if (itemLevel <= 12 && item.getRequiredLevel() > 1) {
            item.setRequiredLevel(1);
        }
        return item;
    }

    public Item createPortalScroll() {
        return createCurrency("Scroll of Portal",
                "Teletransporta direto para a Vila do Ednaldo (Cidade do Ato 1)!");
    }

    public int estimateSellValueGold(Item item) {
        if (item == null) return 0;
        if (item.getType() == ItemType.CURRENCY || item.getType() == ItemType.ESSENCE_STONE) {
            return 12 * Math.max(1, item.getStackCount());
        }
        int base = switch (item.getRarity()) {
            case NORMAL -> 12;
            case MAGIC -> 28;
            case RARE -> 60;
            case UNIQUE -> 160;
            default -> 15;
        };
        return base + item.getItemLevel() * 2 + (item.getSockets() != null ? item.getSockets().size() : 0) * 6;
    }

    public Item createCurrency(String name, String effectDesc) {
        String icon = "scroll";
        if (name.contains("Portal")) icon = "scroll_portal";
        else if (name.contains("Corruption")) icon = "orb_corruption";
        else if (name.contains("Divine")) icon = "orb_divine";
        else if (name.contains("Alteration")) icon = "orb_alt";
        else if (name.contains("Chaos")) icon = "orb_chaos";
        else if (name.contains("Alchemy") || name.contains("Exalted")) icon = "orb_alch";
        else if (name.contains("Transmutation")) icon = "orb_trans";
        else if (name.contains("Augmentation") || name.contains("Annulment") || name.contains("Scouring")) icon = "orb_aug";
        else if (name.contains("Chromatic")) icon = "orb_chrom";
        else if (name.contains("Jeweller")) icon = "orb_jeweller";
        else if (name.contains("Fusing")) icon = "orb_fusing";

        return Item.builder()
                .id(nextId())
                .name(name)
                .baseType("Currency")
                .type(ItemType.CURRENCY)
                .rarity(ItemRarity.CURRENCY)
                .iconKey(icon)
                .gridWidth(1)
                .gridHeight(1)
                .stackCount(1)
                .maxStackSize(Item.CURRENCY_MAX_STACK)
                .affixes(new ArrayList<>(List.of(effectDesc, "Right-Click to apply onto Gear")))
                .build();
    }

    /**
     * Delegates currency crafting (Transmutation, Augmentation, Alchemy, Chaos, Exalted, Annulment,
     * Divine, Scouring, Chromatic, Jeweller's, Fusing, and Corruption Stone) to {@link CraftingService},
     * preserving sockets, gems, natural implicits, and corruption implicits!
     */
    public Optional<Item> applyCurrencyOrb(Item orb, Item target) {
        return craftingService.applyCurrency(orb, target);
    }

    private Item rerollItemWithRarity(Item base, ItemRarity newRarity) {
        Item rolled = switch (base.getType()) {
            case WEAPON -> rollWeaponWithBase(newRarity, base.getBaseType());
            case ARMOR -> rollArmorWithBase(newRarity, base.getBaseType());
            case RING -> rollRing(newRarity);
            default -> base;
        };
        rolled.setGridWidth(base.getGridWidth());
        rolled.setGridHeight(base.getGridHeight());
        // Preserve existing sockets AND socketed gems when crafting gear!
        if (base.hasSockets()) {
            List<ItemSocket> preserved = new ArrayList<>(base.getSockets().size());
            for (ItemSocket s : base.getSockets()) {
                preserved.add(s.copyKeepingGem());
            }
            rolled.setSockets(preserved);
        }
        return rolled;
    }

    public List<Item> rollNormalMobLoot(boolean isSpitter) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        List<Item> drops = new ArrayList<>();
        double roll = rng.nextDouble();

        if (roll < 0.28) {
            drops.add(rollRandomEssenceStone());
        } else if (roll < 0.42) {
            drops.add(createCurrency("Scroll of Wisdom", "Identifies items in Wraeclast"));
        } else if (roll < 0.58) {
            // 60% procedural data-driven Wand/Shield/Club/Dagger from the 32 new bases, 40% classic Axe/Sword!
            ItemRarity wr = rng.nextDouble() < 0.18 ? ItemRarity.RARE : (rng.nextDouble() < 0.65 ? ItemRarity.MAGIC : ItemRarity.NORMAL);
            if (rng.nextDouble() < 0.60) {
                com.jpoe.domain.ItemCategory[] cats = {
                        com.jpoe.domain.ItemCategory.WAND,
                        com.jpoe.domain.ItemCategory.SHIELD,
                        com.jpoe.domain.ItemCategory.ONE_HAND_MACE,
                        com.jpoe.domain.ItemCategory.DAGGER
                };
                drops.add(rollDataWeaponOrShield(cats[rng.nextInt(cats.length)], wr, isSpitter ? 8 : 5));
            } else {
                drops.add(rollWeapon(wr));
            }
        } else if (roll < 0.68) {
            // Drop Body Armour (up to 6 sockets) OR one of the 30 new Helmets, Gloves & Boots (up to 4 sockets)!
            int slotPick = rng.nextInt(4);
            ItemRarity ir = rng.nextDouble() < 0.65 ? ItemRarity.MAGIC : ItemRarity.NORMAL;
            if (slotPick == 0) {
                drops.add(rollArmor(ir));
            } else {
                com.jpoe.domain.ItemCategory armCat = switch (slotPick) {
                    case 1 -> com.jpoe.domain.ItemCategory.HELMET;
                    case 2 -> com.jpoe.domain.ItemCategory.GLOVES;
                    default -> com.jpoe.domain.ItemCategory.BOOTS;
                };
                drops.add(rollDataArmorPiece(armCat, ir, isSpitter ? 8 : 5));
            }
        } else if (roll < 0.78) {
            int accPick = rng.nextInt(3);
            com.jpoe.domain.ItemCategory accCat = accPick == 0 ? com.jpoe.domain.ItemCategory.RING
                    : (accPick == 1 ? com.jpoe.domain.ItemCategory.AMULET : com.jpoe.domain.ItemCategory.BELT);
            drops.add(rollDataAccessory(accCat, rng.nextDouble() < 0.70 ? ItemRarity.MAGIC : ItemRarity.RARE, isSpitter ? 8 : 5));
        } else if (roll < 0.84) {
            drops.add(createCurrency("Orb of Transmutation", "Upgrades a Normal item to Magic"));
        } else if (roll < 0.89) {
            drops.add(createCurrency("Chromatic Orb", "Re-rolls socket colours on empty Gear"));
        } else if (roll < 0.94) {
            drops.add(createCurrency("Jeweller's Orb", "Reforges socket count (up to 4 on Helm/Gloves/Boots, 6 on Body Armour)"));
        } else if (roll < 0.98) {
            drops.add(createCurrency("Orb of Fusing", "Links all sockets on Gear"));
        }
        return drops;
    }

    /** Rolls a procedural Normal/Magic/Rare Wand, Shield, Club, or Dagger from data/item_bases.yml! */
    public Item rollDataWeaponOrShield(com.jpoe.domain.ItemCategory category, ItemRarity rarity, int itemLevel) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        List<com.jpoe.domain.ItemBaseDefinition> pool = itemDataRegistry.getBasesByCategory(category);
        if (pool == null || pool.isEmpty()) {
            return rollWeapon(rarity);
        }
        List<com.jpoe.domain.ItemBaseDefinition> lowPool = pool.stream()
                .filter(b -> b.getRequiredLevel() <= Math.max(1, itemLevel + 8))
                .toList();
        List<com.jpoe.domain.ItemBaseDefinition> pickPool = lowPool.isEmpty() ? pool : lowPool;
        var base = pickPool.get(rng.nextInt(pickPool.size()));
        Item item = craftingService.createFromBase(base.getId(), rarity, Math.max(1, itemLevel), rng);
        if (itemLevel <= 12) {
            item.setRequiredLevel(1);
            item.setReqStr(Math.min(item.getReqStr(), 18));
            item.setReqDex(Math.min(item.getReqDex(), 18));
            item.setReqInt(Math.min(item.getReqInt(), 18));
        }
        return item;
    }

    /** Rolls a Helmet, Gloves, or Boots piece from the 30 data-driven bases in data/item_bases.yml (up to 4 sockets). */
    public Item rollDataArmorPiece(com.jpoe.domain.ItemCategory category, ItemRarity rarity, int itemLevel) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        List<com.jpoe.domain.ItemBaseDefinition> pool = itemDataRegistry.getBasesByCategory(category);
        if (pool == null || pool.isEmpty()) {
            return rollArmor(rarity);
        }
        // Prefer level-appropriate bases when itemLevel is low so early drops are equippable right away!
        List<com.jpoe.domain.ItemBaseDefinition> lowPool = pool.stream()
                .filter(b -> b.getRequiredLevel() <= Math.max(1, itemLevel + 4))
                .toList();
        List<com.jpoe.domain.ItemBaseDefinition> pickPool = lowPool.isEmpty() ? pool : lowPool;
        var base = pickPool.get(rng.nextInt(pickPool.size()));
        Item item = craftingService.createFromBase(base.getId(), rarity, Math.max(1, itemLevel), rng);
        if (itemLevel <= 12) {
            item.setRequiredLevel(1);
            item.setReqStr(Math.min(item.getReqStr(), 18));
            item.setReqDex(Math.min(item.getReqDex(), 14));
            item.setReqInt(Math.min(item.getReqInt(), 14));
        }
        return item;
    }

    public List<Item> rollShipwreckCacheLoot() {
        List<Item> drops = new ArrayList<>();
        drops.add(createEssenceStone("crimson_ruby"));
        drops.add(createEssenceStone("verdant_emerald"));
        drops.add(createEssenceStone("focus_prism"));
        drops.add(rollDataArmorPiece(com.jpoe.domain.ItemCategory.HELMET, ItemRarity.MAGIC, 6));
        drops.add(rollDataArmorPiece(com.jpoe.domain.ItemCategory.BOOTS, ItemRarity.MAGIC, 6));
        drops.add(rollDataWeaponOrShield(com.jpoe.domain.ItemCategory.SHIELD, ItemRarity.MAGIC, 8));
        drops.add(rollDataWeaponOrShield(com.jpoe.domain.ItemCategory.WAND, ItemRarity.MAGIC, 8));
        drops.add(rollDataAccessory(com.jpoe.domain.ItemCategory.RING, ItemRarity.RARE, 10));
        drops.add(rollDataAccessory(com.jpoe.domain.ItemCategory.AMULET, ItemRarity.MAGIC, 10));
        drops.add(rollDataAccessory(com.jpoe.domain.ItemCategory.BELT, ItemRarity.MAGIC, 10));
        drops.add(createCurrency("Jeweller's Orb", "Reforges socket count (up to 4 on Helm/Gloves/Boots, 6 on Body Armour)"));
        drops.add(createCurrency("Orb of Alchemy", "Upgrades a Normal item to Rare"));
        return drops;
    }

    public List<Item> rollHillockLootExplosion() {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        List<Item> drops = new ArrayList<>();
        if (rng.nextDouble() < 0.70) {
            drops.add(rollUniqueWeapon());
        } else {
            drops.add(rollWeapon(ItemRarity.RARE));
        }
        if (rng.nextDouble() < 0.35) {
            drops.add(createProfaneUniqueArmor());
        } else {
            drops.add(rollArmor(ItemRarity.RARE));
        }
        // Drop Rare Helmet, Gloves & Boots showcasing the new 30 armour bases (up to 4 sockets)!
        drops.add(rollDataArmorPiece(com.jpoe.domain.ItemCategory.HELMET, ItemRarity.RARE, 10));
        drops.add(rollDataArmorPiece(com.jpoe.domain.ItemCategory.GLOVES, ItemRarity.RARE, 10));
        drops.add(rollDataArmorPiece(com.jpoe.domain.ItemCategory.BOOTS, ItemRarity.RARE, 10));
        drops.add(rollDataWeaponOrShield(com.jpoe.domain.ItemCategory.SHIELD, ItemRarity.RARE, 12));
        com.jpoe.domain.ItemCategory[] hillockWepCats = {
                com.jpoe.domain.ItemCategory.WAND,
                com.jpoe.domain.ItemCategory.DAGGER,
                com.jpoe.domain.ItemCategory.ONE_HAND_MACE
        };
        drops.add(rollDataWeaponOrShield(hillockWepCats[rng.nextInt(hillockWepCats.length)], ItemRarity.RARE, 12));
        // Guaranteed Unique Accessory (Ring, Amulet, or Belt) from data/unique_items.yml!
        Item uniqueAcc = rollRandomUniqueAccessory();
        if (uniqueAcc != null) {
            uniqueAcc.setRequiredLevel(1); // Equippable right away in Act 1 beach showcase!
            drops.add(uniqueAcc);
        }
        drops.add(rollDataAccessory(com.jpoe.domain.ItemCategory.BELT, ItemRarity.RARE, 12));
        drops.add(rollRandomEssenceStone());
        drops.add(createEssenceStone("focus_prism"));
        drops.add(createCurrency("Chaos Orb", "Reforges a Rare item with new random modifiers"));
        drops.add(createCorruptionStone());
        drops.add(createCurrency("Jeweller's Orb", "Reforges socket count (up to 4 on Helm/Gloves/Boots, 6 on Body Armour)"));
        drops.add(createCurrency("Orb of Fusing", "Links all sockets on Gear"));
        drops.add(createCurrency("Chromatic Orb", "Re-rolls socket colours on empty Gear"));
        return drops;
    }

    /**
     * Rolls area-level & monster-rarity scaled loot drops using the unified data-driven YAML bases,
     * Unique catalog, Corruption Stones, and tier-free Item Level affix capacity rules!
     */
    public List<Item> rollScaledMonsterLoot(com.jpoe.domain.AreaDefinition area,
                                            com.jpoe.domain.MonsterRarity rarity,
                                            int partySize,
                                            boolean isRangedMob) {
        if (area == null || rarity == null || rarity == com.jpoe.domain.MonsterRarity.NORMAL) {
            return rollNormalMobLoot(isRangedMob);
        }
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        List<Item> drops = new ArrayList<>();
        int ilvl = Math.max(1, area.getMonsterLevel() + rarity.getItemLevelBonus());
        int rollCount = rarity == com.jpoe.domain.MonsterRarity.RARE ? 3 : 2;
        if (partySize > 1 && rng.nextDouble() < 0.35 * (partySize - 1)) {
            rollCount++;
        }

        for (int i = 0; i < rollCount; i++) {
            double r = rng.nextDouble();
            if (rarity == com.jpoe.domain.MonsterRarity.RARE && r < 0.14) {
                Item u = rollRandomUniqueAccessory();
                if (u != null) {
                    drops.add(u);
                    continue;
                }
            }
            if (r < 0.18) {
                drops.add(createCorruptionStone());
            } else if (r < 0.34) {
                drops.add(rollRandomEssenceStone());
            } else if (r < 0.56) {
                com.jpoe.domain.ItemCategory accCat = switch (rng.nextInt(3)) {
                    case 0 -> com.jpoe.domain.ItemCategory.RING;
                    case 1 -> com.jpoe.domain.ItemCategory.AMULET;
                    default -> com.jpoe.domain.ItemCategory.BELT;
                };
                ItemRarity ir = (rarity == com.jpoe.domain.MonsterRarity.RARE || rng.nextDouble() < 0.55)
                        ? ItemRarity.RARE : ItemRarity.MAGIC;
                drops.add(rollDataAccessory(accCat, ir, ilvl));
            } else if (r < 0.78) {
                var allBases = new ArrayList<>(itemDataRegistry.getAllBases());
                if (!allBases.isEmpty()) {
                    var base = allBases.get(rng.nextInt(allBases.size()));
                    ItemRarity ir = (rarity == com.jpoe.domain.MonsterRarity.RARE && rng.nextDouble() < 0.75)
                            ? ItemRarity.RARE : ItemRarity.MAGIC;
                    drops.add(craftingService.createFromBase(base.getId(), ir, ilvl, rng));
                }
            } else {
                drops.add(switch (rng.nextInt(4)) {
                    case 0 -> createCurrency("Chaos Orb", "Reforges a Rare item with new random modifiers");
                    case 1 -> createCurrency("Exalted Orb", "Adds a new modifier to Rare gear");
                    case 2 -> createCurrency("Divine Orb", "Rerolls modifier values within ranges");
                    default -> createCurrency("Orb of Fusing", "Links all sockets on Gear");
                });
            }
        }
        return drops;
    }

    public Item rollUniqueWeapon() {
        return switch (ThreadLocalRandom.current().nextInt(5)) {
            case 0 -> createOniGoroshiTribute();
            case 1 -> Item.builder()
                    .id(nextId())
                    .name("Lioneye's Roar, Twin Battleaxe")
                    .baseType("Stone Battleaxe")
                    .type(ItemType.WEAPON)
                    .rarity(ItemRarity.UNIQUE)
                    .iconKey("battleaxe_unique")
                    .gridWidth(2).gridHeight(3)
                    .minDamage(26f).maxDamage(46f)
                    .physicalDamagePercent(0.45f)
                    .critChanceBonus(0.08f)
                    .sockets(makeSockets(true, GemColor.RED, GemColor.RED, GemColor.RED))
                    .redSockets(3)
                    .affixes(new ArrayList<>(List.of(
                            "45% increased Physical Damage",
                            "+8% to Critical Strike Chance",
                            "\"The Lion of Oriath never yields.\""
                    ))).build();
            case 2 -> Item.builder()
                    .id(nextId())
                    .name("The Butcher's Red Cleaver")
                    .baseType("Broad Cleaver")
                    .type(ItemType.WEAPON)
                    .rarity(ItemRarity.UNIQUE)
                    .iconKey("cleaver_unique")
                    .gridWidth(2).gridHeight(3)
                    .minDamage(22f).maxDamage(40f)
                    .physicalDamagePercent(0.38f)
                    .attackSpeedBonus(0.16f)
                    .sockets(makeSockets(true, GemColor.RED, GemColor.RED, GemColor.GREEN))
                    .redSockets(3)
                    .affixes(new ArrayList<>(List.of(
                            "38% increased Physical Damage",
                            "+16% increased Attack Speed",
                            "\"Carved through bone on the Twilight Strand.\""
                    ))).build();
            case 3 -> Item.builder()
                    .id(nextId())
                    .name("Bramblefang, Gnarled Warclub")
                    .baseType("Spiked Club")
                    .type(ItemType.WEAPON)
                    .rarity(ItemRarity.UNIQUE)
                    .iconKey("club_unique")
                    .gridWidth(1).gridHeight(3)
                    .minDamage(20f).maxDamage(36f)
                    .physicalDamagePercent(0.32f)
                    .bonusLightningMin(4f).bonusLightningMax(16f)
                    .sockets(makeSockets(true, GemColor.RED, GemColor.RED, GemColor.BLUE))
                    .redSockets(3)
                    .affixes(new ArrayList<>(List.of(
                            "32% increased Physical Damage",
                            "Adds 4 to 16 Lightning Damage",
                            "\"Driven with rusted ship-spikes from the wreck.\""
                    ))).build();
            default -> Item.builder()
                    .id(nextId())
                    .name("Wraeclast Reaver")
                    .baseType("Jade Hatchet")
                    .type(ItemType.WEAPON)
                    .rarity(ItemRarity.UNIQUE)
                    .iconKey("axe_unique")
                    .gridWidth(1).gridHeight(3)
                    .minDamage(19f).maxDamage(33f)
                    .attackSpeedBonus(0.24f)
                    .bonusColdMin(6f).bonusColdMax(12f)
                    .sockets(makeSockets(true, GemColor.RED, GemColor.GREEN, GemColor.BLUE))
                    .redSockets(3)
                    .affixes(new ArrayList<>(List.of(
                            "+24% increased Attack Speed",
                            "Adds 6 to 12 Cold Damage",
                            "\"Light as sea spray, sharp as winter.\""
                    ))).build();
        };
    }

    private Item createOniGoroshiTribute() {
        return Item.builder()
                .id(nextId())
                .name("Oni-Goroshi, Charcoal Blade")
                .baseType("Charan's Sword")
                .type(ItemType.WEAPON)
                .rarity(ItemRarity.UNIQUE)
                .iconKey("sword_unique")
                .gridWidth(1)
                .gridHeight(3)
                .minDamage(24f)
                .maxDamage(42f)
                .bonusFireMin(10f)
                .bonusFireMax(18f)
                .attackSpeedBonus(0.18f)
                .critChanceBonus(0.10f)
                .physicalDamagePercent(0.35f)
                .sockets(makeSockets(true, GemColor.RED, GemColor.RED, GemColor.GREEN, GemColor.BLUE))
                .redSockets(2)
                .affixes(new ArrayList<>(List.of(
                        "35% increased Physical Damage",
                        "Adds 10 to 18 Fire Damage",
                        "+18% increased Attack Speed",
                        "+10% to Critical Strike Chance",
                        "\"She whispered to Hillock from the embers.\""
                )))
                .build();
    }

    public Item rollWeapon(ItemRarity rarity) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        String[] bases = {"Stone Battleaxe", "Jade Hatchet", "Spiked Club", "Broad Cleaver", "Iron Chopper", "Exile's Katana"};
        String base = bases[rng.nextInt(bases.length)];
        return rollWeaponWithBase(rarity, base);
    }

    private Item rollWeaponWithBase(ItemRarity rarity, String base) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        if (base == null || base.isBlank()) base = "Stone Battleaxe";

        // Strictly deterministic 1:1 mapping between weapon base type, inventory icon, and 3D base weapon!
        String weaponIcon;
        boolean heavy;
        String lower = base.toLowerCase();
        if (lower.contains("sword") || lower.contains("blade") || lower.contains("katana")) {
            weaponIcon = "sword";
            heavy = false;
        } else if (lower.contains("club") || lower.contains("maul")) {
            weaponIcon = "club";
            heavy = false;
        } else if (lower.contains("cleaver") || lower.contains("chopper")) {
            weaponIcon = "cleaver";
            heavy = true;
        } else if (lower.contains("battleaxe") || lower.contains("stone") || lower.contains("labrys")) {
            weaponIcon = "battleaxe";
            heavy = true;
        } else {
            weaponIcon = "axe";
            heavy = false;
        }

        float min = 13f + rng.nextInt(5);
        float max = min + 8f + rng.nextInt(7);
        float physPct = 0f;
        float ias = 0f;
        float crit = 0f;
        float fireMin = 0f, fireMax = 0f;
        float coldMin = 0f, coldMax = 0f;
        float lightMin = 0f, lightMax = 0f;
        List<String> affixes = new ArrayList<>();

        String name = base;
        if (rarity == ItemRarity.MAGIC) {
            physPct = 0.15f + rng.nextInt(16) / 100f;
            ias = 0.06f + rng.nextInt(8) / 100f;
            name = "Brutal " + base + " of Skill";
            affixes.add(Math.round(physPct * 100) + "% increased Physical Damage");
            affixes.add("+" + Math.round(ias * 100) + "% increased Attack Speed");
            if (rng.nextDouble() < 0.55) {
                int elem = rng.nextInt(3);
                if (elem == 0) { fireMin = 3f; fireMax = 7f; affixes.add("Adds 3 to 7 Fire Damage"); }
                else if (elem == 1) { coldMin = 2f; coldMax = 6f; affixes.add("Adds 2 to 6 Cold Damage"); }
                else { lightMin = 1f; lightMax = 10f; affixes.add("Adds 1 to 10 Lightning Damage"); }
            }
        } else if (rarity == ItemRarity.RARE) {
            physPct = 0.25f + rng.nextInt(26) / 100f;
            ias = 0.10f + rng.nextInt(12) / 100f;
            crit = 0.04f + rng.nextInt(6) / 100f;
            min += 4f;
            max += 7f;
            name = RARE_PREFIXES[rng.nextInt(RARE_PREFIXES.length)] + " "
                    + RARE_WEAPON_SUFFIXES[rng.nextInt(RARE_WEAPON_SUFFIXES.length)];
            affixes.add(Math.round(physPct * 100) + "% increased Physical Damage");
            affixes.add("+" + Math.round(ias * 100) + "% increased Attack Speed");
            affixes.add("+" + Math.round(crit * 100) + "% to Critical Strike Chance");
            int elem = rng.nextInt(3);
            if (elem == 0) { fireMin = 5f; fireMax = 11f; affixes.add("Adds 5 to 11 Fire Damage"); }
            else if (elem == 1) { coldMin = 4f; coldMax = 9f; affixes.add("Adds 4 to 9 Cold Damage"); }
            else { lightMin = 2f; lightMax = 15f; affixes.add("Adds 2 to 15 Lightning Damage"); }
        }

        List<ItemSocket> sockets = rollGearSockets(ItemType.WEAPON, rarity);
        return Item.builder()
                .id(nextId())
                .name(name)
                .baseType(base)
                .type(ItemType.WEAPON)
                .rarity(rarity)
                .iconKey(weaponIcon)
                .gridWidth(heavy ? 2 : 1)
                .gridHeight(3)
                .minDamage(min)
                .maxDamage(max)
                .bonusFireMin(fireMin).bonusFireMax(fireMax)
                .bonusColdMin(coldMin).bonusColdMax(coldMax)
                .bonusLightningMin(lightMin).bonusLightningMax(lightMax)
                .physicalDamagePercent(physPct)
                .attackSpeedBonus(ias)
                .critChanceBonus(crit)
                .sockets(sockets)
                .redSockets(sockets.size())
                .affixes(affixes)
                .build();
    }

    private Item createProfaneUniqueArmor() {
        return Item.builder()
                .id(nextId())
                .name("Carcass of the Profane Flame")
                .baseType("Profane Plate")
                .type(ItemType.ARMOR)
                .rarity(ItemRarity.UNIQUE)
                .iconKey("armor_profane")
                .gridWidth(2)
                .gridHeight(3)
                .bonusArmor(48f)
                .bonusLife(46f)
                .bonusMana(22f)
                .fireResistance(30f)
                .coldResistance(20f)
                .lightningResistance(20f)
                .sockets(makeSockets(true, GemColor.RED, GemColor.RED, GemColor.GREEN, GemColor.BLUE))
                .redSockets(4)
                .affixes(new ArrayList<>(List.of(
                        "+46 to Maximum Life",
                        "+22 to Maximum Mana",
                        "+48 Armour",
                        "+30% Fire / +20% Cold / +20% Light Res",
                        "\"Forged in the blackened furnaces beneath Oriath.\""
                )))
                .build();
    }

    public Item rollArmor(ItemRarity rarity) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        String[] bases = {
                "Reinforced Leather",
                "Chainmail Hauberk",
                "Plate Chestplate",
                "Elven Brigandine",
                "Profane Plate"
        };
        String base = bases[rng.nextInt(bases.length)];
        return rollArmorWithBase(rarity, base);
    }

    private Item rollArmorWithBase(ItemRarity rarity, String base) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        if (base == null || base.isBlank()) base = "Plate Chestplate";

        String lower = base.toLowerCase();
        String armorIcon;
        float baseArmor;
        float baseMana = 0f;
        float baseFireRes = 0f, baseColdRes = 0f, baseLightRes = 0f;
        if (lower.contains("leather") || lower.contains("jerkin")) {
            armorIcon = "armor_leather";
            baseArmor = 13f + rng.nextInt(8);
        } else if (lower.contains("chain")) {
            armorIcon = "armor_chain";
            baseArmor = 17f + rng.nextInt(9);
            baseLightRes = 8f;
        } else if (lower.contains("profane")) {
            armorIcon = "armor_profane";
            baseArmor = 22f + rng.nextInt(10);
            baseFireRes = 12f;
        } else if (lower.contains("elven") || lower.contains("brigandine")) {
            armorIcon = "armor_elven";
            baseArmor = 14f + rng.nextInt(8);
            baseMana = 12f;
            baseColdRes = 10f;
        } else {
            armorIcon = "armor_plate";
            baseArmor = 24f + rng.nextInt(12);
        }

        float armor = baseArmor;
        float life = 0f;
        float mana = baseMana;
        float fireRes = baseFireRes, coldRes = baseColdRes, lightRes = baseLightRes;
        List<String> affixes = new ArrayList<>();
        String name = base;

        if (rarity == ItemRarity.MAGIC) {
            life = 14f + rng.nextInt(14);
            armor += 8f;
            fireRes += 12f + rng.nextInt(12);
            name = "Hale " + base;
            affixes.add("+" + Math.round(life) + " to Maximum Life");
            if (mana > 0f) affixes.add("+" + Math.round(mana) + " to Maximum Mana");
            affixes.add("+" + Math.round(armor) + " Armour");
            affixes.add("+" + Math.round(fireRes) + "% to Fire Resistance");
        } else if (rarity == ItemRarity.RARE) {
            life = 24f + rng.nextInt(22);
            mana += 10f + rng.nextInt(12);
            armor += 18f;
            fireRes += 16f + rng.nextInt(14);
            coldRes += 14f + rng.nextInt(14);
            lightRes += 12f + rng.nextInt(14);
            name = RARE_PREFIXES[rng.nextInt(RARE_PREFIXES.length)] + " "
                    + RARE_ARMOR_SUFFIXES[rng.nextInt(RARE_ARMOR_SUFFIXES.length)];
            affixes.add("+" + Math.round(life) + " to Maximum Life");
            affixes.add("+" + Math.round(mana) + " to Maximum Mana");
            affixes.add("+" + Math.round(armor) + " Armour");
            affixes.add("+" + Math.round(fireRes) + "% Fire / +" + Math.round(coldRes) + "% Cold / +" + Math.round(lightRes) + "% Light Res");
        } else {
            affixes.add("+" + Math.round(armor) + " Armour");
            if (mana > 0f) affixes.add("+" + Math.round(mana) + " to Maximum Mana");
        }

        List<ItemSocket> sockets = rollGearSockets(ItemType.ARMOR, rarity);
        return Item.builder()
                .id(nextId())
                .name(name)
                .baseType(base)
                .type(ItemType.ARMOR)
                .rarity(rarity)
                .iconKey(armorIcon)
                .gridWidth(2)
                .gridHeight(3)
                .bonusArmor(armor)
                .bonusLife(life)
                .bonusMana(mana)
                .fireResistance(fireRes)
                .coldResistance(coldRes)
                .lightningResistance(lightRes)
                .sockets(sockets)
                .redSockets(sockets.size())
                .affixes(affixes)
                .build();
    }

    public Item rollRing(ItemRarity rarity) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        String[] bases = {"Iron Ring", "Coral Ring", "Sapphire Ring", "Ruby Ring"};
        String base = bases[rng.nextInt(bases.length)];

        float life = base.equals("Coral Ring") ? 18f : 8f;
        float mana = base.equals("Sapphire Ring") ? 15f : 6f;
        float phys = base.equals("Iron Ring") ? 0.12f : 0.06f;
        float fireRes = base.equals("Ruby Ring") ? 24f : 8f;
        float coldRes = base.equals("Sapphire Ring") ? 24f : 8f;
        float lightRes = 8f;
        float crit = 0f;
        float fireMin = 0f, fireMax = 0f;
        List<String> affixes = new ArrayList<>();
        String name = base;

        if (rarity == ItemRarity.MAGIC) {
            life += rng.nextInt(10);
            phys += 0.05f;
            lightRes += 10f;
            name = "Stout " + base + " of Fury";
        } else if (rarity == ItemRarity.RARE) {
            life += 12f + rng.nextInt(14);
            mana += 8f + rng.nextInt(10);
            phys += 0.10f;
            crit = 0.04f;
            fireMin = 3f;
            fireMax = 6f;
            fireRes += 12f;
            coldRes += 12f;
            lightRes += 16f;
            name = RARE_PREFIXES[rng.nextInt(RARE_PREFIXES.length)] + " "
                    + RARE_RING_SUFFIXES[rng.nextInt(RARE_RING_SUFFIXES.length)];
        }

        affixes.add("+" + Math.round(life) + " to Maximum Life");
        affixes.add("+" + Math.round(mana) + " to Maximum Mana");
        affixes.add(Math.round(phys * 100) + "% increased Physical Damage");
        if (fireMax > 0f) affixes.add("Adds " + Math.round(fireMin) + " to " + Math.round(fireMax) + " Fire Damage");
        if (crit > 0f) affixes.add("+" + Math.round(crit * 100) + "% to Critical Strike Chance");
        affixes.add("+" + Math.round(fireRes) + "% Fire / +" + Math.round(coldRes) + "% Cold / +" + Math.round(lightRes) + "% Light Res");

        return Item.builder()
                .id(nextId())
                .name(name)
                .baseType(base)
                .type(ItemType.RING)
                .rarity(rarity)
                .iconKey("ring")
                .gridWidth(1)
                .gridHeight(1)
                .bonusLife(life)
                .bonusMana(mana)
                .bonusFireMin(fireMin).bonusFireMax(fireMax)
                .physicalDamagePercent(phys)
                .critChanceBonus(crit)
                .fireResistance(fireRes)
                .coldResistance(coldRes)
                .lightningResistance(lightRes)
                .affixes(affixes)
                .build();
    }

    private String nextId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
