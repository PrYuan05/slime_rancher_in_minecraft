package com.pryuan.mcslime.world;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Daytime Sun Sap secretion on solid Powderfall Bluffs redwood/palm trunks.
 * Explicitly excludes Aurora Pine logs so Sun Sap stays true to SR2 ecology.
 */
public final class SunSapHandler {
    private static final int CHECK_INTERVAL_TICKS = 200;

    private SunSapHandler() {}

    public static boolean isEligibleSunSapTrunk(BlockState state) {
        if (state.is(McSlimeBlocks.AURORA_PINE_LOG.get())) return false;
        return state.is(McSlimeBlocks.REDWOOD_LOG.get())
                || state.is(Blocks.SPRUCE_LOG)
                || state.is(Blocks.JUNGLE_LOG);
    }

    public static boolean isDaytime(long dayTime) {
        long t = Math.floorMod(dayTime, 24000L);
        return t < 12000L;
    }

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % CHECK_INTERVAL_TICKS != 0L) return;
        if (!isDaytime(level.getOverworldClockTime())) return;

        RandomSource rng = level.getRandom();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            BlockPos center = player.blockPosition();
            if (!level.getBiome(center).is(RainbowIslandBiomes.POWDERFALL_BLUFFS)) continue;

            for (int tries = 0; tries < 8; tries++) {
                int dx = rng.nextInt(25) - 12;
                int dy = rng.nextInt(9) - 3;
                int dz = rng.nextInt(25) - 12;
                BlockPos p = center.offset(dx, dy, dz);
                if (!level.hasChunkAt(p)) continue;
                BlockState st = level.getBlockState(p);
                if (!isEligibleSunSapTrunk(st)) continue;
                if (rng.nextFloat() > 0.08F) continue;

                // Find an adjacent air spot beside the trunk base
                BlockPos dropPos = null;
                for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    BlockPos side = p.relative(dir);
                    if (level.getBlockState(side).isAir()) {
                        dropPos = side;
                        break;
                    }
                }
                if (dropPos == null) continue;

                ItemEntity sap = new ItemEntity(level,
                        dropPos.getX() + 0.5, dropPos.getY() + 0.35, dropPos.getZ() + 0.5,
                        new ItemStack(McSlimeItems.SUN_SAP.get(), 1));
                sap.setDeltaMovement(0.0, 0.08, 0.0);
                level.addFreshEntity(sap);
                level.sendParticles(ParticleTypes.GLOW,
                        dropPos.getX() + 0.5, dropPos.getY() + 0.5, dropPos.getZ() + 0.5,
                        10, 0.25, 0.25, 0.25, 0.02);
                level.playSound(null, dropPos, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.7F, 1.4F);
                break;
            }
        }
    }
}
