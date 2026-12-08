package com.pryuan.mcslime.world;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.ranch.CorralZoneSavedData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Monitors per-biome / per-area wild slime density and enforces hard spawn caps so dense biomes
 * (such as Grey Labyrinth) never over-populate and cause server tick lag.
 */
public final class SlimeDensityManager {
    /** Max wild slimes allowed within a 48-block radius for natural/weather spawns. */
    public static final int MAX_WILD_SLIMES_48 = 14;
    /** Tighter cap during chunk generation so newly generated chunks don't stack packs. */
    public static final int MAX_CHUNKGEN_SLIMES_32 = 8;
    /** Hard auto-trim threshold within 64 blocks of a player during periodic audit. */
    public static final int AUTO_TRIM_THRESHOLD_64 = 24;
    /** Target wild slime count to keep after auto-trimming excess slimes. */
    public static final int AUTO_TRIM_TARGET_64 = 16;

    private static final int AUDIT_INTERVAL_TICKS = 200; // every 10 seconds

    private SlimeDensityManager() {}

    /**
     * Returns true if spawning another wild slime at {@code pos} would exceed local density limits.
     */
    public static boolean isAreaOverpopulated(ServerLevelAccessor level, BlockPos pos, EntitySpawnReason reason) {
        if (reason != EntitySpawnReason.NATURAL
                && reason != EntitySpawnReason.CHUNK_GENERATION
                && reason != EntitySpawnReason.EVENT) {
            return false;
        }
        if (reason == EntitySpawnReason.CHUNK_GENERATION) {
            int count32 = level.getEntitiesOfClass(BaseSlimeEntity.class, new AABB(pos).inflate(32.0D)).size();
            return count32 >= MAX_CHUNKGEN_SLIMES_32;
        }
        int count48 = level.getEntitiesOfClass(BaseSlimeEntity.class, new AABB(pos).inflate(48.0D)).size();
        return count48 >= MAX_WILD_SLIMES_48;
    }

    /**
     * Periodic background check: if any player's 64-block neighborhood accumulates too many wild slimes
     * (e.g. in Grey Labyrinth), safely removes the furthest excess wild slimes while preserving corralled,
     * named, bonded, or Gordo/Tarr entities.
     */
    public static void tick(ServerLevel level) {
        if (level.getGameTime() % AUDIT_INTERVAL_TICKS != 0L || level.players().isEmpty()) return;
        for (ServerPlayer sp : level.players()) {
            if (sp.isSpectator()) continue;
            trimExcessAround(level, sp.blockPosition(), 64.0D, AUTO_TRIM_THRESHOLD_64, AUTO_TRIM_TARGET_64);
        }
    }

    public record DensityReport(int totalSlimes, int wildSlimes, int corralSlimes, Map<String, Integer> byBiome, int trimmed) {}

    /**
     * Inspects slime density around {@code center} within {@code radius} blocks, broken down by biome,
     * and optionally trims excess wild slimes down to {@code targetWildCount}.
     */
    public static DensityReport inspectAndOptionalTrim(ServerLevel level, BlockPos center, double radius, boolean clean) {
        List<BaseSlimeEntity> all = level.getEntitiesOfClass(BaseSlimeEntity.class, new AABB(center).inflate(radius));
        Map<String, Integer> byBiome = new LinkedHashMap<>();
        int corral = 0;
        int wild = 0;
        for (BaseSlimeEntity s : all) {
            if (isProtected(level, s)) {
                corral++;
            } else {
                wild++;
            }
            String biomeId = level.getBiome(s.blockPosition()).unwrapKey()
                    .map(k -> k.identifier().toString())
                    .orElse("unknown");
            byBiome.merge(biomeId, 1, Integer::sum);
        }
        int trimmed = 0;
        if (clean && wild > AUTO_TRIM_TARGET_64) {
            trimmed = trimExcessAround(level, center, radius, AUTO_TRIM_TARGET_64, AUTO_TRIM_TARGET_64);
        }
        return new DensityReport(all.size(), wild, corral, byBiome, trimmed);
    }

    public static int trimExcessAround(ServerLevel level, BlockPos center, double radius, int threshold, int target) {
        List<BaseSlimeEntity> candidates = new ArrayList<>();
        for (BaseSlimeEntity s : level.getEntitiesOfClass(BaseSlimeEntity.class, new AABB(center).inflate(radius))) {
            if (!isProtected(level, s)) {
                candidates.add(s);
            }
        }
        if (candidates.size() <= threshold) return 0;
        // Remove furthest wild slimes first so nearby visible slimes remain intact
        candidates.sort(Comparator.comparingDouble((BaseSlimeEntity s) -> s.blockPosition().distSqr(center)).reversed());
        int toRemove = candidates.size() - target;
        int removed = 0;
        for (int i = 0; i < toRemove && i < candidates.size(); i++) {
            candidates.get(i).discard();
            removed++;
        }
        return removed;
    }

    private static boolean isProtected(ServerLevel level, BaseSlimeEntity s) {
        if (s.hasCustomName() || s.isPersistenceRequired()) return true;
        for (var zone : CorralZoneSavedData.get(level).getZones()) {
            if (CorralZoneSavedData.isInsideHorizontally(zone, s.getX(), s.getZ())) return true;
        }
        return false;
    }

    /** Formats a biome id cleanly for chat output (e.g. mcslime:grey_labyrinth -> grey_labyrinth). */
    public static String shortBiome(String fullId) {
        Identifier id = Identifier.tryParse(fullId);
        return id != null ? id.getPath() : fullId;
    }
}
