package com.pryuan.mcslime.world.terrain;

import java.util.ArrayList;
import java.util.List;
import java.util.SplittableRandom;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Ember Valley's rock country, shaped after the scene files of SR2 (zoneGorge_Area1 to 5): broad rounded slabs of rock
 * piled into mountains with a wide foot of low shelves, curved ridges round a glade, scattered outcrops, and round
 * sunken bowls with a pond and a broken rim. Every slab has a nearly flat top and a steep side, so the land steps up in
 * big pieces instead of rolling at one height.
 *
 * <p>Slabs never reach into a canyon: the gorges stay open, and a mountain on both banks makes a deep one. Everything is
 * a function of position and seed, so all chunks agree.
 */
final class EmberCrags {
    /** What the crags need to know of the land under them. */
    interface Land {
        /** Height of the plateau at (x, z), without crags. */
        double plateau(double x, double z);

        /** Blocks to the nearest canyon's edge (large when far away, 0 or less inside one); {@code slot}: to the narrow bed itself, for a gorge through a mountain. */
        double toCanyon(double x, double z, boolean slot);

        /** Blocks a slab may reach at (x, z) before it touches a building, a cave or a path that must stay clear. */
        double room(double x, double z);

        /** How much of the height at (x, z) is the zone's own (1), and not levelled toward a building or the coast (0). */
        double share(double x, double z);
    }

    /**
     * One slab: an oval of half-widths (rx, rz) turned by (cos, sin), its top at {@code top}. With {@code dome} over 0 it is
     * a round rock instead: half a ball that comes down by {@code dome} blocks from its middle to its outline.
     */
    record Slab(double x, double z, double rx, double rz, double cos, double sin, double top, int tone, double dome) {
        double reach() {
            return Math.max(rx, rz) * 1.08;
        }
    }

    /** A mountain: centre, radius of its foot, height over the plateau. */
    record Mountain(double x, double z, double r, double h) {}

    /** A curved ridge: the circle it follows, the angles it starts and ends at, half its width, its height. */
    record Ridge(double x, double z, double r, double from, double to, double half, double h) {}

    /** A round sunken bowl: centre, radius, depth under the plateau and the way out. */
    record Bowl(double x, double z, double r, double depth, double out) {}

    static final int SLAB_CELL = 15, TILE = 32, BOWL_CELL = 230;
    /** More layers than any slab has over the ground. */
    private static final int LAYERS = 13;
    /** The largest reach of any slab, with the raggedness of its outline. */
    private static final double MAX_REACH = 27;

    private final long seed;
    private final Noise n;
    private final Land land;
    private final List<Mountain> mountains;
    private final List<Ridge> ridges;
    private final int maxTop;
    /** Whether round bowls are sunk into the open country (not where the land lies at sea level: they would all be ponds). */
    private final boolean bowlsToo;
    /** Whether the mountains carry big round rocks, as in the Strand. */
    /** How tall the round rocks stand: 0 = there are none, 1 = balls (Starlight), more = upright eggs, also along the ridges (Rainbow Fields). */
    private final double domesTall;
    /** The slabs that reach into a tile and the bowl that does, or null. */
    private record Tile(Slab[] slabs, Bowl bowl) {}

    private static final Tile EMPTY = new Tile(new Slab[0], null);
    private final ConcurrentHashMap<Long, Tile> tiles = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<Long, Bowl> bowls = new ConcurrentHashMap<>();
    private static final Bowl NO_BOWL = new Bowl(0, 0, 0, 0, 0);

    EmberCrags(long seed, Land land, List<Mountain> mountains, List<Ridge> ridges, int maxTop) {
        this(seed, land, mountains, ridges, maxTop, true, 0);
    }

    EmberCrags(long seed, Land land, List<Mountain> mountains, List<Ridge> ridges, int maxTop, boolean bowlsToo, double domesTall) {
        this.seed = seed ^ 0x0C2A6L;
        this.n = new Noise(seed ^ 0x6A09E667F3BCC909L);
        this.land = land;
        this.mountains = List.copyOf(mountains);
        this.ridges = List.copyOf(ridges);
        this.maxTop = maxTop;
        this.bowlsToo = bowlsToo;
        this.domesTall = domesTall;
    }

    private static double range(SplittableRandom r, double a, double b) {
        return a + r.nextDouble() * (b - a);
    }

    private SplittableRandom rng(long salt, long i, long j) {
        return new SplittableRandom(seed * 0x9E3779B97F4A7C15L ^ salt * 0xC2B2AE3D27D4EB4FL ^ i * 0x165667B19E3779F9L ^ j * 0x27D4EB2F165667C5L);
    }

    private static long key(int i, int j) {
        return ((long) i << 32) ^ (j & 0xffffffffL);
    }

    // ------------------------------------------------------------------ how high the rock stands where

    /**
     * How a mountain rises from its foot (0) to its middle (1): a ring of low shelves a quarter of the height, a steep wall,
     * a broad shoulder and the high tops (measured on zoneGorge_Area3's mountain: 190 across, shelves 25 to 45, top 140).
     */
    static double profile(double t) {
        if (t <= 0) return 0;
        if (t < 0.24) return 0.12 + 0.16 * t / 0.24;
        if (t < 0.40) return 0.36 + 0.20 * (t - 0.24) / 0.16;
        if (t < 0.66) return 0.68 + 0.10 * (t - 0.40) / 0.26;
        return 0.92 + 0.08 * (t - 0.66) / 0.34;
    }

    /** Height of the rock over the plateau at (x, z), before it is broken into slabs; 0 where there is none. */
    double rise(double x, double z) {
        double best = 0;
        for (Mountain m : mountains) {
            double d = Math.hypot(x - m.x, z - m.z);
            if (d > m.r * 1.3) continue;
            d *= 1 + 0.24 * n.fbm(x, z, 70, 2);   // the foot bulges and draws back
            best = Math.max(best, m.h * profile(1 - d / m.r));
        }
        for (Ridge g : ridges) {
            double dx = x - g.x, dz = z - g.z, d = Math.abs(Math.hypot(dx, dz) - g.r);
            if (d > g.half * 1.8) continue;
            double a = Math.atan2(dz, dx) - g.from, span = g.to - g.from;
            a -= Math.floor(a / (2 * Math.PI)) * 2 * Math.PI;
            if (a > span) continue;
            double end = Math.min(1, Math.min(a, span - a) * g.r / 22);   // it steps down at both ends
            double side = 1 - d / g.half;
            if (side <= 0) continue;
            best = Math.max(best, g.h * (0.35 + 0.65 * end) * (side > 0.45 ? 1 : 0.55) * (1 + 0.18 * n.fbm(x + 300, z, 34, 1)));
        }
        return best;
    }

    /** Outcrops scattered over the open country: 0 on most of the land, up to about 1 in the middle of a group. */
    double outcrop(double x, double z) {
        return Math.max(0, n.fbm(x - 5120, z + 2310, 120, 2) - 0.34) / 0.3;
    }

    double landRoom(double x, double z) {
        return room(x, z);
    }

    /**
     * Where the ground is levelled toward a building, the coast or the rim of the core, the world takes only part of the
     * zone's height: a rock there came out as a long even ramp. So rocks stand only where the zone's own ground counts
     * (nearly) in full, all the way to their outline.
     */
    private double room(double x, double z) {
        double d = land.room(x, z);
        for (int r = 0; r <= 32 && d >= r; r += 8) for (int k = 0; k < (r == 0 ? 1 : 8); k++)
            if (land.share(x + r * Math.cos(k * Math.PI / 4), z + r * Math.sin(k * Math.PI / 4)) < 0.85) return Math.min(d, r - 3);
        return d;
    }

    // ------------------------------------------------------------------ bowls

    Bowl bowl(int cx, int cz) {
        if (!bowlsToo) return null;
        Bowl b = bowls.computeIfAbsent(key(cx, cz), k -> {
            SplittableRandom r = rng(3, cx, cz);
            if (r.nextDouble() > 0.62) return NO_BOWL;
            double x = (cx + range(r, 0.25, 0.75)) * BOWL_CELL, z = (cz + range(r, 0.25, 0.75)) * BOWL_CELL, rad = range(r, 15, 22);
            if (room(x, z) < rad + 14 || land.toCanyon(x, z, false) < rad + 6 || rise(x, z) > 0) return NO_BOWL;
            return new Bowl(x, z, rad, range(r, 7, 9.5), r.nextDouble() * Math.PI * 2);
        });
        return b == NO_BOWL ? null : b;
    }

    Bowl bowlNear(double x, double z, double margin) {
        int gx = (int) Math.floor(x / BOWL_CELL), gz = (int) Math.floor(z / BOWL_CELL);
        for (int cx = gx - 1; cx <= gx + 1; cx++) for (int cz = gz - 1; cz <= gz + 1; cz++) {
            Bowl b = bowl(cx, cz);
            if (b != null && Math.hypot(x - b.x, z - b.z) < b.r + margin) return b;
        }
        return null;
    }

    /** True where a bowl's pond lies (the ground there is level with the bowl's floor). */
    boolean pond(double x, double z) {
        Bowl b = tile(x, z).bowl;
        return b != null && Math.hypot(x - b.x, z - b.z) + 2.2 * n.fbm(x, z, 11, 1) < b.r * 0.46;
    }

    /** Lowers {@code h} into a bowl: a level floor, a steep side and a ramp up to the plateau at the way out. */
    private double sink(Bowl b, double x, double z, double h) {
        double dx = x - b.x, dz = z - b.z, d = Math.hypot(dx, dz) + 1.6 * n.fbm(x + 70, z, 15, 1);
        double floor = land.plateau(b.x, b.z) - b.depth;
        double off = Math.abs(Math.IEEEremainder(Math.atan2(dz, dx) - b.out, 2 * Math.PI)) * Math.max(d, 4);
        double way = Math.max(0, Math.min(1, (9 - off) / 4));                       // 1 in the middle of the way out
        double run = 3.5 + way * 20;                                                // the side is steep, the way out a slope of 1 in 2.5
        double t = Math.max(0, Math.min(1, (d - b.r) / run));
        return Math.min(h, floor + (h - floor) * t);
    }

    // ------------------------------------------------------------------ stone bridges

    /** A natural bridge over a gorge: its middle, the way it runs (radians) and half the gap it spans. */
    record Bridge(double x, double z, double yaw, double half) {}

    private volatile List<Bridge> bridges;

    /** Up to two bridges at every mountain, on the gorges by its foot; the same for every chunk. */
    List<Bridge> bridges() {
        List<Bridge> b = bridges;
        if (b != null) return b;
        b = new ArrayList<>();
        for (int i = 0; i < mountains.size(); i++) {
            Mountain m = mountains.get(i);
            SplittableRandom r = rng(7, i, 0);
            int found = 0;
            for (int k = 0; k < 260 && found < 2; k++) {
                double a = r.nextDouble() * Math.PI * 2, d = m.r * range(r, 0.55, 1.15), x = m.x + Math.cos(a) * d, z = m.z + Math.sin(a) * d;
                if (room(x, z) < 26) continue;
                // walk to the middle of the gorge: down the slope of the distance to its edge
                for (int s = 0; s < 12; s++) {
                    double gx = land.toCanyon(x + 1, z, false) - land.toCanyon(x - 1, z, false), gz = land.toCanyon(x, z + 1, false) - land.toCanyon(x, z - 1, false), g = Math.hypot(gx, gz);
                    if (g < 1e-6 || g > 20) break;
                    double step = land.toCanyon(x, z, false) > 0 ? 2.5 : 1;
                    x -= gx / g * step;
                    z -= gz / g * step;
                }
                if (land.toCanyon(x, z, true) > -3) continue;
                double yaw = 0, half = 99;
                for (int t = 0; t < 12; t++) {                                       // the narrowest way across
                    double w = t * Math.PI / 12, left = bank(x, z, w), right = bank(x, z, w + Math.PI);
                    if (left + right < 2 * half) {
                        half = (left + right) / 2;
                        yaw = w;
                    }
                }
                if (half < 7 || half > 17) continue;
                double mid = (bank(x, z, yaw) - bank(x, z, yaw + Math.PI)) / 2, bx = x + Math.cos(yaw) * mid, bz = z + Math.sin(yaw) * mid;
                boolean apart = true;
                for (Bridge o : b) apart &= Math.hypot(o.x - bx, o.z - bz) > 60;
                if (!apart) continue;
                b.add(new Bridge(bx, bz, yaw, half));
                found++;
            }
        }
        bridges = b;
        return b;
    }

    /** Blocks from (x, z) in direction {@code a} to the gorge's bank. */
    private double bank(double x, double z, double a) {
        for (int d = 1; d < 40; d++) if (land.toCanyon(x + Math.cos(a) * d, z + Math.sin(a) * d, false) > 0) return d;
        return 99;
    }

    /** True where a bridge's foot stands: no slab there, so that the way over it stays open. */
    private boolean atBridge(double x, double z, double reach) {
        for (Bridge b : bridges()) {
            double dx = x - b.x, dz = z - b.z, along = Math.abs(dx * Math.cos(b.yaw) + dz * Math.sin(b.yaw)), side = Math.abs(dz * Math.cos(b.yaw) - dx * Math.sin(b.yaw));
            if (along < b.half + 14 + reach && side < 4 + reach) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ slabs

    /** The slabs whose centre lies in grid cell (i, j). */
    private void cell(int i, int j, List<Slab> out) {
        SplittableRandom r = rng(1, i, j);
        double x = (i + range(r, 0.1, 0.9)) * SLAB_CELL, z = (j + range(r, 0.1, 0.9)) * SLAB_CELL;
        double up = rise(x, z), wide, squash = range(r, 0.72, 1), turn = r.nextDouble() * Math.PI, jit = range(r, -1, 1);
        int tone = r.nextInt(6);
        if (up > 0) {
            // broad plates on the heights, smaller ones round the foot
            wide = up > 24 ? range(r, 14, 24) : range(r, 9, 16);
            up += jit * Math.min(5, up * 0.22);
        } else {
            double o = outcrop(x, z);
            if (o <= 0 || r.nextDouble() > 0.35 + 0.5 * o) return;
            wide = range(r, 6, 11) + 3 * Math.min(1, o);
            up = 3 + 9 * Math.min(1.2, o) + 2.5 * jit;
            if (bowlNear(x, z, wide + 6) != null) return;
        }
        add(x, z, wide, squash, turn, land.plateau(x, z) + up, tone, up > 14, out);
    }

    private void add(double x, double z, double wide, double squash, double turn, double top, int tone, boolean slot, List<Slab> out) {
        double free = room(x, z);
        if (free < 5) return;
        free = Math.min(free, land.toCanyon(x, z, slot));
        if (free < 5) return;
        double rx = Math.min(wide, free);
        if (atBridge(x, z, rx)) return;
        out.add(new Slab(x, z, rx, rx * squash, Math.cos(turn), Math.sin(turn), Math.min(maxTop, Math.round(top)), tone, 0));
    }

    // ------------------------------------------------------------------ round rocks

    private volatile List<Slab> domes;

    /**
     * The round rocks of the mountains (zoneStrand from above: a big ball on top of every cluster, one or two smaller ones
     * leaning on it, and little ones on the shelves round it); the same for every chunk.
     */
    List<Slab> domes() {
        List<Slab> d = domes;
        if (d != null) return d;
        d = new ArrayList<>();
        for (int i = 0; domesTall > 0 && i < mountains.size(); i++) {
            Mountain m = mountains.get(i);
            SplittableRandom r = rng(9, i, 0);
            double a = r.nextDouble() * Math.PI * 2, big = Math.max(9, Math.min(25, m.r * range(r, 0.26, 0.31))) / Math.sqrt(domesTall), x = m.x + Math.cos(a) * m.r * 0.08, z = m.z + Math.sin(a) * m.r * 0.08;
            dome(x, z, big, m.h * 0.9 + big * 1.1, big * 1.35, r, d);
            double b = r.nextDouble() * Math.PI * 2;
            dome(x + Math.cos(b) * big, z + Math.sin(b) * big, big * 0.7, m.h * 0.9 + big * 0.62, big * 0.95, r, d);
            b += range(r, 1.6, 2.6);
            dome(x + Math.cos(b) * big * 1.1, z + Math.sin(b) * big * 1.1, big * 0.52, m.h * 0.86 + big * 0.42, big * 0.7, r, d);
            for (int k = 0; k < 5; k++) {
                double c = a + (k + range(r, 0, 0.8)) / 5 * Math.PI * 2, q = m.r * range(r, 0.5, 0.86), small = range(r, 5.5, 10), sx = m.x + Math.cos(c) * q, sz = m.z + Math.sin(c) * q;
                dome(sx, sz, small, rise(sx, sz) * 0.9 + small * 0.95, small * 1.25, r, d);
            }
        }
        for (int i = 0; domesTall > 1 && i < ridges.size(); i++) {   // eggs standing in twos and threes along the chains of hills
            Ridge g = ridges.get(i);
            SplittableRandom r = rng(11, i, 0);
            for (double a = g.from + 12 / g.r; a < g.to - 6 / g.r; a += range(r, 24, 38) / g.r) {
                double c = a, off = range(r, -0.3, 0.3) * g.half;
                for (int k = 0, count = 1 + r.nextInt(3); k < count; k++, c += range(r, 7, 10) / g.r, off = -off + range(r, -3, 3)) {
                    double small = range(r, 5.5, 8.5), sx = g.x + Math.cos(c) * (g.r + off), sz = g.z + Math.sin(c) * (g.r + off);
                    dome(sx, sz, small, rise(sx, sz) * 0.9 + small * 0.95, small * 1.25, r, d);
                }
            }
        }
        domes = d;
        return d;
    }

    private void dome(double x, double z, double wide, double up, double down, SplittableRandom r, List<Slab> out) {
        double squash = range(r, 0.84, 1), turn = r.nextDouble() * Math.PI, rx = Math.min(wide, land.room(x, z));
        int tone = r.nextInt(6);
        if (rx < 5) return;
        out.add(new Slab(x, z, rx, rx * squash, Math.cos(turn), Math.sin(turn), Math.min(maxTop, Math.round(land.plateau(x, z) + up + wide * (domesTall - 1))), tone, down + wide * (domesTall - 1)));
    }

    /** The broken rim round a bowl: slabs of different heights with a gap at the way out. */
    private void rim(Bowl b, int cx, int cz, List<Slab> out) {
        SplittableRandom r = rng(5, cx, cz);
        int count = (int) Math.round(b.r * 0.62);
        for (int k = 0; k < count; k++) {
            double a = (k + range(r, 0.2, 0.8)) / count * 2 * Math.PI, wide = range(r, 5, 8.5), up = range(r, 2.5, 9), sq = range(r, 0.75, 1), turn = r.nextDouble() * Math.PI;
            int tone = r.nextInt(6);
            if (Math.abs(Math.IEEEremainder(a - b.out, 2 * Math.PI)) * b.r < 9 + wide) continue;
            double d = b.r + wide * 0.75 + 1.5;
            add(b.x + Math.cos(a) * d, b.z + Math.sin(a) * d, wide, sq, turn, land.plateau(b.x, b.z) + up, tone, false, out);
        }
    }

    private Tile tile(double x, double z) {
        int tx = (int) Math.floor(x / TILE), tz = (int) Math.floor(z / TILE);
        return tiles.computeIfAbsent(key(tx, tz), k -> {
            double x0 = tx * (double) TILE, z0 = tz * (double) TILE;
            List<Slab> all = new ArrayList<>(), in = new ArrayList<>();
            for (int i = (int) Math.floor((x0 - MAX_REACH) / SLAB_CELL); i <= (x0 + TILE + MAX_REACH) / SLAB_CELL; i++)
                for (int j = (int) Math.floor((z0 - MAX_REACH) / SLAB_CELL); j <= (z0 + TILE + MAX_REACH) / SLAB_CELL; j++) cell(i, j, all);
            for (int cx = (int) Math.floor((x0 - 60) / BOWL_CELL); cx <= (x0 + TILE + 60) / BOWL_CELL; cx++)
                for (int cz = (int) Math.floor((z0 - 60) / BOWL_CELL); cz <= (z0 + TILE + 60) / BOWL_CELL; cz++) {
                    Bowl b = bowl(cx, cz);
                    if (b != null) rim(b, cx, cz, all);
                }
            all.addAll(domes());
            Bowl bowl = bowlNear(x0 + TILE / 2.0, z0 + TILE / 2.0, 26 + TILE * 0.71);
            for (Slab s : all) {
                double dx = Math.max(0, Math.max(x0 - s.x, s.x - x0 - TILE)), dz = Math.max(0, Math.max(z0 - s.z, s.z - z0 - TILE));
                if (Math.hypot(dx, dz) < s.reach() + 1) in.add(s);
            }
            return in.isEmpty() && bowl == null ? EMPTY : new Tile(in.toArray(new Slab[0]), bowl);
        });
    }

    /** Thickness of one layer of the slab: 9 to 13 blocks. */
    static int layer(Slab s) {
        return 9 + s.tone % 5;
    }

    /** How far out (x, z) lies on slab {@code s}: 0 in the middle, 1 on its outline; a shape between a circle and a rounded square. */
    private static double out(Slab s, double x, double z) {
        double dx = x - s.x, dz = z - s.z, r = s.reach() + 1;
        if (Math.abs(dx) > r || Math.abs(dz) > r) return 9;
        double u = Math.abs(dx * s.cos + dz * s.sin) / s.rx, v = Math.abs(dz * s.cos - dx * s.sin) / s.rz;
        if (s.dome > 0) return Math.sqrt(u * u + v * v);
        return Math.cbrt(u * u * u + v * v * v);
    }

    /** The outline of layer {@code k} differs from the others': some stand out as ledges, some draw back. */
    private double wander(Slab s, int k, double x, double z) {
        return 0.105 * n.fbm(x + 41 * k + s.tone * 13, z - 29 * k, 11, 2);
    }

    /** Top of slab {@code s} at (x, z), or -infinity off it: of the highest layer that reaches there, rounded over at its edge. */
    private double heightOn(Slab s, double x, double z, double over) {
        double q = out(s, x, z);
        if (q >= 1.1) return Double.NEGATIVE_INFINITY;
        if (s.dome > 0) return domeTop(s, q);
        int thick = layer(s);
        for (int k = 0; s.top - k * thick > over && k < 12; k++) {
            double e = q < 0.72 ? q : q + wander(s, k, x, z);
            if (e >= 1) continue;
            double edge = Math.max(0, e - 0.8) / 0.2;
            return s.top - k * thick - 1.2 * e * e - 2.4 * edge * edge;
        }
        return Double.NEGATIVE_INFINITY;
    }

    /** Top of a round rock at {@code q} (0 its middle, 1 its outline). */
    private double domeTop(Slab s, double q) {
        if (q >= 1) return Double.NEGATIVE_INFINITY;
        return s.top - s.dome * (1 - Math.sqrt(1 - (domesTall > 1 ? Math.pow(q, 2.6) : q * q)));   // the upright ones have fuller shoulders
    }

    /** A ball is worn into bands: every so many blocks one row round its side stands back by a block. The upright rocks are smooth. */
    private boolean inDome(Slab s, double q, int y) {
        int down = (int) s.top - y;
        boolean groove = domesTall <= 1 && q > 0.62 && Math.floorMod(down, 6 + s.tone % 3) == 5;
        return y < domeTop(s, groove ? q + 1.15 / s.rx : q);
    }

    /** One column's slabs, worked out once and kept while the sculptor goes through the column. */
    static class Column {
        private int x = Integer.MIN_VALUE, z;
        private final List<Slab> slabs = new ArrayList<>();
        private final List<Double> outs = new ArrayList<>();
        /** {@link #wander} of every slab's layers here, NaN until asked for. */
        private double[] wanders = new double[16 * LAYERS];
        /** Ground without the slabs, and the highest slab's top here (-infinity for none). */
        double base, top;
    }

    /** Fills {@code c} for (x, z); {@code open} is the ground there without any crag. */
    void column(Column c, int x, int z, Sculpt.Height open) {
        if (c.x == x && c.z == z) return;
        c.x = x;
        c.z = z;
        c.slabs.clear();
        c.outs.clear();
        c.top = Double.NEGATIVE_INFINITY;
        Tile t = tile(x, z);
        if (t.slabs.length == 0) return;
        for (Slab s : t.slabs) {
            double q = out(s, x, z);
            if (q >= 1.1) continue;
            c.slabs.add(s);
            c.outs.add(q);
            c.top = Math.max(c.top, heightOn(s, x, z, -99));
        }
        if (c.slabs.isEmpty()) return;
        int need = c.slabs.size() * LAYERS;
        if (c.wanders.length < need) c.wanders = new double[need * 2];
        java.util.Arrays.fill(c.wanders, 0, need, Double.NaN);
        double h = open.at(x, z);
        c.base = t.bowl == null ? h : sink(t.bowl, x, z, h);
    }

    /** The slab that holds the block (column, y), or null: open ground, or the crease between two rounded layers. */
    Slab rockAt(Column c, int y) {
        for (int i = 0; i < c.slabs.size(); i++) {
            Slab s = c.slabs.get(i);
            if (y >= s.top) continue;
            double q = c.outs.get(i);
            if (s.dome > 0) {
                if (inDome(s, q, y)) return s;
                continue;
            }
            if (q < 0.7) return s;
            int thick = layer(s), k = (int) ((s.top - y - 0.5) / thick);
            double p = 2 * ((s.top - y - 0.5) / thick - k) - 1;                      // -1 at a layer's top, 1 at its foot
            double round = p * p * p * p * (p > 0 ? 3.2 : 2) / s.rx;                 // it draws in more under its belly
            double w = k < LAYERS ? c.wanders[i * LAYERS + k] : Double.NaN;
            if (w != w) {
                w = wander(s, k, c.x, c.z);
                if (k < LAYERS) c.wanders[i * LAYERS + k] = w;
            }
            if (q + w + round < 1) return s;
        }
        return null;
    }

    /**
     * The slab whose rock the block (column, y) is made of, or null where it belongs to the land under the crags. In a crease
     * too shallow to stay open it is the rock next to it.
     */
    Slab rockFor(Column c, int y) {
        if (c.slabs.isEmpty() || y <= c.base - 3 || y >= c.top) return null;
        Slab s = rockAt(c, y);
        for (int k = 1; s == null && k <= 12 && y > c.base; k++) {
            s = rockAt(c, y - k);
            if (s == null) s = rockAt(c, y + k);
        }
        return s;
    }

    /** True where a crease or an overhang leaves the block (column, y) open. */
    boolean open(Column c, int y) {
        return !c.slabs.isEmpty() && y > c.base && y < c.top && rockAt(c, y) == null;
    }

    /** The crags over ground {@code h}: sunk into bowls first, then the slabs on top. */
    double apply(double x, double z, double h) {
        Tile t = tile(x, z);
        if (t == EMPTY) return h;
        if (t.bowl != null) h = sink(t.bowl, x, z, h);
        for (Slab s : t.slabs) {
            if (s.top > h) h = Math.max(h, heightOn(s, x, z, h));
        }
        return h;
    }
}
