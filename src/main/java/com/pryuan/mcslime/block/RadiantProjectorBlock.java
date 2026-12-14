package com.pryuan.mcslime.block;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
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
 * along its {@link #FACING} direction. Right-clicking rotates clockwise by 90 degrees.
 */
public class RadiantProjectorBlock extends Block implements TallPrismaDevice {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    /**
     * L6 (the Sky's deck chain, SR2 29116): a projector set to throw the beam straight up instead of along its facing.
     * False by default, so every projector placed so far, and every one a player places, stays level; only the
     * Labyrinth's layout sets it. Turning one by hand still turns its facing and leaves it aimed up.
     */
    public static final BooleanProperty AIM_UP = BooleanProperty.create("aim_up");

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
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(AIM_UP, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, AIM_UP);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return TallPrismaDevice.hasRoomAbove(ctx) ? defaultBlockState().setValue(FACING, ctx.getHorizontalDirection()) : null;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!oldState.is(this)) TallPrismaDevice.ensureUpper(level, pos);
    }

    @Override
    public VoxelShape upperShape(BlockState lower) {
        return PrismaShapes.RADIANT_PROJECTOR_UPPER.get(lower.getValue(FACING));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!level.isClientSide()) {
            Direction next = state.getValue(FACING).getClockWise();
            level.setBlock(pos, state.setValue(FACING, next), 3);
            level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.RADIANT_PROJECTOR_ROTATE.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return PrismaShapes.RADIANT_PROJECTOR.get(state.getValue(FACING));
    }
}
