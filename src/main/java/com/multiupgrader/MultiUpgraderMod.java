package com.multiupgrader;

import com.multiupgrader.block.ModBlocks;
import com.multiupgrader.block.entity.ModBlockEntities;
import com.multiupgrader.item.ModItems;
import com.multiupgrader.network.UpgradeActionPayload;
import com.multiupgrader.screen.ModScreenHandlers;
import com.multiupgrader.screen.UpgraderScreenHandler;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.item.ItemGroups;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class MultiUpgraderMod implements ModInitializer {
    public static final String MOD_ID = "multiupgrader";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    private static final String STARTER_TAG = "multiupgrader_starter_given";

    @Override
    public void onInitialize() {
        ModBlocks.registerBlocks();
        ModItems.registerItems();
        ModBlockEntities.registerBlockEntities();
        ModScreenHandlers.registerScreenHandlers();

        Registry.register(
            Registries.ITEM_GROUP,
            Identifier.of(MOD_ID, "multiupgrader_group"),
            FabricItemGroup.builder()
                .icon(() -> new ItemStack(ModItems.PORTABLE_UPGRADER))
                .displayName(Text.translatable("itemgroup.multiupgrader"))
                .entries((displayContext, entries) -> {
                    entries.add(ModItems.PORTABLE_UPGRADER);
                    entries.add(ModBlocks.UPGRADER_BLOCK);
                    entries.add(ModItems.UPGRADE_CRYSTAL);
                    entries.add(ModItems.STABILIZER_CORE);
                })
                .build()
        );

        // Also expose Portable Upgrader in the vanilla Tools creative tab for easy discovery
        ItemGroupEvents.modifyEntriesEvent(ItemGroups.TOOLS).register(entries -> {
            entries.add(ModItems.PORTABLE_UPGRADER);
        });

        // Give the player a Portable Upgrader item in their inventory once when joining a world
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayerEntity player = handler.getPlayer();
            if (!player.getCommandTags().contains(STARTER_TAG)) {
                player.addCommandTag(STARTER_TAG);
                ItemStack starter = new ItemStack(ModItems.PORTABLE_UPGRADER);
                if (!player.getInventory().insertStack(starter)) {
                    player.dropItem(starter, false);
                }
            }
        });

        // Drive animated progress bar for Portable Upgrader GUIs
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {
                if (player.currentScreenHandler instanceof UpgraderScreenHandler handler && handler.isPortable()) {
                    handler.serverTick(player);
                }
            }
        });

        PayloadTypeRegistry.playC2S().register(UpgradeActionPayload.ID, UpgradeActionPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(UpgradeActionPayload.ID, (payload, context) -> {
            context.server().execute(() -> {
                if (context.player().currentScreenHandler instanceof UpgraderScreenHandler handler) {
                    handler.handleClientAction(context.player(), payload.action(), payload.selectedMask(), payload.mode(), payload.safeMode());
                }
            });
        });

        LOGGER.info("Multi-Upgrader mod initialized!");
    }
}
