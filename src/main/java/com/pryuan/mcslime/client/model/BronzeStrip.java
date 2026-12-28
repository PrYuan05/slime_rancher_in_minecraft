package com.pryuan.mcslime.client.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Whether a gilded labyrinth brick lies in a long strip. Only strips are bronze (the user, 2026-12-29); one by itself, a pillar's belt, a keystone or one
 * of those scattered over the old great wall, is drawn as the stone beside it. Read from the blocks round it each time, so old worlds need no change.
 *
 * <p>A strip is a straight row of at least {@link #ROW}, or a line with corners in it, like the ring in a ruin's dais or a door's frame, of at least
 * {@link #LINE}. In a line every brick meets at most two others, side by side or corner to corner. Both lengths are long enough that chance hardly makes
 * one: near the breach of the old great wall up to a third of the bricks were gilded.
 */
final class BronzeStrip {
    static final int ROW = 7, LINE = 12;
    /** The furthest brick asked for lies this many blocks away. */
    static final int REACH = LINE;
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    @FunctionalInterface
    interface Bricks {
        boolean at(int x, int y, int z);
    }

    private BronzeStrip() {}

    static boolean has(Bricks bricks, int x, int y, int z) {
        for (int a = 0; a < 6; a += 2) {
            if (1 + run(bricks, x, y, z, SIDES[a]) + run(bricks, x, y, z, SIDES[a + 1]) >= ROW) return true;
        }
        return line(bricks, new int[]{x, y, z});
    }

    private static int run(Bricks bricks, int x, int y, int z, int[] way) {
        int n = 0;
        while (n < ROW - 1 && bricks.at(x + (n + 1) * way[0], y + (n + 1) * way[1], z + (n + 1) * way[2])) n++;
        return n;
    }

    private static boolean line(Bricks bricks, int[] start) {
        List<int[]> ways = joined(bricks, start);
        if (ways.size() > 2) return false;
        int n = 1;
        for (int[] first : ways) {
            int[] before = start, here = first;
            while (n < LINE && here != null) {
                if (Arrays.equals(here, start)) return false;           // a small closed ring
                List<int[]> on = joined(bricks, here);
                if (on.size() > 2) break;
                n++;
                int[] next = null;
                for (int[] k : on) if (!Arrays.equals(k, before)) next = k;
                before = here;
                here = next;
            }
        }
        return n >= LINE;
    }

    /** The bricks that this one meets side by side, and those it meets only at an edge. */
    private static List<int[]> joined(Bricks bricks, int[] c) {
        List<int[]> out = new ArrayList<>(3);
        for (int[] s : SIDES) if (bricks.at(c[0] + s[0], c[1] + s[1], c[2] + s[2])) out.add(new int[]{c[0] + s[0], c[1] + s[1], c[2] + s[2]});
        for (int a = 0; a < 4; a++) {
            for (int b = (a / 2 + 1) * 2; b < 6; b++) {
                int[] s = SIDES[a], t = SIDES[b], n = {c[0] + s[0] + t[0], c[1] + s[1] + t[1], c[2] + s[2] + t[2]};
                if (bricks.at(n[0], n[1], n[2]) && !bricks.at(c[0] + s[0], c[1] + s[1], c[2] + s[2]) && !bricks.at(c[0] + t[0], c[1] + t[1], c[2] + t[2])) out.add(n);
            }
        }
        return out;
    }
}
