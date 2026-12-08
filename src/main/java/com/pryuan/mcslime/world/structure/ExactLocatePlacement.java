package com.pryuan.mcslime.world.structure;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;

/**
 * Implemented by custom singleton {@code StructurePlacement}s (such as {@code UniqueRegionPlacement})
 * so {@code ChunkGenerator#findNearestMapStructure} and {@code /locate structure} can resolve
 * fixed-chunk unique story buildings cleanly.
 */
public interface ExactLocatePlacement {
    ChunkPos anchorChunk();

    default BlockPos locateBlockPos() {
        return new BlockPos(anchorChunk().getBlockX(8), 72, anchorChunk().getBlockZ(8));
    }
}
