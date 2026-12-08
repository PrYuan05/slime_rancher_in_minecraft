package com.pryuan.mcslime.world.terrain;

import java.util.Arrays;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Built-up landforms laid over a zone's ground, all as functions of position (so every window and chunk
 * agrees): Great-Wall-like curtain walls that wind across the zone and block routes except at a few
 * passes, with a crenellated walkway and watchtowers; tiered round plateaus ("cake" mesas); and the ways
 * up them - smooth ramps, block staircases and staircases with a landing that wrap around each tier, plus
 * flat or gently sloping land bridges between neighbouring plateaus.
 *
 * <p>{@link #at} gives the landform height of a column (or -infinity) and what built it; a zone takes
 * {@code max(ground, height)} and uses the {@link Kind} to paint walkways and steps.
 */
public final class Landforms {
    public enum Kind { GROUND, WALL, TOWER, MESA, RAMP, STAIRS, BRIDGE }

    /** Tunables; zones adjust the defaults. */
    public static final class Spec {
        /** Size of the wall-line noise: walls are its zero contours, so this is roughly their spacing. */
        public double wallScale = 320;
        public double wallHalf = 3, wallHeight = 18, wallBatter = 5;
        /** Earth bank heaped against the wall foot: its height as a share of the wall, and run per block of height. */
        public double footShare = 0.38, footRun = 2.4;
        /** Gap noise above this opens a pass through the wall (higher = fewer passes). */
        public double gapLevel = 0.42;
        public double towerCell = 140, towerHalf = 4.5, towerExtra = 6, towerChance = 0.8;

        public int mesaCell = 110;
        public double mesaChance = 0.5, r1Min = 16, r1Max = 25, tierHMin = 6, tierHMax = 9, rampWidth = 4;
        public int tiersMin = 2, tiersMax = 4;
        public double bridgeChance = 0.6, bridgeMaxLen = 180, bridgeHalf = 2.5;
    }

    /** Where plateaus may stand (their centre). */
    @FunctionalInterface
    public interface Allowed {
        boolean at(double x, double z);
    }

    /** Height of the landforms at a column and what built them; {@code h} is -infinity for none. */
    public static final class Hit {
        public double h = Double.NEGATIVE_INFINITY;
        public Kind kind = Kind.GROUND;

        void offer(double height, Kind k) {
            if (height > h) {
                h = height;
                kind = k;
            }
        }
    }

    record Mesa(double x, double z, double base, double wob, double phase, double[] r, double[] top,
                double[] rampAngle, int[] style) {}

    private record Tower(double x, double z, double cos, double sin, double top) {}

    private static final Mesa NO_MESA = new Mesa(0, 0, 0, 0, 0, new double[0], new double[0], new double[0], new int[0]);
    private static final Tower NO_TOWER = new Tower(0, 0, 1, 0, 0);

    private final long seed;
    final Spec sp;
    private final Noise line, gap;
    private final Sculpt.Height base;
    /** 0..1 scale on wall height (0 = no wall), e.g. to keep a landmark's surroundings open; null = walls everywhere. */
    private volatile Sculpt.Height wallMask;
    private final Allowed allowed;
    private final ConcurrentHashMap<Long, Mesa> mesas = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Tower> towers = new ConcurrentHashMap<>();

    public Landforms(long seed, Spec spec, Sculpt.Height base, Allowed allowed) {
        this.seed = seed;
        this.sp = spec;
        this.line = new Noise(seed ^ 0x3C6EF372FE94F82BL);
        this.gap = new Noise(seed ^ 0x1F83D9ABFB41BD6BL);
        this.base = base;
        this.allowed = allowed;
    }

    private static double smoothstep(double a, double b, double x) {
        double t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    private static double range(SplittableRandom r, double a, double b) {
        return a + r.nextDouble() * (b - a);
    }

    private SplittableRandom rng(long salt, long i, long j) {
        return new SplittableRandom(seed * 0x9E3779B97F4A7C15L ^ salt * 0xC2B2AE3D27D4EB4FL
                ^ i * 0x165667B19E3779F9L ^ j * 0x27D4EB2F165667C5L);
    }

    private static long key(int i, int j) {
        return ((long) i << 32) ^ (j & 0xffffffffL);
    }

    private static boolean merlon(double x, double z) {
        return ((Math.floorDiv((int) Math.floor(x), 2) + Math.floorDiv((int) Math.floor(z), 2)) & 1) == 0;
    }

    // ------------------------------------------------------------------ curtain walls

    /** Scales wall height by {@code mask} (0..1); set before any terrain is generated. */
    public void maskWalls(Sculpt.Height mask) {
        this.wallMask = mask;
    }

    private double wallMask(double x, double z) {
        Sculpt.Height m = wallMask;
        return m == null ? 1 : m.at(x, z);
    }

    double lineF(double x, double z) {
        return line.fbm(x, z, sp.wallScale, 2);
    }

    /** 1 where a pass opens the wall, 0 where it stands. */
    public double gapOpen(double x, double z) {
        return smoothstep(sp.gapLevel, sp.gapLevel + 0.07, gap.fbm(x, z, 190, 1));
    }

    private void wall(double x, double z, Hit out) {
        double f = lineF(x, z);
        double gx = (lineF(x + 1, z) - lineF(x - 1, z)) * 0.5, gz = (lineF(x, z + 1) - lineF(x, z - 1)) * 0.5;
        double g2 = gx * gx + gz * gz;
        if (g2 < 1e-12) return;
        double d = Math.abs(f) / Math.sqrt(g2);
        double footMax = sp.wallHeight * sp.footShare * 1.25;
        double reach = sp.wallHalf + Math.max(sp.wallHeight * 2.5 / sp.wallBatter, footMax * sp.footRun + 1);
        if (d > reach) return;
        double open = gapOpen(x, z);
        double height = sp.wallHeight * (1 - open) * wallMask(x, z);
        if (height < 1) return;
        // the wall rises out of a sloping bank of earth, not straight off flat ground; the bank swells and thins along it
        double foot = height * sp.footShare * (0.95 + 0.30 * line.fbm(x + 777, z - 333, 60, 1));
        if (foot > 1) {
            double w = foot * sp.footRun, t = (d - sp.wallHalf - 1) / w;
            if (t < 1) {
                double k = t <= 0 ? 1 : (1 - t) * (1 - t);
                out.offer(base.at(x, z) + foot * k, Kind.GROUND);
            }
        }
        // level walkway: the top follows the ground under the wall's centre line, not each column's own ground
        double px = x - f * gx / g2, pz = z - f * gz / g2;
        double top = Math.floor(base.at(px, pz) + height);
        if (d <= sp.wallHalf) {
            boolean parapet = d > sp.wallHalf - 1.2 && open < 0.05 && merlon(x, z);
            out.offer(parapet ? top + 1 : top, Kind.WALL);
        } else {
            out.offer(top - (d - sp.wallHalf) * sp.wallBatter, Kind.WALL);
        }
    }

    private Tower tower(int i, int j) {
        return towers.computeIfAbsent(key(i, j), k -> {
            SplittableRandom r = rng(71, i, j);
            if (r.nextDouble() > sp.towerChance) return NO_TOWER;
            double c = sp.towerCell;
            double x = (i + range(r, 0.2, 0.8)) * c, z = (j + range(r, 0.2, 0.8)) * c;
            double gx = 0, gz = 0;
            for (int it = 0; it < 6; it++) {   // walk onto the wall line
                double f = lineF(x, z);
                gx = (lineF(x + 1, z) - lineF(x - 1, z)) * 0.5;
                gz = (lineF(x, z + 1) - lineF(x, z - 1)) * 0.5;
                double g2 = gx * gx + gz * gz;
                if (g2 < 1e-12) return NO_TOWER;
                x -= f * gx / g2;
                z -= f * gz / g2;
            }
            double g = Math.hypot(gx, gz);
            if (Math.abs(lineF(x, z)) / g > 0.5) return NO_TOWER;
            if (x < i * c || x >= (i + 1) * c || z < j * c || z >= (j + 1) * c) return NO_TOWER;
            if (gapOpen(x, z) > 0.02) return NO_TOWER;
            // square tower aligned with the wall (its axes along the wall and across it)
            if (wallMask(x, z) < 0.99) return NO_TOWER;
            return new Tower(x, z, gx / g, gz / g, Math.floor(base.at(x, z) + sp.wallHeight + sp.towerExtra));
        });
    }

    private void towers(double x, double z, Hit out) {
        int ci = (int) Math.floor(x / sp.towerCell), cj = (int) Math.floor(z / sp.towerCell);
        for (int i = ci - 1; i <= ci + 1; i++) {
            for (int j = cj - 1; j <= cj + 1; j++) {
                Tower t = tower(i, j);
                if (t == NO_TOWER) continue;
                double dx = x - t.x, dz = z - t.z;
                double u = Math.abs(dx * t.cos + dz * t.sin), v = Math.abs(-dx * t.sin + dz * t.cos);
                double m = Math.max(u, v);
                if (m > sp.towerHalf) continue;
                out.offer(m > sp.towerHalf - 1.1 && merlon(x, z) ? t.top + 1 : t.top, Kind.TOWER);
            }
        }
    }

    // ------------------------------------------------------------------ tiered plateaus

    Mesa mesa(int i, int j) {
        return mesas.computeIfAbsent(key(i, j), k -> {
            SplittableRandom r = rng(83, i, j);
            if (r.nextDouble() > sp.mesaChance) return NO_MESA;
            double c = sp.mesaCell, margin = sp.r1Max + sp.rampWidth + 3;
            double x = i * c + range(r, margin, c - margin), z = j * c + range(r, margin, c - margin);
            if (!allowed.at(x, z)) return NO_MESA;
            int n = sp.tiersMin + r.nextInt(sp.tiersMax - sp.tiersMin + 1);
            double[] rad = new double[n], top = new double[n], ang = new double[n];
            int[] style = new int[n];
            double b = Math.floor(base.at(x, z));
            int used = 0;
            double level = b;
            for (int t = 0; t < n; t++) {
                double rr = t == 0 ? range(r, sp.r1Min, sp.r1Max) : rad[t - 1] - range(r, sp.rampWidth + 3, sp.rampWidth + 7);
                if (rr < 5) break;
                rad[t] = rr;
                level += Math.round(range(r, sp.tierHMin, sp.tierHMax));
                top[t] = level;
                ang[t] = r.nextDouble() * Math.PI * 2;
                style[t] = r.nextInt(3);
                used++;
            }
            if (used == 0) return NO_MESA;
            return new Mesa(x, z, b, range(r, 0.03, 0.07), r.nextDouble() * Math.PI * 2,
                    Arrays.copyOf(rad, used), Arrays.copyOf(top, used), Arrays.copyOf(ang, used), Arrays.copyOf(style, used));
        });
    }

    boolean isMesa(Mesa m) {
        return m != NO_MESA;
    }

    /** Rim wobble: a smooth function of angle, so tiers are round but not compass-perfect. */
    static double rim(Mesa m, double a) {
        return 1 + m.wob * (0.6 * Math.sin(3 * a + m.phase) + 0.4 * Math.sin(5 * a + 2 * m.phase));
    }

    /** Length of a connection rising {@code rise} blocks in a given style (0 ramp, 1 stairs, 2 stairs with a landing). */
    static double run(int style, double rise) {
        return switch (style) {
            case 0 -> rise * 2.2;
            case 1 -> rise;
            default -> rise + 4;
        };
    }

    /** Height above the start of a connection at distance {@code s} along it. */
    static double climb(int style, double rise, double s) {
        return switch (style) {
            case 0 -> rise * s / run(0, rise);
            case 1 -> Math.min(rise, Math.floor(s) + 1);
            default -> {
                double half = Math.floor(rise / 2);
                if (s < half) yield Math.floor(s) + 1;
                if (s < half + 4) yield half;
                yield Math.min(rise, half + Math.floor(s - half - 4) + 1);
            }
        };
    }

    private void mesaAt(Mesa m, double x, double z, Hit out) {
        double dx = x - m.x, dz = z - m.z;
        double dist = Math.hypot(dx, dz);
        if (dist > (m.r[0] + sp.rampWidth) * (1 + m.wob) + 1) return;
        double a = Math.atan2(dz, dx);
        double rho = dist / rim(m, a);
        for (int t = m.r.length - 1; t >= 0; t--) {
            if (rho <= m.r[t]) {
                out.offer(m.top[t], Kind.MESA);
                break;
            }
        }
        // the way up to each tier wraps around the tier's foot, on the level below
        for (int t = 0; t < m.r.length; t++) {
            if (rho < m.r[t] || rho > m.r[t] + sp.rampWidth) continue;
            double low = t == 0 ? m.base : m.top[t - 1];
            double rise = m.top[t] - low;
            double rm = m.r[t] + sp.rampWidth * 0.5;
            double da = a - m.rampAngle[t];
            da -= Math.floor(da / (Math.PI * 2)) * Math.PI * 2;
            double s = da * rm;
            if (s > run(m.style[t], rise)) continue;
            out.offer(low + climb(m.style[t], rise, s), m.style[t] == 0 ? Kind.RAMP : Kind.STAIRS);
        }
    }

    /** Land bridge from plateau {@code a}'s first tier to {@code b}'s, flat or gently sloping (stepped when steep). */
    private void bridge(Mesa a, Mesa b, double x, double z, Hit out) {
        double ux = b.x - a.x, uz = b.z - a.z, len = Math.hypot(ux, uz);
        if (len > sp.bridgeMaxLen) return;
        ux /= len;
        uz /= len;
        double s = (x - a.x) * ux + (z - a.z) * uz, q = Math.abs(-(x - a.x) * uz + (z - a.z) * ux);
        double sa = a.r[0] * 0.95, sb = len - b.r[0] * 0.95;
        if (q > sp.bridgeHalf || s < sa || s > sb || sb - sa < 4) return;
        double ha = a.top[0], hb = b.top[0];
        double h = ha + (hb - ha) * (s - sa) / (sb - sa);
        boolean steep = Math.abs(hb - ha) / (sb - sa) > 0.45;
        out.offer(steep ? Math.floor(h) + 1 : h, steep ? Kind.STAIRS : Kind.BRIDGE);
    }

    private void plateaus(double x, double z, Hit out) {
        int ci = (int) Math.floor(x / sp.mesaCell), cj = (int) Math.floor(z / sp.mesaCell);
        for (int i = ci - 1; i <= ci + 1; i++) {
            for (int j = cj - 1; j <= cj + 1; j++) {
                Mesa m = mesa(i, j);
                if (m == NO_MESA) continue;
                mesaAt(m, x, z, out);
                for (int dir = 0; dir < 2; dir++) {
                    if (rng(97 + dir, i, j).nextDouble() > sp.bridgeChance) continue;
                    Mesa o = mesa(dir == 0 ? i + 1 : i, dir == 0 ? j : j + 1);
                    if (o != NO_MESA) bridge(m, o, x, z, out);
                }
            }
        }
    }

    // ------------------------------------------------------------------ queries

    /** Landform height and kind at a column (into {@code out}, which is reset). */
    public Hit at(double x, double z, Hit out) {
        out.h = Double.NEGATIVE_INFINITY;
        out.kind = Kind.GROUND;
        wall(x, z, out);
        towers(x, z, out);
        plateaus(x, z, out);
        return out;
    }

    /** {@code max(ground, landforms)}. */
    public double over(double x, double z, double ground) {
        return Math.max(ground, at(x, z, new Hit()).h);
    }

    /** What shapes a column whose plain ground is {@code ground}: a landform kind, or GROUND. */
    public Kind kind(double x, double z, double ground) {
        Hit h = at(x, z, new Hit());
        return h.h > ground ? h.kind : Kind.GROUND;
    }

    /** True where trees would block a walkway, a step or a wall. */
    public boolean keepClear(double x, double z, double ground) {
        Kind k = kind(x, z, ground);
        return k == Kind.WALL || k == Kind.TOWER || k == Kind.RAMP || k == Kind.STAIRS || k == Kind.BRIDGE;
    }
}
