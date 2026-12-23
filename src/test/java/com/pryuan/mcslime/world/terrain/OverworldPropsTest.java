package com.pryuan.mcslime.world.terrain;

import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The overworld's small fixes in the terrain kits: volcanic plates and ash, the golden north's coral, ice cave icicles. */
class OverworldPropsTest {
    private static final int HALF = 40;

    @BeforeAll
    static void bind() {
        ArchipelagoTerrain.bind(777L);
    }

    private static Sculpt window(TerrainKits.Field f, int cx, int cz) {
        return f.sculpt(cx - HALF, cz - HALF, cx + HALF, cz + HALF, null);
    }

    @Test
    void aPlateIsOneStoneAllOver() {
        int same = 0;
        for (int x = -200; x < 200; x++) for (int z = -200; z < 200; z++) {
            // both columns well inside, one step apart: no crack between them, so they are on the same plate
            if (Noise.voronoiEdge(9L, x, z, 7) < 0.85 || Noise.voronoiEdge(9L, x + 1, z, 7) < 0.85) continue;
            assertEquals(Noise.voronoiCell(9L, x, z, 7), Noise.voronoiCell(9L, x + 1, z, 7), "plate changes at " + x + ", " + z);
            same++;
        }
        assertTrue(same > 10000, "only " + same + " pairs looked at");
    }

    @Test
    void ashLiesInDrifts() {
        Sculpt s = window(ArchipelagoTerrain.ember(), -1400, -900);
        int ash = 0, lone = 0;
        for (int x = s.x0 + 1; x < s.x1; x++) for (int z = s.z0 + 1; z < s.z1; z++) {
            if (!ash(s, x, z)) continue;
            ash++;
            int near = 0;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) if ((dx != 0 || dz != 0) && ash(s, x + dx, z + dz)) near++;
            if (near < 2) lone++;
        }
        assertTrue(ash > 200, "only " + ash + " ash");
        assertTrue(lone < ash * 0.15, lone + " of " + ash + " ash layers lie on their own");
    }

    private static boolean ash(Sculpt s, int x, int z) {
        int y = s.top(x, z);
        return y >= 0 && s.get(x, y + 1, z) == Mat.ASH_LAYER;
    }

    @Test
    void coralStandsOnGoldenSandOffTheWalkways() {
        var strand = ArchipelagoTerrain.starlight();
        int coral = 0;
        for (int[] c : new int[][]{{1464, 442}, {1080, 442}}) {
            Sculpt s = window(strand, c[0], c[1]);
            for (int x = s.x0; x <= s.x1; x++) for (int z = s.z0; z <= s.z1; z++) for (int y = 1; y < s.height; y++) {
                Mat m = s.get(x, y, z);
                if (m != Mat.SS_CORAL && m != Mat.SS_CORAL_FAN && m != Mat.SS_ANEMONE) continue;
                coral++;
                assertEquals(Mat.SS_GOLD_SAND, s.get(x, y - 1, z), "coral at " + x + ", " + y + ", " + z);
                assertTrue(!strand.keepClear(x, z), "coral on a walkway at " + x + ", " + z);
            }
        }
        assertTrue(coral >= 20, "only " + coral + " coral");
    }

    @Test
    void iciclesHangFromTheCaveRoofOverHeadHeight() {
        Sculpt s = window(ArchipelagoTerrain.powderfall(), 460, -2100);
        int tips = 0;
        for (int x = s.x0; x <= s.x1; x++) for (int z = s.z0; z <= s.z1; z++) for (int y = 5; y < s.height - 4; y++) {
            if (s.get(x, y, z) != Mat.ICICLE_TIP) continue;
            int up = y + 1;
            while (s.get(x, up, z) == Mat.GLACIER_ICICLE) up++;
            if (s.get(x, up, z) != Mat.PB_CAVE_ICE) continue;   // an ice sculpture's own icicle
            tips++;
            assertTrue(up - y <= 3, "icicle " + (up - y) + " long at " + x + ", " + y + ", " + z);
            for (int k = 1; k <= TerrainKits.PowderfallBluffs.ICICLE_CLEAR; k++) assertEquals(Mat.AIR, s.get(x, y - k, z), "no room under the icicle at " + x + ", " + y + ", " + z);
        }
        assertTrue(tips >= 40, "only " + tips + " icicles");
    }

    /** Chunks are built from overlapping windows: the new props must come out the same in each. */
    @Test
    void overlappingWindowsAgree() {
        EnumSet<Mat> props = EnumSet.of(Mat.SS_CORAL, Mat.SS_CORAL_FAN, Mat.SS_ANEMONE, Mat.SS_DUNE_TUFT, Mat.ICICLE_TIP, Mat.ASH_LAYER);
        Object[][] at = {{ArchipelagoTerrain.starlight(), 1080, 442}, {ArchipelagoTerrain.powderfall(), 460, -2100}, {ArchipelagoTerrain.ember(), -1400, -900}};
        for (Object[] w : at) {
            TerrainKits.Field f = (TerrainKits.Field) w[0];
            int cx = (int) w[1], cz = (int) w[2], seen = 0;
            Sculpt a = window(f, cx, cz), b = window(f, cx + 13, cz - 9);
            for (int x = b.x0 + 8; x <= a.x1 - 8; x++) for (int z = a.z0 + 8; z <= b.z1 - 8; z++) for (int y = 1; y < a.height; y++) {
                Mat p = a.get(x, y, z), q = b.get(x, y, z);
                if (!props.contains(p) && !props.contains(q)) continue;
                assertEquals(p, q, "windows differ at " + x + ", " + y + ", " + z);
                seen++;
            }
            assertTrue(seen > 0, "nothing to compare round " + cx + ", " + cz);
        }
    }
}
