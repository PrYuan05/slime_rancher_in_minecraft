package com.pryuan.mcslime.network;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.List;

/**
 * S2C payload synchronizing unlocked story flags & exploration nodes to the client
 * for the isolated Exploration HUD and Exploration Journal screen.
 */
public record SyncProgressionPayload(List<String> unlockedFlags, boolean labyrinthStabilized) implements CustomPacketPayload {
    public static final Type<SyncProgressionPayload> TYPE = new Type<>(McSlimeMod.id("sync_progression"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncProgressionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list()), SyncProgressionPayload::unlockedFlags,
                    ByteBufCodecs.BOOL, SyncProgressionPayload::labyrinthStabilized,
                    SyncProgressionPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void syncToPlayer(ServerPlayer sp) {
        if (sp == null || sp.connection == null || sp.isFakePlayer()) return;
        if (!(sp.level() instanceof ServerLevel sl)) return;
        ProgressionSavedData data = ProgressionSavedData.get(sl);
        List<String> flags = data.getUnlockedFlags().stream()
                .map(net.minecraft.resources.Identifier::toString)
                .toList();
        PacketDistributor.sendToPlayer(sp, new SyncProgressionPayload(
                flags,
                data.isLabyrinthStabilized()
        ));
    }

    public static void syncToAll(ServerLevel sl) {
        if (sl == null || sl.getServer() == null) return;
        ProgressionSavedData data = ProgressionSavedData.get(sl);
        List<String> flags = data.getUnlockedFlags().stream()
                .map(net.minecraft.resources.Identifier::toString)
                .toList();
        SyncProgressionPayload payload = new SyncProgressionPayload(
                flags,
                data.isLabyrinthStabilized()
        );
        for (ServerPlayer sp : sl.getServer().getPlayerList().getPlayers()) {
            if (sp.connection != null && !sp.isFakePlayer()) {
                PacketDistributor.sendToPlayer(sp, payload);
            }
        }
    }
}
