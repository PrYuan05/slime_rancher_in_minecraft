package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/**
 * Unmineable fractured labyrinth stone humming with unstable void fissures.
 * Deals minor void damage (2.0F) when stepped on and is excluded from safe cloud-sea anchors.
 */
public class LabyrinthVoidCrackBlock extends Block {
    public LabyrinthVoidCrackBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_PURPLE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.DEEPSLATE_BRICKS)
                .lightLevel(s -> 9));
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (level instanceof ServerLevel sl && entity instanceof LivingEntity living && living.tickCount % 20 == 0) {
            living.hurtServer(sl, sl.damageSources().magic(), 2.0F);
            sl.sendParticles(ParticleTypes.PORTAL,
                    pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5,
                    6, 0.25, 0.15, 0.25, 0.04);
        }
    }
}
