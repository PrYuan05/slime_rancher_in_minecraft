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
        int r = 8 * d;
        int w = RING_WIDTH[d];
        int dx = 2 * gx + 1 - 2 * r;
        int dy = 2 * gy + 1 - 2 * r;
        int q = dx * dx + dy * dy;
        int ri = 2 * (r - w);
        int ro = 2 * r;
        return q >= ri * ri && q < ro * ro;
    }

    /** The cells {cx, cy} the ring passes through, in cell-index order (row by row from the bottom-left). */
    public static List<int[]> cells(int d) {
        List<int[]> out = new ArrayList<>();
        for (int cy = 0; cy < d; cy++) {
            for (int cx = 0; cx < d; cx++) {
                if (cellHasBrass(d, cx, cy)) {
                    out.add(new int[] {cx, cy});
                }
            }
        }
        return out;
    }

    private static boolean cellHasBrass(int d, int cx, int cy) {
        for (int v = 0; v < 16; v++) {
            for (int u = 0; u < 16; u++) {
                if (inRing(d, cx * 16 + u, cy * 16 + v)) {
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
     * How many blocks across the tower or column through wall cell (x, z) is: walk from (x, z) along (dx, dz) to get a
     * chord, then measure the line through the chord's middle at right angles to it. For a round or square outline
     * that line is a diameter. If it runs on past {@link #MAX_DIAMETER} (the tower leans on a wall) the chord is used.
     */
    public static int measureDiameter(Cells cells, int x, int z, int dx, int dz) {
        int n = 0;
        while (n <= MAX_DIAMETER && cells.wall(x + n * dx, z + n * dz)) {
            n++;
        }
        if (n == 0) {
            return 0;
        }
        int mx = x + (n - 1) / 2 * dx;
        int mz = z + (n - 1) / 2 * dz;
        int px = dz, pz = dx;          // at right angles
        int a = 0;
        while (a <= MAX_DIAMETER && cells.wall(mx + (a + 1) * px, mz + (a + 1) * pz)) {
            a++;
        }
        int b = 0;
        while (b <= MAX_DIAMETER && cells.wall(mx - (b + 1) * px, mz - (b + 1) * pz)) {
            b++;
        }
        int across = 1 + a + b;
        return across > MAX_DIAMETER ? Math.min(n, MAX_DIAMETER) : across;
    }

    /** The cell index of (cx, cy), or -1 if the ring does not pass through that cell. */
    public static int cellIndex(int d, int cx, int cy) {
        List<int[]> cs = cells(d);
        for (int i = 0; i < cs.size(); i++) {
            if (cs.get(i)[0] == cx && cs.get(i)[1] == cy) {
                return i;
            }
        }
        return -1;
    }
}
