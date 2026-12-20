package com.pryuan.mcslime.world;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;

/**
 * SR2's Flutter Gordo: when it bursts, the seal it sits on blows out and opens the shaft down to SR2's way to the
 * portal to the Grey Labyrinth. Called when any Gordo pops: every Rift Seal Stone under it is blown out with an
 * explosion's flash, dust and boom (a few dozen blocks, once).
 */
public final class RiftWallBurst {
    /**
     * How far from the Gordo the seal is looked for: the seal under it, never at or above its feet (the white crack in
     * the wall behind it is the same stone, kept as the wall's look only: user 2026-12-20).
     */
    private static final int REACH_XZ = 14, REACH_DOWN = 4, REACH_UP = -1;

    private RiftWallBurst() {}

    /** Blows out the seal stones near {@code gordo}; returns how many were removed. */
    public static int burst(ServerLevel level, Entity gordo) {
        BlockPos c = gordo.blockPosition();
        BlockState seal = McSlimeBlocks.SS_RIFT_SEAL.get().defaultBlockState();
        List<BlockPos> found = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-REACH_XZ, -REACH_DOWN, -REACH_XZ), c.offset(REACH_XZ, REACH_UP, REACH_XZ))) {
            if (level.getBlockState(p).is(seal.getBlock())) found.add(p.immutable());
        }
        if (found.isEmpty()) return 0;
        double sx = 0, sy = 0, sz = 0;
        for (BlockPos p : found) {
            sx += p.getX() + 0.5;
            sy += p.getY() + 0.5;
            sz += p.getZ() + 0.5;
        }
        sx /= found.size();
        sy /= found.size();
        sz /= found.size();
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, seal);
        BlockParticleOption stone = new BlockParticleOption(ParticleTypes.BLOCK, McSlimeBlocks.SS_RUIN_STONE.get().defaultBlockState());
        for (BlockPos p : found) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 3);
            level.sendParticles(dust, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.35, 0.35, 0.35, 0.15);
        }
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, sx, sy, sz, 1, 0, 0, 0, 0);
        level.sendParticles(ParticleTypes.EXPLOSION, sx, sy, sz, 14, 2.2, 2.8, 1.2, 0.1);
        level.sendParticles(stone, sx, sy, sz, 80, 2.5, 3.0, 1.5, 0.4);
        level.sendParticles(ParticleTypes.END_ROD, sx, sy, sz, 40, 2.0, 2.6, 1.2, 0.08);
        level.sendParticles(ParticleTypes.CLOUD, sx, sy - 2.5, sz, 30, 3.0, 0.6, 2.0, 0.05);
        level.playSound(null, sx, sy, sz, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 2.2F, 0.85F);
        level.playSound(null, sx, sy, sz, SoundEvents.DEEPSLATE_BRICKS_BREAK, SoundSource.BLOCKS, 1.6F, 0.7F);
        level.playSound(null, sx, sy, sz, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1.4F, 0.8F);
        return found.size();
    }
}
