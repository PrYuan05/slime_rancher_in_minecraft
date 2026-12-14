package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

/** The Java ring cells must match the generated blockstates (paint_brass_frame.py), cell for cell. */
class BrassRingMathTest {
    private static final Path STATES = root().resolve("src/main/resources/assets/mcslime/blockstates");

    private static Path root() {
        Path cur = Path.of("").toAbsolutePath();
        while (cur != null) {
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
            cur = cur.getParent();
        }
        return Path.of("").toAbsolutePath();
    }

    @Test
    void cellsMatchGeneratedBlockstates() throws Exception {
        for (int d : BrassRingMath.SIZES) {
            String json = Files.readString(STATES.resolve("labyrinth_brass_ring_d" + d + ".json"));
            List<int[]> cells = BrassRingMath.cells(d);
            for (int i = 0; i < cells.size(); i++) {
                int at = json.indexOf("\"cell=" + i + ",facing=north\"");
                assertTrue(at >= 0, "d" + d + " cell " + i + " missing from the blockstate");
                String key = "labyrinth_brass_ring_d" + d + "_c";
                int m = json.indexOf(key, at) + key.length();
                int sep = json.indexOf('_', m);
                int end = json.indexOf('"', sep);
                assertEquals(cells.get(i)[0], Integer.parseInt(json.substring(m, sep)), "d" + d + " cell " + i + " x");
                assertEquals(cells.get(i)[1], Integer.parseInt(json.substring(sep + 1, end)), "d" + d + " cell " + i + " y");
            }
            assertTrue(!json.contains("\"cell=" + cells.size() + ","), "d" + d + " blockstate has extra cells");
        }
    }

    @Test
    void hoopMeasuresTheDiameterOfARoundTowerFromAnySide() {
        for (int d = 2; d <= BrassRingMath.MAX_DIAMETER; d++) {
            final int dd = d;
            final double r = d / 2.0;
            BrassRingMath.Cells disc = (x, z) -> x >= 0 && z >= 0 && x < dd && z < dd
                    && (x + 0.5 - r) * (x + 0.5 - r) + (z + 0.5 - r) * (z + 0.5 - r) <= r * r;
            int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int x = 0; x < d; x++) {
                for (int z = 0; z < d; z++) {
                    if (!disc.wall(x, z)) continue;
                    for (int[] dir : dirs) {
                        if (disc.wall(x - dir[0], z - dir[1])) continue;     // only cells on the outline, walking inward
                        assertEquals(d, BrassRingMath.measureDiameter(disc, x, z, dir[0], dir[1]),
                                "d" + d + " from (" + x + "," + z + ") going " + dir[0] + "," + dir[1]);
                    }
                }
            }
        }
    }

    @Test
    void hoopIsOneWidthRoundAPilasteredTower() {
        // a 7 x 7 square with a 1-block pilaster in the middle of each side: every outline cell must measure the same
        BrassRingMath.Cells tower = (x, z) -> (x >= 0 && z >= 0 && x < 7 && z < 7)
                || (x == 3 && (z == -1 || z == 7)) || (z == 3 && (x == -1 || x == 7));
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        java.util.Set<Integer> seen = new java.util.TreeSet<>();
        for (int x = -1; x <= 7; x++) {
            for (int z = -1; z <= 7; z++) {
                if (!tower.wall(x, z)) continue;
                for (int[] dir : dirs) {
                    if (tower.wall(x - dir[0], z - dir[1])) continue;
                    seen.add(BrassRingMath.measureDiameter(tower, x, z, dir[0], dir[1]));
                }
            }
        }
        assertEquals(java.util.Set.of(9), seen, "one width all round, across the pilasters");
    }

    @Test
    void hoopWidthFollowsTheCrestRingTable() {
        for (int d : BrassRingMath.SIZES) {
            assertEquals(BrassRingMath.RING_WIDTH[d], BrassRingMath.hoopWidth(d), "d" + d);
        }
        assertEquals(BrassRingMath.RING_WIDTH[9], BrassRingMath.hoopWidth(10));
        assertEquals(BrassRingMath.RING_WIDTH[2], BrassRingMath.hoopWidth(1));
        assertEquals(BrassRingMath.RING_WIDTH[17], BrassRingMath.hoopWidth(40));
    }

    @Test
    void ringIsOpenInTheMiddleAndClosedAround() {
        for (int d : BrassRingMath.SIZES) {
            int n = 16 * d;
            assertTrue(!BrassRingMath.inRing(d, n / 2, n / 2), "d" + d + " centre is open");
            for (int a = 0; a < 360; a += 5) {      // every ray from the centre crosses the ring
                double rad = Math.toRadians(a);
                boolean hit = false;
                for (double r = 0; r < 8 * d; r += 0.25) {
                    int x = (int) Math.floor(n / 2.0 + r * Math.cos(rad));
                    int y = (int) Math.floor(n / 2.0 + r * Math.sin(rad));
                    hit |= x >= 0 && y >= 0 && x < n && y < n && BrassRingMath.inRing(d, x, y);
                }
                assertTrue(hit, "d" + d + " ring has a gap at " + a + "°");
            }
        }
    }
}
