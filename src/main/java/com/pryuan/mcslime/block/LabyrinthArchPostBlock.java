package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * A block's height of the leg that the arch of an opening at 45 degrees stands on: SR2's doors have a stone frame of their own that
 * goes down to the floor. A gate fills the opening's own cells, so the leg stands in a cell beside its outermost column and lies
 * round the wall's edge. {@link LabyrinthArchCornerBlock} reaches one cell down itself, so the legs begin two cells under it.
 *
 * <p>{@link #FACING} points at the opening's column, and the wall is on the left of that way, or on the {@link #RIGHT}.
 * docs/art_spec_v7/labyrinth/build_round_corners.py makes the models.
 */
public class LabyrinthArchPostBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty RIGHT = BooleanProperty.create("right");

    private static final Map<Direction, VoxelShape> LEFT_SHAPES = Shapes.rotateHorizontal(Block.box(0, 0, 0, 4, 16, 7)), RIGHT_SHAPES = Shapes.rotateHorizontal(Block.box(12, 0, 0, 16, 16, 7));

    public LabyrinthArchPostBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(RIGHT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, RIGHT);
    }

    /** The player looks at the opening; the wall is on whichever side has one. Where the arch itself reaches down there is no room. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos p = context.getClickedPos();
        Direction look = context.getHorizontalDirection();
        BlockState over = context.getLevel().getBlockState(p.relative(look).above());
        if (over.getBlock() instanceof LabyrinthArchCornerBlock && over.getValue(LabyrinthArchCornerBlock.TURN) % 2 != 0) return null;
        return defaultBlockState().setValue(FACING, look).setValue(RIGHT, !wall(context, look.getCounterClockWise()) && wall(context, look.getClockWise()));
    }

    private static boolean wall(BlockPlaceContext context, Direction side) {
        return context.getLevel().getBlockState(context.getClickedPos().relative(side)).isSolidRender();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(RIGHT) ? RIGHT_SHAPES : LEFT_SHAPES).get(state.getValue(FACING));
    }

    /** One on another shows no ends. */
    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacent, Direction side) {
        return side.getAxis() == Direction.Axis.Y && adjacent == state || super.skipRendering(state, adjacent, side);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : state.setValue(FACING, mirror.mirror(state.getValue(FACING))).cycle(RIGHT);
    }
}
