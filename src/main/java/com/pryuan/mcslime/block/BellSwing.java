package com.pryuan.mcslime.block;

import java.util.List;

/**
 * How a great bell swings when it is struck: away from the stroke and back, less each time, still after {@link #TICKS}. Its three bodies hang
 * from one point and the lower ones follow a little later and a little further. No recording shows SR2's swing; the numbers are our own.
 */
public final class BellSwing {
    /** Seven seconds. */
    public static final int TICKS = 140;
    /** Never leaning further than this many degrees, however often it is struck. */
    public static final double MOST = 18.0;
    /** How many degrees each body may lean apart from the one around it: any more and the inner one would show through the outer. */
    public static final double[] APART = {MOST, 4.0, 2.9};
    private static final double[] FAR = {13.5, 15.0, 16.8}, LATER = {0, 1.8, 3.4};
    private static final double THERE_AND_BACK = 44, FADES = 52;

    private BellSwing() {}

    /** Degrees after so many ticks from one stroke, away from it above 0. */
    public static double angle(int part, double ticks) {
        double t = ticks - LATER[part];
        if (t <= 0 || t >= TICKS) return 0;
        return FAR[part] * Math.exp(-t / FADES) * (1 - t / TICKS) * Math.sin(2 * Math.PI * t / THERE_AND_BACK);
    }

    /** All strokes together, each {ticks since, way in radians from east to south}: how far it leans east and south, in degrees. */
    public static double[] lean(int part, List<double[]> strokes) {
        double x = 0, z = 0;
        for (double[] s : strokes) {
            double a = angle(part, s[0]);
            x += a * Math.cos(s[1]);
            z += a * Math.sin(s[1]);
        }
        double far = Math.hypot(x, z), k = far > 1.0E-6 ? MOST * Math.tanh(far / MOST) / far : 1;
        x *= k;
        z *= k;
        if (part > 0) {
            double[] around = lean(part - 1, strokes);
            double dx = x - around[0], dz = z - around[1], apart = Math.hypot(dx, dz);
            if (apart > APART[part]) {
                x = around[0] + dx * APART[part] / apart;
                z = around[1] + dz * APART[part] / apart;
            }
        }
        return new double[]{x, z};
    }
}
