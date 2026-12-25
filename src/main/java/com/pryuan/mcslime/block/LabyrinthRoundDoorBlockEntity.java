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
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/** The lowest middle cell of a {@link LabyrinthRoundDoorBlock}'s front, also of a {@link LabyrinthBronzeDoorBlock}'s: when the leaf began to sink, and the cells' way open as it goes. */
public class LabyrinthRoundDoorBlockEntity extends BlockEntity {
    /** How long the leaf sinks, in ticks, and how far the round door's does, in blocks: until its top is level with the tube's floor. */
    public static final int SINK = 46;
    public static final float DEPTH = 5.25F;
    /** How high the round door's shut leaf reaches over the door's middle, in blocks. */
    static final float TOP = 45.5F / 16.0F;
    private static final long NOT_YET = -1L;
    private long start = NOT_YET;

    public LabyrinthRoundDoorBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.LABYRINTH_ROUND_DOOR.get(), pos, state);
    }

    /** How far down the round door's leaf is {@code ticks} after it began, in blocks: it moves as the copper gate does. */
    public static float depth(float ticks) {
        return LabyrinthCopperGateBlockEntity.depth(ticks * LabyrinthCopperGateBlockEntity.SINK / SINK) * DEPTH / LabyrinthCopperGateBlock.HEIGHT;
    }

    /** The lowest row the leaf has left when it is {@code depth} blocks down, counted from the door's middle; over 2 while there is none. */
    static int clearFrom(float depth) {
        return clearFrom(depth, TOP, DEPTH);
    }

    static int clearFrom(float depth, float top, float drop) {
        return depth >= drop - 1e-3F ? -LabyrinthRoundDoorBlock.SIZE / 2 : Mth.ceil(top - depth + 0.5F);
    }

    private float drop() {
        return getBlockState().getBlock() instanceof LabyrinthRoundDoorBlock door ? door.drop() : DEPTH;
    }

    /** How far down it is now, in blocks. */
    public float depthNow(float partialTick) {
        return level == null || start == NOT_YET ? 0.0F : depth(level.getGameTime() - start + partialTick) * drop() / DEPTH;
    }

    /** The front's middle cell, the door's place. */
    public BlockPos middle() {
        return LabyrinthRoundDoorBlock.middleOf(getBlockState(), worldPosition);
    }

    void sink(ServerLevel level) {
        if (start == level.getGameTime()) return;            // its cells' neighbours ask again while they change
        start = level.getGameTime();
        setChanged();
        // SR2's own (door_laby_ornate_open_01) is not among the mod's sounds yet: until then the copper gate's stone and metal
        level.playSound(null, middle(), McSlimeSounds.LABYRINTH_GRATE_DOOR_MOVE.get(), SoundSource.BLOCKS, 1.5F, 1.2F);
        set(level, Integer.MIN_VALUE, Gate.SINKING);
    }

    void serverTick(ServerLevel level) {
        if (!(getBlockState().getBlock() instanceof LabyrinthRoundDoorBlock door)) return;
        set(level, clearFrom(start == NOT_YET ? door.drop() : depthNow(0.0F), door.top(), door.drop()), Gate.OPEN);
    }

    /** Sets the cells of the row {@code from} (counted from the door's middle) and of all over it. This cell comes last: open, it ticks no more. */
    private void set(ServerLevel level, int from, Gate gate) {
        if (!(getBlockState().getBlock() instanceof LabyrinthRoundDoorBlock block)) return;
        List<BlockPos> cells = new ArrayList<>();
        block.cells(middle(), getBlockState().getValue(LabyrinthRoundDoorBlock.FACING)).forEach((p, shut) -> {
            BlockState now = level.getBlockState(p);
            if (LabyrinthRoundDoorBlock.up(shut.getValue(LabyrinthRoundDoorBlock.PART)) >= from && LabyrinthRoundDoorBlock.sameCell(now, shut)
                    && now.getValue(LabyrinthRoundDoorBlock.GATE) != gate) cells.add(p);
        });
        if (cells.remove(worldPosition)) cells.add(worldPosition);
        for (BlockPos p : cells) level.setBlock(p, level.getBlockState(p).setValue(LabyrinthRoundDoorBlock.GATE, gate), Block.UPDATE_ALL);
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
