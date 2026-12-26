package com.pryuan.mcslime.block;

import com.pryuan.mcslime.block.LabyrinthCopperGateBlock.Gate;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** A {@link WaterworksGateBlock}'s first cell: when the gate began to sink, and its cells' way open as it goes. As long as the copper gate's, for the sound's sake. */
public class WaterworksGateBlockEntity extends BlockEntity {
    public static final int SINK = LabyrinthCopperGateBlockEntity.SINK;
    private static final long NOT_YET = -1L;
    private long start = NOT_YET;

    public WaterworksGateBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.WATERWORKS_GATE.get(), pos, state);
    }

    private WaterworksGateBlock.@Nullable Size size() {
        return getBlockState().getBlock() instanceof WaterworksGateBlock block ? block.size : null;
    }

    /** How far down a gate of this size is {@code ticks} after it began, in blocks. */
    public static float depth(WaterworksGateBlock.Size size, float ticks) {
        return size.way() * LabyrinthCopperGateBlockEntity.depth(ticks) / LabyrinthCopperGateBlock.HEIGHT;
    }

    /** How far down it is now, in blocks. */
    public float depthNow(float partialTick) {
        WaterworksGateBlock.Size size = size();
        return size == null || level == null || start == NOT_YET ? 0.0F : depth(size, level.getGameTime() - start + partialTick);
    }

    void sink(ServerLevel level) {
        if (start == level.getGameTime()) return;            // its cells' neighbours ask again while they change
        start = level.getGameTime();
        setChanged();
        BlockPos middle = worldPosition.above(2);
        level.playSound(null, middle.getX(), middle.getY(), middle.getZ(), McSlimeSounds.LABYRINTH_GRATE_DOOR_MOVE.get(), SoundSource.BLOCKS, 1.5F, 1.0F);
        set(level, 0, Gate.SINKING);
    }

    void serverTick(ServerLevel level) {
        WaterworksGateBlock.Size size = size();
        if (size == null) return;
        float top = size.height() - depthNow(0.0F) - size.sill / 16.0F;    // what still stands over the sill
        set(level, Math.max(0, (int) Math.ceil(top - 1e-3F)), Gate.OPEN);
    }

    /** Sets the cells of the row {@code from} and those over it. This cell comes last: open, it ticks no more. */
    private void set(ServerLevel level, int from, Gate gate) {
        if (!(getBlockState().getBlock() instanceof WaterworksGateBlock block)) return;
        List<BlockPos> cells = new ArrayList<>();
        block.cells(worldPosition, getBlockState().getValue(WaterworksGateBlock.AXIS)).forEach((p, shut) -> {
            if (p.getY() - worldPosition.getY() >= from && !p.equals(worldPosition) && WaterworksGateBlock.sameCell(level.getBlockState(p), shut)) cells.add(p);
        });
        if (from == 0) cells.add(worldPosition);
        for (BlockPos p : cells) {
            BlockState s = level.getBlockState(p);
            if (s.getValue(WaterworksGateBlock.GATE) != gate) level.setBlock(p, s.setValue(WaterworksGateBlock.GATE, gate), Block.UPDATE_ALL);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (start != NOT_YET) out.putLong("Start", start);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        start = in.getLongOr("Start", NOT_YET);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
