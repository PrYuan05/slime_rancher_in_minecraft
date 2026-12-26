package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Keeps a {@link BellProgressBlock} on the list of those that a rung bell tells, and has it look when its chunk is loaded. */
public class BellProgressBlockEntity extends BlockEntity {
    public BellProgressBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.BELL_PROGRESS.get(), pos, state);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (!(level instanceof ServerLevel sl)) return;
        LabyrinthBells.loaded(sl, worldPosition);
        sl.scheduleTick(worldPosition, getBlockState().getBlock(), 1);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel sl) LabyrinthBells.gone(sl, worldPosition);
    }
}
