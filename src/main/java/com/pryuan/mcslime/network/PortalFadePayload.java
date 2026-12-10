package com.pryuan.mcslime.network;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * Starts the SR2 teleport swirl on the client ({@code TeleportTransition}, the texture session's effect) toward a
 * destination {@code zone} (a biome or dimension id: the swirl takes that zone's colours). The server sends it as a
 * story portal's dwell enters its last {@code PortalNetwork.FADE_TICKS} and sends the player when the dwell ends,
 * which is when the swirl is at its whitest ({@code TeleportTransition.PEAK}). The server never waits on the client,
 * so a lost packet only loses the effect.
 */
public record PortalFadePayload(String zone) implements CustomPacketPayload {
    public static final Type<PortalFadePayload> TYPE = new Type<>(McSlimeMod.id("portal_fade"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PortalFadePayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.STRING_UTF8, PortalFadePayload::zone, PortalFadePayload::new);

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
