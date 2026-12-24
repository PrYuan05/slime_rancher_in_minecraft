package com.pryuan.mcslime.block;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The great bell's swing: away from the stroke first, never a jump, never too far, and still in the end. */
class BellSwingTest {
    @Test
    void oneStroke() {
        for (int part = 0; part < 3; part++) {
            assertEquals(0, BellSwing.angle(part, 0));
            assertEquals(0, BellSwing.angle(part, BellSwing.TICKS + 10));
            double far = 0, was = 0;
            for (double t = 0; t <= BellSwing.TICKS + 10; t += 0.1) {
                double now = BellSwing.angle(part, t);
                assertTrue(Math.abs(now - was) < 0.35, "part " + part + " jumps at tick " + t);
                if (far == 0 && now != 0) assertTrue(now > 0, "away from the stroke first");
                far = Math.max(far, Math.abs(now));
                was = now;
            }
            assertTrue(far > 8 && far < 15, "part " + part + " leans " + far);
        }
    }

    /** Struck every 5 ticks, always the same way: no further than allowed. */
    @Test
    void manyStrokes() {
        for (int part = 0; part < 3; part++) for (int t = 0; t < 200; t++) {
            List<double[]> strokes = new ArrayList<>();
            for (int s = 0; s <= t; s += 5) strokes.add(new double[]{t - s, 1.0});
            double[] lean = BellSwing.lean(part, strokes);
            assertTrue(Math.hypot(lean[0], lean[1]) <= BellSwing.MOST, "leans " + Math.hypot(lean[0], lean[1]));
        }
    }

    /** Struck from all sides in quick turn: no body leaves the one around it, and none of them jumps. */
    @Test
    void theBodiesStayInsideEachOther() {
        java.util.Random random = new java.util.Random(7);
        boolean held = false;
        for (int round = 0; round < 60; round++) {
            List<double[]> struck = new ArrayList<>();
            for (int at = 0; at < 80; at += 3 + random.nextInt(10)) struck.add(new double[]{at, random.nextDouble() * 2 * Math.PI});
            double[][] was = new double[3][2];
            for (double now = 0; now < 160; now += 0.25) {
                List<double[]> strokes = new ArrayList<>();
                for (double[] s : struck) if (s[0] <= now) strokes.add(new double[]{now - s[0], s[1]});
                double[][] lean = {BellSwing.lean(0, strokes), BellSwing.lean(1, strokes), BellSwing.lean(2, strokes)};
                for (int part = 0; part < 3; part++) {
                    assertTrue(Math.hypot(lean[part][0], lean[part][1]) <= BellSwing.MOST + 1e-9);
                    assertTrue(Math.hypot(lean[part][0] - was[part][0], lean[part][1] - was[part][1]) < 3, "part " + part + " jumps at tick " + now);
                    if (part == 0) continue;
                    double apart = Math.hypot(lean[part][0] - lean[part - 1][0], lean[part][1] - lean[part - 1][1]);
                    assertTrue(apart <= BellSwing.APART[part] + 1e-9, "part " + part + " is " + apart + " degrees from the one around it");
                    held |= apart > BellSwing.APART[part] - 1e-6;
                }
                was = lean;
            }
        }
        assertTrue(held, "these strokes never brought them that far apart, so the test shows nothing");
    }

    @Test
    void theWayItWasStruck() {
        double[] east = BellSwing.lean(0, List.of(new double[]{5, 0})), south = BellSwing.lean(0, List.of(new double[]{5, Math.PI / 2}));
        assertTrue(east[0] > 1 && Math.abs(east[1]) < 1e-9 && south[1] > 1 && Math.abs(south[0]) < 1e-9);
        assertEquals(0, BellSwing.lean(1, List.of())[0]);
    }

    /** The user, 2026-12-24: when the great bell is struck one must see it swing. Its lowest edge hangs 90 pixels under the point it turns round. */
    @Test
    void oneStrokeCanBeSeen() {
        double first = 0, back = 0, late = 0;
        for (double t = 0; t < BellSwing.TICKS; t += 0.25) {
            double lean = BellSwing.lean(0, List.of(new double[]{t, 0}))[0];
            first = Math.max(first, lean);
            back = Math.min(back, lean);
            if (t > 60) late = Math.max(late, Math.abs(lean));
        }
        assertTrue(90 * Math.sin(Math.toRadians(first)) > 12, "first " + first);
        assertTrue(back < -4, "back " + back);
        assertTrue(late > 0.5 && late < 3, "late " + late);
    }
}
