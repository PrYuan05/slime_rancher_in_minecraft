package com.pryuan.mcslime.block;

import com.pryuan.mcslime.mechanic.disruption.PrismaStabilizing;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;

/**
 * SR2's temporary Stabilizing Gate, the unstable portal: it appears during a Prisma Disruption
 * ({@code UnstablePortals}), turns Unstable Plorts thrown or carried through it into Prisma Plorts, sometimes two for
 * one, and is gone soon after its first use or when its time is up. Two of these stacked make one portal, a ball of golden
 * light that UnstablePortalRenderer draws.
 */
public class UnstablePortalBlock extends Block implements EntityBlock {
    /** Ticks between two steps of {@link #AGE}. */
    public static final int STEP = 40;
    public static final int LAST = 30;
    /** Once used it stays for one or two more steps, so a burst of shot plorts all gets through. */
    public static final int USED_AGE = LAST - 1;
    /** How long an unused portal stays: a minute. Saved with the world, so none is left behind. */
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, LAST);

    public UnstablePortalBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_MAGENTA)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .noCollision()
                .noOcclusion()
                .noLootTable()
                .lightLevel(s -> 10));
        registerDefaultState(stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new UnstablePortalBlockEntity(pos, state);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean movedByPiston) {
        if (!old.is(this)) level.scheduleTick(pos, this, STEP);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (age >= LAST) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.3, 0.4, 0.3, 0.04);
            if (!level.getBlockState(pos.below()).is(this)) {
                level.playSound(null, pos, McSlimeSounds.PRISMA_POP.get(), SoundSource.BLOCKS, 0.8F, 0.8F);
            }
            return;
        }
        setAge(level, pos, state, age + 1);
        level.scheduleTick(pos, this, STEP);
    }

    /** The age never shows, so clients aren't told. */
    private static void setAge(ServerLevel level, BlockPos pos, BlockState state, int age) {
        level.setBlock(pos, state.setValue(AGE, age), Block.UPDATE_INVISIBLE | Block.UPDATE_KNOWN_SHAPE);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier applier, boolean intersects) {
        super.entityInside(state, level, pos, entity, applier, intersects);
        if (!(level instanceof ServerLevel sl)) return;
        boolean used = entity instanceof ItemEntity drop ? PrismaStabilizing.stabilize(sl, drop, PrismaStabilizing.PORTAL_DOUBLE_CHANCE)
                : entity instanceof Player player && !player.isSpectator()
                        && PrismaStabilizing.stabilize(sl, player, PrismaStabilizing.PORTAL_DOUBLE_CHANCE);
        if (used) use(sl, pos);
    }

    /** Both halves of the portal go soon. */
    private void use(ServerLevel level, BlockPos pos) {
        for (BlockPos p : new BlockPos[]{pos, pos.above(), pos.below()}) {
            BlockState s = level.getBlockState(p);
            if (s.is(this) && s.getValue(AGE) < USED_AGE) setAge(level, p, s, USED_AGE);
        }
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        level.addParticle(random.nextBoolean() ? ParticleTypes.WAX_ON : ParticleTypes.END_ROD,
                pos.getX() + random.nextDouble(), pos.getY() + random.nextDouble(), pos.getZ() + random.nextDouble(), 0, 0.02, 0);
    }
}
