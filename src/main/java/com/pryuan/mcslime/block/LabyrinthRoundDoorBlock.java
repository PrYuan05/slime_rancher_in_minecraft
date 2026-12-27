package com.pryuan.mcslime.block;

import com.pryuan.mcslime.block.LabyrinthCopperGateBlock.Gate;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * SR2's round door (labyDoorOrnate_bronze): a bronze tube through a wall two blocks thick, shut by a round stone leaf. When a button
 * near it is pressed ({@link #openNear}) or a redstone signal reaches it, the leaf sinks into the wall under it and stays there; one
 * walks through the tube. User 2026-12-24: 「圓門可以」.
 *
 * <p>It fills a hole 5 wide, 5 high and 2 deep, the corners too; its outer ring, 7.75 blocks across, lies on the wall round that.
 * {@link #PART} counts the cells as one sees them from the front, row by row from the top left: first the front's 25, then the 25
 * behind them. {@link #FACING} is the front, the side with the light, and the front's {@link #MIDDLE} is the door's place.
 */
public class LabyrinthRoundDoorBlock extends Block implements EntityBlock {
    /** Its width and height in blocks. */
    public static final int SIZE = 5;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 2 * SIZE * SIZE - 1);
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** Shut; the leaf on its way down (the block entity's renderer draws it, a cell lets you by once it has left it); down. */
    public static final EnumProperty<Gate> GATE = LabyrinthCopperGateBlock.GATE;
    /** The part in the front's middle. */
    public static final int MIDDLE = SIZE * SIZE / 2;
    /** The part under it in the lowest row, one of the last that the leaf leaves: it holds the block entity. */
    static final int FOOT = MIDDLE + SIZE * (SIZE / 2);

    public LabyrinthRoundDoorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, MIDDLE).setValue(FACING, Direction.SOUTH).setValue(GATE, Gate.SHUT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, FACING, GATE);
    }

    // --- its cells

    /** How many cells a part lies right of the door's middle as one sees it from the front, over it and behind it. */
    static int right(int part) {
        return part % SIZE - SIZE / 2;
    }

    static int up(int part) {
        return SIZE / 2 - part / SIZE % SIZE;
    }

    static int behind(int part) {
        return part / (SIZE * SIZE);
    }

    /** Where a part of the door lies whose front's middle is {@code middle}. */
    public static BlockPos cell(BlockPos middle, Direction facing, int part) {
        return middle.relative(facing.getCounterClockWise(), right(part)).above(up(part)).relative(facing, -behind(part));
    }

    /** The front's middle of the door that has {@code state} at {@code pos}. */
    public static BlockPos middleOf(BlockState state, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        int part = state.getValue(PART);
        return pos.relative(facing.getCounterClockWise(), -right(part)).below(up(part)).relative(facing, behind(part));
    }

    /** All 50 cells of a shut door whose front's middle is {@code middle}. */
    public Map<BlockPos, BlockState> cells(BlockPos middle, Direction facing) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int part : PART.getPossibleValues()) out.put(cell(middle, facing, part), defaultBlockState().setValue(PART, part).setValue(FACING, facing));
        return out;
    }

    /** Whether {@code found} is the cell {@code shut} of a door, however far that is open. */
    static boolean sameCell(BlockState found, BlockState shut) {
        return found.is(shut.getBlock()) && found.setValue(GATE, Gate.SHUT) == shut;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        if (mirror == Mirror.NONE) return state;
        int part = state.getValue(PART);
        return state.setValue(FACING, mirror.mirror(state.getValue(FACING))).setValue(PART, part - 2 * right(part));
    }

    // --- shape

    private static final List<Map<Direction, VoxelShape>> OPEN = shapes(false), SHUT = shapes(true);

    /** What stands in the way in each part: the tube, 39 px in radius inside, in steps 4 px wide; shut, the leaf as well. */
    private static List<Map<Direction, VoxelShape>> shapes(boolean shut) {
        List<Map<Direction, VoxelShape>> out = new ArrayList<>();
        for (int part : PART.getPossibleValues()) {                       // of a door that faces north: seen from the front, x runs to the left
            VoxelShape s = !shut ? Shapes.empty() : behind(part) == 0 ? Block.box(0, 0, 7, 16, 16, 16) : Block.box(0, 0, 0, 16, 16, 8);
            int foot = 16 * up(part) - 8;                                 // the cell's, over the door's middle
            for (int x = 0; x < 16; x += 4) {
                int across = 16 * right(part) - 6 + x, tube = Math.round(Mth.sqrt(39 * 39 - across * across));
                int over = Math.max(tube - foot, 0), under = Math.min(-tube - foot, 16);
                if (over < 16) s = Shapes.or(s, Block.box(12 - x, over, 0, 16 - x, 16, 16));
                if (under > 0) s = Shapes.or(s, Block.box(12 - x, 0, 0, 16 - x, under, 16));
            }
            out.add(Shapes.rotateHorizontal(s.optimize()));
        }
        return out;
    }

    static VoxelShape shape(boolean shut, int part, Direction facing) {
        return (shut ? SHUT : OPEN).get(part).get(facing);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state.getValue(GATE) != Gate.OPEN, state.getValue(PART), state.getValue(FACING));
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return state.getValue(GATE) == Gate.OPEN;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    /** The light round the front, and the ball in the leaf's middle: from one cell, the same shut and open. */
    public static int light(BlockState state) {
        return state.getValue(PART) == MIDDLE ? 10 : 0;
    }

    // --- opening

    /** How high the shut leaf's top is over the door's middle, and how far down the leaf goes, in blocks. */
    protected float top() {
        return LabyrinthRoundDoorBlockEntity.TOP;
    }

    protected float drop() {
        return LabyrinthRoundDoorBlockEntity.DEPTH;
    }

    /** Opens the shut door that the cell at {@code pos} is part of. False if there is none, or not all of it. */
    public static boolean open(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof LabyrinthRoundDoorBlock) || state.getValue(GATE) != Gate.SHUT) return false;
        if (!(level.getBlockEntity(cell(middleOf(state, pos), state.getValue(FACING), FOOT)) instanceof LabyrinthRoundDoorBlockEntity be)) return false;
        be.sink(level);
        return true;
    }

    /** Opens every shut door within {@link LabyrinthCopperGateBlock#REACH} blocks of a button that has none of its own ({@link RisingRoutes#paired}). Returns how many doors stand there, open ones too. */
    public static int openNear(ServerLevel level, BlockPos at) {
        int n = 0, reach = LabyrinthCopperGateBlock.REACH, r = (reach >> 4) + 1;
        for (int cx = (at.getX() >> 4) - r; cx <= (at.getX() >> 4) + r; cx++) {
            for (int cz = (at.getZ() >> 4) - r; cz <= (at.getZ() >> 4) + r; cz++) {
                if (!level.hasChunk(cx, cz)) continue;
                for (BlockPos p : List.copyOf(level.getChunk(cx, cz).getBlockEntitiesPos())) {
                    if (!p.closerThan(at, reach) || !(level.getBlockEntity(p) instanceof LabyrinthRoundDoorBlockEntity) || RisingRoutes.paired(level, p)) continue;
                    n++;
                    open(level, p);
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
        return state.getValue(PART) == FOOT ? new LabyrinthRoundDoorBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || state.getValue(GATE) != Gate.SINKING || type != McSlimeBlockEntities.LABYRINTH_ROUND_DOOR.get()) return null;
        return (l, p, s, be) -> ((LabyrinthRoundDoorBlockEntity) be).serverTick((ServerLevel) l);
    }

    // --- by hand: the whole door or nothing, its lowest middle cell where the player clicks, its front to the player

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return HandPlacement.stateIfFits(context, cells(context.getClickedPos().above(SIZE / 2), context.getHorizontalDirection().getOpposite()));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        HandPlacement.placeRest(level, pos, cells(middleOf(state, pos), state.getValue(FACING)));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        List<BlockPos> rest = new ArrayList<>();
        cells(middleOf(state, pos), state.getValue(FACING)).forEach((p, shut) -> {
            if (sameCell(level.getBlockState(p), shut)) rest.add(p);
        });
        HandPlacement.breakRest(level, pos, rest);
        return super.playerWillDestroy(level, pos, state, player);
    }
}
