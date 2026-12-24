package com.pryuan.mcslime.block;

import java.util.List;

/**
 * How a Harmonizer swings when it is rung: away from whoever rings it and back, less each time, still after {@link #TICKS}. The legs of its
 * yoke stand at its sides, so it goes to its front and its back only. What hangs inside it follows a little later and goes a little further.
 * The great bell has numbers of its own ({@link BellSwing}).
 */
public final class HarmonizerSwing {
    /** Four seconds. */
    public static final int TICKS = 80;
    /** Never leaning further than this many degrees, however often it is rung. */
    public static final double MOST = 17.0;
    /** How many degrees the bell, the ones inside it and the plate under them may lean apart from what is around them: any more and it would show through. */
    public static final double[] APART = {MOST, 2.0, 4.0};
    private static final double[] FAR = {23.0, 25.0, 28.0}, LATER = {0, 1.0, 2.2};
    private static final double THERE_AND_BACK = 26, FADES = 27;

    private HarmonizerSwing() {}

    /** Degrees after so many ticks from one ring, first above 0. */
    public static double angle(int part, double ticks) {
        double t = ticks - LATER[part];
        if (t <= 0 || t >= TICKS) return 0;
        return FAR[part] * Math.exp(-t / FADES) * (1 - t / TICKS) * Math.sin(2 * Math.PI * t / THERE_AND_BACK);
    }

    /** All rings together, each {ticks since, 1 if it went to the front first or -1}: how far its foot leans to the front, in degrees. */
    public static double lean(int part, List<double[]> rings) {
        double all = 0;
        for (double[] r : rings) all += r[1] * angle(part, r[0]);
        all = MOST * Math.tanh(all / MOST);
        if (part == 0) return all;
        double around = lean(part - 1, rings);
        return around + Math.clamp(all - around, -APART[part], APART[part]);
    }
}
