package com.jpoe.game;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Screen;
import com.jpoe.config.GameBalanceProperties;
import com.jpoe.game.assets.GameAssets;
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
import org.springframework.stereotype.Component;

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

    private GameAssets assets;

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
        switchScreen(new TwilightStrand3DScreen(this));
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
