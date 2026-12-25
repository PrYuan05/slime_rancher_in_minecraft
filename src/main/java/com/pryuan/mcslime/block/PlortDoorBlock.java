package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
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
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * SR2 plort door: an unmineable stone slab, {@link PlortDoorBlockEntity#width()} x {@link PlortDoorBlockEntity#height()}
 * blocks (5 x 5 in the story caves, 3 x 3 in the labyrinth) with a round seal and a plort diamond, that sinks into the
 * floor once its linked {@link PlortStatueBlock} set or Gordo flag unlocks in {@code ProgressionSavedData}: a quarter
 * turn first, then down ({@link GemDoorMove}), its round hole stays, and only then can anyone get through. This block
 * is the bottom-centre cell; the rest of the slab is {@link PlortDoorPartBlock} cells it places itself. The whole slab
 * is drawn by {@code PlortDoorRenderer}. {@link #AXIS} is the axis the slab spans.
 */
public class PlortDoorBlock extends Block implements EntityBlock {
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    /** Unlocked, but the stone is still on its way down: nobody gets through yet. Doors opened in older saves lack it. */
    public static final BooleanProperty MOVING = BooleanProperty.create("moving");
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    public PlortDoorBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.DEEPSLATE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.DEEPSLATE_BRICKS)
                .noOcclusion());
        registerDefaultState(stateDefinition.any()
                .setValue(OPEN, false)
                .setValue(MOVING, false)
                .setValue(AXIS, Direction.Axis.X));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN, MOVING, AXIS);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        BlockState state = defaultBlockState().setValue(AXIS, ctx.getHorizontalDirection().getClockWise().getAxis());
        if (ctx.getItemInHand().has(DataComponents.BLOCK_ENTITY_DATA)) return state;   // a copied door keeps its own size
        java.util.Map<BlockPos, BlockState> cells = new java.util.LinkedHashMap<>();
        for (BlockPos p : PlortDoorBlockEntity.cells(ctx.getClickedPos(), state.getValue(AXIS), PlortDoorBlockEntity.LABYRINTH_SIZE,
                PlortDoorBlockEntity.LABYRINTH_SIZE)) cells.put(p, state);
        return HandPlacement.stateIfFits(ctx, cells);
    }

    /** By hand it is the labyrinth's 3 x 3 door, up from the clicked cell (user 2026-12-22); structures give their own size. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        if (!stack.has(DataComponents.BLOCK_ENTITY_DATA) && level.getBlockEntity(pos) instanceof PlortDoorBlockEntity be) {
            be.setSize(PlortDoorBlockEntity.LABYRINTH_SIZE, PlortDoorBlockEntity.LABYRINTH_SIZE);
            if (level instanceof ServerLevel sl) be.syncParts(sl, state);
        }
    }

    /** A quarter turn (a structure placed turned) swaps the axis the slab spans, so it still closes its doorway. */
    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return switch (rotation) {
            case CLOCKWISE_90, COUNTERCLOCKWISE_90 -> state.setValue(AXIS,
                    state.getValue(AXIS) == Direction.Axis.X ? Direction.Axis.Z : Direction.Axis.X);
            default -> state;
        };
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;   // PlortDoorRenderer draws the slab
    }

    /** Whether the way is free. */
    public static boolean free(BlockState state) {
        return state.getValue(OPEN) && !state.getValue(MOVING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return free(state) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return free(state) ? Shapes.empty() : Shapes.block();
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlortDoorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != McSlimeBlockEntities.PLORT_DOOR.get()) return null;
        if (level.isClientSide()) return (l, p, s, be) -> ((PlortDoorBlockEntity) be).clientTick();
        return (l, p, s, be) -> PlortDoorBlockEntity.serverTick(l, p, s, (PlortDoorBlockEntity) be);
    }
}
