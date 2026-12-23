package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * What all the Grey Labyrinth's pipes share: standing in water they are waterlogged, and the water stays outside them
 * (user 2026-12-23: 「水管要含水外部」).
 *
 * <p>Water runs through a face unless the collision shape covers the whole of it. A hollow pipe's wall need not: seen from
 * the hollow it may stand back from its cell's edge. So a waterlogged wall is closed to water on the faces that
 * {@link #inward} names. Only the shape asked for with no one in mind is ({@link CollisionContext#empty}, what fluids
 * use): what a player or a mob bumps into stays the pipe's own.
 *
 * <p>A saved state without the property is not waterlogged, nor is the default state.
 */
public abstract class LabyrinthPipeWaterBlock extends Block implements SimpleWaterloggedBlock {
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape[] PLATES = new VoxelShape[64];

    static {
        for (int mask = 0; mask < PLATES.length; mask++) {
            VoxelShape s = Shapes.empty();
            for (Direction d : Direction.values()) {
                if ((mask & bit(d)) == 0) continue;
                int x = d.getStepX(), y = d.getStepY(), z = d.getStepZ();
                s = Shapes.or(s, Block.box(x > 0 ? 15 : 0, y > 0 ? 15 : 0, z > 0 ? 15 : 0, x < 0 ? 1 : 16, y < 0 ? 1 : 16, z < 0 ? 1 : 16));
            }
            PLATES[mask] = s.optimize();
        }
    }

    protected LabyrinthPipeWaterBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATERLOGGED);
    }

    /** The faces of this cell that look into the pipe's hollow, a {@link #bit} each. */
    public int inward(BlockState state) {
        return 0;
    }

    public static int bit(Direction d) {
        return 1 << d.ordinal();
    }

    /** {@link #inward} for the cell at ({@code du}, {@code dv}) of an {@code n} x {@code n} ring; axis z: u is x, v is y; x: z, y; y: x, z. */
    static int ringInward(Direction.Axis axis, int du, int dv, int n) {
        Direction.Axis u = axis == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X, v = axis == Direction.Axis.Y ? Direction.Axis.Z : Direction.Axis.Y;
        boolean midU = du > 0 && du < n - 1, midV = dv > 0 && dv < n - 1;
        if (midU == midV) return 0;
        return midU ? bit(Direction.fromAxisAndDirection(v, dv == 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE))
                : bit(Direction.fromAxisAndDirection(u, du == 0 ? Direction.AxisDirection.POSITIVE : Direction.AxisDirection.NEGATIVE));
    }

    /** {@code state}, waterlogged if it is a pipe and goes where still water is. Any other block comes back as it is. */
    static @Nullable BlockState placedIn(LevelReader level, BlockPos pos, @Nullable BlockState state) {
        if (state == null || !(state.getBlock() instanceof LabyrinthPipeWaterBlock)) return state;
        return state.setValue(WATERLOGGED, level.getFluidState(pos).getType() == Fluids.WATER);
    }

    /** {@code state} without its water, to compare pipes by; any other block comes back as it is. */
    static BlockState dry(BlockState state) {
        return state.getBlock() instanceof LabyrinthPipeWaterBlock ? state.setValue(WATERLOGGED, false) : state;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return placedIn(context.getLevel(), context.getClickedPos(), super.getStateForPlacement(context));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction direction, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        if (state.getValue(WATERLOGGED)) ticks.scheduleTick(pos, Fluids.WATER, Fluids.WATER.getTickDelay(level));
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighbor, random);
    }

    @Override
    protected FluidState getFluidState(BlockState state) {
        return state.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(state);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = super.getCollisionShape(state, level, pos, context);
        if (context != CollisionContext.empty() || !state.getValue(WATERLOGGED)) return shape;
        int in = inward(state);
        return in == 0 ? shape : Shapes.or(shape, PLATES[in]);
    }
}
