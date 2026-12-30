package com.multiupgrader.item;

import com.multiupgrader.screen.UpgraderOpenData;
import com.multiupgrader.screen.UpgraderScreenHandler;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Hand;
import net.minecraft.util.TypedActionResult;
import net.minecraft.world.World;

import java.util.List;

public class PortableUpgraderItem extends Item {
    public PortableUpgraderItem(Settings settings) {
        super(settings);
    }

    @Override
    public TypedActionResult<ItemStack> use(World world, PlayerEntity user, Hand hand) {
        ItemStack heldStack = user.getStackInHand(hand);
        if (!world.isClient && user instanceof ServerPlayerEntity serverPlayer) {
            int handOrdinal = (hand == Hand.OFF_HAND) ? 1 : 0;
            int lockedSwapBtn = (hand == Hand.OFF_HAND) ? 40 : user.getInventory().selectedSlot;
            PortableUpgraderInventory inv = new PortableUpgraderInventory(heldStack, world.getRegistryManager());

            serverPlayer.openHandledScreen(new ExtendedScreenHandlerFactory<UpgraderOpenData>() {
                @Override
                public UpgraderOpenData getScreenOpeningData(ServerPlayerEntity player) {
                    return new UpgraderOpenData(true, handOrdinal, player.getBlockPos());
                }

                @Override
                public Text getDisplayName() {
                    return Text.translatable("item.multiupgrader.portable_upgrader");
                }

                @Override
                public ScreenHandler createMenu(int syncId, PlayerInventory playerInventory, PlayerEntity player) {
                    return new UpgraderScreenHandler(syncId, playerInventory, inv, inv.getPropertyDelegate(), inv, true, lockedSwapBtn);
                }
            });

            world.playSound(null, user.getBlockPos(), SoundEvents.BLOCK_ENDER_CHEST_OPEN, SoundCategory.PLAYERS, 0.4f, 1.35f);
        }
        return TypedActionResult.success(heldStack, world.isClient());
    }

    @Override
    public void appendTooltip(ItemStack stack, TooltipContext context, List<Text> tooltip, TooltipType type) {
        tooltip.add(Text.translatable("tooltip.multiupgrader.portable_upgrader.1").formatted(Formatting.AQUA));
        tooltip.add(Text.translatable("tooltip.multiupgrader.portable_upgrader.2").formatted(Formatting.GRAY));
        super.appendTooltip(stack, context, tooltip, type);
    }
}
