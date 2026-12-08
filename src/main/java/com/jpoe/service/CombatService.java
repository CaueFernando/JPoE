package com.jpoe.service;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.DamageResult;
import com.jpoe.domain.SkillType;
import com.jpoe.game.entity.Player;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.concurrent.ThreadLocalRandom;

@Service
@RequiredArgsConstructor
public class CombatService {

    private final GameBalanceProperties balance;

    public DamageResult calculatePlayerDamage(Player player, SkillType skill) {
        ThreadLocalRandom rng = ThreadLocalRandom.current();

        float min = player.getWeaponMinDamage();
        float max = player.getWeaponMaxDamage();
        float baseRoll = (max > min) ? (float) rng.nextDouble(min, max) : min;

        float skillMultiplier = switch (skill) {
            case HEAVY_STRIKE -> balance.getSkills().getHeavyStrike().getDamageMultiplier();
            case CLEAVE -> balance.getSkills().getCleave().getDamageMultiplier();
            case LEAP_SLAM -> balance.getSkills().getLeapSlam().getDamageMultiplier();
        };

        float levelScaling = 1f + (player.getLevel() - 1) * 0.14f;
        float increasedPhysical = 1f + player.getIncreasedPhysicalDamage();
        float morePhysical = 1f + player.getPassives().morePhysicalMultiplier();
        float total = baseRoll * skillMultiplier * levelScaling * increasedPhysical * morePhysical;

        boolean crit = !player.getPassives().resoluteTechnique()
                && rng.nextDouble() < player.getTotalCritChance();
        if (crit) {
            total *= player.getTotalCritMultiplier();
        }

        return new DamageResult(Math.max(1f, Math.round(total)), crit);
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
