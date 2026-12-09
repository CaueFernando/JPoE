package com.jpoe.service;

import com.jpoe.domain.Area;
import com.jpoe.domain.AreaDefinition;
import com.jpoe.domain.MonsterRarity;
import com.jpoe.game.entity.Enemy;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Service for managing area progression and campaign logic.
 */
@Service
@RequiredArgsConstructor
public class AreaService {
    
    private final ProgressionService progressionService;
    
    private final Map<String, Area> areasById = new LinkedHashMap<>();
    @Getter
    private String currentAreaId = "twilight_strand";
    
    /**
     * Initialize the area service with loaded area definitions.
     */
    @PostConstruct
    public void initialize() {
        areasById.clear();
        // Convert area definitions to runtime areas
        for (AreaDefinition definition : progressionService.getAllAreas()) {
            Area area = Area.builder()
                    .id(definition.getId())
                    .name(definition.getName())
                    .act(definition.getAct())
                    .monsterLevel(definition.getMonsterLevel())
                    .magicChance(definition.getMagicChance())
                    .rareChance(definition.getRareChance())
                    .lootQuantityMultiplier(definition.getLootQuantityMultiplier())
                    .bossName(definition.getBossName())
                    .nextAreaId(definition.getNextAreaId())
                    .visited(false)
                    .cleared(false)
                    .build();
            areasById.put(area.getId(), area);
        }
    }

    public AreaDefinition getCurrentArea() {
        return progressionService.getArea(currentAreaId);
    }

    public void setCurrentAreaId(String areaId) {
        if (areaId != null && progressionService.getArea(areaId) != null) {
            this.currentAreaId = areaId;
            markAreaVisited(areaId);
        }
    }
    
    /**
     * Get an area by its ID.
     */
    public Area getArea(String id) {
        return areasById.get(id);
    }
    
    /**
     * Get all areas in the campaign.
     */
    public Collection<Area> getAllAreas() {
        return Collections.unmodifiableCollection(areasById.values());
    }
    
    /**
     * Mark an area as visited.
     */
    public void markAreaVisited(String areaId) {
        Area area = getArea(areaId);
        if (area != null) {
            area = area.toBuilder().visited(true).build();
            areasById.put(areaId, area);
        }
    }
    
    /**
     * Mark an area as cleared.
     */
    public void markAreaCleared(String areaId) {
        Area area = getArea(areaId);
        if (area != null) {
            area = area.toBuilder().cleared(true).build();
            areasById.put(areaId, area);
        }
    }
    
    /**
     * Check if an area can be entered (visited and not cleared).
     */
    public boolean canEnterArea(String areaId) {
        Area area = getArea(areaId);
        return area != null && (area.isVisited() || !area.isCleared());
    }
    
    /**
     * Get the next area in progression.
     */
    public Area getNextArea(String currentAreaId) {
        Area currentArea = getArea(currentAreaId);
        if (currentArea == null) {
            return null;
        }
        
        String nextAreaId = currentArea.getNextAreaId();
        if (nextAreaId == null || nextAreaId.isEmpty()) {
            return null;
        }
        
        return getArea(nextAreaId);
    }
    
    /**
     * Check if the player can progress to the next area.
     */
    public boolean canProgressToNextArea(String currentAreaId) {
        Area currentArea = getArea(currentAreaId);
        if (currentArea == null) {
            return false;
        }
        
        // An area is cleared when it's visited and all enemies are defeated
        return currentArea.isVisited() && currentArea.isCleared();
    }
    
    /**
     * Progress to the next area in the campaign.
     */
    public Area progressToNextArea(String currentAreaId) {
        if (!canProgressToNextArea(currentAreaId)) {
            return null;
        }
        
        Area nextArea = getNextArea(currentAreaId);
        if (nextArea != null) {
            markAreaVisited(nextArea.getId());
        }
        
        return nextArea;
    }
    
    /**
     * Scale enemy stats based on area monster level and difficulty.
     */
    public void scaleEnemy(Enemy enemy, MonsterRarity rarity, Area area, int partySize, Random rng) {
        if (enemy == null || area == null) return;
        
        // Use the existing progression service to scale enemies
        progressionService.scaleEnemy(enemy, rarity, 
            AreaDefinition.builder()
                .id(area.getId())
                .name(area.getName())
                .act(area.getAct())
                .monsterLevel(area.getMonsterLevel())
                .magicChance(area.getMagicChance())
                .rareChance(area.getRareChance())
                .lootQuantityMultiplier(area.getLootQuantityMultiplier())
                .bossName(area.getBossName())
                .nextAreaId(area.getNextAreaId())
                .build(), 
            partySize, rng);
    }
    
    /**
     * Get the current act based on the area.
     */
    public int getCurrentAct(String areaId) {
        Area area = getArea(areaId);
        return area != null ? area.getAct() : 1;
    }
    
    /**
     * Calculate difficulty multiplier based on monster level and party size.
     */
    public float calculateDifficultyMultiplier(int monsterLevel, int partySize) {
        int clampedParty = Math.max(1, Math.min(4, partySize)); // Assuming max 4 players
        float baseScale = 1f + (monsterLevel - 1) * 0.08f;
        float partyScale = 1f + (clampedParty - 1) * 0.60f; // 60% life bonus per extra player
        return baseScale * partyScale;
    }
}