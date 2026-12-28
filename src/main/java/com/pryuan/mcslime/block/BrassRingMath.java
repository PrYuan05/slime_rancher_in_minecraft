package com.pryuan.mcslime.block;

import java.util.ArrayList;
import java.util.List;

/**
 * The pixel circle behind {@link LabyrinthBrassRingBlock}, with no Minecraft classes so tests can load it.
 * docs/art_spec_v7/labyrinth_brass/paint_brass_frame.py ({@code in_ring}, {@code ring_cells}) uses the same formula.
 */
public final class BrassRingMath {
    private BrassRingMath() {}

    /** Ring width in px by diameter (index = diameter). */
    public static final int[] RING_WIDTH = {0, 0, 4, 4, 5, 6, 7, 8, 8, 9, 0, 10, 0, 11, 0, 12, 0, 14};
    /** The diameters that have a block (paint_brass_frame.py {@code RING_W}); from {@link #CREST} up the frame is the
     * crest kind (raised rims, bead band, rivets). */
    public static final int[] SIZES = {2, 3, 4, 5, 6, 7, 8, 9, 11, 13, 15, 17};
    /** Another width of a size, {diameter, width}: d7w14 is the arch round the Fire River's door (sheet 104). */
    public static final int[][] WIDE = {{7, 14}};
    public static final int MAX_DIAMETER = 17;
    public static final int CREST = 6;

    /** Ring position across its width: 0 = outermost pixel row .. width-1 = innermost. */
    public static int band(int d, int gx, int gy) {
        double r = 8 * d;
        double dx = gx + 0.5 - r;
        double dy = gy + 0.5 - r;
        int k = (int) (r - Math.sqrt(dx * dx + dy * dy));
        return Math.max(0, Math.min(RING_WIDTH[d] - 1, k));
    }

    /** How far the brass stands out from the wall at a ring pixel, in px (paint_brass_frame.py {@code relief}). */
    public static int depth(int d, int gx, int gy) {
        if (d < CREST) {
            return 4;
        }
        int w = RING_WIDTH[d];
        int rim = w >= 12 ? 3 : 2;       // raised outer rim rows (paint_brass_frame.py crest_rows)
        int lip = w >= 12 ? 2 : 1;       // raised inner lip rows
        int k = band(d, gx, gy);
        if (k == 0 || k == w - 1) {
            return 3;
        }
        if (k <= rim || k >= w - 1 - lip) {
            return 5;
        }
        return 4;
    }

    /** Whether pixel (gx, gy) of a ring {@code d} blocks across (0..16d-1, origin bottom-left) is brass. */
    public static boolean inRing(int d, int gx, int gy) {
        return inRing(d, RING_WIDTH[d], gx, gy);
    }

    /** The same for a frame {@code w} px wide. */
    public static boolean inRing(int d, int w, int gx, int gy) {
        int r = 8 * d;
        int dx = 2 * gx + 1 - 2 * r;
        int dy = 2 * gy + 1 - 2 * r;
        int q = dx * dx + dy * dy;
        int ri = 2 * (r - w);
        int ro = 2 * r;
        return q >= ri * ri && q < ro * ro;
    }

    /** The cells {cx, cy} the ring passes through, in cell-index order (row by row from the bottom-left). */
    public static List<int[]> cells(int d) {
        return cells(d, RING_WIDTH[d]);
    }

    /** The same for a frame {@code w} px wide. */
    public static List<int[]> cells(int d, int w) {
        List<int[]> out = new ArrayList<>();
        for (int cy = 0; cy < d; cy++) {
            for (int cx = 0; cx < d; cx++) {
                if (cellHasBrass(d, w, cx, cy)) {
                    out.add(new int[] {cx, cy});
                }
            }
        }
        return out;
    }

    /** Which way a straight leg hugs its cells' side ({@link LabyrinthBrassBandBlock#TURN}) if it goes on from cell (cx, cy) in that direction; -1 where the ring does not run along the side. */
    public static int legTurn(int d, int cx, int cy, int right, int up) {
        if (d % 2 == 0) return -1;
        if (right == 0 && cy == d / 2) return cx == 0 ? 1 : cx == d - 1 ? 3 : -1;
        if (up == 0 && cx == d / 2) return cy == 0 ? 0 : cy == d - 1 ? 2 : -1;
        return -1;
    }

    private static boolean cellHasBrass(int d, int w, int cx, int cy) {
        for (int v = 0; v < 16; v++) {
            for (int u = 0; u < 16; u++) {
                if (inRing(d, w, cx * 16 + u, cy * 16 + v)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A wall test on a horizontal grid (x, z), for {@link #measureDiameter}. */
    @FunctionalInterface
    public interface Cells {
        boolean wall(int x, int z);
    }

    /**
     * The width of a brass hoop round something {@code diameter} blocks across: the frame width of the largest ring
     * size not wider than it (d2's at least), so a hoop and a crest ring of the same diameter are equally wide
     * (paint_brass_frame.py band widths).
     */
    public static int hoopWidth(int diameter) {
        int best = SIZES[0];
        for (int s : SIZES) {
            if (s <= diameter) {
                best = s;
            }
        }
        return RING_WIDTH[best];
    }

    /**
     * How many blocks across the tower or column through wall cell (x, z) is, the same from every cell of its outline
     * (so a hoop is one width all the way round, with no steps where it turns a corner): walk from (x, z) along (dx, dz)
     * for a chord; from that chord's middle, walk the line at right angles; from that line's middle, walk along (dx, dz)
     * again. Both of the last two lines cross the middle of a round, square or pilastered outline, and the wider is the
     * diameter. A line that runs on past {@link #MAX_DIAMETER} (the tower leans on a wall) does not count.
     */
    public static int measureDiameter(Cells cells, int x, int z, int dx, int dz) {
        int[] c1 = chord(cells, x, z, dx, dz);
        if (c1[0] == 0) {
            return 0;
        }
        int[] c2 = chord(cells, c1[1], c1[2], dz, dx);
        int[] c3 = chord(cells, c2[1], c2[2], dx, dz);
        int best = 0;
        for (int[] c : new int[][] {c1, c2, c3}) {
            if (c[0] <= MAX_DIAMETER) {
                best = Math.max(best, c[0]);
            }
        }
        return best == 0 ? MAX_DIAMETER : best;
    }

    /** The wall line through (x, z) along ±(dx, dz): {length, middle x, middle z}; length 0 if (x, z) is not wall. */
    private static int[] chord(Cells cells, int x, int z, int dx, int dz) {
        if (!cells.wall(x, z)) {
            return new int[] {0, x, z};
        }
        int a = 0;
        while (a <= MAX_DIAMETER && cells.wall(x + (a + 1) * dx, z + (a + 1) * dz)) {
            a++;
        }
        int b = 0;
        while (b <= MAX_DIAMETER && cells.wall(x - (b + 1) * dx, z - (b + 1) * dz)) {
            b++;
        }
        int n = 1 + a + b;
        int off = (a - b) / 2;      // the middle cell (rounded toward x, z)
        return new int[] {n, x + off * dx, z + off * dz};
    }

    /** The cell index of (cx, cy), or -1 if the ring does not pass through that cell. */
    public static int cellIndex(int d, int cx, int cy) {
        return cellIndex(cells(d), cx, cy);
    }

    /** The number of (cx, cy) among those cells, or -1. */
    static int cellIndex(List<int[]> cs, int cx, int cy) {
        for (int i = 0; i < cs.size(); i++) {
            if (cs.get(i)[0] == cx && cs.get(i)[1] == cy) {
                return i;
            }
        }
        return -1;
    }
}
