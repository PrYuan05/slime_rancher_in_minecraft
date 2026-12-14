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
    public static final int[] RING_WIDTH = {0, 0, 4, 4, 5, 6};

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
