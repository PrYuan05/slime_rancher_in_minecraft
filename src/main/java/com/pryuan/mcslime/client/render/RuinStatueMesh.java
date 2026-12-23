package com.pryuan.mcslime.client.render;

import com.pryuan.mcslime.block.RuinSlimeStatueBlock.Face;

/**
 * The carved stone slime of {@link RuinSlimeStatueRenderer}: our own round body (a turned egg, flat underneath) with each
 * face really cut into it, after SR2's ruinSlimeStatue01..06. One unit wide, standing on y 0, looking along +z. The cuts
 * are depths over the front view (x to the statue's left, y up); points are finest where the face is.
 */
public final class RuinStatueMesh {
    public static final float HEIGHT = 0.935F;
    /** The body's middle, which the statue leans round. */
    public static final float MIDDLE = 0.45F;
    /** Rows x columns of points: position, normal, shade (1 plain stone, darker down in a cut). */
    public final int rows, cols;
    public final float[] pos, nrm, shade;
    /** The side the stone is laid on from, by quad (row x columns + column): 0 x, 1 y, 2 z. Flat from six sides, so it never narrows to the top. */
    public final byte[] side;

    private static final RuinStatueMesh[][] CACHE = new RuinStatueMesh[2][Face.values().length];

    /** {@code detail} 1 close by, 0 from afar. */
    public static RuinStatueMesh of(Face face, int detail) {
        RuinStatueMesh m = CACHE[detail][face.ordinal()];
        return m != null ? m : (CACHE[detail][face.ordinal()] = new RuinStatueMesh(face, detail));
    }

    private RuinStatueMesh(Face face, int detail) {
        int k = detail == 1 ? 1 : 3;
        // columns: 96 across the front 150 degrees (the face), 42 round the back; rows: 12 under, 60 over the face, 12 on top
        int front = 96 / k, back = 42 / k, low = 12 / k, mid = 60 / k, top = 12 / k;
        cols = front + back + 1;
        rows = low + mid + top + 1;
        pos = new float[rows * cols * 3];
        nrm = new float[rows * cols * 3];
        shade = new float[rows * cols];
        side = new byte[rows * cols];
        double half = Math.toRadians(75);
        double[] lon = new double[cols];
        for (int c = 0; c < cols; c++) {
            lon[c] = c <= front ? -half + 2 * half * c / front : half + (2 * Math.PI - 2 * half) * (c - front) / back;
        }
        for (int r = 0; r < rows; r++) {
            double t = r <= low ? 0.30 * r / low : r <= low + mid ? 0.30 + 0.52 * (r - low) / mid : 0.82 + 0.18 * (r - low - mid) / top;
            double[] q = profile(t);
            for (int c = 0; c < cols; c++) {
                double sx = Math.sin(lon[c]), cz = Math.cos(lon[c]);
                double[] p = {q[0] * sx, q[1], q[0] * cz};
                double cut = cut(face, p[0], p[1], p[2]);
                // cuts go in toward the body's middle axis point at that height, levelled a little
                double[] in = {-p[0], (MIDDLE - p[1]) * 0.6, -p[2]};
                double n = Math.sqrt(in[0] * in[0] + in[1] * in[1] + in[2] * in[2]) + 1e-9;
                for (int a = 0; a < 3; a++) p[a] += in[a] / n * cut;
                double broken = breakOff(face, p);
                int i = r * cols + c;
                for (int a = 0; a < 3; a++) pos[i * 3 + a] = (float) p[a];
                shade[i] = (float) Math.max(0.30, 1.0 - 9.0 * Math.max(0, cut)) * (broken > 0 ? 1.06F : 1.0F);
            }
        }
        normals();
        for (int r = 0; r < rows - 1; r++) for (int c = 0; c < cols - 1; c++) {
            int a = r * cols + c, b = a + cols + 1;
            double[] w = new double[3];     // the side it faces most, its edge ragged so that no straight seam shows
            for (int i = 0; i < 3; i++) w[i] = Math.abs((pos[a * 3 + i] + pos[b * 3 + i]) / 2 - (i == 1 ? MIDDLE : 0)) + 0.030 * hash(r + 31 * i, c);
            side[a] = (byte) (w[1] >= w[0] && w[1] >= w[2] ? 1 : w[0] >= w[2] ? 0 : 2);
        }
    }

    /** Where point {@code i} is on the stone of a quad laid from side {@code s}, in width units. */
    public float u(int i, int s) { return pos[i * 3 + (s == 0 ? 2 : 0)]; }

    public float v(int i, int s) { return -pos[i * 3 + (s == 1 ? 2 : 1)]; }

    /** The turned outline at t 0 (under the middle) .. 1 (the top): {radius, height}. Within 0.02 of SR2's ruinSlimeStatue01..03. */
    private static double[] profile(double t) {
        final double foot = 0.24, wide = 0.40;
        if (t < 0.12) return new double[]{foot * t / 0.12, 0};
        if (t < 0.42) {
            double a = (t - 0.12) / 0.30 * Math.PI / 2;   // the foot curving out to the widest
            return new double[]{foot + (0.5 - foot) * Math.sin(a), wide * (1 - Math.cos(a))};
        }
        double a = (t - 0.42) / 0.58 * Math.PI / 2;       // the dome
        return new double[]{0.5 * Math.max(0, Math.cos(a)), wide + (HEIGHT - wide) * Math.sin(a)};
    }

    private static double step(double edge, double soft, double d) {
        double x = Math.max(0, Math.min(1, (edge - d) / soft + 0.5));
        return x * x * (3 - 2 * x);
    }

    private static double ellipse(double x, double y, double cx, double cy, double rx, double ry) {
        return (Math.hypot((x - cx) / rx, (y - cy) / ry) - 1) * Math.min(rx, ry);
    }

    /** Distance to an arc hung between (cx-w, cy) and (cx+w, cy), its middle {@code sag} lower. */
    private static double arc(double x, double y, double cx, double cy, double w, double sag) {
        double k = Math.max(-1, Math.min(1, (x - cx) / w));
        return Math.hypot(x - (cx + k * w), y - (cy - sag * (1 - k * k)));
    }

    private static double segment(double x, double y, double ax, double ay, double bx, double by) {
        double dx = bx - ax, dy = by - ay, k = Math.max(0, Math.min(1, ((x - ax) * dx + (y - ay) * dy) / (dx * dx + dy * dy)));
        return Math.hypot(x - ax - k * dx, y - ay - k * dy);
    }

    private static double path(double x, double y, double... p) {
        double d = 9;
        for (int i = 0; i + 3 < p.length; i += 2) d = Math.min(d, segment(x, y, p[i], p[i + 1], p[i + 2], p[i + 3]));
        return d;
    }

    /** How deep the stone is cut at a point of the plain body. */
    private static double cut(Face face, double x, double y, double z) {
        double d = 0;
        final double s = 0.014;
        if (z > 0.05) switch (face) {
            case LAUGHING -> {
                for (int e : new int[]{-1, 1}) d = Math.max(d, 0.055 * step(0, s, ellipse(x, y, e * 0.262, 0.607, 0.050, 0.060)));
                // the open mouth: wide, its upper lip dipping in the middle, a tongue inside
                double lip = 0.545 - 0.045 * Math.exp(-x * x / 0.008);
                double m = Math.max(ellipse(x, y, 0, 0.435, 0.225, 0.145), y - lip);
                double mouth = 0.115 * step(0, 0.03, m);
                mouth -= 0.050 * step(0, 0.03, ellipse(x, y, 0, 0.375, 0.095, 0.055)) * step(0, 0.03, m);
                d = Math.max(d, mouth);
            }
            case SMILING -> {
                for (int e : new int[]{-1, 1}) d = Math.max(d, 0.050 * step(0, s, ellipse(x, y, e * 0.255, 0.612, 0.046, 0.054)));
                d = Math.max(d, 0.034 * step(0.014, s, arc(x, y, 0, 0.545, 0.135, 0.042)));
            }
            case SLEEPING -> {
                for (int e : new int[]{-1, 1}) d = Math.max(d, 0.034 * step(0.013, s, arc(x, y, e * 0.29, 0.605, 0.062, -0.030)));
                d = Math.max(d, 0.032 * step(0.012, s, arc(x, y, 0, 0.605, 0.080, 0.030)));
            }
            case STARTLED -> {
                for (int e : new int[]{-1, 1}) {
                    double r = Math.hypot(x - e * 0.262, (y - 0.607) * 0.92);
                    d = Math.max(d, 0.042 * step(0.062, s, r) - 0.030 * step(0.036, s, r) + 0.030 * step(0.014, s, r));
                }
                d = Math.max(d, 0.050 * step(0.024, s, arc(x, y, 0, 0.440, 0.066, -0.040)));
                // a long split over the top, to the middle of the brow
                d = Math.max(d, 0.050 * step(0.022, 0.045, path(x, y, -0.02, 0.62, 0.05, 0.68, 0.09, 0.76, 0.15, 0.84, 0.20, 0.92)));
            }
            case SHATTERED -> {
                double r = Math.hypot(x + 0.265, y - 0.610);
                double lid = y - (0.665 + 0.55 * (-0.265 - x));     // an angry brow cut across the eye
                d = 0.050 * step(0, s, Math.max(r - 0.075, lid)) - 0.034 * step(0.024, s, Math.hypot(x + 0.262, y - 0.590));
                d = Math.max(d, 0.038 * step(0.013, s, arc(x, y, 0.03, 0.425, 0.080, -0.035)));
            }
            case CRACKED -> {
                d = 0.045 * step(0, s, ellipse(x, y, -0.255, 0.607, 0.046, 0.052));
                d = Math.max(d, 0.045 * step(0, s, ellipse(x, y, 0.255, 0.620, 0.062, 0.066)));
                d = Math.max(d, 0.040 * step(0.014, s, segment(x, y, -0.085, 0.530, 0.085, 0.522)));
                d = Math.max(d, 0.022 * step(0, 0.02, ellipse(x, y, 0.16, 0.365, 0.030, 0.026)));
            }
        }
        // a crack or two down the sides (every statue is old)
        double side = Math.abs(x);
        if (side > 0.3) {
            boolean left = x > 0;
            if (face == Face.CRACKED && left) d = Math.max(d, 0.040 * step(0.012, 0.014, path(z, y, 0.02, 0.80, -0.06, 0.70, -0.02, 0.60, -0.08, 0.48, -0.02, 0.36, -0.07, 0.24)));
            else if (face == Face.LAUGHING && left) d = Math.max(d, 0.026 * step(0.012, 0.014, path(z, y, 0.22, 0.36, 0.08, 0.38, -0.02, 0.42)));
            else if (face == Face.SMILING && !left) d = Math.max(d, 0.026 * step(0.011, 0.014, path(z, y, -0.24, 0.60, -0.27, 0.52, -0.20, 0.44)));
            else if (face == Face.SLEEPING && !left) d = Math.max(d, 0.022 * step(0.011, 0.014, path(z, y, -0.05, 0.50, -0.14, 0.40, -0.20, 0.38)));
        }
        return d;
    }

    /** The piece broken off, cut back to rough planes (two planes: the notch where both are passed); returns how much went. */
    private static double breakOff(Face face, double[] p) {
        double[][] planes = switch (face) {    // {nx, ny, nz, offset}: stone beyond n.p = offset is gone
            case SHATTERED -> new double[][]{{0.92, 0.38, 0.10, 0.275}, {0.24, 0.965, 0.05, 0.560}};
            case CRACKED -> new double[][]{{0.10, 0.99, 0.08, 0.775}, {0.93, 0.36, 0.10, 0.330}};
            case STARTLED -> new double[][]{{0.35, 0.93, -0.05, 0.800}, {0.90, -0.42, 0.10, -0.200}};
            default -> new double[0][];
        };
        double rough = 0.030 * facet(p[0] * 9 + 3.1, p[2] * 9 + 1.7) + 0.014 * facet(p[0] * 21, p[2] * 21 + p[1] * 9), least = 9;
        double[] cut = null;
        for (double[] n : planes) {
            double over = n[0] * p[0] + n[1] * p[1] + n[2] * p[2] - n[3] - rough;
            if (over <= 0) return 0;
            if (over < least) { least = over; cut = n; }
        }
        if (cut == null) return 0;
        for (int a = 0; a < 3; a++) p[a] -= cut[a] * least;
        return least;
    }

    /** Smooth value noise, -1..1. */
    private static double facet(double x, double y) {
        double fx = Math.floor(x), fy = Math.floor(y), ax = x - fx, ay = y - fy;
        return (hash(fx, fy) * (1 - ax) + hash(fx + 1, fy) * ax) * (1 - ay) + (hash(fx, fy + 1) * (1 - ax) + hash(fx + 1, fy + 1) * ax) * ay;
    }

    private static double hash(double x, double y) {
        double h = Math.sin(x * 127.1 + y * 311.7) * 43758.5453;
        return 2 * (h - Math.floor(h)) - 1;
    }

    private void normals() {
        for (int r = 0; r < rows - 1; r++) for (int c = 0; c < cols - 1; c++) {
            int a = r * cols + c, b = a + 1, d = a + cols, e = d + 1;
            float[] n = cross(a, e, b, d);
            for (int i : new int[]{a, b, d, e}) for (int k = 0; k < 3; k++) nrm[i * 3 + k] += n[k];
        }
        for (int r = 0; r < rows; r++) {            // the seam's two columns are one place
            int a = r * cols, b = a + cols - 1;
            for (int k = 0; k < 3; k++) nrm[a * 3 + k] = nrm[b * 3 + k] = nrm[a * 3 + k] + nrm[b * 3 + k];
        }
        for (int c = 0; c < cols; c++) {            // under the middle and the very top
            int a = c * 3, b = ((rows - 1) * cols + c) * 3;
            nrm[a] = nrm[a + 2] = 0;
            nrm[a + 1] = -1;
            if (nrm[b + 1] <= 0) nrm[b + 1] = 1;
        }
        for (int i = 0; i < nrm.length; i += 3) {
            float l = (float) Math.sqrt(nrm[i] * nrm[i] + nrm[i + 1] * nrm[i + 1] + nrm[i + 2] * nrm[i + 2]);
            if (l < 1e-9F) { nrm[i + 1] = 1; continue; }
            nrm[i] /= l;
            nrm[i + 1] /= l;
            nrm[i + 2] /= l;
        }
    }

    /** The outward normal (its length the area) of the quad with diagonals a-e and b-d. */
    private float[] cross(int a, int e, int b, int d) {
        float x1 = pos[e * 3] - pos[a * 3], y1 = pos[e * 3 + 1] - pos[a * 3 + 1], z1 = pos[e * 3 + 2] - pos[a * 3 + 2];
        float x2 = pos[d * 3] - pos[b * 3], y2 = pos[d * 3 + 1] - pos[b * 3 + 1], z2 = pos[d * 3 + 2] - pos[b * 3 + 2];
        return new float[]{y1 * z2 - z1 * y2, z1 * x2 - x1 * z2, x1 * y2 - y1 * x2};
    }
}
