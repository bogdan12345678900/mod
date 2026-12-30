package com.multiupgrader.block.entity;

import com.multiupgrader.screen.UpgraderOpenData;
import com.multiupgrader.screen.UpgraderScreenHandler;
import com.multiupgrader.upgrade.UpgraderBackend;
import com.multiupgrader.upgrade.UpgradeLogic;
import com.multiupgrader.util.ImplementedInventory;
import net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory;
import net.minecraft.block.BlockState;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.inventory.Inventories;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NbtCompound;
import net.minecraft.network.listener.ClientPlayPacketListener;
import net.minecraft.network.packet.Packet;
import net.minecraft.network.packet.s2c.play.BlockEntityUpdateS2CPacket;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.registry.RegistryWrapper;
import net.minecraft.screen.PropertyDelegate;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.collection.DefaultedList;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class UpgraderBlockEntity extends BlockEntity implements ExtendedScreenHandlerFactory<UpgraderOpenData>, ImplementedInventory, UpgraderBackend {
    public static final int INPUT_SLOTS = 9;
    public static final int CATALYST_SLOT = 9;
    public static final int STABILIZER_SLOT = 10;
    public static final int INVENTORY_SIZE = 11;

    // Property indices
    public static final int PROP_PROGRESS = 0;
    public static final int PROP_MAX_PROGRESS = 1;
    public static final int PROP_SELECTED_MASK = 2;
    public static final int PROP_MODE = 3;
    public static final int PROP_SAFE_MODE = 4;
    public static final int PROP_IS_UPGRADING = 5;
    public static final int PROP_LAST_RESULT = 6;
    public static final int PROP_LAST_SUCCESS = 7;
    public static final int PROP_LAST_FAIL = 8;
    public static final int PROPERTY_COUNT = 9;

    // Result codes
    public static final int RESULT_IDLE = 0;
    public static final int RESULT_SUCCESS = 1;
    public static final int RESULT_PARTIAL = 2;
    public static final int RESULT_FAIL = 3;
    public static final int RESULT_NO_CATALYST = 4;
    public static final int RESULT_NO_XP = 5;
    public static final int RESULT_NONE_SELECTED = 6;
    public static final int RESULT_WEAK_CATALYST = 7;

    private final DefaultedList<ItemStack> inventory = DefaultedList.ofSize(INVENTORY_SIZE, ItemStack.EMPTY);

    private int progress = 0;
    private int maxProgress = 40;
    private int selectedMask = 0;
    private int mode = UpgradeLogic.MODE_BALANCED;
    private int safeMode = 1;
    private int isUpgrading = 0;
    private int lastResult = RESULT_IDLE;
    private int lastSuccess = 0;
    private int lastFail = 0;
    private UUID activePlayerUuid = null;

    protected final PropertyDelegate propertyDelegate = new PropertyDelegate() {
        @Override
        public int get(int index) {
            return switch (index) {
                case PROP_PROGRESS -> progress;
                case PROP_MAX_PROGRESS -> maxProgress;
                case PROP_SELECTED_MASK -> selectedMask;
                case PROP_MODE -> mode;
                case PROP_SAFE_MODE -> safeMode;
                case PROP_IS_UPGRADING -> isUpgrading;
                case PROP_LAST_RESULT -> lastResult;
                case PROP_LAST_SUCCESS -> lastSuccess;
                case PROP_LAST_FAIL -> lastFail;
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            switch (index) {
                case PROP_PROGRESS -> progress = value;
                case PROP_MAX_PROGRESS -> maxProgress = value;
                case PROP_SELECTED_MASK -> selectedMask = value;
                case PROP_MODE -> mode = value;
                case PROP_SAFE_MODE -> safeMode = value;
                case PROP_IS_UPGRADING -> isUpgrading = value;
                case PROP_LAST_RESULT -> lastResult = value;
                case PROP_LAST_SUCCESS -> lastSuccess = value;
                case PROP_LAST_FAIL -> lastFail = value;
            }
        }

        @Override
        public int size() {
            return PROPERTY_COUNT;
        }
    };

    public UpgraderBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.UPGRADER_BLOCK_ENTITY, pos, state);
    }

    @Override
    public DefaultedList<ItemStack> getItems() {
        return inventory;
    }

    @Override
    public boolean isValid(int slot, ItemStack stack) {
        if (slot >= 0 && slot < INPUT_SLOTS) {
            return UpgradeLogic.isUpgradeable(stack);
        }
        if (slot == CATALYST_SLOT) {
            return UpgradeLogic.isCatalyst(stack);
        }
        if (slot == STABILIZER_SLOT) {
            return UpgradeLogic.isStabilizer(stack);
        }
        return false;
    }

    @Override
    public UpgraderOpenData getScreenOpeningData(ServerPlayerEntity player) {
        return new UpgraderOpenData(false, 0, this.pos);
    }

    @Override
    public Text getDisplayName() {
        return Text.translatable("block.multiupgrader.upgrader");
    }

    @Nullable
    @Override
    public ScreenHandler createMenu(int syncId, PlayerInventory playerInventory, PlayerEntity player) {
        return new UpgraderScreenHandler(syncId, playerInventory, this, this.propertyDelegate, this, false, -1);
    }

    @Override
    protected void writeNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
        super.writeNbt(nbt, registryLookup);
        Inventories.writeNbt(nbt, inventory, registryLookup);
        nbt.putInt("SelectedMask", selectedMask);
        nbt.putInt("Mode", mode);
        nbt.putInt("SafeMode", safeMode);
    }

    @Override
    protected void readNbt(NbtCompound nbt, RegistryWrapper.WrapperLookup registryLookup) {
        super.readNbt(nbt, registryLookup);
        java.util.Collections.fill(inventory, ItemStack.EMPTY);
        Inventories.readNbt(nbt, inventory, registryLookup);
        selectedMask = nbt.getInt("SelectedMask") & 0x1FF;
        mode = Math.max(0, Math.min(2, nbt.getInt("Mode")));
        safeMode = nbt.contains("SafeMode") ? (nbt.getInt("SafeMode") != 0 ? 1 : 0) : 1;
    }

    @Nullable
    @Override
    public Packet<ClientPlayPacketListener> toUpdatePacket() {
        return BlockEntityUpdateS2CPacket.create(this);
    }

    @Override
    public NbtCompound toInitialChunkDataNbt(RegistryWrapper.WrapperLookup registryLookup) {
        return createNbt(registryLookup);
    }

    @Override
    public void serverTick(PlayerEntity player) {
        // Handled by BlockEntityTicker
    }

    @Override
    public void onClosed(PlayerEntity player) {
        // Handled by world saving
    }

    public int getSelectedMask() {
        return selectedMask;
    }

    public void setSelectedMask(int mask) {
        if (isUpgrading == 1) return;
        this.selectedMask = mask & 0x1FF;
        markDirty();
    }

    public void selectAllEligible() {
        if (isUpgrading == 1) return;
        int mask = 0;
        for (int i = 0; i < INPUT_SLOTS; i++) {
            if (UpgradeLogic.canUpgradeFurther(inventory.get(i))) {
                mask |= (1 << i);
            }
        }
        this.selectedMask = mask;
        this.lastResult = RESULT_IDLE;
        markDirty();
    }

    public void clearSelection() {
        if (isUpgrading == 1) return;
        this.selectedMask = 0;
        this.lastResult = RESULT_IDLE;
        markDirty();
    }

    public void cycleMode() {
        if (isUpgrading == 1) return;
        this.mode = (this.mode + 1) % 3;
        markDirty();
    }

    public void toggleSafeMode() {
        if (isUpgrading == 1) return;
        this.safeMode = (this.safeMode == 1) ? 0 : 1;
        markDirty();
    }

    public List<Integer> getValidSelectedSlots() {
        List<Integer> list = new ArrayList<>();
        for (int i = 0; i < INPUT_SLOTS; i++) {
            if ((selectedMask & (1 << i)) != 0 && UpgradeLogic.canUpgradeFurther(inventory.get(i))) {
                list.add(i);
            }
        }
        return list;
    }

    public void requestStartUpgrade(PlayerEntity player) {
        if (world == null || world.isClient || isUpgrading == 1) return;

        List<Integer> targets = getValidSelectedSlots();
        if (targets.isEmpty()) {
            lastResult = RESULT_NONE_SELECTED;
            markDirty();
            return;
        }

        boolean creative = player.getAbilities().creativeMode;
        ItemStack catalyst = inventory.get(CATALYST_SLOT);
        UpgradeLogic.CatalystInfo catInfo = UpgradeLogic.getCatalystInfo(catalyst);

        if (!creative) {
            if (catInfo == null || catalyst.getCount() < targets.size()) {
                lastResult = RESULT_NO_CATALYST;
                markDirty();
                return;
            }
            for (int slot : targets) {
                int nextLvl = UpgradeLogic.getLevel(inventory.get(slot)) + 1;
                if (nextLvl > catInfo.maxTargetLevel()) {
                    lastResult = RESULT_WEAK_CATALYST;
                    markDirty();
                    return;
                }
            }
            List<ItemStack> targetStacks = new ArrayList<>();
            for (int slot : targets) targetStacks.add(inventory.get(slot));
            int xpCost = UpgradeLogic.getTotalXpCost(targetStacks);
            if (player.experienceLevel < xpCost) {
                lastResult = RESULT_NO_XP;
                markDirty();
                return;
            }
        }

        this.activePlayerUuid = player.getUuid();
        this.progress = 0;
        this.maxProgress = 36 + targets.size() * 6;
        this.isUpgrading = 1;
        this.lastResult = RESULT_IDLE;
        world.playSound(null, pos, SoundEvents.BLOCK_ENCHANTMENT_TABLE_USE, SoundCategory.BLOCKS, 0.8f, 1.1f);
        markDirty();
    }

    public static void tick(World world, BlockPos pos, BlockState state, UpgraderBlockEntity entity) {
        if (world.isClient) return;
        if (entity.isUpgrading != 1) return;

        entity.progress++;
        if (world instanceof ServerWorld serverWorld && entity.progress % 5 == 0) {
            serverWorld.spawnParticles(
                ParticleTypes.ENCHANT,
                pos.getX() + 0.5, pos.getY() + 1.25, pos.getZ() + 0.5,
                3, 0.35, 0.25, 0.35, 0.08
            );
        }

        if (entity.progress >= entity.maxProgress) {
            entity.finishUpgrade(world, pos);
        }
        entity.markDirty();
    }

    private void finishUpgrade(World world, BlockPos pos) {
        this.isUpgrading = 0;
        this.progress = 0;

        List<Integer> targets = getValidSelectedSlots();
        if (targets.isEmpty()) {
            this.lastResult = RESULT_NONE_SELECTED;
            return;
        }

        PlayerEntity player = (activePlayerUuid != null) ? world.getPlayerByUuid(activePlayerUuid) : null;
        boolean creative = player != null && player.getAbilities().creativeMode;

        ItemStack catalyst = inventory.get(CATALYST_SLOT);
        ItemStack stabilizer = inventory.get(STABILIZER_SLOT);
        UpgradeLogic.CatalystInfo catInfo = UpgradeLogic.getCatalystInfo(catalyst);

        if (!creative) {
            if (catInfo == null || catalyst.getCount() < targets.size()) {
                this.lastResult = RESULT_NO_CATALYST;
                return;
            }
            for (int slot : targets) {
                if (UpgradeLogic.getLevel(inventory.get(slot)) + 1 > catInfo.maxTargetLevel()) {
                    this.lastResult = RESULT_WEAK_CATALYST;
                    return;
                }
            }
            List<ItemStack> stacks = new ArrayList<>();
            for (int slot : targets) stacks.add(inventory.get(slot));
            int xpCost = UpgradeLogic.getTotalXpCost(stacks);
            if (player == null) {
                this.lastResult = RESULT_FAIL;
                return;
            }
            if (player.experienceLevel < xpCost) {
                this.lastResult = RESULT_NO_XP;
                return;
            }
            player.addExperienceLevels(-xpCost);
        }

        int successCount = 0;
        int failCount = 0;

        for (int slot : targets) {
            ItemStack item = inventory.get(slot);
            int currentLvl = UpgradeLogic.getLevel(item);
            // Compute chance BEFORE decrementing the catalyst stack!
            int chance = UpgradeLogic.getSuccessChance(item, catalyst);
            if (!creative) {
                catalyst.decrement(1);
            }
            int roll = world.random.nextInt(100);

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
            this.lastResult = RESULT_SUCCESS;
            world.playSound(null, pos, SoundEvents.ENTITY_PLAYER_LEVELUP, SoundCategory.BLOCKS, 0.9f, 1.15f);
            world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, 0.7f, 1.2f);
        } else if (successCount > 0) {
            this.lastResult = RESULT_PARTIAL;
            world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_USE, SoundCategory.BLOCKS, 0.8f, 0.95f);
        } else {
            this.lastResult = RESULT_FAIL;
            world.playSound(null, pos, SoundEvents.BLOCK_ANVIL_LAND, SoundCategory.BLOCKS, 0.7f, 0.75f);
        }

        if (world instanceof ServerWorld serverWorld) {
            serverWorld.spawnParticles(
                successCount > 0 ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.SMOKE,
                pos.getX() + 0.5, pos.getY() + 1.15, pos.getZ() + 0.5,
                16, 0.45, 0.3, 0.45, 0.1
            );
        }

        // Remove max-level items from selection automatically
        int newMask = this.selectedMask;
        for (int i = 0; i < INPUT_SLOTS; i++) {
            if (!UpgradeLogic.canUpgradeFurther(inventory.get(i))) {
                newMask &= ~(1 << i);
            }
        }
        this.selectedMask = newMask;
        this.markDirty();
    }
}
