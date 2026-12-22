package com.pryuan.mcslime.client.render;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

/**
 * The carved stone slime of {@link PlortStatueRenderer}, after SR2's plort statues (PlortSwitch_*): one round body with a
 * flat foot, a wide mouth cut into it holding a diamond frame for the plort, two eyes in sockets, and each slime's own
 * ears, wings, tail, spikes or puffs in stone. Every surface is built here from measured sizes (metres in SR2, standing on
 * y 0, looking along +z); {@link #BLOCKS} turns them into blocks. No Minecraft classes, so it can be previewed offline.
 */
public final class PlortStatueMesh {
    /** Blocks per unit: the body comes out as tall as the statue that stood here before (0.84), and just under one block wide. */
    public static final float BLOCKS = 0.31F;
    /** The middle of the plort in its frame, and half its height and width there. */
    public static final float PLORT_Y = 1.01F, PLORT_Z = 1.25F, PLORT_R = 0.40F;

    /** What a quad is made of. */
    public enum Slot { STONE, STONE_B, EYE, EYE_B, GLOW }

    /** What the statue wears besides the shared body. */
    public enum Kind { PLAIN, SHADOW, TWIN, SLOOMBER, HUNTER, ANGLER, BOOM, BATTY, ROCK, TABBY, HONEY, FLUTTER, PHOSPHOR, COTTON, RINGTAIL, SABER }

    /**
     * Floats per vertex: position, normal, shade (1 plain stone, darker down in a cut), side the stone is laid from (0 x, 1 y, 2 z),
     * and how much of the slime's colour is left on the stone there (0 bare .. 1).
     */
    public static final int STRIDE = 9;

    private static final PlortStatueMesh[][] CACHE = new PlortStatueMesh[2][Kind.values().length];

    private final Map<Slot, Buf> bufs = new EnumMap<>(Slot.class);
    /** What would reach under the statue's foot is laid flat here, a hair over the ground, and closes the shape from below. */
    private double ground = 0.005;
    /** 1 close by, 0 from afar. */
    private final int detail;
    /** Hunter's eyes sit in almond lids. */
    private final boolean hunter;
    /** Shadow's paint is still on its crown, thinning down to bare stone by the eyes. */
    private final boolean crown;

    public static PlortStatueMesh of(Kind kind, int detail) {
        PlortStatueMesh m = CACHE[detail][kind.ordinal()];
        return m != null ? m : (CACHE[detail][kind.ordinal()] = new PlortStatueMesh(kind, detail));
    }

    /** The quads made of {@code slot}, four vertices each of {@link #STRIDE} floats; empty when it has none. */
    public float[] quads(Slot slot) {
        Buf b = bufs.get(slot);
        return b == null ? new float[0] : b.a;
    }

    private static final class Buf {
        float[] a = new float[4096];
        int n;

        void add(double v) {
            if (n == a.length) a = Arrays.copyOf(a, n * 2);
            a[n++] = (float) v;
        }
    }

    private PlortStatueMesh(Kind kind, int detail) {
        this.detail = detail;
        hunter = kind == Kind.HUNTER;
        crown = kind == Kind.SHADOW;
        body(kind == Kind.TWIN);
        maw();
        eyes(kind == Kind.TWIN);
        switch (kind) {
            case TWIN -> twin();
            case SLOOMBER -> sloomber();
            case HUNTER -> hunter();
            case ANGLER -> angler();
            case BOOM -> boom();
            case BATTY -> batty();
            case ROCK -> rock();
            case TABBY -> tabby();
            case HONEY -> honey();
            case FLUTTER -> flutter();
            case PHOSPHOR -> phosphor();
            case COTTON -> cotton();
            case RINGTAIL -> ringtail();
            case SABER -> saber();
            case PLAIN, SHADOW -> { }
        }
        for (Buf b : bufs.values()) b.a = Arrays.copyOf(b.a, b.n);
    }

    // ---- the shared body ------------------------------------------------------------------------------------------

    private static final double WIDE_Y = 0.9, TOP = 2.72;

    /** The plain body's radius at height {@code y}. */
    private static double radius(double y) {
        double k = y < WIDE_Y ? (WIDE_Y - y) / WIDE_Y : (y - WIDE_Y) / (TOP - WIDE_Y);
        return y < WIDE_Y ? 1.58 - 0.38 * k * k : 1.58 * Math.sqrt(Math.max(0, 1 - k * k));
    }

    private static double smooth(double a, double b, double x) {
        double t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    private static double bump(double d) { return Math.exp(-d * d); }

    /** How far (x, y) is outside the mouth's edge, negative inside: a round mouth whose upper lip dips in the middle. */
    private static double mouth(double x, double y) {
        double r = (Math.hypot(x / 0.79, (y - 1.0) / 0.655) - 1) * 0.70;
        double lip = y - (1.60 - 0.13 * bump(x / 0.27) + 0.02 * bump((Math.abs(x) - 0.50) / 0.14));
        return Math.max(r, lip);        // the lip's line, not a rounded blend: its two corners are sharp
    }

    /** The front of the body at (x, y) and the shade there, {z, shade}; the mouth is cut out of it afterwards. */
    private double[] front(double x, double y, double z) {
        double shade = 1, brow = bump((y - 1.70) / 0.13) * bump(x / 0.62);
        z += 0.075 * brow;                                              // the upper lip juts out over the mouth
        for (int s : new int[]{-1, 1}) {                                // the eyes' sockets
            double u = s * x - 0.90, v = y - 1.565, d = Math.hypot(u / 0.80, v);
            if (hunter) {
                double a = (LID_COS * u / 0.86 + LID_SIN * v), b = LID_COS * v - LID_SIN * u / 0.86, l = Math.hypot(a, b);
                d = l < 1e-6 ? 0 : 0.275 * l / lens(a / l, b / l);
            }
            z -= 0.10 * (1 - smooth(0.20, 0.29, d));
            shade *= 1 - 0.42 * (1 - smooth(0.21, 0.28, d)) + 0.10 * bump((d - 0.31) / 0.04);
        }
        return new double[]{z, shade};
    }

    /** The body's surface in front at (x, y). */
    private double face(double x, double y) {
        double q = radius(y);
        return front(x, y, Math.sqrt(Math.max(0, q * q - x * x)))[0];
    }

    /** The mouth cut into the body: a raised rim, a wall going in, its floor, the diamond frame and the pit behind it. */
    private void maw() {
        int cols = detail == 1 ? 72 : 32;
        // {how far out from the middle against the edge, off the skin (or the depth itself, in the last two), shade}
        double[][] rows = {{1.065, -0.02, 1.0}, {1.045, 0.018, 1.10}, {1.015, 0.028, 1.12}, {0.985, 0.008, 0.90}, {0.955, 1.13, 0.42}, {0.93, 1.09, 0.50}, {0, 0.95, 0.60}};     // its floor falls away behind the pit: no two faces side by side
        double[][][] p = new double[rows.length][cols + 1][];
        double[][] shade = new double[rows.length][cols + 1];
        for (int c = 0; c <= cols; c++) {
            double a = 2 * Math.PI * (c % cols) / cols, dx = Math.cos(a), dy = Math.sin(a), lo = 0, hi = 1.2;
            for (int i = 0; i < 24; i++) {
                double m = (lo + hi) / 2;
                if (mouth(dx * m, 1 + dy * m) < 0) lo = m; else hi = m;
            }
            for (int r = 0; r < rows.length; r++) {
                // under the upper lip's dip the hollow goes up behind it, clear of the frame's top corner (seen from below)
                double k = lo * rows[r][0] + (r == 4 || r == 5 ? Math.max(0, 0.70 / (Math.abs(dx) + Math.abs(dy)) - lo * 0.93) : 0);
                double x = dx * k, y = 1 + dy * k;
                p[r][c] = new double[]{x, y, r < 4 ? face(x, y) + rows[r][1] : rows[r][1]};
                shade[r][c] = rows[r][2];
            }
        }
        grid(Slot.STONE, p, shade, true, false, null);
        double[][] ring = {{0.658, 0.98, 0.08}, {0.62, 1.215, 0.72}, {0.595, 1.24, 1.0}, {0.52, 1.24, 1.0}, {0.495, 1.215, 0.60}, {0.47, 1.085, 0.24}};
        double[][] dir = {{1, 0}, {0, 1}, {-1, 0}, {0, -1}};
        for (int k = 0; k < 4; k++) {
            double[] a = dir[k], b = dir[(k + 1) % 4];
            for (int i = 0; i + 1 < ring.length; i++) {
                double[] u = ring[i], v = ring[i + 1];
                quad(Slot.STONE, new double[][]{{a[0] * u[0], PLORT_Y + a[1] * u[0], u[1]}, {b[0] * u[0], PLORT_Y + b[1] * u[0], u[1]},
                        {b[0] * v[0], PLORT_Y + b[1] * v[0], v[1]}, {a[0] * v[0], PLORT_Y + a[1] * v[0], v[1]}}, null, new double[]{u[2], u[2], v[2], v[2]});
            }
            // the pit: four facets that would run to a point, clear of the mouth's floor behind them
            double[] m = {0, PLORT_Y, 1.0775}, e = {a[0] * 0.475, PLORT_Y + a[1] * 0.475, 1.09}, g = {b[0] * 0.475, PLORT_Y + b[1] * 0.475, 1.09};
            double q = k % 2 == 0 ? 0.54 : 0.46;
            quad(Slot.STONE, new double[][]{m, e, g, g}, null, new double[]{q * 0.7, q, q, q});
        }
    }

    /** Where Twin's two stones meet: x of the split by the angle over the body, from the foot in front to the foot behind. */
    private static final double[][] SPLIT = {{-90, 0.55}, {-31, 0.66}, {-22, 0.95}, {-2, 1.07}, {9, 1.06}, {15, 0.71}, {26, 0.46}, {36, 0.46}, {44, 0.36},
            {51, 0.11}, {58, -0.07}, {65, -0.14}, {74, -0.11}, {81, 0}, {88, 0.22}, {95, 0.32}, {104, 0.34}, {113, 0.30}, {121, 0.12}, {125, 0},
            {145, -0.40}, {163, -0.82}, {185, -0.86}, {207, -0.78}, {270, -0.55}};

    private static double split(double x, double y, double z) {
        double a = Math.toDegrees(Math.atan2(y - 1, z));
        if (a < -90) a += 360;
        for (int i = 1; i < SPLIT.length; i++) if (a <= SPLIT[i][0]) {
            double k = (a - SPLIT[i - 1][0]) / (SPLIT[i][0] - SPLIT[i - 1][0]);
            return x - SPLIT[i - 1][1] - k * (SPLIT[i][1] - SPLIT[i - 1][1]);
        }
        return x + 0.55;
    }

    private void body(boolean twin) {
        // heights: a few under the mouth, fine over the face, then by angle over the crown; columns: fine across the face
        int low = detail == 1 ? 6 : 3, mid = detail == 1 ? 30 : 12, top = detail == 1 ? 14 : 6;
        int face = detail == 1 ? 56 : 22, back = detail == 1 ? 36 : 14;
        int rows = low + mid + top + 1, cols = face + back;
        double[][][] p = new double[rows + 1][cols + 1][];
        double[][] shade = new double[rows + 1][cols + 1];
        final double lo = 0.30, hi = 1.95, half = Math.toRadians(54);
        for (int r = 0; r <= rows; r++) {
            double y;
            if (r <= 1) y = 0.01;                                       // the foot, a hair over the ground it stands on
            else if (r - 1 <= low) y = 0.01 + (lo - 0.01) * (r - 1) / low;
            else if (r - 1 <= low + mid) y = lo + (hi - lo) * (r - 1 - low) / mid;
            else {
                double a0 = Math.asin((hi - WIDE_Y) / (TOP - WIDE_Y)), a = a0 + (Math.PI / 2 - a0) * (r - 1 - low - mid) / top;
                y = WIDE_Y + (TOP - WIDE_Y) * Math.sin(a);
            }
            double q = r == 0 ? 0 : radius(y);
            for (int c = 0; c <= cols; c++) {
                double a = c <= face ? -half + 2 * half * c / face : half + 2 * (Math.PI - half) * (c - face) / back;
                double x = q * Math.sin(a), z = q * Math.cos(a), s = 1;
                if (z > 0.2 && r > 0) {
                    double[] f = front(x, y, z);
                    double k = smooth(0.2, 0.5, z);
                    z += (f[0] - z) * k;
                    s = 1 + (f[1] - 1) * k;
                }
                if (twin) s *= 1 - 0.55 * bump(split(x, y, z) / 0.035);
                p[r][c] = new double[]{x, y, z};
                shade[r][c] = s;
            }
        }
        grid(Slot.STONE, p, shade, true, false, twin ? Slot.STONE_B : Slot.STONE);
    }

    private void eyes(boolean twin) {
        for (int s : new int[]{-1, 1}) {
            double[] out = norm(s * 0.62, 0.22, 0.76), up = norm(cross(out, new double[]{0.76 * s, 0, -0.62}));
            if (up[1] < 0) up = mul(up, -1);
            lids(s);
            gem(twin && s > 0 ? Slot.EYE_B : Slot.EYE, new double[]{s * 0.90, 1.565, 1.075}, norm(cross(out, up)), out, up, hunter ? 0.235 : 0.205, 0.145);
        }
    }

    /** Hunter's lids, round as an eye drawn wide open (user 2026-12-22): half as long and half as high, and their slight tilt up and outward. */
    private static final double LID_LONG = 0.35, LID_HIGH = 0.262, LID_SIN = 0.12, LID_COS = 0.993;

    /** How far Hunter's lids' edge is from the eye's middle in the direction (x, y): two arcs, meeting in a corner on either side. */
    private static double lens(double x, double y) {
        double r = (LID_LONG * LID_LONG + LID_HIGH * LID_HIGH) / (2 * LID_HIGH), c = (r - LID_HIGH) * Math.abs(y);
        return -c + Math.sqrt(c * c + r * r - (r - LID_HIGH) * (r - LID_HIGH));
    }

    /** The carved ridge round an eye. */
    private void lids(int s) {
        int cols = detail == 1 ? hunter ? 48 : 32 : hunter ? 20 : 14;
        double[][] rows = {{0.90, -0.03, 0.62}, {0.97, 0.014, 1.05}, {1.06, 0.022, 1.12}, {1.16, -0.02, 1.0}};
        double[][][] p = new double[rows.length][cols + 1][];
        double[][] shade = new double[rows.length][cols + 1];
        for (int c = 0; c <= cols; c++) {
            double a = 2 * Math.PI * (c % cols) / cols, u = 0.275 * Math.cos(a), v = 0.275 * Math.sin(a);
            if (hunter) {
                double l = lens(Math.cos(a), Math.sin(a)), x = l * Math.cos(a), y = l * Math.sin(a);
                u = LID_COS * x - LID_SIN * y;
                v = LID_COS * y + LID_SIN * x;
            }
            for (int r = 0; r < rows.length; r++) {
                double x = s * (0.90 + u * 0.86 * rows[r][0]), y = 1.565 + v * rows[r][0], q = radius(y);
                double z = Math.sqrt(Math.max(0, q * q - x * x)) + 0.075 * bump((y - 1.70) / 0.13) * bump(x / 0.62) + rows[r][1];
                p[r][c] = new double[]{x, y, z};
                shade[r][c] = rows[r][2];
            }
        }
        grid(Slot.STONE, p, shade, true, s > 0, null);
    }

    // ---- what each slime wears --------------------------------------------------------------------------------------

    private void twin() {
        ball(Slot.STONE_B, -1.61, 0.525, 0.885, 0.53);
        ball(Slot.STONE, 1.62, 1.965, -0.67, 0.60);
    }

    /** A cloud curled round the foot, biggest behind, dwindling to the front on both sides. */
    private void sloomber() {
        double[][] puffs = {{-0.53, 0.71, -0.81, 1.25, 0.97, 1.15, 0.87}, {0.89, 0.47, -0.57, 0.91, 0.80, 1.11, 0.62}, {-1.52, 0.42, 0.22, 0.46, 0.55, 0.69, 0.18},
                {-0.96, 0.15, 1.07, 0.36, 0.35, 0.25, -0.28}, {1.40, 0.28, 0.0, 0.28, 0.50, 0.80, -0.31}, {1.18, 0.30, 0.95, 0.53, 0.48, 0.41, 0.55},
                {0.55, 0.08, 1.31, 0.40, 0.26, 0.18, 0.31}, {-1.30, 0.22, 0.72, 0.34, 0.36, 0.40, 0.1}};
        ground = 0.01;              // the body's own foot
        for (double[] q : puffs) {
            ground += 0.004;        // each on its own, or the undersides of two that meet would share a plane
            double c = Math.cos(q[6]), s = Math.sin(q[6]);
            ellipsoid(Slot.STONE, new double[]{q[0], q[1], q[2]}, new double[]{c, 0, -s}, new double[]{0, 1, 0}, new double[]{s, 0, c}, q[3], q[4], q[5], 2);
        }
    }

    private static final double[][] CAT_L = {{1.40, 1.55, -0.32}, {1.43, 1.70, -0.39}, {1.56, 1.88, -0.49}, {1.60, 2.08, -0.57}, {1.59, 2.29, -0.63}, {1.57, 2.51, -0.67}, {1.51, 2.73, -0.62}, {1.46, 2.90, -0.58}, {1.40, 3.08, -0.52}};
    private static final double[][] CAT_R = {{0.80, 1.70, -0.32}, {0.72, 1.89, -0.29}, {0.63, 2.12, -0.22}, {0.56, 2.35, -0.05}, {0.72, 2.48, 0.15}, {0.83, 2.67, 0.06}, {0.97, 2.85, -0.11}, {1.15, 2.97, -0.30}, {1.38, 3.09, -0.51}};

    private void tabby() {
        for (int s : new int[]{-1, 1}) shell(Slot.STONE, s, CAT_L, CAT_R, new double[]{0.51, -0.21, 0.83},
                new double[]{-0.05, -0.10, -0.14, -0.16, -0.14, -0.10, -0.04, 0, 0}, new double[]{-0.40, -0.44, -0.53, -0.59, -0.62, -0.53, -0.35, -0.18, 0}, 0.06);
        tube(Slot.STONE, 1, new double[][]{{0, 0.05, -0.71, 0.06, 0.06}, {0, 0.28, -1.21, 0.24, 0.24}, {0, 0.50, -1.54, 0.35, 0.33}, {0, 0.72, -1.85, 0.45, 0.42},
                {0, 0.90, -2.20, 0.47, 0.45}, {0, 1.01, -2.50, 0.38, 0.38}, {0, 1.06, -2.74, 0.16, 0.16}}, new double[]{1, 0, 0});
    }

    private void hunter() {
        double[][] l = {{1.46, 1.55, -0.35}, {1.50, 1.68, -0.42}, {1.69, 1.83, -0.54}, {1.71, 2.03, -0.61}, {1.69, 2.24, -0.68}, {1.66, 2.45, -0.71}, {1.61, 2.67, -0.70}, {1.53, 2.90, -0.65}, {1.59, 3.10, -0.63}, {1.57, 3.24, -0.58}, {1.50, 3.33, -0.52}};
        double[][] r = {{0.80, 1.70, -0.32}, {0.72, 1.90, -0.29}, {0.62, 2.14, -0.22}, {0.55, 2.37, -0.10}, {0.66, 2.56, 0.0}, {0.86, 2.71, 0.02}, {0.99, 2.88, -0.13}, {1.16, 3.03, -0.32}, {1.30, 3.18, -0.38}, {1.38, 3.27, -0.45}, {1.48, 3.34, -0.51}};
        for (int s : new int[]{-1, 1}) {
            shell(Slot.STONE, s, l, r, new double[]{0.54, -0.08, 0.84}, new double[]{-0.05, -0.10, -0.14, -0.16, -0.14, -0.12, -0.06, 0, 0.08, 0.06, 0},
                    new double[]{-0.36, -0.40, -0.48, -0.59, -0.63, -0.60, -0.46, -0.28, -0.22, -0.16, 0}, 0.06);
            // two tufts at the ear's outer foot
            spike(Slot.STONE, s, new double[]{1.77, 1.92, -0.66}, new double[]{1.50, 2.08, -0.56}, 0.13, 5, 3);
            spike(Slot.STONE, s, new double[]{1.72, 1.64, -0.52}, new double[]{1.44, 1.84, -0.48}, 0.13, 5, 4);
        }
        tube(Slot.STONE, 1, new double[][]{{0, 0.0, -0.71, 0.10, 0.10}, {0, 0.30, -1.05, 0.25, 0.25}, {0, 0.62, -1.52, 0.41, 0.34}, {0, 0.76, -2.10, 0.50, 0.46},
                {0, 0.80, -2.66, 0.60, 0.58}, {0, 0.80, -3.10, 0.56, 0.52}, {0, 0.76, -3.50, 0.36, 0.34}, {0, 0.78, -3.72, 0.12, 0.12}}, new double[]{1, 0, 0});
        double[][] tufts = {{-0.09, 0.84, -4.12, 0, 0.84, -3.45, 0.24}, {0.37, 0.42, -3.69, 0.20, 0.66, -3.20, 0.22}, {-0.37, 0.57, -3.70, -0.20, 0.72, -3.22, 0.22}, {0.04, 1.65, -3.36, 0, 1.18, -2.86, 0.28},
                {-0.06, 0.16, -3.45, 0, 0.50, -3.05, 0.24}, {0.49, 1.16, -3.39, 0.28, 0.98, -2.95, 0.24}, {-0.47, 1.16, -3.37, -0.28, 0.98, -2.95, 0.24}, {-0.43, 0.30, -3.19, -0.28, 0.55, -2.80, 0.24}, {0.43, 0.30, -3.19, 0.28, 0.55, -2.80, 0.24}};
        for (int i = 0; i < tufts.length; i++) {
            double[] q = tufts[i];
            spike(Slot.STONE, 1, new double[]{q[0], q[1], q[2]}, new double[]{q[3], q[4], q[5]}, q[6], 6, i);
        }
    }

    private void angler() {
        final double[] x = {1, 0, 0};
        ball(Slot.STONE, 0, 3.115, 2.66, 0.425);
        tube(Slot.STONE, 1, new double[][]{{0, 2.18, 0.86, 0.24, 0.17}, {0, 2.42, 0.97, 0.21, 0.16}, {0, 2.66, 1.16, 0.15, 0.13}, {0, 2.88, 1.43, 0.13, 0.12}, {0, 3.02, 1.72, 0.13, 0.12},
                {0, 3.10, 2.00, 0.13, 0.12}, {0, 3.13, 2.30, 0.13, 0.12}}, x);
        // the back fin's two leaves, the tail's three, two small fins on each side: {ra across the leaf, rb its thickness}
        tube(Slot.STONE, 1, new double[][]{{0, 2.36, 0.74, 0.10, 0.08}, {0, 2.52, 0.62, 0.31, 0.18}, {0, 2.74, 0.40, 0.34, 0.195}, {0, 2.91, 0.13, 0.32, 0.19}, {0, 3.07, -0.09, 0.25, 0.16}, {0, 3.17, -0.30, 0.16, 0.11}, {0, 3.24, -0.44, 0.04, 0.04}}, x);
        tube(Slot.STONE, 1, new double[][]{{0, 2.45, 0.10, 0.14, 0.12}, {0, 2.55, -0.10, 0.36, 0.25}, {0, 2.66, -0.42, 0.42, 0.265}, {0, 2.80, -0.69, 0.39, 0.24}, {0, 2.94, -0.95, 0.30, 0.21}, {0, 3.03, -1.19, 0.19, 0.15}, {0, 3.09, -1.34, 0.05, 0.05}}, x);
        leaf(new double[]{0, 0.86, -0.1}, new double[]{0, 1.55, -3.18}, 0.40, 0.355);
        leaf(new double[]{0, 0.84, -0.2}, new double[]{0, 1.82, -2.64}, 0.39, 0.29);
        leaf(new double[]{0, 0.72, -0.3}, new double[]{0, 1.00, -2.94}, 0.365, 0.27);
        for (int s : new int[]{-1, 1}) {
            tube(Slot.STONE, s, new double[][]{{1.05, 0.80, 0.60, 0.08, 0.06}, {1.27, 0.83, 0.36, 0.24, 0.16}, {1.52, 0.88, 0.08, 0.30, 0.19}, {1.76, 0.94, -0.24, 0.29, 0.19}, {1.92, 0.98, -0.52, 0.20, 0.14}, {1.99, 1.00, -0.67, 0.05, 0.05}}, new double[]{0.62, -0.62, 0.45});
            tube(Slot.STONE, s, new double[][]{{1.35, 1.12, 0.26, 0.06, 0.05}, {1.50, 1.18, 0.02, 0.19, 0.13}, {1.65, 1.24, -0.28, 0.22, 0.15}, {1.74, 1.28, -0.50, 0.14, 0.11}, {1.78, 1.30, -0.62, 0.04, 0.04}}, new double[]{0.68, -0.60, 0.40});
        }
    }

    private void leaf(double[] a, double[] b, double wide, double thick) {
        double[] t = {0, 0.12, 0.28, 0.45, 0.62, 0.78, 0.90, 0.97, 1}, w = {0.30, 0.45, 0.62, 0.82, 0.97, 1.0, 0.82, 0.50, 0.12};
        double[][] p = new double[t.length][];
        for (int i = 0; i < t.length; i++) p[i] = new double[]{0, a[1] + (b[1] - a[1]) * Math.pow(t[i], 1.25), a[2] + (b[2] - a[2]) * t[i], wide * w[i], thick * w[i]};
        tube(Slot.STONE, 1, p, new double[]{1, 0, 0});
    }

    private void batty() {
        double[][] l = {{1.34, 1.40, -0.40}, {1.37, 1.63, -0.40}, {1.39, 1.91, -0.41}, {1.37, 2.22, -0.41}, {1.29, 2.51, -0.38}, {1.17, 2.78, -0.37}, {0.95, 3.03, -0.40}, {0.76, 3.23, -0.36}, {0.62, 3.35, -0.28}, {0.48, 3.40, -0.24}};
        double[][] r = {{0.70, 1.40, -0.98}, {0.70, 1.55, -1.01}, {0.62, 1.78, -1.03}, {0.51, 2.02, -0.94}, {0.38, 2.26, -0.78}, {0.25, 2.50, -0.55}, {0.26, 2.79, -0.38}, {0.29, 3.06, -0.27}, {0.34, 3.24, -0.23}, {0.46, 3.40, -0.24}};
        double[] n = {0.33, 0.01, 0.94};
        for (int s : new int[]{-1, 1}) {
            shell(Slot.STONE, s, l, r, n, new double[]{0.75, 0.86, 0.94, 0.92, 0.72, 0.52, 0.40, 0.29, 0.16, 0}, new double[]{-0.22, -0.24, -0.29, -0.30, -0.33, -0.38, -0.32, -0.23, -0.15, 0}, 0);
            shell(Slot.STONE, s, new double[][]{{1.28, 0.88, -0.30}, {1.42, 0.97, -0.42}, {1.60, 1.04, -0.53}, {1.78, 1.11, -0.62}, {1.96, 1.15, -0.72}, {2.11, 1.18, -0.80}, {2.29, 1.40, -0.75}, {2.45, 1.55, -0.70}, {2.62, 1.68, -0.65}, {2.79, 1.80, -0.58}, {2.88, 1.88, -0.55}},
                    new double[][]{{1.20, 1.18, -0.14}, {1.29, 1.31, -0.15}, {1.42, 1.52, -0.13}, {1.55, 1.72, -0.12}, {1.70, 1.87, -0.12}, {1.87, 1.98, -0.15}, {2.06, 2.03, -0.20}, {2.27, 2.05, -0.27}, {2.48, 2.05, -0.34}, {2.72, 1.98, -0.51}, {2.88, 1.90, -0.55}},
                    new double[]{0.34, -0.52, 0.78}, fill(11, 0.11), fill(11, -0.11), -1);
        }
    }

    /** {apex, foot, radius of the foot}, the big two first. */
    private static final double[][] SPIKES = {{-1.28, 3.03, 0.07, -0.82, 2.10, 0.12, 0.47}, {1.19, 2.97, -0.30, 0.84, 2.08, -0.10, 0.46}, {1.18, 2.43, -1.25, 0.84, 1.98, -0.72, 0.38}, {0.29, 2.87, -1.15, 0.18, 2.18, -0.82, 0.34},
            {-1.13, 2.40, -1.11, -0.80, 1.95, -0.72, 0.38}, {-0.51, 2.21, -1.63, -0.36, 1.92, -0.98, 0.40}, {-0.10, 2.97, -0.49, -0.04, 2.40, -0.30, 0.42}, {0.47, 2.23, -1.48, 0.38, 1.92, -0.94, 0.40}, {1.17, 0.47, 1.37, 0.92, 0.55, 1.05, 0.27},
            {-0.33, 2.58, 1.11, -0.27, 2.18, 0.86, 0.24}, {1.04, 1.36, -1.51, 0.80, 1.24, -1.18, 0.33}, {0.69, 2.66, -0.65, 0.54, 2.18, -0.40, 0.32}, {-1.10, 0.20, 1.08, -0.80, 0.36, 0.85, 0.27}, {1.67, 1.60, -0.03, 1.36, 1.48, 0.0, 0.25},
            {-1.68, 1.58, -0.01, -1.32, 1.46, 0.05, 0.28}, {-1.02, 1.61, -1.26, -0.85, 1.42, -0.98, 0.27}, {-0.70, 2.51, -0.56, -0.60, 2.15, -0.42, 0.26}, {0.21, 2.50, 0.64, 0.20, 2.30, 0.56, 0.18},
            {0.22, 2.93, -0.72, 0.18, 2.35, -0.45, 0.36}, {0.86, 2.42, -1.42, 0.66, 1.96, -0.92, 0.38}, {-0.62, 2.62, -1.05, -0.48, 2.12, -0.75, 0.40}, {-0.05, 2.52, -1.42, -0.04, 2.06, -1.00, 0.38}, {-1.25, 2.42, -0.55, -0.92, 2.02, -0.35, 0.34}, {1.36, 2.14, -0.74, 1.02, 1.88, -0.52, 0.33}};

    private void rock() {
        for (int i = 0; i < SPIKES.length; i++) {
            double[] q = SPIKES[i];
            spike(Slot.STONE, 1, new double[]{q[0], q[1], q[2]}, new double[]{q[3], q[4], q[5]}, q[6] * (i > 1 && i < 8 ? 1.28 : 1.12), i < 8 ? 7 : 6, i);
        }
    }

    /** Glowing cracks over the stone: {degrees round from the front, height, half width} along each. */
    private void boom() {
        // SR2's: one long crack down its right side with two forks, a short one over each eye, one out of the mouth
        double[][][] veins = {
                {{-24, 2.22, 0.010}, {-34, 2.24, 0.030}, {-50, 2.28, 0.018}, {-70, 2.36, 0.022}}, {{-73, 2.38, 0.020}, {-71, 2.10, 0.018}, {-74, 1.80, 0.015}, {-86, 1.40, 0.018}, {-74, 1.14, 0.024}, {-66, 0.90, 0.034}, {-69, 0.70, 0.022}, {-73, 0.56, 0.030}, {-60, 0.34, 0.006}},
                {{-66, 0.90, 0.028}, {-54, 0.90, 0.026}, {-39, 0.86, 0.006}}, {{-70, 2.10, 0.018}, {-54, 2.02, 0.012}, {-44, 2.10, 0.004}}, {{-72, 2.36, 0.022}, {-92, 2.48, 0.020}, {-120, 2.42, 0.006}},
                {{18, 2.15, 0.004}, {26, 2.17, 0.014}, {35, 2.22, 0.004}}, {{74, 2.16, 0.006}, {67, 2.30, 0.034}, {82, 2.48, 0.020}, {110, 2.56, 0.006}},
                {{33, 0.80, 0.014}, {40, 0.76, 0.024}, {52, 0.80, 0.022}, {65, 0.98, 0.026}, {62, 1.30, 0.006}}, {{65, 0.98, 0.022}, {78, 0.90, 0.026}, {92, 0.96, 0.006}},
                {{-9, 0.29, 0.006}, {-16, 0.24, 0.018}, {-24, 0.22, 0.022}, {-28, 0.09, 0.006}},
                {{-100, 1.62, 0.006}, {-114, 1.72, 0.036}, {-130, 1.62, 0.030}, {-146, 1.74, 0.042}, {-162, 1.64, 0.028}, {-180, 1.72, 0.036}, {-196, 1.62, 0.006}},
                {{-146, 1.74, 0.038}, {-142, 1.94, 0.028}, {-152, 2.12, 0.034}, {-146, 2.30, 0.006}}, {{120, 1.10, 0.006}, {134, 1.22, 0.034}, {148, 1.12, 0.028}, {162, 1.24, 0.036}, {176, 1.10, 0.006}},
                {{148, 1.12, 0.030}, {150, 0.92, 0.024}, {142, 0.74, 0.006}}, {{-120, 0.86, 0.006}, {-134, 0.76, 0.032}, {-150, 0.86, 0.030}, {-166, 0.74, 0.006}}, {{-62, 1.62, 0.006}, {-70, 1.76, 0.030}, {-64, 1.92, 0.034}, {-74, 2.08, 0.006}}};
        for (double[][] v : veins) vein(v);
        // and from a spark down in the plort's pit, over the frame to the lip: {x, y, depth, half width}
        double[][] v = {{-0.10, 1.24, 1.12, 0.004}, {-0.10, 1.10, 1.12, 0.022}, {-0.09, 1.00, 1.115, 0.060}, {0.06, 0.985, 1.115, 0.026}, {0.20, 0.92, 1.12, 0.018}, {0.325, 0.855, 1.125, 0.022},
                {0.36, 0.845, 1.273, 0.022}, {0.415, 0.82, 1.273, 0.022}, {0.45, 0.81, 1.105, 0.022}, {0.58, 0.815, 1.105, 0.020}, {0.70, 0.825, 1.115, 0.024}};
        for (int k = 0; k + 1 < v.length; k++) for (int h = 0; h < 2; h++) {
            double[][] p = new double[4][];         // wound to be seen from the front: the game lights the other side as a back
            for (int c = 0; c < 4; c++) {
                int at = c < 2 ? k : k + 1, a = Math.max(0, at - 1), b = Math.min(v.length - 1, at + 1);
                double dx = v[b][0] - v[a][0], dy = v[b][1] - v[a][1], l = Math.hypot(dx, dy), off = (c == 0 || c == 3 ? h : h - 1) * v[at][3];
                p[c] = new double[]{v[at][0] - dy / l * off, v[at][1] + dx / l * off, v[at][2]};
            }
            quad(Slot.GLOW, p, new double[][]{{0, 0, 1}, {0, 0, 1}, {0, 0, 1}, {0, 0, 1}}, new double[]{h == 0 ? 1 : 0.6, h == 0 ? 0.6 : 1, h == 0 ? 0.6 : 1, h == 0 ? 1 : 0.6});
        }
    }

    private void vein(double[][] v) {
        double[][] last = null;
        int cuts = detail == 1 ? 5 : 2;
        for (int i = 0; i + 1 < v.length; i++) for (int k = i == 0 ? 0 : 1; k <= cuts; k++) {
            double t = (double) k / cuts, a = v[i][0] + (v[i + 1][0] - v[i][0]) * t, y = v[i][1] + (v[i + 1][1] - v[i][1]) * t, w = v[i][2] + (v[i + 1][2] - v[i][2]) * t;
            double da = Math.toRadians(v[i + 1][0] - v[i][0]) * radius(y), dy = v[i + 1][1] - v[i][1], l = Math.hypot(da, dy);
            double[][] now = {onBody(a - Math.toDegrees(dy / l * w / radius(y)), y + da / l * w), onBody(a, y), onBody(a + Math.toDegrees(dy / l * w / radius(y)), y - da / l * w)};
            if (last != null) {
                double[] n0 = norm(last[0][0], (last[0][1] - 1) * 0.8, last[0][2]), n1 = norm(now[0][0], (now[0][1] - 1) * 0.8, now[0][2]);
                for (int h = 0; h < 2; h++) quad(Slot.GLOW, new double[][]{last[h], last[h + 1], now[h + 1], now[h]}, new double[][]{n0, n0, n1, n1}, new double[]{0.6 + 0.4 * h, 1 - 0.4 * h, 1 - 0.4 * h, 0.6 + 0.4 * h});
            }
            last = now;
        }
    }

    /** A point just over the carved body, {@code deg} round from the front at height {@code y}. */
    private double[] onBody(double deg, double y) {
        double a = Math.toRadians(deg), q = radius(y) + 0.033, x = q * Math.sin(a), z = q * Math.cos(a);
        if (z > 0.2) z += (front(x, y, z)[0] - z) * smooth(0.2, 0.5, z);
        return new double[]{x, y, z};
    }

    /** Three honeycomb cells on the brow. */
    private void honey() {
        double[] n = norm(0, 0.76, 0.65), up = norm(0, 0.65, -0.76);
        for (double[] at : new double[][]{{-0.345, 0.30}, {0.345, 0.30}, {0, -0.30}}) {
            double[] c = add(new double[]{at[0], 2.235, 1.065}, mul(up, at[1]));
            double[][] top = new double[6][], edge = new double[6][], foot = new double[6][];
            for (int i = 0; i < 6; i++) {
                double a = Math.PI / 3 * i + Math.PI / 6;
                double[] out = add(new double[]{Math.cos(a), 0, 0}, mul(up, Math.sin(a)));
                top[i] = add(c, add(mul(out, 0.355), mul(n, 0.075)));
                edge[i] = add(c, add(mul(out, 0.385), mul(n, 0.045)));
                foot[i] = add(c, add(mul(out, 0.385), mul(n, -0.22)));
            }
            for (int i = 0; i < 6; i++) {
                int j = (i + 1) % 6;
                quad(Slot.STONE, new double[][]{foot[i], foot[j], edge[j], edge[i]}, null, new double[]{0.62, 0.62, 0.95, 0.95});
                quad(Slot.STONE, new double[][]{edge[i], edge[j], top[j], top[i]}, null, new double[]{1.08, 1.08, 1.08, 1.08});
            }
            for (int i = 0; i < 4; i += 2) quad(Slot.STONE, new double[][]{top[0], top[i + 1], top[i + 2], top[(i + 3) % 6]}, null, new double[]{1, 1, 1, 1});
        }
    }

    /**
     * Not one of SR2's: the slime's own two flat tusks, grown from under the upper lip's corners and bent in at the tips, one on
     * either side of the plort so that they never hide it, and the two marks over its eyes.
     */
    private void saber() {
        for (int s : new int[]{-1, 1}) {
            tube(Slot.STONE, s, new double[][]{{0.55, 1.58, 1.20, 0.13, 0.05}, {0.56, 1.44, 1.32, 0.155, 0.075}, {0.58, 1.24, 1.45, 0.155, 0.085}, {0.585, 1.01, 1.515, 0.125, 0.08},
                    {0.56, 0.78, 1.525, 0.075, 0.058}, {0.52, 0.55, 1.50, 0.014, 0.014}}, norm(0.38, 0, 0.92));
            double x = s * 0.50, y = 2.06, q = radius(y);
            double[] out = norm(x, 0.87, Math.sqrt(q * q - x * x)), along = norm(cross(out, norm(s * 0.35, 1, 0)));
            ellipsoid(Slot.STONE, new double[]{x, y, Math.sqrt(q * q - x * x)}, along, norm(cross(out, along)), out, 0.125, 0.18, 0.06, 1);
        }
    }

    /** Two tall rabbit ears and a round tail. */
    private void cotton() {
        double[][] mid = {{0.36, 2.40, -0.06, 0.24}, {0.35, 2.74, -0.07, 0.31}, {0.39, 2.96, -0.09, 0.34}, {0.44, 3.18, -0.11, 0.37}, {0.47, 3.40, -0.13, 0.39}, {0.50, 3.62, -0.15, 0.405}, {0.52, 3.84, -0.18, 0.405},
                {0.53, 4.06, -0.21, 0.395}, {0.54, 4.28, -0.24, 0.365}, {0.54, 4.50, -0.29, 0.30}, {0.54, 4.66, -0.34, 0.20}, {0.54, 4.75, -0.38, 0.05}};
        double[][] l = new double[mid.length][], r = new double[mid.length][];
        double[] front = new double[mid.length], back = new double[mid.length];
        for (int i = 0; i < mid.length; i++) {
            l[i] = new double[]{mid[i][0] + mid[i][3], mid[i][1], mid[i][2]};
            r[i] = new double[]{mid[i][0] - mid[i][3], mid[i][1], mid[i][2]};
            front[i] = -0.18 * mid[i][3];
            back[i] = -0.58 * mid[i][3];
        }
        for (int s : new int[]{-1, 1}) shell(Slot.STONE, s, l, r, new double[]{0, 0.1, 1}, front, back, 0.06);
        ball(Slot.STONE, 0, 0.55, -1.65, 0.53);
    }

    /** Small round ears under a great tail curled right over the head. */
    private void ringtail() {
        double[][] mid = {{0.86, 1.70, -0.38, 0.22}, {0.90, 1.87, -0.42, 0.40}, {0.96, 1.97, -0.42, 0.45}, {1.02, 2.10, -0.44, 0.48}, {1.10, 2.24, -0.48, 0.47}, {1.18, 2.38, -0.53, 0.42}, {1.26, 2.50, -0.57, 0.35}, {1.33, 2.62, -0.61, 0.24}, {1.38, 2.70, -0.64, 0.06}};
        double[][] l = new double[mid.length][], r = new double[mid.length][];
        double[] front = new double[mid.length], back = new double[mid.length], side = {0.74, -0.42, -0.52};
        for (int i = 0; i < mid.length; i++) {
            l[i] = add(mid[i], mul(side, mid[i][3]));
            r[i] = add(mid[i], mul(side, -mid[i][3]));
            front[i] = -0.15 * mid[i][3];
            back[i] = -0.62 * mid[i][3];
        }
        for (int s : new int[]{-1, 1}) shell(Slot.STONE, s, l, r, new double[]{0.55, 0.05, 0.83}, front, back, 0.06);
        tube(Slot.STONE, 1, new double[][]{{0, 0.18, -1.50, 0.06, 0.08}, {0, 0.60, -1.80, 0.30, 0.64}, {0, 1.15, -1.98, 0.47, 0.78}, {0, 1.65, -2.06, 0.54, 0.88}, {0, 2.30, -2.08, 0.58, 1.00}, {0, 2.88, -1.90, 0.61, 1.09}, {0, 3.38, -1.53, 0.62, 1.14},
                {0, 3.78, -1.05, 0.65, 1.17}, {0, 4.01, -0.45, 0.70, 1.19}, {0, 4.02, 0.25, 0.75, 1.19}, {0, 3.77, 0.87, 0.77, 1.17}, {0, 3.30, 1.20, 0.75, 1.10}, {0, 2.84, 1.24, 0.65, 0.88}, {0, 2.54, 1.18, 0.42, 0.56}, {0, 2.40, 1.14, 0.06, 0.08}}, new double[]{1, 0, 0});
    }

    private void flutter() {
        for (int s : new int[]{-1, 1}) {
            tube(Slot.STONE, s, new double[][]{{0.36, 2.26, 0.62, 0.17, 0.17}, {0.40, 2.42, 0.68, 0.17, 0.17}, {0.48, 2.62, 0.75, 0.12, 0.12}, {0.55, 2.84, 0.79, 0.115, 0.115}, {0.60, 3.10, 0.74, 0.14, 0.14}, {0.60, 3.32, 0.57, 0.18, 0.18},
                    {0.58, 3.54, 0.33, 0.23, 0.22}, {0.57, 3.76, 0.22, 0.25, 0.245}, {0.57, 3.98, 0.24, 0.22, 0.22}, {0.57, 4.14, 0.30, 0.09, 0.09}}, new double[]{1, 0, 0});
            double[] n = {0.83, -0.48, 0.30};
            shell(Slot.STONE, s, new double[][]{{0.76, 1.62, -1.46}, {0.83, 1.77, -1.67}, {0.97, 2.02, -1.82}, {1.02, 2.21, -1.79}, {1.08, 2.38, -1.64}, {1.19, 2.56, -1.70}, {1.32, 2.82, -1.63}, {1.44, 3.08, -1.49}, {1.52, 3.33, -1.27}, {1.58, 3.54, -1.03}, {1.60, 3.68, -0.80}},
                    new double[][]{{0.58, 1.62, -1.10}, {0.54, 1.76, -0.92}, {0.53, 1.99, -0.66}, {0.59, 2.18, -0.61}, {0.66, 2.36, -0.57}, {0.73, 2.55, -0.52}, {0.89, 2.81, -0.52}, {1.05, 3.07, -0.52}, {1.22, 3.32, -0.53}, {1.41, 3.53, -0.60}, {1.55, 3.69, -0.74}},
                    n, new double[]{0.02, 0.05, 0.10, 0.12, 0.12, 0.13, 0.13, 0.12, 0.09, 0.04, 0}, new double[]{-0.10, -0.20, -0.21, -0.22, -0.23, -0.21, -0.22, -0.23, -0.22, -0.18, 0}, 0);
            // the wing's pale inner leaf and its row of spots
            double[] lift = mul(norm(n), 0.10);
            leafOn(s, new double[]{0.72, 2.03, -0.96}, new double[]{1.46, 3.42, -0.72}, n, 0.27, lift);
            for (double[] q : new double[][]{{0.91, 2.05, -1.37, 0.17}, {1.15, 2.47, -1.37, 0.12}, {1.30, 2.82, -1.37, 0.18}, {1.47, 3.22, -1.17, 0.13}})
                ellipsoid(Slot.EYE, new double[]{s * q[0], q[1], q[2]}, norm(cross(new double[]{0, 1, 0}, new double[]{s * n[0], n[1], n[2]})), norm(s * 0.45, 0.88, 0.1), norm(s * n[0], n[1], n[2]), q[3], q[3], 0.075, 0);
        }
    }

    private void leafOn(int s, double[] a, double[] b, double[] n, double wide, double[] lift) {
        double[] t = {0, 0.15, 0.35, 0.55, 0.75, 0.92, 1}, w = {0.15, 0.62, 1.0, 1.0, 0.78, 0.38, 0.05};
        double[][] p = new double[t.length][];
        for (int i = 0; i < t.length; i++) {
            double[] c = add(add(a, mul(add(b, mul(a, -1)), t[i])), lift);
            p[i] = new double[]{c[0], c[1], c[2], wide * w[i], 0.075 * w[i]};
        }
        tube(Slot.EYE, s, p, n);
    }

    private void phosphor() {
        for (int s : new int[]{-1, 1}) {
            shell(Slot.STONE, s, new double[][]{{0.80, 1.98, -0.62}, {0.88, 2.00, -0.80}, {1.01, 1.89, -1.16}, {1.14, 1.93, -1.47}, {1.31, 1.99, -1.73}, {1.47, 2.05, -2.00}, {1.69, 2.22, -2.14}, {1.80, 2.52, -2.20}, {2.00, 2.90, -2.00}},
                    new double[][]{{0.90, 2.08, -0.48}, {0.99, 2.24, -0.56}, {1.16, 2.45, -0.64}, {1.28, 2.76, -0.77}, {1.49, 2.96, -0.90}, {1.71, 3.13, -1.04}, {1.91, 3.26, -1.23}, {2.04, 3.29, -1.42}, {2.13, 3.16, -1.72}},
                    new double[]{0.78, -0.56, 0.29}, fill(9, 0.09), fill(9, -0.09), -1);
            // one feeler cocked higher than the other
            double[][] path = s > 0 ? new double[][]{{0.40, 2.24, 0.60, 0.21, 0.17}, {0.45, 2.42, 0.65, 0.17, 0.14}, {0.52, 2.60, 0.71, 0.09, 0.08}, {0.61, 2.90, 0.76, 0.055, 0.055}, {0.67, 3.14, 0.83, 0.05, 0.05}, {0.74, 3.36, 1.03, 0.055, 0.055}, {0.80, 3.52, 1.28, 0.07, 0.07}, {0.83, 3.58, 1.42, 0.13, 0.13}, {0.85, 3.61, 1.55, 0.06, 0.06}}
                    : new double[][]{{0.40, 2.24, 0.60, 0.21, 0.17}, {0.45, 2.40, 0.65, 0.18, 0.15}, {0.52, 2.60, 0.69, 0.10, 0.09}, {0.58, 2.80, 0.72, 0.055, 0.055}, {0.66, 3.00, 0.85, 0.05, 0.05}, {0.74, 3.13, 1.08, 0.055, 0.055}, {0.80, 3.18, 1.38, 0.07, 0.07}, {0.82, 3.20, 1.54, 0.14, 0.14}, {0.84, 3.21, 1.68, 0.06, 0.06}};
            tube(Slot.STONE, s, path, new double[]{0.95, 0.2, -0.2});
        }
    }

    // ---- shapes -----------------------------------------------------------------------------------------------------

    private static double[] fill(int n, double v) {
        double[] a = new double[n];
        Arrays.fill(a, v);
        a[n - 1] = v * 0.4;
        return a;
    }

    private void ball(Slot slot, double x, double y, double z, double r) {
        ellipsoid(slot, new double[]{x, y, z}, new double[]{1, 0, 0}, new double[]{0, 1, 0}, new double[]{0, 0, 1}, r, r, r, 2);
    }

    /** An ellipsoid with half axes along x, y, z; {@code size} 0 small .. 2 big, for how finely it is cut. */
    private void ellipsoid(Slot slot, double[] c, double[] ax, double[] ay, double[] az, double rx, double ry, double rz, int size) {
        int rows = (detail == 1 ? 6 : 4) + 4 * size * detail, cols = rows * 2;
        double[][][] p = new double[rows + 1][cols + 1][];
        for (int r = 0; r <= rows; r++) for (int k = 0; k <= cols; k++) {
            double a = Math.PI * r / rows, b = 2 * Math.PI * k / cols;
            p[r][k] = add(add(c, mul(ax, rx * Math.sin(a) * Math.sin(b))), add(mul(ay, -ry * Math.cos(a)), mul(az, rz * Math.sin(a) * Math.cos(b))));
        }
        grid(slot, p, null, true, false, null);
    }

    /** A flattened ball bulging along {@code out}, lit from within: brightest in the middle, darker to its edge. */
    private void gem(Slot slot, double[] c, double[] right, double[] out, double[] up, double r, double deep) {
        int rows = detail == 1 ? 9 : 5, cols = detail == 1 ? 16 : 10;
        double[][][] p = new double[rows + 1][cols + 1][];
        double[][] shade = new double[rows + 1][cols + 1];
        for (int i = 0; i <= rows; i++) for (int k = 0; k <= cols; k++) {
            double a = Math.PI * 0.62 * i / rows, b = 2 * Math.PI * k / cols;
            p[i][k] = add(add(c, mul(out, deep * Math.cos(a))), add(mul(right, r * Math.sin(a) * Math.cos(b)), mul(up, r * Math.sin(a) * Math.sin(b))));
            shade[i][k] = 1 - 0.45 * smooth(0.5, 1.0, Math.sin(Math.min(a, Math.PI / 2)));
        }
        grid(slot, p, shade, true, false, null);
    }

    /** A rounded stem through {x, y, z, half width across, half width along {@code flat}}, mirrored for {@code s} -1; closed at both ends. */
    private void tube(Slot slot, int s, double[][] path, double[] flat) {
        int per = detail == 1 ? 3 : 1, around = detail == 1 ? 14 : 8, n = (path.length - 1) * per;
        double[][][] p = new double[n + 3][around + 1][];
        for (int i = 0; i <= n; i++) {
            double[] q = spline(path, (double) i / per), a = spline(path, Math.max(0, (double) i / per - 0.2)), b = spline(path, Math.min(path.length - 1, (double) i / per + 0.2));
            double[] t = norm(b[0] - a[0], b[1] - a[1], b[2] - a[2]), w = norm(cross(flat, t)), f = norm(cross(t, w));
            for (int k = 0; k <= around; k++) {
                double o = 2 * Math.PI * k / around;
                double[] e = add(q, add(mul(w, Math.max(0.01, q[3]) * Math.cos(o)), mul(f, Math.max(0.01, q[4]) * Math.sin(o))));
                p[i + 1][k] = new double[]{s * e[0], e[1], e[2]};
            }
        }
        for (int k = 0; k <= around; k++) {
            p[0][k] = new double[]{s * path[0][0], path[0][1], path[0][2]};
            double[] e = path[path.length - 1];
            p[n + 2][k] = new double[]{s * e[0], e[1], e[2]};
        }
        grid(slot, p, null, true, s < 0, null);
    }

    /**
     * A leaf of stone between two edges, its faces {@code front} and {@code back} off the line between them along {@code n}: a cupped
     * ear when the front is hollow ({@code rim} the thickness of its edge), a flat-edged wing when {@code rim} is negative.
     */
    private void shell(Slot slot, int s, double[][] l, double[][] r, double[] n, double[] front, double[] back, double rim) {
        n = norm(n);
        int per = detail == 1 ? 3 : 1, half = detail == 1 ? 8 : 4, rows = (l.length - 1) * per;
        double[][][] p = new double[rows + 2][2 * half + 1][];
        double[][] bulge = new double[l.length][];
        for (int i = 0; i < l.length; i++) bulge[i] = new double[]{front[i], back[i]};
        for (int i = 0; i <= rows; i++) {
            double t = (double) i / per;
            double[] a = spline(l, t), b = spline(r, t);
            double fr = spline(bulge, t)[0], bk = spline(bulge, t)[1];
            for (int k = 0; k <= 2 * half; k++) {
                boolean behind = k <= half;
                double u = behind ? (double) k / half : (double) (2 * half - k) / half;
                double arch = rim < 0 ? Math.min(1, Math.min(u, 1 - u) * 14) : Math.pow(4 * u * (1 - u), behind ? 0.6 : 1.0);
                double off = behind ? bk * arch : fr * arch;
                double[] e = add(add(a, mul(add(b, mul(a, -1)), u)), mul(n, off));
                p[i][k] = new double[]{s * e[0], e[1], e[2]};
            }
        }
        double[] tip = mul(add(l[l.length - 1], r[r.length - 1]), 0.5);
        for (int k = 0; k <= 2 * half; k++) p[rows + 1][k] = new double[]{s * tip[0], tip[1], tip[2]};
        double[][] shade = null;
        if (rim > 0) {      // the ear's hollow is a little darker
            shade = new double[rows + 2][2 * half + 1];
            for (double[] q : shade) for (int k = 0; k <= 2 * half; k++) q[k] = k > half && k < 2 * half ? 0.80 : 1;
        }
        grid(slot, p, shade, true, s < 0, null);
    }

    /** A rough stone spike with flat sides. */
    private void spike(Slot slot, int s, double[] tip, double[] foot, double r, int sides, int seed) {
        double[] t = norm(add(tip, mul(foot, -1))), u = norm(cross(Math.abs(t[1]) > 0.9 ? new double[]{1, 0, 0} : new double[]{0, 1, 0}, t)), v = cross(t, u);
        double[][][] p = new double[3][sides + 1][];
        double[] at = {0, 0.45, 1}, wide = {1, 0.74, 0.0};
        for (int i = 0; i < 3; i++) for (int k = 0; k <= sides; k++) {
            double o = 2 * Math.PI * ((k % sides) + 0.35 * (hash(seed, k % sides) - 0.5)) / sides, q = r * wide[i] * (0.86 + 0.28 * hash(seed + 7 * i, k % sides));
            double[] e = add(add(foot, mul(add(tip, mul(foot, -1)), at[i] + (i == 1 ? 0.12 * (hash(seed + 3, k % sides) - 0.5) : 0))), add(mul(u, q * Math.cos(o)), mul(v, q * Math.sin(o))));
            p[i][k] = new double[]{s * e[0], e[1], e[2]};
        }
        grid(slot, p, null, false, s < 0, null);
    }

    private static double hash(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535.0;
    }

    private static double[] spline(double[][] p, double t) {
        int i = Math.max(0, Math.min(p.length - 2, (int) t));
        double u = t - i;
        double[] a = p[Math.max(0, i - 1)], b = p[i], c = p[i + 1], d = p[Math.min(p.length - 1, i + 2)], o = new double[b.length];
        for (int k = 0; k < o.length; k++) o[k] = 0.5 * (2 * b[k] + (c[k] - a[k]) * u + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * u * u + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * u * u * u);
        return o;
    }

    // ---- quads ------------------------------------------------------------------------------------------------------

    /** A sheet of points closed round its columns; {@code flip} when it was mirrored. The body gives {@code other}, the stone past Twin's split. */
    private void grid(Slot slot, double[][][] p, double[][] shade, boolean smooth, boolean flip, Slot other) {
        int rows = p.length - 1, cols = p[0].length - 1;
        double[][][] n = new double[rows + 1][cols + 1][];
        for (int r = 0; r <= rows; r++) for (int c = 0; c <= cols; c++) n[r][c] = new double[3];
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
            double[] f = cross(add(p[r][c + 1], mul(p[r + 1][c], -1)), add(p[r + 1][c + 1], mul(p[r][c], -1)));
            if (flip) f = mul(f, -1);
            for (int[] k : new int[][]{{r, c}, {r, c + 1}, {r + 1, c}, {r + 1, c + 1}}) for (int i = 0; i < 3; i++) n[k[0]][k[1]][i] += f[i];
        }
        for (int r = 0; r <= rows; r++) {
            for (int i = 0; i < 3; i++) n[r][0][i] = n[r][cols][i] = n[r][0][i] + n[r][cols][i];
            if (r == 0 || r == rows) {      // a pole: one normal for all its columns
                double[] sum = new double[3];
                for (int c = 0; c < cols; c++) for (int i = 0; i < 3; i++) sum[i] += n[r][c][i];
                for (int c = 0; c <= cols; c++) n[r][c] = sum.clone();
            }
        }
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
            int[][] k = flip ? new int[][]{{r, c}, {r + 1, c}, {r + 1, c + 1}, {r, c + 1}} : new int[][]{{r, c}, {r, c + 1}, {r + 1, c + 1}, {r + 1, c}};
            double[][] q = new double[4][], m = new double[4][];
            double[] s = {1, 1, 1, 1};
            for (int i = 0; i < 4; i++) {
                q[i] = p[k[i][0]][k[i][1]];
                m[i] = n[k[i][0]][k[i][1]];
                if (shade != null) s[i] = shade[k[i][0]][k[i][1]];
            }
            if (other == null) quad(slot, q, smooth ? m : null, s);
            else cut(slot, other, q, m, s);
        }
    }

    /** A quad of the body, less what lies in the mouth and, on Twin, parted along the split between its two stones. */
    private void cut(Slot a, Slot b, double[][] p, double[][] n, double[] shade) {
        double[][] poly = new double[4][];
        for (int i = 0; i < 4; i++) {
            double[] m = norm(n[i]);
            poly[i] = new double[]{p[i][0], p[i][1], p[i][2], m[0], m[1], m[2], shade[i]};
        }
        if (p[0][2] > 0.5 && p[2][2] > 0.5) poly = clip(poly, v -> mouth(v[0], v[1]));
        if (a == b) {
            fan(a, poly);
            return;
        }
        fan(a, clip(poly, v -> -split(v[0], v[1], v[2])));
        fan(b, clip(poly, v -> split(v[0], v[1], v[2])));
    }

    /** What is left of a polygon where {@code keep} is not negative. */
    private static double[][] clip(double[][] p, java.util.function.ToDoubleFunction<double[]> keep) {
        java.util.List<double[]> out = new java.util.ArrayList<>();
        for (int i = 0; i < p.length; i++) {
            double[] a = p[i], b = p[(i + 1) % p.length];
            double da = keep.applyAsDouble(a), db = keep.applyAsDouble(b);
            if (da >= 0) out.add(a);
            if (da < 0 != db < 0) {
                double t = da / (da - db);
                double[] v = new double[a.length];
                for (int k = 0; k < v.length; k++) v[k] = a[k] + (b[k] - a[k]) * t;
                out.add(v);
            }
        }
        return out.toArray(new double[0][]);
    }

    private void fan(Slot slot, double[][] v) {
        for (int i = 1; i + 1 < v.length; i += 2) {
            int[] k = {0, i, i + 1, Math.min(i + 2, v.length - 1)};
            double[][] q = new double[4][], m = new double[4][];
            double[] s = new double[4];
            for (int c = 0; c < 4; c++) {
                q[c] = new double[]{v[k[c]][0], v[k[c]][1], v[k[c]][2]};
                m[c] = new double[]{v[k[c]][3], v[k[c]][4], v[k[c]][5]};
                s[c] = v[k[c]][6];
            }
            quad(slot, q, m, s);
        }
    }

    /** One quad, counter-clockwise from outside; {@code n} null for its own flat normal. Nothing goes under the ground. */
    private void quad(Slot slot, double[][] p, double[][] n, double[] shade) {
        double[] f = cross(add(p[2], mul(p[0], -1)), add(p[3], mul(p[1], -1)));
        if (Math.sqrt(f[0] * f[0] + f[1] * f[1] + f[2] * f[2]) < 1e-9) return;
        double[] a = {Math.abs(f[0]), Math.abs(f[1]), Math.abs(f[2])};
        int side = a[1] >= a[0] && a[1] >= a[2] ? 1 : a[0] >= a[2] ? 0 : 2;
        Buf b = bufs.computeIfAbsent(slot, k -> new Buf());
        for (int i = 0; i < 4; i++) {
            double[] m = norm(n == null ? f : n[i]);
            b.add(p[i][0]);
            b.add(Math.max(ground, p[i][1]));
            b.add(p[i][2]);
            for (int k = 0; k < 3; k++) b.add(m[k]);
            b.add(shade[i]);
            b.add(side);
            b.add(paint(p[i][0], p[i][1], p[i][2], m[1]) * Math.min(1, shade[i]));
        }
    }

    /** Worn paint: most of it on top, blotches of it lower down. */
    private double paint(double x, double y, double z, double up) {
        double n = 0.6 * noise(x * 1.7 + 3, y * 1.7, z * 1.7 - 5) + 0.4 * noise(x * 4.1, y * 4.1 + 9, z * 4.1);
        if (crown) return smooth(1.55, 2.60, y + 0.5 * (n - 0.5) - 0.12 * z);
        return Math.min(1, 0.85 * smooth(0.35, 1.05, up * 0.75 + 0.7 * (n - 0.35)) + 0.7 * smooth(0.60, 0.72, n));
    }

    private static double noise(double x, double y, double z) {
        int i = (int) Math.floor(x), j = (int) Math.floor(y), k = (int) Math.floor(z);
        double u = smooth(0, 1, x - i), v = smooth(0, 1, y - j), w = smooth(0, 1, z - k), o = 0;
        for (int c = 0; c < 8; c++) o += ((c & 1) == 0 ? 1 - u : u) * ((c & 2) == 0 ? 1 - v : v) * ((c & 4) == 0 ? 1 - w : w)
                * hash(i + (c & 1) + 57 * (j + (c >> 1 & 1)), k + (c >> 2));
        return o;
    }

    private static double[] add(double[] a, double[] b) { return new double[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]}; }

    private static double[] mul(double[] a, double k) { return new double[]{a[0] * k, a[1] * k, a[2] * k}; }

    private static double[] cross(double[] a, double[] b) { return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]}; }

    private static double[] norm(double... a) {
        double l = Math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2]);
        return l < 1e-12 ? new double[]{0, 1, 0} : new double[]{a[0] / l, a[1] / l, a[2] / l};
    }
}
