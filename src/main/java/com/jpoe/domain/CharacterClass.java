package com.jpoe.domain;

import com.jpoe.service.PassiveTreeService;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

/**
 * Playable character classes of J-Path Of Ednaldo (JPoE):
 * - PEDREIRO (Strength — melee brute, life, armour, heavy slams)
 * - SECRETO (Dexterity — assassin, evasion, crits, high speed, chaos/daggers)
 * - MACUMBEIRA (Intelligence — spellcaster, energy shield, mana, elemental/auras)
 */
@Getter
@RequiredArgsConstructor
public enum CharacterClass {
    PEDREIRO(
            "Pedreiro",
            "Força (STR)",
            PassiveTreeService.START_NODE_ID,
            "pedreiro",
            32, 14, 14,
            4f, 2f, 2f,
            "Bruto de Força e vitalidade. Especialista em marretadas, armadura pesada, vida e golpes corpo-a-corpo devastadores."
    ),
    SECRETO(
            "Secreto",
            "Destreza (DEX)",
            PassiveTreeService.SECRETO_START_NODE_ID,
            "secreto",
            14, 32, 14,
            2f, 4f, 2f,
            "Assassino ágil focado em Destreza, evasão, velocidade de ataque, acertos críticos letais e dano de sombras."
    ),
    MACUMBEIRA(
            "Macumbeira",
            "Inteligência (INT)",
            PassiveTreeService.MACUMBEIRA_START_NODE_ID,
            "macumbeira",
            14, 14, 32,
            2f, 2f, 4f,
            "Maga mística focada em Inteligência, magias elementais, Escudo de Energia, alta Mana para Auras e domínio de Focus."
    );

    private final String displayName;
    private final String attributeSubtitle;
    private final String startPassiveNodeId;
    private final String modelKey;
    private final int baseStr;
    private final int baseDex;
    private final int baseInt;
    private final float strPerLevel;
    private final float dexPerLevel;
    private final float intPerLevel;
    private final String description;

    /** Backward-compatible parser mapping legacy "MARAUDER" saves smoothly to PEDREIRO. */
    public static CharacterClass fromSaveName(String raw) {
        if (raw == null || raw.isBlank()) return PEDREIRO;
        String norm = raw.trim().toUpperCase();
        if ("MARAUDER".equals(norm)) return PEDREIRO;
        for (CharacterClass cc : values()) {
            if (cc.name().equals(norm) || cc.displayName.equalsIgnoreCase(raw.trim())) {
                return cc;
            }
        }
        return PEDREIRO;
    }
}
