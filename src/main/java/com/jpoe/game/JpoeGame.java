package com.jpoe.game;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Screen;
import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.CharacterClass;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.game.entity.Player;
import com.jpoe.game.screen.TitleScreen;
import com.jpoe.game.screen.TwilightStrand3DScreen;
import com.jpoe.game.screen.TwilightStrandScreen;
import com.jpoe.service.AreaService;
import com.jpoe.service.CharacterSaveService;
import com.jpoe.service.CombatService;
import com.jpoe.service.LootService;
import com.jpoe.service.PassiveTreeService;
import com.jpoe.service.ProgressionService;
import com.jpoe.service.RunHistoryService;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Getter
@Component
@RequiredArgsConstructor
public class JpoeGame extends Game {

    private final GameBalanceProperties balance;
    private final CombatService combatService;
    private final LootService lootService;
    private final PassiveTreeService passiveTreeService;
    private final RunHistoryService runHistoryService;
    private final AreaService areaService;
    private final ProgressionService progressionService;
    private final CharacterSaveService characterSaveService;

    private GameAssets assets;
    private String activeCharacterId;
    private String activeCharacterName = "Marauder";
    private CharacterClass activeCharacterClass = CharacterClass.MARAUDER;
    private Set<String> activeUnlockedAreas = new LinkedHashSet<>(Set.of("twilight_strand"));

    @Override
    public void create() {
        assets = new GameAssets();
        assets.load();
        setScreen(new TitleScreen(this));
    }

    public void startTwilightStrand() {
        switchScreen(new TwilightStrandScreen(this));
    }

    public void startTwilightStrand3D() {
        startNewCharacter3D("Marauder");
    }

    public void startNewCharacter3D(String characterName) {
        String cleanName = (characterName == null || characterName.isBlank()) ? "Marauder" : characterName.trim();
        this.activeCharacterId = cleanName.toLowerCase().replaceAll("[^a-z0-9]+", "_") + "_" + UUID.randomUUID().toString().substring(0, 6);
        this.activeCharacterName = cleanName;
        this.activeCharacterClass = CharacterClass.MARAUDER;
        this.activeUnlockedAreas = new LinkedHashSet<>(Set.of("twilight_strand"));
        areaService.setCurrentAreaId("twilight_strand");
        switchScreen(new TwilightStrand3DScreen(this, null));
    }

    public void loadAndStartCharacter3D(String characterId) {
        Optional<CharacterSaveService.LoadedCharacter> loadedOpt = characterSaveService.loadCharacter(characterId);
        if (loadedOpt.isPresent()) {
            CharacterSaveService.LoadedCharacter lc = loadedOpt.get();
            this.activeCharacterId = lc.characterId();
            this.activeCharacterName = lc.name();
            this.activeCharacterClass = lc.characterClass();
            this.activeUnlockedAreas = new LinkedHashSet<>(lc.unlockedAreas());
            if (this.activeUnlockedAreas.isEmpty()) this.activeUnlockedAreas.add("twilight_strand");
            areaService.setCurrentAreaId(lc.currentAreaId());
            switchScreen(new TwilightStrand3DScreen(this, lc));
        } else {
            startNewCharacter3D("Marauder");
        }
    }

    public boolean saveActiveCharacter(Player player, String currentAreaId) {
        if (player == null || activeCharacterId == null || activeCharacterId.isBlank()) return false;
        try {
            if (currentAreaId != null && !currentAreaId.isBlank()) {
                activeUnlockedAreas.add(currentAreaId);
            }
            characterSaveService.saveCharacter(activeCharacterId, activeCharacterName, activeCharacterClass,
                    currentAreaId != null ? currentAreaId : areaService.getCurrentAreaId(),
                    activeUnlockedAreas, player);
            return true;
        } catch (Exception e) {
            log.warn("Failed to save character {}: {}", activeCharacterId, e.getMessage());
            return false;
        }
    }

    public void returnToTitle() {
        switchScreen(new TitleScreen(this));
    }

    private void switchScreen(Screen next) {
        Screen prev = getScreen();
        setScreen(next);
        if (prev != null) {
            prev.dispose();
        }
    }

    @Override
    public void dispose() {
        Screen cur = getScreen();
        if (cur != null) {
            cur.dispose();
        }
        if (assets != null) {
            assets.dispose();
        }
    }

    public AreaService getAreaService() {
        return areaService;
    }

    public ProgressionService getProgressionService() {
        return progressionService;
    }
}
