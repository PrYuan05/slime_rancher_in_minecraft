package com.pryuan.mcslime.network;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.progression.RegionMap;
import com.pryuan.mcslime.world.archipelago.RegionMapBaker;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.io.ByteArrayOutputStream;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * 區域地圖的網路：client 打開地圖時要底圖（{@link Request}），server 算好後回傳壓縮過的底圖（{@link Raster}）。
 * 底圖只看種子，所以 client 拿到一次就留著，換世界才再要。
 */
public final class RegionMapPayloads {
    private RegionMapPayloads() {}

    /** C2S: the client wants the Rainbow Island map. */
    public record Request() implements CustomPacketPayload {
        public static final Type<Request> TYPE = new Type<>(McSlimeMod.id("region_map_request"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Request> STREAM_CODEC = StreamCodec.unit(new Request());

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** S2C: the map raster, deflated ({@link RegionMap#SIZE} squared bytes once inflated). */
    public record Raster(int size, byte[] deflated) implements CustomPacketPayload {
        public static final Type<Raster> TYPE = new Type<>(McSlimeMod.id("region_map_raster"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Raster> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Raster::size,
                ByteBufCodecs.byteArray(1 << 20), Raster::deflated,
                Raster::new);

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }

        public byte[] inflate() {
            byte[] out = new byte[size * size];
            Inflater inf = new Inflater();
            try {
                inf.setInput(deflated);
                int n = 0;
                while (n < out.length && !inf.finished()) n += inf.inflate(out, n, out.length - n);
            } catch (java.util.zip.DataFormatException e) {
                McSlimeMod.LOGGER.warn("[RegionMap] bad raster: {}", e.toString());
            } finally {
                inf.end();
            }
            return out;
        }
    }

    static byte[] deflate(byte[] raw) {
        Deflater d = new Deflater(Deflater.BEST_COMPRESSION);
        d.setInput(raw);
        d.finish();
        ByteArrayOutputStream bos = new ByteArrayOutputStream(raw.length / 8);
        byte[] buf = new byte[16384];
        while (!d.finished()) bos.write(buf, 0, d.deflate(buf));
        d.end();
        return bos.toByteArray();
    }

    /** Sends the raster once it is baked (right away if it is). */
    public static void sendRaster(ServerPlayer sp) {
        var server = sp.level().getServer();
        if (server == null) return;
        long seed = server.overworld().getSeed();
        RegionMapBaker.start(seed).thenAccept(raw -> server.execute(() -> {
            if (sp.connection != null && !sp.isRemoved())
                PacketDistributor.sendToPlayer(sp, new Raster(RegionMap.SIZE, deflate(raw)));
        }));
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToServer(Request.TYPE, Request.STREAM_CODEC, (payload, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer sp) sendRaster(sp);
        }));
        registrar.playToClient(Raster.TYPE, Raster.STREAM_CODEC, (payload, ctx) -> ctx.enqueueWork(() ->
                com.pryuan.mcslime.client.map.RegionMapClient.acceptRaster(payload.size(), payload.inflate())));
    }
}
