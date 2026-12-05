package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A layer of Ash, 1 to 8 high like snow (place more on top to thicken it). Unlike snow it never melts.
 * A Fire slime that snuffs out leaves one behind, and Fire slimes count ash on the ground as part of their habitat.
 */
public class AshLayerBlock extends SnowLayerBlock {
    public AshLayerBlock(BlockBehaviour.Properties props) {
        super(props);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        // ash does not melt
    }

    /** Drops one ash layer on the ground at pos (thickening a layer already there); false if nothing could go there. */
    public static boolean addLayer(ServerLevel level, BlockPos pos, Block layer) {
        BlockState here = level.getBlockState(pos);
        if (here.is(layer)) {
            int n = here.getValue(LAYERS);
            if (n >= MAX_HEIGHT) return false;
            level.setBlock(pos, here.setValue(LAYERS, n + 1), Block.UPDATE_ALL);
            return true;
        }
        if (!here.canBeReplaced() || !here.getFluidState().isEmpty()) return false;
        BlockState put = layer.defaultBlockState();
        if (!put.canSurvive(level, pos)) return false;
        level.setBlock(pos, put, Block.UPDATE_ALL);
        return true;
    }
}
