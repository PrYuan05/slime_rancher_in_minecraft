package com.pryuan.mcslime.world.archkit;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/** Where arch-kit parts write their blocks: a live level now, a worldgen region or a template later. */
public interface ArchSink {
    BlockState get(int x, int y, int z);

    void set(int x, int y, int z, BlockState state);

    /**
     * True where parts hang in the air with nothing under them (the Grey Labyrinth's sky): foundation skirts are
     * skipped and parts close their undersides with corbels or an islet instead.
     */
    default boolean floating() { return false; }

    /** True when this sink writes column (x, z): ground work that reads the terrain can skip the rest. */
    default boolean covers(int x, int z) { return true; }

    /** Writes straight into a level without neighbour updates; {@link #finish()} then settles stair and wall shapes. */
    final class LevelSink implements ArchSink {
        private final LevelAccessor level;
        private final List<BlockPos> shaped = new ArrayList<>();

        public LevelSink(LevelAccessor level) { this.level = level; }

        @Override
        public BlockState get(int x, int y, int z) { return level.getBlockState(new BlockPos(x, y, z)); }

        @Override
        public void set(int x, int y, int z, BlockState state) {
            BlockPos p = new BlockPos(x, y, z);
            level.setBlock(p, state, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            Block b = state.getBlock();
            if (b instanceof StairBlock || b instanceof WallBlock || b instanceof IronBarsBlock) shaped.add(p);
        }

        /** Recomputes stair corners and wall/pane connections once every neighbour is in place. */
        public void finish() {
            for (BlockPos p : shaped) {
                BlockState st = level.getBlockState(p);
                BlockState up = Block.updateFromNeighbourShapes(st, level, p);
                if (up != st) level.setBlock(p, up, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            shaped.clear();
        }
    }
}
