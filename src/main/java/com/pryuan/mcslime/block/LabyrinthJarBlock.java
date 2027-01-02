package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The labyrinth's jars (SR2's nodeCrate, the same pot in all five zones): a blow, an arrow or a shot of the Vacpack breaks one, and out falls something that
 * grows where it stands (its loot table asks the biome). One of the map's ({@link #WILD}) leaves an empty cell that nobody sees or bumps into, and about a
 * day later it stands there again; one that somebody put down is gone.
 */
public class LabyrinthJarBlock extends Block {
    public static final BooleanProperty WILD = BooleanProperty.create("wild"), BROKEN = BooleanProperty.create("broken"),
            /** It swims: three pixels lower, in the water of the cell under it. */
            AFLOAT = BooleanProperty.create("afloat");
    /** A cell is ticked about once in 68 seconds: some 20 minutes. */
    private static final int TICKS_TO_RETURN = 18;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 2, 14, 2, 14), Block.box(1, 2, 1, 15, 8, 15), Block.box(2, 8, 2, 14, 10, 14), Block.box(4, 10, 4, 12, 13, 12)),
            LOW = SHAPE.move(0, -3 / 16.0, 0);

    public LabyrinthJarBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(WILD, false).setValue(BROKEN, false).setValue(AFLOAT, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WILD, BROKEN, AFLOAT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(BROKEN) ? Shapes.empty() : state.getValue(AFLOAT) ? LOW : SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return state.getValue(BROKEN) ? RenderShape.INVISIBLE : super.getRenderShape(state);
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        return state.getValue(BROKEN);
    }

    /** Breaks it, with all that is in it; true if there was one. */
    public static boolean smash(ServerLevel level, BlockPos pos, @Nullable Entity by) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(McSlimeBlocks.LABYRINTH_JAR.get()) || state.getValue(BROKEN)) return false;
        level.destroyBlock(pos, true, by);
        leave(level, pos, state);
        return true;
    }

    /** The first jar that something meets on its way from one box to the other breaks. */
    public static void struck(ServerLevel level, AABB from, AABB to, @Nullable Entity by) {
        AABB all = from.minmax(to);
        for (BlockPos p : BlockPos.betweenClosed(BlockPos.containing(all.getMinPosition()), BlockPos.containing(all.getMaxPosition())))
            if (smash(level, p.immutable(), by)) return;
    }

    private static void leave(LevelAccessor level, BlockPos pos, BlockState was) {
        if (was.getValue(WILD) && level.getBlockState(pos).isAir()) level.setBlock(pos, was.setValue(BROKEN, true), Block.UPDATE_CLIENTS);
    }

    /** By hand. */
    @Override
    public void destroy(LevelAccessor level, BlockPos pos, BlockState state) {
        super.destroy(level, pos, state);
        if (!state.getValue(BROKEN)) leave(level, pos, state);
    }

    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        if (level instanceof ServerLevel sl && projectile.mayInteract(sl, hit.getBlockPos())) smash(sl, hit.getBlockPos(), projectile);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(BROKEN);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(BROKEN) && random.nextInt(TICKS_TO_RETURN) == 0 && level.getEntitiesOfClass(LivingEntity.class, new AABB(pos)).isEmpty())
            level.setBlock(pos, state.setValue(BROKEN, false), Block.UPDATE_ALL);
    }
}
