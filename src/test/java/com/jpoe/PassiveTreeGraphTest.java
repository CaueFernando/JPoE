package com.jpoe;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.engine.modifier.Modifier;
import com.jpoe.engine.modifier.StatType;
import com.jpoe.game.entity.Player;
import com.jpoe.service.LootService;
import com.jpoe.service.PassiveTreeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class)
class PassiveTreeGraphTest {

    @Autowired
    private PassiveTreeService passiveTreeService;

    @Autowired
    private GameBalanceProperties balance;

    @Autowired
    private LootService lootService;

    @Test
    void passiveTreeHasAtLeast600ReachableAllocatableNodesAcrossDiverseClusters() {
        PassiveTreeService.ValidationReport report = passiveTreeService.validateGraph();
        assertTrue(report.valid(), "Graph validation errors: " + report.errors());
        assertTrue(report.allocatableNodes() >= 600, "Expected >= 600 allocatable nodes, got " + report.allocatableNodes());
        assertEquals(report.totalNodes(), report.reachableNodes(), "Every node must be reachable from marauder_start");
        assertTrue(report.keystoneCount() >= 12, "Expected >= 12 Keystones, got " + report.keystoneCount());
        assertTrue(report.notableCount() >= 70, "Expected >= 70 Notables, got " + report.notableCount());
        assertTrue(passiveTreeService.getClusterNames().size() >= 30, "Expected >= 30 thematic clusters");
    }

    @Test
    void pathAllocationToOuterKeystonesIntegratesWithModifierEngine() {
        Player player = new Player(balance, lootService.createStarterClub(), 0f, 0f);
        player.getExternalModifiers().add(Modifier.flat(StatType.MAX_ENERGY_SHIELD, 100f, "test:es_gear"));

        // Path from marauder_start to outer Aura Sovereign keystone
        List<String> auraPath = passiveTreeService.findShortestPath(PassiveTreeService.START_NODE_ID, "keystone_aura_sov");
        assertTrue(auraPath.size() >= 5, "Expected real progression path to outer keystone");

        float manaBefore = player.getMaxMana();
        float auraEffBefore = player.getAuraEffectMultiplier();
        for (int i = 1; i < auraPath.size(); i++) {
            player.grantBonusPassivePoint();
            assertTrue(player.allocatePassive(auraPath.get(i), passiveTreeService),
                    "Failed allocating path node: " + auraPath.get(i));
        }

        assertTrue(player.hasKeystone(StatType.AURA_SOVEREIGN));
        assertTrue(player.getMaxMana() >= manaBefore + 140f);
        assertTrue(player.getAuraEffectMultiplier() >= auraEffBefore + 0.34f);

        // Full respec returns points and clears keystone, then path to Chaos Inoculation!
        assertTrue(player.respecAllPassives(passiveTreeService));
        assertFalse(player.hasKeystone(StatType.AURA_SOVEREIGN));

        List<String> ciPath = passiveTreeService.findShortestPath(PassiveTreeService.START_NODE_ID, "keystone_ci");
        assertFalse(ciPath.isEmpty());
        for (int i = 1; i < ciPath.size(); i++) {
            if (player.getUnspentPassivePoints() <= 0) player.grantBonusPassivePoint();
            assertTrue(player.allocatePassive(ciPath.get(i), passiveTreeService));
        }
        assertTrue(player.hasKeystone(StatType.CHAOS_INOCULATION));
        assertEquals(1f, player.getMaxLife(), 0.001f);
        assertEquals(100f, player.getChaosResistance(), 0.001f);
        assertTrue(player.getMaxEnergyShield() >= 130f);
    }
}
