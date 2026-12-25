package com.pryuan.mcslime.world.terrain;

import static org.junit.jupiter.api.Assertions.*;

import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;
import org.junit.jupiter.api.Test;

/** The Rainbow Fields' rocky hills leave the spawn plateau, the buildings, the routes and the grottos alone, and every one can still be walked to. */
class FieldsCragsTest {
    private static final long[] SEEDS = {777L, 12345L, -42L};
    /** Spawn plateau, cotton cave, phosphor rift, pink geyser ledge and the three grottos: {x, z, radius that must stay as it was}. */
    private static final int[][] KEEP = {{0, 0, 92}, {232, 232, 44}, {-248, 264, 56}, {-216, -184, 46}, {130, -120, 26}, {-60, -130, 26}, {230, 30, 26}};

    private static TerrainKits.RainbowFields fields(long seed) {
        ArchipelagoTerrain.bind(seed);
        return ArchipelagoTerrain.rainbow();
    }

    @Test
    void theSpawnPlateauTheBuildingsAndTheRoutesKeepTheirGround() {
        for (long seed : SEEDS) {
            TerrainKits.RainbowFields s = fields(seed);
            EmberCrags c = s.crags();
            assertNotNull(c);
            for (int[] k : KEEP) for (int dx = -k[2]; dx <= k[2]; dx += 3) for (int dz = -k[2]; dz <= k[2]; dz += 3)
                if (Math.hypot(dx, dz) < k[2] - 4) assertEquals(70, c.apply(k[0] + dx, k[1] + dz, 70), "rock at " + (k[0] + dx) + ", " + (k[1] + dz) + ", seed " + seed);
            for (double[][] route : TerrainKits.RainbowFields.ROUTES) for (int i = 0; i + 1 < route.length; i++) for (double t = 0; t <= 1; t += 0.01) {
                double x = route[i][0] + (route[i + 1][0] - route[i][0]) * t, z = route[i][1] + (route[i + 1][1] - route[i][1]) * t;
                assertEquals(70, c.apply(x, z, 70), "rock on the route at " + x + ", " + z + ", seed " + seed);
            }
        }
    }

    @Test
    void theSpawnPlateauStillLeadsToEveryBuildingOnFoot() {
        for (long seed : SEEDS) {
            TerrainKits.RainbowFields s = fields(seed);
            for (int i = 1; i < KEEP.length; i++) assertTrue(walks(s, 0, 64, KEEP[i][0], KEEP[i][1]), "no way on foot from the spawn to " + KEEP[i][0] + ", " + KEEP[i][1] + ", seed " + seed);
        }
    }

    /** The meadow rises into hills in many places, but most of it stays open grass. */
    @Test
    void theMeadowHasHillsAndIsStillAMeadow() {
        for (long seed : SEEDS) {
            TerrainKits.RainbowFields s = fields(seed);
            int all = 0, high = 0, top = 0;
            for (int x = -440; x < 440; x += 5) for (int z = -440; z < 440; z += 5) {
                if (Math.hypot(x, z) > 430 || s.landAt(x, z) < 0.8 || s.highT(s.wx(x, z), s.wz(x, z)) > 0) continue;
                double up = s.ground(x, z) - s.openLand(x, z);
                all++;
                if (up > 3) high++;
                if (up > 25) top++;
            }
            System.out.println("fields " + seed + ": hills " + 100 * high / all + "%, tops " + 100.0 * top / all + "%");
            assertTrue(high > all * 0.10 && high < all * 0.40, "hills on " + 100 * high / all + "% of the meadow, seed " + seed);
            assertTrue(top > all * 0.005, "high tops on " + 100.0 * top / all + "% of the meadow, seed " + seed);
        }
    }

    /** SR2's smooth rocks stand upright: taller than wide, on the mountains and in twos and threes along the chains of hills. */
    @Test
    void uprightRocksStandOnTheHills() {
        for (long seed : SEEDS) {
            EmberCrags c = fields(seed).crags();
            int over = 0;
            for (EmberCrags.Slab d : c.domes()) {
                assertTrue(d.rx() >= 5 && d.dome() > 1.7 * d.rx(), "not an upright rock: " + d);
                if (c.apply(d.x(), d.z(), 30) > d.top() + 0.01) continue;   // a higher rock covers it
                over++;
                assertEquals(d.top(), c.apply(d.x(), d.z(), 30), 0.01, "the middle of " + d);
            }
            assertTrue(over >= 40, "only " + over + " upright rocks show, seed " + seed);
        }
    }

    /** The nearest-first search over the ground: one block up, up to four down; pools are swum across at sea level. */
    private static boolean walks(TerrainKits.RainbowFields v, int x, int z, int tx, int tz) {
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
