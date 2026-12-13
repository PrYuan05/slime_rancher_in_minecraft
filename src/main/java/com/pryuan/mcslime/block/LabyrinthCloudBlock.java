package com.pryuan.mcslime.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A translucent cloud-sea tone block (Impossible Sky): walk-through, no occlusion like {@code labyrinth_cloud}, but the
 * faces it shares with any other cloud tone are skipped, so a big stacked mound only draws one translucent outer skin
 * (no inner grid, no stacking up to solid white).
 */
public class LabyrinthCloudBlock extends Block {
    public LabyrinthCloudBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction direction) {
        return adjacent.getBlock() instanceof LabyrinthCloudBlock || super.skipRendering(state, adjacent, direction);
    }
}
