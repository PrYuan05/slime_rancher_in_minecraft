package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Grey Labyrinth's lamp bloom: a closed, faintly glowing bud in the dim Waterworks and Lava Depths that opens and
 * lights up bright when a player comes within {@link #WAKE_RADIUS} blocks, then closes again a little after they
 * leave. The labyrinth's player tick calls {@link #wakeAround}; an open bloom re-checks on a scheduled tick.
 */
public class LabyrinthLampBloomBlock extends Block {
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    public static final int WAKE_RADIUS = 5;
    /** Ticks between an open bloom's checks for a player still nearby. */
    public static final int RECHECK_TICKS = 40;
    private static final VoxelShape SHAPE = Block.box(3.0, 0.0, 3.0, 13.0, 13.0, 13.0);

    public LabyrinthLampBloomBlock(Properties properties) {
        super(properties.lightLevel(s -> s.getValue(OPEN) ? 14 : 4));
        registerDefaultState(stateDefinition.any().setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    /** Opens every closed lamp bloom within {@link #WAKE_RADIUS} (3 up and down) of {@code centre}; returns how many. */
    public static int wakeAround(ServerLevel level, BlockPos centre) {
        int opened = 0;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int dx = -WAKE_RADIUS; dx <= WAKE_RADIUS; dx++)
            for (int dz = -WAKE_RADIUS; dz <= WAKE_RADIUS; dz++)
                for (int dy = -3; dy <= 3; dy++) {
                    p.set(centre.getX() + dx, centre.getY() + dy, centre.getZ() + dz);
                    BlockState st = level.getBlockState(p);
                    if (!(st.getBlock() instanceof LabyrinthLampBloomBlock) || st.getValue(OPEN)) continue;
                    level.setBlock(p, st.setValue(OPEN, true), Block.UPDATE_CLIENTS);
                    level.scheduleTick(p.immutable(), st.getBlock(), RECHECK_TICKS);
                    level.playSound(null, p, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.5F, 1.6F);
                    opened++;
                }
        return opened;
    }

    /** Stays open while a player is near, else folds shut. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(OPEN)) return;
        boolean near = level.getNearestPlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, WAKE_RADIUS + 1.5, false) != null;
        if (near) level.scheduleTick(pos, this, RECHECK_TICKS);
        else level.setBlock(pos, state.setValue(OPEN, false), Block.UPDATE_CLIENTS);
    }
}
