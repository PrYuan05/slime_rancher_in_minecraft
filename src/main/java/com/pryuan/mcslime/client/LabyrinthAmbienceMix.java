package com.pryuan.mcslime.client;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * How loud each of the Grey Labyrinth's running sounds is: one voice a kind, for its nearest source, louder the nearer
 * it is; only the {@link #MAX} loudest kinds are heard at once, turned down together, and nothing changes in a jump.
 * Pure Java, so it is tested without a game.
 */
public final class LabyrinthAmbienceMix {
    public static final int MAX = 3;
    /** Blocks within which a source is at its loudest. */
    static final double FULL = 2.0;
    /** The most a voice changes in a tick: a second from silence to its loudest. */
    static final float STEP = 0.05F;
    /** A kind already heard keeps its place against one louder by up to this, so two alike don't swap. */
    static final float KEEP = 0.15F;

    private final double[] ranges;
    private final float[] gains;
    private final boolean[] chosen;

    public LabyrinthAmbienceMix(double... ranges) {
        this.ranges = ranges.clone();
        this.gains = new float[ranges.length];
        this.chosen = new boolean[ranges.length];
    }

    static float loudness(double distance, double range) {
        return (float) Math.clamp((range - distance) / (range - FULL), 0.0, 1.0);
    }

    /** Moves every voice on by a tick. {@code distances}: to the nearest source of each kind, infinity for none. */
    public void tick(double[] distances) {
        List<Integer> heard = new ArrayList<>();
        for (int k = 0; k < ranges.length; k++) if (loudness(distances[k], ranges[k]) > 0.0F) heard.add(k);
        heard.sort(Comparator.comparingDouble(k -> -loudness(distances[k], ranges[k]) - (chosen[k] ? KEEP : 0.0F)));
        List<Integer> on = heard.subList(0, Math.min(MAX, heard.size()));
        float duck = AudioEnvelope.overlapGain(on.size());
        for (int k = 0; k < ranges.length; k++) {
            chosen[k] = on.contains(k);
            float wanted = chosen[k] ? loudness(distances[k], ranges[k]) * duck : 0.0F;
            gains[k] += Math.clamp(wanted - gains[k], -STEP, STEP);
        }
    }

    /** 0 to 1; 0 once the kind's loop should end. */
    public float gain(int kind) { return gains[kind]; }

    public void clear() {
        java.util.Arrays.fill(gains, 0.0F);
        java.util.Arrays.fill(chosen, false);
    }
}
