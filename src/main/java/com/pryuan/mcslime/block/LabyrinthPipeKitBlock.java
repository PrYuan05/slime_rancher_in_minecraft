package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The bends and fittings of the Grey Labyrinth's 3-wide round pipe ({@link LabyrinthPipeMedBlock}), after SR2's labyPipe90_01,
 * labyPipeS_01, labyPipeT_01, labyPipe01_glassPort, labyPipe01_burst, labyPipeSupport_01, labyPipeDecoCap_01,
 * labyPipeConnectorWall_01 and labyPipeGrate_01, and the bend and T of the 5-wide one ({@link LabyrinthPipeLargeBlock}). Every
 * opening is the straight pipe's own 3 x 3 or 5 x 5, so all of one width join one another and it.
 *
 * <p>A piece is many cells. {@link Kind#part} says which of them this is and {@link #TURN} which of the 24 quarter turns the
 * piece has; cell {@code c} of a piece whose first opening's middle cell is {@code o} stands at {@code o + turn * c}. The
 * cells, shapes and models come from {@code scripts/sr2/labyrinth_pipe_kit.py}.
 *
 * <p>By hand a piece goes down whole and is broken whole. Used on an open end it carries on from there, leaning the way the
 * player looks; see {@link #plan}.
 */
public abstract class LabyrinthPipeKitBlock extends LabyrinthPipeWaterBlock {
    public static final IntegerProperty TURN = IntegerProperty.create("turn", 0, 23);

    /**
     * What the pieces are. {@code lean}: which way along x the piece goes off to (a support: where its feet are; a window: away
     * from the glass). {@code half}: how far its openings go from their middle cell.
     */
    enum Kind {
        ELBOW(LabyrinthPipeKitData.ELBOW, 1), S_LONG(LabyrinthPipeKitData.S_LONG, 1), S_SHORT(LabyrinthPipeKitData.S_SHORT, 1),
        ELBOW45(LabyrinthPipeKitData.ELBOW45, 1), SLANT(LabyrinthPipeKitData.SLANT, 1), END_CAP(LabyrinthPipeKitData.END_CAP, 1),
        ROUND_GRATE(LabyrinthPipeKitData.ROUND_GRATE, 1), WALL_SEAT(LabyrinthPipeKitData.WALL_SEAT, 1), ROUND_SUPPORT(LabyrinthPipeKitData.ROUND_SUPPORT, -1),
        TEE(LabyrinthPipeKitData.TEE, 1), WINDOW(LabyrinthPipeKitData.WINDOW, -1), BURST(LabyrinthPipeKitData.BURST, 1),
        LARGE_ELBOW(LabyrinthPipeKitData.LARGE_ELBOW, 1, 2), LARGE_TEE(LabyrinthPipeKitData.LARGE_TEE, 1, 2);

        final LabyrinthPipeKitData.Shape shape;
        final int lean, half;
        final IntegerProperty part;
        private final VoxelShape[] boxes;

        Kind(LabyrinthPipeKitData.Shape shape, int lean) {
            this(shape, lean, 1);
        }

        Kind(LabyrinthPipeKitData.Shape shape, int lean, int half) {
            this.shape = shape;
            this.lean = lean;
            this.half = half;
            this.part = IntegerProperty.create("part", 0, shape.parts() - 1);
            this.boxes = new VoxelShape[shape.parts() * 24];
        }

        Vec3i cell(int p) {
            return new Vec3i(shape.cells()[3 * p], shape.cells()[3 * p + 1], shape.cells()[3 * p + 2]);
        }

        int partAt(int x, int y, int z) {
            for (int p = 0; p < shape.parts(); p++) if (cell(p).equals(new Vec3i(x, y, z))) return p;
            return -1;
        }

        VoxelShape box(int p, int turn) {
            int i = p * 24 + turn;
            if (boxes[i] == null) {
                int[] b = shape.boxes();
                Vec3i lo = turned(turn, new Vec3i(b[6 * p] - 8, b[6 * p + 1] - 8, b[6 * p + 2] - 8));
                Vec3i hi = turned(turn, new Vec3i(b[6 * p + 3] - 8, b[6 * p + 4] - 8, b[6 * p + 5] - 8));
                boxes[i] = Block.box(8 + Math.min(lo.getX(), hi.getX()), 8 + Math.min(lo.getY(), hi.getY()), 8 + Math.min(lo.getZ(), hi.getZ()),
                        8 + Math.max(lo.getX(), hi.getX()), 8 + Math.max(lo.getY(), hi.getY()), 8 + Math.max(lo.getZ(), hi.getZ()));
            }
            return boxes[i];
        }
    }

    private static final Vec3i UP = new Vec3i(0, 1, 0), SIDE = new Vec3i(1, 0, 0), SLANTED = new Vec3i(1, 1, 0);

    /** A placement worked out: the cells it fills. */
    record Plan(Map<BlockPos, BlockState> cells) {}

    protected LabyrinthPipeKitBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(kind().part, 0).setValue(TURN, 0).setValue(WATERLOGGED, false));
    }

    /** Asked for while the block is being made, so it is a method of each piece and not a field. */
    abstract Kind kind();

    public static final class Elbow extends LabyrinthPipeKitBlock {
        public Elbow(Properties p) { super(p); }
        @Override Kind kind() { return Kind.ELBOW; }
    }

    public static final class SLong extends LabyrinthPipeKitBlock {
        public SLong(Properties p) { super(p); }
        @Override Kind kind() { return Kind.S_LONG; }
    }

    public static final class SShort extends LabyrinthPipeKitBlock {
        public SShort(Properties p) { super(p); }
        @Override Kind kind() { return Kind.S_SHORT; }
    }

    public static final class Elbow45 extends LabyrinthPipeKitBlock {
        public Elbow45(Properties p) { super(p); }
        @Override Kind kind() { return Kind.ELBOW45; }
    }

    public static final class Slant extends LabyrinthPipeKitBlock {
        public Slant(Properties p) { super(p); }
        @Override Kind kind() { return Kind.SLANT; }
    }

    public static final class EndCap extends LabyrinthPipeKitBlock {
        public EndCap(Properties p) { super(p); }
        @Override Kind kind() { return Kind.END_CAP; }
    }

    public static final class RoundGrate extends LabyrinthPipeKitBlock {
        public RoundGrate(Properties p) { super(p); }
        @Override Kind kind() { return Kind.ROUND_GRATE; }
    }

    public static final class WallSeat extends LabyrinthPipeKitBlock {
        public WallSeat(Properties p) { super(p); }
        @Override Kind kind() { return Kind.WALL_SEAT; }
    }

    public static final class RoundSupport extends LabyrinthPipeKitBlock {
        public RoundSupport(Properties p) { super(p); }
        @Override Kind kind() { return Kind.ROUND_SUPPORT; }
    }

    public static final class Tee extends LabyrinthPipeKitBlock {
        public Tee(Properties p) { super(p); }
        @Override Kind kind() { return Kind.TEE; }
    }

    /** A length of pipe with a long round-ended window, glowing water behind it; the glass is on the piece's +x side. */
    public static final class Window extends LabyrinthPipeKitBlock {
        public Window(Properties p) { super(p); }
        @Override Kind kind() { return Kind.WINDOW; }
    }

    /** The pipe's torn end. No water source runs out of it: it drips, from the rim of its mouth, and lying down only from the lower part of that. */
    public static final class Burst extends LabyrinthPipeKitBlock {
        public Burst(Properties p) { super(p); }
        @Override Kind kind() { return Kind.BURST; }

        @Override
        public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
            Vec3i cell = kind().cell(state.getValue(kind().part));
            Vec3 out = Vec3.atLowerCornerOf(turned(state.getValue(TURN), UP)), aside = Vec3.atLowerCornerOf(turned(state.getValue(TURN), new Vec3i(cell.getX(), 0, cell.getZ())));
            if (cell.getY() != 2 || out.y > 0 || out.y == 0 && aside.y >= 0 || random.nextInt(3) != 0) return;
            double angle = (random.nextDouble() - 0.5) * Math.PI / 4;       // the cell's eighth of the rim, which is 1.25 blocks from the middle
            Vec3 rim = aside.normalize().scale(1.25 * Math.cos(angle)).add(out.cross(aside.normalize()).scale(1.25 * Math.sin(angle)));
            Vec3 at = Vec3.atCenterOf(pos).subtract(aside).add(rim).add(out.scale(0.55));
            level.addParticle(random.nextInt(4) == 0 ? ParticleTypes.FALLING_WATER : ParticleTypes.DRIPPING_WATER, at.x, at.y, at.z, 0, 0, 0);
        }
    }

    public static final class LargeElbow extends LabyrinthPipeKitBlock {
        public LargeElbow(Properties p) { super(p); }
        @Override Kind kind() { return Kind.LARGE_ELBOW; }
    }

    public static final class LargeTee extends LabyrinthPipeKitBlock {
        public LargeTee(Properties p) { super(p); }
        @Override Kind kind() { return Kind.LARGE_TEE; }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(kind().part, TURN);
    }

    @Override
    public int inward(BlockState state) {
        int in = kind().shape.inward()[state.getValue(kind().part)], out = 0;
        for (Direction d : Direction.values()) {
            if ((in & bit(d)) == 0) continue;
            Vec3i v = turned(state.getValue(TURN), d.getUnitVec3i());
            out |= bit(Direction.getNearest(v.getX(), v.getY(), v.getZ(), Direction.UP));
        }
        return out;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return kind().box(state.getValue(kind().part), state.getValue(TURN));
    }

    // --- turning

    static Vec3i turned(int turn, Vec3i v) {
        int[] m = LabyrinthPipeKitData.TURNS;
        int i = 9 * turn;
        return new Vec3i(m[i] * v.getX() + m[i + 1] * v.getY() + m[i + 2] * v.getZ(),
                m[i + 3] * v.getX() + m[i + 4] * v.getY() + m[i + 5] * v.getZ(),
                m[i + 6] * v.getX() + m[i + 7] * v.getY() + m[i + 8] * v.getZ());
    }

    /** The turn that takes x to {@code x} and y to {@code y} (two directions square to each other). */
    static int turnOf(Vec3i x, Vec3i y) {
        for (int t = 0; t < 24; t++) if (turned(t, SIDE).equals(x) && turned(t, UP).equals(y)) return t;
        throw new IllegalArgumentException("not square: " + x + " and " + y);
    }

    private static Vec3i rotated(Rotation r, Vec3i v) {
        return switch (r) {
            case NONE -> v;
            case CLOCKWISE_90 -> new Vec3i(-v.getZ(), v.getY(), v.getX());
            case CLOCKWISE_180 -> new Vec3i(-v.getX(), v.getY(), -v.getZ());
            case COUNTERCLOCKWISE_90 -> new Vec3i(v.getZ(), v.getY(), -v.getX());
        };
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        int t = state.getValue(TURN);
        return state.setValue(TURN, turnOf(rotated(rotation, turned(t, SIDE)), rotated(rotation, turned(t, UP))));
    }

    /** Every piece is alike on both sides of its x-y plane, so its mirror image is the piece turned, with z the other way. */
    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        int t = state.getValue(TURN), sx = mirror == Mirror.FRONT_BACK ? -1 : 1, sz = mirror == Mirror.LEFT_RIGHT ? -1 : 1;
        Vec3i x = turned(t, SIDE), y = turned(t, UP), c = kind().cell(state.getValue(kind().part));
        int part = kind().partAt(c.getX(), c.getY(), -c.getZ());
        if (part < 0) return state;
        return state.setValue(TURN, turnOf(new Vec3i(sx * x.getX(), x.getY(), sz * x.getZ()), new Vec3i(sx * y.getX(), y.getY(), sz * y.getZ())))
                .setValue(kind().part, part);
    }

    // --- where a piece's cells are

    /** The middle cell of the piece's first opening. */
    private BlockPos originOf(BlockState state, BlockPos pos) {
        return pos.subtract(turned(state.getValue(TURN), kind().cell(state.getValue(kind().part))));
    }

    private Map<BlockPos, BlockState> cellsAt(BlockPos origin, int turn) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int p = 0; p < kind().shape.parts(); p++) {
            out.put(origin.offset(turned(turn, kind().cell(p))), defaultBlockState().setValue(kind().part, p).setValue(TURN, turn));
        }
        return out;
    }

    /**
     * Puts the whole piece down, for buildings and pictures: the middle cell of its first opening at {@code first}, going on
     * toward {@code along}. {@code side}: where a bend, an S or a T's branch goes off to, where a window has its glass, a torn
     * end its longest tongue; a support has its feet on the other side.
     */
    public void place(LevelAccessor level, BlockPos first, Direction side, Direction along) {
        cellsAt(first, turnOf(side.getUnitVec3i(), along.getUnitVec3i())).forEach((p, s) -> level.setBlock(p, s, UPDATE_CLIENTS));
    }

    /** How far a pipe's section goes from its middle cell: 1 for all that is 3 wide, 2 for the 5-wide pipe and its pieces, 0 for any other block. */
    public static int halfWidth(Block block) {
        if (block instanceof LabyrinthPipeKitBlock kit) return kit.kind().half;
        return block instanceof LabyrinthPipeMedBlock ? 1 : block instanceof LabyrinthPipeLargeBlock ? 2 : 0;
    }

    /** From a section's low corner to its middle cell. */
    private static Vec3i across(Direction.Axis axis, int half) {
        return new Vec3i(axis == Direction.Axis.X ? 0 : half, axis == Direction.Axis.Y ? 0 : half, axis == Direction.Axis.Z ? 0 : half);
    }

    /** The middle cell of the open end that the block at {@code pos} has on its {@code face}, or null: of a straight pipe or a piece. */
    public static @Nullable BlockPos openEnd(BlockState state, BlockPos pos, Direction face) {
        Direction.Axis axis = face.getAxis();
        if (state.getBlock() instanceof LabyrinthPipeMedBlock) {
            if (state.getValue(LabyrinthPipeMedBlock.AXIS) != axis) return null;
            return pos.subtract(LabyrinthPipeMedBlock.partPos(BlockPos.ZERO, axis, state.getValue(LabyrinthPipeMedBlock.PART))).offset(across(axis, 1));
        }
        if (state.getBlock() instanceof LabyrinthPipeLargeBlock) {
            if (state.getValue(LabyrinthPipeLargeBlock.AXIS) != axis) return null;
            return pos.subtract(LabyrinthPipeLargeBlock.partPos(BlockPos.ZERO, axis, state.getValue(LabyrinthPipeLargeBlock.PART))).offset(across(axis, 2));
        }
        if (!(state.getBlock() instanceof LabyrinthPipeKitBlock kit)) return null;
        BlockPos origin = kit.originOf(state, pos);
        int[] ports = kit.kind().shape.ports();
        for (int i = 0; i < ports.length; i += 6) {
            BlockPos mid = origin.offset(turned(state.getValue(TURN), new Vec3i(ports[i], ports[i + 1], ports[i + 2])));
            Vec3i out = turned(state.getValue(TURN), new Vec3i(ports[i + 3], ports[i + 4], ports[i + 5])), d = pos.subtract(mid);
            if (out.equals(face.getUnitVec3i()) && dot(d, out) == 0 && Math.max(Math.abs(d.getX()), Math.max(Math.abs(d.getY()), Math.abs(d.getZ()))) <= kit.kind().half) return mid;
        }
        return null;
    }

    private static int dot(Vec3i a, Vec3i b) {
        return a.getX() * b.getX() + a.getY() * b.getY() + a.getZ() * b.getZ();
    }

    // --- placing by hand

    /**
     * Where the piece goes: with its first opening against what was clicked, on the middle of an open pipe end if that is what
     * it was, else as {@link HandPlacement#lowCorner} sets such a section. It leans the way the player looks, across the clicked
     * face's axis (a window looks back at the player, a torn end lying down has its longest tongue on top). A slanted pipe goes on
     * from a slanted end, and so does the 45 degree bend, which closes the run.
     */
    @Nullable Plan plan(BlockPlaceContext ctx) {
        Direction face = ctx.getClickedFace();
        BlockPos behind = ctx.replacingClickedOnBlock() ? ctx.getClickedPos() : ctx.getClickedPos().relative(face.getOpposite());
        BlockState there = ctx.getLevel().getBlockState(behind);
        Kind kind = kind();
        BlockPos end = halfWidth(there.getBlock()) == kind.half ? openEnd(there, behind, face) : null;
        boolean onSlant = there.getBlock() instanceof LabyrinthPipeKitBlock k && (k.kind() == Kind.SLANT || k.kind() == Kind.ELBOW45 && end == null);
        if (onSlant && kind == Kind.SLANT) return nextSlant(ctx, there, behind);
        if (onSlant && kind == Kind.ELBOW45) return closeSlant(ctx, there, behind);

        BlockPos start;
        if (end != null) {
            start = end.relative(face);
        } else {
            start = HandPlacement.lowCorner(ctx, 2 * kind.half + 1).offset(across(face.getAxis(), kind.half));
        }
        Direction lean = kind == Kind.BURST && face.getAxis().isHorizontal() ? Direction.UP : looked(ctx, face.getAxis());
        int turn = turnOf(lean.getUnitVec3i().multiply(kind.lean), face.getUnitVec3i());
        if (kind == Kind.SLANT) start = start.relative(face, -1);   // its lowest cell is one up
        return new Plan(cellsAt(start, turn));
    }

    /** The way the player looks most, of those across {@code axis}. */
    private static Direction looked(BlockPlaceContext ctx, Direction.Axis axis) {
        for (Direction d : ctx.getNearestLookingDirections()) if (d.getAxis() != axis) return d;
        return axis == Direction.Axis.Y ? Direction.NORTH : Direction.UP;
    }

    /** +1 to go on the way the slanted piece was drawn, -1 the other way: by the clicked face, then by the look. A bend has one way only. */
    private static int along(BlockPlaceContext ctx, BlockState there, Vec3i step) {
        if (there.getBlock() instanceof LabyrinthPipeKitBlock k && k.kind() == Kind.ELBOW45) return 1;
        int s = dot(ctx.getClickedFace().getUnitVec3i(), step);
        for (Direction d : ctx.getNearestLookingDirections()) if (s == 0) s = dot(d.getUnitVec3i(), step);
        return s < 0 ? -1 : 1;
    }

    private static Slant slant() {
        return (Slant) McSlimeBlocks.LABYRINTH_PIPE_MED_SLANT.get();
    }

    private static BlockState slantState(int part, int turn) {
        return slant().defaultBlockState().setValue(Kind.SLANT.part, part).setValue(TURN, turn);
    }

    private static Vec3i next(int part) {
        return new Vec3i(LabyrinthPipeKitData.SLANT_NEXT[3 * part], LabyrinthPipeKitData.SLANT_NEXT[3 * part + 1], LabyrinthPipeKitData.SLANT_NEXT[3 * part + 2]);
    }

    /** Where a row of a slanted run has a cell, at {@code at} or one step from it: after a bend half the rows begin a step sooner. */
    private static BlockPos inRow(BlockGetter level, BlockPos at, Vec3i step, BlockState row) {
        for (int i : new int[] {0, -1, 1}) if (dry(level.getBlockState(at.offset(step.multiply(i)))).equals(row)) return at.offset(step.multiply(i));
        return at;
    }

    /** One more length of a slanted run: each row of cells goes one further than it has got. */
    private static @Nullable Plan nextSlant(BlockPlaceContext ctx, BlockState there, BlockPos at) {
        LabyrinthPipeKitBlock from = (LabyrinthPipeKitBlock) there.getBlock();
        int turn = there.getValue(TURN);
        Vec3i step = turned(turn, SLANTED).multiply(along(ctx, there, turned(turn, SLANTED)));
        BlockPos origin = from.originOf(there, at);
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int p = 0; p < Kind.SLANT.shape.parts(); p++) {
            BlockPos q = from.kind() == Kind.SLANT ? inRow(ctx.getLevel(), origin.offset(turned(turn, Kind.SLANT.cell(p))), step, slantState(p, turn))
                    : origin.offset(turned(turn, next(p)));
            for (int i = 0; i < 256 && ctx.getLevel().getBlockState(q).getBlock() instanceof Slant; i++) q = q.offset(step);
            out.put(q, slantState(p, turn));
        }
        return new Plan(out);
    }

    /**
     * The 45 degree bend at the end of a slanted run. The run's axis goes through the point half a block up from a bend's first
     * opening; of the places on that axis where the bend can stand, the first that is free. {@link #gap} fills the rows between.
     */
    private @Nullable Plan closeSlant(BlockPlaceContext ctx, BlockState there, BlockPos at) {
        int turn = there.getValue(TURN), s = along(ctx, there, turned(turn, SLANTED));
        Vec3i step = turned(turn, SLANTED).multiply(s);
        BlockPos axis2 = ((LabyrinthPipeKitBlock) there.getBlock()).originOf(there, at).multiply(2).offset(turned(turn, UP));   // in half blocks
        List<Integer> ways = new ArrayList<>();
        for (Direction d : ctx.getNearestLookingDirections()) {
            for (int t = 0; t < 24; t++) {
                if (turned(t, SLANTED).equals(step.multiply(-1)) && turned(t, UP).multiply(-1).equals(d.getUnitVec3i())) ways.add(t);
            }
        }
        for (int t : ways) {
            for (int k = 0; k < 256; k++) {
                BlockPos o2 = axis2.offset(step.multiply(k)).subtract(turned(t, UP));
                if ((o2.getX() & 1) != 0 || (o2.getY() & 1) != 0 || (o2.getZ() & 1) != 0) continue;
                BlockPos o = new BlockPos(o2.getX() / 2, o2.getY() / 2, o2.getZ() / 2);
                Map<BlockPos, BlockState> bend = cellsAt(o, t);
                if (!bend.keySet().stream().allMatch(q -> ctx.getLevel().getBlockState(q).canBeReplaced(ctx))) continue;
                Map<BlockPos, BlockState> gap = gap(ctx.getLevel(), o, t);
                if (gap == null) break;
                bend.putAll(gap);
                return new Plan(bend);
            }
        }
        return null;
    }

    /** The slanted cells missing between a bend and the run it closes, or null if there is no run within three cells. */
    private static @Nullable Map<BlockPos, BlockState> gap(BlockGetter level, BlockPos origin, int turn) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int p = 0; p < Kind.SLANT.shape.parts(); p++) {
            BlockPos q = origin.offset(turned(turn, next(p)));
            int i = 0;
            while (i < 3 && level.getBlockState(q).canBeReplaced()) {
                out.put(q, slantState(p, turn));
                q = q.offset(turned(turn, SLANTED));
                i++;
            }
            if (!(level.getBlockState(q).getBlock() instanceof LabyrinthPipeKitBlock)) return null;
        }
        return out;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Plan plan = context instanceof Planned p ? p.plan : plan(context);
        return plan == null ? null : HandPlacement.stateIfFits(context, plan.cells());
    }

    /** The item's part of it: only the item can hand on a plan whose cells are not where the player clicked. */
    static final class Planned extends BlockPlaceContext {
        final Plan plan;

        Planned(BlockPlaceContext from, BlockPos cell, Plan plan) {
            super(from.getLevel(), from.getPlayer(), from.getHand(), from.getItemInHand(),
                    new BlockHitResult(Vec3.atCenterOf(cell), from.getClickedFace(), cell, false));
            this.plan = plan;
        }
    }

    /** The pieces' item: places the whole piece, though none of it may lie in the cell that was clicked. */
    public static final class Item extends BlockItem {
        public Item(Block block, net.minecraft.world.item.Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public @Nullable BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
            Plan plan = ((LabyrinthPipeKitBlock) getBlock()).plan(context);
            if (plan == null) return null;
            BlockPos cell = plan.cells().containsKey(context.getClickedPos()) ? context.getClickedPos() : plan.cells().keySet().iterator().next();
            return context.getLevel().getBlockState(cell).canBeReplaced() ? new Planned(context, cell, plan) : null;
        }

        @Override
        protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
            if (!super.placeBlock(context, state)) return false;
            if (context instanceof Planned p) HandPlacement.placeRest(context.getLevel(), context.getClickedPos(), p.plan.cells());
            return true;
        }
    }

    /** The straight pipe used on an open end lines up with it: its own placing knows only its own ends. */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        int half = kind().half;
        if (stack.getItem() instanceof BlockItem item && (half == 1 ? item.getBlock() instanceof LabyrinthPipeMedBlock : item.getBlock() instanceof LabyrinthPipeLargeBlock)) {
            BlockPos end = openEnd(state, pos, hit.getDirection());
            if (end != null) {
                BlockPos low = end.relative(hit.getDirection()).subtract(across(hit.getDirection().getAxis(), half));
                for (BlockPos q : BlockPos.betweenClosed(end.offset(-half, -half, -half), end.offset(half, half, half))) {
                    if (q.get(hit.getDirection().getAxis()) != end.get(hit.getDirection().getAxis()) || level.getBlockState(q).canBeReplaced()) continue;
                    BlockPos on = q.immutable();
                    BlockPlaceContext ctx = new BlockPlaceContext(level, player, hand, stack,
                            new BlockHitResult(Vec3.atCenterOf(on).relative(hit.getDirection(), 0.5), hit.getDirection(), on, false));
                    if (HandPlacement.lowCorner(ctx, 2 * half + 1).equals(low)) return item.place(ctx);
                }
            }
        }
        return super.useItemOn(stack, state, level, pos, player, hand, hit);
    }

    // --- breaking by hand

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        List<BlockPos> rest = new ArrayList<>();
        cellsAt(originOf(state, pos), state.getValue(TURN)).forEach((p, s) -> {
            BlockPos q = kind() == Kind.SLANT ? inRow(level, p, turned(state.getValue(TURN), SLANTED), s) : p;
            if (dry(level.getBlockState(q)).equals(s)) rest.add(q);
        });
        HandPlacement.breakRest(level, pos, rest);
        return super.playerWillDestroy(level, pos, state, player);
    }
}
