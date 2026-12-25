package com.pryuan.mcslime.world.terrain;

import static org.junit.jupiter.api.Assertions.*;

import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import java.util.HashMap;
import java.util.Map;
import java.util.PriorityQueue;
import org.junit.jupiter.api.Test;

/** Ember Valley's rock mountains leave the buildings and the ways between them alone, and its stone bridges really cross the rivers. */
class EmberCragsTest {
    private static final long[] SEEDS = {777L, 12345L, -42L};
    /** Arrival, Tabby plateau, Labyrinth gate: {x, z, radius that must stay as it was}. */
    private static final int[][] KEEP = {{-824, -472, 58}, {-856, -1048, 46}, {-1784, -696, 130}};
    /** What the player walks to from the arrival: rock cavern, Tabby plateau, waterfall vault, lava cave, Labyrinth gate. */
    private static final int[][] SITES = {{-728, -376}, {-856, -1048}, {-1016, -1208}, {-1304, -824}, {-1784, -696}};

    private static TerrainKits.EmberValley valley(long seed) {
        ArchipelagoTerrain.bind(seed);
        return ArchipelagoTerrain.ember();
    }

    @Test
    void theBuildingsKeepTheirGround() {
        for (long seed : SEEDS) {
            EmberCrags c = valley(seed).crags();
            assertNotNull(c);
            for (int[] k : KEEP) for (int dx = -k[2]; dx <= k[2]; dx += 3) for (int dz = -k[2]; dz <= k[2]; dz += 3)
                if (Math.hypot(dx, dz) < k[2] - 4) assertEquals(70, c.apply(k[0] + dx, k[1] + dz, 70), "rock at " + (k[0] + dx) + ", " + (k[1] + dz) + ", seed " + seed);
        }
    }

    @Test
    void theArrivalStillLeadsToEveryBuildingOnFoot() {
        for (long seed : SEEDS) {
            TerrainKits.EmberValley v = valley(seed);
            for (int[] s : SITES) assertTrue(walks(v, -832, -480, s[0], s[1]), "no way on foot from the arrival to " + s[0] + ", " + s[1] + ", seed " + seed);
        }
    }

    /** The nearest-first search over the ground: one block up, up to four down. */
    private static boolean walks(TerrainKits.EmberValley v, int x, int z, int tx, int tz) {
        record Step(int x, int z, int h, int far) {}
        Map<Long, Integer> ground = new HashMap<>();
        PriorityQueue<Step> open = new PriorityQueue<>((a, b) -> a.far - b.far);
        java.util.function.LongFunction<Integer> height = k -> (int) Math.floor(v.ground((int) (k >> 32), (int) k));
        int h0 = height.apply(((long) x << 32) | (z & 0xffffffffL));
        ground.put(((long) x << 32) | (z & 0xffffffffL), h0);
        open.add(new Step(x, z, h0, 0));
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

    @Test
    void theStoneBridgesCrossTheRivers() {
        for (long seed : SEEDS) {
            TerrainKits.EmberValley v = valley(seed);
            assertTrue(v.crags().bridges().size() >= 6, "bridges: " + v.crags().bridges().size() + ", seed " + seed);
            for (EmberCrags.Bridge b : v.crags().bridges()) {
                int x = (int) Math.round(b.x()), z = (int) Math.round(b.z());
                Sculpt s = v.sculpt(x, z, x, z, null);
                int top = s.height - 1;
                while (top > 0 && !s.get(x, top, z).solid()) top--;
                int under = top;
                while (under > 0 && s.get(x, under, z).solid()) under--;
                int open = 0;
                while (under - open > 0 && s.get(x, under - open, z) == Mat.AIR) open++;
                assertTrue(top - under >= 3 && open >= 3, "bridge at " + x + ", " + z + ": " + (top - under) + " thick, " + open + " open under it, seed " + seed);
            }
        }
    }
}
