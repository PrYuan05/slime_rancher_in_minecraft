package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The Grey Labyrinth's bounce bloom: a big pink-violet flower, 2 x 2 blocks, lying on the grass of the Impossible Sky's
 * and Dream Land's islands at the foot of the raised terraces (user #91 round 3: 「粉紫色的大花 彈人時會有往上甩花瓣的動畫
 * …大小可以2*2…做成立體的」). Walking onto it flings a player (or a slime) up to the terrace; sneaking walks over it.
 *
 * <p>{@link #QUARTER} is the block's place in the 2 x 2 (0 north-west, 1 north-east, 2 south-west, 3 south-east); the
 * whole 3D flower is the north-west block's model (elements reach to 32 px), the other three only carry the shape.
 * {@link #FLING} is the petal-fling animation as blockstate frames (no block entity, so worldgen can place it): a launch
 * sets frame 1 (petals snap up), then scheduled ticks run 2 (thrown open and out) and 3 (settling) back to 0 (rest),
 * while pink petals and sparks fly up. It is labyrinth worldgen only and cannot be broken.
 */
public class LabyrinthBounceBloomBlock extends Block {
    /** Upward speed it gives: about eight blocks of rise, enough for the six-block terraces. */
    public static final double LAUNCH_VELOCITY_Y = 1.2D;
    public static final IntegerProperty QUARTER = IntegerProperty.create("quarter", 0, 3);
    public static final IntegerProperty FLING = IntegerProperty.create("fling", 0, 3);
    public static final int FRAME_TICKS = 3;
    private static final VoxelShape SHAPE = Block.box(0.0, 0.0, 0.0, 16.0, 6.0, 16.0);
    private static final int PETAL_PINK = 0xF28AD8;

    public LabyrinthBounceBloomBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(QUARTER, 0).setValue(FLING, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(QUARTER, FLING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    /** Placed by hand (creative): the clicked block is the north-west quarter, the other three follow. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext ctx) {
        Level level = ctx.getLevel();
        BlockPos p = ctx.getClickedPos();
        for (int i = 1; i < 4; i++) {
            BlockPos q = p.offset(i % 2, 0, i / 2);
            if (!level.getBlockState(q).canBeReplaced(ctx) || !canSurvive(defaultBlockState(), level, q)) return null;
        }
        return defaultBlockState();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        for (int i = 1; i < 4; i++) level.setBlock(pos.offset(i % 2, 0, i / 2), state.setValue(QUARTER, i), Block.UPDATE_ALL);
    }

    /** A player who breaks one quarter breaks the whole bloom (the flower is drawn by one quarter, so half a one makes no sense). */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        BlockPos o = origin(state, pos);
        List<BlockPos> bloom = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            BlockPos q = o.offset(i % 2, 0, i / 2);
            BlockState s = level.getBlockState(q);
            if (s.is(this) && s.getValue(QUARTER) == i) bloom.add(q);
        }
        HandPlacement.breakRest(level, pos, bloom);
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** The north-west block of the bloom this quarter belongs to (it holds the model and the animation frame). */
    public static BlockPos origin(BlockState state, BlockPos pos) {
        int q = state.getValue(QUARTER);
        return pos.offset(-(q % 2), 0, -(q / 2));
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier applier, boolean intersects) {
        super.entityInside(state, level, pos, entity, applier, intersects);
        launch(level, pos, entity);
    }

    /**
     * Flings {@code entity} up if it is a living thing not already rising and not sneaking, and starts the petal fling;
     * returns whether it did. Public so the GameTest can drive it (GameTest entities are not ticked on their own).
     */
    public static boolean launch(Level level, BlockPos pos, Entity entity) {
        if (!(entity instanceof LivingEntity living) || living.isShiftKeyDown()) return false;
        Vec3 v = living.getDeltaMovement();
        if (v.y > LAUNCH_VELOCITY_Y * 0.5D) return false;
        living.setDeltaMovement(v.x, LAUNCH_VELOCITY_Y, v.z);
        living.fallDistance = 0.0F;
        if (level instanceof ServerLevel sl) {
            BlockState here = sl.getBlockState(pos);
            BlockPos o = here.getBlock() instanceof LabyrinthBounceBloomBlock ? origin(here, pos) : pos;
            fling(sl, o);
            double cx = o.getX() + 1.0, cz = o.getZ() + 1.0;
            sl.playSound(null, o, SoundEvents.SLIME_JUMP, SoundSource.BLOCKS, 1.0F, 1.15F);
            sl.playSound(null, o, SoundEvents.AZALEA_LEAVES_BREAK, SoundSource.BLOCKS, 0.8F, 1.4F);
            // petals thrown up and out from the rim, sparks straight up from the pad
            for (int i = 0; i < 18; i++) {
                double a = i * Math.PI * 2 / 18, r = 0.9;
                sl.sendParticles(new DustParticleOptions(PETAL_PINK, 1.6F), cx + Math.cos(a) * r, o.getY() + 0.5, cz + Math.sin(a) * r,
                        0, Math.cos(a) * 0.6, 1.0, Math.sin(a) * 0.6, 0.35);
            }
            sl.sendParticles(ParticleTypes.CHERRY_LEAVES, cx, o.getY() + 0.8, cz, 14, 0.8, 0.4, 0.8, 0.12);
            sl.sendParticles(ParticleTypes.END_ROD, cx, o.getY() + 0.5, cz, 8, 0.3, 0.1, 0.3, 0.08);
        }
        return true;
    }

    /** Starts the petal fling on the bloom whose north-west block is {@code origin} (frame 1, then ticks). */
    public static void fling(ServerLevel level, BlockPos origin) {
        BlockState st = level.getBlockState(origin);
        if (!(st.getBlock() instanceof LabyrinthBounceBloomBlock)) return;
        level.setBlock(origin, st.setValue(FLING, 1), Block.UPDATE_CLIENTS);
        level.scheduleTick(origin, st.getBlock(), FRAME_TICKS);
    }

    /** The fling's next frame: 1 -> 2 -> 3 -> 0 (rest). */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int f = state.getValue(FLING);
        if (f == 0) return;
        int next = (f + 1) % 4;
        level.setBlock(pos, state.setValue(FLING, next), Block.UPDATE_CLIENTS);
        if (next != 0) level.scheduleTick(pos, this, next == 3 ? FRAME_TICKS * 2 : FRAME_TICKS);
    }

    /** A pink mote now and then drifting up off the pad. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(QUARTER) == 0 && random.nextInt(8) == 0)
            level.addParticle(new DustParticleOptions(PETAL_PINK, 0.8F), pos.getX() + 0.6 + random.nextDouble() * 0.8,
                    pos.getY() + 0.45, pos.getZ() + 0.6 + random.nextDouble() * 0.8, 0, 0.02, 0);
    }
}
