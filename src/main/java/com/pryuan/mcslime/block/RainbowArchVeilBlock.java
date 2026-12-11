package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The swirling rainbow in a Grey Labyrinth gateway arch (SR2: the rainbow arch behind the beam door). A thin sheet
 * across the arch's opening ({@link #AXIS} is the axis it spans), one block of it per cell; {@link #ROW} is its height
 * in the opening (0 at the foot), so the four rows' textures run into each other as one rainbow. It shows and glows
 * only while its gate is open ({@link #LIT}, kept by {@link RainbowArchVeilBlockEntity}); nothing collides with it:
 * the 3 x 3 portal in front of the arch does the travelling.
 */
public class RainbowArchVeilBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;
    public static final IntegerProperty ROW = IntegerProperty.create("row", 0, 4);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape ALONG_X = Block.box(0, 0, 6, 16, 16, 10);
    private static final VoxelShape ALONG_Z = Block.box(6, 0, 0, 10, 16, 16);

    public RainbowArchVeilBlock(BlockBehaviour.Properties properties) {
        super(properties
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .noCollision()
                .noOcclusion()
                .noLootTable()
                .lightLevel(s -> s.getValue(LIT) ? 12 : 0));
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.X).setValue(ROW, 0).setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AXIS, ROW, LIT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        if (!state.getValue(LIT)) return Shapes.empty();
        return state.getValue(AXIS) == Direction.Axis.X ? ALONG_X : ALONG_Z;
    }

    /** A rotated structure turns the sheet with it (the arch spans the other axis after a quarter turn). */
    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> state.setValue(AXIS, state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
            default -> state;
        };
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return Shapes.empty();
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RainbowArchVeilBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.RAINBOW_ARCH_VEIL.get()
                ? (l, p, s, be) -> RainbowArchVeilBlockEntity.serverTick((ServerLevel) l, p, s, (RainbowArchVeilBlockEntity) be)
                : null;
    }
}
