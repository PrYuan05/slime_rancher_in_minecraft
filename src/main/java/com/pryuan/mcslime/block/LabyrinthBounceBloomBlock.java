package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InsideBlockEffectApplier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Grey Labyrinth's bounce bloom: a broad springy flower head lying on the grass of the Impossible Sky's and Dream
 * Land's islands, at the foot of the raised terraces. Walking onto it flings a player (or a slime) up to the terrace;
 * sneaking walks over it. It is labyrinth worldgen only and cannot be broken.
 */
public class LabyrinthBounceBloomBlock extends Block {
    /** Upward speed it gives: about eight blocks of rise, enough for the six-block terraces. */
    public static final double LAUNCH_VELOCITY_Y = 1.2D;
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 4.0, 15.0);

    public LabyrinthBounceBloomBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity, InsideBlockEffectApplier applier, boolean intersects) {
        super.entityInside(state, level, pos, entity, applier, intersects);
        launch(level, pos, entity);
    }

    /**
     * Flings {@code entity} up if it is a living thing not already rising and not sneaking; returns whether it did.
     * Public so the GameTest can drive it (GameTest entities are not ticked on their own).
     */
    public static boolean launch(Level level, BlockPos pos, Entity entity) {
        if (!(entity instanceof LivingEntity living) || living.isShiftKeyDown()) return false;
        Vec3 v = living.getDeltaMovement();
        if (v.y > LAUNCH_VELOCITY_Y * 0.5D) return false;
        living.setDeltaMovement(v.x, LAUNCH_VELOCITY_Y, v.z);
        living.fallDistance = 0.0F;
        if (level instanceof ServerLevel sl) {
            sl.playSound(null, pos, SoundEvents.SLIME_JUMP, SoundSource.BLOCKS, 0.9F, 1.3F);
            sl.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5, 8, 0.3, 0.1, 0.3, 0.05);
        }
        return true;
    }
}
