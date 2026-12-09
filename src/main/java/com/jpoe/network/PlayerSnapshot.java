package com.jpoe.network;

import java.util.List;

/**
 * Compact, graphics-free state snapshot synchronized over LAN (never transmits textures or 3D meshes).
 */
public record PlayerSnapshot(
        String playerId,
        String characterName,
        int level,
        float x,
        float y,
        float facingX,
        float facingY,
        float life,
        float maxLife,
        float mana,
        float maxMana,
        float reservedMana,
        float energyShield,
        float maxEnergyShield,
        String lastSkillUsed,
        List<String> activeAuras,
        boolean connected
) {}
