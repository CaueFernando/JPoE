package com.jpoe.domain;

import java.time.Instant;

public record RunRecord(
        String timestamp,
        boolean victory,
        float durationSeconds,
        int kills,
        int playerLevel,
        int damageDealt
) {
    public static RunRecord of(boolean victory, float durationSeconds, int kills, int playerLevel, int damageDealt) {
        return new RunRecord(Instant.now().toString(), victory, durationSeconds, kills, playerLevel, damageDealt);
    }
}
