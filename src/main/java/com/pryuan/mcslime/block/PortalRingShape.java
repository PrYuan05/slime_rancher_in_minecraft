package com.pryuan.mcslime.block;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The great ring round an overworld story portal, as SR2's scenes have it (objLabyrinthPortal, 1 m = 1 block): two broken
 * rings of stone bricks, 17.5 across, a bronze disc of curved planks with six round lobes, and rings of white stone and
 * rainbow tile round the 3 x 3 pad, whose round picture stays in sight in the middle.
 * <p>
 * Plain arithmetic, no game classes. Everything is a slice of a ring, cut so that no two faces lie in one plane over each
 * other. Blocks, counted from the ring's middle; y 0 is the ground the ring lies on, which is the pad's top.
 */
public final class PortalRingShape {
    /** The pictures, 32 x 32, their left and right halves alike, so a strip up to a block long may start anywhere in the left one. */
    public static final int STONE = 0, BRONZE = 1, TILE = 2;

    /** A four-cornered face, seen from outside: x y z of its corners, u v (texels) of each, a colour to multiply with, and its picture. */
    public record Face(float[] at, float[] uv, float[] tone, int picture) {}

    /** The outermost stone's radius, and how many blocks from the middle the ring's cells reach. */
    public static final double OUTER = 8.75;
    public static final int REACH = 8;
    private static final double PX = 1 / 16.0, TURN = Math.PI * 2;
    private static final float[] PLAIN = {1, 1, 1};

    private final List<Face> out = new ArrayList<>();
    private final boolean small;

    private PortalRingShape(boolean small) {
        this.small = small;
    }

    /** SR2's Saber Gordo sits on a ring three quarters the size; the pad in the middle stays 3 x 3, so only what is round it shrinks. */
    private double r(double r) {
        return small ? 1.55 + (r - 1.55) * (OUTER * 0.75 - 1.55) / (OUTER - 1.55) : r;
    }

    /** Every face of the whole ring. */
    public static List<Face> build(boolean small) {
        PortalRingShape s = new PortalRingShape(small);
        s.bricks(s.r(7.40), s.r(OUTER), 3, 64, new Random(0x5E2AL), 2, 9, 0.12);
        s.bricks(s.r(6.10), s.r(7.28), 2, 64, new Random(0x5E2BL), 2, 6, 0.10);
        s.disc();
        s.middle();
        return s.out;
    }

    /** The faces of the cell {@code x, z} blocks from the middle, counted from that cell's own corner; the 3 x 3 pad's nine cells have none. */
    public static List<Face> cell(boolean small, int x, int z) {
        List<Face> f = parts(small).cells.get(at(x, z));
        return f == null ? List.of() : f;
    }

    /** Whether the ring has anything in this cell. */
    public static boolean used(boolean small, int x, int z) {
        return Math.max(Math.abs(x), Math.abs(z)) <= REACH && parts(small).cells.containsKey(at(x, z));
    }

    /** How high the ring stands over the ground at a point of the cell, in blocks: {@code i, k} count its quarters from 0 to 3. */
    public static float high(boolean small, int x, int z, int i, int k) {
        return parts(small).high[(z + REACH) * 4 + k][(x + REACH) * 4 + i];
    }

    private static int at(int x, int z) {
        return (z + REACH) * (2 * REACH + 1) + x + REACH;
    }

    private static Parts parts(boolean small) {
        return small ? Parts.SMALL : Parts.FULL;
    }

    /** A ring cut into cells, once. */
    private static final class Parts {
        static final Parts FULL = new Parts(false), SMALL = new Parts(true);
        final Map<Integer, List<Face>> cells = new HashMap<>();
        final float[][] high = new float[(2 * REACH + 1) * 4][(2 * REACH + 1) * 4];

        private Parts(boolean small) {
            for (Face f : build(small)) {
                float[] p = f.at;
                float mx = (p[0] + p[3] + p[6] + p[9]) / 4, mz = (p[2] + p[5] + p[8] + p[11]) / 4;
                int x = Math.clamp(Math.round(mx), -REACH, REACH), z = Math.clamp(Math.round(mz), -REACH, REACH);
                if (Math.abs(x) <= 1 && Math.abs(z) <= 1) {   // over the pad: the nearest cell outside it draws this
                    if (Math.abs(mx) > Math.abs(mz)) x = mx < 0 ? -2 : 2;
                    else z = mz < 0 ? -2 : 2;
                }
                float[] q = p.clone();
                for (int c = 0; c < 12; c += 3) {
                    q[c] += 0.5F - x;
                    q[c + 2] += 0.5F - z;
                }
                cells.computeIfAbsent(at(x, z), k -> new ArrayList<>()).add(new Face(q, f.uv, f.tone, f.picture));
                stand(p);
            }
        }

        /** Marks the points a face looking up covers. */
        private void stand(float[] p) {
            float x0 = Math.min(Math.min(p[0], p[3]), Math.min(p[6], p[9])), x1 = Math.max(Math.max(p[0], p[3]), Math.max(p[6], p[9]));
            float z0 = Math.min(Math.min(p[2], p[5]), Math.min(p[8], p[11])), z1 = Math.max(Math.max(p[2], p[5]), Math.max(p[8], p[11]));
            float y = Math.max(p[1], p[7]), off = REACH + 0.5F;
            for (int k = Math.max(0, (int) ((z0 + off) * 4 - 0.5F)); k < high.length && (k + 0.5F) / 4 - off <= z1; k++)
                for (int i = Math.max(0, (int) ((x0 + off) * 4 - 0.5F)); i < high.length && (i + 0.5F) / 4 - off <= x1; i++) {
                    float x = (i + 0.5F) / 4 - off, z = (k + 0.5F) / 4 - off;
                    boolean in = true;
                    for (int a = 0, b = 3; a < 4 && in; b = a++)   // the corners run one way round, seen from above
                        in = (p[a * 3] - p[b * 3]) * (z - p[b * 3 + 2]) - (p[a * 3 + 2] - p[b * 3 + 2]) * (x - p[b * 3]) >= 0;
                    if (in) high[k][i] = Math.max(high[k][i], y);
                }
        }
    }

    /** One ring of separate stones, {@code lo} to {@code hi} steps long, some missing; each has a pale worn edge. */
    private void bricks(double r0, double r1, double high, int steps, Random random, int lo, int hi, double missing) {
        int at = 0;
        while (at < steps) {
            int n = Math.min(steps - at, lo + random.nextInt(hi - lo + 1));
            if (steps - at - n == 1) n++;
            boolean gone = random.nextDouble() < missing;
            double y = (high + random.nextInt(3) * 0.4 - 0.4) * PX, in = random.nextDouble() * 0.12, over = random.nextDouble() * 0.10;
            float t = 0.78F + 0.11F * random.nextFloat();
            if (!gone) slab(r0 + in, r1 - over, y, at, n, steps, 0.035 * 7 / r1, new float[] {t, t * 0.985F, t}, STONE, 1.7 * PX, 0.9 * PX);
            at += n;
        }
    }

    /** A piece of a ring from step {@code at}, {@code n} steps long, with a gap at each end and its upper edges bevelled. */
    private void slab(double r0, double r1, double y, int at, int n, int steps, double gap, float[] tone, int picture, double bevel, double drop) {
        double a0 = TURN * at / steps + gap / 2, a1 = TURN * (at + n) / steps - gap / 2, end = bevel / r1;
        float[] edge = {1.0F, 0.93F, 0.97F};   // SR2: pale pink
        for (int k = 0; k < n; k++) {
            double b0 = a0 + (a1 - a0) * k / n, b1 = a0 + (a1 - a0) * (k + 1) / n;
            double t0 = k == 0 ? b0 + end : b0, t1 = k == n - 1 ? b1 - end : b1;
            flat(r0 + bevel, r1 - bevel, y, y, t0, t1, t0, t1, tone, picture);
            flat(r1 - bevel, r1, y, y - drop, t0, t1, b0, b1, edge, picture);            // the worn edges
            flat(r0, r0 + bevel, y - drop, y, b0, b1, t0, t1, edge, picture);
            wall(r1, 0, y - drop, b0, b1, true, tone, picture);
            wall(r0, 0, y - drop, b0, b1, false, tone, picture);
        }
        endFace(r0, r1, y, a0, end, bevel, drop, false, tone, edge, picture);
        endFace(r0, r1, y, a1, end, bevel, drop, true, tone, edge, picture);
    }

    /** A piece's end at angle {@code a}: its upright side and the worn edge over it. */
    private void endFace(double r0, double r1, double y, double a, double end, double bevel, double drop, boolean last, float[] tone, float[] edge, int picture) {
        double in = last ? a - end : a + end;
        double[] p = at(r0, y - drop, a), q = at(r1, y - drop, a), p0 = at(r0, 0, a), q0 = at(r1, 0, a), p1 = at(r0 + bevel, y, in), q1 = at(r1 - bevel, y, in);
        double w = (r1 - r0) * 16, h = (y - drop) * 16;
        if (!last) {
            face(q, p, p0, q0, new double[] {0, 0, w, 0, w, h, 0, h}, tone, picture);
            face(q1, p1, p, q, new double[] {1, 0, w - 1, 0, w, 1.6, 0, 1.6}, edge, picture);
        } else {
            face(p, q, q0, p0, new double[] {0, 0, w, 0, w, h, 0, h}, tone, picture);
            face(p1, q1, q, p, new double[] {1, 0, w - 1, 0, w, 1.6, 0, 1.6}, edge, picture);
        }
    }

    /** The bronze disc: three rows of curved planks, a rounded rim, and six lobes standing one texel over it. */
    private void disc() {
        int steps = 72;
        double rimAt = r(6.0), flat = rimAt - 0.10;
        double[] rows = {r(3.50), r(4.32), r(5.12), flat};
        double y = 6 * PX;
        Random random = new Random(0xB402L);
        for (int row = 0; row < 3; row++) {
            int at = 0, n = 0;
            float t = 1;
            for (int k = 0; k < steps; k++) {
                if (at == n) {   // the next plank
                    at = 0;
                    n = Math.min(steps - k, 6 + random.nextInt(7));
                    if (steps - k - n < 4) n = steps - k;
                    t = 0.91F + 0.13F * random.nextFloat();
                }
                double b0 = TURN * k / steps, b1 = TURN * (k + 1) / steps;
                double seam = at == 0 ? 0.8 * PX / rows[row] / (b1 - b0) : 0;   // the dark line at its start
                if (at == 0) plank(rows[row], rows[row + 1], y, b0, b1, 0, seam, new float[] {t * 0.55F, t * 0.50F, t * 0.52F});
                plank(rows[row], rows[row + 1], y, b0, b1, seam, 1, new float[] {t, t, t});
                at++;
            }
        }
        float[] rim = {1.0F, 0.93F, 0.86F}, side = {0.80F, 0.74F, 0.76F};
        for (int k = 0; k < steps; k++) {
            double b0 = TURN * k / steps, b1 = TURN * (k + 1) / steps;
            flat(flat, rimAt, y, y - 1.2 * PX, b0, b1, b0, b1, rim, BRONZE);
            wall(rimAt, 0, y - 1.2 * PX, b0, b1, true, side, BRONZE);
        }
        for (int i = 0; i < 6; i++) lobe(TURN * (i + 0.25) / 6, rimAt, small ? 0.86 : 1.15, 7 * PX);
    }

    /** The part {@code f0..f1} of one step of a row, cut straight across it, so that its edges stay on the next row's. */
    private void plank(double r0, double r1, double y, double b0, double b1, double f0, double f1, float[] tone) {
        double[] o0 = at(r1, y, b0), o1 = at(r1, y, b1), i0 = at(r0, y, b0), i1 = at(r0, y, b1);
        double from = (b0 * r1 * 16) % 16, len = (b1 - b0) * r1 * 16, deep = (r1 - r0) * 16;
        face(between(o0, o1, f0), between(o0, o1, f1), between(i0, i1, f1), between(i0, i1, f0),
                new double[] {from + len * f0, 0, from + len * f1, 0, from + len * f1, deep, from + len * f0, deep}, tone, BRONZE);
    }

    private static double[] between(double[] a, double[] b, double f) {
        return new double[] {a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f};
    }

    private void lobe(double turn, double far, double r, double y) {
        int steps = 20;
        double mx = Math.cos(turn) * far, mz = Math.sin(turn) * far;
        float[] top = {1.03F, 1.0F, 0.97F}, cut = {0.55F, 0.50F, 0.52F}, rim = {1.06F, 0.98F, 0.90F}, side = {0.80F, 0.74F, 0.76F};
        int from = out.size();
        for (int k = 0; k < steps; k++) {
            double b0 = TURN * k / steps, b1 = TURN * (k + 1) / steps;
            flat(0, r * 0.574, y, y, b0, b1, b0, b1, top, BRONZE);
            flat(r * 0.574, r * 0.574 + 0.08, y, y, b0, b1, b0, b1, cut, BRONZE);   // the circle cut into it
            flat(r * 0.574 + 0.08, r - 0.10, y, y, b0, b1, b0, b1, top, BRONZE);
            flat(r - 0.10, r, y, y - 1.2 * PX, b0, b1, b0, b1, rim, BRONZE);
            wall(r, 0, y - 1.2 * PX, b0, b1, true, side, BRONZE);
        }
        for (int i = from; i < out.size(); i++) {
            float[] p = out.get(i).at;
            for (int c = 0; c < 12; c += 3) {
                p[c] += (float) mx;
                p[c + 2] += (float) mz;
            }
        }
    }

    /** White stone and rainbow tile in turn, stepping down toward the pad. */
    private void middle() {
        int steps = 48;
        double[] r = {r(1.55), r(1.95), r(2.35), r(2.75), r(3.15), r(3.50)};
        double[] y = {3.0 * PX, 2.2 * PX, 4.0 * PX, 3.2 * PX, 5.0 * PX};
        for (int i = 0; i < 5; i++) for (int k = 0; k < steps; k++) {
            double b0 = TURN * k / steps, b1 = TURN * (k + 1) / steps;
            float[] tone = i % 2 == 0 ? new float[] {1.0F, 0.94F, 0.97F} : rainbow((k + 0.5) / steps * 2);
            flat(r[i], r[i + 1], y[i], y[i], b0, b1, b0, b1, tone, TILE);
            double inner = i == 0 ? 0 : y[i - 1];
            if (y[i] > inner) wall(r[i], inner, y[i], b0, b1, false, tone, TILE);        // the step up, seen from the middle
            else wall(r[i], y[i], inner, b0, b1, true, PLAIN, TILE);                    // the step down into a tile ring
            if (i == 4) wall(r[5], y[4], 6 * PX, b0, b1, false, new float[] {0.80F, 0.74F, 0.76F}, BRONZE);   // the disc's inner edge
        }
    }

    /** SR2's Ramp_PortalSurface: pale blue, pink, yellow, green and round again. */
    private static float[] rainbow(double t) {
        float[][] c = {{0.62F, 0.80F, 1.0F}, {1.0F, 0.70F, 0.88F}, {1.0F, 0.93F, 0.62F}, {0.68F, 1.0F, 0.80F}};
        t = (t - Math.floor(t)) * 4;
        int i = (int) t % 4;
        float f = (float) (t - (int) t);
        float[] a = c[i], b = c[(i + 1) % 4];
        return new float[] {a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f};
    }

    // ---- faces

    private static double[] at(double r, double y, double a) {
        return new double[] {Math.cos(a) * r, y, Math.sin(a) * r};
    }

    /** A face looking up between two radii: {@code i0..i1} the angles at the inner edge, {@code o0..o1} at the outer one. */
    private void flat(double r0, double r1, double y0, double y1, double i0, double i1, double o0, double o1, float[] tone, int picture) {
        // seen from above with the outer edge at the top, a growing angle (x toward z) runs to the right
        double from = (o0 * r1 * 16) % 16, len = (o1 - o0) * r1 * 16, v0 = picture == STONE ? 2 : 0, deep = (r1 - r0) * 16;
        double skew0 = (i0 - o0) * r1 * 16, skew1 = (i1 - o1) * r1 * 16;
        face(at(r1, y1, o0), at(r1, y1, o1), at(r0, y0, i1), at(r0, y0, i0),
                new double[] {from, v0, from + len, v0, from + len + skew1, v0 + deep, from + skew0, v0 + deep}, tone, picture);
    }

    /** An upright face on the circle {@code r} from y0 to y1, looking away from the middle or toward it. */
    private void wall(double r, double y0, double y1, double a0, double a1, boolean outward, float[] tone, int picture) {
        double from = (a0 * r * 16) % 16, len = (a1 - a0) * r * 16, h = (y1 - y0) * 16;
        double[] uv = {from, 0, from + len, 0, from + len, h, from, h};
        if (outward) face(at(r, y1, a1), at(r, y1, a0), at(r, y0, a0), at(r, y0, a1), uv, tone, picture);
        else face(at(r, y1, a0), at(r, y1, a1), at(r, y0, a1), at(r, y0, a0), uv, tone, picture);
    }

    private void face(double[] a, double[] b, double[] c, double[] d, double[] uv, float[] tone, int picture) {
        float[] p = new float[12], q = new float[8];
        double[][] v = {a, b, c, d};
        for (int i = 0; i < 4; i++) for (int k = 0; k < 3; k++) p[i * 3 + k] = (float) v[i][k];
        for (int i = 0; i < 8; i++) q[i] = (float) Math.max(0, Math.min(32, uv[i]));
        out.add(new Face(p, q, tone, picture));
    }
}
