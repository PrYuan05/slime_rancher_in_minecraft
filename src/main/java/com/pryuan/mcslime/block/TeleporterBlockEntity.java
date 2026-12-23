package com.pryuan.mcslime.block;

import com.pryuan.mcslime.ranch.TeleporterSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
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

    /**
     * Once a second (staggered by position): set {@link TeleporterBlock#LINKED} to whether another teleporter is on
     * this one's channel, so the client knows to show the sphere. Covers partners placed, broken or re-channelled
     * anywhere, loaded or not.
     */
    static void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        if ((level.getGameTime() + (pos.asLong() & 15L)) % 20L != 0L) return;
        String dim = level.dimension().identifier().toString();
        TeleporterSavedData pads = TeleporterSavedData.get(level);
        pads.know(state.getValue(TeleporterBlock.CHANNEL), dim, pos);
        boolean linked = pads.findPartner(state.getValue(TeleporterBlock.CHANNEL), dim, pos).isPresent();
        if (linked != state.getValue(TeleporterBlock.LINKED))
            level.setBlock(pos, state.setValue(TeleporterBlock.LINKED, linked), 3);
    }
}
