package com.pryuan.mcslime.client.model;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Whether a gilded labyrinth brick lies in a long strip. Only strips are bronze (the user, 2026-12-29); one by itself, a pillar's belt, a keystone, one
 * of those scattered over the old great wall and a whole wall or tower of them are drawn as stone. Read from the blocks round it each time, so old
 * worlds need no change.
 *
 * <p>A strip is a straight row of at least {@link #ROW}, or a line with corners in it, like the ring in a ruin's dais or a door's frame, of at least
 * {@link #LINE}. A row is at most {@link #WIDE} wide on average on each side that one can see, and one layer further in: the Sky zone's two towers of
 * gilded bricks have long rows too, but wide ones. In a line every brick meets at most two others, side by side or corner to corner. Both lengths are
 * long enough that chance hardly makes one: near the breach of the old great wall up to a third of the bricks were gilded.
 */
final class BronzeStrip {
    static final int ROW = 7, LINE = 12, WIDE = 3;
    /** The furthest brick asked for lies this many blocks away. */
    static final int REACH = LINE;
    /** How far to each side a row's width is measured: enough to tell a wide one. */
    private static final int BESIDE = 5;
    private static final int[][] SIDES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

    @FunctionalInterface
    interface Bricks {
        boolean at(int x, int y, int z);
    }

    private BronzeStrip() {}

    /** @param covers whether a block hides the side of the one beside it */
    static boolean has(Bricks bricks, Bricks covers, int x, int y, int z) {
        int[] brick = {x, y, z};
        return row(bricks, covers, brick) || line(bricks, covers, brick);
    }

    /** Whether the brick is in a long row, and no side that one can see of it belongs to something wide. A brick that is hidden all round is in none. */
    private static boolean row(Bricks bricks, Bricks covers, int[] c) {
        int longest = 0;
        for (int s = 0; s < 6; s++) {
            int[] out = SIDES[s];
            if (covers.at(c[0] + out[0], c[1] + out[1], c[2] + out[2])) continue;
            int a = (s / 2 + 1) % 3, b = (s / 2 + 2) % 3, n = Math.max(narrow(bricks, c, out, a, b), narrow(bricks, c, out, b, a));
            if (n == 0) return false;
            longest = Math.max(longest, n);
        }
        return longest >= ROW;
    }

    /** The length of the row through the brick along axis {@code a}, seen from the side {@code out}; 0 if it is wide along {@code b}, there or behind. */
    private static int narrow(Bricks bricks, int[] c, int[] out, int a, int b) {
        int back = run(bricks, c, a, -1, REACH), n = back + 1 + run(bricks, c, a, 1, REACH);
        for (int in = 0; in < 2; in++) {
            int wide = 0;
            for (int i = 0; i < n; i++) {
                int[] at = {c[0] - in * out[0], c[1] - in * out[1], c[2] - in * out[2]};
                at[a] += i - back;
                if (bricks.at(at[0], at[1], at[2])) wide += 1 + run(bricks, at, b, -1, BESIDE) + run(bricks, at, b, 1, BESIDE);
                if (wide > WIDE * n) return 0;
            }
        }
        return n;
    }

    /** How many bricks follow this one without a gap along the axis, {@code most} at the most. */
    private static int run(Bricks bricks, int[] c, int axis, int way, int most) {
        int[] at = c.clone();
        for (int n = 0; n < most; n++) {
            at[axis] += way;
            if (!bricks.at(at[0], at[1], at[2])) return n;
        }
        return most;
    }

    /** Whether the brick is in a long line of bricks that can be seen. */
    private static boolean line(Bricks bricks, Bricks covers, int[] start) {
        List<int[]> ways = joined(bricks, start);
        if (ways.size() > 2 || hidden(covers, start)) return false;
        int n = 1;
        for (int[] first : ways) {
            int[] before = start, here = first;
            while (n < LINE && here != null) {
                if (Arrays.equals(here, start)) return false;           // a small closed ring
                List<int[]> on = joined(bricks, here);
                if (on.size() > 2 || hidden(covers, here)) break;
                n++;
                int[] next = null;
                for (int[] k : on) if (!Arrays.equals(k, before)) next = k;
                before = here;
                here = next;
            }
        }
        return n >= LINE;
    }

    private static boolean hidden(Bricks covers, int[] c) {
        for (int[] s : SIDES) if (!covers.at(c[0] + s[0], c[1] + s[1], c[2] + s[2])) return false;
        return true;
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
