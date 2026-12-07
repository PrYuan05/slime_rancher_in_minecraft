package com.pryuan.mcslime.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Keeps rigid jigsaw pieces from floating. Multi-piece surface ruins inherit their height from the piece
 * they attach to, so when the land drops away (valleys, cliff edges, water) a piece hangs in the air.
 * After a piece is processed this looks at the natural terrain under its base layer:
 * <ul>
 *   <li>small gaps (up to {@code max_gap}) are filled with a masonry foundation down to the ground;</li>
 *   <li>pieces mostly over water, or with large parts hanging over a deep drop, are dropped entirely,
 *       which reads as a broken-off ruin instead of a floating one.</li>
 * </ul>
 * Terrain is read from the chunk generator's base height (not the world), so every chunk a piece spans
 * reaches the same decision and a piece is never half-placed.
 */
public record GroundFitProcessor(int maxGap) implements StructureProcessor {
    public static final MapCodec<GroundFitProcessor> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            com.mojang.serialization.Codec.intRange(0, 32).optionalFieldOf("max_gap", 6).forGetter(GroundFitProcessor::maxGap)
    ).apply(inst, GroundFitProcessor::new));

    public static final DeferredRegister<MapCodec<? extends StructureProcessor>> PROCESSORS =
            DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, McSlimeMod.MODID);
    public static final DeferredHolder<MapCodec<? extends StructureProcessor>, MapCodec<GroundFitProcessor>> GROUND_FIT =
            PROCESSORS.register("ground_fit", () -> CODEC);

    /** Share of base columns that may hang over a deep drop before the piece is dropped. */
    private static final double MAX_DEEP_SHARE = 0.2;
    /** Share of base columns that may sit over water before the piece is dropped. */
    private static final double MAX_WATER_SHARE = 0.25;

    @Override
    public MapCodec<? extends StructureProcessor> codec() {
        return CODEC;
    }

    @Override
    public List<StructureBlockInfo> finalizeProcessing(ServerLevelAccessor level, BlockPos offset, BlockPos pos,
                                                       List<StructureBlockInfo> original, List<StructureBlockInfo> processed,
                                                       StructurePlaceSettings settings) {
        if (processed.isEmpty()) return processed;
        int minY = Integer.MAX_VALUE;
        for (StructureBlockInfo info : processed) {
            if (!info.state().isAir()) minY = Math.min(minY, info.pos().getY());
        }
        if (minY == Integer.MAX_VALUE) return processed;

        // Base layer: the lowest solid block of every column that starts within 1 block of the piece's floor.
        Map<Long, StructureBlockInfo> base = new HashMap<>();
        for (StructureBlockInfo info : processed) {
            BlockState st = info.state();
            if (st.isAir() || !st.getFluidState().isEmpty() || info.pos().getY() > minY + 1) continue;
            long key = BlockPos.asLong(info.pos().getX(), 0, info.pos().getZ());
            StructureBlockInfo cur = base.get(key);
            if (cur == null || info.pos().getY() < cur.pos().getY()) base.put(key, info);
        }
        if (base.isEmpty()) return processed;

        ChunkGenerator gen = level.getLevel().getChunkSource().getGenerator();
        RandomState rs = level.getLevel().getChunkSource().randomState();
        int deep = 0, water = 0;
        List<int[]> fills = new ArrayList<>();          // x, z, top y to fill, bottom y to fill
        for (StructureBlockInfo info : base.values()) {
            int x = info.pos().getX(), z = info.pos().getZ();
            int surface = gen.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, rs);   // first air above land/water
            int floor = gen.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, rs);       // first air above solid ground
            if (surface > floor + 1) water++;
            int gap = info.pos().getY() - floor;       // air blocks between the piece and solid ground
            if (gap > maxGap) deep++;
            if (gap > 0) fills.add(new int[]{x, z, info.pos().getY() - 1, floor});
        }
        int n = base.size();
        if (water > n * MAX_WATER_SHARE || deep > n * MAX_DEEP_SHARE) {
            return new ArrayList<>();                   // would float: leave this part of the ruin out
        }

        List<StructureBlockInfo> out = new ArrayList<>(processed);
        BlockState[] foundation = {Blocks.TUFF_BRICKS.defaultBlockState(), Blocks.COBBLED_DEEPSLATE.defaultBlockState(),
                Blocks.TUFF.defaultBlockState()};
        for (int[] f : fills) {
            int bottom = Math.max(f[3], f[2] - maxGap - 2);
            for (int y = f[2]; y >= bottom; y--) {
                int pick = Math.floorMod(f[0] * 31 + y * 17 + f[1] * 13, foundation.length);
                out.add(new StructureBlockInfo(new BlockPos(f[0], y, f[1]), foundation[pick], null));
            }
        }
        return out;
    }
}
