package com.pryuan.mcslime.client.render.tree;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The shape of a tree's leaves, block by block (user 2026-12-24: 「要有一塊塊葉子的形狀 只是擺放下去會根據樹幹位置去生成」,
 * 「葉子間可以留小縫隙」, 「葉片都要插在方塊裡」). Plain arithmetic, no game classes, so it can be run and measured outside the game.
 * <p>
 * A leaf block with at most one leaf block beside it (in a wild tree: none) is a bush of its own, in the leaf block's own picture (2026-12-24:
 * 「單一一個的材質不太像遊戲內會有的葉子材質」), fuller on the side away from the nearest log, on a twig that comes out of that log. A block with more beside it is part of a crown: the
 * crown's surface is a smooth skin over all the leaf blocks near (every corner is worked out from the blocks round that
 * corner alone, so the pieces of two blocks, or two chunk sections, always meet), a dark inner layer lies a little under
 * it, and blades stand on top, each rooted inside its own block and following the skin down and away from the trunk.
 * <p>
 * Everything is in blocks, counted from the corner the {@link Cells} count from. The pictures are {@code <tree>_crown.png}
 * (docs/art_spec_v7/fruit_trees/leaves.py), measured in texels; the wild trees' are {@code <leaves>_crown.png}
 * (docs/art_spec_v7/overworld_trees/wild_leaves.py).
 */
public final class LeafShape {
    /** What stands in a cell. */
    public interface Cells {
        int OPEN = 0, LEAF = 1, LOG = 2, SOLID = 3;
        /** The bits that say which of those it is; a {@link Style#WILD} leaf has two more things to say: */
        int KIND = 7;
        /** it is a labyrinth cypress' ({@code TreeLeavesBlock.Crown.FLAME}), */
        int FLAME = 8;
        /** and, from this bit on, its colour: how far up a labyrinth tree it is, 1 (the foot, blue) to {@link #TONES} (the top, green), or 0. */
        int TONE = 4;
        /** In place of a colour: the more a leaf looks up the paler it is, from the first of {@link #PALES} pictures to the last. */
        int PALE = 9;

        int at(int x, int y, int z);
    }

    /** The colours of a labyrinth tree from its foot to its top: a crown picture each, {@link #ACROSS} beside each other. */
    public static final int TONES = 8, ACROSS = 4, PALES = 4;

    /**
     * The orchards' trees, a few hundred leaves each, or the wild ones, up to nineteen thousand: those have one larger blade a
     * block instead of two (user 2026-12-25: 「可以，全部換」), none quite like the next, or their crowns would show rows.
     */
    public enum Style { FRUIT, WILD }

    /** A four-cornered face: corners seen from outside (left top, right top, right bottom, left bottom), x y z each. */
    public record Face(float[] at, float[] uv, float[] normal, float[] tone, boolean twoSided, boolean wood) {}

    /** How far from a block the shape looks: what changes farther away than this does not change it. */
    public static final int REACH = 5;

    static final double SPREAD = 0.78, LEVEL = 0.40, CORE = 6.6 / 16, INSET = 2.6 / 16, LOG_REACH = 4.6, CUT = 3.0;
    private static final double SCALE = 1 / Math.pow(2 * Math.PI * SPREAD * SPREAD, 1.5), FALL = 1 / (2 * SPREAD * SPREAD);

    /** {@code exp(-d * FALL)} for d up to CUT squared, read off a table by the wild trees: they have thousands of blocks to a crown. */
    private static final int STEPS = 512;
    private static final double[] BELL = new double[(int) (CUT * CUT * STEPS) + 2];

    static {
        for (int i = 0; i < BELL.length; i++) BELL[i] = Math.exp(-(double) i / STEPS * FALL);
    }

    private double bell(double d) {
        if (!wild) return Math.exp(-d * FALL);
        double at = d * STEPS;
        int i = (int) at;
        return BELL[i] + (BELL[i + 1] - BELL[i]) * (at - i);
    }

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

    /** What stands there, and all that the cells say of it. */
    private final Cells cells, raw;
    private final boolean wild;
    /** How far a leaf block is felt; beyond 2.4 blocks less than a fiftieth is left of it, and the wild trees have many. */
    private final double cut;
    private final Map<Long, double[]> settled = new HashMap<>();
    private final Map<Long, Double> peaks = new HashMap<>();
    /** Wild trees: the blades of each block as they first fall. */
    private final Map<Long, List<Face>> fallen = new HashMap<>();
    // the middles of the crown's blocks near the point being worked on
    private double[] mids = new double[3 * 512];
    private int count;

    public LeafShape(Cells cells) {
        this(cells, Style.FRUIT);
    }

    public LeafShape(Cells cells, Style style) {
        this.raw = cells;
        this.wild = style == Style.WILD;
        this.cells = wild ? (x, y, z) -> cells.at(x, y, z) & Cells.KIND : cells;
        this.cut = wild ? 2.4 : CUT;
    }

    // ------------------------------------------------------------------------------------------------ the crown's skin

    private boolean leaf(int x, int y, int z) {
        return cells.at(x, y, z) == Cells.LEAF;
    }

    /** Part of the crown: a leaf block, or a log with leaves on it. */
    public boolean crown(int x, int y, int z) {
        int i = spot(x, y, z);
        if (i < 0) return isCrown(x, y, z);
        if (crowns[i] == 0) crowns[i] = (byte) (isCrown(x, y, z) ? 2 : 1);
        return crowns[i] == 2;
    }

    /** Whether light and air come to the leaves from this block. */
    public boolean open(int x, int y, int z) {
        return cells.at(x, y, z) == Cells.OPEN;
    }

    /** Whether the trunk or a branch goes through this block: it is thinner than the block, so light comes past it. */
    public boolean wood(int x, int y, int z) {
        return cells.at(x, y, z) == Cells.LOG;
    }

    private boolean isCrown(int x, int y, int z) {
        int c = cells.at(x, y, z);
        return c == Cells.LEAF || c == Cells.LOG && beside(x, y, z) > 0;
    }

    /** A chunk section with 12 blocks round it: the place in {@link #crowns}, or -1 (looked up each time). */
    private static final int ROUND = 12, WIDE = 16 + 2 * ROUND;
    private final byte[] crowns = new byte[WIDE * WIDE * WIDE];

    private static int spot(int x, int y, int z) {
        int i = x + ROUND, j = y + ROUND, k = z + ROUND;
        return (i | j | k) < 0 || i >= WIDE || j >= WIDE || k >= WIDE ? -1 : (i * WIDE + j) * WIDE + k;
    }

    /** How many of the six blocks beside this one are leaves. */
    private int beside(int x, int y, int z) {
        int n = 0;
        for (int[] o : OUT) if (leaf(x + o[0], y + o[1], z + o[2])) n++;
        return n;
    }

    public boolean lone(int x, int y, int z) {
        return beside(x, y, z) <= (wild ? 0 : 1);
    }

    private void gather(double x, double y, double z, double reach) {
        count = 0;
        for (int i = (int) Math.floor(x - reach); i <= Math.floor(x + reach); i++)
            for (int j = (int) Math.floor(y - reach); j <= Math.floor(y + reach); j++)
                for (int k = (int) Math.floor(z - reach); k <= Math.floor(z + reach); k++) {
                    if (!crown(i, j, k)) continue;
                    double a = i + 0.5 - x, b = j + 0.5 - y, c = k + 0.5 - z;
                    if (a * a + b * b + c * c > reach * reach) continue;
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
            if (d > cut * cut) continue;
            double w = bell(d);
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
            if (d <= cut * cut && crown(x + i, y + j, z + k)) f += bell(d);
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
        gather(x, y, z, cut + most);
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
            if (wild && Math.abs(lv - f) < 5e-4) break;                         // there already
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
        gather(sx, sy, sz, cut + 1.3);
        for (int i = 0; i < 12; i++) {
            double h = (lo + hi) / 2;
            if (depth(sx + OUT[side][0] * h, sy + OUT[side][1] * h, sz + OUT[side][2] * h, null) > lv) lo = h;
            else hi = h;
        }
        return lo - INSET;
    }

    /** Whether a point is so far under the skin that nothing there is seen. */
    public boolean buried(double x, double y, double z) {
        gather(x, y, z, cut);
        return depth(x, y, z, null) > level(x, y, z) * 1.25;
    }

    private static long key(int x, int y, int z) {
        return (x & 0x1FFFFFL) << 42 | (y & 0x1FFFFFL) << 21 | z & 0x1FFFFFL;
    }

    // ------------------------------------------------------------------------------------------------ one block

    /** The leaf block's own faces, or an empty list when it is shut in on all sides. {@code seed}: the block's own, always the same. */
    public List<Face> faces(int x, int y, int z, long seed) {
        int own = wild ? raw.at(x, y, z) : 0;
        List<Face> out;
        if ((own & Cells.FLAME) != 0) {
            out = new ArrayList<>();
            flame(out, x, y, z);
        } else {
            out = shape(x, y, z, seed);
        }
        return switch (tone(x, y, z)) {
            case 0 -> out;
            case Cells.PALE -> paled(out, x, y, z);
            default -> toned(out, x, y, z);
        };
    }

    /** SR2's dream trees are purple below and nearly white on top. Leaf by leaf, as {@link #toned}, but by how far the skin under a leaf looks up. */
    private static List<Face> paled(List<Face> faces, int x, int y, int z) {
        Random q = new Random(seed(x, y, z) * 0x9E3779B97F4A7C15L ^ 0x1B873593L);
        List<Face> out = new ArrayList<>(faces.size());
        for (Face f : faces) {
            double nx = 0, ny = 0, nz = 0;
            for (int c = 0; c < 4; c++) {
                nx += f.normal[c * 3];
                ny += f.normal[c * 3 + 1];
                nz += f.normal[c * 3 + 2];
            }
            double up = ny / Math.max(1e-6, Math.sqrt(nx * nx + ny * ny + nz * nz)), most = f.twoSided ? 0.45 : 0.3;
            int pale = (int) Math.max(0, Math.min(PALES - 1, Math.round((up - 0.20) / 0.70 * (PALES - 1) + uniform(q, -most, most))));
            float[] uv = f.uv.clone();
            for (int c = 0; c < 4; c++) uv[c * 2] += pale * 128;
            out.add(new Face(f.at, uv, f.normal, f.tone, f.twoSided, f.wood));
        }
        return out;
    }

    private int tone(int x, int y, int z) {
        return wild ? raw.at(x, y, z) >> Cells.TONE : 0;
    }

    /**
     * SR2's labyrinth trees go from blue to green. Every leaf is all of one colour, that of its own height give or take one: the colours
     * mix leaf by leaf, without a line across the tree.
     */
    private List<Face> toned(List<Face> faces, int x, int y, int z) {
        int own = tone(x, y, z), above = tone(x, y + 1, z), below = tone(x, y - 1, z);
        double up = above > 0 ? above - own : below > 0 ? own - below : 0, down = below > 0 ? own - below : up;
        Random q = new Random(seed(x, y, z) * 0x9E3779B97F4A7C15L ^ 0x1B873593L);
        List<Face> out = new ArrayList<>(faces.size());
        for (Face f : faces) {
            double h = (f.at[1] + f.at[4] + f.at[7] + f.at[10]) / 4 - y - 0.5, most = f.twoSided ? 0.95 : 0.6;
            int tone = (int) Math.min(TONES, Math.max(1, Math.round(own + h * (h > 0 ? up : down) + uniform(q, -most, most)))) - 1;
            float[] uv = f.uv.clone();
            for (int c = 0; c < 4; c++) {
                uv[c * 2] += tone % ACROSS * 128;
                uv[c * 2 + 1] += tone / ACROSS * 128;
            }
            out.add(new Face(f.at, uv, f.normal, f.tone, f.twoSided, f.wood));
        }
        return out;
    }

    private List<Face> shape(int x, int y, int z, long seed) {
        List<Face> out = new ArrayList<>();
        if (shut(x, y, z)) return out;
        if (wild) seed = seed(x, y, z);
        Random r = new Random(seed * 0x9E3779B97F4A7C15L ^ 0x5DEECE66DL);
        r.nextInt();
        if (lone(x, y, z)) {
            bush(out, x, y, z, log(x, y, z), r);
        } else {
            if (wild) apart(out, x, y, z);
            else blades(out, x, y, z, log(x, y, z), r);
            inner(out, x, y, z, r.nextInt(1 << 12));
        }
        return out;
    }

    /** Coming round every 16 blocks, so that a chunk section knows how the leaves of the next one fall. */
    private static long seed(int x, int y, int z) {
        return 7 + (x & 15) * 31L + (y & 15) * 961L + (z & 15) * 29791L;
    }

    private List<Face> fallen(int x, int y, int z) {
        List<Face> known = fallen.get(key(x, y, z));
        if (known != null) return known;
        List<Face> made = new ArrayList<>(2);
        if (leaf(x, y, z) && !shut(x, y, z) && !lone(x, y, z)) blades(made, x, y, z, log(x, y, z), new Random(seed(x, y, z) * 0x9E3779B97F4A7C15L ^ 0x2545F491L));
        fallen.put(key(x, y, z), made);
        return made;
    }

    /** The block's blades, each moved a little where it would lie in the plane of one near it: two in one plane flicker. */
    private void apart(List<Face> out, int x, int y, int z) {
        List<Face> own = fallen(x, y, z);
        for (Face blade : own) {
            for (int turn = 0; turn < 3; turn++) {
                boolean meets = false;
                for (Face f : out) meets |= meet(blade.at, f.at);
                for (int j = -2; j <= 0 && !meets; j++) for (int i = -2; i <= 2 && !meets; i++) for (int k = -2; k <= 2 && !meets; k++) {
                    if (j == 0 && (i > 0 || i == 0 && k >= 0)) continue;         // of two blocks, only the later one gives way
                    for (Face f : fallen(x + i, y + j, z + k)) meets |= meet(blade.at, f.at);
                }
                if (!meets) break;
                double[] n = cross(way(blade.at, 0, blade.at, 1), way(blade.at, 0, blade.at, 3));
                norm(n);
                float[] at = blade.at.clone();
                for (int c = 0; c < 12; c++) at[c] += (float) (n[c % 3] * 0.022);
                blade = new Face(at, blade.uv, blade.normal, blade.tone, true, false);
            }
            out.add(blade);
        }
    }

    /** Whether the blades {@code a} and {@code b} cover each other, all of {@code b} within a hundredth of a block of {@code a}'s plane. */
    private static boolean meet(float[] a, float[] b) {
        double ux = a[3] - a[0], uy = a[4] - a[1], uz = a[5] - a[2], vx = a[9] - a[0], vy = a[10] - a[1], vz = a[11] - a[2];
        double nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx, most = 0.012 * Math.sqrt(nx * nx + ny * ny + nz * nz);
        for (int c = 0; c < 12; c += 3) if (Math.abs((b[c] - a[0]) * nx + (b[c + 1] - a[1]) * ny + (b[c + 2] - a[2]) * nz) > most) return false;
        double[] n = {nx, ny, nz};
        return !clear(a, b, way(a, 0, a, 1)) && !clear(a, b, way(a, 0, a, 3)) && !clear(a, b, cross(n, way(b, 0, b, 1))) && !clear(a, b, cross(n, way(b, 0, b, 3)));
    }

    /** Whether the two lie side by side, seen along {@code way}. */
    private static boolean clear(float[] a, float[] b, double[] way) {
        double a0 = 9e9, a1 = -9e9, b0 = 9e9, b1 = -9e9;
        for (int c = 0; c < 12; c += 3) {
            double p = a[c] * way[0] + a[c + 1] * way[1] + a[c + 2] * way[2], q = b[c] * way[0] + b[c + 1] * way[1] + b[c + 2] * way[2];
            a0 = Math.min(a0, p);
            a1 = Math.max(a1, p);
            b0 = Math.min(b0, q);
            b1 = Math.max(b1, q);
        }
        return Math.min(a1, b1) <= Math.max(a0, b0);
    }

    private static double[] way(float[] a, int i, float[] b, int j) {
        return new double[]{b[j * 3] - a[i * 3], b[j * 3 + 1] - a[i * 3 + 1], b[j * 3 + 2] - a[i * 3 + 2]};
    }

    /** Deep in the crown: leaves on every side, none of them a bush of its own. Most of a big tree is that. */
    private boolean shut(int x, int y, int z) {
        for (int[] o : OUT) if (!leaf(x + o[0], y + o[1], z + o[2]) || lone(x + o[0], y + o[1], z + o[2])) return false;
        return true;
    }

    /** The nearest log, counted from the block, or null. */
    private int[] log(int x, int y, int z) {
        for (int[] c : LOG_CELLS) if (cells.at(x + c[0], y + c[1], z + c[2]) == Cells.LOG) return c;
        return null;
    }

    /** The blade's size in texels: the orchards', the wild trees', and those of their lower edge and top. */
    private static final int[] CARD = {24, 22}, LONG = {30, 28}, SHORT = {30, 18};

    /** One blade: a picture hung from {@code root}, {@code side} across it and {@code along} down it; lit as the skin under it. */
    private static void card(List<Face> out, double[] root, double[] side, double[] along, int pick, int[] size, float light, double[] n) {
        int w = size[0], h = size[1], u = pick * (w + 2), v = size == SHORT ? 110 : 0;
        float root1 = size == CARD ? 0.76F : 0.80F * light;
        float[] at = new float[12];
        for (int c = 0; c < 4; c++) for (int a = 0; a < 3; a++)
            at[c * 3 + a] = (float) (root[a] + side[a] * (c == 0 || c == 3 ? -w : w) / 32.0 + (c > 1 ? along[a] * h / 16.0 : 0));
        out.add(new Face(at, new float[]{u, v, u + w, v, u + w, v + h, u, v + h}, four(n), new float[]{root1, root1, light, light}, true, false));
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
        gather(x + 0.5, y + 0.5, z + 0.5, cut);
        double[] g = new double[3];
        depth(x + 0.5, y + 0.5, z + 0.5, g);
        norm(g);
        for (int a = 0; a < 3; a++) g[a] = -g[a];
        List<double[]> ways = new ArrayList<>();                                // which way the leaves come out
        boolean ew = open[EAST] && open[WEST], ns = open[SOUTH] && open[NORTH];
        double[] point = wild && open[UP] ? point(x, y, z) : null;              // where a crown comes to a point: blades all round it, hanging down
        boolean tip = point != null;
        if (wild && ew && ns && !tip) {                                         // open all round: one pair, across the next block's
            ew = (x + y + z & 1) == 0;
            ns = !ew;
        }
        if (tip) {
            double off = Math.hypot(x + 0.5 - point[0], z + 0.5 - point[1]), way = off < 0.1 ? r.nextDouble() * 1.57 : Math.atan2(x + 0.5 - point[0], z + 0.5 - point[1]);
            for (int k = 0; k < (off < 0.1 ? 4 : 2); k++) {
                double a = way + (off < 0.1 ? k * 1.57 : (k - 0.5) * 0.9);
                ways.add(new double[]{Math.sin(a), 0, Math.cos(a)});
            }
            ew = ns = false;
        }
        if (ew) {                                                               // a thin wall: both sides
            ways.add(new double[]{1, 0, 0});
            ways.add(new double[]{-1, 0, 0});
        }
        if (ns) {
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
            if (wild) {
                ways.add(turn(f, uniform(r, -0.45, 0.45)));
                if (open[UP] && g[1] > 0.55) ways.add(turn(f, Math.PI + uniform(r, -0.5, 0.5)));     // the skin's top: one the other way, or its middle stays bare
            } else {
                ways.add(turn(f, uniform(r, -0.2, 0.2)));
                if (g[1] > -0.45) ways.add(turn(f, (r.nextBoolean() ? 1 : -1) * uniform(r, 0.5, 0.75)));
            }
        }
        double lift = ((x + 2 * z & 3) * 0.5 + (y & 1) * 0.25) / 16;               // the blades of blocks beside each other never lie in one plane
        for (int j = 0; j < ways.size(); j++) {
            double[] f = ways.get(j), w = {f[2], 0, -f[0]};
            double step = wild ? uniform(r, 0, 0.34) : ((x + z) & 1) * 0.16 + j * 0.1, aside = wild ? uniform(r, -0.3, 0.3) : 0.22 * (j > 0 ? 1 : -1);
            int[] size = !wild ? CARD : tip ? LONG : open[DOWN] || j > 0 && !ew && !ns ? SHORT : LONG;
            double[] q = settle(x + 0.5 + f[0] * 0.2 + w[0] * aside, y + 0.86 - step, z + 0.5 + f[2] * 0.2 + w[2] * aside, 1.1);
            double[] n = {q[3], q[4], q[5]}, down;
            boolean under = n[1] < -0.3;
            double hang = wild ? 0.13 + 0.07 * (x + 2 * z & 3) + 0.035 * (y & 1) : 0.25;     // under the crown, each at its own slant
            if (under) down = new double[]{f[0] * hang, -1, f[2] * hang};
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
                double l = 0.95 * size[1] / 16.0;
                double[] e = settle(q[0] + down[0] * l, q[1] + down[1] * l, q[2] + down[2] * l, 1.1);
                for (int a = 0; a < 3; a++) end[a] = e[a] + e[3 + a] * ((3.2 + 1.2 * j) / 16 + lift);
            }
            if (tip) {                                                          // from the very top, close to the skin all the way down
                double[] top = settle(point[0], y + 1, point[1], 1.1), foot = settle(point[0] + f[0] * 0.5, top[1] - 1.7, point[1] + f[2] * 0.5, 1.1);
                double[] at = {point[0] + f[0] * 0.06, top[1] + 0.02 + 0.03 * j, point[1] + f[2] * 0.06};
                for (int a = 0; a < 3; a++) {
                    root[a] = Math.min(Math.max(at[a], cell[a] + 0.01), cell[a] + 0.99);
                    end[a] = foot[a] + foot[3 + a] * (0.8 + 0.8 * j) / 16;
                }
                n = new double[]{f[0] * 0.85, 0.5, f[2] * 0.85};
            }
            double[] along = {end[0] - root[0], end[1] - root[1], end[2] - root[2]};
            double over = dot(along, w);
            for (int a = 0; a < 3; a++) along[a] -= w[a] * over;
            norm(along);
            double[] across = w;
            float light = 1;
            if (wild) {                                                         // none hangs quite like the next, and some boughs are lighter
                double lean = uniform(r, -0.26, 0.26), cl = Math.cos(lean), sl = Math.sin(lean);
                across = new double[3];
                for (int a = 0; a < 3; a++) {
                    across[a] = w[a] * cl - along[a] * sl;
                    along[a] = along[a] * cl + w[a] * sl;
                }
                light = (float) (0.91 + 0.07 * bough(x, y, z) + uniform(r, -0.03, 0.03));
            }
            double[] nn = cross(along, w);
            if (dot(nn, n) < 0) for (int a = 0; a < 3; a++) nn[a] = -nn[a];
            for (int a = 0; a < 3; a++) nn[a] = nn[a] * 0.8 + (a == 1 ? 0.3 : 0);
            norm(nn);
            card(out, root, across, along, r.nextInt(4), size, light, nn);
        }
    }

    /** -1 to 1, changing slowly from block to block and coming round every 16, so that two chunk sections go on with it. */
    private static double bough(int x, int y, int z) {
        double t = Math.PI / 8;
        return (Math.sin((2 * x + z) * t) + Math.sin((3 * z - y) * t) + Math.sin((3 * y + x) * t)) / 3;
    }

    /** The middle (x, z) of the few leaves a crown ends in at this height, or null where it is wider than two blocks. */
    private double[] point(int x, int y, int z) {
        int n = 0;
        double a = 0, b = 0;
        for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) {
            if (!crown(x + i, y, z + j)) continue;
            if (i * i > 1 || j * j > 1 || crown(x + i, y + 1, z + j)) return null;
            n++;
            a += x + i + 0.5;
            b += z + j + 0.5;
        }
        return n > 4 ? null : new double[]{a / n, b / n};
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
        if (log != null && l < 1.6) twig(out, x, y, z, log, wild ? 100 : 104, wild ? 42 : 0);
    }

    /** From inside the log to the middle of the bush. */
    private static void twig(List<Face> out, int x, int y, int z, int[] log, float u0, float v0) {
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
            out.add(new Face(at, new float[]{u0, v0, u0 + 2.6F, v0, u0 + 2.6F, v0 + e, u0, v0 + e}, four(out1), new float[]{1, 1, 1, 1}, false, true));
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

    // ------------------------------------------------------------------------------------------------ the labyrinth's cypress

    /** One layer of a cypress' crown: how wide it is (the radius of a disc of as many blocks), and its blocks. */
    private record Layer(double r, List<int[]> cells) {}

    /** How many layers over and under a block its leaves look at. */
    private static final int NEAR = 7;
    private final Map<Long, Layer> layers = new HashMap<>();

    /** Leaves of a cypress, or the trunk they stand round. */
    private boolean cypress(int x, int y, int z) {
        int c = raw.at(x, y, z);
        return (c & Cells.FLAME) != 0 || (c & Cells.KIND) == Cells.LOG && crown(x, y, z);
    }

    /** The blocks of a cypress joined to this one in its layer, no farther than {@code reach} to each side. */
    private List<int[]> joined(int x, int y, int z, int reach) {
        List<int[]> all = new ArrayList<>();
        java.util.Set<Long> seen = new java.util.HashSet<>();
        all.add(new int[]{x, z});
        seen.add(key(x, 0, z));
        for (int i = 0; i < all.size(); i++) for (int f = 0; f < 4; f++) {
            int a = all.get(i)[0] + OUT[f][0], b = all.get(i)[1] + OUT[f][2];
            if (Math.abs(a - x) <= reach && Math.abs(b - z) <= reach && seen.add(key(a, 0, b)) && cypress(a, y, b)) all.add(new int[]{a, b});
        }
        return all;
    }

    /** The layer round the trunk's upright {@code ax, az}, or null where the crown has none. */
    private Layer layer(int ax, int y, int az) {
        Layer known = layers.get(key(ax, y, az));
        if (known != null) return known;
        if (!cypress(ax, y, az)) return null;
        List<int[]> all = joined(ax, y, az, 4);
        all.sort(Arrays::compare);
        Layer l = new Layer(Math.sqrt(all.size() / Math.PI), all);
        layers.put(key(ax, y, az), l);
        return l;
    }

    /** The middle (x, z) of the cypress a leaf belongs to: every layer of its crown is the same all round (mod_trees.py sees to that). */
    private int[] stem(int x, int y, int z) {
        double a = 0, b = 0;
        List<int[]> all = joined(x, y, z, 8);
        for (int[] c : all) {
            a += c[0];
            b += c[1];
        }
        return new int[]{(int) Math.round(a / all.size()), (int) Math.round(b / all.size())};
    }

    /** SR2's cypress: a flame round its trunk, widest low down, its leaves pointing up. */
    private void flame(List<Face> out, int x, int y, int z) {
        int[] stem = stem(x, y, z);
        int ax = stem[0], az = stem[1], low = y, high = y;
        Layer own = layer(ax, y, az);
        while (low > y - NEAR && layer(ax, low - 1, az) != null) low--;          // farther away than that it changes nothing here
        while (high < y + NEAR && layer(ax, high + 1, az) != null) high++;
        double[] r = new double[high - low + 4];                                // one for each layer, and one more at each end
        for (int j = low; j <= high; j++) r[j - low + 1] = layer(ax, j, az).r;
        r[0] = r[1] * 0.45;
        r[high - low + 2] = -0.12;
        double[] s = r.clone();
        for (int i = 1; i <= high - low + 1; i++) s[i] = (r[i - 1] + 2 * r[i] + r[i + 1]) / 4;
        final int foot = low;
        final double cx = ax + 0.5, cz = az + 0.5, tipY = high + 1.12;
        java.util.function.DoubleUnaryOperator rad = h -> {
            double p = Math.min(Math.max(h - foot + 0.5, 0), s.length - 1.001);
            return Math.max(0.03, s[(int) p] + (s[(int) p + 1] - s[(int) p]) * (p - (int) p));
        };
        // the dark body, by the layer's leaf next to its middle
        int[] mid = null;
        for (int[] c : own.cells) if (leaf(c[0], y, c[1]) && (mid == null || Math.hypot(c[0] - ax, c[1] - az) < Math.hypot(mid[0] - ax, mid[1] - az))) mid = c;
        if (mid != null && mid[0] == x && mid[1] == z) {
            double[] hs = y == low ? new double[]{y + 0.12, y + 0.62, y + 1} : new double[]{y, y + 1};
            for (int i = 0; i + 1 < hs.length; i++) {
                double a = y == low && i == 0 ? 0.08 : Math.max(0.05, rad.applyAsDouble(hs[i]) - (y == low && i == 1 ? 0.30 : 0.19)), b = y == high ? 0.04 : Math.max(0.05, rad.applyAsDouble(hs[i + 1]) - (y == low && i == 0 ? 0.30 : 0.19));
                body(out, cx, cz, hs[i], a, hs[i + 1], b);
            }
        }
        Random q = new Random((y & 15) * 341873128712L + (ax & 15) * 31L + (az & 15) * 132897987541L);      // as seed(): two sections agree
        int lay = high - low + 1, full = Math.min(28, 11 + 3 * lay), n = Math.max(6, (int) Math.round(2 * Math.PI * rad.applyAsDouble(y + 0.5) * 1.25));
        double first = q.nextDouble() * 6.28;
        for (int row = y == low ? -1 : 0; row < 1; row++) for (int k = 0; k < n; k++) {
            double way = first + (k + 0.5 * row + uniform(q, -0.12, 0.12)) * 2 * Math.PI / n, sin = Math.sin(way), cos = Math.cos(way);
            double h0 = y + (row < 0 ? 0.08 : uniform(q, 0.05, 0.45)), r0 = row < 0 ? 0.16 : Math.max(0.07, rad.applyAsDouble(h0) - 0.24), h1, r1, out1 = uniform(q, 0.10, 0.24);
            int pick = q.nextInt(3), len = full - q.nextInt(4), px;
            double light = uniform(q, 0.96, 1.04), lean = uniform(q, -0.09, 0.09);
            if (row < 0) {                                                      // the underside: out from the trunk, and up round the edge
                h1 = y + uniform(q, 0.62, 0.9);
                r1 = rad.applyAsDouble(h1) + out1 * 0.8;
                light -= 0.08;
            } else {
                h1 = h0 + len / 16.0;
                r1 = rad.applyAsDouble(h1) + out1;
                if (h1 > tipY - 0.55) {                                         // up there they close to a point
                    h1 = Math.min(h1, tipY - uniform(q, 0, 0.5));
                    r1 = 0.02 + 0.22 * (tipY - h1);
                }
            }
            if (y == high) {
                if (k > 3) continue;
                way = first + k * Math.PI / 2;
                sin = Math.sin(way);
                cos = Math.cos(way);
                pick = 3;
                h0 = y + 0.04 + 0.05 * k;
                r0 = 0.10;
                h1 = tipY + 0.28 - 0.07 * k;
                r1 = 0.015;
                lean = 0;
            }
            double[] root = {cx + sin * r0, h0, cz + cos * r0};
            int[] at = null;
            for (int[] c : own.cells) if (leaf(c[0], y, c[1]) && (at == null || Math.hypot(c[0] + 0.5 - root[0], c[1] + 0.5 - root[2]) < Math.hypot(at[0] + 0.5 - root[0], at[1] + 0.5 - root[2]) - 1e-9)) at = c;
            if (at == null || at[0] != x || at[1] != z) continue;
            root[0] = Math.min(Math.max(root[0], x + 0.03), x + 0.97);          // every blade is rooted in its block
            root[2] = Math.min(Math.max(root[2], z + 0.03), z + 0.97);
            double[] along = {cx + sin * r1 - root[0], h1 - h0, cz + cos * r1 - root[2]}, side = {cos, 0, -sin};
            px = Math.min(28, (int) Math.round(Math.sqrt(dot(along, along)) * 16));
            norm(along);
            double over = dot(along, side);
            for (int a = 0; a < 3; a++) along[a] -= side[a] * over;
            norm(along);
            double c1 = Math.cos(lean), s1 = Math.sin(lean);
            double[] across = new double[3], up = new double[3], lit = {sin * 0.85, 0.42, cos * 0.85};
            for (int a = 0; a < 3; a++) {
                across[a] = side[a] * c1 - along[a] * s1;
                up[a] = along[a] * c1 + side[a] * s1;
            }
            norm(lit);
            int u = pick == 3 ? 108 : 50 + 16 * pick, w = 15;
            float[] p = new float[12];
            for (int c = 0; c < 4; c++) for (int a = 0; a < 3; a++) p[c * 3 + a] = (float) (root[a] + across[a] * (c == 0 || c == 3 ? -w : w) / 32.0 + (c < 2 ? up[a] * px / 16.0 : 0));
            float t1 = (float) light, t0 = 0.84F * t1;
            out.add(new Face(p, new float[]{u, 60, u + w, 60, u + w, 60 + px, u, 60 + px}, four(lit), new float[]{t1, t1, t0, t0}, true, false));
        }
    }

    /** Eight sides round the middle, from one height to another. */
    private static void body(List<Face> out, double cx, double cz, double h0, double r0, double h1, double r1) {
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4, b = a + Math.PI / 4, m = a + Math.PI / 8, slope = r0 - r1, high = h1 - h0;
            float[] at = {(float) (cx + Math.sin(a) * r1), (float) h1, (float) (cz + Math.cos(a) * r1), (float) (cx + Math.sin(b) * r1), (float) h1, (float) (cz + Math.cos(b) * r1),
                    (float) (cx + Math.sin(b) * r0), (float) h0, (float) (cz + Math.cos(b) * r0), (float) (cx + Math.sin(a) * r0), (float) h0, (float) (cz + Math.cos(a) * r0)};
            double[] n = {Math.sin(m) * high, slope, Math.cos(m) * high};
            norm(n);
            float top = len(at, 0, 1), foot = len(at, 3, 2), tall = (float) Math.min(31, Math.hypot(high, slope) * 16), u = (k & 1) * 8;
            out.add(new Face(at, new float[]{u, 42, u + top, 42, u + foot, 42 + tall, u, 42 + tall}, four(n), new float[]{0.70F, 0.70F, 0.70F, 0.70F}, false, false));
        }
    }
}
