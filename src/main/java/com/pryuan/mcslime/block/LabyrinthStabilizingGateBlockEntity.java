package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** In the middle of a {@link LabyrinthStabilizingGateBlock}: it keeps nothing, its renderer draws what turns and shines there. */
public class LabyrinthStabilizingGateBlockEntity extends BlockEntity {
    public LabyrinthStabilizingGateBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.LABYRINTH_STABILIZING_GATE.get(), pos, state);
    }
}
