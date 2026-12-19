package com.pryuan.mcslime.world.showcase;

import java.util.ArrayList;
import java.util.List;

/**
 * Where everything of the test showcase ({@code /mcslime showcase}) goes, as offsets (dx, dz) from the plaza centre.
 * Pure Java so the layout can be unit tested: sections never overlap, pens and grids fit their boxes.
 *
 * <pre>
 *                 N (-z): slime pens
 *   W (-x): teleport hub,   [plaza]   E (+x): nature, farm, zone samples
 *           block gallery
 *                 S (+z): buildings (past a path, z >= {@link #BUILD_Z0})
 * </pre>
 */
public final class ShowcaseLayout {
    private ShowcaseLayout() {}

    /** A section's ground rectangle, offsets from the plaza centre, both ends inclusive. */
    public record Box(String name, int x0, int z0, int x1, int z1) {
        public boolean overlaps(Box o) {
            return x0 <= o.x1 && o.x0 <= x1 && z0 <= o.z1 && o.z0 <= z1;
        }

        public boolean contains(int x, int z) {
            return x >= x0 && x <= x1 && z >= z0 && z <= z1;
        }

        public int width() { return x1 - x0 + 1; }

        public int depth() { return z1 - z0 + 1; }
    }

    // ------------------------------------------------------------------ plaza and paths
    public static final int PLAZA_R = 12;
    public static final Box PLAZA = new Box("plaza", -PLAZA_R, -PLAZA_R, PLAZA_R, PLAZA_R);

    // ------------------------------------------------------------------ north: slime pens
    /** Pens per row, outer pen size (glass walls included), pitch along x and z (z leaves a 4-block sign aisle). */
    public static final int PEN_COLS = 6, PEN_SIZE = 9, PEN_PITCH_X = 11, PEN_PITCH_Z = 13;
    /** z of the first row's front (south) wall. */
    public static final int PEN_FRONT_Z0 = -16;
    public static final int PEN_X0 = -(PEN_COLS * PEN_PITCH_X - (PEN_PITCH_X - PEN_SIZE)) / 2;

    /** West wall x of pen {@code i}. */
    public static int penX0(int i) { return PEN_X0 + (i % PEN_COLS) * PEN_PITCH_X; }

    /** Front (south) wall z of pen {@code i}; the pen runs north from it to {@code front - PEN_SIZE + 1}. */
    public static int penFrontZ(int i) { return PEN_FRONT_Z0 - (i / PEN_COLS) * PEN_PITCH_Z; }

    public static Box slimes(int pens) {
        int rows = Math.max(1, (pens + PEN_COLS - 1) / PEN_COLS);
        int back = PEN_FRONT_Z0 - (rows - 1) * PEN_PITCH_Z - PEN_SIZE + 1;
        return new Box("slimes", PEN_X0 - 2, back - 3, PEN_X0 + PEN_COLS * PEN_PITCH_X, -PLAZA_R - 1);
    }

    // ------------------------------------------------------------------ east: nature
    public static final int NATURE_X0 = 36;
    /** Fruit trees: one every 10 blocks along x, sapling at this z, sign 3 south of it. */
    public static final int TREE_Z = -34, TREE_PITCH = 10;
    /** Resource nodes and chicken nests: one every 7 blocks along x. */
    public static final int NEST_Z = -20, NEST_PITCH = 7;
    /** Plant grid: columns along x every 3, rows every 4 from this z. */
    public static final int PLANT_Z0 = -12, PLANT_COLS = 24, CELL_PITCH_X = 3, CELL_PITCH_Z = 4;
    /** Farm: one 6-wide strip per crop; ages 0..3 on farmland from this z, a wild ripe one on coarse dirt 2 further. */
    public static final int FARM_Z0 = 22, FARM_PITCH = 6;
    /** Zone samples (the real zone kits): window half size, pitch, first column x, the two row centres. */
    public static final int KIT_R = 24, KIT_PITCH = 54, KIT_X0 = NATURE_X0 + 96, KIT_COLS = 3;
    public static final int[] KIT_ROW_Z = {-28, 28};

    public static int kitCentreX(int k) { return KIT_X0 + KIT_R + (k % KIT_COLS) * KIT_PITCH; }

    public static int kitCentreZ(int k) { return KIT_ROW_Z[k / KIT_COLS]; }

    public static Box nature() {
        return new Box("nature", NATURE_X0, KIT_ROW_Z[0] - KIT_R - 4, kitCentreX(KIT_COLS - 1) + KIT_R + 4, KIT_ROW_Z[1] + KIT_R + 4);
    }

    // ------------------------------------------------------------------ west: teleport hub, then the block gallery
    public static final int HUB_X1 = -36, HUB_PAD_PITCH_X = 6, HUB_ROW_PITCH = 9, HUB_COLS = 8, HUB_Z0 = -38;

    /** Centre (dx, dz) of hub pad {@code col} in row {@code row}. */
    public static int hubPadX(int col) { return HUB_X1 - 4 - col * HUB_PAD_PITCH_X; }

    public static int hubPadZ(int row) { return HUB_Z0 + 3 + row * HUB_ROW_PITCH; }

    public static Box hub(int rows) {
        return new Box("hub", hubPadX(HUB_COLS - 1) - 4, HUB_Z0 - 2, HUB_X1, Math.max(hubPadZ(rows - 1) + 4, 40));
    }

    public static final int GALLERY_COLS = 26;

    public static int galleryX1(int hubRows) { return hub(hubRows).x0() - 4; }

    /** Block cell {@code i} of the gallery: block at the returned spot, its sign two south of it. */
    public static int[] galleryCell(int hubRows, int i) {
        int x = galleryX1(hubRows) - 2 - (i % GALLERY_COLS) * CELL_PITCH_X;
        int z = HUB_Z0 + (i / GALLERY_COLS) * CELL_PITCH_Z;
        return new int[]{x, z};
    }

    public static Box gallery(int hubRows, int blocks) {
        int rows = Math.max(1, (blocks + GALLERY_COLS - 1) / GALLERY_COLS);
        int x1 = galleryX1(hubRows);
        return new Box("gallery", x1 - 2 - GALLERY_COLS * CELL_PITCH_X, HUB_Z0 - 4, x1, HUB_Z0 + rows * CELL_PITCH_Z + 2);
    }

    // ------------------------------------------------------------------ south: buildings
    public static final int BUILD_Z0 = 70, BUILD_HALF_W = 150, LOT_GAP = 4, LOT_ROW_GAP = 6;

    /** A packed lot: north-west corner offset and footprint. */
    public record Lot(int x0, int z0, int w, int d) {}

    /**
     * Shelf-packs footprints (w, d) left to right in rows no wider than {@code 2 * BUILD_HALF_W}; each row leaves a
     * sign aisle of {@link #LOT_ROW_GAP} to the north of its lots.
     */
    public static List<Lot> packLots(List<int[]> sizes) {
        List<Lot> out = new ArrayList<>();
        int x = -BUILD_HALF_W, z = BUILD_Z0 + LOT_ROW_GAP, rowDepth = 0;
        for (int[] s : sizes) {
            int w = s[0], d = s[1];
            if (x > -BUILD_HALF_W && x + w > BUILD_HALF_W) {
                x = -BUILD_HALF_W;
                z += rowDepth + LOT_ROW_GAP;
                rowDepth = 0;
            }
            out.add(new Lot(x, z, w, d));
            x += w + LOT_GAP;
            rowDepth = Math.max(rowDepth, d);
        }
        return out;
    }

    public static Box buildings(List<Lot> lots) {
        int z1 = BUILD_Z0 + 10;
        for (Lot l : lots) z1 = Math.max(z1, l.z0() + l.d() + 2);
        return new Box("buildings", -BUILD_HALF_W - 2, BUILD_Z0, BUILD_HALF_W + 2, z1);
    }

    /** Paths joining the plaza to each section. */
    public static List<Box> paths() {
        return List.of(
                new Box("path_east", PLAZA_R + 1, -2, NATURE_X0 - 1, 2),
                new Box("path_west", HUB_X1 + 1, -2, -PLAZA_R - 1, 2),
                new Box("path_south", -2, PLAZA_R + 1, 2, BUILD_Z0 - 1));
    }

    // ------------------------------------------------------------------ sign text

    /**
     * Wraps {@code text} into at most {@code maxLines} lines of at most {@code width} characters, breaking at spaces
     * and underscores (kept at the end of the line) and hard-cutting words that are still too long.
     */
    public static List<String> wrap(String text, int width, int maxLines) {
        List<String> lines = new ArrayList<>();
        if (text == null || text.isEmpty() || width <= 0 || maxLines <= 0) return lines;
        StringBuilder cur = new StringBuilder();
        List<String> tokens = new ArrayList<>();
        StringBuilder tok = new StringBuilder();
        for (char c : text.toCharArray()) {
            tok.append(c);
            if (c == ' ' || c == '_' || c == '/') {
                tokens.add(tok.toString());
                tok.setLength(0);
            }
        }
        if (tok.length() > 0) tokens.add(tok.toString());
        for (String t : tokens) {
            while (t.length() > width) {   // a word longer than a line: cut it
                if (cur.length() > 0) {
                    lines.add(cur.toString().stripTrailing());
                    cur.setLength(0);
                }
                lines.add(t.substring(0, width));
                t = t.substring(width);
            }
            if (cur.length() + t.stripTrailing().length() > width) {
                lines.add(cur.toString().stripTrailing());
                cur.setLength(0);
            }
            cur.append(t);
        }
        if (cur.length() > 0 && !cur.toString().isBlank()) lines.add(cur.toString().stripTrailing());
        if (lines.size() > maxLines) {
            List<String> cut = new ArrayList<>(lines.subList(0, maxLines));
            String last = cut.get(maxLines - 1);
            cut.set(maxLines - 1, (last.length() >= width ? last.substring(0, width - 1) : last) + "~");
            return cut;
        }
        return lines;
    }
}
