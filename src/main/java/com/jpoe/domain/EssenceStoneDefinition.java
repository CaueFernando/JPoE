package com.jpoe.domain;

import com.jpoe.engine.modifier.Modifier;
import com.jpoe.engine.modifier.ModifierOp;
import com.jpoe.engine.modifier.StatType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Data-driven definition of an Essence Stone socketable into matching colored gear sockets.
 * Its granted modifiers vary contextually depending on the host item slot (Weapon vs Armour vs Shield).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EssenceStoneDefinition {
    private String id;
    private String name;
    private GemColor color;
    private String iconKey;
    private String lore;

    @Builder.Default
    private List<StoneModSpec> weaponModifiers = new ArrayList<>();
    @Builder.Default
    private List<StoneModSpec> armourModifiers = new ArrayList<>();
    @Builder.Default
    private List<StoneModSpec> shieldModifiers = new ArrayList<>();

    public enum HostContext {
        WEAPON,
        SHIELD,
        ARMOUR
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class StoneModSpec {
        private StatType stat;
        private ModifierOp op;
        private float value;
        private float maxValue;
        private String label;

        public Modifier toModifier(String source) {
            ModifierOp effectiveOp = op != null ? op : ModifierOp.FLAT;
            if (maxValue > value && effectiveOp == ModifierOp.FLAT) {
                return Modifier.flatRange(stat, value, maxValue, source);
            }
            return new Modifier(stat, effectiveOp, value, 0f, 0f,
                    com.jpoe.engine.modifier.ModifierCondition.ALWAYS, Set.of(), source);
        }
    }

    public static HostContext resolveHostContext(Item hostItem) {
        if (hostItem == null) return HostContext.ARMOUR;
        ItemCategory cat = hostItem.resolveCategory();
        if (cat == ItemCategory.SHIELD) return HostContext.SHIELD;
        if (cat != null && cat.isWeapon()) return HostContext.WEAPON;
        if (hostItem.getType() == ItemType.WEAPON) return HostContext.WEAPON;
        return HostContext.ARMOUR;
    }

    public List<StoneModSpec> getSpecsFor(HostContext context) {
        return switch (context) {
            case WEAPON -> weaponModifiers != null ? weaponModifiers : List.of();
            case SHIELD -> shieldModifiers != null ? shieldModifiers : List.of();
            case ARMOUR -> armourModifiers != null ? armourModifiers : List.of();
        };
    }

    public List<Modifier> buildModifiersFor(Item hostItem, String sourcePrefix) {
        HostContext ctx = resolveHostContext(hostItem);
        List<StoneModSpec> specs = getSpecsFor(ctx);
        if (specs.isEmpty()) return List.of();
        List<Modifier> out = new ArrayList<>(specs.size());
        for (StoneModSpec spec : specs) {
            if (spec != null && spec.getStat() != null) {
                out.add(spec.toModifier(sourcePrefix + ":stone:" + id));
            }
        }
        return out;
    }

    public String formatContextSummary(HostContext ctx) {
        List<StoneModSpec> specs = getSpecsFor(ctx);
        if (specs.isEmpty()) return "No effect";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < specs.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(specs.get(i).getLabel());
        }
        return sb.toString();
    }
}
