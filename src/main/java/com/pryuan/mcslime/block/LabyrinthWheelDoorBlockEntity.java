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

/** A {@link LabyrinthWheelDoorBlock}'s gate flag: once it is unlocked (the orb charged) the block goes. */
public class LabyrinthWheelDoorBlockEntity extends BlockEntity {
    private String gateId = "";

    public LabyrinthWheelDoorBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.LABYRINTH_WHEEL_DOOR.get(), pos, state);
    }

    public String getGateId() { return gateId; }

    public void setGateId(String gateId) {
        this.gateId = gateId == null ? "" : gateId;
        setChanged();
    }

    /** Every 10 ticks, all the door's blocks on the same tick, so it opens at once. */
    static void serverTick(ServerLevel sl, BlockPos pos, LabyrinthWheelDoorBlockEntity be) {
        if (sl.getGameTime() % 10L != 0L || be.gateId.isEmpty()) return;
        if (ProgressionSavedData.get(sl).isFlagUnlocked(be.gateId)) {
            sl.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putString("GateId", gateId);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        gateId = in.getStringOr("GateId", "");
    }
}
