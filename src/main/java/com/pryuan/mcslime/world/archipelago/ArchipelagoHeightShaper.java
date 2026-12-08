package com.pryuan.mcslime.world.archipelago;

import com.pryuan.mcslime.McSlimeConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.OptionalInt;
import java.util.function.Predicate;
import java.util.function.Supplier;

/**
 * Shared terrain sculpting logic for Overworld noise generation and height column queries within
 * the 2,400-block Rainbow Archipelago (and infinite slime sea mode when enabled).
 */
public final class ArchipelagoHeightShaper {
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();
    /** Surface block for carver-cut holes in the Conservatory plaza (matches the Rainbow Fields surface rule). */
    private static final Supplier<BlockState> PLAZA_TOP =
            () -> com.pryuan.mcslime.registry.McSlimeBlocks.RAINBOW_GRASS_BLOCK.get().defaultBlockState();
    private static volatile Supplier<BlockState> seaFluidSupplier = () -> Blocks.WATER.defaultBlockState();

    private ArchipelagoHeightShaper() {}

    public static void setSeaFluid(Supplier<BlockState> supplier) {
        seaFluidSupplier = supplier == null ? () -> Blocks.WATER.defaultBlockState() : supplier;
    }

    public static BlockState getSeaBlockState() {
        return seaFluidSupplier.get();
    }

    public static void sculptDoFill(ChunkAccess chunk, BlockState defaultSolid) {
        boolean infiniteSea = McSlimeConfig.isInfiniteSlimeSeaOutside();
        int chunkMinX = chunk.getPos().getMinBlockX();
        int chunkMinZ = chunk.getPos().getMinBlockZ();
        if (!infiniteSea && !chunkIntersectsCore(chunkMinX, chunkMinZ)) {
            return;
        }

        Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);
        BlockState seaState = getSeaBlockState();
        BlockPos.MutableBlockPos postProcessPos = new BlockPos.MutableBlockPos();
        int minSafeY = chunk.getMinY() + 5;
        int maxY = chunk.getMaxY();

        for (int localZ = 0; localZ < 16; localZ++) {
            int worldZ = chunkMinZ + localZ;
            for (int localX = 0; localX < 16; localX++) {
                int worldX = chunkMinX + localX;
                OptionalInt surfOpt = ArchipelagoTopology.targetSurfaceY(worldX, worldZ, infiniteSea);
                if (surfOpt.isEmpty()) {
                    continue;
                }
                int targetY = surfOpt.getAsInt();
                if (!infiniteSea && inCoreEdgeBlend(worldX, worldZ)) {
                    // Ease into vanilla terrain so the radius-2400 border is not a wall
                    int vanillaGround = oceanFloor.getFirstAvailable(localX, localZ) - 1;
                    targetY = (int) Math.round(targetY + (vanillaGround - targetY) * coreEdgeBlend(worldX, worldZ));
                }
                int topWaterOrLand = Math.max(targetY, ArchipelagoTopology.SEA_LEVEL);
                int prevSurfaceTop = Math.max(worldSurface.getFirstAvailable(localX, localZ), topWaterOrLand + 1);
                int scanTop = Math.min(maxY, Math.max(topWaterOrLand + 8, prevSurfaceTop));
                int scanBottom = Math.max(minSafeY, Math.min(targetY - 12, 36));

                for (int y = scanTop; y >= scanBottom; y--) {
                    BlockState desired;
                    if (y <= targetY) {
                        desired = defaultSolid;
                    } else if (y <= ArchipelagoTopology.SEA_LEVEL) {
                        desired = seaState;
                    } else {
                        desired = AIR;
                    }
                    LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
                    BlockState current = section.getBlockState(localX, SectionPos.sectionRelative(y), localZ);
                    if (current != desired) {
                        section.setBlockState(localX, SectionPos.sectionRelative(y), localZ, desired, false);
                    }
                    oceanFloor.update(localX, y, localZ, desired);
                    worldSurface.update(localX, y, localZ, desired);
                    if (!desired.getFluidState().isEmpty()) {
                        postProcessPos.set(worldX, y, worldZ);
                        chunk.markPosForPostProcessing(postProcessPos);
                    }
                }
            }
        }
    }

    public static void reinforcePostCarvers(ChunkAccess chunk, BlockState defaultSolid) {
        boolean infiniteSea = McSlimeConfig.isInfiniteSlimeSeaOutside();
        int chunkMinX = chunk.getPos().getMinBlockX();
        int chunkMinZ = chunk.getPos().getMinBlockZ();
        if (!infiniteSea && !chunkIntersectsCore(chunkMinX, chunkMinZ)) {
            return;
        }
        reinforceColumns(chunk, defaultSolid, infiniteSea, chunkMinX, chunkMinZ);
        // SR2 zone terrain inside the islands, written last: in 26.3 the surface step repaints every non-air
        // block (plants and leaves included), and the strait patch above would put stone into kit shallows
        ArchipelagoTerrain.sculptChunk(chunk);
    }

    private static void reinforceColumns(ChunkAccess chunk, BlockState defaultSolid, boolean infiniteSea, int chunkMinX, int chunkMinZ) {
        BlockState seaState = getSeaBlockState();
        Heightmap oceanFloor = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.OCEAN_FLOOR_WG);
        Heightmap worldSurface = chunk.getOrCreateHeightmapUnprimed(Heightmap.Types.WORLD_SURFACE_WG);

        for (int localZ = 0; localZ < 16; localZ++) {
            int worldZ = chunkMinZ + localZ;
            for (int localX = 0; localX < 16; localX++) {
                int worldX = chunkMinX + localX;
                boolean inConservatoryPlateau = (long) worldX * worldX + (long) worldZ * worldZ
                        <= (long) ArchipelagoTopology.CONSERVATORY_FLAT_RADIUS * ArchipelagoTopology.CONSERVATORY_FLAT_RADIUS;
                if (!infiniteSea && inCoreEdgeBlend(worldX, worldZ)) {
                    continue;
                }
                OptionalInt surfOpt = ArchipelagoTopology.targetSurfaceY(worldX, worldZ, infiniteSea);
                if (surfOpt.isEmpty()) {
                    continue;
                }
                int targetY = surfOpt.getAsInt();
                if (targetY < ArchipelagoTopology.SEA_LEVEL) {
                    // Prevent carvers from draining the Slime Sea strait
                    for (int y = Math.max(chunk.getMinY() + 5, targetY - 2); y <= targetY; y++) {
                        setSectionBlock(chunk, localX, y, localZ, defaultSolid, oceanFloor, worldSurface);
                    }
                    for (int y = targetY + 1; y <= ArchipelagoTopology.SEA_LEVEL; y++) {
                        setSectionBlock(chunk, localX, y, localZ, seaState, oceanFloor, worldSurface);
                    }
                } else if (inConservatoryPlateau) {
                    // Keep the Conservatory spawn plaza intact, but only patch holes that carvers cut: this runs after
                    // the surface rules, so overwriting every block with stone (as before) erased the plaza's grass.
                    for (int y = targetY - 3; y <= targetY; y++) {
                        LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
                        if (!section.getBlockState(localX, SectionPos.sectionRelative(y), localZ).isAir()) continue;
                        BlockState fill = y == targetY ? PLAZA_TOP.get() : (y >= targetY - 2 ? Blocks.DIRT.defaultBlockState() : defaultSolid);
                        setSectionBlock(chunk, localX, y, localZ, fill, oceanFloor, worldSurface);
                    }
                }
            }
        }
    }

    public static OptionalInt iterateColumn(
            LevelHeightAccessor heightAccessor,
            int blockX,
            int blockZ,
            BlockState defaultSolid,
            BlockState[] writeTo,
            Predicate<BlockState> tester
    ) {
        boolean infiniteSea = McSlimeConfig.isInfiniteSlimeSeaOutside();
        if (!infiniteSea && inCoreEdgeBlend(blockX, blockZ)) {
            return null; // blend ring follows vanilla terrain: let the vanilla noise column answer
        }
        int colMinY = heightAccessor.getMinY();
        int colHeight = heightAccessor.getHeight();
        BlockState[] kitColumn = new BlockState[Math.max(0, colHeight)];
        if (ArchipelagoTerrain.column(blockX, blockZ, colMinY, defaultSolid, kitColumn)) {
            for (int i = colHeight - 1; i >= 0; i--) {
                BlockState state = kitColumn[i];
                if (writeTo != null && i < writeTo.length) {
                    writeTo[i] = state;
                }
                if (tester != null && tester.test(state)) {
                    return OptionalInt.of(colMinY + i + 1);
                }
            }
            return OptionalInt.empty();
        }
        OptionalInt surfOpt = ArchipelagoTopology.targetSurfaceY(blockX, blockZ, infiniteSea);
        if (surfOpt.isEmpty()) {
            return null; // Caller delegates to vanilla noise column
        }

        int targetY = surfOpt.getAsInt();
        int minY = heightAccessor.getMinY();
        int height = heightAccessor.getHeight();
        BlockState seaState = getSeaBlockState();

        for (int i = height - 1; i >= 0; i--) {
            int y = minY + i;
            BlockState state;
            if (y <= targetY) {
                state = defaultSolid;
            } else if (y <= ArchipelagoTopology.SEA_LEVEL) {
                state = seaState;
            } else {
                state = AIR;
            }
            if (writeTo != null && i < writeTo.length) {
                writeTo[i] = state;
            }
            if (tester != null && tester.test(state)) {
                return OptionalInt.of(y + 1);
            }
        }
        return OptionalInt.empty();
    }

    public static NoiseColumn createEmptyColumn(LevelHeightAccessor accessor, int minY) {
        return new NoiseColumn(minY, new BlockState[Math.max(0, accessor.getHeight())]);
    }

    /** True in the outer ring (r >= CORE_BLEND_START) where the archipelago eases into vanilla terrain. */
    private static boolean inCoreEdgeBlend(int blockX, int blockZ) {
        double r = Math.hypot(blockX, blockZ);
        return r >= ArchipelagoTopology.CORE_BLEND_START && r <= ArchipelagoTopology.CORE_RADIUS;
    }

    /** 0 at CORE_BLEND_START (pure archipelago) .. 1 at CORE_RADIUS (pure vanilla). */
    private static double coreEdgeBlend(int blockX, int blockZ) {
        double r = Math.hypot(blockX, blockZ);
        return ArchipelagoTopology.smoothstep((r - ArchipelagoTopology.CORE_BLEND_START)
                / (ArchipelagoTopology.CORE_RADIUS - ArchipelagoTopology.CORE_BLEND_START));
    }

    private static boolean chunkIntersectsCore(int minBlockX, int minBlockZ) {
        int maxBlockX = minBlockX + 15;
        int maxBlockZ = minBlockZ + 15;
        int nearestX = Math.max(minBlockX, Math.min(0, maxBlockX));
        int nearestZ = Math.max(minBlockZ, Math.min(0, maxBlockZ));
        long maxR = (long) ArchipelagoTopology.CORE_RADIUS + 32L;
        return (long) nearestX * nearestX + (long) nearestZ * nearestZ <= maxR * maxR;
    }

    private static void setSectionBlock(
            ChunkAccess chunk,
            int localX,
            int y,
            int localZ,
            BlockState state,
            Heightmap oceanFloor,
            Heightmap worldSurface
    ) {
        LevelChunkSection section = chunk.getSection(chunk.getSectionIndex(y));
        section.setBlockState(localX, SectionPos.sectionRelative(y), localZ, state, false);
        oceanFloor.update(localX, y, localZ, state);
        worldSurface.update(localX, y, localZ, state);
    }
}
