package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Water gate block entity (both kinds): holds no data; the gate moves with the game time. */
public class LabyrinthWaterGateBlockEntity extends BlockEntity {
    public LabyrinthWaterGateBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.LABYRINTH_WATER_GATE.get(), pos, state);
    }
}
