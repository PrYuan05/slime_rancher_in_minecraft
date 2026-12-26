package com.pryuan.mcslime.client.render.tree;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** The small leaves on the labyrinth's walls ({@link WallLeaves}). */
class WallLeavesTest {
    /** Each leaf has its root inside its own block and its end outside, on the side it belongs to; on walls it hangs, on top it lies. */
    @Test
    void rootedInTheBlockAndOutOfItsOwnSide() {
        int[] seen = new int[6];
        for (long seed = 0; seed < 2000; seed++) for (boolean ground : new boolean[] {false, true}) for (WallLeaves.Leaf l : WallLeaves.of(3, 5, 7, seed, side -> true, ground, false)) {
            float[] p = l.face().at();
            int[] out = LeafShape.OUT[l.side()], block = {3, 5, 7};
            double root = 0, tip = 0;
            for (int a = 0; a < 3; a++) {
                double r = (p[a] + p[3 + a]) / 2 - block[a], t = (p[6 + a] + p[9 + a]) / 2 - block[a];
                assertTrue(r > 0 && r < 1, "a root outside the block: " + r);
                root += (r - .5) * out[a];
                tip += (t - .5) * out[a];
            }
            assertTrue(tip > .5 && tip < 1.7 && root < .5, "side " + l.side() + " from " + root + " to " + tip);
            if (l.side() < 4) assertTrue(p[7] < p[1] && p[10] < p[4], "a leaf that does not hang");
            assertTrue(l.face().twoSided() && l.face().normal()[1] >= 0);
            for (int v = 0; v < 4; v++) assertTrue(l.face().uv()[v * 2] >= 0 && l.face().uv()[v * 2] <= 128 && l.face().uv()[v * 2 + 1] >= 110 && l.face().uv()[v * 2 + 1] <= 128);
            seen[l.side()]++;
        }
        for (int side = 0; side < 6; side++) assertTrue(seen[side] > 4000 * .42 && seen[side] < 4000 * .8, "side " + side + ": " + seen[side]);
    }

    /** Nothing comes out of a side that is shut, and the leaves of the others stay as they are. */
    @Test
    void aShutSideHasNoneAndTheOthersStay() {
        for (long seed = 0; seed < 300; seed++) {
            List<WallLeaves.Leaf> all = WallLeaves.of(0, 0, 0, seed, side -> true, false, false);
            for (int shut = 0; shut < 6; shut++) {
                int s = shut;
                List<WallLeaves.Leaf> want = all.stream().filter(l -> l.side() != s).toList(), got = WallLeaves.of(0, 0, 0, seed, side -> side != s, false, false);
                assertEquals(want.size(), got.size());
                for (int i = 0; i < got.size(); i++) assertArrayEquals(want.get(i).face().at(), got.get(i).face().at());
            }
        }
        assertTrue(WallLeaves.of(0, 0, 0, 1, side -> false, true, false).isEmpty());
    }

    /** A hedge has the same leaves on its sides; on top two that stand up and one over each open edge, all rooted in the block. Under something it has none there. */
    @Test
    void aHedgeIsBushyOnTop() {
        for (long seed = 0; seed < 500; seed++) for (int edges = 0; edges < 16; edges++) {
            int open = edges | 1 << 4;
            List<WallLeaves.Leaf> hedge = WallLeaves.of(3, 5, 7, seed, side -> (open >> side & 1) != 0, false, true), plain = WallLeaves.of(3, 5, 7, seed, side -> (open >> side & 1) != 0, false, false);
            List<WallLeaves.Leaf> top = hedge.stream().filter(l -> l.side() == 4).toList();
            assertEquals(2 + Integer.bitCount(edges), top.size());
            List<WallLeaves.Leaf> sides = hedge.stream().filter(l -> l.side() != 4).toList(), before = plain.stream().filter(l -> l.side() != 4).toList();
            assertEquals(before.size(), sides.size());
            for (int i = 0; i < sides.size(); i++) assertArrayEquals(before.get(i).face().at(), sides.get(i).face().at());
            for (WallLeaves.Leaf l : top) {
                float[] p = l.face().at(), n = l.face().normal();
                for (int a = 0; a < 3; a++) {
                    double root = (p[a] + p[3 + a]) / 2 - new int[] {3, 5, 7}[a];
                    assertTrue(root > 0 && root < 1, "a root outside the block: " + root);
                }
                double tip = (p[7] + p[10]) / 2 - 5;
                assertTrue(tip > .85 && tip < 1.65, "a leaf on top that ends at " + tip);
                assertEquals(1, Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]), 1e-4);
                assertTrue(n[1] > .7, "lit from the side: " + n[1]);
            }
            assertTrue(WallLeaves.of(3, 5, 7, seed, side -> side != 4, false, true).stream().noneMatch(l -> l.side() == 4));
        }
    }
}
