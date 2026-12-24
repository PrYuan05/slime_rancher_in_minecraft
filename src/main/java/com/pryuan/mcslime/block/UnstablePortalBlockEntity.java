package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Where an {@link UnstablePortalBlock}'s golden ball is drawn (UnstablePortalRenderer). It keeps nothing. */
public class UnstablePortalBlockEntity extends BlockEntity {
    /** The game time at which the renderer first saw it, for its growing; on the client only. */
    public long seen = -1L;

    public UnstablePortalBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.UNSTABLE_PORTAL.get(), pos, state);
    }
}
