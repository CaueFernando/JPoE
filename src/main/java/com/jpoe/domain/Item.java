package com.jpoe.domain;

import lombok.Builder;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

@Data
@Builder
public class Item {
    private String id;
    private String name;
    private String baseType;
    private ItemType type;
    private ItemRarity rarity;

    /** Icon lookup key in GameAssets (e.g. "axe", "club", "sword", "armor", "ring", "gem", "scroll", "orb_trans", "orb_alch", "orb_chaos") */
    @Builder.Default
    private String iconKey = "axe";

    /** Diablo / Path of Exile inventory matrix footprint in grid cells. */
    @Builder.Default
    private int gridWidth = 1;
    @Builder.Default
    private int gridHeight = 1;

    // Weapon stats
    private float minDamage;
    private float maxDamage;
    private float attackSpeedBonus; // e.g., 0.12 = +12%
    private float critChanceBonus;  // e.g., 0.05 = +5%

    // Defensive / accessory stats
    private float bonusLife;
    private float bonusMana;
    private float bonusArmor;
    private float physicalDamagePercent; // e.g., 0.25 = +25%

    // Skill Gem payload
    private SkillType grantedSkill;

    // Visual sockets on weapons/armor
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

    public boolean isCraftingOrb() {
        return type == ItemType.CURRENCY
                && (name.contains("Transmutation") || name.contains("Alchemy") || name.contains("Chaos") || name.contains("Augmentation"));
    }
}
