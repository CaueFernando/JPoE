package com.jpoe;

import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.GemColor;
import com.jpoe.domain.Item;
import com.jpoe.domain.ItemSocket;
import com.jpoe.domain.SkillSheetStats;
import com.jpoe.domain.SkillType;
import com.jpoe.domain.SupportGemType;
import com.jpoe.engine.modifier.Modifier;
import com.jpoe.engine.modifier.ModifierCondition;
import com.jpoe.engine.modifier.StatType;
import com.jpoe.game.entity.Player;
import com.jpoe.service.CombatService;
import com.jpoe.service.LootService;
import com.jpoe.service.SkillAndAuraRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.support.DependencyInjectionTestExecutionListener;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@TestExecutionListeners(listeners = DependencyInjectionTestExecutionListener.class)
class SkillTagsAndAuraTest {

    @Autowired
    private GameBalanceProperties balance;

    @Autowired
    private LootService lootService;

    @Autowired
    private CombatService combatService;

    @Autowired
    private SkillAndAuraRegistry registry;

    @Test
    void tagBasedSupportCompatibilityFiltersCleanlyAndEvaluatesThroughModifierEngine() {
        Player player = new Player(balance, lootService.createStarterClub(), 0f, 0f);
        Item armor = lootService.createStarterTunic();
        // Give armor 4 linked R-G-B-B sockets to test mixed tag compatibility!
        armor.setSockets(List.of(
                new ItemSocket(GemColor.BLUE, lootService.createSkillGem(SkillType.FIREBOLT), true),
                new ItemSocket(GemColor.RED, lootService.createSupportGem(SupportGemType.MELEE_PHYSICAL_DAMAGE), true),
                new ItemSocket(GemColor.GREEN, lootService.createSupportGem(SupportGemType.MULTIPLE_PROJECTILES), true),
                new ItemSocket(GemColor.GREEN, lootService.createSupportGem(SupportGemType.VOID_MANIPULATION), false)
        ));
        player.setEquippedArmor(armor);

        // Melee Physical Damage MUST NOT apply to Firebolt (Spell/Projectile); Multiple Projectiles & Void Manipulation DO!
        var fbSummary = player.getSupportSummary(SkillType.FIREBOLT);
        assertFalse(fbSummary.supports().contains(SupportGemType.MELEE_PHYSICAL_DAMAGE));
        assertTrue(fbSummary.supports().contains(SupportGemType.MULTIPLE_PROJECTILES));
        assertTrue(fbSummary.supports().contains(SupportGemType.VOID_MANIPULATION));

        // Multiple Projectiles increases Firebolt projectile count from 1 -> 3!
        assertEquals(3, player.getProjectileCount(SkillType.FIREBOLT));

        // Void Manipulation grants extra Chaos Damage via ModifierEngine!
        SkillSheetStats fbStats = combatService.computeSkillStats(player, SkillType.FIREBOLT);
        assertTrue(fbStats.chaosMax() > 3f, "Expected Chaos damage from Void Manipulation Support");

        // Faster Casting does NOT support Heavy Strike (Attack), and Multiple Projectiles does NOT support Cleave (Melee)
        assertFalse(registry.getSupport(SupportGemType.FASTER_CASTING).isCompatibleWith(SkillType.HEAVY_STRIKE.getTags()));
        assertTrue(registry.getSupport(SupportGemType.FASTER_CASTING).isCompatibleWith(SkillType.FIREBOLT.getTags()));
        assertFalse(registry.getSupport(SupportGemType.MULTIPLE_PROJECTILES).isCompatibleWith(SkillType.CLEAVE.getTags()));
    }

    @Test
    void flatManaReservationAurasScaleWithAuraEffectAndReleaseCleanlyOnToggleOff() {
        Player player = new Player(balance, lootService.createStarterClub(), 0f, 0f);
        // Set exact total mana to 500 via flat external modifier
        float baseMana = player.getMaxMana();
        player.getExternalModifiers().add(Modifier.flat(StatType.MAX_MANA, 500f - baseMana, "test:mana_pool"));
        // Add conditional modifier: +40% Increased Armour while an Aura is active!
        player.getExternalModifiers().add(Modifier.increased(StatType.ARMOUR, 0.40f, ModifierCondition.WITH_ACTIVE_AURA, "test:cond_aura"));
        player.setMana(player.getMaxMana());

        assertEquals(500f, player.getMaxMana(), 0.5f);
        assertEquals(0f, player.getReservedMana(), 0.01f);
        assertEquals(500f, player.getAvailableMaxMana(), 0.5f);
        float baseArmor = player.getTotalArmor();

        // Activate Determination (100 flat mana) + Purity of Elements (130 flat mana) + Hatred (120 flat mana) = 350 reserved!
        assertTrue(player.activateAura("determination"));
        assertEquals(100f, player.getReservedMana(), 0.01f);
        assertEquals(400f, player.getAvailableMaxMana(), 0.5f);
        assertTrue(player.getTotalArmor() > baseArmor + 240f);

        assertTrue(player.activateAura("purity_of_elements"));
        assertTrue(player.activateAura("hatred"));
        assertEquals(350f, player.getReservedMana(), 0.01f);
        assertEquals(150f, player.getAvailableMaxMana(), 0.5f);
        assertEquals(28f, player.getFireResistance(), 0.1f);

        // Activate Wrath (110 flat mana) -> fits (350 + 110 = 460 <= 500, leaves 40 mana)
        assertTrue(player.activateAura("wrath"));
        assertEquals(460f, player.getReservedMana(), 0.01f);
        assertEquals(40f, player.getAvailableMaxMana(), 0.5f);

        // Activate Anger (110 flat mana) -> MUST FAIL (40 available < 110 flat cost!)
        assertFalse(player.activateAura("anger"));
        assertEquals(460f, player.getReservedMana(), 0.01f);

        // Aura Effect (+50%) scales Purity of Elements (+28% -> +42% All Res) & LAN party bundle radius scales with Aura Area!
        player.getExternalModifiers().add(Modifier.increased(StatType.AURA_EFFECT, 0.50f, "test:aura_eff"));
        player.getExternalModifiers().add(Modifier.increased(StatType.AURA_AREA, 0.50f, "test:aura_aoe"));
        assertEquals(42f, player.getFireResistance(), 0.2f);

        var bundles = registry.buildShareableAuraBundles("host_1", player.getActiveAuraIds(),
                player.getAuraEffectMultiplier(), player.getAuraAreaMultiplier());
        assertEquals(4, bundles.size());
        assertEquals(540f, bundles.get(0).effectiveRadius(), 0.5f); // 360 * 1.5

        // Deactivating ALL auras removes modifiers & restores 500 available mana cleanly!
        assertTrue(player.deactivateAura("determination"));
        assertTrue(player.deactivateAura("purity_of_elements"));
        assertTrue(player.deactivateAura("hatred"));
        assertTrue(player.deactivateAura("wrath"));
        assertEquals(0f, player.getReservedMana(), 0.01f);
        assertEquals(500f, player.getAvailableMaxMana(), 0.5f);
        assertEquals(0f, player.getFireResistance(), 0.01f);
        assertEquals(baseArmor, player.getTotalArmor(), 0.1f);
    }
}
