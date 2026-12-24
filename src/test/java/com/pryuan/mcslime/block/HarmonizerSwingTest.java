package com.pryuan.mcslime.block;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The small bell's swing: away from whoever rings it first, far enough to be seen, never a jump, never too far, and still in the end. */
class HarmonizerSwingTest {
    @Test
    void rungOnce() {
        for (int part = 0; part < 3; part++) {
            assertEquals(0, HarmonizerSwing.lean(part, List.of()));
            assertEquals(0, HarmonizerSwing.lean(part, List.<double[]>of(new double[]{0, 1})));
            assertEquals(0, HarmonizerSwing.lean(part, List.<double[]>of(new double[]{HarmonizerSwing.TICKS + 5, 1})));
            double far = 0, was = 0;
            for (double t = 0; t <= HarmonizerSwing.TICKS + 10; t += 0.1) {
                double now = HarmonizerSwing.lean(part, List.<double[]>of(new double[]{t, 1}));
                assertTrue(Math.abs(now - was) < 0.6, "part " + part + " jumps at tick " + t);
                if (far == 0 && now != 0) assertTrue(now > 0, "to the front first");
                assertEquals(-now, HarmonizerSwing.lean(part, List.<double[]>of(new double[]{t, -1})), 1e-9, "the other way is the same swing turned round");
                far = Math.max(far, Math.abs(now));
                was = now;
            }
            assertTrue(far > 10 && far < 15, "part " + part + " leans " + far);
        }
    }

    /** Rung in quick turn from both sides: nothing leans too far or leaves what is around it, and nothing jumps when another ring comes. */
    @Test
    void rungAgainAndAgain() {
        java.util.Random random = new java.util.Random(7);
        double most = 0;
        boolean held = false;
        for (int round = 0; round < 60; round++) {
            List<double[]> struck = new ArrayList<>();
            boolean oneSide = round % 2 == 0;
            for (int at = 0; at < 120; at += 1 + random.nextInt(round % 3 == 0 ? 27 : 8)) struck.add(new double[]{at, oneSide || random.nextBoolean() ? 1 : -1});
            double[] was = new double[3];
            for (double now = 0; now < 220; now += 0.1) {
                List<double[]> rings = new ArrayList<>();
                for (double[] s : struck) if (s[0] <= now) rings.add(new double[]{now - s[0], s[1]});
                for (int part = 0; part < 3; part++) {
                    double lean = HarmonizerSwing.lean(part, rings);
                    assertTrue(Math.abs(lean) <= HarmonizerSwing.MOST + HarmonizerSwing.APART[1], "part " + part + " leans " + lean);
                    assertTrue(Math.abs(lean - was[part]) < 2.5, "part " + part + " jumps by " + (lean - was[part]) + " at tick " + now);
                    was[part] = lean;
                    most = Math.max(most, Math.abs(lean));
                }
                for (int part = 1; part < 3; part++) {
                    double apart = Math.abs(was[part] - was[part - 1]);
                    assertTrue(apart <= HarmonizerSwing.APART[part] + 1e-9, "part " + part + " is " + apart + " degrees from the one around it");
                    held |= apart > HarmonizerSwing.APART[part] - 1e-6;
                }
            }
        }
        assertTrue(held && most > 15, "these rings never brought them that far, so the test shows nothing: " + most);
    }
}
