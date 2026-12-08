package com.pryuan.mcslime.network;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * S2C payload synchronizing Grey Labyrinth Prisma Disruption state across all 4 required hooks:
 * state transition broadcast, login inside labyrinth, dimension entry, and dimension exit clear.
 */
public record SyncDisruptionPayload(boolean active, Identifier zoneId, int remainingTicks) implements CustomPacketPayload {
    public static final Type<SyncDisruptionPayload> TYPE = new Type<>(McSlimeMod.id("sync_disruption"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncDisruptionPayload> STREAM_CODEC =
            StreamCodec.composite(
                    ByteBufCodecs.BOOL, SyncDisruptionPayload::active,
                    Identifier.STREAM_CODEC, SyncDisruptionPayload::zoneId,
                    ByteBufCodecs.VAR_INT, SyncDisruptionPayload::remainingTicks,
                    SyncDisruptionPayload::new
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static void syncToPlayer(ServerPlayer sp) {
        if (sp == null || sp.connection == null || sp.isFakePlayer()) return;
        if (!(sp.level() instanceof ServerLevel sl)) return;
        if (!LabyrinthDimension.isLabyrinth(sl)) {
            syncClearToPlayer(sp);
            return;
        }
        ProgressionSavedData data = ProgressionSavedData.get(sl);
        PacketDistributor.sendToPlayer(sp, new SyncDisruptionPayload(
                data.isDisruptionActive(),
                data.getActiveZoneId(),
                data.getStateTimerTicks()
        ));
    }

    public static void syncClearToPlayer(ServerPlayer sp) {
        if (sp == null || sp.connection == null || sp.isFakePlayer()) return;
        PacketDistributor.sendToPlayer(sp, new SyncDisruptionPayload(false, ProgressionSavedData.NO_ZONE, 0));
    }

    public static void broadcastToLabyrinth(ServerLevel anyLevel) {
        if (anyLevel == null || anyLevel.getServer() == null) return;
        ProgressionSavedData data = ProgressionSavedData.get(anyLevel);
        SyncDisruptionPayload payload = new SyncDisruptionPayload(
                data.isDisruptionActive(),
                data.getActiveZoneId(),
                data.getStateTimerTicks()
        );
        for (ServerPlayer sp : anyLevel.getServer().getPlayerList().getPlayers()) {
            if (sp.connection != null && !sp.isFakePlayer() && LabyrinthDimension.isLabyrinth(sp.level())) {
                PacketDistributor.sendToPlayer(sp, payload);
            }
        }
    }
}
