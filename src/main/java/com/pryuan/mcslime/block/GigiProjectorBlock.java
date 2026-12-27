package com.pryuan.mcslime.block;

import com.pryuan.mcslime.entity.npc.GigiEntity;
import com.pryuan.mcslime.progression.ProgressionSavedData;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * Gigi's projector: SR2's low lamp on three claws (model_projectorDevice) at 70 %, which stands in many rooms of the Grey Labyrinth. While
 * somebody is near, its lens shines and Gigi stands over it, made of light ({@link GigiProjectorBlockEntity}). A click on the lamp is a click
 * on her. The model is made by docs/art_spec_v7/facilities/build_gigi_projector.py.
 */
public class GigiProjectorBlock extends Block implements EntityBlock {
    /** The side without a claw. */
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final int LIGHT = 7;
    /** How far the lamp stands before the middle of its block, and the height of its glass: in blocks, as the model has them. */
    private static final double FORWARD = 0.7 / 16, GLASS = 5.9 / 16;
    private static final Map<Direction, VoxelShape> SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.box(2, 2, 3.8, 14, 6.2, 10.8), Block.box(4.5, 2, 1.2, 11.5, 6.2, 13.4),
            Block.box(0.1, 0, 1.4, 4.5, 3, 5.6), Block.box(11.5, 0, 1.4, 15.9, 3, 5.6), Block.box(6, 0, 12, 10, 3, 16)));

    public GigiProjectorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    /** The middle of the lens, where she stands. */
    public static Vec3 lens(BlockPos pos, Direction front) {
        return Vec3.atBottomCenterOf(pos).add(front.getStepX() * FORWARD, GLASS, front.getStepZ() * FORWARD);
    }

    static VoxelShape shape(Direction front) {
        return SHAPES.get(front);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape(state.getValue(FACING));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!state.getValue(LIT)) return InteractionResult.PASS;
        if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp && sl.getBlockEntity(pos) instanceof GigiProjectorBlockEntity lamp) {
            GigiEntity gigi = lamp.shown();
            if (gigi != null) return gigi.interactWithPlayer(sl, sp, ItemStack.EMPTY, ProgressionSavedData.get(sl));
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new GigiProjectorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide() || type != McSlimeBlockEntities.GIGI_PROJECTOR.get()) return null;
        return (l, p, s, lamp) -> ((GigiProjectorBlockEntity) lamp).tick((ServerLevel) l);
    }
}
