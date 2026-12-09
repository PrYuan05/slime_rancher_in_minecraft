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
            for (int x = Math.max(x0, t.minX); x <= Math.min(x1, t.maxX); x++) {
                for (int z = Math.max(z0, t.minZ); z <= Math.min(z1, t.maxZ); z++) {
                    t.column(x, z, col);
                    for (int i = 0; i < col.length; i++) {
                        if (col[i] == null) continue;
                        int y = ArchipelagoTerrain.BASE_Y + t.minY + i;
                        if (y < minY || y > maxY) continue;
                        level.setBlock(p.set(x, y, z), pal.get(col[i]), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                        any = true;
                    }
                }
            }
        }
        return any;
    }
}
