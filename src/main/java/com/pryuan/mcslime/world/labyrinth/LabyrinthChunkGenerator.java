package com.pryuan.mcslime.world.labyrinth;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.world.RainbowIslandBiomes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.SamplerContext;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * Custom {@link ChunkGenerator} for the standalone {@code mcslime:grey_labyrinth} dimension.
 * Generates bottomless cloud-sea void below (no bedrock floor) and 16x16x16-aligned monolithic
 * subzone halls, connecting sky-bridges, and sunken Prisma Core sanctum chambers.
 */
public final class LabyrinthChunkGenerator extends ChunkGenerator {
    public static final MapCodec<LabyrinthChunkGenerator> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            BiomeSource.CODEC.fieldOf("biome_source").forGetter(ChunkGenerator::getBiomeSource)
    ).apply(inst, LabyrinthChunkGenerator::new));

    private static final int MIN_Y = 0;
    private static final int GEN_DEPTH = 256;
    private static final int CLOUD_SEA_Y = 28;

    public LabyrinthChunkGenerator(BiomeSource biomeSource) {
        super(biomeSource);
    }

    @Override
    protected MapCodec<? extends ChunkGenerator> codec() {
        return CODEC;
    }

    @Override
    public int getGenDepth() { return GEN_DEPTH; }

    @Override
    public int getSeaLevel() { return CLOUD_SEA_Y; }

    @Override
    public int getMinY() { return MIN_Y; }

    /** Deterministic deck floor Y for any chunk inside the 6 subzones, or -1 for open cloud void. */
    public static int deckYForChunk(int cx, int cz) {
        if (Math.abs(cx) > 32 || Math.abs(cz) > 32) return -1;
        // Core sanctum (cx in -2..2, cz in -2..2)
        if (Math.abs(cx) <= 2 && Math.abs(cz) <= 2) return 59;
        // Primary cardinal bridges along cx==0 or cz==0
        if (cx == 0 && cz >= -30 && cz <= 30) {
            if (cz >= 13) return 79; // Waterworks corridor
            if (cz <= -13) return 83; // Terrarium corridor
            return 104; // Impossible Sky central span
        }
        if (cz == 0 && cx >= -30 && cx <= 30) {
            if (cx <= -13) return 71; // Lava Depths corridor
            if (cx >= 13) return 87;  // Dream Land corridor
            return 104; // Impossible Sky central span
        }
        // Periodic 16x16x16 aligned monolithic subzone chambers every 3 chunks
        if (Math.floorMod(cx, 3) == 0 && Math.floorMod(cz, 3) == 0) {
            ResourceKey<Biome> zone = LabyrinthBiomeSource.subzoneAtChunk(cx, cz, 80);
            if (zone.equals(RainbowIslandBiomes.LABYRINTH_WATERWORKS)) return 79;
            if (zone.equals(RainbowIslandBiomes.LABYRINTH_LAVA_DEPTHS)) return 71;
            if (zone.equals(RainbowIslandBiomes.LABYRINTH_DREAM_LAND)) return 87;
            if (zone.equals(RainbowIslandBiomes.LABYRINTH_TERRARIUM)) return 83;
            return 104;
        }
        return -1;
    }

    @Override
    public CompletableFuture<ChunkAccess> buildTerrain(
            ChunkAccess chunk, Blender blender, RandomState randomState,
            StructureManager structureManager, BiomeManager biomeManager,
            WorldGenRegion region, Set<Holder<Biome>> biomes
    ) {
        ChunkPos cp = chunk.getPos();
        int deckY = deckYForChunk(cp.x(), cp.z());
        if (deckY < 0) {
            return CompletableFuture.completedFuture(chunk);
        }

        BlockState darkBrick = McSlimeBlocks.LABYRINTH_DARK_BRICK.get().defaultBlockState();
        BlockState stoneBrick = McSlimeBlocks.LABYRINTH_STONE_BRICK.get().defaultBlockState();
        BlockState paleBrick = McSlimeBlocks.LABYRINTH_PALE_BRICK.get().defaultBlockState();
        BlockState gildedBrick = McSlimeBlocks.GILDED_LABYRINTH_BRICK.get().defaultBlockState();
        BlockState voidCrack = McSlimeBlocks.LABYRINTH_VOID_CRACK.get().defaultBlockState();

        ResourceKey<Biome> zone = LabyrinthBiomeSource.subzoneAtChunk(cp.x(), cp.z(), deckY);
        BlockPos.MutableBlockPos mpos = new BlockPos.MutableBlockPos();

        boolean isCore = Math.abs(cp.x()) <= 2 && Math.abs(cp.z()) <= 2;
        int minLocal = (cp.x() == 0 || cp.z() == 0) && !isCore ? 4 : 1;
        int maxLocal = (cp.x() == 0 || cp.z() == 0) && !isCore ? 11 : 14;

        for (int lx = minLocal; lx <= maxLocal; lx++) {
            for (int lz = minLocal; lz <= maxLocal; lz++) {
                boolean rim = (lx == minLocal || lx == maxLocal || lz == minLocal || lz == maxLocal);
                // Thick underside foundation (dark -> stone -> pale/gilded top)
                chunk.setBlockState(mpos.set(lx, deckY - 3, lz), darkBrick);
                chunk.setBlockState(mpos.set(lx, deckY - 2, lz), darkBrick);
                chunk.setBlockState(mpos.set(lx, deckY - 1, lz), stoneBrick);

                BlockState top = rim ? gildedBrick : ((lx + lz) % 5 == 0 ? paleBrick : stoneBrick);
                if (zone.equals(RainbowIslandBiomes.LABYRINTH_WATERWORKS) && !rim && lx >= 6 && lx <= 9 && lz >= 6 && lz <= 9) {
                    chunk.setBlockState(mpos.set(lx, deckY, lz), Blocks.WATER.defaultBlockState());
                    if ((lx == 7 || lx == 8) && (lz == 7 || lz == 8)) {
                        chunk.setBlockState(mpos.set(lx, deckY, lz), McSlimeBlocks.GIANT_LILYPAD.get().defaultBlockState());
                    }
                } else if (zone.equals(RainbowIslandBiomes.LABYRINTH_LAVA_DEPTHS) && !rim && (lx == 5 || lx == 10) && lz >= 4 && lz <= 11) {
                    chunk.setBlockState(mpos.set(lx, deckY, lz), Blocks.LAVA.defaultBlockState());
                } else if (zone.equals(RainbowIslandBiomes.LABYRINTH_DREAM_LAND) && !rim && (lx + lz) % 4 == 0) {
                    chunk.setBlockState(mpos.set(lx, deckY, lz), Blocks.AMETHYST_BLOCK.defaultBlockState());
                } else if (zone.equals(RainbowIslandBiomes.LABYRINTH_TERRARIUM) && !rim) {
                    chunk.setBlockState(mpos.set(lx, deckY, lz), McSlimeBlocks.RAINBOW_GRASS_BLOCK.get().defaultBlockState());
                } else {
                    chunk.setBlockState(mpos.set(lx, deckY, lz), top);
                }

                // Corner pillars & gilded arches
                if ((lx == minLocal || lx == maxLocal) && (lz == minLocal || lz == maxLocal)) {
                    for (int h = 1; h <= 7; h++) {
                        chunk.setBlockState(mpos.set(lx, deckY + h, lz), (h == 4 || h == 7) ? gildedBrick : stoneBrick);
                    }
                }
                // Occasional void cracks along deep edges
                if (rim && (lx + lz) % 7 == 0 && !isCore) {
                    chunk.setBlockState(mpos.set(lx, deckY - 1, lz), voidCrack);
                }
            }
        }
        return CompletableFuture.completedFuture(chunk);
    }

    @Override
    public void spawnOriginalMobs(WorldGenRegion region) {
        // Spawning handled via biome spawn tables & dedicated labyrinth managers
    }

    @Override
    public int getBaseHeight(int x, int z, Heightmap.Types type, LevelHeightAccessor level, RandomState random) {
        int deckY = deckYForChunk(x >> 4, z >> 4);
        return deckY >= 0 ? deckY + 1 : CLOUD_SEA_Y;
    }

    @Override
    public NoiseColumn getBaseColumn(int x, int z, LevelHeightAccessor level, RandomState random) {
        BlockState[] col = new BlockState[GEN_DEPTH];
        java.util.Arrays.fill(col, Blocks.AIR.defaultBlockState());
        int deckY = deckYForChunk(x >> 4, z >> 4);
        if (deckY >= 3 && deckY < GEN_DEPTH) {
            BlockState stone = McSlimeBlocks.LABYRINTH_STONE_BRICK.get().defaultBlockState();
            col[deckY - 2] = stone;
            col[deckY - 1] = stone;
            col[deckY] = stone;
        }
        return new NoiseColumn(MIN_Y, col);
    }

    @Override
    public void addDebugScreenInfo(List<String> info, RandomState random, BlockPos pos, SamplerContext context) {
        ResourceKey<Biome> z = LabyrinthBiomeSource.subzoneAtChunk(pos.getX() >> 4, pos.getZ() >> 4, pos.getY());
        info.add("Grey Labyrinth Subzone: " + z.identifier().getPath());
    }
}
