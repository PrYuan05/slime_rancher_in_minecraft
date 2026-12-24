package com.pryuan.mcslime.world.structure;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacement;

/**
 * Exact singleton chunk placement for the 11 unique Rainbow Archipelago story structures.
 * Returns {@code true} ONLY for {@code (chunkX, chunkZ)}, guaranteeing exactly one instance
 * per world and exact {@code /locate structure} resolution via {@link ExactLocatePlacement}.
 */
public final class UniqueRegionPlacement implements StructurePlacement, ExactLocatePlacement {
    public static final MapCodec<UniqueRegionPlacement> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.INT.fieldOf("chunk_x").forGetter(UniqueRegionPlacement::chunkX),
            Codec.INT.fieldOf("chunk_z").forGetter(UniqueRegionPlacement::chunkZ),
            Codec.INT.optionalFieldOf("locate_y", 72).forGetter(UniqueRegionPlacement::locateY),
            Codec.INT.optionalFieldOf("locate_chunks_x", 0).forGetter(p -> p.locateChunksX)
    ).apply(instance, UniqueRegionPlacement::new));

    private final int chunkX;
    private final int chunkZ;
    private final int locateY;
    /** Where the place itself lies from the start chunk, in chunks along x: a long structure may start far before it. */
    private final int locateChunksX;

    public UniqueRegionPlacement(int chunkX, int chunkZ, int locateY) {
        this(chunkX, chunkZ, locateY, 0);
    }

    public UniqueRegionPlacement(int chunkX, int chunkZ, int locateY, int locateChunksX) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.locateY = locateY;
        this.locateChunksX = locateChunksX;
    }

    public int chunkX() { return chunkX; }
    public int chunkZ() { return chunkZ; }
    public int locateY() { return locateY; }

    @Override
    public boolean isStructureChunk(ChunkGeneratorStructureState state, int cx, int cz) {
        return cx == this.chunkX && cz == this.chunkZ;
    }

    @Override
    public ChunkPos anchorChunk() {
        return new ChunkPos(chunkX, chunkZ);
    }

    @Override
    public BlockPos locateBlockPos() {
        return new BlockPos((chunkX + locateChunksX << 4) + 8, locateY, (chunkZ << 4) + 8);
    }

    @Override
    public MapCodec<? extends StructurePlacement> codec() {
        return CODEC;
    }
}
