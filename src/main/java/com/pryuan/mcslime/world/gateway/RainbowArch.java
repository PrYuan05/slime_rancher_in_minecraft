package com.pryuan.mcslime.world.gateway;

import java.util.ArrayList;
import java.util.List;

/**
 * The Grey Labyrinth gateway's portal frame (SR2 7:40:36, t=27636, Strand side: a free-standing stone frame in the dark
 * cave, two square pale pillars, a thick dark lintel overhanging them on curved brackets, capsule lamps hanging from
 * it on chains, the prism curtain filling an opening with its corners cut; 9:10:14, t=33014, Ember side: the same
 * curtain in a stepped opening, capsule lamps on chains either side). Pure geometry, so the labyrinth's own gate back
 * out can share it. (Named for the rainbow arch it replaced: the curtain is still the rainbow veil block until the
 * prism curtain block lands.)
 *
 * <p>Local frame: {@code a} across the gate, {@code h} up from its foot (the level the portal pads lie on, the floor
 * one under it), {@code d} along its facing (positive toward the hall in front, where the traveller comes from). The
 * opening is 5 wide and 8 high with its four corners cut (3 wide at the top and foot rows); the pillars stand 3 deep
 * either side; the lintel 9 wide, 5 deep and 2 high lies across their heads, its overhang on stair brackets; lamps hang
 * on chains under it, two in front and two behind. The curtain fills the opening, the 3 x 3 portal is the floor it
 * stands in: stepping into the curtain is stepping onto the portal. Nothing behind it: the gate stands clear of the
 * hall's walls.
 */
public final class RainbowArch {
    /**
     * MAIN: the pillars and the opening's cut corners (pale); RING: the lintel (dark); CORBEL: its brackets (dark
     * stairs, upside down); CHAIN / HANG: the lamps' chains and the lamps; PAVE / PAVE_EDGE: the plinth's paving and
     * its darker border (one under the foot). RING_STAIR, CAP_SLAB, KEY and LAMP are the old arch's, no longer used.
     */
    public enum Part { MAIN, RING, RING_STAIR, CAP_SLAB, KEY, LAMP, HANG, VEIL, PAD, CLEAR, PAVE, PAVE_EDGE, CORBEL, CHAIN }

    /**
     * One cell: local position, what goes there and {@code n}: the veil's row (0 at the foot), or a stair's facing
     * along {@code a} (+1 / -1: the side its full back is on).
     */
    public record Cell(int a, int h, int d, Part part, int n) {}

    /**
     * The opening's half width and height; the pillars' {@code a}; the lintel's lowest level and half span (one past
     * the pillars: the gate is 9 wide over all, the pillars 7, so it still fits the Starlight hall); the plinth's half
     * width.
     */
    public static final int HALF_OPEN = 2, OPEN_H = 8, PILLAR_A = HALF_OPEN + 1, LINTEL_H = OPEN_H + 1, SPAN = PILLAR_A + 1,
            PLINTH_A = SPAN;
    /** The lintel's top (the gate's top), the pads' and the sheet's plane. */
    public static final int CROWN_H = LINTEL_H + 1, TOP_H = CROWN_H, PAD_D = 0, FACE_D = 0;
    /** The veil's rows: the opening's height. */
    public static final int VEIL_ROWS = OPEN_H;
    /** The ground the gate takes, clear of rock (the hall round it is the builder's): a +-PILLAR_A, d -2..3; its plinth a +-PLINTH_A. */
    public static final int REACH_D = 2;

    private static final List<Cell> CELLS = build();

    private RainbowArch() {}

    public static List<Cell> cells() {
        return CELLS;
    }

    /** The opening's half width at height {@code h}: 1 on the foot and top rows (the cut corners), 2 between, -1 outside. */
    static int halfWidth(int h) {
        if (h < 1 || h > OPEN_H) return -1;
        return h == 1 || h == OPEN_H ? HALF_OPEN - 1 : HALF_OPEN;
    }

    /**
     * The opening's walk-through, the 3 x 3 pads' columns: the veil there lets you through (onto the portal); the
     * opening's outer columns are a thin wall.
     */
    public static boolean walkThrough(int a, int h) {
        return Math.abs(a) <= 1 && h >= 1;
    }

    /** Is (a, h) in the opening: 3 wide on the foot and top rows, 5 between. */
    public static boolean open(int a, int h) {
        return Math.abs(a) <= halfWidth(h);
    }

    private static List<Cell> build() {
        List<Cell> out = new ArrayList<>();
        // the gate's own room, kept clear (listed first: the pieces placed after it win)
        // (out to the pillars only: the lintel's overhang, its brackets and outer lamps may sit in the hall's rock)
        for (int d = -REACH_D; d <= REACH_D + 1; d++) for (int a = -PILLAR_A; a <= PILLAR_A; a++) for (int h = 0; h <= TOP_H; h++)
            out.add(new Cell(a, h, d, Part.CLEAR, 0));
        // the plinth's paving, a darker border round it, one under the foot
        for (int d = -REACH_D; d <= REACH_D + 1; d++) for (int a = -PLINTH_A; a <= PLINTH_A; a++)
            out.add(new Cell(a, -1, d, Math.abs(a) == PLINTH_A || d == -REACH_D || d == REACH_D + 1 ? Part.PAVE_EDGE : Part.PAVE, 0));
        for (int s : new int[]{-1, 1}) {
            for (int d = -1; d <= 1; d++) for (int h = 0; h <= OPEN_H; h++) out.add(new Cell(s * PILLAR_A, h, d, Part.MAIN, 0));   // the pillar
            for (int h = 0; h <= OPEN_H; h++) if (!open(s * HALF_OPEN, h)) out.add(new Cell(s * HALF_OPEN, h, FACE_D, Part.MAIN, 0));   // the cut corners, the foot
            for (int d = -1; d <= 1; d++) out.add(new Cell(s * SPAN, OPEN_H, d, Part.CORBEL, -s));            // brackets under the overhang
            for (int d : new int[]{-REACH_D, REACH_D}) {                                                      // lamps on chains, in front and behind
                for (int h = OPEN_H - 1; h <= OPEN_H; h++) out.add(new Cell(s * PILLAR_A, h, d, Part.CHAIN, 0));
                out.add(new Cell(s * PILLAR_A, OPEN_H - 2, d, Part.HANG, 0));
                out.add(new Cell(s * SPAN, OPEN_H, d, Part.CHAIN, 0));
                out.add(new Cell(s * SPAN, OPEN_H - 1, d, Part.HANG, 0));
            }
        }
        for (int h = LINTEL_H; h <= CROWN_H; h++) for (int d = -REACH_D; d <= REACH_D; d++) for (int a = -SPAN; a <= SPAN; a++)
            out.add(new Cell(a, h, d, Part.RING, 0));                                                          // the lintel
        for (int a = -HALF_OPEN; a <= HALF_OPEN; a++) for (int h = 1; h <= OPEN_H; h++)
            if (open(a, h)) out.add(new Cell(a, h, FACE_D, Part.VEIL, h - 1));
        for (int a = -1; a <= 1; a++) for (int d = PAD_D - 1; d <= PAD_D + 1; d++) out.add(new Cell(a, 0, d, Part.PAD, 0));
        return List.copyOf(out);
    }

    /**
     * World offset of a local cell for an arch facing ({@code fx}, {@code fz}) (a unit along x or z): {x, y, z}
     * relative to the arch's foot centre.
     */
    public static int[] offset(Cell c, int fx, int fz) {
        int ax = -fz, az = fx;   // across: the facing turned a quarter
        return new int[]{c.a() * ax + c.d() * fx, c.h(), c.a() * az + c.d() * fz};
    }

    /** World direction of a stair whose back is on side {@code n} (+1 / -1 along a), for an arch facing ({@code fx, fz}). */
    public static String stairFacing(int n, int fx, int fz) {
        int x = -fz * n, z = fx * n;
        return x > 0 ? "east" : x < 0 ? "west" : z > 0 ? "south" : "north";
    }

    /** The veil's axis ("x" or "z"): the axis the arch spans, across its facing. */
    public static String veilAxis(int fx, int fz) {
        return fx != 0 ? "z" : "x";
    }
}
