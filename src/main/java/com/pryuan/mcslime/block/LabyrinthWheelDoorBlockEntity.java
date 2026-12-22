package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

/** A {@link LabyrinthWheelDoorBlock}'s gate flag: once it is unlocked (the orb charged) the block goes. */
public class LabyrinthWheelDoorBlockEntity extends BlockEntity {
    /** The most blocks looked through for one door. */
    private static final int MOST = 4096;
    private String gateId = "";
    /** Since loading: seen while its gate was shut (a door found already open goes silently), and part of a door that has sounded. */
    private boolean seenShut, heard;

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
        if (!ProgressionSavedData.get(sl).isFlagUnlocked(be.gateId)) {
            be.seenShut = true;
        } else {
            if (be.seenShut && !be.heard) playOpening(sl, pos, be.gateId);
            sl.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
    }

    /** One sound for the whole door, from its middle: the first block to go finds the others and tells them. */
    private static void playOpening(ServerLevel sl, BlockPos from, String gate) {
        Set<BlockPos> door = new HashSet<>();
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        next.add(from.immutable());
        door.add(from.immutable());
        double x = 0, y = 0, z = 0;
        while (!next.isEmpty()) {
            BlockPos p = next.remove();
            ((LabyrinthWheelDoorBlockEntity) sl.getBlockEntity(p)).heard = true;
            x += p.getX() + 0.5; y += p.getY() + 0.5; z += p.getZ() + 0.5;
            for (BlockPos q : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
                if (door.size() >= MOST || door.contains(q) || !sl.isLoaded(q)) continue;
                if (!(sl.getBlockEntity(q) instanceof LabyrinthWheelDoorBlockEntity other) || !gate.equals(other.gateId)) continue;
                door.add(q.immutable());
                next.add(q.immutable());
            }
        }
        int n = door.size();
        sl.playSound(null, x / n, y / n, z / n, McSlimeSounds.LABYRINTH_WHEEL_DOOR_OPEN.get(), SoundSource.BLOCKS, 2.0F, 1.0F);   // 32 blocks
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
