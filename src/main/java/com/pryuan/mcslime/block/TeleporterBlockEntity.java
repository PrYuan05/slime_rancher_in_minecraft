package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Lightweight block entity for player-crafted {@link TeleporterBlock} gadgets.
 * Holds no extra state (color channel is read directly from {@link TeleporterBlock#CHANNEL})
 * and enables the client-side spinning base ring and translucent warped teleport sphere renderer.
 */
public class TeleporterBlockEntity extends BlockEntity {
    public TeleporterBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.TELEPORTER.get(), pos, state);
    }
}
