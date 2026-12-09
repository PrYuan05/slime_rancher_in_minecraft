package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.Vec3;

/**
 * Unmineable hydrothermal geyser vent that launches players and slimes upward
 * to reach cliff terraces (Ember Valley, Powderfall Bluffs, Waterworks).
 */
public class GeyserBlock extends Block {
    public static final BooleanProperty ERUPTING = BooleanProperty.create("erupting");
    public static final double LAUNCH_VELOCITY_Y = 1.25D;

    public GeyserBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.TERRACOTTA_LIGHT_BLUE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.STONE)
                .lightLevel(s -> s.getValue(ERUPTING) ? 8 : 2));
        registerDefaultState(stateDefinition.any().setValue(ERUPTING, true));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ERUPTING);
    }

    private static final java.util.Map<Long, Long> LAST_BOOST_SOUND = new java.util.HashMap<>();

    /** The SR2 launch clip runs 1-2 s: one per geyser per second, however often something lands on it. */
    static boolean boostSoundReady(ServerLevel sl, BlockPos pos) {
        long now = sl.getGameTime();
        Long last = LAST_BOOST_SOUND.get(pos.asLong());
        if (last != null && now - last < 20L && now >= last) return false;
        LAST_BOOST_SOUND.put(pos.asLong(), now);
        return true;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (!state.getValue(ERUPTING)) return;
        if (entity instanceof LivingEntity living) {
            Vec3 cur = living.getDeltaMovement();
            if (cur.y < LAUNCH_VELOCITY_Y * 0.85D) {
                living.setDeltaMovement(cur.x, LAUNCH_VELOCITY_Y, cur.z);
                living.fallDistance = 0.0F;
                if (level instanceof ServerLevel sl) {
                    if (boostSoundReady(sl, pos)) sl.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.GEYSER_BOOST.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
                    sl.sendParticles(ParticleTypes.SPLASH,
                            pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                            14, 0.25, 0.45, 0.25, 0.15);
                    sl.sendParticles(ParticleTypes.CLOUD,
                            pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
                            6, 0.2, 0.35, 0.2, 0.08);
                }
            }
        }
    }
}
