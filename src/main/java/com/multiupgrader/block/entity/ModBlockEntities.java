package com.multiupgrader.block.entity;

import com.multiupgrader.MultiUpgraderMod;
import com.multiupgrader.block.ModBlocks;
import net.minecraft.block.entity.BlockEntityType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.util.Identifier;

public class ModBlockEntities {
    public static final BlockEntityType<UpgraderBlockEntity> UPGRADER_BLOCK_ENTITY =
        Registry.register(
            Registries.BLOCK_ENTITY_TYPE,
            Identifier.of(MultiUpgraderMod.MOD_ID, "upgrader_be"),
            BlockEntityType.Builder.create(UpgraderBlockEntity::new, ModBlocks.UPGRADER_BLOCK).build(null)
        );

    public static void registerBlockEntities() {
        MultiUpgraderMod.LOGGER.info("Registering block entities for " + MultiUpgraderMod.MOD_ID);
    }
}
