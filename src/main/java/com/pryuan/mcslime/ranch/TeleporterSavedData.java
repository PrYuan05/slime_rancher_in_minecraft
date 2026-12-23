package com.pryuan.mcslime.ranch;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * World-level registry of placed Teleporter gadgets grouped by SR2 color channel (0..7).
 * Supports bidirectional pairing across chunks and dimensions.
 */
public class TeleporterSavedData extends SavedData {
    public record Endpoint(int channel, String dimensionId, BlockPos pos) {
        public static final Codec<Endpoint> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.INT.fieldOf("channel").forGetter(Endpoint::channel),
                Codec.STRING.fieldOf("dimension").forGetter(Endpoint::dimensionId),
                BlockPos.CODEC.fieldOf("pos").forGetter(Endpoint::pos)
        ).apply(inst, Endpoint::new));
    }

    public static final Codec<TeleporterSavedData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Endpoint.CODEC.listOf().fieldOf("endpoints").forGetter(d -> List.copyOf(d.endpoints))
    ).apply(inst, list -> {
        TeleporterSavedData data = new TeleporterSavedData();
        data.endpoints.addAll(list);
        return data;
    }));

    public static final SavedDataType<TeleporterSavedData> TYPE = new SavedDataType<>(
            McSlimeMod.id("teleporters"),
            TeleporterSavedData::new,
            CODEC
    );

    private final List<Endpoint> endpoints = new ArrayList<>();

    public static TeleporterSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public void register(int channel, String dimensionId, BlockPos pos) {
        endpoints.removeIf(e -> e.dimensionId().equals(dimensionId) && e.pos().equals(pos));
        endpoints.add(new Endpoint(channel & 7, dimensionId, pos.immutable()));
        setDirty();
    }

    public void unregister(String dimensionId, BlockPos pos) {
        if (endpoints.removeIf(e -> e.dimensionId().equals(dimensionId) && e.pos().equals(pos))) {
            setDirty();
        }
    }

    /** Forgets every pad of a level that has been laid again; returns how many there were. */
    public int forgetLevel(String dimensionId) {
        int before = endpoints.size();
        if (endpoints.removeIf(e -> e.dimensionId().equals(dimensionId))) setDirty();
        return before - endpoints.size();
    }

    public Optional<Endpoint> findPartner(int channel, String dimensionId, BlockPos selfPos) {
        int ch = channel & 7;
        for (Endpoint ep : endpoints) {
            if (ep.channel() == ch && !(ep.dimensionId().equals(dimensionId) && ep.pos().equals(selfPos))) {
                return Optional.of(ep);
            }
        }
        return Optional.empty();
    }

    public int countChannel(int channel) {
        int ch = channel & 7;
        int n = 0;
        for (Endpoint ep : endpoints) {
            if (ep.channel() == ch) n++;
        }
        return n;
    }
}
