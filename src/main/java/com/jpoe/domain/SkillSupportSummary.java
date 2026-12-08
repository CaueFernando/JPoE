package com.jpoe.domain;

import java.util.Collections;
import java.util.List;

/**
 * Aggregated bonuses from all Support Gems currently linked to an Active Skill Gem on equipped gear.
 */
public record SkillSupportSummary(
        boolean available,
        List<SupportGemType> supports,
        float morePhysicalMultiplier,
        float extraFireRatio,
        float increasedAttackSpeed,
        float critChanceBonus,
        float critMultiplierBonus,
        float aoeRadiusMultiplier,
        float extraLifeLeech,
        float manaCostMultiplier
) {
    public static final SkillSupportSummary UNAVAILABLE = new SkillSupportSummary(
            false, Collections.emptyList(), 1f, 0f, 0f, 0f, 0f, 1f, 0f, 1f
    );

    public static final SkillSupportSummary INNATE = new SkillSupportSummary(
            true, Collections.emptyList(), 1f, 0f, 0f, 0f, 0f, 1f, 0f, 1f
    );

    public static SkillSupportSummary fromLinkedSupports(List<SupportGemType> linked) {
        float morePhys = 1f;
        float extraFire = 0f;
        float incAps = 0f;
        float critChance = 0f;
        float critMulti = 0f;
        float aoe = 1f;
        float leech = 0f;
        float manaMult = 1f;
        for (SupportGemType s : linked) {
            morePhys *= (1f + s.getMorePhysicalBonus());
            extraFire += s.getExtraFireRatio();
            incAps += s.getIncreasedAttackSpeed();
            critChance += s.getCritChanceBonus();
            critMulti += s.getCritMultiplierBonus();
            aoe += s.getAoeRadiusBonus();
            leech += s.getLifeLeechBonus();
            manaMult *= s.getManaCostMultiplier();
        }
        return new SkillSupportSummary(
                true, List.copyOf(linked), morePhys, extraFire, incAps,
                critChance, critMulti, aoe, leech, manaMult
        );
    }
}
