package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** The body cells of an SR2-sized statue are as solid as the slime drawn there: 3 wide, 2.8 high, round, nothing solid in the air. */
class PlortStatuePartBlockTest {
    @Test
    void theBodyIsARoundDomeAsBigAsSr2s() {
        double top = 0;
        int solid = 0;
        for (int dx = -1; dx <= 1; dx++) for (int dy = 0; dy <= 2; dy++) for (int dz = -1; dz <= 1; dz++) for (int i = 0; i < 4; i++) for (int k = 0; k < 4; k++) {
            float h = PlortStatuePartBlock.high(dx, dy, dz, i, k);
            if (h > 0) {
                solid++;
                top = Math.max(top, dy + h);
                assertTrue(dy == 0 || PlortStatuePartBlock.high(dx, dy - 1, dz, i, k) == 1, "stone over nothing");
                assertTrue(Math.hypot(dx - 0.375 + 0.25 * i, dz - 0.375 + 0.25 * k) < 1.62, "solid where the slime is not");
            }
            assertEquals(h, PlortStatuePartBlock.high(-dx, dy, dz, 3 - i, k), "the same on both sides");
            assertEquals(h, PlortStatuePartBlock.high(dz, dy, dx, k, i), "and turned");
        }
        assertEquals(2.77, top, 0.08);   // SR2's 2.71
        assertTrue(solid > 250 && solid < 380, "quarter columns with stone: " + solid);
        for (int dx = -1; dx <= 1; dx++) for (int dy = 0; dy <= 2; dy++) for (int dz = -1; dz <= 1; dz++) {
            float most = 0;
            for (int i = 0; i < 4; i++) for (int k = 0; k < 4; k++) most = Math.max(most, PlortStatuePartBlock.high(dx, dy, dz, i, k));
            assertTrue(most > 0 || dy == 2 && dx != 0 && dz != 0, "cell " + dx + " " + dy + " " + dz + " has nothing to click on");
        }
    }
}
