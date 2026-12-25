package com.pryuan.mcslime.client.render.tree;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pryuan.mcslime.world.terrain.TreeShapes;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The fruit trees' and the wild trees' leaves: planted in their own block, never more faces than a block can afford, and the same from both sides of a chunk border. */
class LeafShapeTest {
    private static final int LEAF = LeafShape.Cells.LEAF, LOG = LeafShape.Cells.LOG;

    private final Map<List<Integer>, Integer> cells = new HashMap<>();

    private LeafShape shape(int dx, int dy, int dz) {
        return new LeafShape((x, y, z) -> cells.getOrDefault(List.of(x + dx, y + dy, z + dz), LeafShape.Cells.OPEN));
    }

    private LeafShape wild(int dx, int dy, int dz) {
        return new LeafShape((x, y, z) -> cells.getOrDefault(List.of(x + dx, y + dy, z + dz), LeafShape.Cells.OPEN), LeafShape.Style.WILD);
    }

    private void tree() {
        for (int y = 0; y < 4; y++) cells.put(List.of(0, y, 0), LOG);
        for (int x = -2; x <= 2; x++) for (int y = 3; y <= 5; y++) for (int z = -2; z <= 2; z++)
            if (x * x + z * z + (y - 4) * (y - 4) * 2 < 7) cells.putIfAbsent(List.of(x, y, z), LEAF);
    }

    @Test
    void everyLeafIsPlantedInItsOwnBlock() {
        tree();
        planted(shape(0, 0, 0), 40);
    }

    /** Each kind of wild tree as it grows: its leaves in their own blocks, few faces, none lying in another's plane (they would flicker). */
    @Test
    void wildTreesLeavesAreSound() {
        for (TreeShapes.Kind kind : TreeShapes.Kind.values()) for (int s = 0; s < kind.count(); s++) {
            if (kind == TreeShapes.Kind.SS_GREAT || kind == TreeShapes.Kind.SS_MIDDAY) continue;   // the same rules on thousands of blocks
            cells.clear();
            for (int[] c : TreeShapes.grown(kind, s, 0)) cells.put(List.of(c[0], c[1], c[2]), c[3] == TreeShapes.LEAF ? LEAF : LOG);
            if (!cells.containsValue(LEAF)) continue;
            List<LeafShape.Face> faces = planted(wild(0, 0, 0), 26);
            assertEquals(0, coplanar(faces), "leaves in one plane on " + kind + "/" + s);
        }
    }

    /** How many pairs of blades lie less than a hundredth of a block apart, side by side, where they cover each other. */
    private static int coplanar(List<LeafShape.Face> faces) {
        int n = 0;
        List<LeafShape.Face> blades = faces.stream().filter(LeafShape.Face::twoSided).toList();
        for (int i = 0; i < blades.size(); i++) for (int j = 0; j < i; j++) if (covers(blades.get(i).at(), blades.get(j).at())) n++;
        return n;
    }

    private static boolean covers(float[] a, float[] b) {
        double[] side = to(a, 0, a, 1), down = to(a, 0, a, 3), n = {side[1] * down[2] - side[2] * down[1], side[2] * down[0] - side[0] * down[2], side[0] * down[1] - side[1] * down[0]};
        double l = Math.sqrt(dot(n, n));
        if (l < 1e-6) return false;
        for (int v = 0; v < 4; v++) if (Math.abs(dot(to(a, 0, b, v), n)) / l > 0.01) return false;
        double[][] across = {side, down, cut(n, to(b, 0, b, 1)), cut(n, to(b, 0, b, 3))};
        for (double[] way : across) {
            double w = Math.sqrt(dot(way, way)), a0 = 9e9, a1 = -9e9, b0 = 9e9, b1 = -9e9;
            for (int v = 0; v < 4; v++) {
                double p = dot(to(a, 0, a, v), way) / w, q = dot(to(a, 0, b, v), way) / w;
                a0 = Math.min(a0, p);
                a1 = Math.max(a1, p);
                b0 = Math.min(b0, q);
                b1 = Math.max(b1, q);
            }
            if (Math.min(a1, b1) - Math.max(a0, b0) < 0.02) return false;
        }
        return true;
    }

    private static double[] to(float[] a, int i, float[] b, int j) {
        return new double[]{b[j * 3] - a[i * 3], b[j * 3 + 1] - a[i * 3 + 1], b[j * 3 + 2] - a[i * 3 + 2]};
    }

    private static double[] cut(double[] n, double[] v) {
        return new double[]{n[1] * v[2] - n[2] * v[1], n[2] * v[0] - n[0] * v[2], n[0] * v[1] - n[1] * v[0]};
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private List<LeafShape.Face> planted(LeafShape shape, int most) {
        List<LeafShape.Face> all = new java.util.ArrayList<>();
        int blades = 0;
        for (var e : cells.entrySet()) {
            if (e.getValue() != LEAF) continue;
            int[] c = e.getKey().stream().mapToInt(i -> i).toArray();
            List<LeafShape.Face> faces = shape.faces(c[0], c[1], c[2], 7 + c[0] * 31L + c[1] * 961L + c[2] * 7L);
            all.addAll(faces);
            assertTrue(faces.stream().mapToInt(f -> f.twoSided() ? 2 : 1).sum() <= (shape.lone(c[0], c[1], c[2]) ? 40 : most), "too many faces at " + e.getKey());
            for (LeafShape.Face f : faces) {
                for (float v : f.at()) assertTrue(Float.isFinite(v));
                if (!f.twoSided() || shape.lone(c[0], c[1], c[2])) continue;
                blades++;
                for (int a = 0; a < 3; a++) {
                    float root = (f.at()[a] + f.at()[3 + a]) / 2;
                    assertTrue(root > c[a] - 1e-4 && root < c[a] + 1.0001, "a leaf rooted outside its block at " + e.getKey());
                }
            }
        }
        assertTrue(blades > 20);
        return all;
    }

    /** A chunk section counts from its own corner: moving the corner by a section must change nothing. */
    @Test
    void sectionsAgree() {
        tree();
        agree(shape(0, 0, 0).faces(2, 4, 0, 11), shape(16, 0, -16).faces(2 - 16, 4, 16, 11));
        agree(wild(0, 0, 0).faces(2, 4, 0, 11), wild(16, 0, -16).faces(2 - 16, 4, 16, 11));
    }

    private static void agree(List<LeafShape.Face> here, List<LeafShape.Face> there) {
        assertFalse(here.isEmpty());
        assertEquals(here.size(), there.size());
        for (int i = 0; i < here.size(); i++) {
            float[] a = here.get(i).at(), b = there.get(i).at().clone();
            for (int v = 0; v < 4; v++) {
                b[v * 3] += 16;
                b[v * 3 + 2] -= 16;
            }
            assertArrayEquals(a, b, 1e-4F);
            assertArrayEquals(here.get(i).tone(), there.get(i).tone(), 1e-4F);
        }
    }

    @Test
    void whatIsFarAwayChangesNothing() {
        tree();
        List<LeafShape.Face> fruit = shape(0, 0, 0).faces(2, 4, 0, 3), wild = wild(0, 0, 0).faces(2, 4, 0, 3);
        cells.put(List.of(2 + LeafShape.REACH + 1, 4, 0), LEAF);
        same(fruit, shape(0, 0, 0).faces(2, 4, 0, 3));
        same(wild, wild(0, 0, 0).faces(2, 4, 0, 3));
    }

    private static void same(List<LeafShape.Face> before, List<LeafShape.Face> after) {
        assertEquals(before.size(), after.size());
        for (int i = 0; i < before.size(); i++) assertArrayEquals(before.get(i).at(), after.get(i).at(), 0.01F);
    }

    /** A leaf block by a trunk is fuller on the side away from it. */
    @Test
    void aSingleLeafLooksForItsTrunk() {
        cells.put(List.of(1, 1, 0), LEAF);
        double alone = reach(+1), other = reach(-1);
        cells.put(List.of(0, 1, 0), LOG);
        assertTrue(reach(+1) > alone + 0.01, "not fuller away from the trunk");
        assertTrue(shape(0, 0, 0).lone(1, 1, 0));
        assertTrue(other < 1.6);
    }

    /** How far the torn leaves' middles lie from the block's middle along x, most of all of them. */
    private double reach(int way) {
        double most = 0;
        for (LeafShape.Face f : shape(0, 0, 0).faces(1, 1, 0, 5)) {
            if (!f.twoSided()) continue;
            most = Math.max(most, way * ((f.at()[0] + f.at()[3] + f.at()[6] + f.at()[9]) / 4 - 1.5));
        }
        return most;
    }

    // ------------------------------------------------------------------------------------------------ the labyrinth's trees

    /**
     * The leaves of every wild tree, as they were before the labyrinth's trees got colours and flames (2026-12-25): how many faces, and the sums of
     * where they are, of their pictures and of their light. The user has settled these; a change here changes the trees of the four zones.
     */
    private static final String[] WILD_TREES = {
            "RF_BONSAI/0", "474 -20902.64 308926.15 2544.58",
            "RF_BONSAI/1", "306 32976.91 204160.73 1353.08",
            "RF_BONSAI/2", "291 3984.20 186679.28 1335.12",
            "EV_CHARWOOD/0", "457 27655.07 265314.73 2147.22",
            "EV_CHARWOOD/1", "487 32347.34 286807.14 2256.67",
            "SS_UMBRELLA/0", "458 42255.33 297443.07 2651.43",
            "SS_UMBRELLA/1", "498 34694.89 327556.74 2647.30",
            "SS_UMBRELLA/2", "400 29374.46 263185.83 1979.47",
            "CRIMSON_SPRUCE/0", "383 24511.98 207302.99 1856.71",
            "CRIMSON_SPRUCE/1", "401 19585.97 240748.51 1952.00",
            "CRIMSON_SPRUCE/2", "140 10130.90 82605.50 615.39",
            "CRIMSON_SPRUCE/3", "104 6052.50 59468.63 426.85",
            "RF_CYPRESS/0", "201 11734.21 108219.86 940.06",
            "RF_CYPRESS/1", "355 26218.78 190094.75 1661.17",
            "RF_CYPRESS/2", "237 12764.06 129931.45 1271.79",
            "EV_AMBER/0", "201 11734.21 108219.86 940.06",
            "EV_AMBER/1", "355 26218.78 190094.75 1661.17",
            "EV_AMBER/2", "237 12764.06 129931.45 1271.79",
            "REDWOOD/0", "794 66256.54 456807.51 3787.64",
            "REDWOOD/1", "1010 65486.20 636078.24 4862.77",
            "REDWOOD/2", "271 16075.72 165321.79 1327.05",
            "REDWOOD/3", "181 10109.08 107808.14 859.88",
            "AURORA_PINE/0", "389 18428.51 227904.27 1947.40",
            "SS_MANGROVE/0", "1580 166412.55 1056425.34 7859.61",
            "SS_MANGROVE/1", "2014 266702.18 1377578.42 10407.27",
            "SS_MANGROVE/2", "1436 133290.10 933623.90 6932.83"
    };

    @Test
    void wildTreesAreAsTheyWere() {
        for (int i = 0; i < WILD_TREES.length; i += 2) {
            String[] name = WILD_TREES[i].split("/"), was = WILD_TREES[i + 1].split(" ");
            cells.clear();
            for (int[] c : TreeShapes.grown(TreeShapes.Kind.valueOf(name[0]), Integer.parseInt(name[1]), 0)) cells.put(List.of(c[0], c[1], c[2]), c[3] == TreeShapes.LEAF ? LEAF : LOG);
            LeafShape shape = wild(0, 0, 0);
            int n = 0;
            double at = 0, uv = 0, light = 0;
            for (var c : cells.entrySet()) if (c.getValue() == LEAF) for (LeafShape.Face f : shape.faces(c.getKey().get(0), c.getKey().get(1), c.getKey().get(2), 0)) {
                n++;
                for (int v = 0; v < 4; v++) {
                    at += f.at()[v * 3] + 2 * f.at()[v * 3 + 1] + 3 * f.at()[v * 3 + 2];
                    uv += f.uv()[v * 2] + 2 * f.uv()[v * 2 + 1];
                    light += f.tone()[v] + f.normal()[v * 3] + 2 * f.normal()[v * 3 + 1];
                }
            }
            assertEquals(Integer.parseInt(was[0]), n, WILD_TREES[i] + ": faces");
            assertEquals(Double.parseDouble(was[1]), at, 0.5, WILD_TREES[i] + ": where they are");
            assertEquals(Double.parseDouble(was[2]), uv, 0.5, WILD_TREES[i] + ": their pictures");
            assertEquals(Double.parseDouble(was[3]), light, 0.5, WILD_TREES[i] + ": their light");
        }
    }

    /** Cypresses as scripts/sr2/mod_trees.py makes them: the lowest leaf, then the blocks of each layer up to the top. */
    private static final int[][] CYPRESSES = {{1, 3, 3, 1, 1}, {2, 5, 5, 5, 3, 1, 1}, {2, 5, 9, 9, 9, 9, 5, 5, 3, 1, 1}, {3, 13, 13, 21, 21, 25, 25, 21, 21, 21, 21, 13, 13, 9, 9, 5, 5, 3, 1, 1}};

    private static int layer(int blocks) {
        return Map.of(1, 0, 5, 1, 9, 2, 13, 4, 21, 5, 25, 8).getOrDefault(blocks, -1);
    }

    /** One of them, its trunk at {@code x, z}. */
    private void cypress(int[] made, int x, int z) {
        for (int y = 0; y < (made.length > 11 ? 3 : 2); y++) cells.put(List.of(x, y, z), LOG);
        for (int i = 1; i < made.length; i++) {
            int y = made[0] + i - 1, q = layer(made[i]), tone = 3 + 5 * (i - 1) / (made.length - 2);
            for (int a = -4; a <= 4; a++) for (int b = -4; b <= 4; b++)
                if (q < 0 ? (y % 2 == 0 ? b : a) == 0 && Math.abs(a + b) <= 1 : a * a + b * b <= q)
                    cells.putIfAbsent(List.of(x + a, y, z + b), LEAF | LeafShape.Cells.FLAME | tone << LeafShape.Cells.TONE);
        }
    }

    /** A cypress is a flame: its leaves rooted in their own blocks and pointing up, none in another's plane, all its blocks but the inner ones with leaves. */
    @Test
    void aCypressIsAFlame() {
        for (int[] made : CYPRESSES) {
            cells.clear();
            cypress(made, 0, 0);
            LeafShape shape = wild(0, 0, 0);
            List<LeafShape.Face> all = new java.util.ArrayList<>();
            double top = 0;
            for (var c : cells.entrySet()) {
                if ((c.getValue() & LeafShape.Cells.KIND) != LEAF) continue;
                int[] at = c.getKey().stream().mapToInt(i -> i).toArray();
                List<LeafShape.Face> faces = shape.faces(at[0], at[1], at[2], 0);
                assertTrue(faces.stream().mapToInt(f -> f.twoSided() ? 2 : 1).sum() <= 48, "too many faces at " + c.getKey());
                for (LeafShape.Face f : faces) {
                    if (!f.twoSided()) continue;
                    for (int a = 0; a < 3; a++) {
                        float root = (f.at()[6 + a] + f.at()[9 + a]) / 2;
                        assertTrue(root > at[a] - 1e-4 && root < at[a] + 1.0001, "a leaf rooted outside its block at " + c.getKey());
                    }
                    assertTrue(f.at()[1] + f.at()[4] > f.at()[7] + f.at()[10], "a leaf hanging down at " + c.getKey());
                    top = Math.max(top, Math.max(f.at()[1], f.at()[4]));
                }
                all.addAll(faces);
            }
            int high = made[0] + made.length - 1;
            assertTrue(top > high && top < high + 0.6, "a cypress " + high + " high ends at " + top);
            assertEquals(0, coplanar(all), "leaves in one plane on a cypress " + high + " high");
        }
    }

    /** Each chunk section sees no more than eight blocks beyond itself: both sides of a border must draw the same tree, however tall it is. */
    @Test
    void aCypressIsWholeAcrossSections() {
        int[] tall = CYPRESSES[CYPRESSES.length - 1];
        for (int[] foot : new int[][] {{8, 8}, {15, 0}, {17, 14}}) {
            cells.clear();
            cypress(tall, foot[0], foot[1]);
            LeafShape whole = wild(0, 0, 0);
            Map<List<Integer>, LeafShape> sections = new HashMap<>();
            for (var c : cells.entrySet()) {
                if ((c.getValue() & LeafShape.Cells.KIND) != LEAF) continue;
                int x = c.getKey().get(0), y = c.getKey().get(1), z = c.getKey().get(2), x0 = x & ~15, y0 = y & ~15, z0 = z & ~15;
                LeafShape section = sections.computeIfAbsent(List.of(x0, y0, z0), k -> new LeafShape((i, j, l) -> Math.min(i, Math.min(j, l)) < -8 || Math.max(i, Math.max(j, l)) > 23
                        ? LeafShape.Cells.OPEN : cells.getOrDefault(List.of(x0 + i, y0 + j, z0 + l), LeafShape.Cells.OPEN), LeafShape.Style.WILD));
                List<LeafShape.Face> here = whole.faces(x, y, z, 0), there = section.faces(x - x0, y - y0, z - z0, 0);
                assertEquals(here.size(), there.size(), "faces at " + c.getKey());
                for (int i = 0; i < here.size(); i++) {
                    float[] b = there.get(i).at().clone();
                    for (int v = 0; v < 12; v++) b[v] += v % 3 == 0 ? x0 : v % 3 == 1 ? y0 : z0;
                    assertArrayEquals(here.get(i).at(), b, 1e-3F, "at " + c.getKey());
                    assertArrayEquals(here.get(i).uv(), there.get(i).uv(), 1e-3F, "at " + c.getKey());
                }
            }
        }
    }

    /** The colours only move a leaf's picture to the same place in another of the eight; the shape, and the light on it, stay. */
    @Test
    void coloursLeaveTheShapeAlone() {
        tree();
        Map<List<Integer>, List<LeafShape.Face>> plain = new HashMap<>();
        for (var c : cells.entrySet()) if (c.getValue() == LEAF) plain.put(c.getKey(), wild(0, 0, 0).faces(c.getKey().get(0), c.getKey().get(1), c.getKey().get(2), 0));
        for (int foot = 1; foot <= 6; foot++) {
            for (List<Integer> c : plain.keySet()) cells.put(c, LEAF | foot + c.get(1) - 3 << LeafShape.Cells.TONE);
            for (List<Integer> c : plain.keySet()) {
                List<LeafShape.Face> was = plain.get(c), now = wild(0, 0, 0).faces(c.get(0), c.get(1), c.get(2), 0);
                assertEquals(was.size(), now.size());
                for (int i = 0; i < was.size(); i++) {
                    assertArrayEquals(was.get(i).at(), now.get(i).at());
                    assertArrayEquals(was.get(i).tone(), now.get(i).tone());
                    assertArrayEquals(was.get(i).normal(), now.get(i).normal());
                    float du = now.get(i).uv()[0] - was.get(i).uv()[0], dv = now.get(i).uv()[1] - was.get(i).uv()[1];
                    for (int v = 0; v < 8; v++) assertEquals(v % 2 == 0 ? du : dv, now.get(i).uv()[v] - was.get(i).uv()[v], 1e-3F);
                    assertTrue(du % 128 == 0 && dv % 128 == 0 && du >= 0 && du < 512 && (dv == 0 || dv == 128), du + " " + dv);
                    int tone = Math.round(dv / 128 * LeafShape.ACROSS + du / 128) + 1, own = foot + c.get(1) - 3;
                    assertTrue(Math.abs(tone - own) <= 2, "a leaf of colour " + tone + " on a block of colour " + own);
                }
            }
        }
    }
}
