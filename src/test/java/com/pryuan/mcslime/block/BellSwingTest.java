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
                assertTrue(Math.abs(now - was) < 0.25, "part " + part + " jumps at tick " + t);
                if (far == 0 && now != 0) assertTrue(now > 0, "away from the stroke first");
                far = Math.max(far, Math.abs(now));
                was = now;
            }
            assertTrue(far > 1.5 && far < 6, "part " + part + " leans " + far);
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

    @Test
    void theWayItWasStruck() {
        double[] east = BellSwing.lean(0, List.of(new double[]{5, 0})), south = BellSwing.lean(0, List.of(new double[]{5, Math.PI / 2}));
        assertTrue(east[0] > 1 && Math.abs(east[1]) < 1e-9 && south[1] > 1 && Math.abs(south[0]) < 1e-9);
        assertEquals(0, BellSwing.lean(1, List.of())[0]);
    }
}
