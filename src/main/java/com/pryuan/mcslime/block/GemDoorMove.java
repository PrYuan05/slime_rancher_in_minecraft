package com.pryuan.mcslime.block;

import java.util.ArrayList;
import java.util.List;

/**
 * How SR2's round gem doors open: the gem flares, the stone turns a quarter round to the right, waits a moment and goes
 * down into the floor; the round hole stays. Each row of blocks is free once the stone's top has gone below it, so nobody
 * walks through stone. Timed to door_plortgate_01, whose parts are the turn, a lull and the grinding down.
 */
public final class GemDoorMove {
    /** Ticks since the door began: the turn starts and ends, the way down starts and ends, the gem's light is out. */
    public static final int TURNS = 5, TURNED = 31, SINKS = 39, DOWN = 85, DARK = 105;

    private GemDoorMove() {}

    /** Degrees the stone has turned to the right, as seen from the front. */
    public static float turn(float t) {
        return 90.0F * eased((t - TURNS) / (TURNED - TURNS));
    }

    /** How much of its way down the stone has gone, 0 .. 1. */
    public static float down(float t) {
        return eased((t - SINKS) / (DOWN - SINKS));
    }

    /** The gem's light: quiet while shut, full while the stone moves, then fading. */
    public static float glow(float t, float quiet) {
        if (t < TURNS) return quiet + (1.0F - quiet) * Math.max(0.0F, t / TURNS);
        return t < DOWN ? 1.0F : Math.clamp(1.0F - (t - DOWN) / (DARK - DOWN), 0.0F, 1.0F);
    }

    /** How far the stone has to go, in px: until its top is just under the floor. */
    public static float way(int size) {
        return middle(size) + radius(size) + 1.0F;
    }

    /** The rows of blocks from this one up are free of the stone; as many as the door has: none is. */
    public static int freeFrom(int size, float t) {
        return t >= DOWN ? 0 : Math.min(size, (int) Math.ceil((middle(size) + radius(size) - way(size) * down(t)) / 16.0F));
    }

    private static float eased(float k) {
        float c = Math.clamp(k, 0.0F, 1.0F);
        return c * c * (3.0F - 2.0F * c);
    }

    // ------------------------------------------------------------------ the round hole (docs/art_spec_v7/labyrinth/build_gem_doors.py)

    /** Whether a slab this wide and high is one of the two round doors: the story caves' 5 x 5, the labyrinth's 3 x 3. */
    public static boolean round(int width, int height) {
        return width == height && (width == 5 || width == 3);
    }

    /** The stone's radius, in px. */
    public static float radius(int size) {
        return size == 5 ? 37.5F : 22.5F;
    }

    /** The stone's middle over the floor, in px. */
    public static float middle(int size) {
        return size == 5 ? 32.0F : 19.0F;
    }

    /**
     * What the hole's frame fills of the cell {@code i} beside the middle column and {@code j} up: boxes {from, low, to,
     * high} in px, in steps of 4 px that keep just inside the drawn edge.
     */
    public static List<double[]> frame(int size, int i, int j) {
        double radius = radius(size), from = 16 * i - 8;
        List<double[]> out = new ArrayList<>(4);
        for (int y = 0; y < 16; y += 4) {
            double low = 16 * j + y - middle(size), near = Math.max(0.0, Math.max(low, -low - 4.0));
            double half = near < radius ? Math.sqrt(radius * radius - near * near) : 0.0;
            double left = Math.min(16.0, -half - from), right = Math.max(0.0, half - from);   // the hole's reach in this cell
            if (left >= right) {
                out.add(new double[]{0, y, 16, y + 4});
                continue;
            }
            if (left > 0.0) out.add(new double[]{0, y, left, y + 4});
            if (right < 16.0) out.add(new double[]{right, y, 16, y + 4});
        }
        return out;
    }
}
