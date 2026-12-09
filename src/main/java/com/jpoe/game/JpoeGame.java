package com.jpoe.game;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.jpoe.config.GameBalanceProperties;
import com.jpoe.domain.CharacterClass;
import com.jpoe.game.assets.GameAssets;
import com.jpoe.game.entity.Player;
import com.jpoe.game.screen.LanLobbyScreen;
import com.jpoe.game.screen.TitleScreen;
import com.jpoe.game.screen.TwilightStrand3DScreen;
import com.jpoe.network.GameSessionServer;
import com.jpoe.network.LanHostServer;
import com.jpoe.network.LootAllocationMode;
import com.jpoe.network.SessionMode;
import com.jpoe.service.AreaService;
import com.jpoe.service.CharacterSaveService;
import com.jpoe.service.CombatService;
import com.jpoe.service.LootService;
import com.jpoe.service.PassiveTreeService;
import com.jpoe.service.ProgressionService;
import com.jpoe.service.RunHistoryService;
import com.jpoe.service.SkillAndAuraRegistry;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.io.IOException;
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
    private final SkillAndAuraRegistry skillAndAuraRegistry;

    private GameAssets assets;
    private String activeCharacterId;
    private String activeCharacterName = "Pedreiro";
    private CharacterClass activeCharacterClass = CharacterClass.PEDREIRO;
    private int activeCharacterLevel = 1;
    private boolean activeHardcoreMode = false;
    private boolean activeSsfMode = false;
    private boolean activeLanTradingEnabled = true;
    private Set<String> activeUnlockedAreas = new LinkedHashSet<>(Set.of("twilight_strand"));

    // Active LAN Host / Session state (shared authoritative engine for Single-Player & LAN Co-op)
    private GameSessionServer activeLanSession;
    private LanHostServer activeLanServer;
    private String connectedLanBanner = "";

    @Override
    public void create() {
        assets = new GameAssets();
        assets.load();
        setScreen(new TitleScreen(this));
    }

    public void startTwilightStrand3D() {
        startNewCharacter3D("Pedreiro", CharacterClass.PEDREIRO);
    }

    public void configureCharacterMode(boolean hardcore, boolean ssf, boolean lanTradingEnabled) {
        this.activeHardcoreMode = hardcore;
        this.activeSsfMode = ssf;
        this.activeLanTradingEnabled = !ssf && lanTradingEnabled;
    }

    /** Ensures an active character context exists and opens the LAN Multiplayer Lobby screen. */
    public void openLanLobby(String savedCharIdOrNull, String newCharName, CharacterClass chosenClass,
                             boolean hardcore, boolean ssf, boolean lanTradingEnabled) {
        configureCharacterMode(hardcore, ssf, lanTradingEnabled);
        if (savedCharIdOrNull != null && !savedCharIdOrNull.isBlank()) {
            Optional<CharacterSaveService.LoadedCharacter> loadedOpt = characterSaveService.loadCharacter(savedCharIdOrNull);
            if (loadedOpt.isPresent()) {
                var lc = loadedOpt.get();
                this.activeCharacterId = lc.characterId();
                this.activeCharacterName = lc.name();
                this.activeCharacterClass = lc.characterClass();
                this.activeCharacterLevel = lc.player().getLevel();
                this.activeUnlockedAreas = new LinkedHashSet<>(lc.unlockedAreas());
                if (this.activeUnlockedAreas.isEmpty()) this.activeUnlockedAreas.add("twilight_strand");
                areaService.setCurrentAreaId(lc.currentAreaId());
                switchScreen(new LanLobbyScreen(this, lc));
                return;
            }
        }
        CharacterClass effectiveClass = chosenClass != null ? chosenClass : CharacterClass.PEDREIRO;
        String cleanName = (newCharName == null || newCharName.isBlank()) ? (effectiveClass.getDisplayName() + "_LAN") : newCharName.trim();
        this.activeCharacterId = cleanName.toLowerCase().replaceAll("[^a-z0-9]+", "_") + "_" + UUID.randomUUID().toString().substring(0, 6);
        this.activeCharacterName = cleanName;
        this.activeCharacterClass = effectiveClass;
        this.activeCharacterLevel = 1;
        this.activeUnlockedAreas = new LinkedHashSet<>(Set.of("twilight_strand"));
        areaService.setCurrentAreaId("twilight_strand");
        switchScreen(new LanLobbyScreen(this, null));
    }

    /** Starts an authoritative LAN Host TCP + UDP beacon server for the current character. */
    public LanHostServer startLanHostRoom(String roomName, LootAllocationMode lootMode, Player hostPlayer) throws IOException {
        closeActiveLanServer();
        String safeRoom = (roomName == null || roomName.isBlank())
                ? (activeCharacterName + "'s LAN")
                : roomName.trim();
        GameSessionServer session = new GameSessionServer(
                SessionMode.LAN_HOST, safeRoom, balance,
                progressionService, skillAndAuraRegistry, characterSaveService);
        session.setLootAllocationMode(lootMode != null ? lootMode : LootAllocationMode.SHORT_ALLOCATION);
        session.setCurrentAreaId(areaService.getCurrentAreaId());

        Player effectiveHost = hostPlayer != null
                ? hostPlayer
                : new Player(balance, lootService.createStarterClub(), 240f, 470f);
        session.joinOrReconnect("host_" + activeCharacterId, activeCharacterId, activeCharacterName,
                activeCharacterClass, effectiveHost);

        int preferredPort = balance.getNetwork().getDefaultPort();
        LanHostServer server;
        try {
            server = new LanHostServer(session, preferredPort);
        } catch (IOException portBusy) {
            server = new LanHostServer(session, 0);
        }
        server.startUdpBeacon(balance.getNetwork().getDiscoveryPort());
        server.postChatMessage("Sistema", "Sala LAN '" + safeRoom + "' aberta na porta " + server.getPort() + "!");

        this.activeLanSession = session;
        this.activeLanServer = server;
        this.connectedLanBanner = "LAN HOST :" + server.getPort() + " (" + safeRoom + ")";
        return server;
    }

    public void launchInLanSession3D(CharacterSaveService.LoadedCharacter loadedCharacter, String lanBanner) {
        this.connectedLanBanner = lanBanner != null ? lanBanner : "";
        switchScreen(new TwilightStrand3DScreen(this, loadedCharacter));
    }

    public void closeActiveLanServer() {
        if (activeLanServer != null) {
            try {
                activeLanServer.close();
            } catch (IOException ignored) {
            }
            activeLanServer = null;
        }
        activeLanSession = null;
        connectedLanBanner = "";
    }

    public void startNewCharacter3D(String characterName) {
        startNewCharacter3D(characterName, CharacterClass.PEDREIRO);
    }

    public void startNewCharacter3D(String characterName, CharacterClass charClass) {
        closeActiveLanServer();
        CharacterClass effectiveClass = charClass != null ? charClass : CharacterClass.PEDREIRO;
        String cleanName = (characterName == null || characterName.isBlank()) ? effectiveClass.getDisplayName() : characterName.trim();
        this.activeCharacterId = cleanName.toLowerCase().replaceAll("[^a-z0-9]+", "_") + "_" + UUID.randomUUID().toString().substring(0, 6);
        this.activeCharacterName = cleanName;
        this.activeCharacterClass = effectiveClass;
        this.activeCharacterLevel = 1;
        this.activeUnlockedAreas = new LinkedHashSet<>(Set.of("twilight_strand"));
        areaService.setCurrentAreaId("twilight_strand");
        switchScreen(new TwilightStrand3DScreen(this, null));
    }

    public void loadAndStartCharacter3D(String characterId) {
        closeActiveLanServer();
        Optional<CharacterSaveService.LoadedCharacter> loadedOpt = characterSaveService.loadCharacter(characterId);
        if (loadedOpt.isPresent()) {
            CharacterSaveService.LoadedCharacter lc = loadedOpt.get();
            this.activeCharacterId = lc.characterId();
            this.activeCharacterName = lc.name();
            this.activeCharacterClass = lc.characterClass();
            this.activeCharacterLevel = lc.player().getLevel();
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
            this.activeCharacterLevel = player.getLevel();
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
        closeActiveLanServer();
        switchScreen(new TitleScreen(this));
    }

    @Override
    public void render() {
        try {
            super.render();
        } catch (Throwable t) {
            log.error("Unhandled exception in JPoE render loop", t);
            throw t;
        }
    }

    private void switchScreen(Screen next) {
        Screen prev = getScreen();
        setScreen(next);
        if (prev != null) {
            if (Gdx.app != null) {
                Gdx.app.postRunnable(prev::dispose);
            } else {
                prev.dispose();
            }
        }
    }

    @Override
    public void dispose() {
        closeActiveLanServer();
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
