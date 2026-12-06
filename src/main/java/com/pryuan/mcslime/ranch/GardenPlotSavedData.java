package com.pryuan.mcslime.ranch;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Persists the exact original blocks replaced when building a 9x9 Garden Plot (plus its corner Garden Dome),
 * so removing/canceling the garden restores every replaced block cleanly across reloads and restarts.
 */
public class GardenPlotSavedData extends SavedData {
    public record ReplacedBlock(BlockPos pos, BlockState state) {
        public static final Codec<ReplacedBlock> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                BlockPos.CODEC.fieldOf("pos").forGetter(ReplacedBlock::pos),
                BlockState.CODEC.fieldOf("state").forGetter(ReplacedBlock::state)
        ).apply(inst, ReplacedBlock::new));
    }

    public record GardenRecord(BlockPos center, BlockPos domePos, List<ReplacedBlock> replacedBlocks, int soilLevel) {
        public GardenRecord(BlockPos center, BlockPos domePos, List<ReplacedBlock> replacedBlocks) {
            this(center, domePos, replacedBlocks, 0);
        }

        public GardenRecord withSoilLevel(int level) {
            return new GardenRecord(center, domePos, replacedBlocks, Math.max(0, Math.min(2, level)));
        }

        public static final Codec<GardenRecord> CODEC = RecordCodecBuilder.create(inst -> inst.group(
                BlockPos.CODEC.fieldOf("center").forGetter(GardenRecord::center),
                BlockPos.CODEC.fieldOf("dome_pos").forGetter(GardenRecord::domePos),
                ReplacedBlock.CODEC.listOf().fieldOf("replaced").forGetter(GardenRecord::replacedBlocks),
                Codec.INT.optionalFieldOf("soil_level", 0).forGetter(GardenRecord::soilLevel)
        ).apply(inst, GardenRecord::new));

        public boolean contains(BlockPos p) {
            return Math.abs(p.getX() - center.getX()) <= 4
                    && Math.abs(p.getZ() - center.getZ()) <= 4
                    && Math.abs(p.getY() - center.getY()) <= 2;
        }
    }

    public static final Codec<GardenPlotSavedData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            GardenRecord.CODEC.listOf().optionalFieldOf("gardens", List.of()).forGetter(d -> d.gardens)
    ).apply(inst, list -> {
        GardenPlotSavedData data = new GardenPlotSavedData();
        data.gardens.addAll(list);
        return data;
    }));

    public static final SavedDataType<GardenPlotSavedData> TYPE = new SavedDataType<>(
            McSlimeMod.id("garden_plots"),
            GardenPlotSavedData::new,
            CODEC
    );

    private final List<GardenRecord> gardens = new ArrayList<>();

    public static GardenPlotSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public List<GardenRecord> getGardens() { return gardens; }

    public void addGarden(GardenRecord record) {
        gardens.removeIf(g -> g.center().equals(record.center()));
        gardens.add(record);
        setDirty();
    }

    @Nullable
    public GardenRecord findContaining(BlockPos pos) {
        for (GardenRecord g : gardens) {
            if (g.contains(pos) || g.domePos().equals(pos)) return g;
        }
        return null;
    }

    public void removeGarden(GardenRecord record) {
        if (gardens.remove(record)) {
            setDirty();
        }
    }
}
