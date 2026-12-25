package com.pryuan.mcslime.world.terrain;

import static org.junit.jupiter.api.Assertions.*;

import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;
import org.junit.jupiter.api.Test;

/** Starlight Strand's rock clusters leave the buildings, the routes and the great tree alone, and every building can still be walked to. */
class StrandCragsTest {
    private static final long[] SEEDS = {777L, 12345L, -42L};
    /** Arrival, Honey, Angler, Hunter and Flutter: {x, z, radius that must stay as it was}. */
    private static final int[][] KEEP = {{840, 808, 60}, {1512, 904, 46}, {808, 1256, 46}, {1112, 1464, 46}, {1016, 1736, 50}, {1240, 1020, 40}};

    private static TerrainKits.StarlightStrand strand(long seed) {
        ArchipelagoTerrain.bind(seed);
        return ArchipelagoTerrain.starlight();
    }

    @Test
    void theBuildingsTheGreatTreeAndTheRoutesKeepTheirGround() {
        for (long seed : SEEDS) {
            TerrainKits.StarlightStrand s = strand(seed);
            EmberCrags c = s.crags();
            assertNotNull(c);
            for (int[] k : KEEP) for (int dx = -k[2]; dx <= k[2]; dx += 3) for (int dz = -k[2]; dz <= k[2]; dz += 3)
                if (Math.hypot(dx, dz) < k[2] - 4) assertEquals(70, c.apply(k[0] + dx, k[1] + dz, 70), "rock at " + (k[0] + dx) + ", " + (k[1] + dz) + ", seed " + seed);
            for (double[][] route : TerrainKits.StarlightStrand.ROUTES) for (int i = 0; i + 1 < route.length; i++) for (double t = 0; t <= 1; t += 0.01) {
                double x = route[i][0] + (route[i + 1][0] - route[i][0]) * t, z = route[i][1] + (route[i + 1][1] - route[i][1]) * t;
                assertEquals(70, c.apply(x, z, 70), "rock on the route at " + x + ", " + z + ", seed " + seed);
            }
        }
    }

    @Test
    void theArrivalStillLeadsToEveryBuildingOnFoot() {
        for (long seed : SEEDS) {
            TerrainKits.StarlightStrand s = strand(seed);
            for (int[] k : KEEP) assertTrue(walks(s, 840, 808, k[0], k[1]), "no way on foot from the arrival to " + k[0] + ", " + k[1] + ", seed " + seed);
        }
    }

    /** The land rises into rocks in many places, but most of it stays the low marsh. */
    @Test
    void theMarshHasRocksAndIsStillAMarsh() {
        for (long seed : SEEDS) {
            TerrainKits.StarlightStrand s = strand(seed);
            int all = 0, high = 0, top = 0;
            for (int x = 700; x < 1700; x += 7) for (int z = 560; z < 1600; z += 7) {
                if (s.northT(x, z) > 0 || s.southT(x, z) > 0) continue;
                double up = s.ground(x, z) - s.openLand(x, z);
                all++;
                if (up > 3) high++;
                if (up > 25) top++;
            }
            assertTrue(high > all * 0.10 && high < all * 0.45, "rock on " + 100 * high / all + "% of the marsh, seed " + seed);
            assertTrue(top > all * 0.01, "high tops on " + 100.0 * top / all + "% of the marsh, seed " + seed);
        }
    }

    /** Every cluster has its big round rock: bare, higher than the slabs round it, and coming down evenly to its outline. */
    @Test
    void roundRocksStandOnTheMountains() {
        for (long seed : SEEDS) {
            TerrainKits.StarlightStrand s = strand(seed);
            EmberCrags c = s.crags();
            int over = 0;
            for (EmberCrags.Slab d : c.domes()) {
                assertTrue(d.dome() > 0 && d.rx() >= 5, "not a round rock: " + d);
                if (c.apply(d.x(), d.z(), 70 - 40) > d.top() + 0.01) continue;   // a higher rock covers it
                over++;
                double last = c.apply(d.x(), d.z(), 30);
                assertEquals(d.top(), last, 0.01, "the middle of " + d);
            }
            assertTrue(over >= 24, "only " + over + " round rocks show, seed " + seed);
        }
    }

    /** The nearest-first search over the ground: one block up, up to four down; pools are swum across at sea level. */
    private static boolean walks(TerrainKits.StarlightStrand v, int x, int z, int tx, int tz) {
        record Step(int x, int z, int h, int far) {}
        Map<Long, Integer> ground = new HashMap<>();
        PriorityQueue<Step> open = new PriorityQueue<>((a, b) -> a.far - b.far);
        java.util.function.LongFunction<Integer> height = k -> Math.max(v.sea, (int) Math.floor(v.ground((int) (k >> 32), (int) k)));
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
