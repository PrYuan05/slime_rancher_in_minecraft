package com.pryuan.mcslime.world.gateway;

import java.util.ArrayList;
import java.util.List;

/**
 * The Grey Labyrinth gateway arch (SR2: behind the beam door, a heavy stone gateway whose opening swirls with a
 * rainbow; walk into it and you are in the labyrinth). Pure geometry, so the labyrinth's own arch back out can share it.
 *
 * <p>Local frame: {@code a} across the arch, {@code h} up from its foot (the level the portal pads lie on), {@code d}
 * along its facing (positive toward the room in front, where the traveller comes from). The gateway is 3 deep: two
 * square pillars 3 x 1 x 5, an arch-head band and a lintel over them, overhanging a block each side with a lantern hung
 * under each front corner, and a keystone crest; a backing wall stands right behind. The opening is 3 wide and 4 tall,
 * the rainbow sheet across its mouth; the 3 x 3 portal is the gateway's floor, so stepping through the rainbow is
 * stepping onto the portal, and the portal's beam glows up behind the rainbow. The room in front of it is kept clear.
 */
public final class RainbowArch {
    public enum Part { PLINTH, BACK, PILLAR, BAND, LINTEL, KEY, LANTERN, VEIL, PAD, CLEAR }

    /** One cell: local position, what goes there and, for the veil, its row (0 at the foot). */
    public record Cell(int a, int h, int d, Part part, int row) {}

    public static final int HALF_OPEN = 1, OPEN_HIGH = 4, PILLAR_A = 2, LINTEL_H = 6, PAD_D = 0;

    private static final List<Cell> CELLS = build();

    private RainbowArch() {}

    public static List<Cell> cells() {
        return CELLS;
    }

    private static List<Cell> build() {
        List<Cell> out = new ArrayList<>();
        // the room in front and the gateway's passage, kept clear (listed first: the pieces placed after it win)
        for (int d = 2; d <= 5; d++) for (int a = -3; a <= 3; a++) for (int h = 1; h <= LINTEL_H + 1; h++) out.add(new Cell(a, h, d, Part.CLEAR, 0));
        for (int d = -1; d <= 1; d++) for (int a = -HALF_OPEN; a <= HALF_OPEN; a++) for (int h = 1; h <= OPEN_HIGH; h++) out.add(new Cell(a, h, d, Part.CLEAR, 0));
        for (int a = -3; a <= 3; a++) for (int h = 0; h <= LINTEL_H + 1; h++) out.add(new Cell(a, h, -2, Part.BACK, 0));   // the backing wall
        for (int d = -1; d <= 1; d++) for (int s : new int[]{-1, 1}) {
            for (int a = PILLAR_A; a <= 3; a++) out.add(new Cell(s * a, 0, d, Part.PLINTH, 0));
            for (int h = 1; h <= LINTEL_H - 1; h++) out.add(new Cell(s * PILLAR_A, h, d, Part.PILLAR, 0));
        }
        for (int s : new int[]{-1, 1}) {
            for (int h = 1; h <= LINTEL_H - 2; h++) out.add(new Cell(s * (PILLAR_A + 1), h, 1, Part.CLEAR, 0));
            out.add(new Cell(s * (PILLAR_A + 1), LINTEL_H - 1, 1, Part.LANTERN, 0));
        }
        for (int d = -1; d <= 1; d++) for (int a = -HALF_OPEN; a <= HALF_OPEN; a++) out.add(new Cell(a, OPEN_HIGH + 1, d, Part.BAND, 0));
        for (int d = -1; d <= 1; d++) for (int a = -3; a <= 3; a++)
            out.add(new Cell(a, LINTEL_H, d, Math.abs(a) == 3 && d == 1 ? Part.KEY : Part.LINTEL, 0));
        out.add(new Cell(0, LINTEL_H + 1, 1, Part.KEY, 0));
        out.add(new Cell(0, LINTEL_H + 1, 0, Part.LINTEL, 0));
        for (int a = -HALF_OPEN; a <= HALF_OPEN; a++) for (int h = 1; h <= OPEN_HIGH; h++) out.add(new Cell(a, h, 1, Part.VEIL, h - 1));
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

    /** The veil's axis ("x" or "z"): the axis the arch spans, across its facing. */
    public static String veilAxis(int fx, int fz) {
        return fx != 0 ? "z" : "x";
    }
}
