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
        for (long seed = 0; seed < 2000; seed++) for (boolean ground : new boolean[] {false, true}) for (WallLeaves.Leaf l : WallLeaves.of(3, 5, 7, seed, side -> true, ground)) {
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
            List<WallLeaves.Leaf> all = WallLeaves.of(0, 0, 0, seed, side -> true, false);
            for (int shut = 0; shut < 6; shut++) {
                int s = shut;
                List<WallLeaves.Leaf> want = all.stream().filter(l -> l.side() != s).toList(), got = WallLeaves.of(0, 0, 0, seed, side -> side != s, false);
                assertEquals(want.size(), got.size());
                for (int i = 0; i < got.size(); i++) assertArrayEquals(want.get(i).face().at(), got.get(i).face().at());
            }
        }
        assertTrue(WallLeaves.of(0, 0, 0, 1, side -> false, true).isEmpty());
    }
}
