package com.pryuan.mcslime.block;

import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;

/** Lets the Prisma Core follow the labyrinth: splashed until it is purified, round and floating from then on ({@link PrismaCoreBlock}). Keeps nothing itself. */
public class PrismaCoreBlockEntity extends BlockEntity {
    /** How often it looks, in ticks. */
    private static final int EVERY = 20;
    private final Map<Boolean, Map<BlockPos, BlockState>> cells = new HashMap<>();
    /** On the client: the game time at which it changed before somebody's eyes. */
    private long changed = Long.MIN_VALUE / 2;

    public PrismaCoreBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.PRISMA_CORE.get(), pos, state);
    }

    void tick(ServerLevel level) {
        if (Math.floorMod(level.getGameTime() + worldPosition.asLong(), EVERY) == 0) tend(level);
    }

    /** What it does once a second. */
    public void tend(ServerLevel level) {
        PrismaCoreBlock.tend(level, this, ProgressionSavedData.get(level).isLabyrinthStabilized());
    }

    /** What stands where in one of its two shapes; read once. */
    Map<BlockPos, BlockState> cells(ServerLevel level, boolean calm) {
        return cells.computeIfAbsent(calm, c -> PrismaCoreBlock.cells(level, worldPosition, getBlockState().getValue(PrismaCoreBlock.FACING), c));
    }

    @Override
    public void setBlockState(BlockState state) {
        if (state.getValue(PrismaCoreBlock.FACING) != getBlockState().getValue(PrismaCoreBlock.FACING)) cells.clear();
        if (level != null && level.isClientSide() && state.getValue(PrismaCoreBlock.CALM) != getBlockState().getValue(PrismaCoreBlock.CALM)) changed = level.getGameTime();
        super.setBlockState(state);
    }

    /** On the client: how long ago it changed before somebody's eyes, in ticks. */
    public float sinceItChanged(float partialTick) {
        return level == null ? Float.MAX_VALUE : level.getGameTime() - changed + partialTick;
    }
}
