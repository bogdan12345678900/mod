package com.multiupgrader.item;

import com.multiupgrader.MultiUpgraderMod;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.Rarity;

import java.util.List;

public class ModItems {
    public static final Item PORTABLE_UPGRADER = registerItem("portable_upgrader",
        new PortableUpgraderItem(new Item.Settings().maxCount(1).rarity(Rarity.RARE)));

    public static final Item UPGRADE_CRYSTAL = registerItem("upgrade_crystal",
        new Item(new Item.Settings().maxCount(64)) {
            @Override
            public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
                tooltip.add(Text.translatable("tooltip.multiupgrader.upgrade_crystal.1").formatted(Formatting.AQUA));
                tooltip.add(Text.translatable("tooltip.multiupgrader.upgrade_crystal.2").formatted(Formatting.GRAY));
                super.appendTooltip(stack, context, tooltip, type);
            }
        });

    public static final Item STABILIZER_CORE = registerItem("stabilizer_core",
        new Item(new Item.Settings().maxCount(16)) {
            @Override
            public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
                tooltip.add(Text.translatable("tooltip.multiupgrader.stabilizer_core.1").formatted(Formatting.LIGHT_PURPLE));
                tooltip.add(Text.translatable("tooltip.multiupgrader.stabilizer_core.2").formatted(Formatting.GRAY));
                super.appendTooltip(stack, context, tooltip, type);
            }
        });

    private static Item registerItem(String name, Item item) {
        return Registry.register(Registries.ITEM, Identifier.of(MultiUpgraderMod.MOD_ID, name), item);
    }

    public static void registerItems() {
        MultiUpgraderMod.LOGGER.info("Registering items for " + MultiUpgraderMod.MOD_ID);
    }
}
