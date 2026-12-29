package com.pryuan.mcslime.client.model;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PartLightTest {
    /** The light of the 27 cells round the cell at x, in a row along x that a lamp at 0 lights; stone below. */
    private static int[] around(int x, boolean stone) {
        int[] out = new int[27];
        for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) for (int k = -1; k <= 1; k++)
            out[PartLight.index(i, j, k)] = stone && j < 0 ? PartLight.CLOSED : light(x + i);
        return out;
    }

    private static int light(int x) { return Math.max(0, 14 - Math.abs(x)) << 4; }

    @Test
    void twoCellsAgreeWhereTheyMeetAndItRunsDownEvenly() {
        for (boolean stone : new boolean[] {false, true}) {
            int before = Integer.MAX_VALUE;
            for (int x = 1; x < 12; x++) {
                int right = PartLight.at(around(x, stone), light(x), 1, 0.3F, 0.5F), left = PartLight.at(around(x + 1, stone), light(x + 1), 0, 0.3F, 0.5F);
                assertEquals(right, left, 1, "between " + x + " and " + (x + 1));
                assertTrue(right < before);
                before = right;
            }
        }
    }

    @Test
    void theMiddleKeepsItsOwnLightAndStoneDoesNotDarken() {
        assertEquals(light(3), PartLight.at(around(3, false), light(3), 0.5F, 0.5F, 0.5F), 1);
        assertEquals(light(3), PartLight.at(around(3, true), light(3), 0.5F, 0, 0.5F), 1);
        int[] closed = new int[27];
        Arrays.fill(closed, PartLight.CLOSED);
        int own = 7 << 4 | 15 << 20;
        assertEquals(own, PartLight.at(closed, own, 0.2F, 0.9F, 1.4F));
    }

    @Test
    void theSkysLightStaysApart() {
        int[] all = new int[27];
        Arrays.fill(all, 5 << 4 | 15 << 20);
        assertEquals(5 << 4 | 15 << 20, PartLight.at(all, all[0], -0.9F, 1.8F, 0.1F));
    }
}
