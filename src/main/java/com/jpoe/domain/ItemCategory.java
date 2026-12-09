package com.jpoe.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

import java.util.EnumSet;
import java.util.Set;

/**
 * Full JPoE equipment category taxonomy covering all 16+ armour, accessory, weapon, and shield types.
 */
@Getter
@RequiredArgsConstructor
public enum ItemCategory {
    HELMET("Helmet", ItemType.ARMOR, false, false, false, 4, 2, 2),
    BODY_ARMOUR("Body Armour", ItemType.ARMOR, false, false, false, 6, 2, 3),
    GLOVES("Gloves", ItemType.ARMOR, false, false, false, 4, 2, 2),
    BOOTS("Boots", ItemType.ARMOR, false, false, false, 4, 2, 2),
    RING("Ring", ItemType.RING, false, false, false, 0, 1, 1),
    AMULET("Amulet", ItemType.RING, false, false, false, 0, 1, 1),
    BELT("Belt", ItemType.ARMOR, false, false, false, 0, 2, 1),

    ONE_HAND_SWORD("One-Handed Sword", ItemType.WEAPON, true, true, false, 3, 1, 3),
    TWO_HAND_SWORD("Two-Handed Sword", ItemType.WEAPON, true, false, true, 6, 2, 4),
    ONE_HAND_AXE("One-Handed Axe", ItemType.WEAPON, true, true, false, 3, 1, 3),
    TWO_HAND_AXE("Two-Handed Axe", ItemType.WEAPON, true, false, true, 6, 2, 4),
    ONE_HAND_MACE("One-Handed Mace", ItemType.WEAPON, true, true, false, 3, 1, 3),
    TWO_HAND_MACE("Two-Handed Mace", ItemType.WEAPON, true, false, true, 6, 2, 4),
    DAGGER("Dagger", ItemType.WEAPON, true, true, false, 3, 1, 3),
    WAND("Wand", ItemType.WEAPON, true, true, false, 3, 1, 3),
    STAFF("Staff", ItemType.WEAPON, true, false, true, 6, 2, 4),
    BOW("Bow", ItemType.WEAPON, true, false, true, 6, 2, 4),
    SHIELD("Shield", ItemType.ARMOR, false, false, false, 3, 2, 3);

    private final String displayName;
    private final ItemType legacyItemType;
    private final boolean weapon;
    private final boolean oneHanded;
    private final boolean twoHanded;
    private final int maxSockets;
    private final int defaultGridWidth;
    private final int defaultGridHeight;

    public boolean isShield() {
        return this == SHIELD;
    }

    public boolean isMeleeWeapon() {
        return switch (this) {
            case ONE_HAND_SWORD, TWO_HAND_SWORD, ONE_HAND_AXE, TWO_HAND_AXE,
                 ONE_HAND_MACE, TWO_HAND_MACE, DAGGER, STAFF -> true;
            default -> false;
        };
    }

    public boolean isRangedWeapon() {
        return this == BOW || this == WAND;
    }

    public Set<EquipmentSlot> getCompatibleSlots() {
        return switch (this) {
            case HELMET -> EnumSet.of(EquipmentSlot.HELMET);
            case BODY_ARMOUR -> EnumSet.of(EquipmentSlot.BODY_ARMOUR);
            case GLOVES -> EnumSet.of(EquipmentSlot.GLOVES);
            case BOOTS -> EnumSet.of(EquipmentSlot.BOOTS);
            case RING -> EnumSet.of(EquipmentSlot.RING_LEFT, EquipmentSlot.RING_RIGHT);
            case AMULET -> EnumSet.of(EquipmentSlot.AMULET);
            case BELT -> EnumSet.of(EquipmentSlot.BELT);
            case SHIELD -> EnumSet.of(EquipmentSlot.OFF_HAND);
            case ONE_HAND_SWORD, ONE_HAND_AXE, ONE_HAND_MACE, DAGGER, WAND ->
                    EnumSet.of(EquipmentSlot.MAIN_HAND, EquipmentSlot.OFF_HAND);
            case TWO_HAND_SWORD, TWO_HAND_AXE, TWO_HAND_MACE, STAFF, BOW ->
                    EnumSet.of(EquipmentSlot.MAIN_HAND);
        };
    }
}
