package com.pryuan.mcslime.world.archipelago;

import com.mojang.serialization.Codec;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Route A sea-fog barrier (blueprint 3.5): over the slime sea, more than {@link #COAST_DISTANCE} blocks from any
 * island, the client pulls the fog in to {@link #FOG_DISTANCE} blocks, so the far shore still shows as a silhouette
 * but nobody flies off to the map edge. One world-wide switch, on by default, toggled by the sea fog lamp or
 * {@code /mcslime seafog on|off}. The slime sea's own rescue ({@code SlimeSeaHandler}) is untouched.
 */
public final class SeaFog {
    public static final int COAST_DISTANCE = 30;
    public static final float FOG_DISTANCE = 24.0F;

    private SeaFog() {}

    /** World-wide switch, saved with the overworld. */
    public static final class State extends SavedData {
        static final Codec<State> CODEC = Codec.BOOL.fieldOf("enabled").codec().xmap(State::new, s -> s.enabled);
        static final SavedDataType<State> TYPE = new SavedDataType<>(McSlimeMod.id("sea_fog"), State::new, CODEC);

        private boolean enabled = true;

        public State() {}

        State(boolean enabled) {
            this.enabled = enabled;
        }
    }

    static State state(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(State.TYPE);
    }

    public static boolean isEnabled(MinecraftServer server) {
        return state(server).enabled;
    }

    /** Switches the barrier and tells every client. Returns the new value. */
    public static boolean set(MinecraftServer server, boolean on) {
        State s = state(server);
        if (s.enabled != on) {
            s.enabled = on;
            s.setDirty();
        }
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) syncTo(sp);
        return on;
    }

    public static boolean toggle(ServerLevel level) {
        return set(level.getServer(), !isEnabled(level.getServer()));
    }

    public static void syncTo(ServerPlayer player) {
        if (player.connection == null || player.isFakePlayer()) return;
        PacketDistributor.sendToPlayer(player, new SyncPayload(isEnabled(player.level().getServer())));
    }

    // ------------------------------------------------------------------ network

    public record SyncPayload(boolean enabled) implements CustomPacketPayload {
        public static final Type<SyncPayload> TYPE = new Type<>(McSlimeMod.id("sync_sea_fog"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SyncPayload> STREAM_CODEC =
                StreamCodec.composite(ByteBufCodecs.BOOL, SyncPayload::enabled, SyncPayload::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Client copy of the switch (set from the server). */
    public static volatile boolean clientEnabled = true;

    public static void registerPayload(PayloadRegistrar registrar) {
        registrar.playToClient(SyncPayload.TYPE, SyncPayload.STREAM_CODEC,
                (payload, ctx) -> ctx.enqueueWork(() -> clientEnabled = payload.enabled()));
    }

    // ------------------------------------------------------------------ geometry (shared by client fog and tests)

    /**
     * True when a column lies over open slime sea at least {@link #COAST_DISTANCE} blocks from the nearest island:
     * the column itself and 16 probes on two rings (half and full distance) all have their topology floor under
     * sea level. The topology is seed-free, so the client can ask it too.
     */
    public static boolean farOffshore(int x, int z) {
        if (!ArchipelagoTopology.isWithinCore(x, z) && Math.hypot(x, z) > ArchipelagoTopology.CORE_RADIUS + 200) return true;
        if (!offshoreColumn(x, z)) return false;
        for (int ring = 1; ring <= 2; ring++) {
            double r = COAST_DISTANCE * ring / 2.0;
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4 + ring * 0.39;
                if (!offshoreColumn(x + (int) Math.round(Math.cos(a) * r), z + (int) Math.round(Math.sin(a) * r))) return false;
            }
        }
        return true;
    }

    private static boolean offshoreColumn(int x, int z) {
        var y = ArchipelagoTopology.targetSurfaceY(x, z, true);
        return y.isEmpty() || y.getAsInt() < ArchipelagoTopology.SEA_LEVEL - 2;
    }
}
