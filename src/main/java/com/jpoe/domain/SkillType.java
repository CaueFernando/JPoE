package com.jpoe.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum SkillType {
    HEAVY_STRIKE("Heavy Strike", "LMB", GemColor.RED, true, false, false,
            "Brutal overhead strike against a single target with heavy knockback."),
    CLEAVE("Cleave", "RMB", GemColor.RED, true, false, false,
            "Swings your weapon in a wide twin arc, cleaving all foes before you."),
    LEAP_SLAM("Leap Slam", "Q", GemColor.RED, true, false, true,
            "Leaps through the air and slams down, crushing & stunning nearby foes."),
    GROUND_SLAM("Ground Slam", "W", GemColor.RED, true, false, false,
            "Shatters the earth in a forward cone, staggering & crushing all foes ahead."),
    DASH("Dash", "SPACE", GemColor.GREEN, true, false, true,
            "Surges swiftly toward your cursor in a streak of embers, dodging incoming slams."),
    FIREBOLT("Firebolt", "E", GemColor.BLUE, true, true, false,
            "Hurls a molten orb of fire that explodes on impact, scorching nearby enemies."),
    FROSTBOLT("Frostbolt", "E", GemColor.BLUE, true, true, false,
            "Launches a piercing shard of jagged ice that deals Cold damage & Chills foes."),
    SPARKS("Sparks", "R", GemColor.BLUE, true, true, false,
            "Unleashes a volatile fan of crackling lightning bolts that zip & ricochet."),
    CHAIN_LIGHTNING("Chain Lightning", "R", GemColor.BLUE, true, true, false,
            "Strikes a target with an instant arc of lightning that chains across nearby foes."),
    BASIC_ATTACK("Basic Attack", "LMB", GemColor.RED, false, false, false,
            "Standard weapon strike (always available without a skill gem)."),
    MOVE_ONLY("Move Only", "LMB", GemColor.GREEN, false, false, true,
            "Walk cleanly without accidentally attacking nearby foes.");

    private final String displayName;
    private final String hotkey;
    private final GemColor gemColor;
    private final boolean requiresGem;
    private final boolean spell;
    private final boolean mobility;
    private final String description;

    public boolean isCombatSkill() {
        return this != MOVE_ONLY;
    }

    public boolean isMeleeSkill() {
        return this == HEAVY_STRIKE || this == CLEAVE || this == LEAP_SLAM || this == GROUND_SLAM || this == BASIC_ATTACK;
    }
}
