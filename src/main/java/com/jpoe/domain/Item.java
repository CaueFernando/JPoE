package com.jpoe.domain;

import com.jpoe.engine.modifier.Modifier;
import com.jpoe.engine.modifier.StatType;
import lombok.Builder;
import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Data
@Builder
public class Item {
    private String id;
    private String name;
    private String baseType;
    private ItemType type;
    private ItemRarity rarity;

    /** Icon lookup key in GameAssets (e.g. "axe", "club", "sword", "armor", "ring", "gem", "support_red", "orb_chrom", ...) */
    @Builder.Default
    private String iconKey = "axe";

    /** Diablo / Path of Exile inventory matrix footprint in grid cells. */
    @Builder.Default
    private int gridWidth = 1;
    @Builder.Default
    private int gridHeight = 1;

    // Weapon & Offensive stats
    private float minDamage;
    private float maxDamage;
    private float attackSpeedBonus; // e.g., 0.12 = +12%
    private float critChanceBonus;  // e.g., 0.05 = +5%
    private float physicalDamagePercent; // e.g., 0.25 = +25%
    private float bonusFireMin;
    private float bonusFireMax;
    private float bonusColdMin;
    private float bonusColdMax;
    private float bonusLightningMin;
    private float bonusLightningMax;

    // Defensive / accessory stats
    private float bonusLife;
    private float bonusMana;
    private float bonusArmor;
    private float fireResistance;
    private float coldResistance;
    private float lightningResistance;

    // Skill / Support Gem payload
    private SkillType grantedSkill;
    private SupportGemType supportGemType;
    private GemColor gemColor;

    // Authentic PoE colored & linked Sockets on Weapons and Armour!
    @Builder.Default
    private List<ItemSocket> sockets = new ArrayList<>();

    // Legacy visual count kept synced for convenience
    @Builder.Default
    private int redSockets = 0;

    @Builder.Default
    private List<String> affixes = new ArrayList<>();

    public String getFullTitle() {
        if (baseType == null || baseType.isBlank() || name.equals(baseType)) {
            return name;
        }
        return name + " (" + baseType + ")";
    }

    public boolean isEquippable() {
        return type == ItemType.WEAPON || type == ItemType.ARMOR || type == ItemType.RING;
    }

    public boolean isGem() {
        return type == ItemType.SKILL_GEM || type == ItemType.SUPPORT_GEM;
    }

    public boolean isSkillGem() {
        return type == ItemType.SKILL_GEM && grantedSkill != null;
    }

    public boolean isSupportGem() {
        return type == ItemType.SUPPORT_GEM && supportGemType != null;
    }

    public boolean isCraftingOrb() {
        return type == ItemType.CURRENCY
                && (name.contains("Transmutation") || name.contains("Alchemy") || name.contains("Chaos")
                || name.contains("Augmentation") || name.contains("Chromatic") || name.contains("Fusing"));
    }

    public boolean hasSockets() {
        return sockets != null && !sockets.isEmpty();
    }

    public boolean canSocketGemAt(int index, Item gem) {
        if (sockets == null || index < 0 || index >= sockets.size()) return false;
        return sockets.get(index).acceptsGem(gem);
    }

    /** Inserts gem into socket index, returning any previously socketed gem (or null). */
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

    /**
     * Walks the exact PoE link group containing the given Active Skill Gem and collects
     * every distinct SupportGemType connected to it via linkedToNext chains!
     */
    public List<SupportGemType> getLinkedSupportsFor(SkillType skill) {
        if (sockets == null || sockets.isEmpty() || skill == null) return List.of();
        List<SupportGemType> best = List.of();
        for (int i = 0; i < sockets.size(); i++) {
            Item gem = sockets.get(i).getSocketedGem();
            if (gem != null && gem.getGrantedSkill() == skill) {
                int start = i;
                while (start > 0 && sockets.get(start - 1).isLinkedToNext()) {
                    start--;
                }
                int end = i;
                while (end < sockets.size() - 1 && sockets.get(end).isLinkedToNext()) {
                    end++;
                }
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
     * Emits all active stat modifiers granted by this equipped item into the unified Modifier Engine.
     */
    public List<Modifier> toModifiers() {
        String src = "item:" + (id != null ? id : name);
        List<Modifier> out = new ArrayList<>();
        if (bonusLife != 0f) out.add(Modifier.flat(StatType.MAX_LIFE, bonusLife, src));
        if (bonusMana != 0f) out.add(Modifier.flat(StatType.MAX_MANA, bonusMana, src));
        if (bonusArmor != 0f) out.add(Modifier.flat(StatType.ARMOUR, bonusArmor, src));
        if (fireResistance != 0f) out.add(Modifier.flat(StatType.FIRE_RESISTANCE, fireResistance, src));
        if (coldResistance != 0f) out.add(Modifier.flat(StatType.COLD_RESISTANCE, coldResistance, src));
        if (lightningResistance != 0f) out.add(Modifier.flat(StatType.LIGHTNING_RESISTANCE, lightningResistance, src));
        if (physicalDamagePercent != 0f) out.add(Modifier.increased(StatType.PHYSICAL_DAMAGE, physicalDamagePercent, src));
        if (attackSpeedBonus != 0f) out.add(Modifier.increased(StatType.ATTACK_SPEED, attackSpeedBonus, src));
        if (critChanceBonus != 0f) out.add(Modifier.flat(StatType.CRIT_CHANCE, critChanceBonus, src));
        if (bonusFireMax > 0f) out.add(Modifier.flatRange(StatType.FIRE_DAMAGE, bonusFireMin, bonusFireMax, src));
        if (bonusColdMax > 0f) out.add(Modifier.flatRange(StatType.COLD_DAMAGE, bonusColdMin, bonusColdMax, src));
        if (bonusLightningMax > 0f) out.add(Modifier.flatRange(StatType.LIGHTNING_DAMAGE, bonusLightningMin, bonusLightningMax, src));
        return out;
    }
}
