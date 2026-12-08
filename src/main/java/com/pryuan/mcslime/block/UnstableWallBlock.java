package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Unmineable shimmering Prisma barrier wall inside the Grey Labyrinth.
 * Only removable via {@link com.pryuan.mcslime.item.NullifierItem}, which performs
 * a bounded 64-block BFS dissolution.
 */
public class UnstableWallBlock extends Block {
    public static final int MAX_BFS_BLOCKS = 64;

    public UnstableWallBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_MAGENTA)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.AMETHYST)
                .noOcclusion()
                .lightLevel(s -> 10));
    }

    /**
     * Performs a deterministic BFS up to {@link #MAX_BFS_BLOCKS} connected {@link UnstableWallBlock}s,
     * removes them cleanly, and emits shimmering dissolution particles.
     */
    public static int dissolveConnectedWall(ServerLevel level, BlockPos start) {
        if (!(level.getBlockState(start).getBlock() instanceof UnstableWallBlock)) return 0;

        Set<BlockPos> visited = new LinkedHashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        visited.add(start.immutable());
        queue.add(start.immutable());

        while (!queue.isEmpty() && visited.size() < MAX_BFS_BLOCKS) {
            BlockPos cur = queue.poll();
            for (Direction d : Direction.values()) {
                BlockPos next = cur.relative(d);
                if (visited.size() >= MAX_BFS_BLOCKS) break;
                if (!visited.contains(next) && level.getBlockState(next).getBlock() instanceof UnstableWallBlock) {
                    visited.add(next.immutable());
                    queue.add(next.immutable());
                }
            }
        }

        for (BlockPos p : visited) {
            level.removeBlock(p, false);
            level.sendParticles(ParticleTypes.WITCH,
                    p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5,
                    6, 0.3, 0.3, 0.3, 0.04);
        }
        level.playSound(null, start, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 1.0F, 0.85F);
        return visited.size();
    }
}
