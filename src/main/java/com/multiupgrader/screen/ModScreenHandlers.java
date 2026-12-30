package com.multiupgrader.screen;

import com.multiupgrader.MultiUpgraderMod;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.screen.ScreenHandlerType;
import net.minecraft.util.Identifier;

public class ModScreenHandlers {
    public static final ScreenHandlerType<UpgraderScreenHandler> UPGRADER_SCREEN_HANDLER =
        Registry.register(
            Registries.SCREEN_HANDLER,
            Identifier.of(MultiUpgraderMod.MOD_ID, "upgrader_screen_handler"),
            new ExtendedScreenHandlerType<>(UpgraderScreenHandler::new, UpgraderOpenData.PACKET_CODEC)
        );

    public static void registerScreenHandlers() {
        MultiUpgraderMod.LOGGER.info("Registering screen handlers for " + MultiUpgraderMod.MOD_ID);
    }
}
