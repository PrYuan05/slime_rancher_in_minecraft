package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What of the last battle moves: a Tarr growth, the ball of water over a stand, the sprinkler and the barrier under it. It keeps nothing, the
 * block's state says all; client/render/CoreFightRenderer draws it.
 */
public class CoreFightPropBlockEntity extends BlockEntity {
    public CoreFightPropBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.CORE_FIGHT_PROP.get(), pos, state);
    }
}
