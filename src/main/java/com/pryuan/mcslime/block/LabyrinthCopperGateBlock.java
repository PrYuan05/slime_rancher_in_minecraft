package com.pryuan.mcslime.block;

import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SR2's barred copper gate (labyrinthDoor_simple, SR2's HubMainPathDoors): an arch 4 blocks wide and 4 high that sinks into the
 * floor when a portal switch near it is pressed ({@link #openNear}) or a redstone signal reaches it, and stays down.
 * User 2026-12-23: 「銅柵欄要可以因為按按鈕而開啟所以看你要不要換可以斜放的門(然後碰撞用柵欄這樣」.
 *
 * <p>It stands on a line that {@link #TURN} turns by 45 degrees at a time from east, by way of north-east, so also across the
 * corner of a room. {@link #PART} counts its cells along that line ({@link #columns}: 4, or 3 that touch at their corners when it
 * stands askew) and then up. Standing straight it leaves its two top corners free ({@link #has}): the arch's corners are cut off
 * there. What stops you is thin, as a fence is.
 *
 * <p>Over the arch of a straight gate its cells hold the wall's stone ({@link DoorArch}), and that stays when the gate has sunk. The
 * two corner cells are parts of it that hold nothing else; by hand they go down as well, where nothing stands yet, but a
 * {@link LabyrinthArchCornerBlock} or the wall's own blocks do as well.
 */
public class LabyrinthCopperGateBlock extends Block implements EntityBlock, DoorArch.Door {
    /** The gate's height in blocks, and how far it sinks. */
    public static final int HEIGHT = 4;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 4 * HEIGHT - 1);
    public static final IntegerProperty TURN = IntegerProperty.create("turn", 0, 3);
    public static final EnumProperty<Gate> GATE = EnumProperty.create("gate", Gate.class);
    /** How far from a switch the gates it opens may stand, in blocks. */
    public static final int REACH = 24;

    /** Shut; on its way down (the block entity's renderer draws it, a cell lets you by once the gate has left it); down. */
    public enum Gate implements StringRepresentable {
        SHUT, SINKING, OPEN;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private static final VoxelShape[] BARS = {Block.box(0, 0, 5, 16, 16, 11), askew(true), Block.box(5, 0, 0, 11, 16, 16), askew(false)};
    /** The gate's top in its slot, level with the floor: only there to be aimed at. */
    private static final VoxelShape[] SLOT = {Block.box(0, 0, 5, 16, 1, 11), Shapes.join(askew(true), Block.box(0, 0, 0, 16, 1, 16), net.minecraft.world.phys.shapes.BooleanOp.AND),
            Block.box(5, 0, 0, 11, 1, 16), Shapes.join(askew(false), Block.box(0, 0, 0, 16, 1, 16), net.minecraft.world.phys.shapes.BooleanOp.AND)};

    /** A row of posts from corner to corner; north: from the south-west to the north-east. */
    private static VoxelShape askew(boolean north) {
        VoxelShape out = Shapes.empty();
        for (int i = 0; i < 4; i++) {
            double x0 = Math.max(0, 4 * i - 1), x1 = Math.min(16, 4 * i + 5);
            out = Shapes.or(out, north ? Block.box(x0, 0, 16 - x1, x1, 16, 16 - x0) : Block.box(x0, 0, x0, x1, 16, x1));
        }
        return out;
    }

    /** By turn and part: the stone over the arch, and with the gate standing in it. */
    private static final VoxelShape[][] STONE = new VoxelShape[4][4 * HEIGHT], SHUT = new VoxelShape[4][4 * HEIGHT];

    static {
        for (int turn = 0; turn < 4; turn++) for (int part = 0; part < 4 * HEIGHT; part++) {
            DoorArch.Cell at = archCell(turn, part);
            STONE[turn][part] = at == null ? Shapes.empty() : at.shape();
            SHUT[turn][part] = at != null && !has(turn, part) ? STONE[turn][part] : Shapes.or(BARS[turn], STONE[turn][part]);
        }
    }

    public LabyrinthCopperGateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(TURN, 0).setValue(GATE, Gate.SHUT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, TURN, GATE);
    }

    // --- its cells

    public static int columns(int turn) {
        return turn % 2 == 0 ? 4 : 3;
    }

    /** The cell {@code n} on from {@code from} along the line of a gate turned {@code eighth} times 45 degrees, 0..7: from 4 on the line runs backwards. */
    public static BlockPos step(BlockPos from, int eighth, int n) {
        double a = Math.toRadians(45 * eighth);
        return from.offset(n * (int) Math.round(Math.cos(a)), 0, -n * (int) Math.round(Math.sin(a)));
    }

    /** The first cell of the bottom row of the gate that has {@code state} at {@code pos}. */
    public static BlockPos originOf(BlockState state, BlockPos pos) {
        int turn = state.getValue(TURN), n = columns(turn), part = state.getValue(PART);
        return step(pos, turn, -(part % n)).below(part / n);
    }

    /** The middle of a gate whose first cell is {@code origin}. */
    public static Vec3 middle(BlockPos origin, int turn) {
        Vec3 last = Vec3.atBottomCenterOf(step(origin, turn, columns(turn) - 1));
        return Vec3.atBottomCenterOf(origin).add(last).scale(0.5).add(0, HEIGHT / 2.0, 0);
    }

    /** Whether a gate turned so has a cell {@code part}: the two at the ends of the top row are left to the wall, where the arch leaves room for its corners. */
    public static boolean has(int turn, int part) {
        return turn % 2 == 0 ? part != 4 * HEIGHT - 4 && part != 4 * HEIGHT - 1 : part < 3 * HEIGHT && part != 3 * HEIGHT - 3 && part != 3 * HEIGHT - 1;
    }

    /** All its cells, shut, from the bottom row's first. */
    public Map<BlockPos, BlockState> cells(BlockPos origin, int turn) {
        return cells(origin, turn, false);
    }

    /** The same, and with {@code corners} the two that hold only stone. */
    public Map<BlockPos, BlockState> cells(BlockPos origin, int turn, boolean corners) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int part = 0, n = columns(turn); part < n * HEIGHT; part++) {
            if (has(turn, part) || corners && archCell(turn, part) != null) {
                out.put(step(origin, turn, part % n).above(part / n), defaultBlockState().setValue(PART, part).setValue(TURN, turn));
            }
        }
        return out;
    }

    /** Where a cell lies under the stone over the arch; null for an askew gate, which has none. */
    static DoorArch.@Nullable Cell archCell(int turn, int part) {
        if (turn % 2 != 0) return null;
        return new DoorArch.Cell(DoorArch.FOUR_WIDE, turn == 0 ? Direction.Axis.X : Direction.Axis.Z, turn == 0 ? part % 4 : 3 - part % 4, part / 4);   // turned to 2 they are counted north
    }

    @Override
    public DoorArch.@Nullable Cell archCell(BlockState state) {
        return archCell(state.getValue(TURN), state.getValue(PART));
    }

    @Override
    public boolean stands(BlockState state) {
        return state.getValue(GATE) == Gate.SHUT;
    }

    /** The state with its line {@code eighth} times 45 degrees round from east; a line that runs backwards is counted from its other end. */
    private static BlockState turnedTo(BlockState state, int eighth) {
        int n = columns(state.getValue(TURN)), part = state.getValue(PART), e = Math.floorMod(eighth, 8);
        return state.setValue(TURN, e % 4).setValue(PART, e < 4 ? part : part / n * n + n - 1 - part % n);
    }

    /** Whether {@code found} is the cell {@code shut} of a gate, however far that is open. */
    static boolean sameCell(BlockState found, BlockState shut) {
        return found.is(shut.getBlock()) && found.setValue(GATE, Gate.SHUT) == shut;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return turnedTo(state, state.getValue(TURN) - 2 * rotation.ordinal());
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return switch (mirror) {
            case NONE -> state;
            case FRONT_BACK -> turnedTo(state, 4 - state.getValue(TURN));
            case LEFT_RIGHT -> turnedTo(state, -state.getValue(TURN));
        };
    }

    // --- shape

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int turn = state.getValue(TURN), part = state.getValue(PART);
        if (state.getValue(GATE) != Gate.OPEN) return SHUT[turn][part];
        return part < columns(turn) ? SLOT[turn] : STONE[turn][part];
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return (state.getValue(GATE) == Gate.OPEN ? STONE : SHUT)[state.getValue(TURN)][state.getValue(PART)];
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return stands(state) || !STONE[state.getValue(TURN)][state.getValue(PART)].isEmpty() ? RenderShape.MODEL : RenderShape.INVISIBLE;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    // --- opening

    /** Opens the shut gate that the cell at {@code pos} is part of. False if there is none, or not all of it. */
    public static boolean open(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LabyrinthCopperGateBlock) || state.getValue(GATE) != Gate.SHUT) return false;
        BlockPos origin = originOf(state, pos);
        if (!(level.getBlockEntity(origin) instanceof LabyrinthCopperGateBlockEntity be)) return false;
        be.sink(level);
        LabyrinthSymbolPlateBlock.lightOver(level, origin, state.getValue(TURN));
        return true;
    }

    /**
     * Opens every shut gate within {@link #REACH} blocks of a switch, the Waterworks' steel ones ({@link WaterworksGateBlock}) too, but none that has
     * a switch of its own ({@link RisingRoutes#paired}). Returns how many gates stand there, open ones too.
     */
    public static int openNear(ServerLevel level, BlockPos at) {
        int n = 0, r = (REACH >> 4) + 1;
        for (int cx = (at.getX() >> 4) - r; cx <= (at.getX() >> 4) + r; cx++) {
            for (int cz = (at.getZ() >> 4) - r; cz <= (at.getZ() >> 4) + r; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockPos p : List.copyOf(level.getChunk(cx, cz).getBlockEntitiesPos())) {
                    if (!p.closerThan(at, REACH) || RisingRoutes.paired(level, p)) continue;
                    BlockEntity be = level.getBlockEntity(p);
                    if (be instanceof LabyrinthCopperGateBlockEntity) open(level, p);
                    else if (be instanceof WaterworksGateBlockEntity) WaterworksGateBlock.open(level, p);
                    else continue;
                    n++;
                }
            }
        }
        return n;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, @Nullable Orientation orientation, boolean moved) {
        super.neighborChanged(state, level, pos, from, orientation, moved);
        if (level instanceof ServerLevel sl && state.getValue(GATE) == Gate.SHUT && sl.hasNeighborSignal(pos)) open(sl, pos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == 0 ? new LabyrinthCopperGateBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || state.getValue(GATE) != Gate.SINKING || type != McSlimeBlockEntities.LABYRINTH_COPPER_GATE.get()) return null;
        return (l, p, s, be) -> ((LabyrinthCopperGateBlockEntity) be).serverTick((ServerLevel) l);
    }

    // --- by hand: the whole gate or nothing, square to the way the player looks, to the nearest 45 degrees

    private Map<BlockPos, BlockState> planned(BlockPlaceContext ctx) {
        int turn = Math.floorMod(-Mth.floor(ctx.getRotation() / 45.0F + 0.5F), 4);
        Map<BlockPos, BlockState> out = cells(step(ctx.getClickedPos(), turn, -1), turn, true);
        out.entrySet().removeIf(e -> !has(turn, e.getValue().getValue(PART)) && !HandPlacement.free(ctx, e.getKey(), e.getValue()));      // the gate goes in without its corners too
        return out;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return HandPlacement.stateIfFits(context, planned(context));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        HandPlacement.placeRest(level, pos, cells(originOf(state, pos), state.getValue(TURN), true));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        List<BlockPos> rest = new ArrayList<>();
        cells(originOf(state, pos), state.getValue(TURN), true).forEach((p, shut) -> {
            if (sameCell(level.getBlockState(p), shut)) rest.add(p);
        });
        HandPlacement.breakRest(level, pos, rest);
        return super.playerWillDestroy(level, pos, state, player);
    }
}
