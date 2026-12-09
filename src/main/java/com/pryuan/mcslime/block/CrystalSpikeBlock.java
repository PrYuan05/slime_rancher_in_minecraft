package com.pryuan.mcslime.block;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * SR2 Crystal 史萊姆在地上長出的晶簇：藍青六角晶柱＋洋紅晶液（由 CrystalSpikeRenderer 繪製）。
 * 走進去會被刺（史萊姆不會）；用吸塵槍水槍噴到、或被流水沖到就會碎掉；放著約 2 分鐘後自己消失。不掉落物品。
 */
public class CrystalSpikeBlock extends Block implements EntityBlock {
    public static final int LIFETIME_TICKS = 2400;
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 13, 14);

    public CrystalSpikeBlock(Properties props) {
        super(props.strength(1.5F).sound(SoundType.AMETHYST_CLUSTER).noCollision().noOcclusion()
                .forceSolidOff().pushReaction(PushReaction.POPPED).lightLevel(s -> 5));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new CrystalSpikeBlockEntity(pos, state); }

    @Override
    protected VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) { return SHAPE; }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        return level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction dir, BlockPos nPos, BlockState nState, RandomSource random) {
        return dir == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, level, ticks, pos, dir, nPos, nState, random);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        if (!level.isClientSide()) level.scheduleTick(pos, this, LIFETIME_TICKS + level.getRandom().nextInt(600));
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource rnd) {
        shatter(level, pos);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity,
                                InsideBlockEffectApplier effectApplier, boolean isPrecise) {
        if (level instanceof ServerLevel sl && entity instanceof LivingEntity le && !(entity instanceof BaseSlimeEntity)) {
            if (le.hurtServer(sl, sl.damageSources().cactus(), 2.0F)) {
                sl.sendParticles(McSlimeParticles.CRYSTAL_GLINT.get(), le.getX(), le.getY() + 0.4, le.getZ(), 4, 0.2, 0.2, 0.2, 0);
            }
        }
    }

    /** 碎掉：晶光粒子＋SR2 晶體碎裂聲，直接移除（不掉落）。 */
    public static boolean shatter(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).is(McSlimeBlocks.CRYSTAL_SPIKE.get())) return false;
        level.removeBlock(pos, false);
        level.sendParticles(McSlimeParticles.CRYSTAL_GLINT.get(), pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5,
                10, 0.25, 0.2, 0.25, 0.02);
        level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.CRYSTAL_SPIKE_SHATTER.get(), SoundSource.BLOCKS, 0.9F, 0.95F + level.getRandom().nextFloat() * 0.15F);
        return true;
    }

    /** Crystal 史萊姆在 (x,z) 附近找一格「下面是實心地面、本身是空氣或草」的位置長晶簇；附近已有 4 叢就不長。 */
    public static boolean tryGrowNear(ServerLevel level, BaseSlimeEntity s) {
        RandomSource r = s.getRandom();
        BlockPos base = s.blockPosition();
        int nearby = 0;
        for (BlockPos p : BlockPos.betweenClosed(base.offset(-4, -2, -4), base.offset(4, 2, 4))) {
            if (level.getBlockState(p).is(McSlimeBlocks.CRYSTAL_SPIKE.get()) && ++nearby >= 4) return false;
        }
        for (int attempt = 0; attempt < 6; attempt++) {
            double a = r.nextDouble() * Math.PI * 2, d = 1.3 + r.nextDouble() * 1.4;
            BlockPos p = BlockPos.containing(s.getX() + Math.cos(a) * d, s.getY(), s.getZ() + Math.sin(a) * d);
            for (int dy = 1; dy >= -1; dy--) {
                BlockPos q = p.above(dy);
                BlockState here = level.getBlockState(q);
                if (!(here.isAir() || here.canBeReplaced()) || !here.getFluidState().isEmpty()) continue;
                BlockState spike = McSlimeBlocks.CRYSTAL_SPIKE.get().defaultBlockState();
                if (!spike.canSurvive(level, q)) continue;
                level.setBlock(q, spike, 3);
                level.sendParticles(McSlimeParticles.CRYSTAL_GLINT.get(), q.getX() + 0.5, q.getY() + 0.2, q.getZ() + 0.5, 6, 0.2, 0.15, 0.2, 0);
                level.playSound(null, q, com.pryuan.mcslime.registry.McSlimeSounds.SLIME_CRYSTAL_FORM.get(), SoundSource.BLOCKS, 0.7F, 1.1F);
                return true;
            }
        }
        return false;
    }
}
