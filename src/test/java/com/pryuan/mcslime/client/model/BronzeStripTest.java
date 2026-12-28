package com.pryuan.mcslime.client.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Gilded bricks are bronze in long strips only; one by itself is the stone beside it, in old worlds too. */
class BronzeStripTest {
    private record At(int x, int y, int z) {}

    private static int bronze(Set<At> bricks, Set<At> asked) {
        return (int) asked.stream().filter(a -> BronzeStrip.has((x, y, z) -> {
            assertTrue(Math.max(Math.abs(x - a.x), Math.max(Math.abs(y - a.y), Math.abs(z - a.z))) <= BronzeStrip.REACH, "a chunk's builder sees no further than 16 blocks");
            return bricks.contains(new At(x, y, z));
        }, a.x, a.y, a.z)).count();
    }

    private static int bronze(Set<At> bricks) { return bronze(bricks, bricks); }

    @Test
    void aRowIsAStripFromSevenOn() {
        for (int way = 0; way < 3; way++) {
            for (int n = 1; n < 12; n++) {
                Set<At> row = new HashSet<>();
                for (int i = 0; i < n; i++) row.add(new At(way == 0 ? i : 0, way == 1 ? i : 0, way == 2 ? i : 0));
                assertEquals(n < 7 ? 0 : n, bronze(row), n + " in a row, way " + way);
            }
        }
    }

    /** ArchKit's pillar: four bricks round its middle, one on its top; its dais: a ring in the floor, and the drum on it. */
    @Test
    void aRuinsPillarIsStoneAndItsRingBronze() {
        assertEquals(0, bronze(Set.of(new At(1, 7, 0), new At(-1, 7, 0), new At(0, 7, 1), new At(0, 7, -1), new At(0, 15, 0))));
        Set<At> ring = new HashSet<>(), drum = new HashSet<>();
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                double r = Math.hypot(x, z);
                if (r >= 4.6 && r < 5.5) ring.add(new At(x, 2, z));
                if (r >= 1.5 && r < 2.6) drum.add(new At(x, 5, z));
                if (r > 0 && r < 1.5) drum.add(new At(x, 6, z));
            }
        }
        Set<At> all = new HashSet<>(ring);
        all.addAll(drum);
        assertEquals(28, bronze(all, ring), "the whole ring");
        assertEquals(0, bronze(all, drum), "none of the drum");
    }

    @Test
    void aFrameWithCornersIsAStripAndASmallOneIsNot() {
        for (int w = 3; w < 7; w++) {
            Set<At> frame = new HashSet<>();
            for (int x = 0; x < w; x++) for (int y = 0; y < w; y++) if (x == 0 || y == 0 || x == w - 1 || y == w - 1) frame.add(new At(x, y, 0));
            assertEquals(4 * w - 4 < 12 ? 0 : frame.size(), bronze(frame), w + " wide");
        }
    }

    /** The old great wall: a full row every twelve blocks, and up to a third of the other bricks at random near its breach. */
    @Test
    void theOldGreatWallKeepsItsRowsAndLosesItsSpots() {
        for (double much : new double[]{0.02, 0.1, 0.2, 0.32}) {
            Random random = new Random(5);
            Set<At> wall = new HashSet<>(), rows = new HashSet<>(), spots = new HashSet<>();
            for (int x = 0; x < 100; x++) {
                for (int y = 0; y < 36; y++) {
                    for (int z = 0; z < 7; z++) {
                        At at = new At(x, y, z);
                        if (y % 12 != 6 && random.nextDouble() >= much) continue;
                        wall.add(at);
                        if (z == 0 && x >= 7 && x < 93) (y % 12 == 6 ? rows : spots).add(at);
                    }
                }
            }
            assertEquals(rows.size(), bronze(wall, rows), "rows at " + much);
            // (only seven that chance to stand in a row, or a chain of twelve: 34 of 921 right at the breach)
            assertTrue(bronze(wall, spots) <= 0.05 * spots.size(), "spots at " + much + ": " + bronze(wall, spots) + " of " + spots.size());
        }
    }
}
