package com.jpoe.game.entity;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.HotbarSlot;
import com.jpoe.domain.InventoryGrid;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemType;
import com.jpoe.domain.PassiveTotals;
import com.jpoe.domain.SkillSupportSummary;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SupportGemType;
import com.jpoe.service.PassiveTreeService;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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

    // Skills, assignable PoE Hotbar (LMB, RMB, Q, W, E, R) & cooldowns
    private final Map<HotbarSlot, SkillType> hotbarBindings = new EnumMap<>(HotbarSlot.class);
    private final Map<SkillType, Float> skillCooldowns = new EnumMap<>(SkillType.class);

    // Leap Slam & Dash movement states
    private boolean leaping;
    private float leapStartX;
    private float leapStartY;
    private float leapTargetX;
    private float leapTargetY;
    private float leapElapsed;
    private float leapDuration;
    private float leapHeight;

    private boolean dashing;
    private float dashStartX;
    private float dashStartY;
    private float dashTargetX;
    private float dashTargetY;
    private float dashElapsed;
    private float dashDuration;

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

        // Starter hotbar: LMB defaults to Heavy Strike if socketed in starter club, otherwise Basic Attack
        hotbarBindings.put(HotbarSlot.LMB, isSkillUnlocked(SkillType.HEAVY_STRIKE) ? SkillType.HEAVY_STRIKE : SkillType.BASIC_ATTACK);
    }

    // ==================== PASSIVES ====================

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

    // ==================== SOCKETED GEMS, LINKS & HOTBAR ====================

    public List<Item> getEquippedItems() {
        List<Item> list = new ArrayList<>(3);
        if (equippedWeapon != null) list.add(equippedWeapon);
        if (equippedArmor != null) list.add(equippedArmor);
        if (equippedRing != null) list.add(equippedRing);
        return list;
    }

    /**
     * Authentic Path of Exile rule: an active skill gem is ONLY available while socketed
     * inside an equipped piece of gear! Basic Attack & Move Only are always available.
     */
    public boolean isSkillUnlocked(SkillType skill) {
        if (skill == null) return false;
        if (!skill.isRequiresGem()) return true;
        for (Item eq : getEquippedItems()) {
            if (eq.containsSkillGem(skill)) {
                return true;
            }
        }
        return false;
    }

    public List<SkillType> getSocketedActiveSkills() {
        List<SkillType> list = new ArrayList<>();
        for (SkillType st : SkillType.values()) {
            if (st.isRequiresGem() && isSkillUnlocked(st)) {
                list.add(st);
            }
        }
        return list;
    }

    /**
     * Returns all Active Skills currently available to assign on the hotbar (LMB/RMB/Q/W/E/R).
     */
    public List<SkillType> getAssignableSkills(HotbarSlot slot) {
        List<SkillType> list = new ArrayList<>();
        if (slot == HotbarSlot.LMB) {
            list.add(SkillType.MOVE_ONLY);
        }
        list.add(SkillType.BASIC_ATTACK);
        list.addAll(getSocketedActiveSkills());
        return list;
    }

    /**
     * Computes aggregated linked Support Gem bonuses for a skill from equipped gear.
     */
    public SkillSupportSummary getSupportSummary(SkillType skill) {
        if (skill == null) return SkillSupportSummary.UNAVAILABLE;
        if (!skill.isRequiresGem()) return SkillSupportSummary.INNATE;

        boolean found = false;
        List<SupportGemType> bestSupports = List.of();
        for (Item eq : getEquippedItems()) {
            if (eq.containsSkillGem(skill)) {
                found = true;
                List<SupportGemType> linked = eq.getLinkedSupportsFor(skill);
                if (linked.size() >= bestSupports.size()) {
                    bestSupports = linked;
                }
            }
        }
        if (!found) return SkillSupportSummary.UNAVAILABLE;
        return SkillSupportSummary.fromLinkedSupports(bestSupports);
    }

    public SkillType getBoundSkill(HotbarSlot slot) {
        return hotbarBindings.get(slot);
    }

    public void bindSkill(HotbarSlot slot, SkillType skill) {
        if (skill == null) {
            hotbarBindings.remove(slot);
        } else {
            hotbarBindings.put(slot, skill);
        }
    }

    public boolean isSkillBoundAnywhere(SkillType skill) {
        return hotbarBindings.containsValue(skill);
    }

    /** Smart quick-socket from Inventory Grid right-click: places gem into first matching free socket on equipped gear. */
    public String quickSocketGemFromGrid(Item gem) {
        if (gem == null || !gem.isGem()) return null;
        for (Item eq : getEquippedItems()) {
            int idx = eq.findFirstMatchingEmptySocket(gem);
            if (idx >= 0) {
                if (inventoryGrid.remove(gem)) {
                    eq.socketGemAt(idx, gem);
                    return "Socketed " + gem.getName() + " into " + eq.getName();
                }
            }
        }
        return null;
    }

    // ==================== STATS, ATTRIBUTES & DEFENCES (CHARACTER SHEET) ====================

    public int getStrength() {
        return 32 + (level - 1) * 4 + (allocatedPassives.size() - 1) * 5;
    }

    public int getDexterity() {
        return 14 + (level - 1) * 2;
    }

    public int getIntelligence() {
        return 14 + (level - 1) * 2;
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

    public float getLifeRegenPerSec() {
        if (passives.vaalPact()) return 0f;
        return balance.getPlayer().getLifeRegenPerSec() + passives.bonusLifeRegen();
    }

    public float getManaRegenPerSec() {
        if (passives.bloodMagic()) return 0f;
        return balance.getPlayer().getManaRegenPerSec();
    }

    public float getTotalArmor() {
        float armor = balance.getPlayer().getBaseArmor() + passives.bonusArmor();
        if (equippedArmor != null) armor += equippedArmor.getBonusArmor();
        return armor;
    }

    /** Estimated PoE Physical Damage Reduction against a typical Act 1 ~20-dmg hit. */
    public float getEstimatedPhysDamageReduction() {
        float armor = Math.max(0f, getTotalArmor());
        return Math.min(0.75f, armor / (armor + 5f * 20f));
    }

    public float getFireResistance() {
        float res = 0f;
        for (Item eq : getEquippedItems()) res += eq.getFireResistance();
        return Math.min(75f, res);
    }

    public float getColdResistance() {
        float res = 0f;
        for (Item eq : getEquippedItems()) res += eq.getColdResistance();
        return Math.min(75f, res);
    }

    public float getLightningResistance() {
        float res = 0f;
        for (Item eq : getEquippedItems()) res += eq.getLightningResistance();
        return Math.min(75f, res);
    }

    public float getWeaponMinDamage() {
        return equippedWeapon != null ? equippedWeapon.getMinDamage() : 6f;
    }

    public float getWeaponMaxDamage() {
        return equippedWeapon != null ? equippedWeapon.getMaxDamage() : 10f;
    }

    public float getBonusFireMin() {
        float v = 0f;
        for (Item eq : getEquippedItems()) v += eq.getBonusFireMin();
        return v;
    }

    public float getBonusFireMax() {
        float v = 0f;
        for (Item eq : getEquippedItems()) v += eq.getBonusFireMax();
        return v;
    }

    public float getBonusColdMin() {
        float v = 0f;
        for (Item eq : getEquippedItems()) v += eq.getBonusColdMin();
        return v;
    }

    public float getBonusColdMax() {
        float v = 0f;
        for (Item eq : getEquippedItems()) v += eq.getBonusColdMax();
        return v;
    }

    public float getBonusLightningMin() {
        float v = 0f;
        for (Item eq : getEquippedItems()) v += eq.getBonusLightningMin();
        return v;
    }

    public float getBonusLightningMax() {
        float v = 0f;
        for (Item eq : getEquippedItems()) v += eq.getBonusLightningMax();
        return v;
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

    public float getSkillAttackSpeedMultiplier(SkillType skill) {
        SkillSupportSummary sup = getSupportSummary(skill);
        return getTotalAttackSpeedMultiplier() + sup.increasedAttackSpeed();
    }

    public float getSkillAoEMultiplier(SkillType skill) {
        return getSupportSummary(skill).aoeRadiusMultiplier();
    }

    public float getTotalMoveSpeed() {
        return balance.getPlayer().getMoveSpeed() * (1f + passives.moveSpeedPercent());
    }

    public float getMoveSpeedBonusPercent() {
        return passives.moveSpeedPercent();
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

    public float getSkillCritChance(SkillType skill) {
        if (passives.resoluteTechnique()) return 0f;
        return Math.min(0.90f, getTotalCritChance() + getSupportSummary(skill).critChanceBonus());
    }

    public float getTotalCritMultiplier() {
        return balance.getPlayer().getCritMultiplier() + passives.critMultiplierBonus();
    }

    public float getSkillCritMultiplier(SkillType skill) {
        return getTotalCritMultiplier() + getSupportSummary(skill).critMultiplierBonus();
    }

    public float getLifeLeechPercent() {
        return passives.lifeLeechPercent();
    }

    public float getSkillLifeLeechPercent(SkillType skill) {
        return getLifeLeechPercent() + getSupportSummary(skill).extraLifeLeech();
    }

    public void applyLifeLeech(float damageDealt) {
        applyLifeLeech(damageDealt, lastSkillUsed);
    }

    public void applyLifeLeech(float damageDealt, SkillType skill) {
        if (!alive || damageDealt <= 0f) return;
        float leechPct = getSkillLifeLeechPercent(skill);
        if (leechPct > 0f) {
            life = Math.min(getMaxLife(), life + damageDealt * leechPct);
        }
    }

    // ==================== SKILL COSTS & COOLDOWNS ====================

    public float getSkillManaCost(SkillType skill) {
        if (skill == null || !skill.isCombatSkill() || skill == SkillType.BASIC_ATTACK) return 0f;
        float baseCost = switch (skill) {
            case HEAVY_STRIKE -> balance.getSkills().getHeavyStrike().getManaCost();
            case CLEAVE -> balance.getSkills().getCleave().getManaCost();
            case LEAP_SLAM -> balance.getSkills().getLeapSlam().getManaCost();
            case GROUND_SLAM -> 9f;
            case DASH -> 6f;
            case FIREBOLT -> 10f;
            case FROSTBOLT -> 9f;
            case SPARKS -> 11f;
            case CHAIN_LIGHTNING -> 13f;
            default -> 0f;
        };
        SkillSupportSummary sup = getSupportSummary(skill);
        if (baseCost <= 0f && !sup.supports().isEmpty()) {
            baseCost = 3f;
        }
        return Math.round(baseCost * sup.manaCostMultiplier());
    }

    public boolean canAffordSkillCost(float cost) {
        if (cost <= 0f) return true;
        return passives.bloodMagic() ? (life > cost + 1f) : (mana >= cost);
    }

    public boolean canUseSkill(SkillType skill) {
        if (!alive || leaping || dashing || skill == null || !skill.isCombatSkill() || !isSkillUnlocked(skill)) {
            return false;
        }
        float cost = getSkillManaCost(skill);
        return getSkillCooldown(skill) <= 0f && canAffordSkillCost(cost);
    }

    public float getSkillCooldown(SkillType skill) {
        if (skill == null) return 0f;
        return skillCooldowns.getOrDefault(skill, 0f);
    }

    public float getSkillMaxCooldown(SkillType skill) {
        if (skill == null || skill == SkillType.MOVE_ONLY) return 0.1f;
        float ias = Math.max(0.5f, getSkillAttackSpeedMultiplier(skill));
        return switch (skill) {
            case BASIC_ATTACK -> balance.getPlayer().getBaseAttackCooldown() / ias;
            case HEAVY_STRIKE -> balance.getSkills().getHeavyStrike().getCooldown() / ias;
            case CLEAVE -> balance.getSkills().getCleave().getCooldown() / ias;
            case LEAP_SLAM -> balance.getSkills().getLeapSlam().getCooldown() / Math.max(1f, 0.75f + ias * 0.25f);
            case GROUND_SLAM -> 0.92f / ias;
            case DASH -> 1.75f / Math.max(1f, 0.75f + ias * 0.25f);
            case FIREBOLT -> 0.76f / ias;
            case FROSTBOLT -> 0.82f / ias;
            case SPARKS -> 0.88f / ias;
            case CHAIN_LIGHTNING -> 1.05f / ias;
            case MOVE_ONLY -> 0.1f;
        };
    }

    public void startCooldown(SkillType skill) {
        if (skill == null || !skill.isCombatSkill()) return;
        float cd = getSkillMaxCooldown(skill);
        float cost = getSkillManaCost(skill);
        skillCooldowns.put(skill, cd);
        if (cost > 0f) spendSkillResource(cost);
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

    // ==================== FLASKS, XP & LOOT ====================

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
     * Authentic PoE Pickup:
     * - Skill Gems & Support Gems go into the 10x5 Inventory Grid so you socket them into matching gear sockets!
     * - Empty gear slots auto-equip; otherwise gear goes safely into the grid without unequipping your socketed gems!
     */
    public String pickupItem(Item item) {
        if (item.isSkillGem()) {
            if (inventoryGrid.autoAdd(item)) {
                return "Looted Gem: " + item.getName() + " — Open [I] to socket!";
            }
            return "Inventory Full!";
        }
        if (item.isSupportGem()) {
            if (inventoryGrid.autoAdd(item)) {
                return "Looted Support: " + item.getName() + " — Link in [I]!";
            }
            return "Inventory Full!";
        }

        if (item.getType() == ItemType.WEAPON && equippedWeapon == null) {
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
        for (Map.Entry<SkillType, Float> e : skillCooldowns.entrySet()) {
            if (e.getValue() > 0f) {
                e.setValue(Math.max(0f, e.getValue() - dt));
            }
        }
        if (attackAnimTimer > 0f) attackAnimTimer = Math.max(0f, attackAnimTimer - dt);
        if (hitFlashTimer > 0f) hitFlashTimer = Math.max(0f, hitFlashTimer - dt);

        if (!alive) return;

        if (!passives.vaalPact()) {
            float regen = balance.getPlayer().getLifeRegenPerSec() + passives.bonusLifeRegen();
            life = Math.min(getMaxLife(), life + regen * dt);
        }
        if (!passives.bloodMagic()) {
            mana = Math.min(getMaxMana(), mana + balance.getPlayer().getManaRegenPerSec() * dt);
        } else {
            mana = 0f;
        }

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
