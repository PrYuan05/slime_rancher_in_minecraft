package com.pryuan.mcslime.slime;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeConfig;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Per-world SavedData persisting Slime Rancher 2's Shuffle Bag state for Radiant (shiny) slime spawns.
 */
public class RadiantSavedData extends SavedData {
    private record BagEntry(String speciesId, int spawned, int radiantIdx, int bagSize) {
        static final Codec<BagEntry> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                Codec.STRING.fieldOf("species").forGetter(BagEntry::speciesId),
                Codec.INT.fieldOf("spawned").forGetter(BagEntry::spawned),
                Codec.INT.fieldOf("radiant_idx").forGetter(BagEntry::radiantIdx),
                Codec.INT.fieldOf("bag_size").forGetter(BagEntry::bagSize)
        ).apply(inst, BagEntry::new));
    }

    public static final Codec<RadiantSavedData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            BagEntry.CODEC.listOf().fieldOf("bags").forGetter(data -> {
                List<BagEntry> list = new ArrayList<>();
                data.shuffleBag.getBags().forEach((species, st) ->
                        list.add(new BagEntry(species.getId(), st.spawnedCount, st.radiantIndex, st.bagSize)));
                return list;
            })
    ).apply(inst, list -> {
        RadiantSavedData data = new RadiantSavedData();
        for (BagEntry e : list) {
            data.shuffleBag.setBag(SlimeSpecies.byId(e.speciesId()), e.spawned(), e.radiantIdx(), e.bagSize());
        }
        return data;
    }));

    public static final SavedDataType<RadiantSavedData> TYPE = new SavedDataType<>(
            McSlimeMod.id("radiant_shuffle_bags"),
            RadiantSavedData::new,
            CODEC
    );

    private final RadiantShuffleBag shuffleBag = new RadiantShuffleBag();
    private final Random random = new Random();

    public static RadiantSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean rollNextSpawn(SlimeSpecies species) {
        boolean result = shuffleBag.rollNextSpawn(species, McSlimeConfig.RADIANT_BAG_MULTIPLIER.getAsDouble(), random);
        setDirty();
        return result;
    }
}
