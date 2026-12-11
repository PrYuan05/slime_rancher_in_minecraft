package com.pryuan.mcslime.world.gateway;

import java.util.ArrayList;
import java.util.List;

/**
 * The Grey Labyrinth gateway arch (SR2: behind the beam door, a stone gateway whose opening swirls with a rainbow;
 * walk into it and you are in the labyrinth). Pure geometry, so the labyrinth's own arch back out can share it.
 *
 * <p>Local frame: {@code a} across the arch, {@code h} up from its foot (the level the portal pads lie on), {@code d}
 * along its facing (positive toward the room in front, where the traveller comes from). A round arch, 3 deep: the
 * opening is 5 wide, straight-sided 3 high, then a stepped semicircle (stairs at the springing and the haunches) to a
 * crown 2 over the springing; a ring of slightly darker stone round the arch head with a carved keystone at its crown,
 * capped by stepped stairs and a slab; two pillars under it on a plinth, a backing wall behind. The rainbow sheet
 * fills the opening's shape at its mouth; the 3 x 3 portal is the gateway's floor, so stepping through the rainbow is
 * stepping onto the portal, and the portal's beam glows up behind it. A lamp stands at each pillar's foot.
 */
public final class RainbowArch {
    /** MAIN: the pillars, plinth and backing wall; RING: the arch head; KEY: the keystone (front face only). */
    public enum Part { MAIN, RING, RING_STAIR, CAP_STAIR, CAP_SLAB, KEY, LAMP, VEIL, PAD, CLEAR }

    /**
     * One cell: local position, what goes there and {@code n}: the veil's row (0 at the foot), or a stair's facing
     * along {@code a} (+1 / -1: the side its full back is on).
     */
    public record Cell(int a, int h, int d, Part part, int n) {}

    public static final int HALF_OPEN = 2, PILLAR_A = 3, CROWN_H = 6, PAD_D = 0, FACE_D = 1;

    private static final List<Cell> CELLS = build();

    private RainbowArch() {}

    public static List<Cell> cells() {
        return CELLS;
    }

    /** Is (a, h) in the opening: 5 wide and 3 high, then 3 wide, then the crown's single cell. */
    public static boolean open(int a, int h) {
        int w = h >= 1 && h <= 3 ? 2 : h == 4 ? 1 : h == 5 ? 0 : -1;
        return Math.abs(a) <= w;
    }

    private static List<Cell> build() {
        List<Cell> out = new ArrayList<>();
        // the room in front, kept clear (listed first: the pieces placed after it win): walking height out to 5,
        // and the arch's full height for 3 in front of it so nothing hides its head
        for (int d = 2; d <= 5; d++) for (int a = -PILLAR_A; a <= PILLAR_A; a++) for (int h = 1; h <= (d <= 4 ? CROWN_H + 1 : 5); h++)
            out.add(new Cell(a, h, d, Part.CLEAR, 0));
        for (int d = -1; d <= 1; d++) for (int a = -HALF_OPEN; a <= HALF_OPEN; a++) for (int h = 1; h <= 5; h++)
            if (open(a, h)) out.add(new Cell(a, h, d, Part.CLEAR, 0));
        for (int a = -PILLAR_A; a <= PILLAR_A; a++) for (int h = 0; h <= CROWN_H + 1; h++) out.add(new Cell(a, h, -2, Part.MAIN, 0));   // backing wall
        for (int d = -1; d <= 1; d++) {
            for (int s : new int[]{-1, 1}) {
                for (int a = 2; a <= PILLAR_A; a++) out.add(new Cell(s * a, 0, d, Part.MAIN, 0));              // plinth
                for (int h = 1; h <= 3; h++) out.add(new Cell(s * PILLAR_A, h, d, Part.MAIN, 0));             // pillar
                out.add(new Cell(s * 2, 4, d, Part.RING_STAIR, s));                                         // springing
                out.add(new Cell(s * 3, 4, d, Part.RING, 0));
                out.add(new Cell(s, 5, d, Part.RING_STAIR, s));                                             // haunch
                out.add(new Cell(s * 2, 5, d, Part.RING, 0));
                out.add(new Cell(s * 3, 5, d, Part.CAP_STAIR, -s));                                         // the cap steps up
                out.add(new Cell(s, 6, d, Part.RING, 0));
                out.add(new Cell(s * 2, 6, d, Part.CAP_STAIR, -s));
                out.add(new Cell(s, 7, d, Part.CAP_STAIR, -s));
            }
            out.add(new Cell(0, CROWN_H, d, d == FACE_D ? Part.KEY : Part.RING, 0));                         // keystone
            out.add(new Cell(0, CROWN_H + 1, d, Part.CAP_SLAB, 0));
        }
        for (int s : new int[]{-1, 1}) out.add(new Cell(s * PILLAR_A, 0, FACE_D + 1, Part.LAMP, 0));   // on the room floor, the pads' level
        for (int a = -HALF_OPEN; a <= HALF_OPEN; a++) for (int h = 1; h <= 5; h++)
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
