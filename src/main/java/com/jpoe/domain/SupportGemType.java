package com.jpoe.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Path of Exile Support Gems: socket into a linked slot on equipped gear to empower
 * compatible Active Skill Gems based on {@link SkillTag} matching in {@code data/supports.yml}!
 */
@Getter
@RequiredArgsConstructor
public enum SupportGemType {
    MELEE_PHYSICAL_DAMAGE(
            "Melee Physical Damage Support",
            "M",
            GemColor.RED,
            "support_red",
            0.38f, 0f, 0f, 0f, 0f, 0f, 0f, 1.30f,
            "+38% More Melee Physical Damage",
            "130% Mana Cost Multiplier"
    ),
    ADDED_FIRE_DAMAGE(
            "Added Fire Damage Support",
            "F",
            GemColor.RED,
            "support_red",
            0f, 0.35f, 0f, 0f, 0f, 0f, 0f, 1.20f,
            "Gain 35% of Physical Damage as Extra Fire Damage",
            "120% Mana Cost Multiplier"
    ),
    LIFE_LEECH(
            "Life Leech Support",
            "L",
            GemColor.RED,
            "support_red",
            0f, 0f, 0f, 0f, 0f, 0f, 0.06f, 1.15f,
            "6% of Supported Skill Damage Leeched as Life",
            "115% Mana Cost Multiplier"
    ),
    FASTER_ATTACKS(
            "Faster Attacks Support",
            "A",
            GemColor.GREEN,
            "support_green",
            0f, 0f, 0.32f, 0f, 0f, 0f, 0f, 1.15f,
            "+32% Increased Attack Speed",
            "115% Mana Cost Multiplier"
    ),
    INCREASED_AREA(
            "Increased Area of Effect Support",
            "E",
            GemColor.BLUE,
            "support_blue",
            0f, 0f, 0f, 0f, 0f, 0.40f, 0f, 1.20f,
            "+40% Increased Area of Effect Radius",
            "120% Mana Cost Multiplier"
    ),
    INCREASED_CRIT(
            "Increased Critical Strikes Support",
            "C",
            GemColor.BLUE,
            "support_blue",
            0f, 0f, 0f, 0.04f, 0.45f, 0f, 0f, 1.20f,
            "+4% to Critical Strike Chance & +45% Crit Multi",
            "120% Mana Cost Multiplier"
    ),
    FASTER_CASTING(
            "Faster Casting Support",
            "S",
            GemColor.BLUE,
            "support_blue",
            0f, 0f, 0.30f, 0f, 0f, 0f, 0f, 1.15f,
            "+30% Increased Cast Speed (Spells Only)",
            "115% Mana Cost Multiplier"
    ),
    MULTIPLE_PROJECTILES(
            "Multiple Projectiles Support",
            "P",
            GemColor.GREEN,
            "support_green",
            0f, 0f, 0f, 0f, 0f, 0f, 0f, 1.35f,
            "+2 Additional Projectiles, 15% Less Projectile Damage",
            "135% Mana Cost Multiplier"
    ),
    VOID_MANIPULATION(
            "Void Manipulation Support",
            "V",
            GemColor.GREEN,
            "support_green",
            0f, 0f, 0f, 0f, 0f, 0f, 0f, 1.25f,
            "Gain 25% Phys / 20% Elem as Extra Chaos Damage",
            "125% Mana Cost Multiplier"
    ),
    INCREASED_DURATION(
            "Increased Duration Support",
            "D",
            GemColor.RED,
            "support_red",
            0f, 0f, 0f, 0f, 0f, 0f, 0f, 1.15f,
            "+45% Increased Skill Effect Duration",
            "115% Mana Cost Multiplier"
    ),
    CONCENTRATED_EFFECT(
            "Concentrated Effect Support",
            "K",
            GemColor.BLUE,
            "support_blue",
            0f, 0f, 0f, 0f, 0f, -0.30f, 0f, 1.30f,
            "45% MORE Area Damage, 30% LESS Area of Effect",
            "130% Mana Cost Multiplier"
    ),
    PIERCE_SUPPORT(
            "Pierce Support",
            "I",
            GemColor.GREEN,
            "support_green",
            0f, 0f, 0f, 0f, 0f, 0f, 0f, 1.20f,
            "Projectiles Pierce +2 Targets & +20% Projectile Speed",
            "120% Mana Cost Multiplier"
    ),
    CHAIN_SUPPORT(
            "Chain Support",
            "H",
            GemColor.GREEN,
            "support_green",
            0f, 0f, 0f, 0f, 0f, 0f, 0f, 1.35f,
            "Projectiles Chain +2 Times, 15% LESS Projectile Damage",
            "135% Mana Cost Multiplier"
    ),
    PYRE_CONVERSION(
            "Pyre Conversion Support",
            "Y",
            GemColor.RED,
            "support_red",
            0f, 0f, 0f, 0f, 0f, 0f, 0f, 1.25f,
            "Converts 50% of Physical Damage to Fire & +20% MORE Fire",
            "125% Mana Cost Multiplier"
    );

    private final String displayName;
    private final String badgeLetter;
    private final GemColor color;
    private final String iconKey;
    private final float morePhysicalBonus;
    private final float extraFireRatio;
    private final float increasedAttackSpeed;
    private final float critChanceBonus;
    private final float critMultiplierBonus;
    private final float aoeRadiusBonus;
    private final float lifeLeechBonus;
    private final float manaCostMultiplier;
    private final String effectLine;
    private final String costLine;
}
