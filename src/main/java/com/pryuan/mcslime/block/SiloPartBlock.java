package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * Every cell of a full-size silo besides its middle column (see {@link SiloCells}). It holds nothing itself, only how far away its core is: clicks,
 * hoppers and the Vacpack are passed on to that, and with any one cell the whole silo goes. It gives one silo when it is broken; the others go without a drop.
 */
public class SiloPartBlock extends Block implements SneakClickBlock {
    private static final int REACH = SiloCells.REACH;
    /** Cells from the core, east and south counted from 0 at the far left. */
    public static final IntegerProperty X = IntegerProperty.create("x", 0, 2 * REACH), Y = IntegerProperty.create("y", 0, SiloCells.ROWS - 1), Z = IntegerProperty.create("z", 0, 2 * REACH);

    public SiloPartBlock(BlockBehaviour.Properties props) {
        super(SiloBlock.built(props).dynamicShape().randomTicks());
        registerDefaultState(defaultBlockState().setValue(X, REACH).setValue(Y, 0).setValue(Z, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        b.add(X, Y, Z);
    }

    BlockState at(BlockPos cell) {
        return defaultBlockState().setValue(X, cell.getX() + REACH).setValue(Y, cell.getY()).setValue(Z, cell.getZ() + REACH);
    }

    static BlockPos cell(BlockState state) {
        return new BlockPos(state.getValue(X) - REACH, state.getValue(Y), state.getValue(Z) - REACH);
    }

    /** A new silo is put down by its front port: that cell is the one that was clicked. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        BlockPos cell = cell(state);
        if (!level.isClientSide() && SiloCells.side(cell) instanceof Direction facing) SiloBlock.placeBig(level, pos.subtract(cell), facing, 1);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        BlockPos cell = cell(state);
        BlockState core = level.getBlockState(pos.subtract(cell));
        return SiloCells.shape(core.getBlock() instanceof SiloBlock ? core.getValue(SiloBlock.PORTS) : SiloBlockEntity.MAX_PORTS, cell);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    /** Daylight goes through it as through every machine of the ranch, so that the silo is not dark inside. */
    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        SiloBlock.removed(level, pos, state);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction dir, BlockPos neighborPos, BlockState neighbor, RandomSource random) {
        SiloBlock.checkSoon(level, ticks, pos, this);
        return state;
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        SiloBlock.clearLeftover(level, pos);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        SiloBlock.clearLeftover(level, pos);
    }

    @Override
    public boolean answersSneaking(ItemStack stack) {
        return McSlimeBlocks.SILO.get().answersSneaking(stack);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return SiloBlock.use(stack, level, player, hit);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return SiloBlock.useEmptyHand(level, player, hit);
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(McSlimeBlocks.SILO.get());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return at(cell(state).rotate(rotation));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        BlockPos c = cell(state);
        return switch (mirror) {
            case FRONT_BACK -> at(new BlockPos(-c.getX(), c.getY(), c.getZ()));
            case LEFT_RIGHT -> at(new BlockPos(c.getX(), c.getY(), -c.getZ()));
            default -> state;
        };
    }
}
