package com.multiupgrader.item;

import com.multiupgrader.block.entity.UpgraderBlockEntity;
import com.multiupgrader.upgrade.UpgradeLogic;
import com.multiupgrader.upgrade.UpgraderBackend;
import com.multiupgrader.util.ImplementedInventory;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.collection.DefaultedList;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class PortableUpgraderInventory implements ImplementedInventory, UpgraderBackend {
    private static final String KEY_ITEMS = "Items";
    private static final String KEY_MASK = "SelectedMask";
    private static final String KEY_MODE = "Mode";
    private static final String KEY_SAFE = "SafeMode";

    private final ItemStack boundStack;
    private final RegistryWrapper.WrapperLookup registryLookup;
    private final DefaultedList<ItemStack> inventory = DefaultedList.ofSize(UpgraderBlockEntity.INVENTORY_SIZE, ItemStack.EMPTY);

    private int progress = 0;
    private int maxProgress = 40;
    private int selectedMask = 0;
    private int mode = UpgradeLogic.MODE_BALANCED;
    private int safeMode = 1;
    private int isUpgrading = 0;
    private int lastResult = UpgraderBlockEntity.RESULT_IDLE;
    private int lastSuccess = 0;
    private int lastFail = 0;

    private final PropertyDelegate propertyDelegate = new PropertyDelegate() {
        @Override
        public int get(int index) {
            return switch (index) {
                case UpgraderBlockEntity.PROP_PROGRESS -> progress;
                case UpgraderBlockEntity.PROP_MAX_PROGRESS -> maxProgress;
                case UpgraderBlockEntity.PROP_SELECTED_MASK -> selectedMask;
                case UpgraderBlockEntity.PROP_MODE -> mode;
                case UpgraderBlockEntity.PROP_SAFE_MODE -> safeMode;
                case UpgraderBlockEntity.PROP_IS_UPGRADING -> isUpgrading;
                case UpgraderBlockEntity.PROP_LAST_RESULT -> lastResult;
                case UpgraderBlockEntity.PROP_LAST_SUCCESS -> lastSuccess;
                case UpgraderBlockEntity.PROP_LAST_FAIL -> lastFail;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case UpgraderBlockEntity.PROP_PROGRESS -> progress = value;
                case UpgraderBlockEntity.PROP_MAX_PROGRESS -> maxProgress = value;
                case UpgraderBlockEntity.PROP_SELECTED_MASK -> selectedMask = value;
                case UpgraderBlockEntity.PROP_MODE -> mode = value;
                case UpgraderBlockEntity.PROP_SAFE_MODE -> safeMode = value;
                case UpgraderBlockEntity.PROP_IS_UPGRADING -> isUpgrading = value;
                case UpgraderBlockEntity.PROP_LAST_RESULT -> lastResult = value;
                case UpgraderBlockEntity.PROP_LAST_SUCCESS -> lastSuccess = value;
                case UpgraderBlockEntity.PROP_LAST_FAIL -> lastFail = value;
            }
        }

        @Override
        public int size() {
            return UpgraderBlockEntity.PROPERTY_COUNT;
        }
    };

    public PortableUpgraderInventory(ItemStack boundStack, RegistryWrapper.WrapperLookup registryLookup) {
        this.boundStack = boundStack;
        this.registryLookup = registryLookup;
        loadFromStack();
    }

    public PropertyDelegate getPropertyDelegate() {
        return propertyDelegate;
    }

    public ItemStack getBoundStack() {
        return boundStack;
    }

    private void loadFromStack() {
        Collections.fill(inventory, ItemStack.EMPTY);
        NbtComponent custom = boundStack.get(DataComponentTypes.CUSTOM_DATA);
        if (custom == null) return;
        NbtCompound nbt = custom.copyNbt();
        Inventories.readNbt(nbt, inventory, registryLookup);
        selectedMask = nbt.getInt(KEY_MASK) & 0x1FF;
        mode = Math.max(0, Math.min(2, nbt.getInt(KEY_MODE)));
        safeMode = nbt.contains(KEY_SAFE) ? (nbt.getInt(KEY_SAFE) != 0 ? 1 : 0) : 1;
    }

    private void saveToStack() {
        if (boundStack.isEmpty() || !boundStack.isOf(ModItems.PORTABLE_UPGRADER)) return;
        NbtCompound nbt = boundStack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT).copyNbt();
        // Remove stale Items list before re-serializing so removed items cannot ghost back
        nbt.remove(KEY_ITEMS);
        Inventories.writeNbt(nbt, inventory, registryLookup);
        nbt.putInt(KEY_MASK, selectedMask);
        nbt.putInt(KEY_MODE, mode);
        nbt.putInt(KEY_SAFE, safeMode);
        boundStack.set(DataComponentTypes.CUSTOM_DATA, NbtComponent.of(nbt));
    }

    @Override
    public DefaultedList<ItemStack> getItems() {
        return inventory;
    }

    @Override
    public boolean isValid(int slot, ItemStack stack) {
        if (stack.isOf(ModItems.PORTABLE_UPGRADER)) return false;
        if (slot >= 0 && slot < UpgraderBlockEntity.INPUT_SLOTS) {
            return UpgradeLogic.isUpgradeable(stack);
        }
        if (slot == UpgraderBlockEntity.CATALYST_SLOT) {
            return UpgradeLogic.isCatalyst(stack);
        }
        if (slot == UpgraderBlockEntity.STABILIZER_SLOT) {
            return UpgradeLogic.isStabilizer(stack);
        }
        return false;
    }

    @Override
    public void markDirty() {
        saveToStack();
    }

    @Override
    public boolean canPlayerUse(PlayerEntity player) {
        return !boundStack.isEmpty() && boundStack.isOf(ModItems.PORTABLE_UPGRADER);
    }

    @Override
    public void setSelectedMask(int mask) {
        if (isUpgrading == 1) return;
        this.selectedMask = mask & 0x1FF;
        markDirty();
    }

    @Override
    public void selectAllEligible() {
        if (isUpgrading == 1) return;
        int mask = 0;
        for (int i = 0; i < UpgraderBlockEntity.INPUT_SLOTS; i++) {
            if (UpgradeLogic.canUpgradeFurther(inventory.get(i))) {
                mask |= (1 << i);
            }
        }
        this.selectedMask = mask;
        this.lastResult = UpgraderBlockEntity.RESULT_IDLE;
        markDirty();
    }

    @Override
    public void clearSelection() {
        if (isUpgrading == 1) return;
        this.selectedMask = 0;
        this.lastResult = UpgraderBlockEntity.RESULT_IDLE;
        markDirty();
    }

    @Override
    public void cycleMode() {
        if (isUpgrading == 1) return;
        this.mode = (this.mode + 1) % 3;
        markDirty();
    }

    @Override
    public void toggleSafeMode() {
        if (isUpgrading == 1) return;
        this.safeMode = (this.safeMode == 1) ? 0 : 1;
        markDirty();
    }

    private List<Integer> getValidSelectedSlots() {
        List<Integer> list = new ArrayList<>();
        for (int i = 0; i < UpgraderBlockEntity.INPUT_SLOTS; i++) {
            if ((selectedMask & (1 << i)) != 0 && UpgradeLogic.canUpgradeFurther(inventory.get(i))) {
                list.add(i);
            }
        }
        return list;
    }

    @Override
    public void requestStartUpgrade(PlayerEntity player) {
        if (player.getWorld().isClient || isUpgrading == 1) return;

        List<Integer> targets = getValidSelectedSlots();
        if (targets.isEmpty()) {
            lastResult = UpgraderBlockEntity.RESULT_NONE_SELECTED;
            markDirty();
            return;
        }

        boolean creative = player.getAbilities().creativeMode;
        ItemStack catalyst = inventory.get(UpgraderBlockEntity.CATALYST_SLOT);
        UpgradeLogic.CatalystInfo catInfo = UpgradeLogic.getCatalystInfo(catalyst);

        if (!creative) {
            if (catInfo == null || catalyst.getCount() < targets.size()) {
                lastResult = UpgraderBlockEntity.RESULT_NO_CATALYST;
                markDirty();
                return;
            }
            for (int slot : targets) {
                int nextLvl = UpgradeLogic.getLevel(inventory.get(slot)) + 1;
                if (nextLvl > catInfo.maxTargetLevel()) {
                    lastResult = UpgraderBlockEntity.RESULT_WEAK_CATALYST;
                    markDirty();
                    return;
                }
            }
            List<ItemStack> stacks = new ArrayList<>();
            for (int slot : targets) stacks.add(inventory.get(slot));
            int xpCost = UpgradeLogic.getTotalXpCost(stacks);
            if (player.experienceLevel < xpCost) {
                lastResult = UpgraderBlockEntity.RESULT_NO_XP;
                markDirty();
                return;
            }
        }

        this.progress = 0;
        this.maxProgress = 32 + targets.size() * 5;
        this.isUpgrading = 1;
        this.lastResult = UpgraderBlockEntity.RESULT_IDLE;
        player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE, SoundCategory.PLAYERS, 0.7f, 1.15f);
        markDirty();
    }

    @Override
    public void serverTick(PlayerEntity player) {
        if (player.getWorld().isClient || isUpgrading != 1) return;
        progress++;
        if (player.getWorld() instanceof ServerWorld serverWorld && progress % 6 == 0) {
            serverWorld.spawnParticles(
                ParticleTypes.ENCHANT,
                player.getX(), player.getY() + 1.2, player.getZ(),
                3, 0.35, 0.3, 0.35, 0.08
            );
        }
        if (progress >= maxProgress) {
            finishUpgrade(player);
        }
    }

    private void finishUpgrade(PlayerEntity player) {
        this.isUpgrading = 0;
        this.progress = 0;

        List<Integer> targets = getValidSelectedSlots();
        if (targets.isEmpty()) {
            this.lastResult = UpgraderBlockEntity.RESULT_NONE_SELECTED;
            markDirty();
            return;
        }

        boolean creative = player.getAbilities().creativeMode;
        ItemStack catalyst = inventory.get(UpgraderBlockEntity.CATALYST_SLOT);
        ItemStack stabilizer = inventory.get(UpgraderBlockEntity.STABILIZER_SLOT);
        UpgradeLogic.CatalystInfo catInfo = UpgradeLogic.getCatalystInfo(catalyst);

        if (!creative) {
            if (catInfo == null || catalyst.getCount() < targets.size()) {
                this.lastResult = UpgraderBlockEntity.RESULT_NO_CATALYST;
                markDirty();
                return;
            }
            for (int slot : targets) {
                if (UpgradeLogic.getLevel(inventory.get(slot)) + 1 > catInfo.maxTargetLevel()) {
                    this.lastResult = UpgraderBlockEntity.RESULT_WEAK_CATALYST;
                    markDirty();
                    return;
                }
            }
            List<ItemStack> stacks = new ArrayList<>();
            for (int slot : targets) stacks.add(inventory.get(slot));
            int xpCost = UpgradeLogic.getTotalXpCost(stacks);
            if (player.experienceLevel < xpCost) {
                this.lastResult = UpgraderBlockEntity.RESULT_NO_XP;
                markDirty();
                return;
            }
            player.addExperienceLevels(-xpCost);
        }

        int successCount = 0;
        int failCount = 0;

        for (int slot : targets) {
            ItemStack item = inventory.get(slot);
            int currentLvl = UpgradeLogic.getLevel(item);
            int chance = UpgradeLogic.getSuccessChance(item, catalyst);
            if (!creative) {
                catalyst.decrement(1);
            }
            int roll = player.getWorld().random.nextInt(100);

            if (roll < chance) {
                UpgradeLogic.applyUpgradeLevel(item, currentLvl + 1, this.mode);
                successCount++;
            } else {
                failCount++;
                boolean protectedHit = false;
                if (this.safeMode == 1 && (creative || (UpgradeLogic.isStabilizer(stabilizer) && !stabilizer.isEmpty()))) {
                    protectedHit = true;
                    if (!creative) {
                        stabilizer.decrement(1);
                    }
                }
                if (!protectedHit && currentLvl >= 4) {
                    UpgradeLogic.applyUpgradeLevel(item, currentLvl - 1, this.mode);
                }
            }
        }

        this.lastSuccess = successCount;
        this.lastFail = failCount;

        if (successCount > 0 && failCount == 0) {
            this.lastResult = UpgraderBlockEntity.RESULT_SUCCESS;
            player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.PLAYERS, 0.9f, 1.15f);
            player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.BLOCK_ANVIL_USE, SoundCategory.PLAYERS, 0.7f, 1.2f);
        } else if (successCount > 0) {
            this.lastResult = UpgraderBlockEntity.RESULT_PARTIAL;
            player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.BLOCK_ANVIL_USE, SoundCategory.PLAYERS, 0.8f, 0.95f);
        } else {
            this.lastResult = UpgraderBlockEntity.RESULT_FAIL;
            player.getWorld().playSound(null, player.getBlockPos(), SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.PLAYERS, 0.7f, 0.75f);
        }

        if (player.getWorld() instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(
                successCount > 0 ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.SMOKE,
                player.getX(), player.getY() + 1.2, player.getZ(),
                14, 0.45, 0.3, 0.45, 0.1
            );
        }

        int newMask = this.selectedMask;
        for (int i = 0; i < UpgraderBlockEntity.INPUT_SLOTS; i++) {
            if (!UpgradeLogic.canUpgradeFurther(inventory.get(i))) {
                newMask &= ~(1 << i);
            }
        }
        this.selectedMask = newMask;
        markDirty();
    }

    @Override
    public void onClosed(PlayerEntity player) {
        if (!player.getWorld().isClient) {
            this.isUpgrading = 0;
            this.progress = 0;
            saveToStack();
        }
    }
}
