package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Rounds the top corner of a door opening off: wall stone with a quarter of an arch, 2 blocks in radius, cut out of it, as round as
 * {@link LabyrinthPipeKitBlock the pipes} and the copper gate that stands in such an opening. It goes into the opening's own corner
 * cell, one in every layer of a thick wall, and its model runs on into the cells beside and below it.
 *
 * <p>{@link #TURN} counts by 45 degrees from east, by way of north-east, where the opening's middle lies. An opening at 45 degrees is
 * three cells wide that touch at their corners; there the piece is a panel in the opening's plane.
 * docs/art_spec_v7/labyrinth/build_round_corners.py makes the models.
 */
public class LabyrinthArchCornerBlock extends Block {
    public static final IntegerProperty TURN = IntegerProperty.create("turn", 0, 7);

    private static final VoxelShape ASKEW = Block.box(0, 8, 0, 16, 16, 16);
    private static final VoxelShape[] SHAPES = {straight(false, true), ASKEW, straight(true, false), ASKEW, straight(false, false), ASKEW, straight(true, true), ASKEW};

    /** alongZ: the opening runs along z; up: its middle lies towards the higher coordinates. */
    private static VoxelShape straight(boolean alongZ, boolean up) {
        VoxelShape out = Shapes.empty();
        for (int[] b : new int[][]{{5, 0}, {9, 7}, {16, 11}}) {
            int a = up ? 0 : 16 - b[0], c = up ? b[0] : 16;
            out = Shapes.or(out, alongZ ? Block.box(0, b[1], a, 16, 16, c) : Block.box(a, b[1], 0, c, 16, 16));
        }
        return out;
    }

    public LabyrinthArchCornerBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(TURN, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TURN);
    }

    /** Across the way the player looks, to the nearest 45 degrees, its back to whichever side has a wall. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        int line = Math.floorMod(-Mth.floor(context.getRotation() / 45.0F + 0.5F), 4);
        boolean behind = wall(context, line + 4), ahead = wall(context, line);
        return defaultBlockState().setValue(TURN, ahead && !behind ? line + 4 : line);
    }

    private static boolean wall(BlockPlaceContext context, int turn) {
        double a = Math.toRadians(45 * turn);
        BlockPos p = context.getClickedPos().offset((int) Math.round(Math.cos(a)), 0, (int) Math.round(-Math.sin(a)));
        return context.getLevel().getBlockState(p).isSolidRender();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(TURN)];
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(TURN, state.getValue(TURN) - 2 * rotation.ordinal() & 7);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return switch (mirror) {
            case NONE -> state;
            case FRONT_BACK -> state.setValue(TURN, 4 - state.getValue(TURN) & 7);
            case LEFT_RIGHT -> state.setValue(TURN, -state.getValue(TURN) & 7);
        };
    }
}
