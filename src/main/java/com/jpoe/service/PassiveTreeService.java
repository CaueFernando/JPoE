package com.jpoe.service;

import com.jpoe.domain.PassiveNode;
import com.jpoe.domain.PassiveNodeType;
import com.jpoe.domain.PassiveTotals;
import com.jpoe.engine.modifier.Modifier;
import com.jpoe.engine.modifier.StatType;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Defines the Marauder Passive Skill Tree graph (Start, Small, Notable, and iconic Keystones)
 * and evaluates node connectivity and aggregated stat bonuses.
 */
@Service
public class PassiveTreeService {

    public static final String START_NODE_ID = "marauder_start";

    private final Map<String, PassiveNode> nodes = new LinkedHashMap<>();

    public PassiveTreeService() {
        buildMarauderTree();
    }

    private void buildMarauderTree() {
        // Center Origin
        add(PassiveNode.builder()
                .id(START_NODE_ID)
                .name("Marauder Origin")
                .type(PassiveNodeType.START)
                .nx(0.00f).ny(0.00f)
                .neighbors(List.of("brut_1", "life_1", "crit_1"))
                .descriptionLines(List.of("Starting node of the Karui Marauder.", "+10 Strength (baseline)"))
                .build());

        // ==================== BRANCH 1: BRUTALITY (North-East) -> Resolute Technique ====================
        add(PassiveNode.builder()
                .id("brut_1")
                .name("Brutal Might")
                .type(PassiveNodeType.SMALL)
                .nx(0.18f).ny(0.22f)
                .neighbors(List.of(START_NODE_ID, "brut_2", "brut_3", "life_1"))
                .physicalDamagePercent(0.12f)
                .descriptionLines(List.of("12% increased Physical Damage"))
                .build());

        add(PassiveNode.builder()
                .id("brut_2")
                .name("Fury")
                .type(PassiveNodeType.SMALL)
                .nx(0.36f).ny(0.12f)
                .neighbors(List.of("brut_1", "brut_notable", "crit_1"))
                .attackSpeedPercent(0.08f)
                .descriptionLines(List.of("8% increased Attack Speed"))
                .build());

        add(PassiveNode.builder()
                .id("brut_3")
                .name("Heavy Hand")
                .type(PassiveNodeType.SMALL)
                .nx(0.24f).ny(0.46f)
                .neighbors(List.of("brut_1", "brut_notable"))
                .physicalDamagePercent(0.14f)
                .bonusArmor(10f)
                .descriptionLines(List.of("14% increased Physical Damage", "+10 Armour"))
                .build());

        add(PassiveNode.builder()
                .id("brut_notable")
                .name("Butchery")
                .type(PassiveNodeType.NOTABLE)
                .nx(0.48f).ny(0.38f)
                .neighbors(List.of("brut_2", "brut_3", "brut_4"))
                .physicalDamagePercent(0.24f)
                .attackSpeedPercent(0.10f)
                .descriptionLines(List.of("24% increased Physical Damage", "10% increased Attack Speed"))
                .build());

        add(PassiveNode.builder()
                .id("brut_4")
                .name("Titanic Impact")
                .type(PassiveNodeType.SMALL)
                .nx(0.66f).ny(0.56f)
                .neighbors(List.of("brut_notable", "keystone_rt"))
                .physicalDamagePercent(0.16f)
                .bonusLife(14f)
                .descriptionLines(List.of("16% increased Physical Damage", "+14 to Maximum Life"))
                .build());

        add(PassiveNode.builder()
                .id("keystone_rt")
                .name("Resolute Technique")
                .type(PassiveNodeType.KEYSTONE)
                .nx(0.82f).ny(0.74f)
                .neighbors(List.of("brut_4"))
                .morePhysicalMultiplier(0.32f)
                .resoluteTechnique(true)
                .descriptionLines(List.of(
                        "32% MORE Physical Damage (guaranteed strikes)",
                        "Never deal Critical Strikes",
                        "\"Strike true, without reliance on luck.\""
                ))
                .build());

        // ==================== BRANCH 2: FORTITUDE (West / North-West) -> Blood Magic ====================
        add(PassiveNode.builder()
                .id("life_1")
                .name("Toughness")
                .type(PassiveNodeType.SMALL)
                .nx(-0.22f).ny(0.16f)
                .neighbors(List.of(START_NODE_ID, "life_2", "life_3", "brut_1"))
                .bonusLife(20f)
                .descriptionLines(List.of("+20 to Maximum Life"))
                .build());

        add(PassiveNode.builder()
                .id("life_2")
                .name("Stone Skin")
                .type(PassiveNodeType.SMALL)
                .nx(-0.34f).ny(0.42f)
                .neighbors(List.of("life_1", "life_notable"))
                .bonusArmor(22f)
                .bonusLifeRegen(1.5f)
                .descriptionLines(List.of("+22 Armour", "+1.5 Life Regenerated per second"))
                .build());

        add(PassiveNode.builder()
                .id("life_3")
                .name("Vigour")
                .type(PassiveNodeType.SMALL)
                .nx(-0.36f).ny(-0.12f)
                .neighbors(List.of("life_1", "life_notable", "crit_3"))
                .bonusLife(24f)
                .bonusLifeRegen(1.2f)
                .descriptionLines(List.of("+24 to Maximum Life", "+1.2 Life Regenerated per second"))
                .build());

        add(PassiveNode.builder()
                .id("life_notable")
                .name("Heart of the Warrior")
                .type(PassiveNodeType.NOTABLE)
                .nx(-0.56f).ny(0.20f)
                .neighbors(List.of("life_2", "life_3", "life_4"))
                .bonusLife(36f)
                .lifePercent(0.15f)
                .bonusLifeRegen(2.0f)
                .descriptionLines(List.of(
                        "+36 to Maximum Life",
                        "15% increased Maximum Life",
                        "+2.0 Life Regenerated per second"
                ))
                .build());

        add(PassiveNode.builder()
                .id("life_4")
                .name("Juggernaut Plate")
                .type(PassiveNodeType.SMALL)
                .nx(-0.72f).ny(0.44f)
                .neighbors(List.of("life_notable", "keystone_bm"))
                .bonusArmor(28f)
                .bonusLife(20f)
                .descriptionLines(List.of("+28 Armour", "+20 to Maximum Life"))
                .build());

        add(PassiveNode.builder()
                .id("keystone_bm")
                .name("Blood Magic")
                .type(PassiveNodeType.KEYSTONE)
                .nx(-0.84f).ny(0.68f)
                .neighbors(List.of("life_4"))
                .lifePercent(0.40f)
                .bloodMagic(true)
                .descriptionLines(List.of(
                        "Removes all Mana",
                        "Skills spend Life instead of Mana",
                        "40% increased Maximum Life"
                ))
                .build());

        // ==================== BRANCH 3: FEROCITY & LEECH (South) -> Vaal Pact ====================
        add(PassiveNode.builder()
                .id("crit_1")
                .name("Precision")
                .type(PassiveNodeType.SMALL)
                .nx(0.14f).ny(-0.24f)
                .neighbors(List.of(START_NODE_ID, "crit_2", "crit_3", "brut_2"))
                .critChanceBonus(0.06f)
                .moveSpeedPercent(0.08f)
                .descriptionLines(List.of("+6% to Critical Strike Chance", "8% increased Movement Speed"))
                .build());

        add(PassiveNode.builder()
                .id("crit_2")
                .name("Cruelty")
                .type(PassiveNodeType.SMALL)
                .nx(0.38f).ny(-0.36f)
                .neighbors(List.of("crit_1", "crit_notable"))
                .critMultiplierBonus(0.28f)
                .physicalDamagePercent(0.08f)
                .descriptionLines(List.of("+28% to Critical Strike Multiplier", "8% increased Physical Damage"))
                .build());

        add(PassiveNode.builder()
                .id("crit_3")
                .name("Fleetfoot")
                .type(PassiveNodeType.SMALL)
                .nx(-0.12f).ny(-0.44f)
                .neighbors(List.of("crit_1", "crit_notable", "life_3"))
                .moveSpeedPercent(0.12f)
                .attackSpeedPercent(0.08f)
                .descriptionLines(List.of("12% increased Movement Speed", "8% increased Attack Speed"))
                .build());

        add(PassiveNode.builder()
                .id("crit_notable")
                .name("Executioner")
                .type(PassiveNodeType.NOTABLE)
                .nx(0.18f).ny(-0.62f)
                .neighbors(List.of("crit_2", "crit_3", "crit_4"))
                .critChanceBonus(0.10f)
                .critMultiplierBonus(0.35f)
                .physicalDamagePercent(0.14f)
                .descriptionLines(List.of(
                        "+10% to Critical Strike Chance",
                        "+35% to Critical Strike Multiplier",
                        "14% increased Physical Damage"
                ))
                .build());

        add(PassiveNode.builder()
                .id("crit_4")
                .name("Blood Drinker")
                .type(PassiveNodeType.SMALL)
                .nx(0.48f).ny(-0.70f)
                .neighbors(List.of("crit_notable", "keystone_vp"))
                .lifeLeechPercent(0.05f)
                .bonusLife(16f)
                .descriptionLines(List.of("5% of Melee Damage Leeched as Life", "+16 to Maximum Life"))
                .build());

        add(PassiveNode.builder()
                .id("keystone_vp")
                .name("Vaal Pact")
                .type(PassiveNodeType.KEYSTONE)
                .nx(0.76f).ny(-0.74f)
                .neighbors(List.of("crit_4"))
                .lifeLeechPercent(0.12f)
                .attackSpeedPercent(0.15f)
                .vaalPact(true)
                .descriptionLines(List.of(
                        "12% of Melee Damage Leeched as Life",
                        "15% increased Attack Speed",
                        "Life Regeneration has no effect"
                ))
                .build());
    }

    private void add(PassiveNode node) {
        nodes.put(node.getId(), node);
    }

    public Collection<PassiveNode> getAllNodes() {
        return nodes.values();
    }

    public PassiveNode getNode(String id) {
        return nodes.get(id);
    }

    public boolean canAllocate(String nodeId, Set<String> allocatedIds, int unspentPoints) {
        if (unspentPoints <= 0 || allocatedIds.contains(nodeId)) {
            return false;
        }
        PassiveNode node = nodes.get(nodeId);
        if (node == null) return false;
        for (String neighbor : node.getNeighbors()) {
            if (allocatedIds.contains(neighbor)) {
                return true;
            }
        }
        return false;
    }

    public PassiveTotals computeTotals(Set<String> allocatedIds) {
        float bonusLife = 0f, lifePct = 0f, bonusMana = 0f, bonusArmor = 0f, bonusLifeRegen = 0f;
        float physPct = 0f, morePhys = 0f, ias = 0f, ms = 0f;
        float critChance = 0f, critMult = 0f, leech = 0f;
        boolean rt = false, bm = false, vp = false;

        List<Modifier> collectedMods = new ArrayList<>();

        for (String id : allocatedIds) {
            PassiveNode n = nodes.get(id);
            if (n == null) continue;
            List<Modifier> nodeMods = n.toModifiers();
            collectedMods.addAll(nodeMods);

            bonusLife += n.getBonusLife();
            lifePct += n.getLifePercent();
            bonusMana += n.getBonusMana();
            bonusArmor += n.getBonusArmor();
            bonusLifeRegen += n.getBonusLifeRegen();
            physPct += n.getPhysicalDamagePercent();
            morePhys += n.getMorePhysicalMultiplier();
            ias += n.getAttackSpeedPercent();
            ms += n.getMoveSpeedPercent();
            critChance += n.getCritChanceBonus();
            critMult += n.getCritMultiplierBonus();
            leech += n.getLifeLeechPercent();
            rt |= n.isResoluteTechnique();
            bm |= n.isBloodMagic();
            vp |= n.isVaalPact();
            for (Modifier m : nodeMods) {
                if (m.stat() == StatType.RESOLUTE_TECHNIQUE) rt = true;
                if (m.stat() == StatType.BLOOD_MAGIC) bm = true;
                if (m.stat() == StatType.VAAL_PACT) vp = true;
            }
        }

        return new PassiveTotals(
                bonusLife, lifePct, bonusMana, bonusArmor, bonusLifeRegen,
                physPct, morePhys, ias, ms, critChance, critMult, leech,
                rt, bm, vp, List.copyOf(collectedMods)
        );
    }
}
