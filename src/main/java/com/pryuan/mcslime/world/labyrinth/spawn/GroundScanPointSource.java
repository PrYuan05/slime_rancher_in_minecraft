package com.pryuan.mcslime.world.labyrinth.spawn;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

/**
 * Stand-in spawn points until L1's spawn anchors exist: random columns 16-48 blocks around the player, scanned
 * outward from the player's feet level (nearest first) for a sturdy floor with two free blocks above it. The zone comes from
 * the labyrinth biome at the point; the Dream Land sub-zone is unknown.
 *
 * TODO(L2 after L1): replace with an anchor-backed SpawnPointSource and fixed Yolky points (1-2 per zone).
 */
public final class GroundScanPointSource implements SpawnPointSource {
    static final int COLUMNS = 12, SCAN_UP = 8, SCAN_DOWN = 16;

    @Override
    public List<SpawnPoint> candidates(ServerLevel level, ServerPlayer player, RandomSource r) {
        List<SpawnPoint> out = new ArrayList<>();
        for (int i = 0; i < COLUMNS; i++) {
            double a = r.nextDouble() * Math.PI * 2.0D;
            double d = LabyrinthSpawnRules.MIN_DIST + r.nextDouble() * (LabyrinthSpawnRules.MAX_DIST - LabyrinthSpawnRules.MIN_DIST);
            int x = (int) Math.floor(player.getX() + Math.cos(a) * d), z = (int) Math.floor(player.getZ() + Math.sin(a) * d);
            if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
            BlockPos floor = scanColumn(level, x, z, (int) Math.floor(player.getY()));
            if (floor == null) continue;
            LabyrinthSpawnTable.Zone zone = level.getBiome(floor).unwrapKey().map(LabyrinthSpawnTable.Zone::ofBiome).orElse(null);
            if (zone == null) continue;
            out.add(new SpawnPoint(floor, zone, LabyrinthSpawnTable.SubZone.UNKNOWN));
        }
        return out;
    }

    /**
     * The standable spot in the column nearest the player's feet level (y0, y0+1, y0-1, y0+2, ...), within the scan
     * window, or null. Nearest-first keeps groups on the player's own floor instead of on the roof of the hall the
     * player stands in, or on a floor far below.
     */
    static BlockPos scanColumn(ServerLevel level, int x, int z, int y0) {
        int top = Math.min(level.getMaxY() - 2, y0 + SCAN_UP), bottom = Math.max(level.getMinY() + 1, y0 - SCAN_DOWN);
        for (int d = 0; d <= Math.max(SCAN_UP, SCAN_DOWN); d++) {
            for (int y : new int[]{y0 + d, y0 - d}) {
                if (y > top || y < bottom || (d == 0 && y != y0 + d)) continue;
                BlockPos p = new BlockPos(x, y, z);
                if (isStandable(level, p)) return p;
            }
        }
        return null;
    }

    /** Sturdy floor under {@code feet}, and {@code feet} plus the block above free of collision and fluid. */
    public static boolean isStandable(ServerLevel level, BlockPos feet) {
        BlockPos below = feet.below();
        boolean floor = level.getBlockState(below).isFaceSturdy(level, below, Direction.UP);
        return LabyrinthSpawnRules.standable(floor, free(level, feet), free(level, feet.above()));
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        var s = level.getBlockState(p);
        return s.getCollisionShape(level, p).isEmpty() && s.getFluidState().isEmpty();
    }
}
