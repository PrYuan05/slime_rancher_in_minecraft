package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * SR2's Nullifier, a gadget the player puts down: the {@link UnstableWallBlock unstable walls} beside it are open for as
 * long as it stands there, and close when it is taken away (Slime Rancher wiki, "Nullifier"). The user, 2026-12-23:
 * 「Nullifier 要能夠放置出來啊」. {@link #LIT} while it holds a wall open. Two blocks high like the other Prisma devices, so the
 * block above has to be free. Pistons do not move it.
 */
public class NullifierBlock extends Block implements TallPrismaDevice, EntityBlock {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    /** The tray on its castors and the neck; the ring goes 1.7 px beyond the block and stops nobody. */
    private static final VoxelShape SHAPE = Shapes.or(Block.box(0.5, 0, 0.5, 15.5, 6, 15.5), Block.box(4.5, 6, 4.5, 11.5, 16, 11.5));
    /** The ball and the prongs. */
    private static final VoxelShape UPPER = Block.box(4.5, 0, 4.5, 11.5, 16, 11.5);

    public NullifierBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_CYAN)
                .strength(1.5F, 6.0F)
                .sound(SoundType.METAL)
                .noOcclusion()
                .pushReaction(PushReaction.IMMOVEABLE)
                .randomTicks()
                .lightLevel(s -> s.getValue(LIT) ? 11 : 5));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    /** Its renderer turns the ring while it works; it keeps nothing. */
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new NullifierBlockEntity(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    /** Its front to the player; nowhere without room for its upper half. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return TallPrismaDevice.hasRoomAbove(ctx) ? defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite()) : null;
    }

    /**
     * One from an older world: from when it was one block high it gets its upper half, once there is room for it; and from when its ring
     * was part of the block it gets the block entity that turns the ring, and the players near see it.
     */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        TallPrismaDevice.ensureUpper(level, pos);
        if (level.getChunkAt(pos).getBlockEntity(pos, net.minecraft.world.level.chunk.LevelChunk.EntityCreationType.CHECK) == null) {
            level.getBlockEntity(pos);   // makes it
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public VoxelShape upperShape(BlockState lower) {
        return UPPER;
    }

    /** Where the Nullifier stands that {@code pos} is either half of, or null. */
    public static @Nullable BlockPos at(BlockGetter level, BlockPos pos) {
        BlockPos lower = level.getBlockState(pos).getBlock() instanceof PrismaUpperBlock ? pos.below() : pos;
        return level.getBlockState(lower).getBlock() instanceof NullifierBlock ? lower : null;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        super.onPlace(state, level, pos, oldState, movedByPiston);
        if (!(level instanceof ServerLevel sl) || oldState.is(this)) return;
        TallPrismaDevice.ensureUpper(level, pos);
        UnstableWallBlock.refreshAround(sl, pos);
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        super.affectNeighborsAfterRemoval(state, level, pos, movedByPiston);
        UnstableWallBlock.refreshAround(level, pos);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (by instanceof ServerPlayer sp && sp.connection != null && !sp.isFakePlayer() && UnstableWallBlock.anyOpenAround(level, pos))
            sp.sendOverlayMessage(Component.translatable("message.mcslime.nullifier_opened"));
    }
}
