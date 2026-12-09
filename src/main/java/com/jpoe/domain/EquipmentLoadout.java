package com.jpoe.domain;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * 10-slot Character Equipment Loadout manager enforcing all JPoE slot compatibility,
 * weapon hand combinations (Dual Wield, 2H, 1H + Shield, single 1H), stat/level requirements,
 * and skill-weapon compatibility rules.
 */
public class EquipmentLoadout {

    private final Map<EquipmentSlot, Item> slots = new EnumMap<>(EquipmentSlot.class);

    public record EquipResult(boolean success, String message, List<Item> unequippedItems) {
        public static EquipResult ok(List<Item> removed) {
            return new EquipResult(true, "Equipped", removed);
        }
        public static EquipResult fail(String reason) {
            return new EquipResult(false, reason, List.of());
        }
    }

    public Item get(EquipmentSlot slot) {
        return slots.get(slot);
    }

    public void setRaw(EquipmentSlot slot, Item item) {
        if (item == null) {
            slots.remove(slot);
        } else {
            slots.put(slot, item);
        }
    }

    public List<Item> getAllEquipped() {
        List<Item> list = new ArrayList<>(slots.size());
        for (EquipmentSlot s : EquipmentSlot.values()) {
            Item it = slots.get(s);
            if (it != null) list.add(it);
        }
        return list;
    }

    /**
     * Checks whether the player meets level and attribute requirements for the item.
     */
    public String checkRequirements(Item item, int playerLevel, int str, int dex, int intel) {
        if (item == null) return "No item";
        if (playerLevel < item.getRequiredLevel()) {
            return "Requires Level " + item.getRequiredLevel();
        }
        if (str < item.getReqStr()) {
            return "Requires " + item.getReqStr() + " Strength";
        }
        if (dex < item.getReqDex()) {
            return "Requires " + item.getReqDex() + " Dexterity";
        }
        if (intel < item.getReqInt()) {
            return "Requires " + item.getReqInt() + " Intelligence";
        }
        return null;
    }

    /**
     * Validates and equips an item into the requested slot, enforcing:
     * - Slot compatibility with {@link ItemCategory}
     * - Level / STR / DEX / INT requirements
     * - 2H weapons occupy both MAIN_HAND and OFF_HAND (auto-unequipping previous OFF_HAND)
     * - Dual Wield compatibility: both hands must be 1H weapons, and melee weapons cannot dual-wield with Wands
     * - Shield goes only in OFF_HAND and cannot coexist with a 2H weapon (auto-unequips 2H MAIN_HAND)
     */
    public EquipResult equip(EquipmentSlot slot, Item item, int playerLevel, int str, int dex, int intel) {
        if (slot == null) return EquipResult.fail("Invalid slot");
        if (item == null) {
            Item prev = slots.remove(slot);
            return EquipResult.ok(prev != null ? List.of(prev) : List.of());
        }
        ItemCategory cat = item.resolveCategory();
        if (cat == null || !cat.getCompatibleSlots().contains(slot)) {
            return EquipResult.fail(item.getName() + " cannot be equipped in " + slot.getLabel());
        }

        String reqErr = checkRequirements(item, playerLevel, str, dex, intel);
        if (reqErr != null) {
            return EquipResult.fail(reqErr);
        }

        List<Item> unequipped = new ArrayList<>();

        if (slot == EquipmentSlot.MAIN_HAND) {
            Item prevMain = slots.get(EquipmentSlot.MAIN_HAND);
            Item curOff = slots.get(EquipmentSlot.OFF_HAND);
            if (cat.isTwoHanded()) {
                if (prevMain != null) unequipped.add(prevMain);
                if (curOff != null) {
                    unequipped.add(curOff);
                    slots.remove(EquipmentSlot.OFF_HAND);
                }
            } else if (curOff != null && curOff.resolveCategory().isWeapon()
                    && !areDualWieldCompatible(cat, curOff.resolveCategory())) {
                // Incompatible weapon families (e.g. Wand + Sword) -> unequip off-hand cleanly
                unequipped.add(curOff);
                slots.remove(EquipmentSlot.OFF_HAND);
                if (prevMain != null) unequipped.add(prevMain);
            } else if (prevMain != null) {
                unequipped.add(prevMain);
            }
            slots.put(EquipmentSlot.MAIN_HAND, item);
            return EquipResult.ok(unequipped);
        }

        if (slot == EquipmentSlot.OFF_HAND) {
            Item curMain = slots.get(EquipmentSlot.MAIN_HAND);
            Item prevOff = slots.get(EquipmentSlot.OFF_HAND);
            if (curMain != null && curMain.resolveCategory().isTwoHanded()) {
                unequipped.add(curMain);
                slots.remove(EquipmentSlot.MAIN_HAND);
            } else if (cat.isWeapon() && curMain != null && curMain.resolveCategory().isWeapon()
                    && !areDualWieldCompatible(curMain.resolveCategory(), cat)) {
                return EquipResult.fail("Cannot dual-wield " + curMain.resolveCategory().getDisplayName()
                        + " with " + cat.getDisplayName());
            }
            if (prevOff != null) unequipped.add(prevOff);
            slots.put(EquipmentSlot.OFF_HAND, item);
            return EquipResult.ok(unequipped);
        }

        Item prev = slots.put(slot, item);
        if (prev != null) unequipped.add(prev);
        return EquipResult.ok(unequipped);
    }

    /** Picks the best slot automatically for quick-equip (prefers empty Ring slot when equipping a Ring). */
    public EquipmentSlot pickDefaultSlot(Item item) {
        if (item == null) return null;
        ItemCategory cat = item.resolveCategory();
        if (cat == null) return null;
        if (cat == ItemCategory.RING) {
            if (!slots.containsKey(EquipmentSlot.RING_LEFT)) return EquipmentSlot.RING_LEFT;
            if (!slots.containsKey(EquipmentSlot.RING_RIGHT)) return EquipmentSlot.RING_RIGHT;
            return EquipmentSlot.RING_LEFT;
        }
        if (cat.isOneHanded()) {
            Item main = slots.get(EquipmentSlot.MAIN_HAND);
            if (main == null) return EquipmentSlot.MAIN_HAND;
            if (!main.resolveCategory().isTwoHanded()
                    && !slots.containsKey(EquipmentSlot.OFF_HAND)
                    && areDualWieldCompatible(main.resolveCategory(), cat)) {
                return EquipmentSlot.OFF_HAND;
            }
            return EquipmentSlot.MAIN_HAND;
        }
        return cat.getCompatibleSlots().iterator().next();
    }

    public boolean areDualWieldCompatible(ItemCategory mainCat, ItemCategory offCat) {
        if (mainCat == null || offCat == null) return false;
        if (!mainCat.isOneHanded() || !offCat.isOneHanded()) return false;
        // Wands can only dual-wield with Wands; melee 1H weapons can mix freely (Sword/Axe/Mace/Dagger)
        return (mainCat == ItemCategory.WAND) == (offCat == ItemCategory.WAND);
    }

    public boolean isDualWielding() {
        Item main = slots.get(EquipmentSlot.MAIN_HAND);
        Item off = slots.get(EquipmentSlot.OFF_HAND);
        return main != null && off != null
                && main.resolveCategory().isOneHanded()
                && off.resolveCategory().isOneHanded();
    }

    public boolean isHoldingShield() {
        Item off = slots.get(EquipmentSlot.OFF_HAND);
        return off != null && off.resolveCategory() == ItemCategory.SHIELD;
    }

    public boolean isTwoHanded() {
        Item main = slots.get(EquipmentSlot.MAIN_HAND);
        return main != null && main.resolveCategory().isTwoHanded();
    }

    public String getMainHandCategoryName() {
        Item main = slots.get(EquipmentSlot.MAIN_HAND);
        return main != null ? main.resolveCategory().name() : "";
    }

    public String getOffHandCategoryName() {
        Item off = slots.get(EquipmentSlot.OFF_HAND);
        return off != null ? off.resolveCategory().name() : "";
    }

    /** Validates whether the currently equipped weapon(s) can execute the given skill (data-driven via JSON allowedWeapons!). */
    public boolean canUseSkill(SkillType skill) {
        if (skill == null || !skill.isCombatSkill() || skill.isSpell() || skill == SkillType.BASIC_ATTACK) {
            return true;
        }
        Item main = slots.get(EquipmentSlot.MAIN_HAND);
        if (main == null) return true; // Unarmed melee fallback
        ItemCategory cat = main.resolveCategory();
        SkillDefinition def = com.jpoe.service.SkillAndAuraRegistry.getDefaultIfInitialized() != null
                ? com.jpoe.service.SkillAndAuraRegistry.getDefaultIfInitialized().getSkill(skill) : null;
        if (def != null && def.getAllowedWeapons() != null && !def.getAllowedWeapons().isEmpty()) {
            return def.isWeaponCompatible(cat);
        }
        if (skill.hasTag(SkillTag.MELEE)) {
            return cat.isMeleeWeapon();
        }
        return true;
    }

    public boolean replaceItem(Item oldItem, Item replacement) {
        for (EquipmentSlot s : EquipmentSlot.values()) {
            if (slots.get(s) == oldItem) {
                slots.put(s, replacement);
                return true;
            }
        }
        return false;
    }
}
