package com.jpoe.game.entity;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.MonsterRarity;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class Enemy {

    private final EnemyType type;
    private MonsterRarity rarity = MonsterRarity.NORMAL;
    private String displayNameOverride;
    private final List<String> monsterModNames = new ArrayList<>();
    private float x;
    private float y;
    private final float homeX;
    private final float homeY;
    private final float radius;

    private float life;
    private float maxLife;
    private boolean alive = true;
    private boolean aggroed = false;
    private boolean facingRight = false;

    // Combat stats
    private float minDamage;
    private float maxDamage;
    private float moveSpeed;
    private final float aggroRange;
    private final float attackRange;
    private final float attackCooldown;
    private int xpReward;

    // Special script flags
    private boolean guaranteedCleaveGem;

    // Timers & Animation
    private float attackTimer;
    private float hitFlashTimer;
    private float walkCycle;
    private float attackAnimTimer;
    private float stunTimer;
    private float chillTimer;
    private float bleedTimer;
    private float bleedDps;
    private float poisonTimer;
    private float poisonDps;
    private int poisonStacks;
    private float dotTickAccum;
    private float knockVx;
    private float knockVy;

    // Hillock Boss state
    private int bossPhase = 1;
    private float phaseTransitionTimer;
    private float slamCooldownTimer = 2.8f;
    private boolean windingUpSlam;
    private float slamWindupTimer;
    private float slamWindupTotal;
    private float slamTargetX;
    private float slamTargetY;
    private float slamRadius;

    public Enemy(EnemyType type, float x, float y, GameBalanceProperties balance) {
        this.type = type;
        this.x = x;
        this.y = y;
        this.homeX = x;
        this.homeY = y;

        switch (type) {
            case HUNGRY_CORPSE -> {
                var c = balance.getEnemies().getHungryCorpse();
                this.radius = 23f;
                this.maxLife = c.getMaxLife();
                this.minDamage = c.getMinDamage();
                this.maxDamage = c.getMaxDamage();
                this.moveSpeed = c.getMoveSpeed();
                this.aggroRange = c.getAggroRange();
                this.attackRange = c.getAttackRange();
                this.attackCooldown = c.getAttackCooldown();
                this.xpReward = c.getXpReward();
            }
            case SAND_SPITTER -> {
                var c = balance.getEnemies().getSandSpitter();
                this.radius = 22f;
                this.maxLife = c.getMaxLife();
                this.minDamage = c.getMinDamage();
                this.maxDamage = c.getMaxDamage();
                this.moveSpeed = c.getMoveSpeed();
                this.aggroRange = c.getAggroRange();
                this.attackRange = c.getAttackRange();
                this.attackCooldown = c.getAttackCooldown();
                this.xpReward = c.getXpReward();
            }
            case HILLOCK -> {
                var c = balance.getEnemies().getHillock();
                this.radius = 40f;
                this.maxLife = c.getMaxLife();
                this.minDamage = c.getMinDamage();
                this.maxDamage = c.getMaxDamage();
                this.moveSpeed = c.getMoveSpeed();
                this.aggroRange = c.getAggroRange();
                this.attackRange = c.getAttackRange();
                this.attackCooldown = c.getAttackCooldown();
                this.xpReward = c.getXpReward();
                this.slamRadius = c.getSlamRadius();
                this.slamWindupTotal = c.getSlamWindup();
            }
            default -> throw new IllegalStateException("Unhandled enemy type: " + type);
        }
        this.life = this.maxLife;
    }

    public boolean isBoss() {
        return type.isBoss();
    }

    public float getLifeRatio() {
        return Math.max(0f, life / maxLife);
    }

    public void applyDamage(float amount, float kbX, float kbY) {
        if (!alive) return;
        life = Math.max(0f, life - amount);
        hitFlashTimer = 0.14f;
        aggroed = true;
        float kbScale = isBoss() ? 0.22f : 1f;
        knockVx += kbX * kbScale;
        knockVy += kbY * kbScale;
        if (life <= 0f) {
            alive = false;
            windingUpSlam = false;
        }
    }
}
