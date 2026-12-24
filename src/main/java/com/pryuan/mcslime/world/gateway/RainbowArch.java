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
 * two sides' frames differ ({@link Style}): the Strand's a 5 x 8 opening between square pillars under a thick lintel
 * standing out past them on brackets, the Ember's a wide 7 x 9 stepped opening in a frame recessed in two layers; lamps
 * hang on chains under the lintel, two in front and two behind. The curtain fills the opening, the 3 x 3 portal is the floor it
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
     * The two sides' frames (coordinator round 2, against the footage):
     * <ul>
     * <li>{@link #STRAND}, SR2 7:40:36 (t=27636): square pale pillars and a thick dark lintel standing out past
     * them on curved brackets; the curtain a tall rounded panel, about 1 : 1.55. Opening 5 x 8, its corners cut;
     * pillars 7 apart over all; the lintel 3 high and 9 wide: only 1 past each pillar, as the rift's hall is 9 wide
     * between the giant wall (RIFT_WALL_Z) and the template's edge (RIFT_SIZE, shared with TerrainKits).</li>
     * <li>{@link #EMBER}, SR2 9:10:14 (t=33014): a wide stepped opening, its four corners stepped in a block (a cross
     * shape), about 1 : 1.3 and some 6 tenths of the frame's width; the frame recessed in two layers toward it. Opening
     * 7 x 9; an inner jamb ring set back one behind the outer frame's face (11 wide, its face toward the traveller,
     * +d), a capping lintel over both.</li>
     * <li>{@link #EMBER_WIDE}, the same frame at 70 % of SR2's size (12 x 14), for the way in from Ember Valley: opening
     * 9 x 11, 13 wide and 14 high over all.</li>
     * <li>{@link #STRAND_WIDE}, the Strand's at 70 % of SR2's size (13 x 14), for the way in from Starlight Strand: opening
     * 7 x 11, round at head and foot, 11 wide between its lintel's ends 15.</li>
     * </ul>
     * Fields: the opening's half width and height, the inner jamb's {@code a} (the opening's edge plus one), the outer
     * frame's {@code a}, the lintel's rows, its overhang past the outer frame, and whether the frame steps back.
     */
    public enum Style {
        STRAND(2, 8, 3, 3, 3, 1, false),
        EMBER(3, 9, 4, 5, 2, 0, true),
        EMBER_WIDE(4, 11, 5, 6, 2, 0, true),
        STRAND_WIDE(3, 11, 4, 5, 2, 2, false);

        public final int halfOpen, openH, jambA, outerA, lintelRows, overhang, lintelH, topH, span, plinthA;
        public final boolean stepped;

        Style(int halfOpen, int openH, int jambA, int outerA, int lintelRows, int overhang, boolean stepped) {
            this.halfOpen = halfOpen;
            this.openH = openH;
            this.jambA = jambA;
            this.outerA = outerA;
            this.lintelRows = lintelRows;
            this.overhang = overhang;
            this.stepped = stepped;
            this.lintelH = openH + 1;
            this.topH = openH + lintelRows;
            this.span = outerA + overhang;
            this.plinthA = Math.max(outerA + 1, span);
        }

        /** The opening's half width at height {@code h}: one less on the foot and top rows (the cut corners), -1 outside. */
        public int halfWidth(int h) {
            if (h < 1 || h > openH) return -1;
            if (this == STRAND_WIDE) return h == openH ? 1 : h == openH - 1 || h == 1 ? 2 : halfOpen;
            return h == 1 || h == openH ? halfOpen - 1 : halfOpen;
        }

        /** Is (a, h) in the opening. */
        public boolean open(int a, int h) {
            return Math.abs(a) <= halfWidth(h);
        }
    }

    /**
     * The Strand frame's measures, kept for the builder's older callers: the opening's half width and height, the
     * pillars' {@code a}, the lintel's lowest level and half span, the plinth's half width.
     */
    public static final int HALF_OPEN = Style.STRAND.halfOpen, OPEN_H = Style.STRAND.openH, PILLAR_A = Style.STRAND.jambA,
            LINTEL_H = Style.STRAND.lintelH, SPAN = Style.STRAND.span, PLINTH_A = Style.STRAND.plinthA;
    /** The gate's top; the pads' and the sheet's plane. */
    public static final int CROWN_H = Style.STRAND.topH, TOP_H = CROWN_H, PAD_D = 0, FACE_D = 0;
    /** The veil's rows: the opening's height. */
    public static final int VEIL_ROWS = OPEN_H;
    /** The ground the gate takes, clear of rock (the hall round it is the builder's): out to its frame, d -2..3. */
    public static final int REACH_D = 2;

    private static final java.util.Map<Style, List<Cell>> CELLS = new java.util.EnumMap<>(Style.class);

    static {
        for (Style s : Style.values()) CELLS.put(s, build(s));
    }

    private RainbowArch() {}

    /** The Strand frame's cells. */
    public static List<Cell> cells() {
        return cells(Style.STRAND);
    }

    public static List<Cell> cells(Style style) {
        return CELLS.get(style);
    }

    /** The opening's half width at height {@code h} (the Strand frame). */
    static int halfWidth(int h) {
        return Style.STRAND.halfWidth(h);
    }

    /**
     * The opening's walk-through, the 3 x 3 pads' columns: the veil there lets you through (onto the portal); the
     * opening's outer columns are a thin wall.
     */
    public static boolean walkThrough(int a, int h) {
        return Math.abs(a) <= 1 && h >= 1;
    }

    /** Is (a, h) in the Strand frame's opening. */
    public static boolean open(int a, int h) {
        return Style.STRAND.open(a, h);
    }

    private static List<Cell> build(Style s) {
        List<Cell> out = new ArrayList<>();
        // the gate's own room, kept clear (listed first: the pieces placed after it win)
        // (out to the frame only: the lintel's overhang, its brackets and outer lamps may sit in the hall's rock)
        for (int d = -REACH_D; d <= REACH_D + 1; d++) for (int a = -s.outerA; a <= s.outerA; a++) for (int h = 0; h <= s.topH; h++)
            out.add(new Cell(a, h, d, Part.CLEAR, 0));
        // the plinth's paving, a darker border round it, one under the foot
        for (int d = -REACH_D; d <= REACH_D + 1; d++) for (int a = -s.plinthA; a <= s.plinthA; a++)
            out.add(new Cell(a, -1, d, Math.abs(a) == s.plinthA || d == -REACH_D || d == REACH_D + 1 ? Part.PAVE_EDGE : Part.PAVE, 0));
        for (int sd : new int[]{-1, 1}) {
            // the jambs: the outer frame 3 deep; on the stepped frame the inner ring is set back a block from the
            // traveller's side (d -1..0)
            for (int a = s.jambA; a <= s.outerA; a++) {
                boolean inner = s.stepped && a < s.outerA;
                for (int d = -1; d <= (inner ? 0 : 1); d++) for (int h = 0; h <= s.openH; h++) out.add(new Cell(sd * a, h, d, Part.MAIN, 0));
            }
            // the cut corners and the sill either side of the pads, in the sheet's plane
            for (int a = 2; a < s.jambA; a++) for (int h = 0; h <= s.openH; h++)
                if (!s.open(sd * a, h)) out.add(new Cell(sd * a, h, FACE_D, Part.MAIN, 0));
            if (!s.stepped) {
                // brackets under the lintel's overhang, past each pillar
                for (int a = s.outerA + 1; a <= s.span; a++) for (int d = -1; d <= 1; d++)
                    out.add(new Cell(sd * a, s.openH, d, Part.CORBEL, -sd));
            }
            // lamps on chains, in front and behind: one at the jamb and one further out, hung from the lintel
            int[] lampA = {s.jambA, s.stepped ? s.outerA : s.outerA + 1};
            for (int d : new int[]{-REACH_D, REACH_D}) for (int k = 0; k < 2; k++) {
                int a = lampA[k], low = s.openH - 2 + k, top = lintelBottom(s, sd * a, d) - 1;
                for (int h = low + 1; h <= top; h++) out.add(new Cell(sd * a, h, d, Part.CHAIN, 0));
                out.add(new Cell(sd * a, low, d, Part.HANG, 0));
            }
        }
        // the lintel: across the head; the stepped frame's lowest row is set back like the inner jambs, its top row caps
        // the whole frame and stands out a block in front and behind (the lamps hang from it)
        for (int h = s.lintelH; h <= s.topH; h++) for (int a = -s.span; a <= s.span; a++) {
            int d0 = -REACH_D, d1 = REACH_D;
            if (s.stepped && h == s.lintelH) {
                d0 = -1;
                d1 = Math.abs(a) < s.outerA ? 0 : 1;
            }
            for (int d = d0; d <= d1; d++) out.add(new Cell(a, h, d, Part.RING, 0));
        }
        for (int a = -s.halfOpen; a <= s.halfOpen; a++) for (int h = 1; h <= s.openH; h++)
            if (s.open(a, h)) out.add(new Cell(a, h, FACE_D, Part.VEIL, h - 1));
        for (int a = -1; a <= 1; a++) for (int d = PAD_D - 1; d <= PAD_D + 1; d++) out.add(new Cell(a, 0, d, Part.PAD, 0));
        return List.copyOf(out);
    }

    /** The lowest lintel level over (a, d): the stepped frame's bottom row reaches only d -1..1 (-1..0 inside the outer frame). */
    private static int lintelBottom(Style s, int a, int d) {
        if (!s.stepped) return s.lintelH;
        boolean low = Math.abs(a) < s.outerA ? d >= -1 && d <= 0 : d >= -1 && d <= 1;
        return low ? s.lintelH : s.lintelH + 1;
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
