package com.pryuan.mcslime.block;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import com.pryuan.mcslime.mechanic.beam.RadiantBeamNetwork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Craftable SR2 Radiant Projector gadget: intercepts a radiant light beam and reflects it
 * along its {@link #FACING} direction, or 45 degrees clockwise of it when {@link #DIAGONAL}.
 * Right-clicking turns it clockwise by 45 degrees (eight ways, user 2026-12-20: 「投射器要 8 個方向、可以斜放」).
 */
public class RadiantProjectorBlock extends Block implements TallPrismaDevice {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /**
     * L6 (the Sky's deck chain, SR2 29116): a projector set to throw the beam straight up instead of along its facing.
     * False by default, so every projector placed so far, and every one a player places, stays level; only the
     * Labyrinth's layout sets it. Turning one by hand still turns its facing and leaves it aimed up.
     */
    public static final BooleanProperty AIM_UP = BooleanProperty.create("aim_up");
    /**
     * Turned a further 45 degrees clockwise of {@link #FACING} (north + diagonal = north-east). False by default, so
     * projectors saved before it existed load facing the way they did.
     */
    public static final BooleanProperty DIAGONAL = BooleanProperty.create("diagonal");

    /**
     * Whether a beam reaches it: its glass ball glows gold then, else red. Only its look; no puzzle asks for it. False by default, so
     * projectors saved before it existed load unlit. A beam sets it ({@link #reached}), and from then on the projector looks every
     * {@link #LOOK} ticks whether any is still there. (Not the network when a source goes: that also runs while a chunk is unloaded.)
     */
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final int LOOK = 10, QUIETLY = UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE;   // the upper half and the blocks beside it are not asked for anything

    /** The beam's step per block from a projector in {@code state}: {dx, dy, dz}, a diagonal one moving in x and z at once. */
    public static int[] beamStep(BlockState state) {
        if (state.hasProperty(AIM_UP) && state.getValue(AIM_UP)) return new int[]{0, 1, 0};
        Direction f = state.getValue(FACING);
        if (!state.hasProperty(DIAGONAL) || !state.getValue(DIAGONAL)) return new int[]{f.getStepX(), 0, f.getStepZ()};
        Direction cw = f.getClockWise();
        return new int[]{f.getStepX() + cw.getStepX(), 0, f.getStepZ() + cw.getStepZ()};
    }

    /** Where a projector in {@code state} sends the beam: up when {@link #AIM_UP}, else along its facing. */
    public static Direction beamDirection(BlockState state) {
        return state.hasProperty(AIM_UP) && state.getValue(AIM_UP) ? Direction.UP : state.getValue(FACING);
    }

    public RadiantProjectorBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_CYAN)
                .strength(1.5F, 6.0F)
                .sound(SoundType.METAL)
                .noOcclusion()
                .lightLevel(s -> 7));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(AIM_UP, false).setValue(DIAGONAL, false).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, AIM_UP, DIAGONAL, LIT);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        if (!TallPrismaDevice.hasRoomAbove(ctx)) return null;
        // eight ways: the nearest 45 degrees to where the player looks; an odd eighth is the facing before it, turned
        int eighth = net.minecraft.util.Mth.floor(ctx.getRotation() / 45.0F + 0.5F) & 7;
        return defaultBlockState()
                .setValue(FACING, Direction.fromYRot((eighth & ~1) * 45.0F))
                .setValue(DIAGONAL, (eighth & 1) == 1);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) TallPrismaDevice.ensureUpper(level, pos);
        if (state.getValue(LIT)) level.scheduleTick(pos, this, LOOK);
    }

    /** A beam has reached the projector at {@code pos}, which is in {@code state}. */
    public static void reached(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.getValue(LIT)) level.setBlock(pos, state.setValue(LIT, true), QUIETLY);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) return;
        if (RadiantBeamNetwork.reaches(level, pos)) level.scheduleTick(pos, this, LOOK);
        else level.setBlock(pos, state.setValue(LIT, false), QUIETLY);
    }

    @Override
    public VoxelShape upperShape(BlockState lower) {
        return (lower.getValue(AIM_UP) ? PrismaShapes.RADIANT_PROJECTOR_UPPER_AIMED_UP : PrismaShapes.RADIANT_PROJECTOR_UPPER).get(lower.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            // 45 degrees clockwise: north -> north-east (diagonal) -> east -> south-east -> ...
            BlockState next = state.getValue(DIAGONAL)
                    ? state.setValue(FACING, state.getValue(FACING).getClockWise()).setValue(DIAGONAL, false)
                    : state.setValue(DIAGONAL, true);
            level.setBlock(pos, next, 3);
            level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.RADIANT_PROJECTOR_ROTATE.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return PrismaShapes.RADIANT_PROJECTOR.get(state.getValue(FACING));
    }
}
