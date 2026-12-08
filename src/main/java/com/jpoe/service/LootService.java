package com.jpoe.service;

import com.jpoe.domain.Item;
import com.jpoe.domain.ItemRarity;
import com.jpoe.domain.ItemType;
import com.jpoe.domain.SkillType;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Service
public class LootService {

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

    public Item createStarterClub() {
        return Item.builder()
                .id(nextId())
                .name("Driftwood Club")
                .baseType("Driftwood Club")
                .type(ItemType.WEAPON)
                .rarity(ItemRarity.NORMAL)
                .iconKey("club")
                .gridWidth(1)
                .gridHeight(3)
                .minDamage(9f)
                .maxDamage(15f)
                .redSockets(2)
                .affixes(List.of("10% reduced Enemy Stun Threshold", "Sockets: R-R"))
                .build();
    }

    public Item createStarterBeachWeapon() {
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
                .attackSpeedBonus(0.08f)
                .redSockets(2)
                .affixes(List.of("+8% increased Attack Speed", "Adds 3 to 6 Physical Damage", "Sockets: R-R"))
                .build();
    }

    public Item createSkillGem(SkillType skillType) {
        String desc = switch (skillType) {
            case CLEAVE -> "Grants Skill: Cleave (Right-Click)";
            case LEAP_SLAM -> "Grants Skill: Leap Slam (Q / Space)";
            case HEAVY_STRIKE -> "Grants Skill: Heavy Strike (Left-Click)";
        };
        return Item.builder()
                .id(nextId())
                .name(skillType.getDisplayName())
                .baseType("Strength Skill Gem")
                .type(ItemType.SKILL_GEM)
                .rarity(ItemRarity.SKILL_GEM)
                .iconKey("gem")
                .gridWidth(1)
                .gridHeight(1)
                .grantedSkill(skillType)
                .affixes(List.of(desc, "Auto-sockets into Red Weapon Socket"))
                .build();
    }

    public Item createCurrency(String name, String effectDesc) {
        String icon = "scroll";
        if (name.contains("Chaos")) icon = "orb_chaos";
        else if (name.contains("Alchemy")) icon = "orb_alch";
        else if (name.contains("Transmutation")) icon = "orb_trans";
        else if (name.contains("Augmentation")) icon = "orb_aug";

        return Item.builder()
                .id(nextId())
                .name(name)
                .baseType("Currency")
                .type(ItemType.CURRENCY)
                .rarity(ItemRarity.CURRENCY)
                .iconKey(icon)
                .gridWidth(1)
                .gridHeight(1)
                .affixes(List.of(effectDesc, "Right-Click to craft onto Gear"))
                .build();
    }

    /**
     * Real Path of Exile Currency Crafting inside the Inventory!
     * - Orb of Transmutation: Normal -> Magic
     * - Orb of Augmentation:  Magic  -> adds/upgrades Magic affixes
     * - Orb of Alchemy:       Normal -> Rare
     * - Chaos Orb:            Rare   -> reforges Rare with brand-new random affixes!
     */
    public Optional<Item> applyCurrencyOrb(Item orb, Item target) {
        if (orb == null || target == null || orb.getType() != ItemType.CURRENCY || !target.isEquippable()) {
            return Optional.empty();
        }
        String n = orb.getName();
        if (n.contains("Transmutation") && target.getRarity() == ItemRarity.NORMAL) {
            return Optional.of(rerollItemWithRarity(target, ItemRarity.MAGIC));
        }
        if (n.contains("Alchemy") && target.getRarity() == ItemRarity.NORMAL) {
            return Optional.of(rerollItemWithRarity(target, ItemRarity.RARE));
        }
        if (n.contains("Chaos") && target.getRarity() == ItemRarity.RARE) {
            return Optional.of(rerollItemWithRarity(target, ItemRarity.RARE));
        }
        if (n.contains("Augmentation") && target.getRarity() == ItemRarity.MAGIC) {
            Item boosted = rerollItemWithRarity(target, ItemRarity.MAGIC);
            boosted.setCritChanceBonus(boosted.getCritChanceBonus() + 0.04f);
            List<String> aff = new ArrayList<>(boosted.getAffixes());
            aff.add("+4% to Critical Strike Chance (Augmented)");
            boosted.setAffixes(aff);
            return Optional.of(boosted);
        }
        return Optional.empty();
    }

    private Item rerollItemWithRarity(Item base, ItemRarity newRarity) {
        Item rolled = switch (base.getType()) {
            case WEAPON -> rollWeaponWithBase(newRarity, base.getBaseType());
            case ARMOR -> rollArmor(newRarity);
            case RING -> rollRing(newRarity);
            default -> base;
        };
        rolled.setGridWidth(base.getGridWidth());
        rolled.setGridHeight(base.getGridHeight());
        return rolled;
    }

    public List<Item> rollNormalMobLoot(boolean isSpitter) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        List<Item> drops = new ArrayList<>();
        double roll = rng.nextDouble();

        if (roll < 0.25) {
            drops.add(createCurrency("Scroll of Wisdom", "Identifies items in Wraeclast"));
        } else if (roll < 0.42) {
            drops.add(rollWeapon(rng.nextDouble() < 0.65 ? ItemRarity.MAGIC : ItemRarity.NORMAL));
        } else if (roll < 0.56) {
            drops.add(rollArmor(rng.nextDouble() < 0.60 ? ItemRarity.MAGIC : ItemRarity.NORMAL));
        } else if (roll < 0.66 && isSpitter) {
            drops.add(rollRing(ItemRarity.MAGIC));
        } else if (roll < 0.76) {
            drops.add(createCurrency("Orb of Transmutation", "Upgrades a Normal item to Magic"));
        }
        return drops;
    }

    public List<Item> rollShipwreckCacheLoot() {
        List<Item> drops = new ArrayList<>();
        drops.add(createSkillGem(SkillType.LEAP_SLAM));
        drops.add(rollRing(ItemRarity.MAGIC));
        drops.add(createCurrency("Orb of Alchemy", "Upgrades a Normal item to Rare"));
        return drops;
    }

    public List<Item> rollHillockLootExplosion() {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        List<Item> drops = new ArrayList<>();
        if (rng.nextDouble() < 0.30) {
            drops.add(createOniGoroshiTribute());
        } else {
            drops.add(rollWeapon(ItemRarity.RARE));
        }
        drops.add(rollArmor(ItemRarity.RARE));
        drops.add(rollRing(ItemRarity.RARE));
        drops.add(createCurrency("Chaos Orb", "Reforges a Rare item with new random modifiers"));
        drops.add(createCurrency("Orb of Augmentation", "Enchants a Magic item with a new modifier"));
        drops.add(createCurrency("Scroll of Wisdom", "Identifies an item"));
        return drops;
    }

    private Item createOniGoroshiTribute() {
        return Item.builder()
                .id(nextId())
                .name("Oni-Goroshi, Charcoal Blade")
                .baseType("Charan's Sword")
                .type(ItemType.WEAPON)
                .rarity(ItemRarity.UNIQUE)
                .iconKey("sword")
                .gridWidth(2)
                .gridHeight(3)
                .minDamage(24f)
                .maxDamage(42f)
                .attackSpeedBonus(0.18f)
                .critChanceBonus(0.10f)
                .physicalDamagePercent(0.35f)
                .redSockets(3)
                .affixes(List.of(
                        "35% increased Physical Damage",
                        "+18% increased Attack Speed",
                        "+10% to Critical Strike Chance",
                        "\"She whispered to Hillock from the embers.\""
                ))
                .build();
    }

    public Item rollWeapon(ItemRarity rarity) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        String[] bases = {"Stone Axe", "Jade Hatchet", "Spiked Club", "Broad Cleaver", "Iron Chopper", "Rusted Sword"};
        String base = bases[rng.nextInt(bases.length)];
        return rollWeaponWithBase(rarity, base);
    }

    private Item rollWeaponWithBase(ItemRarity rarity, String base) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        if (base == null || base.isBlank()) base = "Stone Axe";

        // Strictly deterministic 1:1 mapping between weapon base type, inventory icon, and 3D hand weapon!
        String weaponIcon;
        boolean heavy;
        String lower = base.toLowerCase();
        if (lower.contains("sword") || lower.contains("blade")) {
            weaponIcon = "sword";
            heavy = true;
        } else if (lower.contains("club") || lower.contains("maul")) {
            weaponIcon = "club";
            heavy = false;
        } else if (lower.contains("cleaver") || lower.contains("chopper")) {
            weaponIcon = "cleaver";
            heavy = true;
        } else {
            weaponIcon = "axe";
            heavy = lower.contains("stone");
        }

        float min = 13f + rng.nextInt(5);
        float max = min + 8f + rng.nextInt(7);
        float physPct = 0f;
        float ias = 0f;
        float crit = 0f;
        List<String> affixes = new ArrayList<>();

        String name = base;
        if (rarity == ItemRarity.MAGIC) {
            physPct = 0.15f + rng.nextInt(16) / 100f;
            ias = 0.06f + rng.nextInt(8) / 100f;
            name = "Brutal " + base + " of Skill";
            affixes.add(Math.round(physPct * 100) + "% increased Physical Damage");
            affixes.add("+" + Math.round(ias * 100) + "% increased Attack Speed");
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
        }
        affixes.add("Sockets: R-R");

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
                .physicalDamagePercent(physPct)
                .attackSpeedBonus(ias)
                .critChanceBonus(crit)
                .redSockets(2)
                .affixes(affixes)
                .build();
    }

    public Item rollArmor(ItemRarity rarity) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        String[] bases = {"Plate Vest", "Chestplate", "Scale Vest", "Weathered Jerkin"};
        String base = bases[rng.nextInt(bases.length)];

        float armor = 14f + rng.nextInt(10);
        float life = 0f;
        float mana = 0f;
        List<String> affixes = new ArrayList<>();
        String name = base;

        if (rarity == ItemRarity.MAGIC) {
            life = 14f + rng.nextInt(14);
            armor += 8f;
            name = "Hale " + base;
            affixes.add("+" + Math.round(life) + " to Maximum Life");
            affixes.add("+" + Math.round(armor) + " Armour");
        } else if (rarity == ItemRarity.RARE) {
            life = 24f + rng.nextInt(22);
            mana = 10f + rng.nextInt(12);
            armor += 18f;
            name = RARE_PREFIXES[rng.nextInt(RARE_PREFIXES.length)] + " "
                    + RARE_ARMOR_SUFFIXES[rng.nextInt(RARE_ARMOR_SUFFIXES.length)];
            affixes.add("+" + Math.round(life) + " to Maximum Life");
            affixes.add("+" + Math.round(mana) + " to Maximum Mana");
            affixes.add("+" + Math.round(armor) + " Armour");
        } else {
            affixes.add("+" + Math.round(armor) + " Armour");
        }

        return Item.builder()
                .id(nextId())
                .name(name)
                .baseType(base)
                .type(ItemType.ARMOR)
                .rarity(rarity)
                .iconKey("armor")
                .gridWidth(2)
                .gridHeight(3)
                .bonusArmor(armor)
                .bonusLife(life)
                .bonusMana(mana)
                .redSockets(2)
                .affixes(affixes)
                .build();
    }

    public Item rollRing(ItemRarity rarity) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        String[] bases = {"Iron Ring", "Coral Ring", "Sapphire Ring"};
        String base = bases[rng.nextInt(bases.length)];

        float life = base.equals("Coral Ring") ? 18f : 8f;
        float mana = base.equals("Sapphire Ring") ? 15f : 6f;
        float phys = base.equals("Iron Ring") ? 0.12f : 0.06f;
        float crit = 0f;
        List<String> affixes = new ArrayList<>();
        String name = base;

        if (rarity == ItemRarity.MAGIC) {
            life += rng.nextInt(10);
            phys += 0.05f;
            name = "Stout " + base + " of Fury";
        } else if (rarity == ItemRarity.RARE) {
            life += 12f + rng.nextInt(14);
            mana += 8f + rng.nextInt(10);
            phys += 0.10f;
            crit = 0.04f;
            name = RARE_PREFIXES[rng.nextInt(RARE_PREFIXES.length)] + " "
                    + RARE_RING_SUFFIXES[rng.nextInt(RARE_RING_SUFFIXES.length)];
        }

        affixes.add("+" + Math.round(life) + " to Maximum Life");
        affixes.add("+" + Math.round(mana) + " to Maximum Mana");
        affixes.add(Math.round(phys * 100) + "% increased Physical Damage");
        if (crit > 0f) {
            affixes.add("+" + Math.round(crit * 100) + "% to Critical Strike Chance");
        }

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
                .physicalDamagePercent(phys)
                .critChanceBonus(crit)
                .affixes(affixes)
                .build();
    }

    private String nextId() {
        return UUID.randomUUID().toString().substring(0, 8);
    }
}
