package com.jpoe.domain;

import com.jpoe.engine.modifier.Modifier;
import com.jpoe.engine.modifier.StatType;

import java.util.ArrayList;
import java.util.List;

/**
 * Pure, non-recursive evaluator for an {@link Item}'s natural implicits, corruption implicit,
 * and explicit Prefix/Suffix modifiers.
 *
 * Architectural Invariants:
 * 1. Original rolled base values on every {@link RolledModifier} are NEVER mutated.
 * 2. {@code PREFIX_MODIFIER_EFFECT} / {@code SUFFIX_MODIFIER_EFFECT} act ONLY on eligible explicit
 *    PREFIX or SUFFIX modifiers of this exact item.
 * 3. Amplification NEVER affects itself, other amplification modifiers, natural implicits,
 *    or corruption implicits (zero recursion).
 */
public final class ItemModifierEvaluator {

    private ItemModifierEvaluator() {}

    public static float getPrefixScale(Item item) {
        if (item == null || item.getNaturalImplicits() == null) return 1.0f;
        float bonus = 0f;
        for (RolledModifier imp : item.getNaturalImplicits()) {
            if (imp != null && imp.stat() == StatType.PREFIX_MODIFIER_EFFECT) {
                bonus += imp.baseValue();
            }
        }
        return Math.max(0f, 1.0f + bonus);
    }

    public static float getSuffixScale(Item item) {
        if (item == null || item.getNaturalImplicits() == null) return 1.0f;
        float bonus = 0f;
        for (RolledModifier imp : item.getNaturalImplicits()) {
            if (imp != null && imp.stat() == StatType.SUFFIX_MODIFIER_EFFECT) {
                bonus += imp.baseValue();
            }
        }
        return Math.max(0f, 1.0f + bonus);
    }

    public static boolean hasAmplification(Item item) {
        return Math.abs(getPrefixScale(item) - 1.0f) > 0.001f
                || Math.abs(getSuffixScale(item) - 1.0f) > 0.001f;
    }

    /**
     * Emits all effective {@link Modifier}s from an Item (base defences, natural implicits,
     * corruption implicit, and dynamically-scaled explicit prefixes/suffixes) into {@code ModifierEngine}.
     */
    public static List<Modifier> evaluateItemModifiers(Item item) {
        if (item == null) return List.of();
        String src = "item:" + (item.getId() != null ? item.getId() : item.getName());
        List<Modifier> out = new ArrayList<>();

        // Base item defences (base Armour, Evasion, Energy Shield, Block)
        if (item.getBonusArmor() > 0f && !item.hasStructuredModifiers()) {
            out.add(Modifier.flat(StatType.ARMOUR, item.getBonusArmor(), src + ":base"));
        } else if (item.getBaseArmour() > 0f) {
            out.add(Modifier.flat(StatType.ARMOUR, item.getBaseArmour(), src + ":base"));
        }
        if (item.getBaseEvasion() > 0f) {
            out.add(Modifier.flat(StatType.EVASION, item.getBaseEvasion(), src + ":base"));
        }
        if (item.getBaseEnergyShield() > 0f) {
            out.add(Modifier.flat(StatType.MAX_ENERGY_SHIELD, item.getBaseEnergyShield(), src + ":base"));
        }
        if (item.getBaseBlockChance() > 0f) {
            out.add(Modifier.flat(StatType.BLOCK_CHANCE, item.getBaseBlockChance(), src + ":base"));
        }
        if (item.getBaseFocus() > 0f) {
            out.add(Modifier.flat(StatType.FOCUS, item.getBaseFocus(), src + ":base_focus"));
        }

        // 1. Natural Implicits (never amplified; skip meta-amplification markers as character stats)
        if (item.getNaturalImplicits() != null) {
            for (RolledModifier imp : item.getNaturalImplicits()) {
                if (imp != null && !imp.stat().isMetaAmplification()) {
                    out.add(imp.toModifier(1.0f, src + ":implicit"));
                }
            }
        }

        // 2. Corruption Implicit (never amplified by prefix/suffix modifiers!)
        if (item.getCorruptionImplicit() != null && !item.getCorruptionImplicit().stat().isMetaAmplification()) {
            out.add(item.getCorruptionImplicit().toModifier(1.0f, src + ":corruption"));
        }

        // 3. Explicit Prefixes & Suffixes (dynamically amplified if base has PREFIX/SUFFIX_MODIFIER_EFFECT!)
        float prefixScale = getPrefixScale(item);
        float suffixScale = getSuffixScale(item);
        if (item.getExplicitModifiers() != null) {
            for (RolledModifier rm : item.getExplicitModifiers()) {
                if (rm == null || rm.stat().isMetaAmplification()) continue;
                float scale = switch (rm.category()) {
                    case PREFIX -> prefixScale;
                    case SUFFIX -> suffixScale;
                    default -> 1.0f;
                };
                out.add(rm.toModifier(scale, src + ":" + rm.affixId()));
            }
        }

        // 4. Socketed Essence Stones (contextual Weapon / Armour / Shield modifiers, never prefix/suffix-amplified)
        if (item.hasSockets()) {
            com.jpoe.service.SocketSystemRegistry sockReg = com.jpoe.service.SocketSystemRegistry.getDefault();
            for (ItemSocket socket : item.getSockets()) {
                Item inserted = socket.getSocketedGem();
                if (inserted != null && inserted.isEssenceStone()) {
                    EssenceStoneDefinition stoneDef = sockReg.getStone(inserted.getEssenceStoneId());
                    if (stoneDef != null) {
                        out.addAll(stoneDef.buildModifiersFor(item, src));
                    }
                }
            }
            // 5. Active Link Resonances on connected socket groups filled with Essence Stones
            for (SocketResonanceDefinition.ActiveResonance activeRes : sockReg.evaluateActiveResonances(item)) {
                out.addAll(activeRes.definition().buildModifiers(src));
            }
        }

        // 6. Backward compatibility for legacy builder items without structured modifiers
        if (!item.hasStructuredModifiers()) {
            if (item.getBonusLife() != 0f) out.add(Modifier.flat(StatType.MAX_LIFE, item.getBonusLife(), src));
            if (item.getBonusMana() != 0f) out.add(Modifier.flat(StatType.MAX_MANA, item.getBonusMana(), src));
            if (item.getFireResistance() != 0f) out.add(Modifier.flat(StatType.FIRE_RESISTANCE, item.getFireResistance(), src));
            if (item.getColdResistance() != 0f) out.add(Modifier.flat(StatType.COLD_RESISTANCE, item.getColdResistance(), src));
            if (item.getLightningResistance() != 0f) out.add(Modifier.flat(StatType.LIGHTNING_RESISTANCE, item.getLightningResistance(), src));
            if (item.getPhysicalDamagePercent() != 0f) out.add(Modifier.increased(StatType.PHYSICAL_DAMAGE, item.getPhysicalDamagePercent(), src));
            if (item.getAttackSpeedBonus() != 0f) out.add(Modifier.increased(StatType.ATTACK_SPEED, item.getAttackSpeedBonus(), src));
            if (item.getCritChanceBonus() != 0f) out.add(Modifier.flat(StatType.CRIT_CHANCE, item.getCritChanceBonus(), src));
            if (item.getBonusFireMax() > 0f) out.add(Modifier.flatRange(StatType.FIRE_DAMAGE, item.getBonusFireMin(), item.getBonusFireMax(), src));
            if (item.getBonusColdMax() > 0f) out.add(Modifier.flatRange(StatType.COLD_DAMAGE, item.getBonusColdMin(), item.getBonusColdMax(), src));
            if (item.getBonusLightningMax() > 0f) out.add(Modifier.flatRange(StatType.LIGHTNING_DAMAGE, item.getBonusLightningMin(), item.getBonusLightningMax(), src));
        }

        return out;
    }

    /** Formats explicit modifier display lines using effective values (and optionally showing base rolls). */
    public static List<String> formatExplicitLines(Item item, boolean showOriginal) {
        if (item == null) return List.of();
        if (item.getExplicitModifiers() == null || item.getExplicitModifiers().isEmpty()) {
            return item.getAffixes() != null ? item.getAffixes() : List.of();
        }
        float pScale = getPrefixScale(item);
        float sScale = getSuffixScale(item);
        List<String> lines = new ArrayList<>(item.getExplicitModifiers().size());
        for (RolledModifier rm : item.getExplicitModifiers()) {
            float scale = switch (rm.category()) {
                case PREFIX -> pScale;
                case SUFFIX -> sScale;
                default -> 1.0f;
            };
            lines.add(rm.formatLine(scale, showOriginal));
        }
        return lines;
    }
}
