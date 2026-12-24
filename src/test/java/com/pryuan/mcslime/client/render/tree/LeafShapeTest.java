package com.pryuan.mcslime.client.render.tree;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The fruit trees' leaves: planted in their own block, never more faces than a block can afford, and the same from both sides of a chunk border. */
class LeafShapeTest {
    private static final int LEAF = LeafShape.Cells.LEAF, LOG = LeafShape.Cells.LOG;

    private final Map<List<Integer>, Integer> cells = new HashMap<>();

    private LeafShape shape(int dx, int dy, int dz) {
        return new LeafShape((x, y, z) -> cells.getOrDefault(List.of(x + dx, y + dy, z + dz), LeafShape.Cells.OPEN));
    }

    private void tree() {
        for (int y = 0; y < 4; y++) cells.put(List.of(0, y, 0), LOG);
        for (int x = -2; x <= 2; x++) for (int y = 3; y <= 5; y++) for (int z = -2; z <= 2; z++)
            if (x * x + z * z + (y - 4) * (y - 4) * 2 < 7) cells.putIfAbsent(List.of(x, y, z), LEAF);
    }

    @Test
    void everyLeafIsPlantedInItsOwnBlock() {
        tree();
        LeafShape shape = shape(0, 0, 0);
        int blades = 0;
        for (var e : cells.entrySet()) {
            if (e.getValue() != LEAF) continue;
            int[] c = e.getKey().stream().mapToInt(i -> i).toArray();
            List<LeafShape.Face> faces = shape.faces(c[0], c[1], c[2], 7);
            assertTrue(faces.stream().mapToInt(f -> f.twoSided() ? 2 : 1).sum() <= 40, "too many faces at " + e.getKey());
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
    }

    /** A chunk section counts from its own corner: moving the corner by a section must change nothing. */
    @Test
    void sectionsAgree() {
        tree();
        List<LeafShape.Face> here = shape(0, 0, 0).faces(2, 4, 0, 11), there = shape(16, 0, -16).faces(2 - 16, 4, 16, 11);
        assertFalse(here.isEmpty());
        assertEquals(here.size(), there.size());
        for (int i = 0; i < here.size(); i++) {
            float[] a = here.get(i).at(), b = there.get(i).at().clone();
            for (int v = 0; v < 4; v++) {
                b[v * 3] += 16;
                b[v * 3 + 2] -= 16;
            }
            assertArrayEquals(a, b, 1e-4F);
        }
    }

    @Test
    void whatIsFarAwayChangesNothing() {
        tree();
        List<LeafShape.Face> before = shape(0, 0, 0).faces(2, 4, 0, 3);
        cells.put(List.of(2 + LeafShape.REACH + 1, 4, 0), LEAF);
        List<LeafShape.Face> after = shape(0, 0, 0).faces(2, 4, 0, 3);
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
