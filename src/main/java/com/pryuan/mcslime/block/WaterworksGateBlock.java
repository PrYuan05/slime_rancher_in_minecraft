package com.pryuan.mcslime.block;

import com.pryuan.mcslime.block.LabyrinthCopperGateBlock.Gate;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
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
 * The Waterworks' round-topped steel gate (SR2's DoorBlocker_B, gate 7, and the smaller labyDoorSimple_steel, gate 3): the whole leaf sinks
 * into its sill when a button near it is pressed ({@link LabyrinthCopperGateBlock#openNear} looks for it too) or a redstone signal reaches
 * it, and stays down. The leaf is as wide as the round opening it stands in, so it reaches a little over its cells into those of the wall:
 * its cells are the ones that lie wholly in the opening, and its first cell's block entity draws all of it.
 *
 * <p>{@link #AXIS} is the way its line runs. {@link #PART} is 8 times the row plus the column, which counts from 4 less than the first cell
 * right of the middle: the middle lies between columns 3 and 4. Column 4 of row 0 has the block entity.
 */
public class WaterworksGateBlock extends Block implements EntityBlock {
    /**
     * How big it is, in px. radius: of the arch; spring: the arch's middle over the floor; sill: the height of the steel sill it stands in.
     */
    public enum Size {
        GREAT(53, 70, 8), SMALL(35, 38, 6);

        public final int radius, spring, sill;

        Size(int radius, int spring, int sill) {
            this.radius = radius;
            this.spring = spring;
            this.sill = sill;
        }

        /** The gate's height over the floor, in blocks. */
        public float height() {
            return (radius + spring) / 16.0F;
        }

        /** How far it sinks, in blocks: till it is level with its sill. */
        public float way() {
            return (radius + spring - sill) / 16.0F;
        }

        /** Whether the cell of this column (0: right of the middle) and row lies wholly in the opening. */
        public boolean has(int column, int row) {
            int far = 16 * (column < 0 ? -column : column + 1), up = Math.max(0, 16 * (row + 1) - spring);
            return far * far + up * up <= radius * radius;
        }
    }

    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 63);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final EnumProperty<Gate> GATE = LabyrinthCopperGateBlock.GATE;
    private static final int CORE = 4;
    /** The leaf in a cell: across a line along x, along z. */
    private static final VoxelShape LEAF_X = Block.box(0, 0, 3, 16, 16, 13), LEAF_Z = Block.box(3, 0, 0, 13, 16, 16);

    public final Size size;

    public WaterworksGateBlock(Size size, Properties properties) {
        super(properties);
        this.size = size;
        registerDefaultState(stateDefinition.any().setValue(PART, CORE).setValue(AXIS, Direction.Axis.X).setValue(GATE, Gate.SHUT));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, AXIS, GATE);
    }

    // --- its cells

    private static int column(BlockState state) {
        return state.getValue(PART) % 8 - CORE;
    }

    public static int row(BlockState state) {
        return state.getValue(PART) / 8;
    }

    /** The cell with the block entity of the gate that has {@code state} at {@code pos}. */
    public static BlockPos coreOf(BlockState state, BlockPos pos) {
        return pos.relative(state.getValue(AXIS), -column(state)).below(row(state));
    }

    /** All its cells, shut, from the bottom row up. */
    public Map<BlockPos, BlockState> cells(BlockPos core, Direction.Axis axis) {
        Map<BlockPos, BlockState> out = new LinkedHashMap<>();
        for (int part = 0; part < 64; part++) {
            int column = part % 8 - CORE, row = part / 8;
            if (size.has(column, row)) out.put(core.relative(axis, column).above(row), defaultBlockState().setValue(PART, part).setValue(AXIS, axis));
        }
        return out;
    }

    /** Whether {@code found} is the cell {@code shut} of a gate, however far that is open. */
    static boolean sameCell(BlockState found, BlockState shut) {
        return found.is(shut.getBlock()) && found.setValue(GATE, Gate.SHUT) == shut;
    }

    /** The state counted from the line's other end. */
    private static BlockState backwards(BlockState state) {
        return state.setValue(PART, 8 * row(state) + 7 - state.getValue(PART) % 8);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        Direction.Axis axis = state.getValue(AXIS);
        return switch (rotation) {
            case NONE -> state;
            case CLOCKWISE_180 -> backwards(state);
            case CLOCKWISE_90 -> axis == Direction.Axis.X ? state.setValue(AXIS, Direction.Axis.Z) : backwards(state).setValue(AXIS, Direction.Axis.X);
            case COUNTERCLOCKWISE_90 -> axis == Direction.Axis.Z ? state.setValue(AXIS, Direction.Axis.X) : backwards(state).setValue(AXIS, Direction.Axis.Z);
        };
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        Direction.Axis over = mirror == Mirror.FRONT_BACK ? Direction.Axis.X : Direction.Axis.Z;
        return mirror != Mirror.NONE && state.getValue(AXIS) == over ? backwards(state) : state;
    }

    // --- shape

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape leaf = state.getValue(AXIS) == Direction.Axis.X ? LEAF_X : LEAF_Z, sill = row(state) == 0 ? Block.box(0, 0, 0, 16, size.sill, 16) : Shapes.empty();
        return state.getValue(GATE) == Gate.OPEN ? sill : Shapes.or(leaf, sill);
    }

    /** The sill of the lowest cells is a block model; the leaf is drawn by the block entity. */
    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return row(state) == 0 ? RenderShape.MODEL : RenderShape.INVISIBLE;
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
        if (!(state.getBlock() instanceof WaterworksGateBlock) || state.getValue(GATE) != Gate.SHUT) return false;
        if (!(level.getBlockEntity(coreOf(state, pos)) instanceof WaterworksGateBlockEntity be)) return false;
        be.sink(level);
        return true;
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, @Nullable Orientation orientation, boolean moved) {
        super.neighborChanged(state, level, pos, from, orientation, moved);
        if (level instanceof ServerLevel sl && state.getValue(GATE) == Gate.SHUT && sl.hasNeighborSignal(pos)) open(sl, pos);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(PART) == CORE ? new WaterworksGateBlockEntity(pos, state) : null;
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || state.getValue(GATE) != Gate.SINKING || type != McSlimeBlockEntities.WATERWORKS_GATE.get()) return null;
        return (l, p, s, be) -> ((WaterworksGateBlockEntity) be).serverTick((ServerLevel) l);
    }

    // --- by hand: the whole gate or nothing, square to the way the player looks

    private Map<BlockPos, BlockState> planned(BlockPlaceContext ctx) {
        return cells(ctx.getClickedPos(), ctx.getHorizontalDirection().getClockWise().getAxis());
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return HandPlacement.stateIfFits(context, planned(context));
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        HandPlacement.placeRest(level, pos, cells(coreOf(state, pos), state.getValue(AXIS)));
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        List<BlockPos> rest = new ArrayList<>();
        cells(coreOf(state, pos), state.getValue(AXIS)).forEach((p, shut) -> {
            if (sameCell(level.getBlockState(p), shut)) rest.add(p);
        });
        HandPlacement.breakRest(level, pos, rest);
        return super.playerWillDestroy(level, pos, state, player);
    }
}
