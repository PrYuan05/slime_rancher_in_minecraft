package com.pryuan.mcslime.block;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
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
 * A brass band, 4 px deep, lying against the back of its cell: the hoops on the Strand court's towers and pillars
 * (SR2 ALl5YeG1MZw t=2040, 2062) and the straight edges of windmill blades (t=2159).
 * <ul>
 *   <li>{@link #WIDTH}: how wide the band is, in px. A hoop measures what it wraps ({@link BrassRingMath#measureDiameter})
 *   and takes the frame width of a crest ring that size ({@link BrassRingMath#hoopWidth}), so the hoop on a tower
 *   7 blocks across is as wide as the d7 ring, with the same face. A band that runs into a ring (a loop of d2 corners
 *   and bands, a band leading to a crest ring) takes that ring's width instead ({@link #ringWidthAlong}), so the joint
 *   is flush.</li>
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
    /** Band width in px: the crest ring widths, d2's 4 up to d17's 14 (paint_brass_frame.py BAND_WIDTHS). */
    public static final IntegerProperty WIDTH = IntegerProperty.create("width", 4, 14);
    public static final int DEFAULT_WIDTH = 8;
    /** Collision stops at 8 px however wide the band is drawn (the Strand court was checked for passage at 8 px). */
    public static final int MAX_COLLISION = 8;
    public static final EnumProperty<StairsShape> SHAPE = BlockStateProperties.STAIRS_SHAPE;
    public static final int DEPTH = 4;

    private final VoxelShape[][][][] shapes = new VoxelShape[6][4][StairsShape.values().length][15];

    public LabyrinthBrassBandBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TURN, 0)
                .setValue(SHAPE, StairsShape.STRAIGHT).setValue(WIDTH, DEFAULT_WIDTH));
        for (Direction f : Direction.values()) {
            for (int t = 0; t < 4; t++) {
                for (StairsShape s : StairsShape.values()) {
                    for (int w = 4; w <= 14; w++) {
                        shapes[f.ordinal()][t][s.ordinal()][w] = BrassFrameGeometry.union(f, boxes(t, s, Math.min(w, MAX_COLLISION)));
                    }
                }
            }
        }
    }

    /** The band's boxes in frame coordinates {u0, u1, v0, v1, d0, d1}, {@code height} px wide; the same table the model generator uses. */
    static List<int[]> boxes(int turn, StairsShape shape, int height) {
        final int HEIGHT = height;      // across the band (up the wall for turn 0)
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
        BrassRingMath.Cells cells = (x, z) -> isWall.test(new BlockPos(x, pos.getY(), z));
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
            BlockPos w = pos.relative(back);
            return base.setValue(FACING, facing).setValue(SHAPE, shape)
                    .setValue(WIDTH, widthFor(cells, w, back));
        }
        for (Direction a : Direction.Plane.HORIZONTAL) {
            Direction b = a.getClockWise();
            if (isWall.test(pos.relative(a).relative(b))) {
                Direction facing = a.getOpposite();
                StairsShape shape = b == leftSide(facing, 0) ? StairsShape.OUTER_LEFT : StairsShape.OUTER_RIGHT;
                BlockPos w = pos.relative(a).relative(b);
                return base.setValue(FACING, facing).setValue(SHAPE, shape).setValue(WIDTH, widthFor(cells, w, a));
            }
        }
        return null;
    }

    /** The band width for a hoop touching wall cell {@code wall}, walking into the wall along {@code in}. */
    static int widthFor(BrassRingMath.Cells cells, BlockPos wall, Direction in) {
        int d = BrassRingMath.measureDiameter(cells, wall.getX(), wall.getZ(), in.getStepX(), in.getStepZ());
        return d <= 0 ? DEFAULT_WIDTH : BrassRingMath.hoopWidth(d);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TURN, SHAPE, WIDTH);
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
        int width = DEFAULT_WIDTH;
        if (facing.getAxis().isHorizontal()) {      // measure the tower or column the band is put against
            int y = pos.getY();
            BrassRingMath.Cells cells = (x, z) -> {
                BlockPos q = new BlockPos(x, y, z);
                return level.getBlockState(q).isCollisionShapeFullBlock(level, q);
            };
            width = widthFor(cells, pos.relative(facing.getOpposite()), facing.getOpposite());
        }
        BlockState placed = defaultBlockState().setValue(FACING, facing).setValue(TURN, turn).setValue(SHAPE, shape).setValue(WIDTH, width);
        return fitToRing(level, pos, placed);
    }

    /**
     * The frame width of the brass ring this band runs into, looking both ways along its length through bands lying
     * the same way (same facing and edge) and stopping at the first ring facing the same way: the narrower if there is
     * one at each end. -1 if none.
     */
    public static int ringWidthAlong(BlockGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        int turn = state.getValue(TURN);
        Direction along = turn % 2 == 0 ? BrassFrameGeometry.right(facing) : BrassFrameGeometry.up(facing);
        int best = -1;
        for (Direction dir : new Direction[] {along, along.getOpposite()}) {
            BlockPos p = pos;
            for (int i = 0; i < 32; i++) {
                p = p.relative(dir);
                BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof LabyrinthBrassRingBlock ring) {
                    if (s.getValue(LabyrinthBrassRingBlock.FACING) == facing) {
                        int w = BrassRingMath.RING_WIDTH[ring.diameter()];
                        best = best < 0 ? w : Math.min(best, w);
                    }
                    break;
                }
                if (!(s.getBlock() instanceof LabyrinthBrassBandBlock) || s.getValue(FACING) != facing || s.getValue(TURN) != turn) {
                    break;
                }
            }
        }
        return best;
    }

    /** {@code state} with the width of the ring it runs into, if any. */
    static BlockState fitToRing(BlockGetter level, BlockPos pos, BlockState state) {
        int w = ringWidthAlong(level, pos, state);
        return w < 4 || w > 14 ? state : state.setValue(WIDTH, w);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        BlockState fit = fitToRing(level, pos, state);
        if (fit != state) {
            level.setBlock(pos, fit, Block.UPDATE_ALL);
        }
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState,
                                     RandomSource random) {
        return fitToRing(level, pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes[state.getValue(FACING).ordinal()][state.getValue(TURN)][state.getValue(SHAPE).ordinal()][state.getValue(WIDTH)];
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
}
