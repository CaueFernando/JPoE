package com.jpoe;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.jpoe.config.GameBalanceProperties;
import com.jpoe.game.JpoeGame;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

@Slf4j
@SpringBootApplication
public class JpoeApplication {

    public static void main(String[] args) {
        ConfigurableApplicationContext context = new SpringApplicationBuilder(JpoeApplication.class)
                .web(WebApplicationType.NONE)
                .headless(false)
                .run(args);

        try {
            GameBalanceProperties balance = context.getBean(GameBalanceProperties.class);
            JpoeGame game = context.getBean(JpoeGame.class);

            Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
            config.setTitle(balance.getWindow().getTitle());
            config.setWindowedMode(balance.getWindow().getWidth(), balance.getWindow().getHeight());
            config.useVsync(balance.getWindow().isVsync());
            config.setForegroundFPS(balance.getWindow().getFpsCap());
            config.setResizable(true);

            log.info("Launching {} ({}x{}) on Java {}",
                    balance.getWindow().getTitle(),
                    balance.getWindow().getWidth(),
                    balance.getWindow().getHeight(),
                    Runtime.version());

            new Lwjgl3Application(game, config);
        } finally {
            context.close();
        }
    }
}
