package com.pryuan.mcslime.block;

import org.jspecify.annotations.Nullable;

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

    /** The number of the cell {@code i} beside the middle column and {@code j} up: 1 .. 25 a 5 x 5 door's, 26 .. 34 a 3 x 3 door's, row by row from the floor. */
    public static int number(int size, int i, int j) {
        return (size == 5 ? 1 : 26) + j * size + i + size / 2;
    }

    /** Which cell has this {@link #number}: {the door's size, how far beside the middle column, how far up}; null for 0. */
    public static int @Nullable [] cell(int number) {
        if (number == 0) return null;
        int size = number <= 25 ? 5 : 3, k = number - (number <= 25 ? 1 : 26);
        return new int[]{size, k % size - size / 2, k / size};
    }

    /** How far the hole's edge, a ring of sixteen straight bars, reaches out from the stone's middle, in px. */
    public static float edge(int size) {
        return size == 5 ? 42.0F : 25.5F;
    }

    /**
     * What of the cell {@code i} beside the middle column and {@code j} up is wall round the hole: boxes {from, low, to, high} in px. They end in
     * steps behind the hole's edge, which hides them all round, and lie a hair over one another, so that no light shows between them.
     */
    public static List<double[]> wall(int size, int i, int j) {
        double in = radius(size) / Math.cos(Math.PI / 16.0) + 0.2, out = edge(size) - 0.2, left = 16 * i - 8, low = 16 * j - middle(size);
        List<double[]> boxes = new ArrayList<>();
        for (int way = -1; way <= 1; way += 2) {
            double far = way > 0 ? 16 * size - middle(size) : middle(size);
            while (far > 0.0 && Math.hypot(8 * size, far) > out) {                        // nearer the middle the edge hides all there is
                double near = Math.ceil(far >= out ? in : Math.sqrt(Math.max(0.0, far * far - out * out + in * in)));
                double half = far >= out ? 0.0 : (Math.sqrt(in * in - near * near) + Math.sqrt(out * out - far * far)) / 2.0;
                double y0 = Math.max(0.0, (way > 0 ? near : -far) - low - 0.02), y1 = Math.min(16.0, (way > 0 ? far : -near) - low + 0.02);
                if (y1 - y0 > 0.05) {
                    double right = half == 0.0 ? 0.0 : Math.max(0.0, half - left), upTo = half == 0.0 ? 0.0 : Math.min(16.0, -half - left);
                    if (right < 16.0) boxes.add(new double[]{right, y0, 16, y1});
                    if (upTo > 0.0) boxes.add(new double[]{0, y0, upTo, y1});
                }
                far = near;
            }
        }
        return boxes;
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
