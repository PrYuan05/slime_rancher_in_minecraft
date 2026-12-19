package com.pryuan.mcslime.block;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The rectangular water gate's cycle and the way through it (LabyrinthWaterGateBlock, LabyrinthWaterGateBlockEntity):
 * shut for less time than open; in every cycle the foot opens two columns wide and two high (a player walks through)
 * for at least half the cycle, upright and upside down; and the clear cells only grow as the pieces part.
 */
class LabyrinthWaterGateCycleTest {
    private static boolean walkable(boolean flip, int step) {
        for (int a = -LabyrinthWaterGateBlockEntity.HALF; a < LabyrinthWaterGateBlockEntity.HALF; a++) {
            boolean ok = true;
            for (int da = 0; da <= 1; da++) for (int b = 0; b <= 1; b++)
                if (a + da == 0 && b == 0) continue;   // the anchor has no collision
                else ok &= LabyrinthWaterGateBlockEntity.clearAt(flip, a + da, b, step);
            if (ok) return true;
        }
        return false;
    }

    @Test
    void shutLessThanOpenAndAWayThroughEveryCycle() {
        assertTrue(LabyrinthWaterGateBlock.SHUT < LabyrinthWaterGateBlock.OPEN, "shut longer than open");
        for (boolean flip : new boolean[]{false, true}) {
            int pass = 0;
            for (int t = 0; t < LabyrinthWaterGateBlock.CYCLE; t++) {
                int step = (int) Math.floor(LabyrinthWaterGateBlock.openness(t) * LabyrinthWaterGateBlockEntity.STEPS + 1e-4);
                if (walkable(flip, step)) pass++;
            }
            System.out.println("CYCLE flip " + flip + ": a way through " + pass + " of " + LabyrinthWaterGateBlock.CYCLE + " ticks");
            assertTrue(pass * 2 >= LabyrinthWaterGateBlock.CYCLE, "flip " + flip + ": a way through only " + pass + " of " + LabyrinthWaterGateBlock.CYCLE + " ticks");
            assertTrue(walkable(flip, LabyrinthWaterGateBlockEntity.STEPS), "flip " + flip + ": no way through wide open");
        }
    }

    @Test
    void shutWholeAndClearOnlyGrowsAsItParts() {
        for (boolean flip : new boolean[]{false, true})
            for (int a = -LabyrinthWaterGateBlockEntity.HALF; a <= LabyrinthWaterGateBlockEntity.HALF; a++)
                for (int b = 0; b < LabyrinthWaterGateBlockEntity.HEIGHT; b++) {
                    assertTrue(!LabyrinthWaterGateBlockEntity.clearAt(flip, a, b, 0), "open while shut: " + a + "," + b);
                    for (int st = 1; st < LabyrinthWaterGateBlockEntity.STEPS; st++)
                        assertTrue(!LabyrinthWaterGateBlockEntity.clearAt(flip, a, b, st) || LabyrinthWaterGateBlockEntity.clearAt(flip, a, b, st + 1),
                                "shuts again as it parts: " + a + "," + b);
                }
    }
}
