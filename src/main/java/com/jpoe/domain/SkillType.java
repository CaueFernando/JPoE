package com.jpoe.domain;

import com.jpoe.service.SkillAndAuraRegistry;
import lombok.Getter;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Canonical Active Skill identifiers (21 Codex Skills across STR / DEX / INT + 2 innate utility bindings).
 * Live titles, descriptions, tags, class inclinations, unlock levels, and combat tuning are loaded dynamically
 * from individual JSON configs under {@code src/main/resources/data/skills/<id>.json}.
 */
public enum SkillType {
    // ==================== FORÇA / STRENGTH (PEDREIRO) ====================
    HEAVY_STRIKE("Heavy Strike", "LMB", GemColor.RED, true, false, false,
            "Golpe brutal focado em alvo único com alto dano físico e forte empurrão.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.PHYSICAL)),
    CLEAVE("Cleave", "RMB", GemColor.RED, true, false, false,
            "Golpeia em um arco amplo à frente, fatiando todos os inimigos no caminho.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.AREA, SkillTag.PHYSICAL)),
    CHARGE("Charge", "Q", GemColor.RED, true, false, true,
            "Avança em investida furiosa contra o cursor, atropelando e atordoando inimigos no trajeto.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.MOVEMENT, SkillTag.AREA, SkillTag.PHYSICAL)),
    GROUND_SLAM("Ground Slam", "W", GemColor.RED, true, false, false,
            "Estilhaça o solo em um cone frontal, esmagando e atordoando todos os inimigos à frente.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.AREA, SkillTag.PHYSICAL)),
    LEAP_SLAM("Leap Slam", "Q", GemColor.RED, true, false, true,
            "Salta pelo ar e desaba esmagando o chão, causando dano físico em área ao aterrissar.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.AREA, SkillTag.MOVEMENT, SkillTag.PHYSICAL)),
    SWEEP("Sweep", "E", GemColor.RED, true, false, false,
            "Gira a arma em um golpe circular completo de 360 graus, repelindo e retalhando todos ao redor.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.AREA, SkillTag.PHYSICAL)),
    BONESHATTER("Boneshatter", "R", GemColor.RED, true, false, false,
            "Golpe esmagador concentrado que atordoa o alvo e detona uma onda de choque física em área.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.AREA, SkillTag.PHYSICAL, SkillTag.DURATION)),

    // ==================== DESTREZA / DEXTERITY (SECRETO) ====================
    DASH("Dash", "Q", GemColor.GREEN, true, false, true,
            "Desliza velozmente nas sombras em direção ao cursor para esquivar de golpes.",
            EnumSet.of(SkillTag.SPELL, SkillTag.MOVEMENT, SkillTag.DURATION)),
    DOUBLE_STRIKE("Double Strike", "LMB", GemColor.GREEN, true, false, false,
            "Desfere dois cortes ultrarrápidos em sequência contra o alvo com bônus de crítico.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.PHYSICAL)),
    REAVE("Reave", "RMB", GemColor.GREEN, true, false, false,
            "Libera uma lâmina de vento cortante em leque largo à frente, alcançando grupos de inimigos.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.AREA, SkillTag.PHYSICAL)),
    POISON_STRIKE("Poison Strike", "W", GemColor.GREEN, true, false, false,
            "Estocada letal que converte dano físico em Caos e deixa uma poça corrosiva envenenando a área.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.CHAOS, SkillTag.DURATION)),
    WILD_STRIKE("Wild Strike", "E", GemColor.GREEN, true, false, false,
            "Converte 100% do golpe em Fogo, Gelo ou Raio aleatoriamente com efeito elemental explosivo.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.AREA, SkillTag.FIRE, SkillTag.COLD, SkillTag.LIGHTNING)),
    FLICKER_STRIKE("Flicker Strike", "R", GemColor.GREEN, true, false, true,
            "Rasga o espaço e teleporta instantaneamente até um inimigo próximo com golpe crítico fulminante.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.MOVEMENT, SkillTag.PHYSICAL)),
    CYCLONE("Cyclone", "RMB", GemColor.GREEN, true, false, true,
            "Gira em redemoinho contínuo enquanto avança até o cursor, acertando múltiplos cortes em 360 graus.",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.AREA, SkillTag.MOVEMENT, SkillTag.CHANNELING, SkillTag.PHYSICAL)),

    // ==================== INTELIGÊNCIA / INTELLIGENCE (MACUMBEIRA) ====================
    FIREBOLT("Fire Bolt", "LMB", GemColor.BLUE, true, true, false,
            "Dispara uma esfera flamejante que explode ao atingir o alvo, incinerando inimigos próximos.",
            EnumSet.of(SkillTag.SPELL, SkillTag.PROJECTILE, SkillTag.AREA, SkillTag.FIRE)),
    FROSTBOLT("Frost Bolt", "RMB", GemColor.BLUE, true, true, false,
            "Lança uma lança de gelo perfurante que atravessa inimigos causando dano de Gelo e lentidão.",
            EnumSet.of(SkillTag.SPELL, SkillTag.PROJECTILE, SkillTag.COLD)),
    SPARKS("Sparks", "Q", GemColor.BLUE, true, true, false,
            "Libera um leque errático de centelhas elétricas que ricocheteiam eletrocutando inimigos.",
            EnumSet.of(SkillTag.SPELL, SkillTag.PROJECTILE, SkillTag.LIGHTNING, SkillTag.DURATION)),
    ICE_NOVA("Ice Nova", "W", GemColor.BLUE, true, true, false,
            "Detona uma nova radial de cristais de gelo em 360 graus ao redor do conjurador.",
            EnumSet.of(SkillTag.SPELL, SkillTag.AREA, SkillTag.COLD)),
    SHOCK_NOVA("Shock Nova", "E", GemColor.BLUE, true, true, false,
            "Expande um anel de relâmpagos de 360 graus com dano amplificado na borda externa.",
            EnumSet.of(SkillTag.SPELL, SkillTag.AREA, SkillTag.LIGHTNING)),
    CHAIN_LIGHTNING("Chain Lightning", "R", GemColor.BLUE, true, true, false,
            "Fulmina um inimigo com um raio instantâneo que salta em cadeia através de múltiplos alvos.",
            EnumSet.of(SkillTag.SPELL, SkillTag.LIGHTNING)),
    CHAOS_BOLT("Chaos Bolt", "R", GemColor.BLUE, true, true, false,
            "Dispara um orbe sombrio de energia do Caos que perfura inimigos e ignora Escudo de Energia.",
            EnumSet.of(SkillTag.SPELL, SkillTag.PROJECTILE, SkillTag.CHAOS, SkillTag.DURATION)),

    // ==================== INNATE UTILITY ====================
    BASIC_ATTACK("Basic Attack", "LMB", GemColor.RED, false, false, false,
            "Ataque padrão da arma equipada (sempre disponível).",
            EnumSet.of(SkillTag.ATTACK, SkillTag.MELEE, SkillTag.PHYSICAL)),
    MOVE_ONLY("Move Only", "LMB", GemColor.GREEN, false, false, true,
            "Caminha sem atacar inimigos acidentalmente.",
            EnumSet.of(SkillTag.MOVEMENT));

    private final String defaultDisplayName;
    @Getter private final String hotkey;
    @Getter private final GemColor gemColor;
    @Getter private final boolean requiresGem;
    @Getter private final boolean spell;
    @Getter private final boolean mobility;
    private final String defaultDescription;
    private final Set<SkillTag> defaultTags;

    SkillType(String displayName, String hotkey, GemColor gemColor, boolean requiresGem,
              boolean spell, boolean mobility, String description, EnumSet<SkillTag> tags) {
        this.defaultDisplayName = displayName;
        this.hotkey = hotkey;
        this.gemColor = gemColor;
        this.requiresGem = requiresGem;
        this.spell = spell;
        this.mobility = mobility;
        this.defaultDescription = description;
        this.defaultTags = Collections.unmodifiableSet(tags);
    }

    public String getDisplayName() {
        SkillDefinition def = SkillAndAuraRegistry.getDefaultIfInitialized() != null
                ? SkillAndAuraRegistry.getDefaultIfInitialized().getSkill(this) : null;
        return (def != null && def.getName() != null && !def.getName().isBlank()) ? def.getName() : defaultDisplayName;
    }

    public String getDescription() {
        SkillDefinition def = SkillAndAuraRegistry.getDefaultIfInitialized() != null
                ? SkillAndAuraRegistry.getDefaultIfInitialized().getSkill(this) : null;
        return (def != null && def.getDescription() != null && !def.getDescription().isBlank()) ? def.getDescription() : defaultDescription;
    }

    public Set<SkillTag> getTags() {
        SkillDefinition def = SkillAndAuraRegistry.getDefaultIfInitialized() != null
                ? SkillAndAuraRegistry.getDefaultIfInitialized().getSkill(this) : null;
        return (def != null && def.getTags() != null && !def.getTags().isEmpty()) ? def.getTags() : defaultTags;
    }

    public boolean hasTag(SkillTag tag) {
        return getTags().contains(tag);
    }

    public boolean isCombatSkill() {
        return this != MOVE_ONLY;
    }

    public boolean isMeleeSkill() {
        return getTags().contains(SkillTag.MELEE);
    }
}
