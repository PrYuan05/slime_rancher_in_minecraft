package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** A {@link GordoBarrierBlock}'s Gordo (its link id): once that flag is unlocked (the Gordo burst) the block goes. */
public class GordoBarrierBlockEntity extends BlockEntity {
    private String linkId = "";

    public GordoBarrierBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.GORDO_BARRIER.get(), pos, state);
    }

    public String getLinkId() { return linkId; }

    public void setLinkId(String linkId) {
        this.linkId = linkId == null ? "" : linkId;
        setChanged();
    }

    static void serverTick(ServerLevel sl, BlockPos pos, GordoBarrierBlockEntity be) {
        if ((sl.getGameTime() + pos.asLong()) % 10L != 0L) return;
        if (be.linkId.isEmpty() || ProgressionSavedData.get(sl).isFlagUnlocked(be.linkId)) {
            sl.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("LinkId", linkId);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        linkId = in.getStringOr("LinkId", "");
    }
}
