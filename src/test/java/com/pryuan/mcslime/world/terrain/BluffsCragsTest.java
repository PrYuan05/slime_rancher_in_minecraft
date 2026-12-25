package com.pryuan.mcslime.world.terrain;

import static org.junit.jupiter.api.Assertions.*;

import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import org.junit.jupiter.api.Test;

/** Powderfall's snow terraces leave the hot springs, the summit, the bridges, the glaciers and the old ice sculptures alone, and block no way on foot. */
class BluffsCragsTest {
    private static final long[] SEEDS = {777L, 12345L, -42L};

    private static TerrainKits.PowderfallBluffs bluffs(long seed) {
        ArchipelagoTerrain.bind(seed);
        return ArchipelagoTerrain.powderfall();
    }

    /** True where a terrace raises the ground. */
    private static boolean rock(TerrainKits.PowderfallBluffs s, double x, double z) {
        return s.ground(x, z) > s.plain(x, z);
    }

    @Test
    void theSpringsTheSummitTheBridgesAndTheGlaciersKeepTheirGround() {
        for (long seed : SEEDS) {
            TerrainKits.PowderfallBluffs s = bluffs(seed);
            assertNotNull(s.crags());
            for (int x = -500; x <= 500; x += 3) for (int z = -2190; z <= -1210; z += 3) {
                if (!rock(s, x, z)) continue;
                String at = "a terrace at " + x + ", " + z + ", seed " + seed;
                assertTrue(s.oasisE(x, z) > 1.3, at + " on the rim of the hot springs");
                assertTrue(s.summitDist(x, z) > 92 + 14, at + " against the summit");
                assertTrue(s.summitDist(x, z) > 92 + 170 || s.auroraLane(x, z) > 14, at + " in the way of an aurora bridge");
                assertTrue(s.plateauT(x, z) < 0.2, at + " in a glacier");
                assertTrue(z < -1450 || Math.abs(x) > 34, at + " in the way in from the landing");
            }
        }
    }

    @Test
    void theIceSculpturesStandFreeAndTheBlocksStandOnTheGround() {
        for (long seed : SEEDS) {
            TerrainKits.PowderfallBluffs s = bluffs(seed);
            List<IceSculpture> all = s.skyline();
            int huddles = 0;
            for (IceSculpture q : all) {
                boolean huddle = q.name().startsWith("huddle_");
                if (huddle) huddles++;
                else if (!q.name().startsWith("block_"))   // arches, peaks, walls, outcrops: no terrace touches them
                    for (int x = q.minX; x <= q.maxX; x += 2) for (int z = q.minZ; z <= q.maxZ; z += 2) assertFalse(rock(s, x, z), "a terrace in " + q.name() + " at " + x + ", " + z + ", seed " + seed);
                if (!huddle) continue;
                for (IceSculpture o : all) if (o != q && !o.name().startsWith("huddle_"))
                    assertFalse(q.minX <= o.maxX && o.minX <= q.maxX && q.minZ <= o.maxZ && o.minZ <= q.maxZ, q.name() + " runs into " + o.name() + ", seed " + seed);
                assertEquals(0, floating(s, q), q.name() + " has ice that touches no ground, seed " + seed);
                assertTrue(s.summitDist((q.minX + q.maxX) / 2.0, (q.minZ + q.maxZ) / 2.0) > 92 + 30, q.name() + " against the summit");
            }
            assertTrue(huddles >= 14, "only " + huddles + " huddles of ice blocks, seed " + seed);
        }
    }

    /** Columns of a sculpture that are joined, column to column, to no column that goes into the ground (a leaning block's overhang is joined to its foot). */
    private static int floating(TerrainKits.PowderfallBluffs s, IceSculpture q) {
        int w = q.maxX - q.minX + 1, h = q.maxZ - q.minZ + 1;
        boolean[] ice = new boolean[w * h], held = new boolean[w * h];
        java.util.ArrayDeque<Integer> open = new java.util.ArrayDeque<>();
        Mat[] col = new Mat[q.maxY - q.minY + 1];
        for (int i = 0; i < w * h; i++) {
            int x = q.minX + i % w, z = q.minZ + i / w, low = -1;
            q.column(x, z, col);
            for (int y = 0; y < col.length && low < 0; y++) if (col[y] != null) low = q.minY + y;
            ice[i] = low >= 0;
            if (low >= 0 && low <= s.ground(x, z)) {
                held[i] = true;
                open.add(i);
            }
        }
        while (!open.isEmpty()) {
            int i = open.poll();
            for (int d : new int[]{-1, 1, -w, w}) {
                int j = i + d;
                if (j < 0 || j >= w * h || Math.abs(d) == 1 && j / w != i / w || !ice[j] || held[j]) continue;
                held[j] = true;
                open.add(j);
            }
        }
        int n = 0;
        for (int i = 0; i < w * h; i++) if (ice[i] && !held[i]) n++;
        return n;
    }

    /** The snowfield rises into terraces in many places, and most of it stays open snow. */
    @Test
    void theSnowfieldHasTerracesAndIsStillASnowfield() {
        for (long seed : SEEDS) {
            TerrainKits.PowderfallBluffs s = bluffs(seed);
            int all = 0, high = 0, top = 0, pond = 0;
            for (int x = -460; x < 460; x += 5) for (int z = -2150; z < -1250; z += 5) {
                if (s.plateauT(x, z) > 0.02 || s.oasisE(x, z) < 1.3 || s.summitDist(x, z) < 110) continue;
                double up = s.ground(x, z) - s.plain(x, z);
                all++;
                if (up > 3) high++;
                if (up > 18) top++;
                if (s.frozenPond(x, z)) pond++;
            }
            System.out.println("bluffs " + seed + ": terraces " + 100 * high / all + "%, tops " + 100.0 * top / all + "%, ponds " + 100.0 * pond / all + "%");
            assertTrue(high > all * 0.10 && high < all * 0.40, "terraces on " + 100 * high / all + "% of the snow, seed " + seed);
            assertTrue(top > all * 0.005, "high tops on " + 100.0 * top / all + "% of the snow, seed " + seed);
        }
    }

    @Test
    void theLandingStillLeadsToTheSpringsTheBridgesAndTheFarSnow() {
        for (long seed : SEEDS) {
            TerrainKits.PowderfallBluffs s = bluffs(seed);
            assertTrue(walks(s, 0, -1262, 0, -1400), "no way on foot into the hot springs, seed " + seed);
            for (double a : TerrainKits.PowderfallBluffs.AURORA_ANGLES) {
                double[] e = s.auroraBridgeEnds(a);
                assertTrue(walks(s, 0, -1262, (int) e[0], (int) e[1]), "no way on foot to the bridge at " + (int) e[0] + ", " + (int) e[1] + ", seed " + seed);
            }
            for (int[] p : new int[][]{{-300, -1450}, {320, -1450}, {-300, -1290}, {300, -1290}}) assertTrue(walks(s, 0, -1262, p[0], p[1]), "no way on foot to " + p[0] + ", " + p[1] + ", seed " + seed);
        }
    }

    /** The nearest-first search over the ground: one block up, up to four down; nothing under the sea. */
    private static boolean walks(TerrainKits.PowderfallBluffs v, int x, int z, int tx, int tz) {
        record Step(int x, int z, int h, int far) {}
        Map<Long, Integer> ground = new HashMap<>();
        PriorityQueue<Step> open = new PriorityQueue<>((a, b) -> a.far - b.far);
        java.util.function.LongFunction<Integer> height = k -> (int) Math.floor(v.ground((int) (k >> 32), (int) k));
        long k0 = ((long) x << 32) | (z & 0xffffffffL);
        ground.put(k0, height.apply(k0));
        open.add(new Step(x, z, ground.get(k0), Math.abs(x - tx) + Math.abs(z - tz)));
        for (int n = 0; !open.isEmpty() && n < 200_000; n++) {
            Step s = open.poll();
            if (Math.abs(s.x - tx) + Math.abs(s.z - tz) < 24) return true;
            for (int d = 0; d < 4; d++) {
                int nx = s.x + (d == 0 ? 1 : d == 1 ? -1 : 0), nz = s.z + (d == 2 ? 1 : d == 3 ? -1 : 0);
                long k = ((long) nx << 32) | (nz & 0xffffffffL);
                if (ground.containsKey(k)) continue;
                int h = height.apply(k);
                if (h > s.h + 1 || h < s.h - 4) continue;
                ground.put(k, h);
                open.add(new Step(nx, nz, h, Math.abs(nx - tx) + Math.abs(nz - tz)));
            }
        }
        return false;
    }
}
