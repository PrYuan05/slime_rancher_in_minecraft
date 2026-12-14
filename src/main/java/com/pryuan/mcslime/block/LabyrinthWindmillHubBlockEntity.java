package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Windmill hub block entity: holds no data; it only gives the blades a renderer (they turn with the game time). */
public class LabyrinthWindmillHubBlockEntity extends BlockEntity {
    public LabyrinthWindmillHubBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.LABYRINTH_WINDMILL_HUB.get(), pos, state);
    }
}
