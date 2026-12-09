package com.jpoe.game.entity;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.AuraDefinition;
import com.jpoe.domain.CharacterClass;
import com.jpoe.domain.EquipmentLoadout;
import com.jpoe.domain.EquipmentSlot;
import com.jpoe.domain.HotbarSlot;
import com.jpoe.domain.InventoryGrid;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemType;
import com.jpoe.domain.PassiveTotals;
import com.jpoe.domain.SkillCodex;
import com.jpoe.domain.SkillSupportSummary;
import com.jpoe.domain.SkillTag;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SocketResonanceDefinition;
import com.jpoe.domain.SupportGemType;
import com.jpoe.engine.modifier.Modifier;
import com.jpoe.engine.modifier.ModifierContext;
import com.jpoe.engine.modifier.ModifierEngine;
import com.jpoe.engine.modifier.StatType;
import com.jpoe.service.PassiveTreeService;
import com.jpoe.service.SkillAndAuraRegistry;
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

    // Progression & Class identity
    private CharacterClass characterClass = CharacterClass.PEDREIRO;
    private int level = 1;
    private int xp = 0;
    private int xpToNextLevel = 80;

    // Resources (Life, Mana, Energy Shield)
    private float life;
    private float mana;
    private float energyShield;
    private float esRechargeDelayTimer = 0f;
    private boolean alive = true;

    // Shared Modifier Engine, Active Flat-Reservation Auras & external modifiers (party auras, buffs)
    private final ModifierEngine modifierEngine = new ModifierEngine();
    private final Set<String> activeAuraIds = new LinkedHashSet<>();
    private final List<Modifier> externalModifiers = new ArrayList<>();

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

    // PoE Signature Skill Stack Buffs (Reave Stages 0..4, Boneshatter Trauma 0..10)
    private int reaveStacks = 0;
    private float reaveStackTimer = 0f;
    private int traumaStacks = 0;
    private float traumaStackTimer = 0f;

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
    private boolean nextSwingOffHand = false;
    private float hitFlashTimer;
    private float knockVx;
    private float knockVy;

    // Gear (10-Slot Equipment Loadout), Skill Codex (Focus Budget), 12x5 Matrix Inventory, 12x8 Stash & Gold
    private final EquipmentLoadout equipment = new EquipmentLoadout();
    private final InventoryGrid inventoryGrid = new InventoryGrid();
    private final InventoryGrid stashGrid = new InventoryGrid(12, 8);
    private final SkillCodex skillCodex = new SkillCodex();
    private int gold = 80;

    public void addGold(int amount) {
        if (amount > 0) this.gold += amount;
    }

    public boolean spendGold(int amount) {
        if (amount <= 0) return true;
        if (this.gold < amount) return false;
        this.gold -= amount;
        return true;
    }

    // Passive Skill Tree
    private final Set<String> allocatedPassives = new LinkedHashSet<>();
    private int unspentPassivePoints = 1; // Start with 1 point so player can open [P] right away!
    private PassiveTotals passives = PassiveTotals.EMPTY;

    private final GameBalanceProperties balance;

    public Player(GameBalanceProperties balance, Item starterWeapon, float startX, float startY) {
        this(balance, starterWeapon, startX, startY, CharacterClass.PEDREIRO);
    }

    public Player(GameBalanceProperties balance, Item starterWeapon, float startX, float startY, CharacterClass charClass) {
        this.balance = balance;
        this.characterClass = charClass != null ? charClass : CharacterClass.PEDREIRO;
        if (starterWeapon != null) {
            this.equipment.setRaw(EquipmentSlot.MAIN_HAND, starterWeapon);
        }
        this.skillCodex.resetForClass(this.characterClass);
        this.allocatedPassives.add(this.characterClass.getStartPassiveNodeId());
        this.x = startX;
        this.y = startY;
        this.moveTargetX = startX;
        this.moveTargetY = startY;
        this.life = getMaxLife();
        this.mana = getMaxMana();
        this.energyShield = getMaxEnergyShield();
        this.lifeFlaskCharges = balance.getFlasks().getLifeMaxCharges();
        this.manaFlaskCharges = balance.getFlasks().getManaMaxCharges();

        // Class-tailored starter hotbar (STR -> Pedreiro, DEX -> Secreto, INT -> Macumbeira)
        switch (this.characterClass) {
            case MACUMBEIRA -> {
                hotbarBindings.put(HotbarSlot.LMB, SkillType.FIREBOLT);
                hotbarBindings.put(HotbarSlot.RMB, SkillType.FROSTBOLT);
                hotbarBindings.put(HotbarSlot.Q, SkillType.SPARKS);
            }
            case SECRETO -> {
                hotbarBindings.put(HotbarSlot.LMB, SkillType.DOUBLE_STRIKE);
                hotbarBindings.put(HotbarSlot.RMB, SkillType.REAVE);
                hotbarBindings.put(HotbarSlot.Q, SkillType.DASH);
            }
            case PEDREIRO -> {
                hotbarBindings.put(HotbarSlot.LMB, isSkillUnlocked(SkillType.HEAVY_STRIKE) ? SkillType.HEAVY_STRIKE : SkillType.BASIC_ATTACK);
                hotbarBindings.put(HotbarSlot.RMB, SkillType.CLEAVE);
                hotbarBindings.put(HotbarSlot.Q, SkillType.CHARGE);
            }
        }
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
        allocatedPassives.add(characterClass.getStartPassiveNodeId());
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

    // ==================== 10-SLOT EQUIPMENT & LEGACY ACCESSORS ====================

    public Item getEquipped(EquipmentSlot slot) {
        return equipment.get(slot);
    }

    public EquipmentLoadout.EquipResult equipItem(EquipmentSlot slot, Item item) {
        EquipmentLoadout.EquipResult res = equipment.equip(slot, item, level, getStrength(), getDexterity(), getIntelligence());
        if (res.success()) {
            clampResources();
        }
        return res;
    }

    public Item getEquippedWeapon() { return equipment.get(EquipmentSlot.MAIN_HAND); }
    public void setEquippedWeapon(Item item) { equipment.setRaw(EquipmentSlot.MAIN_HAND, item); clampResources(); }
    public Item getEquippedOffHand() { return equipment.get(EquipmentSlot.OFF_HAND); }
    public void setEquippedOffHand(Item item) { equipment.setRaw(EquipmentSlot.OFF_HAND, item); clampResources(); }
    public Item getEquippedArmor() { return equipment.get(EquipmentSlot.BODY_ARMOUR); }
    public void setEquippedArmor(Item item) { equipment.setRaw(EquipmentSlot.BODY_ARMOUR, item); clampResources(); }
    public Item getEquippedRing() { return equipment.get(EquipmentSlot.RING_LEFT); }
    public void setEquippedRing(Item item) { equipment.setRaw(EquipmentSlot.RING_LEFT, item); clampResources(); }

    public List<Item> getEquippedItems() {
        return equipment.getAllEquipped();
    }

    /**
     * Skills are now configured in the dedicated {@link SkillCodex} ([K]) with zero physical skill gems!
     * (Also accepts legacy gear-socketed skill gems for backward compatibility with older unit tests.)
     */
    public boolean isSkillUnlocked(SkillType skill) {
        if (skill == null) return false;
        if (!skill.isRequiresGem()) return true;
        if (skillCodex.isSkillConfigured(skill)) return true;
        for (Item eq : getEquippedItems()) {
            if (eq.containsSkillGem(skill)) {
                return true;
            }
        }
        return false;
    }

    public List<SkillType> getSocketedActiveSkills() {
        Set<SkillType> out = new LinkedHashSet<>(skillCodex.getConfiguredActiveSkills());
        for (SkillType st : SkillType.values()) {
            if (st.isRequiresGem() && !out.contains(st)) {
                for (Item eq : getEquippedItems()) {
                    if (eq.containsSkillGem(st)) {
                        out.add(st);
                        break;
                    }
                }
            }
        }
        return new ArrayList<>(out);
    }

    /**
     * Total Focus budget evaluated via {@link ModifierEngine} (modest character base + equipment & passive Focus!).
     */
    public int getTotalFocus() {
        SkillAndAuraRegistry reg = SkillAndAuraRegistry.getDefault();
        float baseFocus = reg.getBaseCharacterFocus() + Math.max(0, level - 1) * reg.getFocusPerLevel();
        float total = modifierEngine.evaluate(StatType.FOCUS, baseFocus, collectAllModifiers(), ModifierContext.DEFAULT);
        return Math.max(0, Math.round(total));
    }

    /** Evaluates live Focus allocation across all Codex Active Skill slots (with predictable deactivation on over-budget!). */
    public SkillCodex.FocusEvaluation evaluateCodexFocus() {
        SkillAndAuraRegistry reg = SkillAndAuraRegistry.getDefault();
        return skillCodex.evaluateFocus(getTotalFocus(), reg.getSupportSlotCosts());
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
     * Computes aggregated tag-compatible active Supports for a skill from {@link SkillCodex} (respecting Focus budget!),
     * with clean fallback to legacy gear-socketed support gems if present.
     */
    public SkillSupportSummary getSupportSummary(SkillType skill) {
        if (skill == null) return SkillSupportSummary.UNAVAILABLE;
        if (!skill.isRequiresGem()) return SkillSupportSummary.INNATE;

        if (skillCodex.isSkillConfigured(skill)) {
            List<SupportGemType> activeCodexSupports = evaluateCodexFocus().getActiveSupportsFor(skill);
            return SkillSupportSummary.fromLinkedSupports(activeCodexSupports);
        }

        SkillAndAuraRegistry reg = SkillAndAuraRegistry.getDefault();
        boolean found = false;
        List<SupportGemType> bestSupports = List.of();
        for (Item eq : getEquippedItems()) {
            if (eq.containsSkillGem(skill)) {
                found = true;
                List<SupportGemType> compatible = reg.filterCompatibleSupports(skill, eq.getLinkedSupportsFor(skill));
                if (compatible.size() >= bestSupports.size()) {
                    bestSupports = compatible;
                }
            }
        }
        if (!found) return SkillSupportSummary.UNAVAILABLE;
        return SkillSupportSummary.fromLinkedSupports(bestSupports);
    }

    // ==================== FLAT MANA RESERVATION AURAS ====================

    public boolean isAuraActive(String auraId) {
        return activeAuraIds.contains(auraId);
    }

    /** Exact sum of flat mana reserved by all active auras (NO % reservation, NO reservation efficiency!). */
    public float getReservedMana() {
        SkillAndAuraRegistry reg = SkillAndAuraRegistry.getDefault();
        float total = 0f;
        for (String id : activeAuraIds) {
            AuraDefinition def = reg.getAura(id);
            if (def != null) total += def.getFlatManaReservation();
        }
        return total;
    }

    /** Remaining unreserved mana ceiling available for casting skills. */
    public float getAvailableMaxMana() {
        return Math.max(0f, getMaxMana() - getReservedMana());
    }

    public boolean activateAura(String auraId) {
        AuraDefinition def = SkillAndAuraRegistry.getDefault().getAura(auraId);
        if (def == null || activeAuraIds.contains(auraId)) return false;
        if (passives.bloodMagic() || hasKeystone(StatType.BLOOD_MAGIC)) return false;
        if (getAvailableMaxMana() < def.getFlatManaReservation()) return false;
        activeAuraIds.add(auraId);
        clampResources();
        return true;
    }

    public boolean deactivateAura(String auraId) {
        if (!activeAuraIds.remove(auraId)) return false;
        clampResources();
        return true;
    }

    public boolean toggleAura(String auraId) {
        if (activeAuraIds.contains(auraId)) {
            return deactivateAura(auraId);
        }
        return activateAura(auraId);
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

    /** Smart quick-socket from Inventory Grid right-click: places stone/gem into first matching free socket on equipped gear. */
    public String quickSocketGemFromGrid(Item gem) {
        if (gem == null || !gem.isGem()) return null;
        for (Item eq : getEquippedItems()) {
            int idx = eq.findFirstMatchingEmptySocket(gem);
            if (idx >= 0) {
                if (inventoryGrid.remove(gem)) {
                    eq.socketGemAt(idx, gem);
                    clampResources();
                    return "Socketed " + gem.getName() + " into " + eq.getName();
                }
            }
        }
        return null;
    }

    /** Returns every currently active Link Resonance across all equipped gear pieces. */
    public List<SocketResonanceDefinition.ActiveResonance> getActiveEquipmentResonances() {
        List<SocketResonanceDefinition.ActiveResonance> all = new ArrayList<>();
        for (Item eq : getEquippedItems()) {
            if (eq.hasSockets()) {
                all.addAll(eq.getActiveResonances());
            }
        }
        return all;
    }

    // ==================== MODIFIER ENGINE & FULL ATTRIBUTE SYSTEM ====================

    public ModifierContext buildModifierContext(Set<SkillTag> skillTags) {
        float maxL = Math.max(1f, life);
        return ModifierContext.builder()
                .skillTags(skillTags != null ? skillTags : Set.of())
                .dualWielding(equipment.isDualWielding())
                .holdingShield(equipment.isHoldingShield())
                .twoHanded(equipment.isTwoHanded())
                .activeAuraCount(activeAuraIds.size())
                .lifeRatio(Math.min(1f, life / maxL))
                .energyShieldRatio(1f)
                .mainHandCategory(equipment.getMainHandCategoryName())
                .offHandCategory(equipment.getOffHandCategoryName())
                .build();
    }

    /** Base modifiers from gear, stance, passives, and external buffs (excluding self-cast auras to prevent recursion). */
    public List<Modifier> collectBaseModifiersWithoutAuras() {
        List<Modifier> mods = new ArrayList<>();
        for (Item eq : getEquippedItems()) {
            mods.addAll(eq.toModifiers());
        }
        if (equipment.isDualWielding()) {
            mods.add(Modifier.more(StatType.ATTACK_SPEED, 0.10f, Set.of(), "stance:dual_wield"));
            mods.add(Modifier.flat(StatType.BLOCK_CHANCE, 15f, "stance:dual_wield"));
        }
        if (passives != null && passives.modifiers() != null) {
            mods.addAll(passives.modifiers());
        }
        if (!externalModifiers.isEmpty()) {
            mods.addAll(externalModifiers);
        }
        return mods;
    }

    /** Collects raw modifiers including active self-cast Auras scaled by Aura Effect. */
    public List<Modifier> collectRawModifiers() {
        List<Modifier> mods = collectBaseModifiersWithoutAuras();
        if (!activeAuraIds.isEmpty()) {
            float auraEffect = getAuraEffectMultiplier();
            SkillAndAuraRegistry reg = SkillAndAuraRegistry.getDefault();
            for (String auraId : activeAuraIds) {
                AuraDefinition def = reg.getAura(auraId);
                if (def != null) {
                    mods.addAll(def.buildScaledModifiers(auraEffect, "self"));
                }
            }
        }
        return mods;
    }

    /** Collects all modifiers including inherent STR / DEX / INT attribute bonuses. */
    public List<Modifier> collectAllModifiers() {
        List<Modifier> raw = collectRawModifiers();
        int str = getStrength();
        int dex = getDexterity();
        int intel = getIntelligence();
        raw.addAll(modifierEngine.deriveAttributeModifiers(str, dex, intel));
        return raw;
    }

    public boolean hasKeystone(StatType keystoneFlag) {
        return modifierEngine.evaluateFlag(keystoneFlag, collectRawModifiers(), ModifierContext.DEFAULT);
    }

    public int getStrength() {
        float passiveBonus = (characterClass == CharacterClass.PEDREIRO) ? Math.max(0, allocatedPassives.size() - 1) * 5f : 0f;
        float base = characterClass.getBaseStr() + (level - 1) * characterClass.getStrPerLevel() + passiveBonus;
        return Math.round(modifierEngine.evaluate(StatType.STRENGTH, base, collectRawModifiers(), ModifierContext.DEFAULT));
    }

    public int getDexterity() {
        float passiveBonus = (characterClass == CharacterClass.SECRETO) ? Math.max(0, allocatedPassives.size() - 1) * 5f : 0f;
        float base = characterClass.getBaseDex() + (level - 1) * characterClass.getDexPerLevel() + passiveBonus;
        return Math.round(modifierEngine.evaluate(StatType.DEXTERITY, base, collectRawModifiers(), ModifierContext.DEFAULT));
    }

    public int getIntelligence() {
        float passiveBonus = (characterClass == CharacterClass.MACUMBEIRA) ? Math.max(0, allocatedPassives.size() - 1) * 5f : 0f;
        float base = characterClass.getBaseInt() + (level - 1) * characterClass.getIntPerLevel() + passiveBonus;
        return Math.round(modifierEngine.evaluate(StatType.INTELLIGENCE, base, collectRawModifiers(), ModifierContext.DEFAULT));
    }

    public float getMaxLife() {
        List<Modifier> mods = collectAllModifiers();
        if (modifierEngine.evaluateFlag(StatType.CHAOS_INOCULATION, mods, ModifierContext.DEFAULT)) {
            return 1f;
        }
        float base = balance.getPlayer().getBaseMaxLife() + (level - 1) * balance.getPlayer().getLifePerLevel();
        return Math.max(1f, Math.round(modifierEngine.evaluate(StatType.MAX_LIFE, base, mods, ModifierContext.DEFAULT)));
    }

    public float getMaxMana() {
        List<Modifier> mods = collectAllModifiers();
        if (passives.bloodMagic() || modifierEngine.evaluateFlag(StatType.BLOOD_MAGIC, mods, ModifierContext.DEFAULT)) {
            return 0f;
        }
        float base = balance.getPlayer().getBaseMaxMana() + (level - 1) * balance.getPlayer().getManaPerLevel();
        return Math.max(0f, Math.round(modifierEngine.evaluate(StatType.MAX_MANA, base, mods, ModifierContext.DEFAULT)));
    }

    private float getMaxEnergyShieldRaw() {
        List<Modifier> mods = collectAllModifiers();
        return Math.max(0f, Math.round(modifierEngine.evaluate(StatType.MAX_ENERGY_SHIELD, 0f, mods, ModifierContext.DEFAULT)));
    }

    public float getMaxEnergyShield() {
        return getMaxEnergyShieldRaw();
    }

    public float getLifeRegenPerSec() {
        List<Modifier> mods = collectAllModifiers();
        if (passives.vaalPact()
                || modifierEngine.evaluateFlag(StatType.VAAL_PACT, mods, ModifierContext.DEFAULT)
                || modifierEngine.evaluateFlag(StatType.ZEALOTS_OATH, mods, ModifierContext.DEFAULT)) {
            return 0f;
        }
        return Math.max(0f, modifierEngine.evaluate(StatType.LIFE_REGEN, balance.getPlayer().getLifeRegenPerSec(), mods, ModifierContext.DEFAULT));
    }

    public float getEnergyShieldRegenPerSec() {
        List<Modifier> mods = collectAllModifiers();
        float esRegen = Math.max(0f, modifierEngine.evaluate(StatType.ENERGY_SHIELD_REGEN, 0f, mods, ModifierContext.DEFAULT));
        if (modifierEngine.evaluateFlag(StatType.ZEALOTS_OATH, mods, ModifierContext.DEFAULT)
                && !passives.vaalPact()
                && !modifierEngine.evaluateFlag(StatType.VAAL_PACT, mods, ModifierContext.DEFAULT)) {
            esRegen += Math.max(0f, modifierEngine.evaluate(StatType.LIFE_REGEN, balance.getPlayer().getLifeRegenPerSec(), mods, ModifierContext.DEFAULT));
        }
        return esRegen;
    }

    public float getManaRegenPerSec() {
        List<Modifier> mods = collectAllModifiers();
        if (passives.bloodMagic() || modifierEngine.evaluateFlag(StatType.BLOOD_MAGIC, mods, ModifierContext.DEFAULT)) {
            return 0f;
        }
        return Math.max(0f, modifierEngine.evaluate(StatType.MANA_REGEN, balance.getPlayer().getManaRegenPerSec(), mods, ModifierContext.DEFAULT));
    }

    public float getTotalArmor() {
        List<Modifier> mods = collectAllModifiers();
        ModifierContext ctx = buildModifierContext(Set.of());
        float armour = Math.max(0f, modifierEngine.evaluate(StatType.ARMOUR, balance.getPlayer().getBaseArmor(), mods, ctx));
        if (modifierEngine.evaluateFlag(StatType.IRON_REFLEXES, mods, ctx)) {
            float convertedEv = Math.max(0f, modifierEngine.evaluate(StatType.EVASION, 0f, mods, ctx));
            armour += convertedEv;
        }
        return armour;
    }

    public float getTotalEvasion() {
        List<Modifier> mods = collectAllModifiers();
        ModifierContext ctx = buildModifierContext(Set.of());
        if (modifierEngine.evaluateFlag(StatType.IRON_REFLEXES, mods, ctx)) {
            return 0f;
        }
        return Math.max(0f, modifierEngine.evaluate(StatType.EVASION, 0f, mods, ctx));
    }

    public float getBlockChance() {
        List<Modifier> mods = collectAllModifiers();
        return Math.min(ModifierEngine.HARD_CAP_BLOCK,
                Math.max(0f, modifierEngine.evaluate(StatType.BLOCK_CHANCE, 0f, mods, buildModifierContext(Set.of()))));
    }

    /** Estimated PoE Physical Damage Reduction against a typical Act 1 ~20-dmg hit. */
    public float getEstimatedPhysDamageReduction() {
        return modifierEngine.computeArmourPhysicalMitigation(getTotalArmor(), 20f);
    }

    public float getFireResistance() {
        return modifierEngine.evaluateResistance(StatType.FIRE_RESISTANCE, StatType.MAX_FIRE_RESISTANCE, 0f, collectAllModifiers(), ModifierContext.DEFAULT);
    }

    public float getColdResistance() {
        return modifierEngine.evaluateResistance(StatType.COLD_RESISTANCE, StatType.MAX_COLD_RESISTANCE, 0f, collectAllModifiers(), ModifierContext.DEFAULT);
    }

    public float getLightningResistance() {
        return modifierEngine.evaluateResistance(StatType.LIGHTNING_RESISTANCE, StatType.MAX_LIGHTNING_RESISTANCE, 0f, collectAllModifiers(), ModifierContext.DEFAULT);
    }

    public float getChaosResistance() {
        return modifierEngine.evaluateResistance(StatType.CHAOS_RESISTANCE, StatType.MAX_CHAOS_RESISTANCE, 0f, collectAllModifiers(), ModifierContext.DEFAULT);
    }

    public boolean isDualWielding() {
        return equipment.isDualWielding();
    }

    public boolean isHoldingShield() {
        return equipment.isHoldingShield();
    }

    /**
     * Resolves base weapon physical damage range [min, max] for a given attack skill.
     * Authentic PoE Dual Wield rules:
     * - {@link SkillType#CLEAVE} strikes simultaneously with BOTH weapons (60% Main + 60% Off-Hand = 120% combined!).
     * - Alternating melee attacks (Heavy Strike, Basic Attack, Leap Slam, Ground Slam) alternate Main Hand and Off-Hand
     *   on each live swing ({@code advanceHand == true}), while Character Sheet DPS ({@code advanceHand == false})
     *   displays the exact average across both weapons!
     */
    public float[] getWeaponDamageRangeForSkill(SkillType skill, boolean advanceHand) {
        Item main = getEquippedWeapon();
        Item off = getEquippedOffHand();
        if (equipment.isDualWielding() && main != null && off != null) {
            if (skill == SkillType.CLEAVE) {
                return new float[]{
                        (main.getMinDamage() + off.getMinDamage()) * 0.60f,
                        (main.getMaxDamage() + off.getMaxDamage()) * 0.60f
                };
            }
            if (advanceHand) {
                Item activeWeapon = nextSwingOffHand ? off : main;
                nextSwingOffHand = !nextSwingOffHand;
                return new float[]{activeWeapon.getMinDamage(), activeWeapon.getMaxDamage()};
            }
            return new float[]{
                    (main.getMinDamage() + off.getMinDamage()) * 0.5f,
                    (main.getMaxDamage() + off.getMaxDamage()) * 0.5f
            };
        }
        float min = main != null ? main.getMinDamage() : 6f;
        float max = main != null ? main.getMaxDamage() : 10f;
        return new float[]{min, max};
    }

    public float getWeaponMinDamage() {
        Item main = getEquippedWeapon();
        Item off = getEquippedOffHand();
        if (equipment.isDualWielding() && main != null && off != null) {
            return (main.getMinDamage() + off.getMinDamage()) * 0.5f;
        }
        return main != null ? main.getMinDamage() : 6f;
    }

    public float getWeaponMaxDamage() {
        Item main = getEquippedWeapon();
        Item off = getEquippedOffHand();
        if (equipment.isDualWielding() && main != null && off != null) {
            return (main.getMaxDamage() + off.getMaxDamage()) * 0.5f;
        }
        return main != null ? main.getMaxDamage() : 10f;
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
        return Math.max(0f, modifierEngine.evaluate(StatType.PHYSICAL_DAMAGE, 1f, collectAllModifiers(), ModifierContext.DEFAULT) - 1f);
    }

    public float getTotalAttackSpeedMultiplier() {
        return Math.max(0.25f, modifierEngine.evaluate(StatType.ATTACK_SPEED, 1f, collectAllModifiers(), ModifierContext.DEFAULT));
    }

    public float getTotalCastSpeedMultiplier() {
        return Math.max(0.25f, modifierEngine.evaluate(StatType.CAST_SPEED, 1f, collectAllModifiers(), ModifierContext.DEFAULT));
    }

    public float getSkillAttackSpeedMultiplier(SkillType skill) {
        SkillSupportSummary sup = getSupportSummary(skill);
        ModifierContext ctx = buildModifierContext(skill != null ? skill.getTags() : Set.of());
        List<Modifier> mods = collectAllModifiers();
        StatType speedStat = (skill != null && skill.isSpell()) ? StatType.CAST_SPEED : StatType.ATTACK_SPEED;
        float base = Math.max(0.25f, modifierEngine.evaluate(speedStat, 1f, mods, ctx));
        return base + sup.increasedAttackSpeed();
    }

    public float getSkillAoEMultiplier(SkillType skill) {
        float globalAoe = modifierEngine.evaluate(StatType.AREA_OF_EFFECT, 1f, collectAllModifiers(), buildModifierContext(skill != null ? skill.getTags() : Set.of()));
        float mult = globalAoe * getSupportSummary(skill).aoeRadiusMultiplier();
        if (skill == SkillType.REAVE && reaveStacks > 0) {
            // PoE Reave signature mechanic: +25% MORE Area of Effect per Stage (up to 4 stages = 2.0x reach!)
            mult *= (1f + reaveStacks * 0.25f);
        }
        return Math.max(0.4f, mult);
    }

    public void addReaveStage() {
        reaveStacks = Math.min(4, reaveStacks + 1);
        reaveStackTimer = 4.5f;
    }

    public void resetReaveStages() {
        reaveStacks = 0;
        reaveStackTimer = 0f;
    }

    public void addTraumaStack() {
        traumaStacks = Math.min(10, traumaStacks + 1);
        traumaStackTimer = 6.0f;
    }

    public int getProjectileCount(SkillType skill) {
        List<Modifier> mods = new ArrayList<>(collectAllModifiers());
        SkillSupportSummary sup = getSupportSummary(skill);
        mods.addAll(SkillAndAuraRegistry.getDefault().collectSupportModifiers(skill, sup.supports()));
        int baseProj = 1;
        var def = SkillAndAuraRegistry.getDefault().getSkill(skill);
        if (def != null && def.getBaseProjectiles() > 0) baseProj = def.getBaseProjectiles();
        float count = modifierEngine.evaluate(StatType.PROJECTILE_COUNT, baseProj, mods,
                buildModifierContext(skill != null ? skill.getTags() : Set.of()));
        return Math.max(1, Math.round(count));
    }

    public float getProjectileSpeedMultiplier(SkillType skill) {
        List<Modifier> mods = new ArrayList<>(collectAllModifiers());
        mods.addAll(SkillAndAuraRegistry.getDefault().collectSupportModifiers(skill, getSupportSummary(skill).supports()));
        return Math.max(0.3f, modifierEngine.evaluate(StatType.PROJECTILE_SPEED, 1f, mods,
                buildModifierContext(skill != null ? skill.getTags() : Set.of())));
    }

    public float getSkillDurationMultiplier(SkillType skill) {
        List<Modifier> mods = new ArrayList<>(collectAllModifiers());
        mods.addAll(SkillAndAuraRegistry.getDefault().collectSupportModifiers(skill, getSupportSummary(skill).supports()));
        return Math.max(0.25f, modifierEngine.evaluate(StatType.SKILL_DURATION, 1f, mods,
                buildModifierContext(skill != null ? skill.getTags() : Set.of())));
    }

    /** Evaluated strictly from base modifiers (without active auras) to prevent recursive aura scaling. */
    public float getAuraEffectMultiplier() {
        return Math.max(0.1f, modifierEngine.evaluate(StatType.AURA_EFFECT, 1f,
                collectBaseModifiersWithoutAuras(), buildModifierContext(Set.of(SkillTag.AURA))));
    }

    public float getAuraAreaMultiplier() {
        return Math.max(0.25f, modifierEngine.evaluate(StatType.AURA_AREA, 1f,
                collectBaseModifiersWithoutAuras(), buildModifierContext(Set.of(SkillTag.AURA, SkillTag.AREA))));
    }

    public float getTotalMoveSpeed() {
        return modifierEngine.evaluate(StatType.MOVEMENT_SPEED, balance.getPlayer().getMoveSpeed(),
                collectAllModifiers(), buildModifierContext(Set.of()));
    }

    public float getMoveSpeedBonusPercent() {
        return Math.max(-0.5f, (getTotalMoveSpeed() / Math.max(1f, balance.getPlayer().getMoveSpeed())) - 1f);
    }

    public float getTotalCritChance() {
        List<Modifier> mods = collectAllModifiers();
        if (passives.resoluteTechnique() || modifierEngine.evaluateFlag(StatType.RESOLUTE_TECHNIQUE, mods, ModifierContext.DEFAULT)) {
            return 0f;
        }
        float crit = modifierEngine.evaluate(StatType.CRIT_CHANCE, balance.getPlayer().getBaseCritChance(), mods, ModifierContext.DEFAULT);
        return Math.min(0.95f, Math.max(0f, crit));
    }

    public float getSkillCritChance(SkillType skill) {
        if (passives.resoluteTechnique() || hasKeystone(StatType.RESOLUTE_TECHNIQUE)) return 0f;
        ModifierContext ctx = buildModifierContext(skill != null ? skill.getTags() : Set.of());
        float baseCrit = modifierEngine.evaluate(StatType.CRIT_CHANCE, balance.getPlayer().getBaseCritChance(), collectAllModifiers(), ctx);
        com.jpoe.domain.SkillDefinition def = SkillAndAuraRegistry.getDefault().getSkill(skill);
        float skillCritBonus = def != null ? def.getCritBonusChance() : 0f;
        return Math.min(0.95f, Math.max(0f, baseCrit) + skillCritBonus + getSupportSummary(skill).critChanceBonus());
    }

    public float getTotalCritMultiplier() {
        List<Modifier> mods = collectAllModifiers();
        if (modifierEngine.evaluateFlag(StatType.ELEMENTAL_OVERLOAD, mods, ModifierContext.DEFAULT)) {
            return 1.0f;
        }
        return Math.max(1.0f, modifierEngine.evaluate(StatType.CRIT_MULTIPLIER, balance.getPlayer().getCritMultiplier(), mods, ModifierContext.DEFAULT));
    }

    public float getSkillCritMultiplier(SkillType skill) {
        if (hasKeystone(StatType.ELEMENTAL_OVERLOAD)) return 1.0f;
        ModifierContext ctx = buildModifierContext(skill != null ? skill.getTags() : Set.of());
        float baseMulti = Math.max(1.0f, modifierEngine.evaluate(StatType.CRIT_MULTIPLIER, balance.getPlayer().getCritMultiplier(), collectAllModifiers(), ctx));
        return baseMulti + getSupportSummary(skill).critMultiplierBonus();
    }

    public float getLifeLeechPercent() {
        return Math.max(0f, modifierEngine.evaluate(StatType.LIFE_LEECH, 0f, collectAllModifiers(), ModifierContext.DEFAULT));
    }

    public float getManaLeechPercent() {
        return Math.max(0f, modifierEngine.evaluate(StatType.MANA_LEECH, 0f, collectAllModifiers(), ModifierContext.DEFAULT));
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
        float manaLeechPct = getManaLeechPercent();
        if (manaLeechPct > 0f && !passives.bloodMagic() && !hasKeystone(StatType.BLOOD_MAGIC)) {
            mana = Math.min(getMaxMana(), mana + damageDealt * manaLeechPct);
        }
    }

    // ==================== SKILL COSTS & COOLDOWNS ====================

    public float getSkillManaCost(SkillType skill) {
        if (skill == null || !skill.isCombatSkill() || skill == SkillType.BASIC_ATTACK) return 0f;
        com.jpoe.domain.SkillDefinition def = SkillAndAuraRegistry.getDefault().getSkill(skill);
        float baseCost = (def != null) ? def.getManaCost() : 0f;
        SkillSupportSummary sup = getSupportSummary(skill);
        if (baseCost <= 0f && !sup.supports().isEmpty()) {
            baseCost = 3f;
        }
        return Math.round(baseCost * sup.manaCostMultiplier());
    }

    public boolean canAffordSkillCost(float cost) {
        if (cost <= 0f) return true;
        return (passives.bloodMagic() || hasKeystone(StatType.BLOOD_MAGIC)) ? (life > cost + 1f) : (mana >= cost);
    }

    public boolean canUseSkill(SkillType skill) {
        if (!alive || leaping || dashing || skill == null || !skill.isCombatSkill()
                || !isSkillUnlocked(skill) || !equipment.canUseSkill(skill)) {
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
        if (skill == SkillType.BASIC_ATTACK) {
            return balance.getPlayer().getBaseAttackCooldown() / ias;
        }
        com.jpoe.domain.SkillDefinition def = SkillAndAuraRegistry.getDefault().getSkill(skill);
        float baseCd = (def != null && def.getBaseCooldown() > 0f) ? def.getBaseCooldown() : 0.75f;
        if (skill.isMobility() && skill != SkillType.CYCLONE) {
            return baseCd / Math.max(1f, 0.75f + ias * 0.25f);
        }
        return baseCd / ias;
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
        if (passives.bloodMagic() || hasKeystone(StatType.BLOOD_MAGIC)) {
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
        if (!alive || passives.bloodMagic() || hasKeystone(StatType.BLOOD_MAGIC)
                || manaFlaskCharges < f.getManaChargesPerUse() || mana >= getMaxMana() - 0.5f) {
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
            energyShield = getMaxEnergyShield();
            leveledUp = true;
        }
        return leveledUp;
    }

    public void takeDamage(float amount) {
        takeDamage(amount, false);
    }

    public void takeDamage(float amount, boolean chaosDamage) {
        if (!alive || amount <= 0f) return;
        float remaining = amount;
        esRechargeDelayTimer = 2.5f;

        // Chaos damage bypasses Energy Shield (unless Chaos Inoculation renders player immune)
        if (chaosDamage && hasKeystone(StatType.CHAOS_INOCULATION)) {
            return;
        }
        if (!chaosDamage && energyShield > 0f) {
            float absorbed = Math.min(energyShield, remaining);
            energyShield -= absorbed;
            remaining -= absorbed;
        }

        // Mind Over Matter: 30% of damage to Life is taken from Mana before Life
        if (remaining > 0f && hasKeystone(StatType.MIND_OVER_MATTER) && mana > 0f) {
            float toMana = Math.min(mana, remaining * 0.30f);
            mana -= toMana;
            remaining -= toMana;
        }

        if (remaining > 0f) {
            life = Math.max(0f, life - remaining);
        }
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
        if (item.isEssenceStone()) {
            if (inventoryGrid.autoAdd(item)) {
                return "Looted Essence Stone: " + item.getName() + " — Open [I] to socket!";
            }
            return "Inventory Full!";
        }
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

        if (item.isEquippable()) {
            EquipmentSlot defSlot = equipment.pickDefaultSlot(item);
            if (defSlot != null && equipment.get(defSlot) == null) {
                EquipmentLoadout.EquipResult res = equipItem(defSlot, item);
                if (res.success()) {
                    return "Equipped " + item.getName();
                }
            }
        }

        if (inventoryGrid.autoAdd(item)) {
            return "Looted " + item.getName();
        }
        return "Inventory Full!";
    }

    public boolean quickEquipFromGrid(Item item) {
        if (!item.isEquippable()) return false;
        EquipmentSlot targetSlot = equipment.pickDefaultSlot(item);
        if (targetSlot == null) return false;
        if (!inventoryGrid.remove(item)) return false;

        EquipmentLoadout.EquipResult res = equipItem(targetSlot, item);
        if (!res.success()) {
            inventoryGrid.autoAdd(item);
            return false;
        }
        for (Item prev : res.unequippedItems()) {
            inventoryGrid.autoAdd(prev);
        }
        return true;
    }

    public void replaceEquippedItem(Item oldItem, Item replacement) {
        equipment.replaceItem(oldItem, replacement);
        clampResources();
    }

    public void refreshClampedResources() {
        clampResources();
    }

    private void clampResources() {
        life = Math.min(life, getMaxLife());
        mana = Math.min(mana, getAvailableMaxMana());
        energyShield = Math.min(energyShield, getMaxEnergyShield());
    }

    public void updateTimers(float dt) {
        for (Map.Entry<SkillType, Float> e : skillCooldowns.entrySet()) {
            if (e.getValue() > 0f) {
                e.setValue(Math.max(0f, e.getValue() - dt));
            }
        }
        if (attackAnimTimer > 0f) attackAnimTimer = Math.max(0f, attackAnimTimer - dt);
        if (hitFlashTimer > 0f) hitFlashTimer = Math.max(0f, hitFlashTimer - dt);
        if (esRechargeDelayTimer > 0f) esRechargeDelayTimer = Math.max(0f, esRechargeDelayTimer - dt);
        if (reaveStackTimer > 0f) {
            reaveStackTimer = Math.max(0f, reaveStackTimer - dt);
            if (reaveStackTimer <= 0f) reaveStacks = 0;
        }
        if (traumaStackTimer > 0f) {
            traumaStackTimer = Math.max(0f, traumaStackTimer - dt);
            if (traumaStackTimer <= 0f) traumaStacks = 0;
        }

        if (!alive) return;

        float lifeRegen = getLifeRegenPerSec();
        if (lifeRegen > 0f) {
            life = Math.min(getMaxLife(), life + lifeRegen * dt);
        }
        float manaRegen = getManaRegenPerSec();
        if (manaRegen > 0f) {
            mana = Math.min(getAvailableMaxMana(), mana + manaRegen * dt);
        } else if (passives.bloodMagic() || hasKeystone(StatType.BLOOD_MAGIC)) {
            mana = 0f;
        }

        float maxEs = getMaxEnergyShield();
        if (maxEs > 0f && energyShield < maxEs) {
            float esRegen = getEnergyShieldRegenPerSec();
            if (esRechargeDelayTimer <= 0f) {
                esRegen += maxEs * 0.20f; // PoE base ES recharge: 20% of max ES per second after delay
            }
            if (esRegen > 0f) {
                energyShield = Math.min(maxEs, energyShield + esRegen * dt);
            }
        }

        if (lifeFlaskRemaining > 0f) {
            float tick = Math.min(lifeFlaskRemaining, lifeFlaskRate * dt);
            lifeFlaskRemaining -= tick;
            life = Math.min(getMaxLife(), life + tick);
        }
        if (manaFlaskRemaining > 0f) {
            float tick = Math.min(manaFlaskRemaining, manaFlaskRate * dt);
            manaFlaskRemaining -= tick;
            mana = Math.min(getAvailableMaxMana(), mana + tick);
        }
    }
}
