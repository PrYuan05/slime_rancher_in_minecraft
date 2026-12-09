package com.pryuan.mcslime.world.archkit;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Worldgen sink for one chunk's decoration: a part runs whole (so its hashes and shapes match in every chunk it
 * crosses) but only the blocks inside this chunk are written. Reads reach the neighbouring chunks the decoration
 * region holds; farther ones read as air. Stairs, walls, bars and vines are marked for post-processing so their
 * shapes settle once the neighbouring chunks have placed their share of the part.
 */
public final class ClipSink implements ArchSink {
    private final WorldGenLevel level;
    private final int cx, cz, minY, maxY;
    private final boolean floating;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private int written;

    public ClipSink(WorldGenLevel level, int chunkX, int chunkZ, boolean floating) {
        this.level = level;
        this.cx = chunkX;
        this.cz = chunkZ;
        this.minY = level.getMinY();
        this.maxY = level.getMaxY();
        this.floating = floating;
    }

    @Override
    public BlockState get(int x, int y, int z) {
        if (y < minY || y > maxY || Math.abs((x >> 4) - cx) > 1 || Math.abs((z >> 4) - cz) > 1) return Blocks.AIR.defaultBlockState();
        return level.getBlockState(pos.set(x, y, z));
    }

    @Override
    public void set(int x, int y, int z, BlockState state) {
        if ((x >> 4) != cx || (z >> 4) != cz || y < minY || y > maxY) return;
        BlockPos p = new BlockPos(x, y, z);
        level.setBlock(p, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        written++;
        Block b = state.getBlock();
        if (b instanceof StairBlock || b instanceof WallBlock || b instanceof IronBarsBlock || b instanceof VineBlock || b instanceof ChainBlock)
            level.getChunk(p).markPosForPostProcessing(p);
    }

    @Override
    public boolean floating() { return floating; }

    @Override
    public boolean covers(int x, int z) { return (x >> 4) == cx && (z >> 4) == cz; }

    /** Blocks written so far (diagnostics). */
    public int written() { return written; }

    /** True when a part's horizontal box (inclusive) reaches this chunk. */
    public static boolean reaches(int chunkX, int chunkZ, int x0, int z0, int x1, int z1) {
        int bx = chunkX << 4, bz = chunkZ << 4;
        return x1 >= bx && x0 <= bx + 15 && z1 >= bz && z0 <= bz + 15;
    }
}
