package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The end of one of the five pipes on the wall of the Prisma Core's hall, one for each region's bell. */
public class LabyrinthPipeLightBlock extends BellProgressBlock {
    public LabyrinthPipeLightBlock(Properties properties) {
        super(properties);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BellProgressBlockEntity(pos, state);
    }
}
