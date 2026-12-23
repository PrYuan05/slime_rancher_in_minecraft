package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The Grey Labyrinth's open half-pipe (user: the lava pipes', sluices' and statue stair's side walls become 「一條圓弧水管」):
 * the lower half of a round pipe, cut open along the top, that the fluid runs in. Fluid sits in its own blocks in the
 * channel; these pieces round it, left, right and below, and hold it in (in 26.3 a fluid only spreads into a block
 * tagged washed-away or a liquid container, so the arc's open air never fills).
 * <p>
 * {@link #FACING} points from the piece toward the pipe's centre line, across the run. {@link #PART} (the circle's
 * centre sits on the fluid row's top, on the channel's centre line):
 * <ul>
 *   <li>{@code side}, {@code corner}, {@code bottom}: a 2-wide channel (the spouts and sluices): beside the fluid, under
 *       that, and under the fluid (one each side of the centre line).</li>
 *   <li>{@code narrow_side}, {@code narrow_corner}, {@code narrow_bottom}: a 1-wide channel (the statue's stair).</li>
 * </ul>
 * {@link #UPPER} turns the piece upside down (the blockstate's x = 180): an upper half over a lower one closes a round
 * pipe, the Waterworks sluices' 4 x 4 great pipe round its 2 x 2 water.
 * <p>
 * Model space: centre line toward +x (east), run along z. The models are baked by
 * docs/art_spec_v7/labyrinth_l3/build_pipe_trough.py from the same profile as {@link #solid}.
 */
public class LabyrinthPipeTroughBlock extends LabyrinthPipeWaterBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final BooleanProperty UPPER = BooleanProperty.create("upper");
    /**
     * A brass collar round the pipe's outside (user: 「環貼管的變體模型」; SR2 7:41:09: a ring hugging the pipe where it
     * leaves the wall): the 2-wide pieces' wall {@code ro} out to {@code ro + COLLAR_W}, over model z
     * {@code COLLAR_Z0..COLLAR_Z1}. The 1-wide pieces have no collar model and look the same either way.
     */
    public static final BooleanProperty COLLAR = BooleanProperty.create("collar");
    static final double COLLAR_W = 4.0;
    static final int COLLAR_Z0 = 5, COLLAR_Z1 = 11;

    public enum Part implements StringRepresentable {
        SIDE("side", 32, 16, 23.0, 27.0), CORNER("corner", 32, 32, 23.0, 27.0), BOTTOM("bottom", 16, 32, 23.0, 27.0),
        NARROW_SIDE("narrow_side", 24, 16, 18.5, 22.5), NARROW_CORNER("narrow_corner", 24, 32, 18.5, 22.5),
        NARROW_BOTTOM("narrow_bottom", 8, 32, 18.5, 22.5);

        private final String name;
        /** The circle's centre (model px) and the wall's inner and outer radius. */
        final double cx, cy, ri, ro;

        Part(String name, double cx, double cy, double ri, double ro) {
            this.name = name;
            this.cx = cx;
            this.cy = cy;
            this.ri = ri;
            this.ro = ro;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    /** Whether model texel (x, y) of the cross-section is wall. Must match {@code mask()} in build_pipe_trough.py. */
    public static boolean solid(Part part, int x, int y) {
        double d = Math.hypot(x + 0.5 - part.cx, y + 0.5 - part.cy);
        return d >= part.ri && d <= part.ro;
    }

    /** Whether model texel (x, y) is the collar's brass (2-wide pieces only). Must match {@code collar_mask()} in build_pipe_trough.py. */
    public static boolean collar(Part part, int x, int y) {
        if (part.ordinal() > Part.BOTTOM.ordinal()) return false;
        double d = Math.hypot(x + 0.5 - part.cx, y + 0.5 - part.cy);
        return d > part.ro && d <= part.ro + COLLAR_W;
    }

    private static final Map<Part, Map<Direction, VoxelShape>> SHAPES = new EnumMap<>(Part.class);
    private static final Map<Part, Map<Direction, VoxelShape>> SHAPES_UP = new EnumMap<>(Part.class);
    private static final Map<Part, Map<Direction, VoxelShape>> SHAPES_C = new EnumMap<>(Part.class);
    private static final Map<Part, Map<Direction, VoxelShape>> SHAPES_UP_C = new EnumMap<>(Part.class);

    static {
        for (Part part : Part.values()) {
            Map<Direction, VoxelShape> byFacing = new EnumMap<>(Direction.class), up = new EnumMap<>(Direction.class);
            for (Direction f : Direction.Plane.HORIZONTAL) {
                VoxelShape s = Shapes.empty(), su = Shapes.empty();
                for (int y = 0; y < 16; y++) {
                    int x = 0;
                    while (x < 16) {
                        if (!solid(part, x, y)) { x++; continue; }
                        int x1 = x + 1;
                        while (x1 < 16 && solid(part, x1, y)) x1++;
                        s = Shapes.or(s, box(x, x1, y, f));
                        su = Shapes.or(su, box(x, x1, 15 - y, f));
                        x = x1;
                    }
                }
                byFacing.put(f, s.optimize());
                up.put(f, su.optimize());
                VoxelShape c = s, cu = su;
                for (int y = 0; y < 16; y++)
                    for (int x = 0; x < 16; x++) {
                        if (!collar(part, x, y)) continue;
                        c = Shapes.or(c, box(x, x + 1, y, COLLAR_Z0, COLLAR_Z1, f));
                        cu = Shapes.or(cu, box(x, x + 1, 15 - y, COLLAR_Z0, COLLAR_Z1, f));
                    }
                SHAPES_C.computeIfAbsent(part, k -> new EnumMap<>(Direction.class)).put(f, c.optimize());
                SHAPES_UP_C.computeIfAbsent(part, k -> new EnumMap<>(Direction.class)).put(f, cu.optimize());
            }
            SHAPES.put(part, byFacing);
            SHAPES_UP.put(part, up);
        }
    }

    /** Model box x x0..x1, y y..y+1, z 0..16 (centre line east), turned like the blockstate turns the model. */
    private static VoxelShape box(int x0, int x1, int y, Direction facing) { return box(x0, x1, y, 0, 16, facing); }

    /** Model box x x0..x1, y y..y+1, z z0..z1, turned like the blockstate turns the model. */
    private static VoxelShape box(int x0, int x1, int y, int z0, int z1, Direction facing) {
        return switch (facing) {
            case SOUTH -> Block.box(16 - z1, y, x0, 16 - z0, y + 1, x1);
            case WEST -> Block.box(16 - x1, y, 16 - z1, 16 - x0, y + 1, 16 - z0);
            case NORTH -> Block.box(z0, y, 16 - x1, z1, y + 1, 16 - x0);
            default -> Block.box(x0, y, z0, x1, y + 1, z1);
        };
    }


    public LabyrinthPipeTroughBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.EAST).setValue(PART, Part.SIDE).setValue(UPPER, false)
                .setValue(COLLAR, false).setValue(WATERLOGGED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(FACING, PART, UPPER, COLLAR);
    }

    /** The channel is beside a side piece and over a bottom one (under it in the upper half). */
    @Override
    public int inward(BlockState state) {
        return switch (state.getValue(PART)) {
            case SIDE, NARROW_SIDE -> bit(state.getValue(FACING));
            case BOTTOM, NARROW_BOTTOM -> bit(state.getValue(UPPER) ? Direction.DOWN : Direction.UP);
            case CORNER, NARROW_CORNER -> 0;
        };
    }

    /**
     * The six cells of a 2-wide channel's section, 4 across and 2 high, open on top: {@code corner} is the bottom corner
     * piece that faces {@code across}.
     */
    private Map<BlockPos, BlockState> slice(BlockPos corner, Direction across) {
        Map<BlockPos, BlockState> cells = new LinkedHashMap<>();
        for (int i = 0; i < 4; i++) {
            BlockState piece = defaultBlockState().setValue(FACING, i < 2 ? across : across.getOpposite());
            boolean edge = i == 0 || i == 3;
            cells.put(corner.relative(across, i), piece.setValue(PART, edge ? Part.CORNER : Part.BOTTOM));
            if (edge) cells.put(corner.relative(across, i).above(), piece.setValue(PART, Part.SIDE));
        }
        return cells;
    }

    /** The bottom corner piece on the side of {@code state} at {@code pos}, a 2-wide channel's lower half. */
    private static BlockPos corner(BlockState state, BlockPos pos) {
        return switch (state.getValue(PART)) {
            case SIDE -> pos.below();
            case BOTTOM -> pos.relative(state.getValue(FACING).getOpposite());
            default -> pos;
        };
    }

    /**
     * By hand a whole section goes down, its bottom on the clicked cell. It runs out from a clicked wall, or away from
     * the player on a floor, and goes on in line from a channel whose end was clicked.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockPos at = context.getClickedPos(), behind = at.relative(face.getOpposite());
        BlockState there = context.getLevel().getBlockState(behind);
        if (face.getAxis().isHorizontal() && there.is(this) && !there.getValue(UPPER)
                && there.getValue(PART).ordinal() <= Part.BOTTOM.ordinal()
                && there.getValue(FACING).getAxis() != face.getAxis()) {
            return HandPlacement.stateIfFits(context, slice(corner(there, behind).relative(face), there.getValue(FACING)));
        }
        Direction run = face.getAxis().isHorizontal() ? face.getOpposite() : context.getHorizontalDirection();
        Direction across = run.getClockWise();
        return HandPlacement.stateIfFits(context, slice(at.relative(across.getOpposite()), across));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        HandPlacement.placeRest(level, pos, slice(corner(state, pos), state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        boolean c = state.getValue(COLLAR);
        return (state.getValue(UPPER) ? c ? SHAPES_UP_C : SHAPES_UP : c ? SHAPES_C : SHAPES).get(state.getValue(PART)).get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }
}
