package com.pryuan.mcslime.world.archipelago;

import com.mojang.serialization.MapCodec;
import com.pryuan.mcslime.world.terrain.IceSculpture;
import com.pryuan.mcslime.world.terrain.Mat;
import com.pryuan.mcslime.world.terrain.TerrainKitBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;

import java.util.List;
import java.util.Map;

/**
 * Decoration feature: Powderfall's skyline of giant ice (the wave arch, the hooked fang, the rib arch and the monolith
 * peaks), far taller than the terrain kit's box. Each decorated chunk fills its own share of every landmark that
 * reaches it, column by column; the landmarks are planned once per seed when the archipelago binds. Plain block
 * placement at worldgen only: nothing here runs again at day or night.
 */
public record GlacierSkyline() implements Feature {
    public static final MapCodec<GlacierSkyline> CODEC = MapCodec.unit(GlacierSkyline::new);

    @Override
    public MapCodec<? extends Feature> codec() {
        return CODEC;
    }

    @Override
    public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
        List<IceSculpture> towers = ArchipelagoTerrain.glacierSkyline();
        if (towers.isEmpty()) return false;
        int x0 = origin.getX() & ~15, z0 = origin.getZ() & ~15, x1 = x0 + 15, z1 = z0 + 15;
        Map<Mat, BlockState> pal = TerrainKitBuilder.palette();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int minY = level.getMinY(), maxY = level.getMaxY();
        boolean any = false;
        for (IceSculpture t : towers) {
            if (!t.reaches(x0, z0, x1, z1)) continue;
            Mat[] col = new Mat[t.maxY - t.minY + 1];
            byte[] shape = new byte[col.length];
            for (int x = Math.max(x0, t.minX); x <= Math.min(x1, t.maxX); x++) {
                for (int z = Math.max(z0, t.minZ); z <= Math.min(z1, t.maxZ); z++) {
                    t.column(x, z, col, shape);
                    for (int i = 0; i < col.length; i++) {
                        if (col[i] == null) continue;
                        int y = ArchipelagoTerrain.BASE_Y + t.minY + i;
                        if (y < minY || y > maxY) continue;
                        level.setBlock(p.set(x, y, z), state(pal.get(col[i]), col[i], shape[i]), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                        any = true;
                    }
                    // every landmark stands in the ground: a column that ends just above the terrain (a monolith up to
                    // FOOTING above a terrace step or dip, any other ice up to 3 above a slope) is carried down to the
                    // first solid block, then sunk one or two blocks into it. Deeper gaps are intended overhangs (the
                    // wave's tunnel and curl, the peaks' leaning prisms) and hanging icicles never reach down.
                    int low = 0;
                    while (low < col.length && col[low] == null) low++;
                    if (low < col.length && GROUNDED.contains(col[low])) {
                        BlockState fill = pal.get(col[low]);
                        int reach = col[low] == Mat.MONOLITH_ICE ? FOOTING : 3;
                        int top = ArchipelagoTerrain.BASE_Y + t.minY + low - 1, y = top;
                        while (y > minY && top - y < reach && openBelow(level.getBlockState(p.set(x, y, z)))) y--;
                        BlockState ground = level.getBlockState(p.set(x, y, z));
                        if (top - y < reach && ground.isSolid() && ground.getFluidState().isEmpty()) {
                            int sink = 1 + (int) ((x * 0x9E3779B1L ^ z * 0x85EBCA77L) >>> 7 & 1);   // 1 or 2 deep
                            for (int fy = top; fy > y - sink && fy > minY; fy--) {
                                level.setBlock(p.set(x, fy, z), fill, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                                any = true;
                            }
                        }
                    }
                }
            }
        }
        // aurora seams in the gaps, settled onto the first open ground near the planned height
        BlockState crack = pal.get(Mat.AURORA_CRACK);
        for (IceSculpture t : towers) {
            if (!t.reaches(x0, z0, x1, z1)) continue;
            for (int[] g : t.glows()) {
                if (g[0] < x0 || g[0] > x1 || g[2] < z0 || g[2] > z1) continue;
                int y0 = ArchipelagoTerrain.BASE_Y + g[1];
                for (int y = y0 + 6; y >= y0 - 6; y--) {
                    BlockState here = level.getBlockState(p.set(g[0], y, g[2]));
                    if (!here.isAir()) continue;
                    BlockState below = level.getBlockState(p.set(g[0], y - 1, g[2]));
                    if (below.isAir() || !below.getFluidState().isEmpty() || !below.isSolid()) continue;
                    level.setBlock(p.set(g[0], y, g[2]), crack, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    any = true;
                    break;
                }
            }
        }
        return any;
    }

    /** Landmark materials whose lowest block is grounded (icicle tips and seams hang or lie loose). */
    private static final java.util.Set<Mat> GROUNDED = java.util.EnumSet.of(Mat.MONOLITH_ICE, Mat.GLACIER_ICE_CORE,
            Mat.GLACIER_DEEP_ICE, Mat.GLACIER_SNOW_CAP);

    /** How far a monolith column is carried down to meet the ground. */
    private static final int FOOTING = 16;

    /** Air, a fluid or something soft (snow layer, grass, flowers) the footing may replace. */
    private static boolean openBelow(BlockState st) {
        return st.isAir() || !st.getFluidState().isEmpty() || st.canBeReplaced();
    }

    private static final net.minecraft.core.Direction[] FACING = {net.minecraft.core.Direction.NORTH,
            net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.WEST};
    private static final net.minecraft.world.level.block.state.properties.StairsShape[] CORNER = {
            net.minecraft.world.level.block.state.properties.StairsShape.STRAIGHT,
            net.minecraft.world.level.block.state.properties.StairsShape.OUTER_LEFT,
            net.minecraft.world.level.block.state.properties.StairsShape.OUTER_RIGHT};

    /** The chamfer block for a shape code from {@link IceSculpture#column(int, int, Mat[], byte[])}. */
    static BlockState state(BlockState full, Mat mat, byte code) {
        if (code == IceSculpture.FULL) return full;
        Block stairs, slab;
        if (mat == Mat.MONOLITH_ICE) {
            stairs = com.pryuan.mcslime.registry.McSlimeBlocks.CHISELED_MONOLITH_ICE_STAIRS.get();
            slab = com.pryuan.mcslime.registry.McSlimeBlocks.CHISELED_MONOLITH_ICE_SLAB.get();
        } else if (mat == Mat.GLACIER_SNOW_CAP) {
            stairs = com.pryuan.mcslime.registry.McSlimeBlocks.GLACIER_SNOW_CAP_STAIRS.get();
            slab = com.pryuan.mcslime.registry.McSlimeBlocks.GLACIER_SNOW_CAP_SLAB.get();
        } else {
            return full;
        }
        if (code == IceSculpture.SLAB) return slab.defaultBlockState();
        int c = code - 2;
        return stairs.defaultBlockState()
                .setValue(net.minecraft.world.level.block.StairBlock.FACING, FACING[c / 3])
                .setValue(net.minecraft.world.level.block.StairBlock.SHAPE, CORNER[c % 3]);
    }
}
