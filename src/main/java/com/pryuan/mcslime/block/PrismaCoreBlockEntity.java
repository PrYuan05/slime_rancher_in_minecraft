package com.pryuan.mcslime.block;

import com.pryuan.mcslime.mechanic.corefight.CoreFightHall;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

/** Lets the Prisma Core follow the labyrinth: splashed until it is purified, round and floating from then on ({@link PrismaCoreBlock}).
 * In a whole hall it also lets the last battle know of that hall, and once it is purified lets it come into leaf ({@link CoreFightHall}). */
public class PrismaCoreBlockEntity extends BlockEntity {
    /** How often it looks, in ticks. */
    private static final int EVERY = 20;
    /** So many plants come in a tick: the hall is green after some twelve seconds. */
    private static final int PLANTS = 12;
    private static final int ALL = Integer.MAX_VALUE;
    private final Map<Boolean, Map<BlockPos, BlockState>> cells = new HashMap<>();
    /** On the client: the game time at which it changed before somebody's eyes. */
    private long changed = Long.MIN_VALUE / 2;
    private boolean inHall;
    /** How many of the hall's plants have had their turn, the nearest first. Kept with the world: what somebody picks afterwards stays picked. */
    private int grown;
    private @Nullable List<CoreFightHall.Plant> plants;

    public PrismaCoreBlockEntity(BlockPos pos, BlockState state) {
        super(McSlimeBlockEntities.PRISMA_CORE.get(), pos, state);
    }

    void tick(ServerLevel level) {
        if (Math.floorMod(level.getGameTime() + worldPosition.asLong(), EVERY) == 0) {
            tend(level);
            inHall = CoreFightHall.settle(level, worldPosition, getBlockState().getValue(PrismaCoreBlock.FACING));
        }
        if (inHall && grown < ALL && getBlockState().getValue(PrismaCoreBlock.CALM)) grow(level);
    }

    private void grow(ServerLevel level) {
        if (plants == null) plants = CoreFightHall.plants(level, worldPosition, getBlockState().getValue(PrismaCoreBlock.FACING));
        for (int i = 0; i < PLANTS && grown < plants.size(); i++) {
            if (!CoreFightHall.grow(level, plants.get(grown))) return;
            grown++;
        }
        if (grown >= plants.size()) {
            grown = ALL;
            plants = null;
        }
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (grown > 0) out.putInt("Grown", grown);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        grown = in.getIntOr("Grown", 0);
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
        if (state.getValue(PrismaCoreBlock.FACING) != getBlockState().getValue(PrismaCoreBlock.FACING)) {
            cells.clear();
            plants = null;
        }
        if (level != null && level.isClientSide() && state.getValue(PrismaCoreBlock.CALM) != getBlockState().getValue(PrismaCoreBlock.CALM)) changed = level.getGameTime();
        super.setBlockState(state);
    }

    /** On the client: how long ago it changed before somebody's eyes, in ticks. */
    public float sinceItChanged(float partialTick) {
        return level == null ? Float.MAX_VALUE : level.getGameTime() - changed + partialTick;
    }
}
