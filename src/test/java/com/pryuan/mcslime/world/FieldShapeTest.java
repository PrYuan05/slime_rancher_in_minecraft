package com.pryuan.mcslime.world;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

/** Wild tilled fields (user 2026-12-19: 「耕田太方正了要隨機外拓變不是方形的」): one piece, rarely a plain rectangle. */
class FieldShapeTest {
    @Test
    void fieldsAreOnePieceAndMostlyNotRectangles() {
        int rectangles = 0, runs = 0;
        for (long seed = 0; seed < 600; seed++) {
            RandomSource rng = RandomSource.create(seed);
            int w = 3 + (int) (seed % 3), d = 3 + (int) (seed / 3 % 2);
            List<int[]> cells = FieldShape.grow(rng, w, d, (x, z) -> true);
            Set<Long> set = new HashSet<>();
            int minX = 99, maxX = -99, minZ = 99, maxZ = -99;
            for (int[] c : cells) {
                set.add(((long) c[0] << 32) | (c[1] & 0xFFFFFFFFL));
                minX = Math.min(minX, c[0]); maxX = Math.max(maxX, c[0]);
                minZ = Math.min(minZ, c[1]); maxZ = Math.max(maxZ, c[1]);
            }
            assertTrue(cells.size() >= w * d - 4, "field shrank: seed " + seed);
            assertTrue(connected(set), "field in pieces: seed " + seed);
            if (set.size() == (maxX - minX + 1) * (maxZ - minZ + 1)) rectangles++;
            runs++;
        }
        assertTrue(rectangles * 10 < runs, "too many plain rectangles: " + rectangles + "/" + runs);
    }

    @Test
    void refusedCellsAreNeverTilled() {
        for (long seed = 0; seed < 200; seed++) {
            for (int[] c : FieldShape.grow(RandomSource.create(seed), 4, 3, (x, z) -> x >= 0 && z < 4))
                assertTrue(c[0] >= 0 && c[1] < 4, "grew onto a refused cell: seed " + seed);
        }
    }

    private static boolean connected(Set<Long> set) {
        if (set.isEmpty()) return false;
        Set<Long> seen = new HashSet<>();
        ArrayDeque<Long> q = new ArrayDeque<>();
        long first = set.iterator().next();
        q.add(first);
        seen.add(first);
        while (!q.isEmpty()) {
            long k = q.poll();
            int x = (int) (k >> 32), z = (int) k;
            for (int[] s : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                long n = ((long) (x + s[0]) << 32) | ((z + s[1]) & 0xFFFFFFFFL);
                if (set.contains(n) && seen.add(n)) q.add(n);
            }
        }
        return seen.size() == set.size();
    }
}
