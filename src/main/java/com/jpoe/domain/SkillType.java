package com.jpoe.domain;

import lombok.Getter;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

@Getter
public enum SkillType {
    HEAVY_STRIKE("Heavy Strike", "LMB", GemColor.RED, true, false, false,
            "Brutal overhead strike against a single target with heavy knockback.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.PHYSICAL)),
    CLEAVE("Cleave", "RMB", GemColor.RED, true, false, false,
            "Swings your weapon in a wide twin arc, cleaving all foes before you.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.AREA, SkillTag.PHYSICAL)),
    LEAP_SLAM("Leap Slam", "Q", GemColor.RED, true, false, true,
            "Leaps through the air and slams down, crushing & stunning nearby foes.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.AREA, SkillTag.MOVEMENT, SkillTag.PHYSICAL)),
    GROUND_SLAM("Ground Slam", "W", GemColor.RED, true, false, false,
            "Shatters the earth in a forward cone, staggering & crushing all foes ahead.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.AREA, SkillTag.PHYSICAL)),
    DASH("Dash", "SPACE", GemColor.GREEN, true, false, true,
            "Surges swiftly toward your cursor in a streak of embers, dodging incoming slams.",
            EnumSet.of(SkillTag.SPELL, SkillTag.MOVEMENT, SkillTag.DURATION)),
    FIREBOLT("Firebolt", "E", GemColor.BLUE, true, true, false,
            "Hurls a molten orb of fire that explodes on impact, scorching nearby enemies.",
            EnumSet.of(SkillTag.SPELL, SkillTag.PROJECTILE, SkillTag.AREA, SkillTag.FIRE)),
    FROSTBOLT("Frostbolt", "E", GemColor.BLUE, true, true, false,
            "Launches a piercing shard of jagged ice that deals Cold damage & Chills foes.",
            EnumSet.of(SkillTag.SPELL, SkillTag.PROJECTILE, SkillTag.COLD)),
    SPARKS("Sparks", "R", GemColor.BLUE, true, true, false,
            "Unleashes a volatile fan of crackling lightning bolts that zip & ricochet.",
            EnumSet.of(SkillTag.SPELL, SkillTag.PROJECTILE, SkillTag.LIGHTNING, SkillTag.DURATION)),
    CHAIN_LIGHTNING("Chain Lightning", "R", GemColor.BLUE, true, true, false,
            "Strikes a target with an instant arc of lightning that chains across nearby foes.",
            EnumSet.of(SkillTag.SPELL, SkillTag.LIGHTNING)),
    BASIC_ATTACK("Basic Attack", "LMB", GemColor.RED, false, false, false,
            "Standard weapon strike (always available without a skill gem).",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.PHYSICAL)),
    MOVE_ONLY("Move Only", "LMB", GemColor.GREEN, false, false, true,
            "Walk cleanly without accidentally attacking nearby foes.",
            EnumSet.of(SkillTag.MOVEMENT));

    private final String displayName;
    private final String hotkey;
    private final GemColor gemColor;
    private final boolean requiresGem;
    private final boolean spell;
    private final boolean mobility;
    private final String description;
    private final Set<SkillTag> tags;

    SkillType(String displayName, String hotkey, GemColor gemColor, boolean requiresGem,
              boolean spell, boolean mobility, String description, EnumSet<SkillTag> tags) {
        this.displayName = displayName;
        this.hotkey = hotkey;
        this.gemColor = gemColor;
        this.requiresGem = requiresGem;
        this.spell = spell;
        this.mobility = mobility;
        this.description = description;
        this.tags = Collections.unmodifiableSet(tags);
    }

    public boolean hasTag(SkillTag tag) {
        return tags.contains(tag);
    }

    public boolean isCombatSkill() {
        return this != MOVE_ONLY;
    }

    public boolean isMeleeSkill() {
        return tags.contains(SkillTag.MELEE);
    }
}
