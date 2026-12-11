package com.pryuan.mcslime.block;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.mechanic.ShadowProjectileHandler;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Shadow pot (GREY_LABYRINTH_SPEC 4.7 / 5.3): a grey-violet clay urn in the labyrinth's dark corners. Breaking it
 * (by hand or with a shot) lets out 5-8 Shadow slimes, which giggle and scatter like any disturbed Shadow.
 */
public class ShadowPotBlock extends Block {
    public static final int MIN_SHADOWS = 5, MAX_SHADOWS = 8;
    /** Foot, belly, shoulder, neck, lip (models/block/shadow_pot.json). */
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(3, 0, 3, 13, 1, 13), Block.box(1, 1, 1, 15, 13, 15), Block.box(2, 13, 2, 14, 15, 14),
            Block.box(5, 15, 5, 11, 16, 11), Block.box(4, 16, 4, 12, 18, 12));

    public ShadowPotBlock(BlockBehaviour.Properties properties) {
        super(properties.mapColor(MapColor.COLOR_PURPLE).strength(0.0F).sound(SoundType.DECORATED_POT).noOcclusion());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (level instanceof ServerLevel sl) release(sl, pos, player);
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Like a decorated pot, a projectile shatters it. */
    @Override
    protected void onProjectileHit(Level level, BlockState state, BlockHitResult hit, Projectile projectile) {
        BlockPos pos = hit.getBlockPos();
        if (level instanceof ServerLevel sl && projectile.mayInteract(sl, pos)) {
            release(sl, pos, projectile);
            level.destroyBlock(pos, true, projectile);
        }
    }

    /** Lets out 5-8 Shadow slimes around {@code pos}; returns how many came out. */
    public static int release(ServerLevel level, BlockPos pos, Entity breaker) {
        RandomSource r = level.getRandom();
        int n = MIN_SHADOWS + r.nextInt(MAX_SHADOWS - MIN_SHADOWS + 1), made = 0;
        level.playSound(null, pos, SoundEvents.DECORATED_POT_SHATTER, SoundSource.BLOCKS, 1.0F, 0.8F);
        level.sendParticles(ParticleTypes.SQUID_INK, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 24, 0.4, 0.4, 0.4, 0.05);
        for (int i = 0; i < n; i++) {
            BaseSlimeEntity s = McSlimeEntities.getSlimeType(SlimeSpecies.SHADOW).create(level, EntitySpawnReason.TRIGGERED);
            if (s == null) continue;
            double a = r.nextDouble() * Math.PI * 2.0D;
            s.snapTo(pos.getX() + 0.5 + Math.cos(a) * 0.3, pos.getY() + 0.1, pos.getZ() + 0.5 + Math.sin(a) * 0.3, r.nextFloat() * 360F, 0F);
            level.addFreshEntity(s);
            // they burst out laughing and scatter, so the player has a few seconds to shoot plorts loose
            ShadowProjectileHandler.disturb(level, s, breaker);
            s.setDeltaMovement(Math.cos(a) * 0.35D, 0.45D + r.nextDouble() * 0.15D, Math.sin(a) * 0.35D);
            made++;
        }
        return made;
    }
}
