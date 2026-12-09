package com.jpoe.domain;

import com.jpoe.service.PassiveTreeService;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Playable character classes (Marauder initially available; extensible for future Act classes).
 */
@Getter
@RequiredArgsConstructor
public enum CharacterClass {
    MARAUDER("Marauder", PassiveTreeService.START_NODE_ID, 32, 14, 14, "Brutal Karui warrior specializing in Strength, Life, Armour, and devastating Melee strikes.");

    private final String displayName;
    private final String startPassiveNodeId;
    private final int baseStr;
    private final int baseDex;
    private final int baseInt;
    private final String description;
}
