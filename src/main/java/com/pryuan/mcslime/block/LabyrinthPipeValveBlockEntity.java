package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Handwheel valve block entity: holds no data; it only gives the wheel a renderer (it turns with the game time). */
public class LabyrinthPipeValveBlockEntity extends BlockEntity {
    public LabyrinthPipeValveBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.LABYRINTH_PIPE_VALVE.get(), pos, state);
    }
}
