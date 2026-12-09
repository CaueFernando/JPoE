package com.jpoe.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Data
@Component
@ConfigurationProperties(prefix = "jpoe")
public class GameBalanceProperties {

    private WindowConfig window = new WindowConfig();
    private PlayerConfig player = new PlayerConfig();
    private SkillsConfig skills = new SkillsConfig();
    private FlasksConfig flasks = new FlasksConfig();
    private EnemiesConfig enemies = new EnemiesConfig();
    private NetworkConfig network = new NetworkConfig();
    private SavesConfig saves = new SavesConfig();

    @Data
    public static class NetworkConfig {
        private int maxPlayers = 4;
        private int defaultPort = 27420;
        private int discoveryPort = 27421;
    }

    @Data
    public static class SavesConfig {
        private String directory = "./saves";
    }

    @Data
    public static class WindowConfig {
        private String title = "JPoE — The Twilight Strand";
        private int width = 1440;
        private int height = 860;
        private boolean vsync = true;
        private int fpsCap = 120;
    }

    @Data
    public static class PlayerConfig {
        private float baseMaxLife = 110f;
        private float baseMaxMana = 55f;
        private float lifeRegenPerSec = 1.8f;
        private float manaRegenPerSec = 3.6f;
        private float moveSpeed = 245f;
        private float attackRange = 74f;
        private float baseAttackCooldown = 0.62f;
        private float baseCritChance = 0.12f;
        private float critMultiplier = 1.75f;
        private float baseArmor = 14f;
        private float lifePerLevel = 16f;
        private float manaPerLevel = 8f;
    }

    @Data
    public static class SkillsConfig {
        private SkillConfig heavyStrike = new SkillConfig();
        private SkillConfig cleave = new SkillConfig();
        private LeapSlamConfig leapSlam = new LeapSlamConfig();
    }

    @Data
    public static class SkillConfig {
        private float manaCost;
        private float cooldown;
        private float damageMultiplier;
        private float range;
        private float arcDegrees;
        private float knockback;
    }

    @Data
    public static class LeapSlamConfig {
        private float manaCost = 12f;
        private float cooldown = 2.35f;
        private float damageMultiplier = 1.95f;
        private float maxRange = 340f;
        private float impactRadius = 115f;
        private float flightDuration = 0.36f;
        private float knockback = 210f;
    }

    @Data
    public static class FlasksConfig {
        private float lifeHealTotal = 52f;
        private float lifeDurationSec = 2.2f;
        private int lifeMaxCharges = 30;
        private int lifeChargesPerUse = 10;
        private float manaRestoreTotal = 32f;
        private float manaDurationSec = 2.0f;
        private int manaMaxCharges = 30;
        private int manaChargesPerUse = 10;
        private int chargesOnNormalKill = 4;
        private int chargesOnBossHit = 2;
    }

    @Data
    public static class EnemiesConfig {
        private EnemyConfig hungryCorpse = new EnemyConfig();
        private EnemyConfig sandSpitter = new EnemyConfig();
        private HillockConfig hillock = new HillockConfig();
    }

    @Data
    public static class EnemyConfig {
        private float maxLife = 50f;
        private float minDamage = 7f;
        private float maxDamage = 12f;
        private float moveSpeed = 100f;
        private float aggroRange = 340f;
        private float attackRange = 54f;
        private float attackCooldown = 1.25f;
        private float projectileSpeed = 300f;
        private int xpReward = 24;
    }

    @Data
    public static class HillockConfig {
        private float maxLife = 440f;
        private float minDamage = 15f;
        private float maxDamage = 24f;
        private float moveSpeed = 108f;
        private float phase2MoveSpeed = 148f;
        private float aggroRange = 440f;
        private float attackRange = 84f;
        private float attackCooldown = 1.35f;
        private float slamCooldown = 4.4f;
        private float slamWindup = 0.92f;
        private float slamRadius = 138f;
        private float slamDamageMultiplier = 1.95f;
        private float phase2Threshold = 0.50f;
        private float phase2HealFraction = 0.16f;
        private int xpReward = 180;
    }
}
