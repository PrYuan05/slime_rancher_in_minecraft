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
}
