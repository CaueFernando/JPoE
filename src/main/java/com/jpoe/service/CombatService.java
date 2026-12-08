package com.jpoe.service;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.DamageResult;
import com.jpoe.domain.SkillSheetStats;
import com.jpoe.domain.SkillSupportSummary;
import com.jpoe.domain.SkillType;
import com.jpoe.game.entity.Player;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class CombatService {

    private final GameBalanceProperties balance;

    public float getSkillDamageMultiplier(SkillType skill) {
        if (skill == null) return 1.0f;
        return switch (skill) {
            case BASIC_ATTACK -> 0.85f;
            case HEAVY_STRIKE -> balance.getSkills().getHeavyStrike().getDamageMultiplier();
            case CLEAVE -> balance.getSkills().getCleave().getDamageMultiplier();
            case LEAP_SLAM -> balance.getSkills().getLeapSlam().getDamageMultiplier();
            case GROUND_SLAM -> 1.55f;
            case DASH, MOVE_ONLY -> 0f;
            case FIREBOLT, FROSTBOLT, SPARKS, CHAIN_LIGHTNING -> 1.0f;
        };
    }

    /**
     * Computes exact Character Sheet Offence stats for any Skill — both Melee Physical attacks
     * AND Elemental Spells (Firebolt, Frostbolt, Sparks, Chain Lightning) with linked Support Gems!
     */
    public SkillSheetStats computeSkillStats(Player player, SkillType skill) {
        SkillSupportSummary sup = player.getSupportSummary(skill);
        float levelScale = 1f + (player.getLevel() - 1) * 0.16f;

        float physMin = 0f, physMax = 0f;
        float fireMin = 0f, fireMax = 0f;
        float coldMin = 0f, coldMax = 0f;
        float lightMin = 0f, lightMax = 0f;

        if (skill == SkillType.DASH || skill == SkillType.MOVE_ONLY) {
            // Pure mobility skill
        } else if (skill.isSpell()) {
            // Spell scaling: base spell damage + level + Intelligence spell power + flat weapon elemental!
            float spellPower = levelScale * (1f + Math.max(0, player.getIntelligence() - 14) * 0.012f);
            switch (skill) {
                case FIREBOLT -> {
                    float fireSupportBoost = 1f + sup.extraFireRatio();
                    fireMin = (18f + player.getBonusFireMin()) * spellPower * fireSupportBoost;
                    fireMax = (30f + player.getBonusFireMax()) * spellPower * fireSupportBoost;
                }
                case FROSTBOLT -> {
                    coldMin = (15f + player.getBonusColdMin()) * spellPower;
                    coldMax = (25f + player.getBonusColdMax()) * spellPower;
                    if (sup.extraFireRatio() > 0f) {
                        fireMin = coldMin * sup.extraFireRatio() * 0.65f;
                        fireMax = coldMax * sup.extraFireRatio() * 0.65f;
                    }
                }
                case SPARKS -> {
                    lightMin = (7f + player.getBonusLightningMin()) * spellPower;
                    lightMax = (26f + player.getBonusLightningMax()) * spellPower;
                    if (sup.extraFireRatio() > 0f) {
                        fireMin = lightMin * sup.extraFireRatio() * 0.55f;
                        fireMax = lightMax * sup.extraFireRatio() * 0.55f;
                    }
                }
                case CHAIN_LIGHTNING -> {
                    lightMin = (13f + player.getBonusLightningMin()) * spellPower;
                    lightMax = (38f + player.getBonusLightningMax()) * spellPower;
                    if (sup.extraFireRatio() > 0f) {
                        fireMin = lightMin * sup.extraFireRatio() * 0.55f;
                        fireMax = lightMax * sup.extraFireRatio() * 0.55f;
                    }
                }
                default -> {}
            }
        } else {
            // Melee Attack scaling: Weapon + Skill Mult + Level + Increased Phys + More Phys + Extra Fire!
            float skillMult = getSkillDamageMultiplier(skill);
            float incPhys = 1f + player.getIncreasedPhysicalDamage();
            float morePhys = (1f + player.getPassives().morePhysicalMultiplier()) * sup.morePhysicalMultiplier();

            physMin = player.getWeaponMinDamage() * skillMult * levelScale * incPhys * morePhys;
            physMax = player.getWeaponMaxDamage() * skillMult * levelScale * incPhys * morePhys;

            float elemScale = skillMult * levelScale;
            fireMin = player.getBonusFireMin() * elemScale + physMin * sup.extraFireRatio();
            fireMax = player.getBonusFireMax() * elemScale + physMax * sup.extraFireRatio();
            coldMin = player.getBonusColdMin() * elemScale;
            coldMax = player.getBonusColdMax() * elemScale;
            lightMin = player.getBonusLightningMin() * elemScale;
            lightMax = player.getBonusLightningMax() * elemScale;
        }

        float totalMin = physMin + fireMin + coldMin + lightMin;
        float totalMax = physMax + fireMax + coldMax + lightMax;

        float cd = Math.max(0.12f, player.getSkillMaxCooldown(skill));
        float aps = 1f / cd;
        float critChance = player.getSkillCritChance(skill);
        float critMulti = player.getSkillCritMultiplier(skill);
        float avgHit = 0.5f * (totalMin + totalMax) * (1f + critChance * (critMulti - 1f));
        float dps = avgHit * aps;

        return new SkillSheetStats(
                skill,
                sup.available(),
                dps,
                totalMin, totalMax,
                physMin, physMax,
                fireMin, fireMax,
                coldMin, coldMax,
                lightMin, lightMax,
                aps,
                critChance,
                critMulti,
                sup.aoeRadiusMultiplier() * 100f,
                player.getSkillLifeLeechPercent(skill) * 100f,
                player.getSkillManaCost(skill),
                sup.supports()
        );
    }

    public DamageResult calculatePlayerDamage(Player player, SkillType skill) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        SkillSheetStats sheet = computeSkillStats(player, skill);

        float phys = rollRange(rng, sheet.physMin(), sheet.physMax());
        float elem = rollRange(rng, sheet.fireMin(), sheet.fireMax())
                + rollRange(rng, sheet.coldMin(), sheet.coldMax())
                + rollRange(rng, sheet.lightningMin(), sheet.lightningMax());

        boolean crit = !player.getPassives().resoluteTechnique()
                && rng.nextDouble() < sheet.critChance();
        if (crit) {
            phys *= sheet.critMultiplier();
            elem *= sheet.critMultiplier();
        }

        float total = Math.max(1f, Math.round(phys + elem));
        return new DamageResult(total, Math.round(phys), Math.round(elem), crit);
    }

    private float rollRange(ThreadLocalRandom rng, float min, float max) {
        if (max <= 0f) return 0f;
        return (max > min) ? (float) rng.nextDouble(min, max) : min;
    }

    public float calculateEnemyDamageToPlayer(float minDmg, float maxDmg, float multiplier, Player player) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();
        float raw = ((maxDmg > minDmg) ? (float) rng.nextDouble(minDmg, maxDmg) : minDmg) * multiplier;
        float armor = Math.max(0f, player.getTotalArmor());
        // Path of Exile style armour formula: DR = Armour / (Armour + 5 * RawDamage)
        float reduction = armor / (armor + 5f * Math.max(1f, raw));
        reduction = Math.min(0.75f, reduction);
        return Math.max(1f, Math.round(raw * (1f - reduction)));
    }
}
