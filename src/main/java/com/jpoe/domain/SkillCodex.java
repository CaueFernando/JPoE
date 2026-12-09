package com.jpoe.domain;

import com.jpoe.service.SkillAndAuraRegistry;
import lombok.Getter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Torchlight-Infinite-inspired Skill Codex with a progressive Focus Budget:
 * - Zero physical skill/support gem items in inventory or gear sockets.
 * - Skills & Supports have NO individual levels, XP, or quality.
 * - Up to 6 Active Skill Slots, each supporting up to 5 Support slots with progressive Focus costs.
 * - If equipped gear changes reduce total Focus below what is allocated, configuration is strictly
 *   PRESERVED while excess supports cleanly deactivate in deterministic reverse priority order!
 */
public class SkillCodex {

    public static final int MAX_ACTIVE_SLOTS = 6;
    public static final int MAX_SUPPORTS_PER_SKILL = 5;

    @Getter
    public static class ActiveSkillSlot {
        private SkillType skill;
        private final List<SupportGemType> supports = new ArrayList<>();

        public ActiveSkillSlot(SkillType skill) {
            this.skill = skill;
        }

        public void setSkill(SkillType skill) {
            this.skill = skill;
        }
    }

    public record SupportActivation(SupportGemType support, int slotIndex, int focusCost, boolean active) {}

    public record SlotEvaluation(int slotIndex, SkillType skill, List<SupportActivation> supports, int activeFocusUsed, int totalFocusRequired) {
        public List<SupportGemType> activeSupports() {
            List<SupportGemType> out = new ArrayList<>();
            for (SupportActivation sa : supports) {
                if (sa.active()) out.add(sa.support());
            }
            return out;
        }

        public boolean hasInactiveSupports() {
            for (SupportActivation sa : supports) {
                if (!sa.active()) return true;
            }
            return false;
        }
    }

    public record FocusEvaluation(int availableFocus, int usedFocus, int requiredFocus,
                                  boolean overBudget, List<SlotEvaluation> slots) {
        public List<SupportGemType> getActiveSupportsFor(SkillType skill) {
            if (skill == null) return List.of();
            for (SlotEvaluation se : slots) {
                if (se.skill() == skill) return se.activeSupports();
            }
            return List.of();
        }
    }

    private final Set<SkillType> unlockedSkills = new LinkedHashSet<>();
    private final Set<SupportGemType> unlockedSupports = new LinkedHashSet<>();
    private final List<ActiveSkillSlot> activeSlots = new ArrayList<>(MAX_ACTIVE_SLOTS);

    public SkillCodex() {
        for (int i = 0; i < MAX_ACTIVE_SLOTS; i++) {
            activeSlots.add(new ActiveSkillSlot(null));
        }
        // Starter Marauder Codex (Level 1 deterministic unlocks — zero gem clutter!)
        unlockedSkills.add(SkillType.HEAVY_STRIKE);
        unlockedSkills.add(SkillType.CLEAVE);
        unlockedSkills.add(SkillType.DASH);
        unlockedSupports.add(SupportGemType.ADDED_FIRE_DAMAGE);
        unlockedSupports.add(SupportGemType.INCREASED_AREA);

        activeSlots.get(0).setSkill(SkillType.HEAVY_STRIKE);
        activeSlots.get(1).setSkill(SkillType.CLEAVE);
        activeSlots.get(2).setSkill(SkillType.DASH);
    }

    /** Configures class-tailored starter Level 1 Codex skills & supports (Pedreiro / Secreto / Macumbeira). */
    public void resetForClass(CharacterClass charClass) {
        clearAll();
        CharacterClass cc = charClass != null ? charClass : CharacterClass.PEDREIRO;
        switch (cc) {
            case SECRETO -> {
                unlockedSkills.add(SkillType.HEAVY_STRIKE);
                unlockedSkills.add(SkillType.CLEAVE);
                unlockedSkills.add(SkillType.DASH);
                unlockedSkills.add(SkillType.FROSTBOLT);
                unlockedSupports.add(SupportGemType.FASTER_ATTACKS);
                unlockedSupports.add(SupportGemType.ADDED_FIRE_DAMAGE);
                activeSlots.get(0).setSkill(SkillType.CLEAVE);
                activeSlots.get(1).setSkill(SkillType.DASH);
                activeSlots.get(2).setSkill(SkillType.FROSTBOLT);
                activeSlots.get(3).setSkill(SkillType.HEAVY_STRIKE);
            }
            case MACUMBEIRA -> {
                unlockedSkills.add(SkillType.FIREBOLT);
                unlockedSkills.add(SkillType.FROSTBOLT);
                unlockedSkills.add(SkillType.DASH);
                unlockedSupports.add(SupportGemType.FASTER_CASTING);
                unlockedSupports.add(SupportGemType.ADDED_FIRE_DAMAGE);
                unlockedSupports.add(SupportGemType.INCREASED_AREA);
                activeSlots.get(0).setSkill(SkillType.FIREBOLT);
                activeSlots.get(1).setSkill(SkillType.FROSTBOLT);
                activeSlots.get(2).setSkill(SkillType.DASH);
            }
            case PEDREIRO -> {
                unlockedSkills.add(SkillType.HEAVY_STRIKE);
                unlockedSkills.add(SkillType.CLEAVE);
                unlockedSkills.add(SkillType.DASH);
                unlockedSupports.add(SupportGemType.ADDED_FIRE_DAMAGE);
                unlockedSupports.add(SupportGemType.INCREASED_AREA);
                activeSlots.get(0).setSkill(SkillType.HEAVY_STRIKE);
                activeSlots.get(1).setSkill(SkillType.CLEAVE);
                activeSlots.get(2).setSkill(SkillType.DASH);
            }
        }
    }

    public Set<SkillType> getUnlockedSkills() {
        return Collections.unmodifiableSet(unlockedSkills);
    }

    public Set<SupportGemType> getUnlockedSupports() {
        return Collections.unmodifiableSet(unlockedSupports);
    }

    public List<ActiveSkillSlot> getActiveSlots() {
        return Collections.unmodifiableList(activeSlots);
    }

    public boolean isSkillLearned(SkillType skill) {
        return skill != null && unlockedSkills.contains(skill);
    }

    public boolean isSupportLearned(SupportGemType support) {
        return support != null && unlockedSupports.contains(support);
    }

    public boolean learnSkill(SkillType skill) {
        if (skill == null || !skill.isRequiresGem()) return false;
        return unlockedSkills.add(skill);
    }

    public boolean learnSupport(SupportGemType support) {
        if (support == null) return false;
        return unlockedSupports.add(support);
    }

    public boolean isSkillConfigured(SkillType skill) {
        if (skill == null) return false;
        for (ActiveSkillSlot slot : activeSlots) {
            if (slot.getSkill() == skill) return true;
        }
        return false;
    }

    public List<SkillType> getConfiguredActiveSkills() {
        List<SkillType> out = new ArrayList<>();
        for (ActiveSkillSlot slot : activeSlots) {
            if (slot.getSkill() != null) out.add(slot.getSkill());
        }
        return out;
    }

    public void setActiveSlotSkill(int slotIndex, SkillType skill) {
        if (slotIndex < 0 || slotIndex >= MAX_ACTIVE_SLOTS) return;
        if (skill != null && !unlockedSkills.contains(skill)) return;
        // Avoid duplicate active skill in two Codex rows (move cleanly if already present)
        if (skill != null) {
            for (int i = 0; i < MAX_ACTIVE_SLOTS; i++) {
                if (i != slotIndex && activeSlots.get(i).getSkill() == skill) {
                    activeSlots.get(i).setSkill(null);
                    activeSlots.get(i).getSupports().clear();
                }
            }
        }
        ActiveSkillSlot target = activeSlots.get(slotIndex);
        if (target.getSkill() != skill) {
            target.setSkill(skill);
            // Filter out supports that are no longer tag-compatible with the new skill
            if (skill == null) {
                target.getSupports().clear();
            } else {
                SkillAndAuraRegistry reg = SkillAndAuraRegistry.getDefault();
                List<SupportGemType> kept = reg.filterCompatibleSupports(skill, target.getSupports());
                target.getSupports().clear();
                target.getSupports().addAll(kept);
            }
        }
    }

    /**
     * Attaches a learned, tag-compatible Support to the given active skill slot (up to 5 supports).
     * Duplicate supports on the SAME skill are disallowed, while the SAME support CAN be used
     * on DIFFERENT active skills (no global uniqueness restriction, per consolidated design!).
     */
    public boolean addSupportToSlot(int slotIndex, SupportGemType support) {
        if (slotIndex < 0 || slotIndex >= MAX_ACTIVE_SLOTS || support == null) return false;
        ActiveSkillSlot slot = activeSlots.get(slotIndex);
        if (slot.getSkill() == null || !unlockedSupports.contains(support)) return false;
        if (slot.getSupports().size() >= MAX_SUPPORTS_PER_SKILL || slot.getSupports().contains(support)) return false;
        List<SupportGemType> compat = SkillAndAuraRegistry.getDefault().filterCompatibleSupports(slot.getSkill(), List.of(support));
        if (compat.isEmpty()) return false;
        slot.getSupports().add(support);
        return true;
    }

    public boolean removeSupportFromSlot(int slotIndex, int supportIndex) {
        if (slotIndex < 0 || slotIndex >= MAX_ACTIVE_SLOTS) return false;
        ActiveSkillSlot slot = activeSlots.get(slotIndex);
        if (supportIndex < 0 || supportIndex >= slot.getSupports().size()) return false;
        slot.getSupports().remove(supportIndex);
        return true;
    }

    public void clearAll() {
        unlockedSkills.clear();
        unlockedSupports.clear();
        for (ActiveSkillSlot slot : activeSlots) {
            slot.setSkill(null);
            slot.getSupports().clear();
        }
    }

    /**
     * Deterministically evaluates progressive Focus allocation across all configured Active Skill slots.
     * Priority order: Slot 0 -> Slot 5, and Support 0 -> Support 4 within each slot.
     * Any support whose progressive cost exceeds remaining Focus stays PRESERVED in config but marked
     * {@code active = false} until Focus increases again!
     */
    public FocusEvaluation evaluateFocus(int availableFocus, List<Integer> progressiveSlotCosts) {
        int safeAvail = Math.max(0, availableFocus);
        int remaining = safeAvail;
        int used = 0;
        int required = 0;
        boolean overBudget = false;
        List<SlotEvaluation> evals = new ArrayList<>(MAX_ACTIVE_SLOTS);
        SkillAndAuraRegistry reg = SkillAndAuraRegistry.getDefault();

        for (int i = 0; i < MAX_ACTIVE_SLOTS; i++) {
            ActiveSkillSlot slot = activeSlots.get(i);
            SkillType st = slot.getSkill();
            List<SupportActivation> acts = new ArrayList<>();
            int slotUsed = 0;
            int slotReq = 0;
            if (st != null) {
                List<SupportGemType> validSupports = reg.filterCompatibleSupports(st, slot.getSupports());
                for (int sIdx = 0; sIdx < validSupports.size() && sIdx < MAX_SUPPORTS_PER_SKILL; sIdx++) {
                    SupportGemType sup = validSupports.get(sIdx);
                    int cost = costForSlot(sIdx, progressiveSlotCosts);
                    required += cost;
                    slotReq += cost;
                    if (cost <= remaining) {
                        remaining -= cost;
                        used += cost;
                        slotUsed += cost;
                        acts.add(new SupportActivation(sup, sIdx, cost, true));
                    } else {
                        overBudget = true;
                        acts.add(new SupportActivation(sup, sIdx, cost, false));
                    }
                }
            }
            evals.add(new SlotEvaluation(i, st, acts, slotUsed, slotReq));
        }

        return new FocusEvaluation(safeAvail, used, required, overBudget, evals);
    }

    public static int costForSlot(int supportIndex, List<Integer> costs) {
        if (costs == null || costs.isEmpty()) {
            int[] fallback = {0, 10, 25, 45, 70};
            return fallback[Math.min(supportIndex, fallback.length - 1)];
        }
        return costs.get(Math.min(supportIndex, costs.size() - 1));
    }

    /** Convenience set of all active SkillTypes available for unlocking at a given character level. */
    public static Set<SkillType> getSkillsAvailableAtLevel(int level, java.util.Map<SkillType, Integer> unlockLevels) {
        Set<SkillType> out = EnumSet.noneOf(SkillType.class);
        for (var e : unlockLevels.entrySet()) {
            if (level >= e.getValue()) out.add(e.getKey());
        }
        return out;
    }
}
