package com.pryuan.mcslime.network;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

import java.util.Optional;

/** S2C: where the Gigi over a projector sends this player, in that dimension; nowhere takes the marker away. */
public record GigiPointPayload(ResourceKey<Level> level, Optional<BlockPos> at) implements CustomPacketPayload {
    public static final Type<GigiPointPayload> TYPE = new Type<>(McSlimeMod.id("gigi_point"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GigiPointPayload> STREAM_CODEC = StreamCodec.composite(
            ResourceKey.streamCodec(Registries.DIMENSION), GigiPointPayload::level,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), GigiPointPayload::at, GigiPointPayload::new);

    @Override
    public Type<GigiPointPayload> type() { return TYPE; }
}
