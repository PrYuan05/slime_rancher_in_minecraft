package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;

/**
 * Route A Gordo geyser vent (Rainbow Fields grottos): a stronger hydrothermal jet than {@link GeyserBlock}.
 * An upward start speed of 2.1 blocks/tick carries a player about 22 blocks up (vanilla gravity 0.08, drag 0.98),
 * the level-design gate for early highlands that would otherwise need the jetpack. The original geyser block is
 * left untouched.
 */
public class GordoGeyserBlock extends Block {
    public static final double LAUNCH_VELOCITY_Y = 2.1D;

    public GordoGeyserBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_CYAN)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.STONE)
                .lightLevel(s -> 9)
                .randomTicks());
    }

    /** Apex height in blocks above the vent for a vertical launch at {@code v0} blocks/tick (vanilla living-entity physics). */
    public static double apex(double v0) {
        double y = 0, v = v0;
        while (v > 0) {
            y += v;
            v = (v - 0.08) * 0.98;
        }
        return y;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (!(entity instanceof LivingEntity living)) return;
        Vec3 cur = living.getDeltaMovement();
        if (cur.y >= LAUNCH_VELOCITY_Y * 0.85D) return;
        living.setDeltaMovement(cur.x, LAUNCH_VELOCITY_Y, cur.z);
        living.fallDistance = 0.0F;
        if (level instanceof ServerLevel sl) {
            if (GeyserBlock.boostSoundReady(sl, pos)) sl.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.GEYSER_BOOST.get(), SoundSource.BLOCKS, 1.0F, 0.9F);
            sl.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 24, 0.3, 0.8, 0.3, 0.2);
            sl.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 10, 0.25, 0.9, 0.25, 0.12);
        }
    }

    /** A soft steam plume now and then, so the vent reads from a distance. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        for (int i = 0; i < 2; i++) {
            level.addParticle(ParticleTypes.CLOUD, pos.getX() + 0.3 + random.nextDouble() * 0.4, pos.getY() + 1.05,
                    pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0.0, 0.18 + random.nextDouble() * 0.12, 0.0);
        }
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 0.0, 0.4, 0.0);
        }
    }
}
