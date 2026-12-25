package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The lower leaf of a water gate in the Waterworks' tower (SR2's objLaby_waterGateDoor01): a quarter of a disc, steel openwork round a quarter of
 * glass, under the arc that the building has. It sinks into the floor once and is gone; the arc and the glass over it stay (the user's recording
 * of 2026-12-20, 300 to 334 s).
 *
 * <p>This is the cell in the lowest corner, where the arc's middle is, and holds the block entity that draws the whole leaf. What stops you in
 * the rest of the hole is barriers in the cells that are free, which {@link LabyrinthTowerGateBlockEntity} puts there and takes away as the leaf
 * goes. {@link #FACING} is the way the front looks, the wall's face being the cell's; seen from there the leaf reaches to the right.
 */
public class LabyrinthTowerGateBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /** On the tower's upper floor the leaf's middle is on the floor; on the lower one it is three blocks under it, and the leaf is wider. */
    public static final BooleanProperty TALL = BooleanProperty.create("tall");
    public static final BooleanProperty SINKING = BooleanProperty.create("sinking");
    /** How many cells the leaf reaches to the right, and up. */
    public static final int REACH = 10;

    public LabyrinthTowerGateBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(TALL, true).setValue(SINKING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TALL, SINKING);
    }

    /** How far under the floor the leaf's middle is, in blocks. */
    public static int under(boolean tall) {
        return tall ? 0 : 3;
    }

    /** The leaf's radius, in blocks (docs/art_spec_v7/labyrinth/gen_tower_gate.py). */
    private static double radius(boolean tall) {
        return (tall ? 9.5 : 10.2) - 5.5 / 16;
    }

    /** How high the shut leaf is over the floor, so far to the right of its middle, in blocks; 0 where it is not. */
    public static double top(boolean tall, double right) {
        double r = radius(tall);
        return Math.max(0, Math.sqrt(Math.max(0, r * r - right * right)) - under(tall));
    }

    /** Whether the leaf, so many blocks down, is in the way in the cell so far to the right and up: it fills half of it. */
    static boolean covers(boolean tall, int right, int up, double depth) {
        return top(tall, right + 0.5) - depth >= up + 0.5;
    }

    public static BlockPos cell(BlockPos corner, Direction facing, int right, int up) {
        return corner.relative(facing.getCounterClockWise(), right).above(up);
    }

    /** Lets the leaf at {@code corner} down. False if none stands there, or it is on its way. */
    public static boolean open(ServerLevel level, BlockPos corner) {
        if (!(level.getBlockEntity(corner) instanceof LabyrinthTowerGateBlockEntity be) || be.getBlockState().getValue(SINKING)) return false;
        be.sink(level);
        return true;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        double depth = level.getBlockEntity(pos) instanceof LabyrinthTowerGateBlockEntity be ? be.depthNow(0.0F) : 0;
        return covers(state.getValue(TALL), 0, 0, depth) ? Shapes.block() : Shapes.empty();
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LabyrinthTowerGateBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != McSlimeBlockEntities.LABYRINTH_TOWER_GATE.get()) return null;
        return (l, p, s, be) -> ((LabyrinthTowerGateBlockEntity) be).serverTick((ServerLevel) l);
    }
}
