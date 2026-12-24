package com.pryuan.mcslime.mechanic;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.phys.Vec3;

/**
 * Shakes the view of everybody near something heavy, such as a great bell that is struck. Whatever happens calls {@link #add} on each client;
 * {@code client/CameraShakeView} turns the camera by {@link #at}. Only the picture shakes: where a player aims and walks stays the same.
 */
public final class CameraShake {
    /** Degrees of turning left and right, nodding and tilting while a shake of strength 1 is at its strongest. */
    static final double[] FAR = {0.9, 1.7, 1.4};
    /** All shakes together never go further than this many times {@link #FAR}. */
    static final double MOST = 1.25;
    private static final double[] THERE_AND_BACK = {3.7, 2.9, 4.6};

    private record Shake(Vec3 from, double near, double far, double strength, int ticks, long start) {}

    private static final List<Shake> SHAKES = new ArrayList<>();

    private CameraShake() {}

    /** Client: felt in full within {@code near} blocks of {@code from}, less further away and not at all beyond {@code far}. */
    public static void add(Vec3 from, double near, double far, double strength, int ticks, long now) {
        forget(now);                                    // here as well: with "Damage Tilt" at 0 nobody calls at
        SHAKES.add(new Shake(from, near, far, strength, ticks, now));
    }

    /** Drops the shakes that are over. The server may set the clock back a little, another world by far. */
    private static void forget(double now) {
        SHAKES.removeIf(s -> now - s.start > s.ticks || s.start - now > 20);
    }

    /** How many shakes it still keeps. */
    static int kept() {
        return SHAKES.size();
    }

    /** Degrees to add to yaw, pitch and roll of a camera at {@code eye}. {@code now} is the level's time with the partial tick. */
    public static double[] at(Vec3 eye, double now) {
        forget(now);
        double[] sum = new double[3];
        double strong = 0;
        for (Shake s : SHAKES) {
            double t = now - s.start, k = s.strength * fade(t / s.ticks) * felt(eye.distanceTo(s.from), s.near, s.far);
            strong += k;
            for (int i = 0; i < 3; i++) sum[i] += k * FAR[i] * Math.sin(2 * Math.PI * t / THERE_AND_BACK[i]);
        }
        double less = strong > MOST ? MOST / strong : 1;
        for (int i = 0; i < 3; i++) sum[i] *= less;
        return sum;
    }

    /** From 0, its start, to 1, its end: there at once, and then dying away softly. */
    static double fade(double t) {
        return t <= 0 || t >= 1 ? 0 : (1 - t) * (1 - t) * Math.exp(-1.6 * t);
    }

    static double felt(double distance, double near, double far) {
        double t = Math.clamp((far - distance) / (far - near), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
