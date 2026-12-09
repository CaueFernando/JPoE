package com.jpoe.service;

import com.jpoe.domain.AffixCategory;
import com.jpoe.domain.AffixDefinition;
import com.jpoe.domain.GemColor;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemBaseDefinition;
import com.jpoe.domain.ItemCategory;
import com.jpoe.domain.ItemRarity;
import com.jpoe.domain.ItemSocket;
import com.jpoe.domain.ItemType;
import com.jpoe.domain.RolledModifier;
import com.jpoe.domain.UniqueItemDefinition;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Extensible, data-driven Currency Crafting & Corruption Stone Engine.
 *
 * Key Invariants:
 * - Item Level controls max explicit Prefix/Suffix capacity (1-44: 2/2, 45-59: 3/3, 60+: 4/4).
 * - Affixes are tier-free (identical roll ranges at every item level).
 * - Corruption Stone adds/replaces 1 dedicated {@code corruptionImplicit}, never occupies prefix/suffix
 *   or natural implicit slots, and NEVER blocks future crafting, sockets, colors, links, or affix ops.
 * - All other crafting operations preserve {@code naturalImplicits}, {@code corruptionImplicit},
 *   and socketed gems!
 */
@Service
@RequiredArgsConstructor
public class CraftingService {

    private final ItemDataRegistry registry;

    /**
     * Constructs a fresh data-driven item from a base definition at a given {@code itemLevel} and {@code rarity}.
     */
    public Item createFromBase(String baseId, ItemRarity rarity, int itemLevel) {
        return createFromBase(baseId, rarity, itemLevel, ThreadLocalRandom.current());
    }

    public Item createFromBase(String baseId, ItemRarity rarity, int itemLevel, Random rng) {
        ItemBaseDefinition base = registry.getBaseById(baseId);
        if (base == null) {
            throw new IllegalArgumentException("Unknown item baseId: " + baseId);
        }
        int ilvl = Math.max(1, itemLevel);
        List<ItemSocket> sockets = rollInitialSockets(base.getMaxSockets(), rarity, rng,
                base.getReqStr(), base.getReqDex(), base.getReqInt());

        Item item = Item.builder()
                .id(UUID.randomUUID().toString().substring(0, 8))
                .name(base.getName())
                .baseType(base.getName())
                .baseId(base.getId())
                .type(base.getCategory().getLegacyItemType())
                .category(base.getCategory())
                .rarity(rarity)
                .itemLevel(ilvl)
                .requiredLevel(base.getRequiredLevel())
                .reqStr(base.getReqStr())
                .reqDex(base.getReqDex())
                .reqInt(base.getReqInt())
                .iconKey(base.getIconKey())
                .gridWidth(base.getGridWidth())
                .gridHeight(base.getGridHeight())
                .minDamage(base.getBaseMinDamage())
                .maxDamage(base.getBaseMaxDamage())
                .baseArmour(base.getBaseArmour())
                .baseEvasion(base.getBaseEvasion())
                .baseEnergyShield(base.getBaseEnergyShield())
                .baseBlockChance(base.getBaseBlockChance())
                .baseFocus(base.getBaseFocus())
                .bonusArmor(base.getBaseArmour())
                .maxSockets(base.getMaxSockets())
                .naturalImplicits(new ArrayList<>(base.getNaturalImplicits()))
                .explicitModifiers(new ArrayList<>())
                .sockets(sockets)
                .build();

        if (rarity == ItemRarity.MAGIC || rarity == ItemRarity.RARE) {
            rerollExplicitModifiers(item, rarity, rng);
        }
        syncDisplayAffixes(item);
        return item;
    }

    /**
     * Instantiates a curated data-driven Unique Item from {@code data/unique_items.yml}
     * with its exact fixed modifiers, base natural implicits, iconKey, and flavor text!
     */
    public Item createUnique(String uniqueId) {
        UniqueItemDefinition u = registry.getUniqueById(uniqueId);
        if (u == null) {
            throw new IllegalArgumentException("Unknown uniqueId: " + uniqueId);
        }
        ItemBaseDefinition base = registry.getBaseById(u.getBaseId());
        if (base == null) {
            throw new IllegalArgumentException("Unique " + uniqueId + " references unknown baseId: " + u.getBaseId());
        }
        Item item = Item.builder()
                .id(UUID.randomUUID().toString().substring(0, 8))
                .name(u.getName())
                .baseType(base.getName())
                .baseId(base.getId())
                .type(base.getCategory().getLegacyItemType())
                .category(base.getCategory())
                .rarity(ItemRarity.UNIQUE)
                .itemLevel(u.getItemLevel())
                .requiredLevel(u.getRequiredLevel())
                .reqStr(base.getReqStr())
                .reqDex(base.getReqDex())
                .reqInt(base.getReqInt())
                .iconKey(u.getIconKey())
                .gridWidth(base.getGridWidth())
                .gridHeight(base.getGridHeight())
                .minDamage(base.getBaseMinDamage())
                .maxDamage(base.getBaseMaxDamage())
                .baseArmour(base.getBaseArmour())
                .baseEvasion(base.getBaseEvasion())
                .baseEnergyShield(base.getBaseEnergyShield())
                .baseBlockChance(base.getBaseBlockChance())
                .baseFocus(base.getBaseFocus())
                .bonusArmor(base.getBaseArmour())
                .maxSockets(base.getMaxSockets())
                .naturalImplicits(new ArrayList<>(base.getNaturalImplicits()))
                .explicitModifiers(new ArrayList<>(u.getFixedModifiers()))
                .sockets(rollInitialSockets(base.getMaxSockets(), ItemRarity.UNIQUE, ThreadLocalRandom.current()))
                .build();
        syncDisplayAffixes(item);
        if (u.getFlavorText() != null && !u.getFlavorText().isBlank()) {
            item.getAffixes().add(u.getFlavorText());
        }
        return item;
    }

    public Item rollRandomUnique(Random rng) {
        List<UniqueItemDefinition> all = new ArrayList<>(registry.getAllUniques());
        if (all.isEmpty()) return null;
        return createUnique(all.get(rng.nextInt(all.size())).getId());
    }

    /**
     * Applies any crafting currency orb (including Corruption Stone) to an equippable target item.
     */
    public Optional<Item> applyCurrency(Item orb, Item target) {
        return applyCurrency(orb, target, ThreadLocalRandom.current());
    }

    public Optional<Item> applyCurrency(Item orb, Item target, Random rng) {
        if (orb == null || target == null || orb.getType() != ItemType.CURRENCY || !target.isEquippable()) {
            return Optional.empty();
        }
        String n = orb.getName();
        if (n == null) return Optional.empty();

        if (n.contains("Corruption Stone")) {
            return applyCorruptionStone(target, rng);
        }
        if (n.contains("Chromatic")) {
            return applyChromaticOrb(target, rng);
        }
        if (n.contains("Jeweller")) {
            return applyJewellersOrb(target, rng);
        }
        if (n.contains("Fusing")) {
            return applyFusingOrb(target);
        }
        if (n.contains("Transmutation")) {
            return applyTransmutation(target, rng);
        }
        if (n.contains("Augmentation")) {
            return applyAugmentation(target, rng);
        }
        if (n.contains("Alchemy")) {
            return applyAlchemy(target, rng);
        }
        if (n.contains("Chaos")) {
            return applyChaosOrb(target, rng);
        }
        if (n.contains("Exalted")) {
            return applyExaltedOrb(target, rng);
        }
        if (n.contains("Annulment")) {
            return applyAnnulmentOrb(target, rng);
        }
        if (n.contains("Divine")) {
            return applyDivineOrb(target, rng);
        }
        if (n.contains("Scouring")) {
            return applyScouringOrb(target);
        }
        return Optional.empty();
    }

    /**
     * Corruption Stone:
     * - Rolls 1 dedicated Corruption Implicit from {@code data/corruption_implicits.yml}.
     * - Replaces any existing Corruption Implicit (no unbounded stacking).
     * - Preserves naturalImplicits, explicit prefixes/suffixes, rarity, sockets, links, and NEVER locks crafting!
     */
    public Optional<Item> applyCorruptionStone(Item target, Random rng) {
        ItemCategory cat = target.resolveCategory();
        if (cat == null) return Optional.empty();
        List<AffixDefinition> pool = registry.getEligibleCorruptionImplicits(cat);
        if (pool.isEmpty()) return Optional.empty();

        // If already corrupted, prefer rolling a different corruption implicit when >1 exists
        List<AffixDefinition> filtered = pool;
        if (target.getCorruptionImplicit() != null && pool.size() > 1) {
            String prevId = target.getCorruptionImplicit().affixId();
            filtered = pool.stream().filter(a -> !a.getId().equals(prevId)).toList();
            if (filtered.isEmpty()) filtered = pool;
        }
        AffixDefinition chosen = registry.pickWeighted(filtered, rng);
        target.setCorruptionImplicit(chosen.roll(rng));
        syncDisplayAffixes(target);
        return Optional.of(target);
    }

    public Optional<Item> applyTransmutation(Item target, Random rng) {
        if (target.getRarity() != ItemRarity.NORMAL) return Optional.empty();
        target.setRarity(ItemRarity.MAGIC);
        rerollExplicitModifiers(target, ItemRarity.MAGIC, rng);
        syncDisplayAffixes(target);
        return Optional.of(target);
    }

    public Optional<Item> applyAugmentation(Item target, Random rng) {
        if (target.getRarity() != ItemRarity.MAGIC) return Optional.empty();
        boolean added = addSingleRandomAffix(target, ItemRarity.MAGIC, rng);
        if (!added) return Optional.empty();
        syncDisplayAffixes(target);
        return Optional.of(target);
    }

    public Optional<Item> applyAlchemy(Item target, Random rng) {
        if (target.getRarity() != ItemRarity.NORMAL) return Optional.empty();
        target.setRarity(ItemRarity.RARE);
        rerollExplicitModifiers(target, ItemRarity.RARE, rng);
        syncDisplayAffixes(target);
        return Optional.of(target);
    }

    public Optional<Item> applyChaosOrb(Item target, Random rng) {
        if (target.getRarity() != ItemRarity.RARE) return Optional.empty();
        rerollExplicitModifiers(target, ItemRarity.RARE, rng);
        syncDisplayAffixes(target);
        return Optional.of(target);
    }

    public Optional<Item> applyExaltedOrb(Item target, Random rng) {
        if (target.getRarity() != ItemRarity.RARE) return Optional.empty();
        boolean added = addSingleRandomAffix(target, ItemRarity.RARE, rng);
        if (!added) return Optional.empty();
        syncDisplayAffixes(target);
        return Optional.of(target);
    }

    public Optional<Item> applyAnnulmentOrb(Item target, Random rng) {
        if (target.getRarity() != ItemRarity.MAGIC && target.getRarity() != ItemRarity.RARE) {
            return Optional.empty();
        }
        List<RolledModifier> mods = target.getExplicitModifiers();
        if (mods == null || mods.isEmpty()) return Optional.empty();
        mods.remove(rng.nextInt(mods.size()));
        syncDisplayAffixes(target);
        return Optional.of(target);
    }

    /**
     * Divine Orb: rerolls base values of existing explicit modifiers within each affix definition's allowed range!
     * Amplified effective values recalculate automatically via {@code ItemModifierEvaluator}.
     */
    public Optional<Item> applyDivineOrb(Item target, Random rng) {
        List<RolledModifier> mods = target.getExplicitModifiers();
        if (mods == null || mods.isEmpty()) return Optional.empty();
        List<RolledModifier> rerolled = new ArrayList<>(mods.size());
        for (RolledModifier rm : mods) {
            AffixDefinition def = registry.getAffixById(rm.affixId());
            rerolled.add(def != null ? def.roll(rng) : rm);
        }
        target.setExplicitModifiers(rerolled);
        syncDisplayAffixes(target);
        return Optional.of(target);
    }

    public Optional<Item> applyScouringOrb(Item target) {
        if (target.getRarity() != ItemRarity.MAGIC && target.getRarity() != ItemRarity.RARE) {
            return Optional.empty();
        }
        target.setRarity(ItemRarity.NORMAL);
        target.setExplicitModifiers(new ArrayList<>());
        if (target.getBaseType() != null) {
            target.setName(target.getBaseType());
        }
        syncDisplayAffixes(target);
        return Optional.of(target);
    }

    public Optional<Item> applyChromaticOrb(Item target, Random rng) {
        if (!target.hasSockets() || target.hasAnySocketedGem()) return Optional.empty();
        GemColor[] cols = GemColor.values();
        for (ItemSocket s : target.getSockets()) {
            s.setColor(cols[rng.nextInt(cols.length)]);
        }
        return Optional.of(target);
    }

    public Optional<Item> applyJewellersOrb(Item target, Random rng) {
        ItemCategory cat = target.resolveCategory();
        int maxS = target.getMaxSockets() > 0 ? target.getMaxSockets() : (cat != null ? cat.getMaxSockets() : 0);
        if (maxS <= 1 || target.hasAnySocketedGem()) return Optional.empty();
        int cur = target.getSockets() != null ? target.getSockets().size() : 0;
        int newCount = 1 + rng.nextInt(maxS);
        if (newCount == cur && maxS > 1) {
            newCount = (newCount % maxS) + 1;
        }
        target.setSockets(buildExactSocketList(newCount, rng));
        return Optional.of(target);
    }

    public Optional<Item> applyFusingOrb(Item target) {
        if (!target.hasSockets() || target.getSockets().size() < 2) return Optional.empty();
        List<ItemSocket> sockets = target.getSockets();
        for (int i = 0; i < sockets.size() - 1; i++) {
            sockets.get(i).setLinkedToNext(true);
        }
        return Optional.of(target);
    }

    private void rerollExplicitModifiers(Item item, ItemRarity rarity, Random rng) {
        int maxP = registry.getMaxPrefixes(rarity, item.getItemLevel());
        int maxS = registry.getMaxSuffixes(rarity, item.getItemLevel());
        int minTotal = Math.min(maxP + maxS, registry.getRarityCapacity(rarity).minTotal());

        item.setExplicitModifiers(new ArrayList<>());
        int targetTotal;
        if (rarity == ItemRarity.MAGIC) {
            targetTotal = 1 + (rng.nextDouble() < 0.60 ? 1 : 0);
            targetTotal = Math.min(targetTotal, maxP + maxS);
        } else if (rarity == ItemRarity.RARE) {
            int cap = maxP + maxS;
            targetTotal = minTotal + (cap > minTotal ? rng.nextInt(cap - minTotal + 1) : 0);
        } else {
            targetTotal = 0;
        }

        for (int i = 0; i < targetTotal; i++) {
            if (!addSingleRandomAffix(item, rarity, rng)) break;
        }

        if (rarity == ItemRarity.MAGIC) {
            updateMagicName(item);
        } else if (rarity == ItemRarity.RARE) {
            updateRareName(item, rng);
        }
    }

    public boolean addSingleRandomAffix(Item item, ItemRarity rarity, Random rng) {
        ItemCategory cat = item.resolveCategory();
        if (cat == null) return false;
        int maxP = registry.getMaxPrefixes(rarity, item.getItemLevel());
        int maxS = registry.getMaxSuffixes(rarity, item.getItemLevel());
        boolean canPrefix = item.countPrefixes() < maxP;
        boolean canSuffix = item.countSuffixes() < maxS;
        if (!canPrefix && !canSuffix) return false;

        List<AffixDefinition> availP = canPrefix
                ? registry.getEligiblePrefixes(cat).stream().filter(a -> !item.hasExclusivityGroup(a.getExclusivityGroup())).toList()
                : List.of();
        List<AffixDefinition> availS = canSuffix
                ? registry.getEligibleSuffixes(cat).stream().filter(a -> !item.hasExclusivityGroup(a.getExclusivityGroup())).toList()
                : List.of();

        List<AffixDefinition> chosenPool;
        if (!availP.isEmpty() && !availS.isEmpty()) {
            chosenPool = rng.nextBoolean() ? availP : availS;
        } else if (!availP.isEmpty()) {
            chosenPool = availP;
        } else if (!availS.isEmpty()) {
            chosenPool = availS;
        } else {
            return false;
        }

        AffixDefinition picked = registry.pickWeighted(chosenPool, rng);
        if (picked == null) return false;
        if (item.getExplicitModifiers() == null) {
            item.setExplicitModifiers(new ArrayList<>());
        }
        item.getExplicitModifiers().add(picked.roll(rng));
        return true;
    }

    private void updateMagicName(Item item) {
        String base = item.getBaseType() != null ? item.getBaseType() : item.getName();
        String pre = null;
        String suf = null;
        for (RolledModifier rm : item.getExplicitModifiers()) {
            if (rm.category() == AffixCategory.PREFIX && pre == null) pre = rm.name();
            if (rm.category() == AffixCategory.SUFFIX && suf == null) suf = rm.name();
        }
        StringBuilder sb = new StringBuilder();
        if (pre != null) sb.append(pre).append(" ");
        sb.append(base);
        if (suf != null) sb.append(" ").append(suf);
        item.setName(sb.toString());
    }

    private void updateRareName(Item item, Random rng) {
        String[] p1 = {
                "Bramble", "Viper", "Blood", "Rift", "Gloom", "Woe", "Grim", "Dread",
                "Storm", "Ash", "Astral", "Celestial", "Blight", "Soul", "Vengeance", "Foe", "Pandemonium", "Rune"
        };
        ItemCategory cat = item.resolveCategory();
        String[] p2 = (cat == null)
                ? new String[]{"Edge", "Ward", "Band", "Crest", "Guard"}
                : switch (cat) {
                    case WAND -> new String[]{"Spire", "Calling", "Bane", "Song", "Spark", "Cry", "Torment", "Whisper"};
                    case DAGGER -> new String[]{"Fang", "Stinger", "Needle", "Razor", "Shiv", "Bite", "Spike", "Thorn"};
                    case ONE_HAND_MACE, TWO_HAND_MACE -> new String[]{"Maul", "Breaker", "Smasher", "Crusher", "Bludgeon", "Knell", "Star", "Pounder"};
                    case SHIELD -> new String[]{"Bastion", "Ward", "Aegis", "Bulwark", "Guard", "Tower", "Keeper", "Barrier"};
                    case ONE_HAND_SWORD, TWO_HAND_SWORD -> new String[]{"Edge", "Blade", "Slicer", "Brand", "Sever", "Bite", "Reaver"};
                    case ONE_HAND_AXE, TWO_HAND_AXE -> new String[]{"Cleaver", "Reaver", "Render", "Scourge", "Hew", "Bane", "Butcher"};
                    case STAFF -> new String[]{"Spire", "Pillar", "Bough", "Cane", "Branch", "Gnarl"};
                    case BOW -> new String[]{"Volley", "Horn", "String", "Arch", "Breeze", "Quill"};
                    case HELMET -> new String[]{"Crown", "Brow", "Crest", "Visor", "Mask", "Helm", "Veil"};
                    case BODY_ARMOUR -> new String[]{"Carapace", "Shell", "Shroud", "Mantle", "Coat", "Plate", "Hide"};
                    case GLOVES -> new String[]{"Grasp", "Fist", "Claw", "Touch", "Knuckle", "Grip", "Mitts"};
                    case BOOTS -> new String[]{"Treads", "Stride", "Track", "Greaves", "Walk", "Steps", "Spur"};
                    case RING -> new String[]{"Band", "Coil", "Loop", "Circle", "Gyre", "Knot", "Hold"};
                    case AMULET -> new String[]{"Talisman", "Locket", "Pendant", "Choker", "Beads", "Charm", "Torc"};
                    case BELT -> new String[]{"Girdle", "Buckle", "Clasp", "Strap", "Bind", "Tether", "Shackle"};
                };
        item.setName(p1[rng.nextInt(p1.length)] + " " + p2[rng.nextInt(p2.length)]);
    }

    public void syncDisplayAffixes(Item item) {
        item.setAffixes(new ArrayList<>(item.getEffectiveAffixLines(false)));
    }

    private List<ItemSocket> rollInitialSockets(int maxSockets, ItemRarity rarity, Random rng) {
        return rollInitialSockets(maxSockets, rarity, rng, 1, 0, 0);
    }

    private List<ItemSocket> rollInitialSockets(int maxSockets, ItemRarity rarity, Random rng, int reqStr, int reqDex, int reqInt) {
        if (maxSockets <= 0) return new ArrayList<>();
        int count;
        if (rarity == ItemRarity.UNIQUE) {
            count = Math.min(maxSockets, Math.max(2, maxSockets - (rng.nextDouble() < 0.45 ? 0 : 1)));
        } else if (rarity == ItemRarity.RARE) {
            count = Math.min(maxSockets, 2 + rng.nextInt(Math.max(1, maxSockets - 1)));
        } else {
            count = 1 + rng.nextInt(Math.min(maxSockets, Math.max(1, maxSockets - 1)));
        }
        return buildWeightedSocketList(Math.max(1, Math.min(maxSockets, count)), rng, reqStr, reqDex, reqInt);
    }

    private List<ItemSocket> buildExactSocketList(int count, Random rng) {
        return buildWeightedSocketList(count, rng, 1, 0, 0);
    }

    private List<ItemSocket> buildWeightedSocketList(int count, Random rng, int reqStr, int reqDex, int reqInt) {
        if (count <= 0) return new ArrayList<>();
        int wR = 12 + Math.max(0, reqStr);
        int wG = 12 + Math.max(0, reqDex);
        int wB = 12 + Math.max(0, reqInt);
        int total = wR + wG + wB;
        List<ItemSocket> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            int roll = rng.nextInt(total);
            GemColor c = roll < wR ? GemColor.RED : (roll < wR + wG ? GemColor.GREEN : GemColor.BLUE);
            boolean linked = (i < count - 1) && (i == 0 || rng.nextDouble() < 0.72);
            list.add(new ItemSocket(c, null, linked));
        }
        return list;
    }
}
