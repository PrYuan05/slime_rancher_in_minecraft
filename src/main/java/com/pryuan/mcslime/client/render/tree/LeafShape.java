package com.pryuan.mcslime.client.render.tree;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The shape of a fruit tree's leaves, block by block (user 2026-12-24: 「要有一塊塊葉子的形狀 只是擺放下去會根據樹幹位置去生成」,
 * 「葉子間可以留小縫隙」, 「葉片都要插在方塊裡」). Plain arithmetic, no game classes, so it can be run and measured outside the game.
 * <p>
 * A leaf block with at most one leaf block beside it is a bush of its own, in the leaf block's own picture (2026-12-24:
 * 「單一一個的材質不太像遊戲內會有的葉子材質」), fuller on the side away from the nearest log, on a twig that comes out of that log. A block with more beside it is part of a crown: the
 * crown's surface is a smooth skin over all the leaf blocks near (every corner is worked out from the blocks round that
 * corner alone, so the pieces of two blocks, or two chunk sections, always meet), a dark inner layer lies a little under
 * it, and blades stand on top, each rooted inside its own block and following the skin down and away from the trunk.
 * <p>
 * Everything is in blocks, counted from the corner the {@link Cells} count from. The pictures are {@code <tree>_crown.png}
 * (docs/art_spec_v7/fruit_trees/leaves.py), measured in texels.
 */
public final class LeafShape {
    /** What stands in a cell. */
    public interface Cells {
        int OPEN = 0, LEAF = 1, LOG = 2, SOLID = 3;

        int at(int x, int y, int z);
    }

    /** A four-cornered face: corners seen from outside (left top, right top, right bottom, left bottom), x y z each. */
    public record Face(float[] at, float[] uv, float[] normal, float[] tone, boolean twoSided, boolean wood) {}

    /** How far from a block the shape looks: what changes farther away than this does not change it. */
    public static final int REACH = 5;

    static final double SPREAD = 0.78, LEVEL = 0.40, CORE = 6.6 / 16, INSET = 2.6 / 16, LOG_REACH = 4.6, CUT = 3.0;
    private static final double SCALE = 1 / Math.pow(2 * Math.PI * SPREAD * SPREAD, 1.5), FALL = 1 / (2 * SPREAD * SPREAD);

    /** north, south, west, east, up, down: a face's corners from outside, and its way out. */
    static final int[][][] CORNERS = {
            {{1, 1, 0}, {0, 1, 0}, {0, 0, 0}, {1, 0, 0}}, {{0, 1, 1}, {1, 1, 1}, {1, 0, 1}, {0, 0, 1}}, {{0, 1, 0}, {0, 1, 1}, {0, 0, 1}, {0, 0, 0}},
            {{1, 1, 1}, {1, 1, 0}, {1, 0, 0}, {1, 0, 1}}, {{0, 1, 0}, {1, 1, 0}, {1, 1, 1}, {0, 1, 1}}, {{0, 0, 1}, {1, 0, 1}, {1, 0, 0}, {0, 0, 0}}};
    public static final int[][] OUT = {{0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}, {0, 1, 0}, {0, -1, 0}};
    private static final int NORTH = 0, SOUTH = 1, WEST = 2, EAST = 3, UP = 4, DOWN = 5;
    /** The cells a log is looked for in, nearest first (a log above or below counts as a little nearer). */
    private static final int[][] LOG_CELLS;

    static {
        List<int[]> cells = new ArrayList<>();
        for (int x = -4; x <= 4; x++) for (int y = -5; y <= 5; y++) for (int z = -4; z <= 4; z++)
            if ((x | y | z) != 0 && far(x, y, z) <= LOG_REACH) cells.add(new int[]{x, y, z});
        cells.sort((a, b) -> {
            int c = Double.compare(far(a[0], a[1], a[2]), far(b[0], b[1], b[2]));
            return c != 0 ? c : Arrays.compare(a, b);
        });
        LOG_CELLS = cells.toArray(new int[0][]);
    }

    private static double far(int x, int y, int z) {
        return Math.sqrt(x * x + 0.64 * y * y + z * z);
    }

    private final Cells cells;
    private final Map<Long, double[]> settled = new HashMap<>();
    private final Map<Long, Double> peaks = new HashMap<>();
    // the middles of the crown's blocks near the point being worked on
    private double[] mids = new double[3 * 512];
    private int count;

    public LeafShape(Cells cells) {
        this.cells = cells;
    }

    // ------------------------------------------------------------------------------------------------ the crown's skin

    private boolean leaf(int x, int y, int z) {
        return cells.at(x, y, z) == Cells.LEAF;
    }

    /** Part of the crown: a leaf block, or a log with leaves on it. */
    public boolean crown(int x, int y, int z) {
        int c = cells.at(x, y, z);
        return c == Cells.LEAF || c == Cells.LOG && beside(x, y, z) > 0;
    }

    /** How many of the six blocks beside this one are leaves. */
    private int beside(int x, int y, int z) {
        int n = 0;
        for (int[] o : OUT) if (leaf(x + o[0], y + o[1], z + o[2])) n++;
        return n;
    }

    public boolean lone(int x, int y, int z) {
        return beside(x, y, z) <= 1;
    }

    private void gather(double x, double y, double z, double reach) {
        count = 0;
        for (int i = (int) Math.floor(x - reach); i <= Math.floor(x + reach); i++)
            for (int j = (int) Math.floor(y - reach); j <= Math.floor(y + reach); j++)
                for (int k = (int) Math.floor(z - reach); k <= Math.floor(z + reach); k++) {
                    double a = i + 0.5 - x, b = j + 0.5 - y, c = k + 0.5 - z;
                    if (a * a + b * b + c * c > reach * reach || !crown(i, j, k)) continue;
                    if (count * 3 + 3 > mids.length) mids = Arrays.copyOf(mids, mids.length * 2);
                    mids[count * 3] = i + 0.5;
                    mids[count * 3 + 1] = j + 0.5;
                    mids[count++ * 3 + 2] = k + 0.5;
                }
    }

    /** How deep in the leaves a point is, and (into {@code slope}) which way it gets deeper. Uses what was gathered. */
    private double depth(double x, double y, double z, double[] slope) {
        double f = 0, gx = 0, gy = 0, gz = 0;
        for (int i = 0; i < count; i++) {
            double a = mids[i * 3] - x, b = mids[i * 3 + 1] - y, c = mids[i * 3 + 2] - z, d = a * a + b * b + c * c;
            if (d > CUT * CUT) continue;
            double w = Math.exp(-d * FALL);
            f += w;
            gx += a * w;
            gy += b * w;
            gz += c * w;
        }
        if (slope != null) {
            double s = SCALE / (SPREAD * SPREAD);
            slope[0] = gx * s;
            slope[1] = gy * s;
            slope[2] = gz * s;
        }
        return f * SCALE;
    }

    private double peak(int x, int y, int z) {
        Double known = peaks.get(key(x, y, z));
        if (known != null) return known;
        double f = 0;
        for (int i = -3; i <= 3; i++) for (int j = -3; j <= 3; j++) for (int k = -3; k <= 3; k++) {
            int d = i * i + j * j + k * k;
            if (d <= CUT * CUT && crown(x + i, y + j, z + k)) f += Math.exp(-d * FALL);
        }
        peaks.put(key(x, y, z), f * SCALE);
        return f * SCALE;
    }

    /** Where the skin lies: lower where the leaves are thin, or they would shrink to nothing. */
    private double level(double x, double y, double z) {
        double most = -1;
        for (int i = (int) Math.floor(x - 1.9); i <= Math.floor(x + 1.9); i++)
            for (int j = (int) Math.floor(y - 1.9); j <= Math.floor(y + 1.9); j++)
                for (int k = (int) Math.floor(z - 1.9); k <= Math.floor(z + 1.9); k++) {
                    double a = i + 0.5 - x, b = j + 0.5 - y, c = k + 0.5 - z;
                    if (a * a + b * b + c * c < 1.9 * 1.9 && crown(i, j, k)) most = Math.max(most, peak(i, j, k));
                }
        return Math.min(LEVEL, 0.6 * (most < 0 ? 1 : most));
    }

    /** The point moved onto the skin (at most {@code most} away) and the skin's way out there: x y z, nx ny nz. */
    private double[] settle(double x, double y, double z, double most) {
        double lv = level(x, y, z);
        gather(x, y, z, CUT + most);
        double[] g = new double[3];
        double px = x, py = y, pz = z;
        for (int i = 0; i < 7; i++) {
            double f = depth(px, py, pz, g), s = (lv - f) / (g[0] * g[0] + g[1] * g[1] + g[2] * g[2] + 1e-3) * 0.9;
            px += g[0] * s;
            py += g[1] * s;
            pz += g[2] * s;
            double a = px - x, b = py - y, c = pz - z, l = Math.sqrt(a * a + b * b + c * c);
            if (l > most) {
                px = x + a / l * most;
                py = y + b / l * most;
                pz = z + c / l * most;
            }
        }
        depth(px, py, pz, g);
        double l = Math.sqrt(g[0] * g[0] + g[1] * g[1] + g[2] * g[2]) + 1e-9;
        return new double[]{px, py, pz, -g[0] / l, -g[1] / l, -g[2] / l};
    }

    /** A block corner on the skin; the blocks that share it get the very same point. */
    private double[] corner(int x, int y, int z) {
        return settled.computeIfAbsent(key(x, y, z), k -> settle(x, y, z, 0.62));
    }

    /** From the middle of a block straight out through a side: how far the leaves there reach (0.5 is the block's own side). */
    public double out(int x, int y, int z, double offX, double offY, double offZ, int side) {
        if (lone(x, y, z)) return CORE;
        double sx = x + 0.5 + offX, sy = y + 0.5 + offY, sz = z + 0.5 + offZ, lo = 0, hi = 1.3, lv = level(sx, sy, sz);
        gather(sx, sy, sz, CUT + 1.3);
        for (int i = 0; i < 12; i++) {
            double h = (lo + hi) / 2;
            if (depth(sx + OUT[side][0] * h, sy + OUT[side][1] * h, sz + OUT[side][2] * h, null) > lv) lo = h;
            else hi = h;
        }
        return lo - INSET;
    }

    /** Whether a point is so far under the skin that nothing there is seen. */
    public boolean buried(double x, double y, double z) {
        gather(x, y, z, CUT);
        return depth(x, y, z, null) > level(x, y, z) * 1.25;
    }

    private static long key(int x, int y, int z) {
        return (x & 0x1FFFFFL) << 42 | (y & 0x1FFFFFL) << 21 | z & 0x1FFFFFL;
    }

    // ------------------------------------------------------------------------------------------------ one block

    /** The leaf block's own faces, or an empty list when it is shut in on all sides. {@code seed}: the block's own, always the same. */
    public List<Face> faces(int x, int y, int z, long seed) {
        List<Face> out = new ArrayList<>();
        Random r = new Random(seed * 0x9E3779B97F4A7C15L ^ 0x5DEECE66DL);
        r.nextInt();
        int[] log = log(x, y, z);
        if (lone(x, y, z)) {
            bush(out, x, y, z, log, r);
        } else {
            blades(out, x, y, z, log, r);
            inner(out, x, y, z, r.nextInt(1 << 12));
        }
        return out;
    }

    /** The nearest log, counted from the block, or null. */
    private int[] log(int x, int y, int z) {
        for (int[] c : LOG_CELLS) if (cells.at(x + c[0], y + c[1], z + c[2]) == Cells.LOG) return c;
        return null;
    }

    private static final int CARD_W = 24, CARD_H = 22;

    /** One blade: a picture hung from {@code root}, {@code side} across it and {@code along} down it; lit as the skin under it. */
    private static void card(List<Face> out, double[] root, double[] side, double[] along, int pick, double[] n) {
        int w = CARD_W, h = CARD_H, u = pick * 26, v = 0;
        float[] at = new float[12];
        for (int c = 0; c < 4; c++) for (int a = 0; a < 3; a++)
            at[c * 3 + a] = (float) (root[a] + side[a] * (c == 0 || c == 3 ? -w : w) / 32.0 + (c > 1 ? along[a] * h / 16.0 : 0));
        out.add(new Face(at, new float[]{u, v, u + w, v, u + w, v + h, u, v + h}, four(n), new float[]{0.76F, 0.76F, 1, 1}, true, false));
    }

    private static float[] four(double[] n) {
        float[] f = new float[12];
        for (int i = 0; i < 12; i++) f[i] = (float) n[i % 3];
        return f;
    }

    private void blades(List<Face> out, int x, int y, int z, int[] log, Random r) {
        boolean[] open = new boolean[6];
        boolean any = false, sides = false;
        for (int f = 0; f < 6; f++) {
            int nx = x + OUT[f][0], ny = y + OUT[f][1], nz = z + OUT[f][2];
            open[f] = !crown(nx, ny, nz) && cells.at(nx, ny, nz) != Cells.SOLID;
            any |= open[f];
            sides |= open[f] && f < UP;
        }
        if (!any) return;
        gather(x + 0.5, y + 0.5, z + 0.5, CUT);
        double[] g = new double[3];
        depth(x + 0.5, y + 0.5, z + 0.5, g);
        norm(g);
        for (int a = 0; a < 3; a++) g[a] = -g[a];
        List<double[]> ways = new ArrayList<>();                                // which way the leaves come out
        if (open[EAST] && open[WEST]) {                                         // a thin wall: both sides
            ways.add(new double[]{1, 0, 0});
            ways.add(new double[]{-1, 0, 0});
        }
        if (open[SOUTH] && open[NORTH]) {
            ways.add(new double[]{0, 0, 1});
            ways.add(new double[]{0, 0, -1});
        }
        if (ways.isEmpty()) {
            double[] f = {g[0] * 0.5, 0, g[2] * 0.5};
            if (log != null) {
                double l = Math.sqrt(log[0] * log[0] + log[1] * log[1] + log[2] * log[2]);
                f[0] -= log[0] / l;
                f[2] -= log[2] / l;
            }
            if (Math.hypot(f[0], f[2]) < 0.3) {
                double a = r.nextDouble() * 6.28;
                f = new double[]{Math.cos(a), 0, Math.sin(a)};
            }
            norm(f);
            ways.add(turn(f, uniform(r, -0.2, 0.2)));
            if (g[1] > -0.45) ways.add(turn(f, (r.nextBoolean() ? 1 : -1) * uniform(r, 0.5, 0.75)));
        }
        double lift = ((x + 2 * z & 3) * 0.5 + (y & 1) * 0.25) / 16;               // the blades of blocks beside each other never lie in one plane
        for (int j = 0; j < ways.size(); j++) {
            double[] f = ways.get(j), w = {f[2], 0, -f[0]};
            double step = ((x + z) & 1) * 0.16 + j * 0.1, aside = 0.22 * (j > 0 ? 1 : -1);
            double[] q = settle(x + 0.5 + f[0] * 0.2 + w[0] * aside, y + 0.86 - step, z + 0.5 + f[2] * 0.2 + w[2] * aside, 1.1);
            double[] n = {q[3], q[4], q[5]}, down;
            boolean under = n[1] < -0.3;
            if (under) down = new double[]{f[0] * 0.25, -1, f[2] * 0.25};
            else {
                double flat = Math.max(0, n[1]);
                down = new double[]{f[0] * flat * 1.1, -(1 - flat), f[2] * flat * 1.1};
                double in = dot(down, n) * 0.8;
                for (int a = 0; a < 3; a++) down[a] -= n[a] * in;
            }
            norm(down);
            double[] root = new double[3], end = new double[3];
            int[] cell = {x, y, z};
            for (int a = 0; a < 3; a++) root[a] = Math.min(Math.max(q[a] - n[a] * (INSET + 2.2 / 16 - lift), cell[a] + 0.06), cell[a] + 0.94);
            if (under) for (int a = 0; a < 3; a++) end[a] = root[a] + down[a];
            else {
                double l = 0.95 * CARD_H / 16.0;
                double[] e = settle(q[0] + down[0] * l, q[1] + down[1] * l, q[2] + down[2] * l, 1.1);
                for (int a = 0; a < 3; a++) end[a] = e[a] + e[3 + a] * ((3.2 + 1.2 * j) / 16 + lift);
            }
            double[] along = {end[0] - root[0], end[1] - root[1], end[2] - root[2]};
            double over = dot(along, w);
            for (int a = 0; a < 3; a++) along[a] -= w[a] * over;
            norm(along);
            double[] nn = cross(along, w);
            if (dot(nn, n) < 0) for (int a = 0; a < 3; a++) nn[a] = -nn[a];
            for (int a = 0; a < 3; a++) nn[a] = nn[a] * 0.8 + (a == 1 ? 0.3 : 0);
            norm(nn);
            card(out, root, w, along, r.nextInt(4), nn);
        }
    }

    /** The leaves deeper in, seen through the slits: the skin again, a little further in and darker. */
    private void inner(List<Face> out, int x, int y, int z, int pick) {
        for (int f = 0; f < 6; f++) {
            int nx = x + OUT[f][0], ny = y + OUT[f][1], nz = z + OUT[f][2];
            if (leaf(nx, ny, nz) && !lone(nx, ny, nz)) continue;
            double[][] p = new double[4][];
            float[] at = new float[12], normal = new float[12];
            for (int c = 0; c < 4; c++) {
                int[] k = CORNERS[f][c];
                p[c] = corner(x + k[0], y + k[1], z + k[2]);
                for (int a = 0; a < 3; a++) {
                    at[c * 3 + a] = (float) (p[c][a] - p[c][3 + a] * INSET);
                    normal[c * 3 + a] = (float) p[c][3 + a];
                }
            }
            float u = (pick >> 2 * f & 1) * 16, v = 42 + (pick >> 2 * f + 1 & 1) * 16;
            float top = len(at, 0, 1), foot = len(at, 3, 2), left = len(at, 0, 3), right = len(at, 1, 2);
            out.add(new Face(at, new float[]{u, v, u + top, v, u + foot, v + right, u, v + left}, normal, new float[]{0.66F, 0.66F, 0.66F, 0.66F}, false, false));
        }
    }

    private static float len(float[] at, int i, int j) {
        double a = at[i * 3] - at[j * 3], b = at[i * 3 + 1] - at[j * 3 + 1], c = at[i * 3 + 2] - at[j * 3 + 2];
        return (float) Math.min(31.5, Math.sqrt(a * a + b * b + c * c) * 16);
    }

    /** A cube of the leaf block's own picture, {@code in} texels smaller all round, from {@code u} in the atlas. */
    private static void cube(List<Face> out, double[] mid, int in, float u, float tone) {
        float a = u + in, b = u + 16 - in, c0 = 42 + in, d = 58 - in;
        for (int f = 0; f < 6; f++) {
            float[] at = new float[12];
            for (int c = 0; c < 4; c++) for (int k = 0; k < 3; k++) at[c * 3 + k] = (float) (mid[k] + (CORNERS[f][c][k] - 0.5) * (16 - 2 * in) / 16);
            out.add(new Face(at, new float[]{a, c0, b, c0, b, d, a, d}, four(new double[]{OUT[f][0], OUT[f][1], OUT[f][2]}), new float[]{tone, tone, tone, tone}, false, false));
        }
    }

    /** The torn leaves round a lone block: turned (degrees from its way out), looking up, how far from the middle (texels), how much lower. */
    private static final double[][] BUSH = {{45, 38, 6.6, 0}, {135, 38, 6.6, 0}, {225, 38, 6.6, 0}, {315, 38, 6.6, 0}, {0, 14, 6.9, .5}, {90, 14, 6.9, .5},
            {180, 14, 6.9, .5}, {270, 14, 6.9, .5}, {20, 82, 6.8, 0}};

    private void bush(List<Face> out, int x, int y, int z, int[] log, Random r) {
        double l = log == null ? 1 : Math.sqrt(log[0] * log[0] + log[1] * log[1] + log[2] * log[2]);
        double[] f = log == null ? new double[3] : new double[]{-log[0] / l, 0, -log[2] / l};
        boolean under = log != null && log[1] / l > 0.7, side = !under && Math.hypot(f[0], f[2]) > 0.35;
        if (side) norm(f);
        double first = side ? Math.toDegrees(Math.atan2(f[0], f[2])) : r.nextInt(4) * 90;
        double[] mid = {x + 0.5, y + 0.5, z + 0.5};
        cube(out, mid, 3, 68, 0.62F);
        cube(out, mid, 2, 50, 1);
        for (double[] t : BUSH) {
            double yaw = Math.toRadians(first + t[0] + uniform(r, -4, 4)), up = Math.toRadians(t[1] + uniform(r, -3, 3));
            double[] n = {Math.sin(yaw) * Math.cos(up), Math.sin(up), Math.cos(yaw) * Math.cos(up)};
            if (t[1] < 60) {
                int nx = x + (int) Math.rint(n[0] * 0.9), nz = z + (int) Math.rint(n[2] * 0.9), c = cells.at(nx, y, nz);
                if (c == Cells.LEAF || c == Cells.SOLID) continue;
            } else if (crown(x, y + 1, z) || cells.at(x, y + 1, z) == Cells.SOLID) continue;
            double to = side && t[1] < 60 ? n[0] * f[0] + n[2] * f[2] : 0;          // fuller, and hanging lower, away from the log
            double far = (t[2] + (to > 0 ? to : 0.8 * to)) / 16, low = (t[3] + (to > 0 ? 2 * to : 0) + (under && t[1] < 30 ? 2.5 : 0)) / 16;
            double[] w = {Math.cos(yaw), 0, -Math.sin(yaw)}, h = cross(n, w);
            float[] at = new float[12];
            for (int c = 0; c < 4; c++) for (int a = 0; a < 3; a++)
                at[c * 3 + a] = (float) (mid[a] + n[a] * far - (a == 1 ? low : 0) + w[a] * (c == 0 || c == 3 ? -0.5 : 0.5) + h[a] * (c < 2 ? 0.5 : -0.5));
            int u = r.nextInt(4) * 18;
            double[] lit = {n[0] * 0.8, n[1] * 0.8 + 0.3, n[2] * 0.8};
            norm(lit);
            out.add(new Face(at, new float[]{u, 92, u + 16, 92, u + 16, 108, u, 108}, four(lit), new float[]{1, 1, 0.9F, 0.9F}, true, false));
        }
        if (log != null && l < 1.6) twig(out, x, y, z, log);
    }

    /** From inside the log to the middle of the bush. */
    private static void twig(List<Face> out, int x, int y, int z, int[] log) {
        double[] from = {x + 0.5 + log[0], y + 0.5 + log[1], z + 0.5 + log[2]}, to = {x + 0.5, y + 0.62, z + 0.5};
        double[] v = {to[0] - from[0], to[1] - from[1], to[2] - from[2]};
        double l = Math.sqrt(dot(v, v)), half = 1.3 / 16;
        norm(v);
        double[] u = cross(v, Math.abs(v[1]) < 0.9 ? new double[]{0, 1, 0} : new double[]{1, 0, 0});
        norm(u);
        double[] h = cross(u, v);
        for (int a = 0; a < 3; a++) from[a] += v[a] * 0.1;
        for (int s = 0; s < 4; s++) {
            double[] out1 = s == 0 ? u : s == 1 ? h : s == 2 ? neg(u) : neg(h), over = s == 0 ? h : s == 1 ? neg(u) : s == 2 ? neg(h) : u;
            float[] at = new float[12];
            for (int c = 0; c < 4; c++) for (int a = 0; a < 3; a++)
                at[c * 3 + a] = (float) ((c < 2 ? to[a] : from[a]) + out1[a] * half + over[a] * (c == 0 || c == 3 ? -half : half));
            float e = (float) Math.min(27.5, (l - 0.1) * 16);
            out.add(new Face(at, new float[]{104, 0, 106.6F, 0, 106.6F, e, 104, e}, four(out1), new float[]{1, 1, 1, 1}, false, true));
        }
    }

    // ------------------------------------------------------------------------------------------------ sums

    private static double uniform(Random r, double lo, double hi) {
        return lo + (hi - lo) * r.nextDouble();
    }

    /** Turned about the upright, by radians. */
    private static double[] turn(double[] f, double a) {
        double c = Math.cos(a), s = Math.sin(a);
        return new double[]{f[0] * c + f[2] * s, f[1], f[2] * c - f[0] * s};
    }

    private static double dot(double[] a, double[] b) {
        return a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
    }

    private static double[] cross(double[] a, double[] b) {
        return new double[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static double[] neg(double[] a) {
        return new double[]{-a[0], -a[1], -a[2]};
    }

    private static void norm(double[] a) {
        double l = Math.sqrt(dot(a, a)) + 1e-12;
        for (int i = 0; i < 3; i++) a[i] /= l;
    }
}
