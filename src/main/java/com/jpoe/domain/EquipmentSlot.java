package com.jpoe.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * 10 independent equipment paper-doll slots, including dual Ring slots and Main/Off Hand.
 */
@Getter
@RequiredArgsConstructor
public enum EquipmentSlot {
    MAIN_HAND("Main Hand"),
    OFF_HAND("Off Hand"),
    HELMET("Helmet"),
    BODY_ARMOUR("Body Armour"),
    GLOVES("Gloves"),
    BOOTS("Boots"),
    AMULET("Amulet"),
    RING_LEFT("Ring (L)"),
    RING_RIGHT("Ring (R)"),
    BELT("Belt");

    private final String label;
}
