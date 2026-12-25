package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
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
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * Unmineable ancient slime plort statue that activates when fed its matching plort
 * (either by right-clicking or shooting the plort via Vacpack).
 */
public class PlortStatueBlock extends Block implements EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty ACTIVATED = BooleanProperty.create("activated");

    public PlortStatueBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.STONE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.STONE)
                .lightLevel(s -> s.getValue(ACTIVATED) ? 11 : 0));
        registerDefaultState(stateDefinition.any()
                .setValue(FACING, Direction.NORTH)
                .setValue(ACTIVATED, false));
    }

    /** The stone slime (drawn by PlortStatueRenderer). */
    private static final net.minecraft.world.phys.shapes.VoxelShape SHAPE = Block.box(0.5, 0, 0.5, 15.5, 15, 15.5);

    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState state, net.minecraft.world.level.BlockGetter level,
                                                                 BlockPos pos, net.minecraft.world.phys.shapes.CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ACTIVATED);
    }

    /** Turns with the structure it is placed in, so a statue built facing its door still faces it. */
    @Override
    protected BlockState rotate(BlockState state, net.minecraft.world.level.block.Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, net.minecraft.world.level.block.Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlortStatueBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return type == McSlimeBlockEntities.PLORT_STATUE.get()
                ? (l, p, s, be) -> PlortStatueBlockEntity.serverTick(l, p, s, (PlortStatueBlockEntity) be)
                : null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        if (!(sl.getBlockEntity(pos) instanceof PlortStatueBlockEntity be)) return InteractionResult.PASS;
        // building: a creative player crouching with empty hands steps the statue's size, and nothing else
        if (player.isCreative() && player.isSecondaryUseActive() && player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()) {
            boolean stepped = be.stepScale();
            if (stepped) sl.sendBlockUpdated(pos, state, state, 3);
            if (player instanceof ServerPlayer sp && sp.connection != null && !sp.isFakePlayer())
                sp.sendOverlayMessage(!stepped ? Component.translatable("message.mcslime.plort_statue_scale_fixed")
                        : Component.translatable("message.mcslime.plort_statue_scale", be.getScale() == 2.5F ? "2.5" : String.valueOf((int) be.getScale())));
            return InteractionResult.SUCCESS;
        }
        if (state.getValue(ACTIVATED)) return InteractionResult.SUCCESS;

        if (be.matchesPlort(stack)) {
            if (!player.isCreative()) stack.shrink(1);
            be.activate(sl);
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer sp && sp.connection != null && !sp.isFakePlayer()) {
            var plort = be.expectedPlortItem();
            sp.sendOverlayMessage(plort != null
                    ? Component.translatable("message.mcslime.plort_statue_feed", new net.minecraft.world.item.ItemStack(plort).getHoverName())
                    : Component.translatable("message.mcslime.plort_statue_hint", be.getRequiredSpecies()));
        }
        return InteractionResult.SUCCESS;
    }

    /** A creative builder's: the body of an SR2-sized statue goes with it. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel && PlortStatuePartBlock.around(level, pos)) PlortStatuePartBlock.clear(level, pos);
        return super.playerWillDestroy(level, pos, state, player);
    }

    /**
     * A pouring statue (the Lava arrival cave's) drips lava at its mouth, so the lava in the cell before its face reads
     * as coming out of it: {@link PlortStatueBlockEntity#mouth}, 0.41 out and 0.31 up times the statue's scale when it
     * stands upright.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof PlortStatueBlockEntity be) || !be.pours()) return;
        Direction f = state.getValue(FACING);
        net.minecraft.world.phys.Vec3 m = be.mouth();
        for (int k = 0; k < 2; k++) {
            double side = (random.nextDouble() - 0.5) * 0.5;
            double x = m.x + f.getStepZ() * side;
            double z = m.z + f.getStepX() * side;
            double y = m.y + (random.nextDouble() - 0.5) * 0.3;
            level.addParticle(net.minecraft.core.particles.ParticleTypes.DRIPPING_LAVA, x, y, z, 0, 0, 0);
        }
        if (random.nextInt(4) == 0)
            level.addParticle(net.minecraft.core.particles.ParticleTypes.LAVA, m.x, m.y, m.z, 0, 0, 0);
    }
}
