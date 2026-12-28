package com.pryuan.mcslime.client.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Test;

/** Gilded bricks are bronze in long strips only; one by itself is the stone beside it, in old worlds too. */
class BronzeStripTest {
    private record At(int x, int y, int z) {}

    private static int bronze(Set<At> bricks, Set<At> asked, BronzeStrip.Bricks others) {
        return (int) asked.stream().filter(a -> BronzeStrip.has((x, y, z) -> {
            assertTrue(Math.max(Math.abs(x - a.x), Math.max(Math.abs(y - a.y), Math.abs(z - a.z))) <= BronzeStrip.REACH, "a chunk's builder sees no further than 16 blocks");
            return bricks.contains(new At(x, y, z));
        }, (x, y, z) -> bricks.contains(new At(x, y, z)) || others.at(x, y, z), a.x, a.y, a.z)).count();
    }

    private static int bronze(Set<At> bricks) { return bronze(bricks, bricks, (x, y, z) -> false); }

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
        BronzeStrip.Bricks dais = (x, y, z) -> y < 2 || y == 2 && Math.hypot(x, z) < 6 || y < 7 && Math.hypot(x, z) < 2.6;
        assertEquals(28, bronze(all, ring, dais), "the whole ring");
        assertEquals(0, bronze(all, drum, dais), "none of the drum");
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
            BronzeStrip.Bricks stone = (x, y, z) -> x >= 0 && x < 100 && y >= 0 && y < 36 && z >= 0 && z < 7;
            assertEquals(rows.size(), bronze(wall, rows, stone), "rows at " + much);
            // (only seven that chance to stand in a row: about one brick in a hundred where they are thickest, here three such rows)
            int left = bronze(wall, spots, stone);
            assertTrue(left <= 0.03 * spots.size(), "spots at " + much + ": " + left + " of " + spots.size());
        }
    }

    /** A strip is narrow: no floor, wall or tower of gilded bricks is one, nor a rib that stands on such a wall; a beam is. */
    @Test
    void somethingWideIsStone() {
        for (int w = 1; w <= 9; w++) {
            Set<At> floor = new HashSet<>(), beam = new HashSet<>();
            for (int x = 0; x < 20; x++) for (int z = 0; z < w; z++) floor.add(new At(x, 0, z));
            for (int x = 0; x < 20; x++) for (int y = 0; y < w; y++) for (int z = 0; z < w; z++) beam.add(new At(x, y, z));
            assertEquals(w > 3 ? 0 : floor.size(), bronze(floor), "a floor " + w + " wide");
            Set<At> seen = new HashSet<>(beam);
            int last = w - 1;
            seen.removeIf(a -> a.x > 0 && a.x < 19 && a.y > 0 && a.y < last && a.z > 0 && a.z < last);
            // (of three the one in the middle of each end shows no long side)
            assertEquals(w > 3 ? 0 : w == 3 ? seen.size() - 2 : seen.size(), bronze(beam, seen, (x, y, z) -> false), "a beam " + w + " thick");
        }
        Set<At> tower = new HashSet<>();
        for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) for (int y = 0; y < 40; y++) if (Math.hypot(x, z) < 6 || x == 6 && z == 0) tower.add(new At(x, y, z));
        assertEquals(0, bronze(tower));
    }

    /** Today's map: two towers of the Sky zone, together 29,001 gilded bricks, must not turn into bronze. */
    @Test
    void theMapsTowersAreStone() {
        LabyrinthLayout map = LabyrinthLayout.get();
        Set<At> bricks = ConcurrentHashMap.newKeySet();
        List<int[]> chunks = new ArrayList<>();
        for (int cx = -31; cx <= 28; cx++) for (int cz = -23; cz <= 30; cz++) chunks.add(new int[]{cx, cz});
        chunks.parallelStream().forEach(c -> {
            LabyrinthLayout.Mat[] cells = map.fillChunk(c[0], c[1]);
            for (int i = 0; i < cells.length; i++) if (cells[i] == LabyrinthLayout.Mat.GILDED) bricks.add(new At(c[0] * 16 + (i & 15), i >> 8, c[1] * 16 + (i >> 4 & 15)));
        });
        LabyrinthLayout.Sampler blocks = new LabyrinthLayout.Sampler(map);
        assertEquals(0, bronze(bricks, bricks, (x, y, z) -> blocks.at(x, y, z) != null), "of " + bricks.size());
    }
}
