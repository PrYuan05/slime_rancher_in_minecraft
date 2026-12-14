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

    /**
     * A pouring statue (the Lava arrival cave's) drips lava at its mouth, so the lava in the cell before its face reads
     * as coming out of it. The mouth is where PlortStatueRenderer draws it: its face SIZE / 2 out, its mouth
     * (8 + MOUTH_Y) / 16 of SIZE up, both times the statue's scale.
     */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, net.minecraft.util.RandomSource random) {
        if (!(level.getBlockEntity(pos) instanceof PlortStatueBlockEntity be) || !be.pours()) return;
        Direction f = state.getValue(FACING);
        double out = 0.5 * 1.15 * be.getScale() + be.getShift() - 0.05, up = (8 - 0.9) / 16.0 * 1.15 * be.getScale();
        for (int k = 0; k < 2; k++) {
            double side = (random.nextDouble() - 0.5) * 0.5;
            double x = pos.getX() + 0.5 + f.getStepX() * out + f.getStepZ() * side;
            double z = pos.getZ() + 0.5 + f.getStepZ() * out + f.getStepX() * side;
            double y = pos.getY() + up + (random.nextDouble() - 0.5) * 0.3;
            level.addParticle(net.minecraft.core.particles.ParticleTypes.DRIPPING_LAVA, x, y, z, 0, 0, 0);
        }
        if (random.nextInt(4) == 0)
            level.addParticle(net.minecraft.core.particles.ParticleTypes.LAVA, pos.getX() + 0.5 + f.getStepX() * out,
                    pos.getY() + up, pos.getZ() + 0.5 + f.getStepZ() * out, 0, 0, 0);
    }
}
