package com.pryuan.mcslime.world.gateway;

import java.util.ArrayList;
import java.util.List;

/**
 * The Grey Labyrinth gateway (SR2, 7:40 of the walkthrough: past the beam door, in a wide dark cave hall, a stone
 * walkway leads to a free-standing stone gate whose whole opening swirls with a rainbow, a great glow behind it; walk
 * into it and you are in the labyrinth). Pure geometry, so the labyrinth's own gate back out can share it.
 *
 * <p>Local frame: {@code a} across the gate, {@code h} up from its foot (the level the portal pads lie on, the floor
 * one under it), {@code d} along its facing (positive toward the hall in front, where the traveller comes from). A
 * free-standing frame one block deep on a paved plinth: two slim pillars, a tall opening 5 wide and 7 high with its
 * top corners rounded, a lintel 7 wide and 3 deep across their heads with a carved keystone on its face, a cap
 * overhanging it front and back and a raised crown on that; lanterns hang under the lintel either side of each
 * pillar and stand before the pillars' feet. The rainbow sheet fills the whole opening, the 3 x 3 portal is the floor it stands in: stepping into the
 * rainbow is stepping onto the portal. Nothing behind it: the gate stands clear of the hall's walls.
 */
public final class RainbowArch {
    /**
     * MAIN: the pillars, the cap's middle; RING: the lintel (a touch darker); KEY: the keystone (front face only);
     * PAVE / PAVE_EDGE: the plinth's paving and its darker border (one under the foot); HANG / LAMP: hanging and
     * standing lanterns.
     */
    public enum Part { MAIN, RING, RING_STAIR, CAP_SLAB, KEY, LAMP, HANG, VEIL, PAD, CLEAR, PAVE, PAVE_EDGE }

    /**
     * One cell: local position, what goes there and {@code n}: the veil's row (0 at the foot), or a stair's facing
     * along {@code a} (+1 / -1: the side its full back is on).
     */
    public record Cell(int a, int h, int d, Part part, int n) {}

    /**
     * The opening's half width and height; the pillars' {@code a}; the lintel's level and half span (flush with the
     * pillars: the gate stays 7 wide, so it fits the Starlight hall); the plinth's half width.
     */
    public static final int HALF_OPEN = 2, OPEN_H = 7, PILLAR_A = HALF_OPEN + 1, LINTEL_H = OPEN_H + 1, SPAN = PILLAR_A,
            PLINTH_A = SPAN + 1;
    /** The keystone's level (the lintel's), the gate's top (the crown), the pads' and the sheet's plane. */
    public static final int CROWN_H = LINTEL_H, TOP_H = LINTEL_H + 2, PAD_D = 0, FACE_D = 0;
    /** The veil's rows: the opening's height. */
    public static final int VEIL_ROWS = OPEN_H;
    /** The ground the gate takes, clear of rock (the hall round it is the builder's): a +-SPAN, d -2..3; its plinth a +-PLINTH_A. */
    public static final int REACH_D = 2;

    private static final List<Cell> CELLS = build();

    private RainbowArch() {}

    public static List<Cell> cells() {
        return CELLS;
    }

    /** The opening's half width at height {@code h}: 2 up to 6, then 1 (the rounded corners), -1 outside. */
    static int halfWidth(int h) {
        if (h < 1 || h > OPEN_H) return -1;
        return h < OPEN_H ? HALF_OPEN : HALF_OPEN - 1;
    }

    /**
     * The opening's walk-through, the 3 x 3 pads' columns: the veil there lets you through (onto the portal); the
     * opening's outer columns, the pads' row beside them and the curtain past the frame are a thin wall.
     */
    public static boolean walkThrough(int a, int h) {
        return Math.abs(a) <= 1 && h >= 1;
    }

    /** Is (a, h) in the opening: 5 wide and 6 high, then 3 at the top. */
    public static boolean open(int a, int h) {
        return Math.abs(a) <= halfWidth(h);
    }

    private static List<Cell> build() {
        List<Cell> out = new ArrayList<>();
        // the gate's own room, kept clear (listed first: the pieces placed after it win)
        for (int d = -REACH_D; d <= REACH_D + 1; d++) for (int a = -SPAN; a <= SPAN; a++) for (int h = 0; h <= TOP_H; h++)
            out.add(new Cell(a, h, d, Part.CLEAR, 0));
        // the plinth's paving, a darker border round it, one under the foot
        for (int d = -REACH_D; d <= REACH_D + 1; d++) for (int a = -PLINTH_A; a <= PLINTH_A; a++)
            out.add(new Cell(a, -1, d, Math.abs(a) == PLINTH_A || d == -REACH_D || d == REACH_D + 1 ? Part.PAVE_EDGE : Part.PAVE, 0));
        for (int s : new int[]{-1, 1}) {
            for (int d = -1; d <= 1; d++) out.add(new Cell(s * PILLAR_A, 0, d, Part.MAIN, 0));               // the pillar's foot
            for (int h = 1; h <= OPEN_H; h++) out.add(new Cell(s * PILLAR_A, h, FACE_D, Part.MAIN, 0));     // the pillar
            out.add(new Cell(s * HALF_OPEN, OPEN_H, FACE_D, Part.RING_STAIR, s));                          // a rounded corner
            out.add(new Cell(s * SPAN, OPEN_H, -1, Part.HANG, 0));                                           // lanterns under the lintel's ends
            out.add(new Cell(s * SPAN, OPEN_H, 1, Part.HANG, 0));
            out.add(new Cell(s * PILLAR_A, 0, REACH_D, Part.LAMP, 0));                                       // and before the pillar's foot
        }
        for (int d = -1; d <= 1; d++) for (int a = -SPAN; a <= SPAN; a++)                                     // the lintel
            out.add(new Cell(a, LINTEL_H, d, a == 0 && d == 1 ? Part.KEY : Part.RING, 0));
        for (int d = -REACH_D; d <= REACH_D; d++) for (int a = -SPAN; a <= SPAN; a++)                         // its overhanging cap
            out.add(new Cell(a, LINTEL_H + 1, d, Math.abs(a) <= 2 && Math.abs(d) <= 1 ? Part.MAIN : Part.CAP_SLAB, 0));
        for (int a = -1; a <= 1; a++) out.add(new Cell(a, TOP_H, 0, Part.CAP_SLAB, 0));                     // the crown
        for (int a = -HALF_OPEN; a <= HALF_OPEN; a++) for (int h = 1; h <= OPEN_H; h++)
            if (open(a, h)) out.add(new Cell(a, h, FACE_D, Part.VEIL, h - 1));
        for (int s : new int[]{-1, 1}) out.add(new Cell(s * HALF_OPEN, 0, FACE_D, Part.VEIL, 0));         // and the pads' row, down to the paving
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
