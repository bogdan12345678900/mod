package com.multiupgrader.network;

import com.multiupgrader.MultiUpgraderMod;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public record UpgradeActionPayload(int action, int selectedMask, int mode, boolean safeMode) implements CustomPayload {
    public static final int ACTION_SET_MASK = 0;
    public static final int ACTION_START_UPGRADE = 1;
    public static final int ACTION_SELECT_ALL = 2;
    public static final int ACTION_CLEAR_SELECTION = 3;
    public static final int ACTION_CYCLE_MODE = 4;
    public static final int ACTION_TOGGLE_SAFE = 5;

    public static final CustomPayload.Id<UpgradeActionPayload> ID =
        new CustomPayload.Id<>(Identifier.of(MultiUpgraderMod.MOD_ID, "upgrade_action"));

    public static final PacketCodec<RegistryByteBuf, UpgradeActionPayload> CODEC =
        PacketCodec.tuple(
            PacketCodecs.VAR_INT, UpgradeActionPayload::action,
            PacketCodecs.VAR_INT, UpgradeActionPayload::selectedMask,
            PacketCodecs.VAR_INT, UpgradeActionPayload::mode,
            PacketCodecs.BOOL, UpgradeActionPayload::safeMode,
            UpgradeActionPayload::new
        );

    @Override
    public Id<? extends CustomPayload> getId() {
        return ID;
    }
}
