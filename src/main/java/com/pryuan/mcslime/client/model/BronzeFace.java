package com.pryuan.mcslime.client.model;

import java.util.ArrayList;
import java.util.List;

/**
 * One face of a bronze block, cut into rectangles by what is painted there: the quiet surface, and a lit edge that runs only along the outline of the
 * whole piece of metal, never between two blocks of it. The same sum as {@code face()} in docs/art_spec_v7/labyrinth/bronze_set/bronze_block.py, which
 * drew the pictures the user chose from; no Minecraft classes, so tests can load it.
 */
final class BronzeFace {
    /** What a rectangle shows: the surface; the outermost row under open air, which shines here and there; the lit edge; its fall to the surface. */
    enum Tone { SURFACE, UPPER, LIGHT, MID }

    /** Pixels {@code x0..x1}, {@code y0..y1} of the face's picture: x to the viewer's right, y down. */
    record Rect(Tone tone, int x0, int y0, int x1, int y1) {}

    /** A mask covers the face and the eight round it, a row of {@link #SIDE} pixels after the other. */
    static final int SIDE = 48;
    private static final int REACH = 3;
    /** How far a pixel is from an open one that lies so many beside it and below it: 0 the lit edge, 1 its fall, else neither. */
    private static final int[][] NEAR = new int[2 * REACH + 1][2 * REACH + 1];

    static {
        for (int dy = -REACH; dy <= REACH; dy++) {
            for (int dx = -REACH; dx <= REACH; dx++) {
                int x = Math.abs(dx), y = Math.abs(dy);
                double d = x == 0 || y == 0 ? Math.max(x, y) - 1 : Math.hypot(x, y) - 1.25 + (x == y ? 0.25 : 0);
                NEAR[dy + REACH][dx + REACH] = x + y == 0 ? 9 : (int) Math.floor(d + 0.01);
            }
        }
    }

    private BronzeFace() {}

    static int at(int x, int y) { return (y + 16) * SIDE + x + 16; }

    /**
     * @param here   the pixels of the face that this block draws, 16 x 16
     * @param cover  where the same metal goes on in the face's plane, or stands before it
     * @param beside the same, and where it goes on one block further back: a round wall is a flight of such steps, and only their upper edges stay lit
     */
    static List<Rect> rects(boolean[] here, boolean[] cover, boolean[] beside) {
        Tone[] tones = new Tone[256];
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                if (here[y * 16 + x]) tones[y * 16 + x] = tone(cover, beside, x, y);
            }
        }
        List<Rect> out = new ArrayList<>();
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                Tone t = tones[y * 16 + x];
                if (t == null) continue;
                int x1 = x + 1, y1 = y + 1;
                while (x1 < 16 && tones[y * 16 + x1] == t) x1++;
                while (y1 < 16 && row(tones, t, x, x1, y1)) y1++;
                for (int j = y; j < y1; j++) for (int i = x; i < x1; i++) tones[j * 16 + i] = null;
                out.add(new Rect(t, x, y, x1, y1));
            }
        }
        return out;
    }

    private static boolean row(Tone[] tones, Tone t, int x0, int x1, int y) {
        for (int x = x0; x < x1; x++) if (tones[y * 16 + x] != t) return false;
        return true;
    }

    private static Tone tone(boolean[] cover, boolean[] beside, int x, int y) {
        int near = 9;
        for (int dy = -REACH; dy <= REACH; dy++) {
            boolean[] metal = dy < 0 ? cover : beside;
            for (int dx = -REACH; dx <= REACH; dx++) {
                int n = NEAR[dy + REACH][dx + REACH];
                if (n < near && !metal[at(x + dx, y + dy)]) near = n;
            }
        }
        return near == 0 ? cover[at(x, y - 1)] ? Tone.LIGHT : Tone.UPPER : near == 1 ? Tone.MID : Tone.SURFACE;
    }

    /** The face of a whole block among whole blocks. Bit {@code (row + 1) * 3 + column + 1} of a mask stands for the block so many rows below and columns beside it. */
    static List<Rect> whole(int cover, int beside) {
        boolean[] here = new boolean[256];
        java.util.Arrays.fill(here, true);
        return rects(here, spread(cover | 1 << 4), spread(beside | cover | 1 << 4));
    }

    private static boolean[] spread(int bits) {
        boolean[] out = new boolean[SIDE * SIDE];
        for (int y = 0; y < SIDE; y++) for (int x = 0; x < SIDE; x++) out[y * SIDE + x] = (bits >> (y / 16 * 3 + x / 16) & 1) != 0;
        return out;
    }
}
