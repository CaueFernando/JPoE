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
 * Data-driven Link Resonance activated when a connected group of sockets on an equipped item
 * is completely filled with Essence Stones matching this color pattern (e.g. R-R-R-B = Blood Pact).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SocketResonanceDefinition {
    private String id;
    private String name;
    /** Canonical visual pattern like "R-R-R-B". */
    private String pattern;
    private String description;
    private int redCount;
    private int greenCount;
    private int blueCount;

    @Builder.Default
    private List<ResonanceModSpec> modifiers = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ResonanceModSpec {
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

    public int getLinkCount() {
        return redCount + greenCount + blueCount;
    }

    public boolean matchesCounts(int red, int green, int blue) {
        return this.redCount == red && this.greenCount == green && this.blueCount == blue;
    }

    public List<Modifier> buildModifiers(String sourcePrefix) {
        if (modifiers == null || modifiers.isEmpty()) return List.of();
        List<Modifier> out = new ArrayList<>(modifiers.size());
        for (ResonanceModSpec spec : modifiers) {
            if (spec != null && spec.getStat() != null) {
                out.add(spec.toModifier(sourcePrefix + ":resonance:" + id));
            }
        }
        return out;
    }

    /** Runtime activation record binding a Resonance to a specific connected socket range [startSocket..endSocket]. */
    public record ActiveResonance(SocketResonanceDefinition definition, int startSocket, int endSocket) {
        public String getDisplayHeader() {
            return definition.getName() + " [" + definition.getPattern() + "]";
        }
    }
}
