package com.pryuan.mcslime.block;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A brass band, 8 px tall and 4 px deep, lying against the back of its cell: the hoops on the Strand court's towers
 * and pillars (SR2 ALl5YeG1MZw t=2040, 2062) and the straight edges of windmill blades (t=2159).
 * <ul>
 *   <li>{@link #FACING}: the way the band's front faces (its back is against the block on the opposite side).</li>
 *   <li>{@link #TURN}: which edge of the face it hugs: 0 bottom, 1 left, 2 top, 3 right (left/right as seen from the
 *   front). 0 and 2 run across, 1 and 3 run up and down.</li>
 *   <li>{@link #SHAPE}: corners for a hoop around a stepped (round) tower, named like stairs. {@code inner_*}: the cell
 *   also has a wall on its left/right, so a second band runs along that wall. {@code outer_*}: the cell touches the
 *   wall only at a corner; a 4×4 post fills the notch between the two bands on either side of that corner.</li>
 * </ul>
 * {@link #hoopState} picks the state for one cell of a hoop around any wall shape; placing by hand picks the edge
 * nearest to where the face was clicked.
 */
public class LabyrinthBrassBandBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    public static final IntegerProperty TURN = IntegerProperty.create("turn", 0, 3);
    public static final EnumProperty<StairsShape> SHAPE = BlockStateProperties.STAIRS_SHAPE;
    public static final int HEIGHT = 8;   // v2: wider hoops like SR2 t=2062 (paint_brass_frame.py BAND_H)
    public static final int DEPTH = 4;

    private final VoxelShape[][][] shapes = new VoxelShape[6][4][StairsShape.values().length];

    public LabyrinthBrassBandBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TURN, 0)
                .setValue(SHAPE, StairsShape.STRAIGHT));
        for (Direction f : Direction.values()) {
            for (int t = 0; t < 4; t++) {
                for (StairsShape s : StairsShape.values()) {
                    shapes[f.ordinal()][t][s.ordinal()] = BrassFrameGeometry.union(f, boxes(t, s));
                }
            }
        }
    }

    /** The band's boxes in frame coordinates {u0, u1, v0, v1, d0, d1}; the same table the model generator uses. */
    static List<int[]> boxes(int turn, StairsShape shape) {
        List<int[]> base = new ArrayList<>();
        switch (shape) {
            case STRAIGHT -> base.add(new int[] {0, 16, 0, HEIGHT, 0, DEPTH});
            case INNER_LEFT -> {
                base.add(new int[] {0, 16, 0, HEIGHT, 0, DEPTH});
                base.add(new int[] {0, DEPTH, 0, HEIGHT, DEPTH, 16});
            }
            case INNER_RIGHT -> {
                base.add(new int[] {0, 16, 0, HEIGHT, 0, DEPTH});
                base.add(new int[] {16 - DEPTH, 16, 0, HEIGHT, DEPTH, 16});
            }
            case OUTER_LEFT -> base.add(new int[] {0, DEPTH, 0, HEIGHT, 0, DEPTH});
            case OUTER_RIGHT -> base.add(new int[] {16 - DEPTH, 16, 0, HEIGHT, 0, DEPTH});
        }
        List<int[]> out = new ArrayList<>();
        for (int[] b : base) {
            int u0 = b[0], u1 = b[1], v0 = b[2], v1 = b[3];
            for (int i = 0; i < turn; i++) {      // (u, v) -> (v, 16 - u): the bottom edge goes to the left edge
                int nu0 = v0, nu1 = v1, nv0 = 16 - u1, nv1 = 16 - u0;
                u0 = nu0; u1 = nu1; v0 = nv0; v1 = nv1;
            }
            out.add(new int[] {u0, u1, v0, v1, b[4], b[5]});
        }
        return out;
    }

    /** The direction of the band's "left" end for a turn (where {@code inner_left}'s second band and {@code outer_left}'s post go). */
    public static Direction leftSide(Direction facing, int turn) {
        Direction r = BrassFrameGeometry.right(facing);
        Direction up = BrassFrameGeometry.up(facing);
        return switch (turn & 3) {
            case 0 -> r.getOpposite();
            case 1 -> up;
            case 2 -> r;
            default -> up.getOpposite();
        };
    }

    /**
     * One cell of a horizontal hoop (turn 0, hugging the bottom of the cell) around whatever {@code isWall} says is
     * wall: a tower, a pillar, a stepped circle. {@code pos} should be an air cell beside the wall at the hoop's height.
     * Returns null when no wall touches the cell, not even at a corner.
     */
    public static BlockState hoopState(Block band, BlockPos pos, Predicate<BlockPos> isWall) {
        List<Direction> sides = new ArrayList<>();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (isWall.test(pos.relative(d))) {
                sides.add(d);
            }
        }
        BlockState base = band.defaultBlockState().setValue(TURN, 0);
        if (!sides.isEmpty()) {
            Direction back = sides.get(0);
            Direction facing = back.getOpposite();
            StairsShape shape = StairsShape.STRAIGHT;
            for (Direction other : sides) {
                if (other == leftSide(facing, 0)) {
                    shape = StairsShape.INNER_LEFT;
                } else if (other == leftSide(facing, 0).getOpposite()) {
                    shape = StairsShape.INNER_RIGHT;
                }
            }
            return base.setValue(FACING, facing).setValue(SHAPE, shape);
        }
        for (Direction a : Direction.Plane.HORIZONTAL) {
            Direction b = a.getClockWise();
            if (isWall.test(pos.relative(a).relative(b))) {
                Direction facing = a.getOpposite();
                StairsShape shape = b == leftSide(facing, 0) ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT;
                return base.setValue(FACING, facing).setValue(SHAPE, shape);
            }
        }
        return null;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TURN, SHAPE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getClickedFace();
        BlockPos pos = context.getClickedPos();
        // Which edge of the face is nearest to the click: that is the edge the band hugs.
        Vec3 hit = context.getClickLocation().subtract(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        Direction r = BrassFrameGeometry.right(facing);
        Direction up = BrassFrameGeometry.up(facing);
        double u = hit.x * r.getStepX() + hit.y * r.getStepY() + hit.z * r.getStepZ();
        double v = hit.x * up.getStepX() + hit.y * up.getStepY() + hit.z * up.getStepZ();
        int turn;
        if (Math.abs(v) >= Math.abs(u)) {
            turn = v < 0 ? 0 : 2;
        } else {
            turn = u < 0 ? 1 : 3;
        }
        BlockGetter level = context.getLevel();
        Direction left = leftSide(facing, turn);
        StairsShape shape = StairsShape.STRAIGHT;
        if (level.getBlockState(pos.relative(left)).isFaceSturdy(level, pos.relative(left), left.getOpposite())) {
            shape = StairsShape.INNER_LEFT;
        } else if (level.getBlockState(pos.relative(left.getOpposite())).isFaceSturdy(level, pos.relative(left.getOpposite()), left)) {
            shape = StairsShape.INNER_RIGHT;
        }
        return defaultBlockState().setValue(FACING, facing).setValue(TURN, turn).setValue(SHAPE, shape);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes[state.getValue(FACING).ordinal()][state.getValue(TURN)][state.getValue(SHAPE).ordinal()];
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
}
