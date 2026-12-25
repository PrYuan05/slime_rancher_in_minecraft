package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** When a {@link LabyrinthTowerGateBlock} began to sink, and the barriers where its leaf is. When the leaf is down the block goes too. */
public class LabyrinthTowerGateBlockEntity extends BlockEntity {
    /** How long the leaf sinks, in ticks: SR2's lower ones about 2 s, the upper ones 1.5 s. */
    public static final int LOW = 40, TALL = 32;
    private static final long NOT_YET = -1L;
    private long start = NOT_YET;
    /** Whether the barriers are there, as far as this knows since it was loaded. */
    private boolean set;

    public LabyrinthTowerGateBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.LABYRINTH_TOWER_GATE.get(), pos, state);
    }

    private boolean tall() {
        return getBlockState().getValue(LabyrinthTowerGateBlock.TALL);
    }

    private int time() {
        return tall() ? TALL : LOW;
    }

    /** How far down the leaf is now, in blocks. */
    public float depthNow(float partialTick) {
        if (level == null || start == NOT_YET) return 0.0F;
        float ticks = (level.getGameTime() - start + partialTick) * LabyrinthCopperGateBlockEntity.SINK / time();
        return LabyrinthCopperGateBlockEntity.depth(ticks) / LabyrinthCopperGateBlock.HEIGHT * (float) (LabyrinthTowerGateBlock.top(tall(), 0) + 0.25);
    }

    void sink(ServerLevel level) {
        start = level.getGameTime();
        setChanged();
        BlockPos middle = LabyrinthTowerGateBlock.cell(worldPosition, getBlockState().getValue(LabyrinthTowerGateBlock.FACING), 4, 3);
        // SR2's own (door_laby_watergate_open_01) is in the mod only slowed down for the great gate: until then the grate's
        level.playSound(null, middle, McSlimeSounds.LABYRINTH_GRATE_DOOR_MOVE.get(), SoundSource.BLOCKS, 1.5F, 1.1F);
        level.setBlock(worldPosition, getBlockState().setValue(LabyrinthTowerGateBlock.SINKING, true), Block.UPDATE_CLIENTS);
    }

    void serverTick(ServerLevel level) {
        if (start == NOT_YET && set) return;
        if (start != NOT_YET && level.getGameTime() - start >= time()) {
            level.removeBlock(worldPosition, false);                                 // takes the last barriers with it
            return;
        }
        set = walls(level, depthNow(0.0F));
    }

    /** Barriers in the cells that the leaf fills when it is so far down, and no others. Only cells with nothing else in them. False if some are not loaded. */
    private boolean walls(ServerLevel level, double depth) {
        Direction facing = getBlockState().getValue(LabyrinthTowerGateBlock.FACING);
        boolean all = true;
        for (int right = 0; right < LabyrinthTowerGateBlock.REACH; right++) for (int up = right == 0 ? 1 : 0; up < LabyrinthTowerGateBlock.REACH; up++) {
            BlockPos p = LabyrinthTowerGateBlock.cell(worldPosition, facing, right, up);
            if (!level.isLoaded(p)) { all = false; continue; }
            boolean shut = LabyrinthTowerGateBlock.covers(tall(), right, up, depth);
            BlockState now = level.getBlockState(p);
            if (shut && now.isAir()) {
                LabyrinthWaterGateBlockEntity.pushOut(level, p, facing);
                level.setBlock(p, Blocks.BARRIER.defaultBlockState(), Block.UPDATE_CLIENTS);
            } else if (!shut && now.is(Blocks.BARRIER) && LabyrinthTowerGateBlock.covers(tall(), right, up, 0)) {
                level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        return all;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel sl) walls(sl, Double.MAX_VALUE);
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
