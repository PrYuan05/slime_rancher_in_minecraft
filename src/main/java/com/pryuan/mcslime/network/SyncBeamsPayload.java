package com.pryuan.mcslime.network;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.BeamSegment;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork.End;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * S2C: the radiant beams of a level, by light source; no legs for a source means its beam is gone.
 *
 * @param all these are all the beams there are (a player arriving), not just the ones that changed
 */
public record SyncBeamsPayload(ResourceKey<Level> level, boolean all, Map<BlockPos, List<BeamSegment>> beams) implements CustomPacketPayload {
    public static final Type<SyncBeamsPayload> TYPE = new Type<>(McSlimeMod.id("sync_beams"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SyncBeamsPayload> STREAM_CODEC = CustomPacketPayload.codec(SyncBeamsPayload::write, SyncBeamsPayload::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeResourceKey(level);
        buf.writeBoolean(all);
        buf.writeVarInt(beams.size());
        beams.forEach((source, legs) -> {
            buf.writeBlockPos(source);
            buf.writeVarInt(legs.size());
            for (BeamSegment s : legs) {
                buf.writeBlockPos(s.from());
                buf.writeBlockPos(s.to());
                buf.writeEnum(s.end());
                Vec3.STREAM_CODEC.encode(buf, s.start());
                Vec3.STREAM_CODEC.encode(buf, s.tip());
            }
        });
    }

    private static SyncBeamsPayload read(RegistryFriendlyByteBuf buf) {
        ResourceKey<Level> level = buf.readResourceKey(Registries.DIMENSION);
        boolean all = buf.readBoolean();
        Map<BlockPos, List<BeamSegment>> beams = new HashMap<>();
        for (int n = buf.readVarInt(); n > 0; n--) {
            BlockPos source = buf.readBlockPos();
            List<BeamSegment> legs = new ArrayList<>();
            for (int k = buf.readVarInt(); k > 0; k--)
                legs.add(new BeamSegment(buf.readBlockPos(), buf.readBlockPos(), buf.readEnum(End.class), Vec3.STREAM_CODEC.decode(buf), Vec3.STREAM_CODEC.decode(buf)));
            beams.put(source, legs);
        }
        return new SyncBeamsPayload(level, all, beams);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
