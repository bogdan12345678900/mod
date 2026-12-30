package com.multiupgrader;

import com.multiupgrader.screen.ModScreenHandlers;
import com.multiupgrader.screen.UpgraderScreen;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.gui.screen.ingame.HandledScreens;

public class MultiUpgraderClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        HandledScreens.register(ModScreenHandlers.UPGRADER_SCREEN_HANDLER, UpgraderScreen::new);
    }
}
