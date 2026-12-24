package com.pryuan.mcslime.world;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.block.ResourceNodeBlock;
import com.pryuan.mcslime.block.SunSapNodeBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * 白天在雪崖區（紅樹／雲杉／叢林原木）與灰色迷宮溫室的樹幹側面長出陽光樹液資源點（{@link com.pryuan.mcslime.block.SunSapNodeBlock}）。
 * SR2：陽光樹液一天最多長三次、只在白天長，長在紅色的樹和棕櫚樹上；極光松不長。
 * 原本是直接從樹幹掉出一個樹液物品；2026-12-10 改成長出可以採收的資源點（先是空的琥珀團，一會兒後長出樹液）。
 */
public final class SunSapHandler {
    private static final int CHECK_INTERVAL_TICKS = 200;
    /** 一棵樹附近最多一個：這個範圍內已經有樹液節點就不再長。 */
    private static final int SPACING = 6;

    private SunSapHandler() {}

    public static boolean isEligibleSunSapTrunk(BlockState state) {
        if (state.is(McSlimeBlocks.AURORA_PINE_LOG.get())) return false;
        return state.is(McSlimeBlocks.CRIMSON_SPRUCE_LOG.get())   // SR2: crimson trees and palms in Powderfall,
                || state.is(McSlimeBlocks.MAGMA_PALM_LOG.get())       // palms in the Terrarium
                || state.is(McSlimeBlocks.REDWOOD_LOG.get())
                || state.is(McSlimeBlocks.CRIMSON_SPRUCE_TREE.get())   // the outdoor trees' round trunks
                || state.is(McSlimeBlocks.MAGMA_PALM_TREE.get())
                || state.is(McSlimeBlocks.REDWOOD_TREE.get())
                || state.is(Blocks.SPRUCE_LOG)
                || state.is(Blocks.JUNGLE_LOG);
    }

    public static boolean isDaytime(long dayTime) {
        long t = Math.floorMod(dayTime, 24000L);
        return t < 12000L;
    }

    private static boolean sapBiome(ServerLevel level, BlockPos pos) {
        var b = level.getBiome(pos);
        return b.is(RainbowIslandBiomes.POWDERFALL_BLUFFS) || b.is(RainbowIslandBiomes.LABYRINTH_TERRARIUM);
    }

    private static boolean sapNearby(ServerLevel level, BlockPos p) {
        for (BlockPos q : BlockPos.betweenClosed(p.offset(-SPACING, -3, -SPACING), p.offset(SPACING, 3, SPACING))) {
            if (level.getBlockState(q).is(McSlimeBlocks.RESOURCE_NODE_SUN_SAP.get())) return true;
        }
        return false;
    }

    public static void tick(ServerLevel level) {
        if (level.getGameTime() % CHECK_INTERVAL_TICKS != 0L) return;
        if (!isDaytime(level.getOverworldClockTime())) return;

        RandomSource rng = level.getRandom();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            BlockPos center = player.blockPosition();
            if (!sapBiome(level, center)) continue;

            for (int tries = 0; tries < 8; tries++) {
                BlockPos p = center.offset(rng.nextInt(33) - 16, rng.nextInt(9) - 3, rng.nextInt(33) - 16);
                if (!level.hasChunkAt(p)) continue;
                if (!isEligibleSunSapTrunk(level.getBlockState(p))) continue;
                if (rng.nextFloat() > 0.08F) continue;
                // 樹幹旁邊、離地 1~3 格的空位（玩家站著伸手拿得到）
                Direction face = Direction.Plane.HORIZONTAL.getRandomDirection(rng);
                BlockPos side = p.relative(face);
                if (!level.getBlockState(side).isAir()) continue;
                if (!SunSapNodeBlock.canAttach(level, side, face)) continue;
                if (sapNearby(level, side)) continue;
                level.setBlock(side, McSlimeBlocks.RESOURCE_NODE_SUN_SAP.get().defaultBlockState()
                        .setValue(SunSapNodeBlock.FACING, face)
                        .setValue(ResourceNodeBlock.CHARGED, false)
                        .setValue(ResourceNodeBlock.RESOURCE, ResourceNodeBlock.NodeResource.SUN_SAP), 3);
                // 先是空的琥珀團，過一會兒（10~30 秒）長出樹液
                level.scheduleTick(side, McSlimeBlocks.RESOURCE_NODE_SUN_SAP.get(), 200 + rng.nextInt(400));
                level.sendParticles(ParticleTypes.WAX_ON, side.getX() + 0.5, side.getY() + 0.5, side.getZ() + 0.5,
                        8, 0.25, 0.25, 0.25, 0.02);
                level.playSound(null, side, SoundEvents.HONEY_BLOCK_SLIDE, SoundSource.BLOCKS, 0.7F, 1.4F);
                break;
            }
        }
    }
}
