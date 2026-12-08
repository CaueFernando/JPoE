package com.jpoe.game.entity;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.InventoryGrid;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemType;
import com.jpoe.domain.PassiveTotals;
import com.jpoe.domain.SkillType;
import com.jpoe.service.PassiveTreeService;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Getter
@Setter
public class Player {

    private float x;
    private float y;
    private float moveTargetX;
    private float moveTargetY;
    private boolean hasMoveTarget;

    private float facingX = 1f;
    private float facingY = 0f;
    private boolean facingRight = true;
    private float radius = 24f;

    // Progression
    private int level = 1;
    private int xp = 0;
    private int xpToNextLevel = 80;

    // Resources
    private float life;
    private float mana;
    private boolean alive = true;

    // Flasks
    private int lifeFlaskCharges;
    private int manaFlaskCharges;
    private float lifeFlaskRemaining;
    private float lifeFlaskRate;
    private float manaFlaskRemaining;
    private float manaFlaskRate;

    // Skills & cooldowns
    private final Set<SkillType> unlockedSkills = EnumSet.of(SkillType.HEAVY_STRIKE);
    private float heavyStrikeCooldown;
    private float cleaveCooldown;
    private float leapSlamCooldown;

    // Leap Slam flight state
    private boolean leaping;
    private float leapStartX;
    private float leapStartY;
    private float leapTargetX;
    private float leapTargetY;
    private float leapElapsed;
    private float leapDuration;
    private float leapHeight;

    // Animation & feel
    private float walkCycle;
    private float attackAnimTimer;
    private float attackAnimDuration = 0.24f;
    private SkillType lastSkillUsed = SkillType.HEAVY_STRIKE;
    private float hitFlashTimer;
    private float knockVx;
    private float knockVy;

    // Gear & Diablo/PoE Matrix Inventory
    private Item equippedWeapon;
    private Item equippedArmor;
    private Item equippedRing;
    private final List<Item> socketedGems = new ArrayList<>();
    private final InventoryGrid inventoryGrid = new InventoryGrid();

    // Passive Skill Tree
    private final Set<String> allocatedPassives = new LinkedHashSet<>();
    private int unspentPassivePoints = 1; // Start with 1 point so player can open [P] right away!
    private PassiveTotals passives = PassiveTotals.EMPTY;

    private final GameBalanceProperties balance;

    public Player(GameBalanceProperties balance, Item starterWeapon, float startX, float startY) {
        this.balance = balance;
        this.equippedWeapon = starterWeapon;
        this.allocatedPassives.add(PassiveTreeService.START_NODE_ID);
        this.x = startX;
        this.y = startY;
        this.moveTargetX = startX;
        this.moveTargetY = startY;
        this.life = getMaxLife();
        this.mana = getMaxMana();
        this.lifeFlaskCharges = balance.getFlasks().getLifeMaxCharges();
        this.manaFlaskCharges = balance.getFlasks().getManaMaxCharges();
    }

    public boolean hasPassive(String nodeId) {
        return allocatedPassives.contains(nodeId);
    }

    public boolean allocatePassive(String nodeId, PassiveTreeService treeService) {
        if (!treeService.canAllocate(nodeId, allocatedPassives, unspentPassivePoints)) {
            return false;
        }
        float prevMaxLife = getMaxLife();
        allocatedPassives.add(nodeId);
        unspentPassivePoints--;
        passives = treeService.computeTotals(allocatedPassives);
        float lifeGain = Math.max(0f, getMaxLife() - prevMaxLife);
        life = Math.min(getMaxLife(), life + lifeGain);
        if (passives.bloodMagic()) {
            mana = 0f;
        } else {
            mana = Math.min(getMaxMana(), mana);
        }
        return true;
    }

    public boolean respecAllPassives(PassiveTreeService treeService) {
        int spent = Math.max(0, allocatedPassives.size() - 1);
        if (spent == 0) return false;
        allocatedPassives.clear();
        allocatedPassives.add(PassiveTreeService.START_NODE_ID);
        unspentPassivePoints += spent;
        passives = treeService.computeTotals(allocatedPassives);
        clampResources();
        if (!passives.bloodMagic() && mana <= 0f) {
            mana = getMaxMana();
        }
        return true;
    }

    public void grantBonusPassivePoint() {
        unspentPassivePoints++;
    }

    public void applyLifeLeech(float damageDealt) {
        if (!alive || damageDealt <= 0f) return;
        float leechPct = getLifeLeechPercent();
        if (leechPct > 0f) {
            life = Math.min(getMaxLife(), life + damageDealt * leechPct);
        }
    }

    public float getMaxLife() {
        float base = balance.getPlayer().getBaseMaxLife() + (level - 1) * balance.getPlayer().getLifePerLevel();
        float bonus = passives.bonusLife();
        if (equippedArmor != null) bonus += equippedArmor.getBonusLife();
        if (equippedRing != null) bonus += equippedRing.getBonusLife();
        return Math.round((base + bonus) * (1f + passives.lifePercent()));
    }

    public float getMaxMana() {
        if (passives.bloodMagic()) {
            return 0f;
        }
        float base = balance.getPlayer().getBaseMaxMana() + (level - 1) * balance.getPlayer().getManaPerLevel();
        float bonus = passives.bonusMana();
        if (equippedArmor != null) bonus += equippedArmor.getBonusMana();
        if (equippedRing != null) bonus += equippedRing.getBonusMana();
        return base + bonus;
    }

    public float getTotalArmor() {
        float armor = balance.getPlayer().getBaseArmor() + passives.bonusArmor();
        if (equippedArmor != null) armor += equippedArmor.getBonusArmor();
        return armor;
    }

    public float getWeaponMinDamage() {
        return equippedWeapon != null ? equippedWeapon.getMinDamage() : 6f;
    }

    public float getWeaponMaxDamage() {
        return equippedWeapon != null ? equippedWeapon.getMaxDamage() : 10f;
    }

    public float getIncreasedPhysicalDamage() {
        float pct = passives.physicalDamagePercent();
        if (equippedWeapon != null) pct += equippedWeapon.getPhysicalDamagePercent();
        if (equippedRing != null) pct += equippedRing.getPhysicalDamagePercent();
        return pct;
    }

    public float getTotalAttackSpeedMultiplier() {
        float bonus = passives.attackSpeedPercent();
        if (equippedWeapon != null) bonus += equippedWeapon.getAttackSpeedBonus();
        return 1f + bonus;
    }

    public float getTotalMoveSpeed() {
        return balance.getPlayer().getMoveSpeed() * (1f + passives.moveSpeedPercent());
    }

    public float getTotalCritChance() {
        if (passives.resoluteTechnique()) {
            return 0f;
        }
        float crit = balance.getPlayer().getBaseCritChance() + passives.critChanceBonus();
        if (equippedWeapon != null) crit += equippedWeapon.getCritChanceBonus();
        if (equippedRing != null) crit += equippedRing.getCritChanceBonus();
        return Math.min(0.85f, crit);
    }

    public float getTotalCritMultiplier() {
        return balance.getPlayer().getCritMultiplier() + passives.critMultiplierBonus();
    }

    public float getLifeLeechPercent() {
        return passives.lifeLeechPercent();
    }

    public boolean isSkillUnlocked(SkillType skill) {
        return unlockedSkills.contains(skill);
    }

    public boolean canAffordSkillCost(float cost) {
        if (cost <= 0f) return true;
        return passives.bloodMagic() ? (life > cost + 1f) : (mana >= cost);
    }

    public boolean canUseSkill(SkillType skill) {
        if (!alive || leaping || !isSkillUnlocked(skill)) {
            return false;
        }
        return switch (skill) {
            case HEAVY_STRIKE -> heavyStrikeCooldown <= 0f;
            case CLEAVE -> cleaveCooldown <= 0f && canAffordSkillCost(balance.getSkills().getCleave().getManaCost());
            case LEAP_SLAM -> leapSlamCooldown <= 0f && canAffordSkillCost(balance.getSkills().getLeapSlam().getManaCost());
        };
    }

    public float getSkillCooldown(SkillType skill) {
        return switch (skill) {
            case HEAVY_STRIKE -> heavyStrikeCooldown;
            case CLEAVE -> cleaveCooldown;
            case LEAP_SLAM -> leapSlamCooldown;
        };
    }

    public float getSkillMaxCooldown(SkillType skill) {
        float ias = getTotalAttackSpeedMultiplier();
        return switch (skill) {
            case HEAVY_STRIKE -> balance.getSkills().getHeavyStrike().getCooldown() / ias;
            case CLEAVE -> balance.getSkills().getCleave().getCooldown() / ias;
            case LEAP_SLAM -> balance.getSkills().getLeapSlam().getCooldown();
        };
    }

    public void startCooldown(SkillType skill) {
        float cd = getSkillMaxCooldown(skill);
        switch (skill) {
            case HEAVY_STRIKE -> heavyStrikeCooldown = cd;
            case CLEAVE -> {
                cleaveCooldown = cd;
                spendSkillResource(balance.getSkills().getCleave().getManaCost());
            }
            case LEAP_SLAM -> {
                leapSlamCooldown = cd;
                spendSkillResource(balance.getSkills().getLeapSlam().getManaCost());
            }
        }
        lastSkillUsed = skill;
        attackAnimTimer = attackAnimDuration;
    }

    private void spendSkillResource(float cost) {
        if (passives.bloodMagic()) {
            life = Math.max(1f, life - cost);
        } else {
            mana = Math.max(0f, mana - cost);
        }
    }

    public boolean useLifeFlask() {
        var f = balance.getFlasks();
        if (!alive || lifeFlaskCharges < f.getLifeChargesPerUse() || life >= getMaxLife() - 0.5f) {
            return false;
        }
        lifeFlaskCharges -= f.getLifeChargesPerUse();
        lifeFlaskRemaining = f.getLifeHealTotal();
        lifeFlaskRate = f.getLifeHealTotal() / f.getLifeDurationSec();
        return true;
    }

    public boolean useManaFlask() {
        var f = balance.getFlasks();
        if (!alive || passives.bloodMagic() || manaFlaskCharges < f.getManaChargesPerUse() || mana >= getMaxMana() - 0.5f) {
            return false;
        }
        manaFlaskCharges -= f.getManaChargesPerUse();
        manaFlaskRemaining = f.getManaRestoreTotal();
        manaFlaskRate = f.getManaRestoreTotal() / f.getManaDurationSec();
        return true;
    }

    public void addFlaskCharges(int amount) {
        var f = balance.getFlasks();
        lifeFlaskCharges = Math.min(f.getLifeMaxCharges(), lifeFlaskCharges + amount);
        manaFlaskCharges = Math.min(f.getManaMaxCharges(), manaFlaskCharges + amount);
    }

    public boolean gainXp(int amount) {
        xp += amount;
        boolean leveledUp = false;
        while (xp >= xpToNextLevel) {
            xp -= xpToNextLevel;
            level++;
            unspentPassivePoints++;
            xpToNextLevel = Math.round(xpToNextLevel * 1.55f);
            life = getMaxLife();
            mana = getMaxMana();
            leveledUp = true;
        }
        return leveledUp;
    }

    public void takeDamage(float amount) {
        if (!alive) return;
        life = Math.max(0f, life - amount);
        hitFlashTimer = 0.16f;
        if (life <= 0f) {
            alive = false;
            hasMoveTarget = false;
        }
    }

    /**
     * Picks up an item: skill gems auto-socket and unlock their skill immediately;
     * gear automatically equips if the slot is empty or strictly stronger on weapon pickup,
     * otherwise auto-places into the 10x5 Diablo/PoE matrix inventory grid!
     */
    public String pickupItem(Item item) {
        if (item.getType() == ItemType.SKILL_GEM && item.getGrantedSkill() != null) {
            SkillType skill = item.getGrantedSkill();
            if (!unlockedSkills.contains(skill)) {
                unlockedSkills.add(skill);
                socketedGems.add(item);
                return "SOCKETED GEM: " + skill.getDisplayName() + " [" + skill.getHotkey() + "]";
            }
            if (inventoryGrid.autoAdd(item)) {
                return "Picked up " + item.getName();
            }
            return "Inventory Full!";
        }

        if (item.getType() == ItemType.WEAPON && shouldAutoEquipWeapon(item)) {
            if (equippedWeapon != null) {
                inventoryGrid.autoAdd(equippedWeapon);
            }
            equippedWeapon = item;
            return "Equipped " + item.getName();
        }
        if (item.getType() == ItemType.ARMOR && equippedArmor == null) {
            equippedArmor = item;
            clampResources();
            return "Equipped " + item.getName();
        }
        if (item.getType() == ItemType.RING && equippedRing == null) {
            equippedRing = item;
            clampResources();
            return "Equipped " + item.getName();
        }

        if (inventoryGrid.autoAdd(item)) {
            return "Looted " + item.getName();
        }
        return "Inventory Full!";
    }

    private boolean shouldAutoEquipWeapon(Item candidate) {
        if (equippedWeapon == null) return true;
        float currentAvg = (equippedWeapon.getMinDamage() + equippedWeapon.getMaxDamage()) * 0.5f * (1f + equippedWeapon.getPhysicalDamagePercent());
        float newAvg = (candidate.getMinDamage() + candidate.getMaxDamage()) * 0.5f * (1f + candidate.getPhysicalDamagePercent());
        return newAvg > currentAvg;
    }

    public boolean quickEquipFromGrid(Item item) {
        if (!item.isEquippable()) return false;
        if (!inventoryGrid.remove(item)) return false;
        switch (item.getType()) {
            case WEAPON -> {
                if (equippedWeapon != null) inventoryGrid.autoAdd(equippedWeapon);
                equippedWeapon = item;
                return true;
            }
            case ARMOR -> {
                if (equippedArmor != null) inventoryGrid.autoAdd(equippedArmor);
                equippedArmor = item;
                clampResources();
                return true;
            }
            case RING -> {
                if (equippedRing != null) inventoryGrid.autoAdd(equippedRing);
                equippedRing = item;
                clampResources();
                return true;
            }
            default -> {
                inventoryGrid.autoAdd(item);
                return false;
            }
        }
    }

    public void replaceEquippedItem(Item oldItem, Item replacement) {
        if (equippedWeapon == oldItem) equippedWeapon = replacement;
        else if (equippedArmor == oldItem) equippedArmor = replacement;
        else if (equippedRing == oldItem) equippedRing = replacement;
        clampResources();
    }

    public void refreshClampedResources() {
        clampResources();
    }

    private void clampResources() {
        life = Math.min(life, getMaxLife());
        mana = Math.min(mana, getMaxMana());
    }

    public void updateTimers(float dt) {
        if (heavyStrikeCooldown > 0f) heavyStrikeCooldown = Math.max(0f, heavyStrikeCooldown - dt);
        if (cleaveCooldown > 0f) cleaveCooldown = Math.max(0f, cleaveCooldown - dt);
        if (leapSlamCooldown > 0f) leapSlamCooldown = Math.max(0f, leapSlamCooldown - dt);
        if (attackAnimTimer > 0f) attackAnimTimer = Math.max(0f, attackAnimTimer - dt);
        if (hitFlashTimer > 0f) hitFlashTimer = Math.max(0f, hitFlashTimer - dt);

        if (!alive) return;

        // Passive regeneration (Vaal Pact disables passive life regeneration)
        if (!passives.vaalPact()) {
            float regen = balance.getPlayer().getLifeRegenPerSec() + passives.bonusLifeRegen();
            life = Math.min(getMaxLife(), life + regen * dt);
        }
        if (!passives.bloodMagic()) {
            mana = Math.min(getMaxMana(), mana + balance.getPlayer().getManaRegenPerSec() * dt);
        } else {
            mana = 0f;
        }

        // Active flask recovery over time
        if (lifeFlaskRemaining > 0f) {
            float tick = Math.min(lifeFlaskRemaining, lifeFlaskRate * dt);
            lifeFlaskRemaining -= tick;
            life = Math.min(getMaxLife(), life + tick);
        }
        if (manaFlaskRemaining > 0f) {
            float tick = Math.min(manaFlaskRemaining, manaFlaskRate * dt);
            manaFlaskRemaining -= tick;
            mana = Math.min(getMaxMana(), mana + tick);
        }
    }
}
