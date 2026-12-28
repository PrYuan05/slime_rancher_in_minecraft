package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The bend at the corner of a square bronze frame (sheet 104): a quarter turn one block in radius, against the back of its cell, between two
 * {@link LabyrinthBrassBandBlock}s that hug the frame's outer edge. It takes their width; the models are the rings' own bars
 * (docs/art_spec_v7/labyrinth/build_sky_bronze.py, {@code corner}).
 * <p>{@link #TURN}: which corner of the frame it is as one looks at the front, 0 lower left, 1 upper left, 2 upper right, 3 lower right. The bands that meet
 * in corner {@code t} are those of turn {@code t} and {@code t + 1}.
 */
public class LabyrinthBrassCornerBlock extends Block {
    public static final EnumProperty<Direction> FACING = LabyrinthBrassBandBlock.FACING;
    public static final IntegerProperty TURN = LabyrinthBrassBandBlock.TURN;
    public static final IntegerProperty WIDTH = LabyrinthBrassBandBlock.WIDTH;
    /** The cells of a ring two blocks across, by turn. */
    private static final int[][] CELLS = {{0, 0}, {0, 1}, {1, 1}, {1, 0}};

    private final VoxelShape[][][] shapes = new VoxelShape[6][4][LabyrinthBrassBandBlock.MAX_COLLISION + 1];

    public LabyrinthBrassCornerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TURN, 0).setValue(WIDTH, LabyrinthBrassBandBlock.DEFAULT_WIDTH));
        for (Direction f : Direction.values()) {
            for (int t = 0; t < 4; t++) {
                for (int w = 4; w <= LabyrinthBrassBandBlock.MAX_COLLISION; w++) {
                    shapes[f.ordinal()][t][w] = BrassFrameGeometry.union(f, LabyrinthBrassRingBlock.cellBoxes(2, w, CELLS[t][0], CELLS[t][1], LabyrinthBrassBandBlock.DEPTH));
                }
            }
        }
    }

    /** The width of the band that this corner goes on into at one end: 0 along the edge of its own turn, 1 along the next one's. -1 where none lies there. */
    private static int bandWidth(BlockGetter level, BlockPos pos, Direction facing, int turn, int end) {
        int edge = (turn + end) % 4;
        Direction left = LabyrinthBrassBandBlock.leftSide(facing, edge);
        BlockState there = level.getBlockState(pos.relative(end == 0 ? left.getOpposite() : left));
        return there.getBlock() instanceof LabyrinthBrassBandBlock && there.getValue(LabyrinthBrassBandBlock.FACING) == facing
                && there.getValue(LabyrinthBrassBandBlock.TURN) == edge ? there.getValue(LabyrinthBrassBandBlock.WIDTH) : -1;
    }

    /** {@code state} as wide as the bands beside it, the narrower of two; as it was if there are none. */
    private static BlockState fitToBands(BlockGetter level, BlockPos pos, BlockState state) {
        int a = bandWidth(level, pos, state.getValue(FACING), state.getValue(TURN), 0), b = bandWidth(level, pos, state.getValue(FACING), state.getValue(TURN), 1);
        int w = a < 0 ? b : b < 0 ? a : Math.min(a, b);
        return w < 0 ? state : state.setValue(WIDTH, w);
    }

    /** The corner that joins the most bands beside it; without any, the quarter of the face that was clicked. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getClickedFace();
        BlockPos pos = context.getClickedPos();
        Vec3 hit = context.getClickLocation().subtract(Vec3.atCenterOf(pos));
        boolean right = hit.dot(BrassFrameGeometry.right(facing).getUnitVec3()) > 0, up = hit.dot(BrassFrameGeometry.up(facing).getUnitVec3()) > 0;
        int turn = up ? right ? 2 : 1 : right ? 3 : 0, most = 0;
        for (int t = 0; t < 4; t++) {
            int joined = 0;
            for (int end = 0; end < 2; end++) if (bandWidth(context.getLevel(), pos, facing, t, end) > 0) joined++;
            if (joined > most) {
                most = joined;
                turn = t;
            }
        }
        return fitToBands(context.getLevel(), pos, defaultBlockState().setValue(FACING, facing).setValue(TURN, turn));
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour, BlockPos neighbourPos,
                                     BlockState neighbourState, RandomSource random) {
        return fitToBands(level, pos, state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TURN, WIDTH);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes[state.getValue(FACING).ordinal()][state.getValue(TURN)][Math.min(state.getValue(WIDTH), LabyrinthBrassBandBlock.MAX_COLLISION)];
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
}
