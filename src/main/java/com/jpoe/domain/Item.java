package com.jpoe.domain;

import com.jpoe.engine.modifier.Modifier;
import lombok.Builder;
import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Data
@Builder
public class Item {
    public static final int CURRENCY_MAX_STACK = 999;

    private String id;
    private String name;
    private String baseType;
    private String baseId;
    private ItemType type;
    private ItemCategory category;
    private ItemRarity rarity;

    /** Stack size for Currency Orbs / stackable consumables (up to 999 per inventory slot!). */
    @Builder.Default
    private int stackCount = 1;
    @Builder.Default
    private int maxStackSize = 1;

    /** Item Level determines MAX explicit prefix/suffix slots (NOT affix tiers or roll ranges!). */
    @Builder.Default
    private int itemLevel = 1;

    /** Character equip requirements (distinct from itemLevel!). */
    @Builder.Default
    private int requiredLevel = 1;
    private int reqStr;
    private int reqDex;
    private int reqInt;

    /** Icon lookup key in GameAssets (e.g. "axe", "club", "sword", "armor", "ring", "gem", "support_red", "orb_chrom", ...) */
    @Builder.Default
    private String iconKey = "axe";

    /** Diablo / Path of Exile inventory matrix footprint in grid cells. */
    @Builder.Default
    private int gridWidth = 1;
    @Builder.Default
    private int gridHeight = 1;

    // Base weapon & defence stats
    private float minDamage;
    private float maxDamage;
    private float baseArmour;
    private float baseEvasion;
    private float baseEnergyShield;
    private float baseBlockChance;
    private float baseFocus;
    @Builder.Default
    private int maxSockets = 4;

    // Legacy offensive & defensive fields (maintained for backward compatibility)
    private float attackSpeedBonus;
    private float critChanceBonus;
    private float physicalDamagePercent;
    private float bonusFireMin;
    private float bonusFireMax;
    private float bonusColdMin;
    private float bonusColdMax;
    private float bonusLightningMin;
    private float bonusLightningMax;
    private float bonusLife;
    private float bonusMana;
    private float bonusArmor;
    private float fireResistance;
    private float coldResistance;
    private float lightningResistance;

    // Structured Data-Driven Modifiers (preserving original rolled base values!)
    @Builder.Default
    private List<RolledModifier> naturalImplicits = new ArrayList<>();

    /** Dedicated single Corruption Stone implicit (never occupies prefix/suffix or natural implicit slots, never locks crafting!). */
    private RolledModifier corruptionImplicit;

    @Builder.Default
    private List<RolledModifier> explicitModifiers = new ArrayList<>();

    // Essence Stone / Legacy Gem payload
    private String essenceStoneId;
    private SkillType grantedSkill;
    private SupportGemType supportGemType;
    private GemColor gemColor;

    // Authentic PoE colored & linked Sockets on Weapons and Armour
    @Builder.Default
    private List<ItemSocket> sockets = new ArrayList<>();

    @Builder.Default
    private int redSockets = 0;

    @Builder.Default
    private List<String> affixes = new ArrayList<>();

    public boolean isStackable() {
        return type == ItemType.CURRENCY || maxStackSize > 1;
    }

    public int getEffectiveMaxStackSize() {
        if (type == ItemType.CURRENCY) {
            return Math.max(CURRENCY_MAX_STACK, maxStackSize);
        }
        return Math.max(1, maxStackSize);
    }

    public boolean canStackWith(Item other) {
        if (other == null || other == this) return false;
        if (!isStackable() || !other.isStackable()) return false;
        if (type != other.type) return false;
        return java.util.Objects.equals(name, other.name)
                && java.util.Objects.equals(iconKey, other.iconKey);
    }

    /** Splits {@code takeCount} units off this stack into a new Item instance with a fresh UUID. */
    public Item splitStack(int takeCount) {
        int clamped = Math.max(1, Math.min(stackCount - 1, takeCount));
        if (stackCount <= 1) return null;
        this.stackCount -= clamped;
        return Item.builder()
                .id(java.util.UUID.randomUUID().toString().substring(0, 8))
                .name(name)
                .baseType(baseType)
                .baseId(baseId)
                .type(type)
                .category(category)
                .rarity(rarity)
                .iconKey(iconKey)
                .gridWidth(gridWidth)
                .gridHeight(gridHeight)
                .stackCount(clamped)
                .maxStackSize(getEffectiveMaxStackSize())
                .affixes(affixes != null ? new ArrayList<>(affixes) : new ArrayList<>())
                .build();
    }

    public ItemCategory resolveCategory() {
        if (category != null) return category;
        if (type == null) return null;
        return switch (type) {
            case RING -> (baseType != null && baseType.toLowerCase().contains("amulet"))
                    ? ItemCategory.AMULET : ItemCategory.RING;
            case ARMOR -> {
                String bt = baseType != null ? baseType.toLowerCase() : "";
                if (bt.contains("helmet") || bt.contains("hat") || bt.contains("burgonet") || bt.contains("circlet")) yield ItemCategory.HELMET;
                if (bt.contains("glove") || bt.contains("gauntlet")) yield ItemCategory.GLOVES;
                if (bt.contains("boot") || bt.contains("greave")) yield ItemCategory.BOOTS;
                if (bt.contains("belt")) yield ItemCategory.BELT;
                if (bt.contains("shield")) yield ItemCategory.SHIELD;
                yield ItemCategory.BODY_ARMOUR;
            }
            case WEAPON -> {
                String bt = baseType != null ? baseType.toLowerCase() : "";
                if (bt.contains("battleaxe") || bt.contains("2h axe") || bt.contains("two-handed axe")) yield ItemCategory.TWO_HAND_AXE;
                if (bt.contains("greatsword") || bt.contains("exquisite blade") || bt.contains("two-handed sword")) yield ItemCategory.TWO_HAND_SWORD;
                if (bt.contains("sword") || bt.contains("oni-goroshi")) yield ItemCategory.ONE_HAND_SWORD;
                if (bt.contains("dagger") || bt.contains("shank")) yield ItemCategory.DAGGER;
                if (bt.contains("wand")) yield ItemCategory.WAND;
                if (bt.contains("staff") || bt.contains("branch")) yield ItemCategory.STAFF;
                if (bt.contains("bow")) yield ItemCategory.BOW;
                if (bt.contains("maul") || bt.contains("piledriver")) yield ItemCategory.TWO_HAND_MACE;
                if (bt.contains("club") || bt.contains("mace")) yield ItemCategory.ONE_HAND_MACE;
                yield ItemCategory.ONE_HAND_AXE;
            }
            default -> null;
        };
    }

    public String getFullTitle() {
        if (baseType == null || baseType.isBlank() || name.equals(baseType)) {
            return name;
        }
        return name + " (" + baseType + ")";
    }

    public boolean isEquippable() {
        return resolveCategory() != null;
    }

    public boolean isEssenceStone() {
        return type == ItemType.ESSENCE_STONE && essenceStoneId != null && !essenceStoneId.isBlank();
    }

    public boolean isGem() {
        return type == ItemType.ESSENCE_STONE || type == ItemType.SKILL_GEM || type == ItemType.SUPPORT_GEM;
    }

    public List<SocketResonanceDefinition.ActiveResonance> getActiveResonances() {
        return com.jpoe.service.SocketSystemRegistry.getDefault().evaluateActiveResonances(this);
    }

    public boolean isSkillGem() {
        return type == ItemType.SKILL_GEM && grantedSkill != null;
    }

    public boolean isSupportGem() {
        return type == ItemType.SUPPORT_GEM && supportGemType != null;
    }

    public boolean isCraftingOrb() {
        if (type != ItemType.CURRENCY || name == null) return false;
        return name.contains("Transmutation") || name.contains("Alchemy") || name.contains("Chaos")
                || name.contains("Augmentation") || name.contains("Chromatic") || name.contains("Fusing")
                || name.contains("Corruption Stone") || name.contains("Exalted") || name.contains("Annulment")
                || name.contains("Divine") || name.contains("Scouring") || name.contains("Jeweller");
    }

    public boolean hasStructuredModifiers() {
        return (explicitModifiers != null && !explicitModifiers.isEmpty())
                || (naturalImplicits != null && !naturalImplicits.isEmpty())
                || corruptionImplicit != null;
    }

    public int countPrefixes() {
        if (explicitModifiers == null) return 0;
        int c = 0;
        for (RolledModifier rm : explicitModifiers) {
            if (rm != null && rm.category() == AffixCategory.PREFIX) c++;
        }
        return c;
    }

    public int countSuffixes() {
        if (explicitModifiers == null) return 0;
        int c = 0;
        for (RolledModifier rm : explicitModifiers) {
            if (rm != null && rm.category() == AffixCategory.SUFFIX) c++;
        }
        return c;
    }

    public boolean hasExclusivityGroup(String group) {
        if (group == null || group.isBlank() || explicitModifiers == null) return false;
        for (RolledModifier rm : explicitModifiers) {
            if (rm != null && group.equals(rm.exclusivityGroup())) return true;
        }
        return false;
    }

    public boolean hasAmplificationImplicit() {
        return ItemModifierEvaluator.hasAmplification(this);
    }

    public List<String> getEffectiveAffixLines(boolean showOriginal) {
        return ItemModifierEvaluator.formatExplicitLines(this, showOriginal);
    }

    public boolean hasSockets() {
        return sockets != null && !sockets.isEmpty();
    }

    public boolean canSocketGemAt(int index, Item gem) {
        if (sockets == null || index < 0 || index >= sockets.size()) return false;
        return sockets.get(index).acceptsGem(gem);
    }

    public Item socketGemAt(int index, Item gem) {
        if (!canSocketGemAt(index, gem)) return gem;
        ItemSocket slot = sockets.get(index);
        Item prev = slot.getSocketedGem();
        slot.setSocketedGem(gem);
        return prev;
    }

    public Item unsocketGemAt(int index) {
        if (sockets == null || index < 0 || index >= sockets.size()) return null;
        ItemSocket slot = sockets.get(index);
        Item prev = slot.getSocketedGem();
        slot.setSocketedGem(null);
        return prev;
    }

    public int findFirstMatchingEmptySocket(Item gem) {
        if (sockets == null || gem == null || !gem.isGem()) return -1;
        for (int i = 0; i < sockets.size(); i++) {
            ItemSocket s = sockets.get(i);
            if (s.isEmpty() && s.acceptsGem(gem)) {
                return i;
            }
        }
        return -1;
    }

    public boolean containsSkillGem(SkillType skill) {
        if (sockets == null || skill == null) return false;
        for (ItemSocket s : sockets) {
            if (s.getSocketedGem() != null && s.getSocketedGem().getGrantedSkill() == skill) {
                return true;
            }
        }
        return false;
    }

    public List<SupportGemType> getLinkedSupportsFor(SkillType skill) {
        if (sockets == null || sockets.isEmpty() || skill == null) return List.of();
        List<SupportGemType> best = List.of();
        for (int i = 0; i < sockets.size(); i++) {
            Item gem = sockets.get(i).getSocketedGem();
            if (gem != null && gem.getGrantedSkill() == skill) {
                int start = i;
                while (start > 0 && sockets.get(start - 1).isLinkedToNext()) start--;
                int end = i;
                while (end < sockets.size() - 1 && sockets.get(end).isLinkedToNext()) end++;
                Set<SupportGemType> linked = new LinkedHashSet<>();
                for (int k = start; k <= end; k++) {
                    Item other = sockets.get(k).getSocketedGem();
                    if (other != null && other.isSupportGem()) {
                        linked.add(other.getSupportGemType());
                    }
                }
                if (linked.size() >= best.size()) {
                    best = new ArrayList<>(linked);
                }
            }
        }
        return best;
    }

    public String getSocketString() {
        if (sockets == null || sockets.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < sockets.size(); i++) {
            ItemSocket s = sockets.get(i);
            sb.append(s.getColor().getCode());
            if (i < sockets.size() - 1) {
                sb.append(s.isLinkedToNext() ? "-" : " ");
            }
        }
        return sb.toString();
    }

    public boolean hasAnySocketedGem() {
        if (sockets == null) return false;
        for (ItemSocket s : sockets) {
            if (!s.isEmpty()) return true;
        }
        return false;
    }

    /**
     * Emits all active stat modifiers granted by this equipped item into the unified Modifier Engine,
     * applying dynamic non-recursive prefix/suffix amplification where defined on the base.
     */
    public List<Modifier> toModifiers() {
        return ItemModifierEvaluator.evaluateItemModifiers(this);
    }
}
