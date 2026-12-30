package com.multiupgrader.screen;

import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.util.math.BlockPos;

public record UpgraderOpenData(boolean portable, int handOrdinal, BlockPos pos) {
    public static final PacketCodec<RegistryByteBuf, UpgraderOpenData> PACKET_CODEC =
        PacketCodec.tuple(
            PacketCodecs.BOOL, UpgraderOpenData::portable,
            PacketCodecs.VAR_INT, UpgraderOpenData::handOrdinal,
            BlockPos.PACKET_CODEC, UpgraderOpenData::pos,
            UpgraderOpenData::new
        );
}
