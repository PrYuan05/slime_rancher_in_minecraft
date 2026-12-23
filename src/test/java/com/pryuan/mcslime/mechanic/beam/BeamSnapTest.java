package com.pryuan.mcslime.mechanic.beam;

import com.pryuan.mcslime.mechanic.beam.BeamSnap.Target;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** What a radiant beam takes hold of: 20 degrees to either side, 16 blocks, nearest first, never through a wall. */
class BeamSnapTest {
    private static final BlockPos FROM = new BlockPos(100, 70, -40);
    private static final int[] EAST = {1, 0, 0}, SOUTH_EAST = {1, 0, 1}, UP = {0, 1, 0};

    private static Target at(int dx, int dy, int dz, int... facing) {
        BlockPos p = FROM.offset(dx, dy, dz);
        return new Target(p.below(), p, facing.length == 0 ? null : facing);
    }

    private static Target pick(int[] step, Target... targets) { return BeamSnap.pick(FROM, step, List.of(targets), t -> true); }

    @Test
    void twentyDegreesToEitherSide() {
        Target in = at(11, 0, 4), out = at(10, 0, 4), up = at(11, 4, 0), left = at(11, 0, -4);   // 19.98 and 21.8 degrees
        assertEquals(in, pick(EAST, in));
        assertEquals(left, pick(EAST, left));
        assertEquals(up, pick(EAST, up));
        assertNull(pick(EAST, out));
        assertNull(pick(EAST, at(-5, 0, 0)), "behind it");
    }

    @Test
    void sixteenBlocks() {
        assertEquals(at(15, 0, 5), pick(EAST, at(15, 0, 5)));   // 15.8
        assertNull(pick(EAST, at(16, 0, 1)));                    // 16.03
    }

    @Test
    void diagonalAndUprightBeamsToo() {
        assertEquals(at(8, 0, 5), pick(SOUTH_EAST, at(8, 0, 5)));   // 13 degrees off
        assertNull(pick(SOUTH_EAST, at(8, 0, 3)));                  // 24.4
        assertEquals(at(2, 9, 1), pick(UP, at(2, 9, 1)));
        assertNull(pick(UP, at(5, 9, 0)));
    }

    @Test
    void theNearestThenTheMostInLineWhateverTheOrder() {
        Target near = at(6, 0, 2), far = at(12, 0, 1), twinA = at(9, 0, 2), twinB = at(9, 0, -2), straighter = at(9, 2, 0);
        assertEquals(near, pick(EAST, far, near));
        List<Target> all = new ArrayList<>(List.of(twinA, twinB, straighter, far));
        Target first = BeamSnap.pick(FROM, EAST, all, t -> true);
        Random r = new Random(7);
        for (int i = 0; i < 50; i++) {
            Collections.shuffle(all, r);
            assertEquals(first, BeamSnap.pick(FROM, EAST, all, t -> true), "the same devices, the same answer");
        }
    }

    @Test
    void aProjectorTakesItOnlyFromBehind() {
        Target away = at(8, 0, 2, 1, 0, 0), side = at(8, 0, 2, 0, 0, 1), towards = at(8, 0, 2, -1, 0, 0), against = at(8, 0, 2, 0, 0, -1);
        assertEquals(away, pick(EAST, away));
        assertEquals(side, pick(EAST, side));
        assertNull(pick(EAST, towards));
        assertNull(pick(EAST, against));
    }

    @Test
    void theNextOneWhenAWallHidesTheNearest() {
        Target near = at(6, 0, 2), far = at(12, 0, 1);
        assertEquals(far, BeamSnap.pick(FROM, EAST, List.of(near, far), t -> t != near));
        assertNull(BeamSnap.pick(FROM, EAST, List.of(near, far), t -> false));
    }
}
