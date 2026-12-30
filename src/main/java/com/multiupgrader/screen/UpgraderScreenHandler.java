package com.multiupgrader.screen;

import com.multiupgrader.block.entity.UpgraderBlockEntity;
import com.multiupgrader.item.ModItems;
import com.multiupgrader.network.UpgradeActionPayload;
import com.multiupgrader.upgrade.UpgradeLogic;
import com.multiupgrader.upgrade.UpgraderBackend;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventory;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ArrayPropertyDelegate;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.util.math.BlockPos;

public class UpgraderScreenHandler extends ScreenHandler {
    private final Inventory inventory;
    private final PropertyDelegate propertyDelegate;
    private final UpgraderBackend backend;
    private final boolean portable;
    private final int lockedSwapButton; // 0..8 for hotbar slot, 40 for offhand, -1 when block

    // Client constructor (called by ExtendedScreenHandlerType)
    public UpgraderScreenHandler(int syncId, PlayerInventory playerInventory, UpgraderOpenData data) {
        this(
            syncId,
            playerInventory,
            resolveClientInventory(playerInventory, data),
            new ArrayPropertyDelegate(UpgraderBlockEntity.PROPERTY_COUNT),
            null,
            data.portable(),
            data.portable() ? (data.handOrdinal() == 1 ? 40 : playerInventory.selectedSlot) : -1
        );
    }

    private static Inventory resolveClientInventory(PlayerInventory inv, UpgraderOpenData data) {
        if (data.portable()) {
            return new SimpleInventory(UpgraderBlockEntity.INVENTORY_SIZE);
        }
        BlockEntity be = inv.player.getWorld().getBlockEntity(data.pos());
        return (be instanceof UpgraderBlockEntity ube) ? ube : new SimpleInventory(UpgraderBlockEntity.INVENTORY_SIZE);
    }

    // Server / shared constructor
    public UpgraderScreenHandler(
        int syncId,
        PlayerInventory playerInventory,
        Inventory inventory,
        PropertyDelegate delegate,
        UpgraderBackend backend,
        boolean portable,
        int lockedSwapButton
    ) {
        super(ModScreenHandlers.UPGRADER_SCREEN_HANDLER, syncId);
        checkSize(inventory, UpgraderBlockEntity.INVENTORY_SIZE);
        this.inventory = inventory;
        this.propertyDelegate = delegate;
        this.backend = backend;
        this.portable = portable;
        this.lockedSwapButton = lockedSwapButton;

        inventory.onOpen(playerInventory.player);

        // 3x3 Multi-Item Input Grid (slots 0..8)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                int index = row * 3 + col;
                int x = 12 + col * 31;
                int y = 37 + row * 26;
                this.addSlot(new Slot(inventory, index, x, y) {
                    @Override
                    public boolean canInsert(ItemStack stack) {
                        return !stack.isOf(ModItems.PORTABLE_UPGRADER) && UpgradeLogic.isUpgradeable(stack);
                    }

                    @Override
                    public int getMaxItemCount() {
                        return 1;
                    }
                });
            }
        }

        // Slot 9: Catalyst
        this.addSlot(new Slot(inventory, UpgraderBlockEntity.CATALYST_SLOT, 119, 39) {
            @Override
            public boolean canInsert(ItemStack stack) {
                return UpgradeLogic.isCatalyst(stack);
            }
        });

        // Slot 10: Stabilizer Core
        this.addSlot(new Slot(inventory, UpgraderBlockEntity.STABILIZER_SLOT, 119, 83) {
            @Override
            public boolean canInsert(ItemStack stack) {
                return UpgradeLogic.isStabilizer(stack);
            }
        });

        // Player Inventory (9x3) slots 11..37 starting at (48, 151)
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                this.addSlot(new Slot(playerInventory, col + row * 9 + 9, 48 + col * 18, 151 + row * 18));
            }
        }

        // Player Hotbar (9x1) slots 38..46 starting at (48, 209)
        for (int col = 0; col < 9; col++) {
            this.addSlot(new Slot(playerInventory, col, 48 + col * 18, 209));
        }

        addProperties(delegate);
    }

    public boolean isPortable() {
        return portable;
    }

    public void serverTick(PlayerEntity player) {
        if (backend != null) {
            backend.serverTick(player);
        }
    }

    public void handleClientAction(PlayerEntity player, int action, int selectedMask, int mode, boolean safeMode) {
        if (backend == null) return;
        switch (action) {
            case UpgradeActionPayload.ACTION_SET_MASK -> backend.setSelectedMask(selectedMask);
            case UpgradeActionPayload.ACTION_START_UPGRADE -> backend.requestStartUpgrade(player);
            case UpgradeActionPayload.ACTION_SELECT_ALL -> backend.selectAllEligible();
            case UpgradeActionPayload.ACTION_CLEAR_SELECTION -> backend.clearSelection();
            case UpgradeActionPayload.ACTION_CYCLE_MODE -> backend.cycleMode();
            case UpgradeActionPayload.ACTION_TOGGLE_SAFE -> backend.toggleSafeMode();
        }
    }

    @Override
    public void onSlotClick(int slotIndex, int button, SlotActionType actionType, PlayerEntity player) {
        // Anti-dupe: prevent moving/swapping/dropping the open Portable Upgrader item itself
        if (portable) {
            if (lockedSwapButton >= 0 && lockedSwapButton < 9 && slotIndex == 38 + lockedSwapButton) {
                return;
            }
            if (actionType == SlotActionType.SWAP && button == lockedSwapButton) {
                return;
            }
        }
        super.onSlotClick(slotIndex, button, actionType, player);
    }

    @Override
    public void onClosed(PlayerEntity player) {
        super.onClosed(player);
        if (backend != null) {
            backend.onClosed(player);
        }
    }

    public Inventory getBlockInventory() {
        return inventory;
    }

    public int getProgress() { return propertyDelegate.get(UpgraderBlockEntity.PROP_PROGRESS); }
    public int getMaxProgress() { return Math.max(1, propertyDelegate.get(UpgraderBlockEntity.PROP_MAX_PROGRESS)); }
    public int getSelectedMask() { return propertyDelegate.get(UpgraderBlockEntity.PROP_SELECTED_MASK); }
    public int getMode() { return propertyDelegate.get(UpgraderBlockEntity.PROP_MODE); }
    public boolean isSafeMode() { return propertyDelegate.get(UpgraderBlockEntity.PROP_SAFE_MODE) != 0; }
    public boolean isUpgrading() { return propertyDelegate.get(UpgraderBlockEntity.PROP_IS_UPGRADING) != 0; }
    public int getLastResult() { return propertyDelegate.get(UpgraderBlockEntity.PROP_LAST_RESULT); }
    public int getLastSuccess() { return propertyDelegate.get(UpgraderBlockEntity.PROP_LAST_SUCCESS); }
    public int getLastFail() { return propertyDelegate.get(UpgraderBlockEntity.PROP_LAST_FAIL); }

    public int getScaledProgress(int pixels) {
        int prog = getProgress();
        int max = getMaxProgress();
        return max != 0 && prog != 0 ? (prog * pixels) / max : 0;
    }

    public boolean isSlotSelected(int index) {
        return (getSelectedMask() & (1 << index)) != 0;
    }

    @Override
    public ItemStack quickMove(PlayerEntity player, int invSlot) {
        if (portable && lockedSwapButton >= 0 && lockedSwapButton < 9 && invSlot == 38 + lockedSwapButton) {
            return ItemStack.EMPTY;
        }
        ItemStack newStack = ItemStack.EMPTY;
        Slot slot = this.slots.get(invSlot);
        if (slot != null && slot.hasStack()) {
            ItemStack originalStack = slot.getStack();
            if (originalStack.isOf(ModItems.PORTABLE_UPGRADER)) {
                return ItemStack.EMPTY;
            }
            newStack = originalStack.copy();
            if (invSlot < UpgraderBlockEntity.INVENTORY_SIZE) {
                if (!this.insertItem(originalStack, UpgraderBlockEntity.INVENTORY_SIZE, this.slots.size(), true)) {
                    return ItemStack.EMPTY;
                }
            } else if (UpgradeLogic.isCatalyst(originalStack)) {
                if (!this.insertItem(originalStack, UpgraderBlockEntity.CATALYST_SLOT, UpgraderBlockEntity.CATALYST_SLOT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (UpgradeLogic.isStabilizer(originalStack)) {
                if (!this.insertItem(originalStack, UpgraderBlockEntity.STABILIZER_SLOT, UpgraderBlockEntity.STABILIZER_SLOT + 1, false)) {
                    return ItemStack.EMPTY;
                }
            } else if (UpgradeLogic.isUpgradeable(originalStack)) {
                if (!this.insertItem(originalStack, 0, UpgraderBlockEntity.INPUT_SLOTS, false)) {
                    return ItemStack.EMPTY;
                }
            } else {
                return ItemStack.EMPTY;
            }

            if (originalStack.isEmpty()) {
                slot.setStack(ItemStack.EMPTY);
            } else {
                slot.markDirty();
            }
        }
        return newStack;
    }

    @Override
    public boolean canUse(PlayerEntity player) {
        return this.inventory.canPlayerUse(player);
    }
}
