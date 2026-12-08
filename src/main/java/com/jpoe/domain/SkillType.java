package com.jpoe.domain;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum SkillType {
    HEAVY_STRIKE("Heavy Strike", "LMB", "Brutal overhead strike against a single target."),
    CLEAVE("Cleave", "RMB", "Swings your weapon in a crimson arc, cleaving all foes before you."),
    LEAP_SLAM("Leap Slam", "Q", "Leaps into the air and slams down, crushing nearby enemies.");

    private final String displayName;
    private final String hotkey;
    private final String description;
}
