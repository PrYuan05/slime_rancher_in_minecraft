package com.pryuan.mcslime.block;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One cell of a round brass door frame {@link #diameter} blocks across (SR2 ALl5YeG1MZw t=2037, the temple's round
 * door): d2 for the quarter-round corners of windmill blade edges, d3–d5 plain frames, d6–d9, d11, d13, d15, d17 crest frames (stepped relief
 * like the swirl medallion: raised outer rim with rivets, a recessed bead band, a raised inner lip; the temple door
 * and the gem gate are d7). The ring is a pixel circle at 16 texels a block, {@link #RING_WIDTH} px wide and 4 px deep,
 * lying against the back of its cells; only cells the ring passes through exist, numbered row by row from the
 * bottom-left as seen from the front ({@link #cells}).
 * A size may come in another width as well ({@link BrassRingMath#WIDE}).
 * <p>{@link #place} puts a whole ring down; the item places a whole ring with its bottom-middle cell on the clicked
 * spot. A player who breaks one cell breaks its whole ring, or while sneaking only that cell. Models: docs/art_spec_v7/labyrinth_brass/paint_brass_frame.py ({@code in_ring} there is {@link #inRing} here).
 */
public class LabyrinthBrassRingBlock extends Block {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.FACING;
    /** Ring width in px by diameter (index = diameter). */
    public static final int[] RING_WIDTH = BrassRingMath.RING_WIDTH;
    public static final int DEPTH = 4;
    private static final ThreadLocal<IntegerProperty> BUILDING = new ThreadLocal<>();

    private final int diameter;
    private final int width;
    private final List<int[]> cells;
    private final IntegerProperty cell;
    private final VoxelShape[][] shapes;

    /** Use {@link #create}: the cell property depends on the diameter, and the state definition is built in super(). */
    private LabyrinthBrassRingBlock(int diameter, int width, List<int[]> cs, IntegerProperty cell, Properties properties) {
        super(properties);
        this.diameter = diameter;
        this.width = width;
        this.cells = cs;
        this.cell = cell;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(cell, 0));
        shapes = new VoxelShape[6][cs.size()];
        for (int i = 0; i < cs.size(); i++) {
            List<int[]> boxes = cellBoxes(diameter, width, cs.get(i)[0], cs.get(i)[1], diameter < BrassRingMath.CREST ? DEPTH : 5);
            for (Direction f : Direction.values()) {
                shapes[f.ordinal()][i] = BrassFrameGeometry.union(f, boxes);
            }
        }
    }

    public static LabyrinthBrassRingBlock create(int diameter, Properties properties) {
        if (diameter < 2 || diameter > BrassRingMath.MAX_DIAMETER || RING_WIDTH[diameter] == 0) {
            throw new IllegalArgumentException("brass ring diameter " + diameter);
        }
        return create(diameter, RING_WIDTH[diameter], properties);
    }

    /** A ring whose frame is {@code width} px wide, not as wide as its size has it ({@link BrassRingMath#WIDE}). */
    public static LabyrinthBrassRingBlock create(int diameter, int width, Properties properties) {
        List<int[]> cs = List.copyOf(BrassRingMath.cells(diameter, width));
        IntegerProperty cell = IntegerProperty.create("cell", 0, cs.size() - 1);
        BUILDING.set(cell);
        try {
            return new LabyrinthBrassRingBlock(diameter, width, cs, cell, properties);
        } finally {
            BUILDING.remove();
        }
    }

    public int diameter() {
        return diameter;
    }

    /** How wide the frame is, in px. */
    public int width() {
        return width;
    }

    /** The cells of this ring, as {@link BrassRingMath#cells}. */
    public List<int[]> cells() {
        return cells;
    }

    /** The number of this ring's cell (cx, cy), or -1. */
    public int indexOf(int cx, int cy) {
        return BrassRingMath.cellIndex(cells, cx, cy);
    }

    /** What its models are called: labyrinth_brass_ring_d7, or labyrinth_brass_ring_d7w14 for another width of the size. */
    public String modelName() {
        return "labyrinth_brass_ring_d" + diameter + (width == RING_WIDTH[diameter] ? "" : "w" + width);
    }

    public IntegerProperty cellProperty() {
        return cell;
    }

    /** See {@link BrassRingMath#inRing}. */
    public static boolean inRing(int d, int gx, int gy) {
        return BrassRingMath.inRing(d, gx, gy);
    }

    /** See {@link BrassRingMath#cells}. */
    public static List<int[]> cells(int d) {
        return BrassRingMath.cells(d);
    }

    /** The brass in one cell as frame-coordinate boxes {u0, u1, v0, v1, d0, d1} (row runs, merged upward). */
    static List<int[]> cellBoxes(int d, int w, int cx, int cy, int depth) {
        List<int[]> rows = new ArrayList<>();
        for (int v = 0; v < 16; v++) {
            int u = 0;
            while (u < 16) {
                if (BrassRingMath.inRing(d, w, cx * 16 + u, cy * 16 + v)) {
                    int u1 = u;
                    while (u1 < 16 && BrassRingMath.inRing(d, w, cx * 16 + u1, cy * 16 + v)) {
                        u1++;
                    }
                    int[] prev = null;
                    for (int[] b : rows) {
                        if (b[3] == v && b[0] == u && b[1] == u1) {
                            prev = b;
                        }
                    }
                    if (prev != null) {
                        prev[3] = v + 1;
                    } else {
                        rows.add(new int[] {u, u1, v, v + 1, 0, depth});
                    }
                    u = u1;
                } else {
                    u++;
                }
            }
        }
        return rows;
    }

    /**
     * Puts a whole ring of {@code ring} down facing {@code facing}, with cell (0, 0) at {@code bottomLeft}: cell (cx, cy)
     * goes {@code cx} blocks to the viewer's right and {@code cy} up (see {@link BrassFrameGeometry#offset}). Only cells
     * the ring passes through are set; the centre stays as it was.
     */
    public static void place(LevelAccessor level, BlockPos bottomLeft, Direction facing, LabyrinthBrassRingBlock ring, int flags) {
        List<int[]> cs = ring.cells;
        for (int i = 0; i < cs.size(); i++) {
            BlockPos p = BrassFrameGeometry.offset(bottomLeft, facing, cs.get(i)[0], cs.get(i)[1]);
            level.setBlock(p, ring.defaultBlockState().setValue(FACING, facing).setValue(ring.cell, i), flags);
        }
    }

    /** Cell (0, 0)'s position for a ring whose bottom-middle cell is {@code bottomMiddle} (left of middle for even sizes). */
    public static BlockPos bottomLeftFromBottomMiddle(BlockPos bottomMiddle, Direction facing, int d) {
        return BrassFrameGeometry.offset(bottomMiddle, facing, -((d - 1) / 2), 0);
    }

    /**
     * The cells still there of the ring that the cell {@code state} at {@code pos} belongs to: the same diameter and
     * facing, and each with the number its place in this ring has, so a ring touching this one is never counted in.
     */
    public List<BlockPos> ringOf(BlockGetter level, BlockPos pos, BlockState state) {
        List<int[]> cs = cells;
        Direction facing = state.getValue(FACING);
        int[] here = cs.get(state.getValue(cell));
        BlockPos bottomLeft = BrassFrameGeometry.offset(pos, facing, -here[0], -here[1]);
        List<BlockPos> out = new ArrayList<>();
        for (int i = 0; i < cs.size(); i++) {
            BlockPos p = BrassFrameGeometry.offset(bottomLeft, facing, cs.get(i)[0], cs.get(i)[1]);
            BlockState s = level.getBlockState(p);
            if (s.is(this) && s.getValue(FACING) == facing && s.getValue(cell) == i) {
                out.add(p);
            }
        }
        return out;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && !player.isSecondaryUseActive()) {
            HandPlacement.breakRest(level, pos, ringOf(level, pos, state));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** See {@link BrassRingMath#cellIndex}. */
    public static int cellIndex(int d, int cx, int cy) {
        return BrassRingMath.cellIndex(d, cx, cy);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, BUILDING.get());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shapes[state.getValue(FACING).ordinal()][state.getValue(cell)];
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }
}
