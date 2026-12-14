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
