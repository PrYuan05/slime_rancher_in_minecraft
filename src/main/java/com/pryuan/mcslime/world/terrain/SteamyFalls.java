package com.pryuan.mcslime.world.terrain;

import static com.pryuan.mcslime.world.terrain.TerrainKits.lerp;
import static com.pryuan.mcslime.world.terrain.TerrainKits.smoothstep;

/**
 * SR2's Steamy Falls ({@code zoneBluffs_Area2/cellSteamyFalls}): the cliff-walled table west of Powderfall's hot springs
 * where the Saber Gordo sits, {@link #RISE} blocks over them. On it a floor of smooth pink rock with blue puddles round
 * the Gordo's ring, a round rock pool, a mushroom-shaped rock with a palm on it, two tall stone pillars on the north edge,
 * boulders along the north-west rim and a round hole; shelves step down to the south, a rock ridge closes the east edge
 * and great snow-capped rocks lean on the cliffs' west and south. Two ways up, neither needs the jetpack: a path climbing along the north cliff ({@link #path}), and SR2's own, a cave in the east cliff whose geyser
 * throws you up through the hole. All heights are the kit's local ones: a surface at h has its top block at h - 1.
 */
final class SteamyFalls {
    /** How far SR2's table stands over the ground at the springs (59 to 24). */
    static final int RISE = 35;
    /** From the table's middle, as in SR2: the Gordo's ring, the hole, the pool (radius), the mushroom rock and the two pillars (height). */
    static final int[] SABER = {-19, -10}, HOLE = {1, 9};
    static final double[] POOL = {8, -11, 7.5}, MUSHROOM = {19, 13, 7};
    static final double[][] PILLARS = {{5, -36, 24}, {19, -33, 21}};
    /** Level and bare this far round the ring. */
    static final double FLAT = 13;
    static final double PATH = 8, CAVE_DROP = 17, HOLE_R = 6;
    /** The path's headings from the table's middle, foot to top: from the north-east corner round to the north-west one. */
    private static final double FOOT = -0.42, HEAD = -2.5;

    final double x, z, top, floor;
    private final Noise n;

    SteamyFalls(double x, double z, double floor, Noise n) {
        this.x = x;
        this.z = z;
        this.floor = floor;
        this.top = floor + RISE;
        this.n = n;
    }

    /** Blocks outside the table's edge (negative on it). */
    double edge(double px, double pz) {
        double dx = px - x, dz = pz - z, r = Math.hypot(dx, dz);
        if (r < 1) return -44;
        double u = Math.abs(dx / r) / 50, v = Math.abs(dz / r) / 44;
        double rim = Math.pow(Math.pow(u, 2.6) + Math.pow(v, 2.6), -1 / 2.6);
        return r - rim * (1 + 0.11 * n.fbm(x + dx / r * 40, z + dz / r * 40, 22, 2)) + 0.9 * n.fbm(px, pz, 6, 1);
    }

    boolean near(double px, double pz) {
        return Math.abs(px - x) < 90 && Math.abs(pz - z) < 84;
    }

    /** 0 at the path's foot, 1 at its head; below 0 and over 1 past them. */
    private double along(double px, double pz) {
        double a = Math.atan2(pz - z, px - x);
        if (a > 1.8) a -= 2 * Math.PI;   // the south-west counts on past the head
        return (FOOT - a) / (FOOT - HEAD);
    }

    /** The path's height at a column on it, or NaN. */
    double path(double px, double pz, double e) {
        double t = along(px, pz);
        if (e < -3 || e > PATH || t < -0.04 || t > 1.07) return Double.NaN;
        return lerp(floor, top, Math.clamp(t, 0, 1));
    }

    /** The table's own top, its shelves and the east ridge. */
    double surface(double px, double pz, double e) {
        double sx = px - x - SABER[0], sz = pz - z - SABER[1], w = 0.42 * sx + 0.9 * sz + 3 * n.fbm(px + 60, pz, 26, 2);
        double h = top - 2 * smoothstep(23, 26, w) - 3 * smoothstep(40, 45, w);
        double flat = smoothstep(FLAT, FLAT + 6, Math.hypot(sx, sz));
        double t = along(px, pz);
        h += flat * 0.5 * n.fbm(px, pz, 14, 1) * smoothstep(-2, -6, e);
        double a = Math.atan2(pz - z, px - x);
        double ridge = smoothstep(0.95, 0.7, Math.abs(a - 0.12)) * smoothstep(-13, -8, e);
        h += ridge * (5 + 2.5 * n.fbm(px, pz, 9, 2));
        if (t > 0.9 && t < 1.1 && e > -6) h = lerp(h, top, smoothstep(-6, -3, e));   // level where the path comes up
        return h;
    }

    /** The ground with the table on it. */
    double over(double px, double pz, double land) {
        if (!near(px, pz)) return land;
        double e = edge(px, pz);
        if (e > 40) return land;
        double h = lerp(surface(px, pz, Math.min(e, 0)), land, smoothstep(-0.8, 2.6 + 0.8 * n.fbm(px + 9, pz, 7, 1), e));
        double t = along(px, pz);
        if ((t < -0.16 || t > 1.16) && e > 0) {   // away from the path: ledges part of the way down the cliffs
            double a = Math.atan2(pz - z, px - x), cx = x + 44 * Math.cos(a), cz = z + 44 * Math.sin(a);
            double low = 3 + 9 * n.fbm(cx + 500, cz, 17, 2), high = 2 + 8 * n.fbm(cx, cz + 500, 13, 2), lift = 3 * n.fbm(cx, cz, 30, 1);
            if (e < low) h = Math.max(h, floor + 0.36 * RISE + lift);
            if (e < high) h = Math.max(h, floor + 0.68 * RISE + lift);
        }
        if (t > -0.12 && t < 1.12 && e > -3) {
            double p = lerp(floor, top, Math.clamp(t, 0, 1)), ends = smoothstep(-0.12, -0.02, t) * (1 - smoothstep(1.05, 1.12, t));
            double skirt = 1 - smoothstep(PATH, PATH + 2 + (p - floor) * 0.28, e + 0.8 * n.fbm(px, pz + 31, 6, 1));
            h = Math.max(h, lerp(land, p, skirt * ends));
        }
        return Math.max(h, land);
    }

    // ---- the cave: in from the east cliff, up to a round chamber with a pool, the geyser on a rock in it, the hole over it

    double chamberFloor() {
        return top - CAVE_DROP;
    }

    /** The geyser's column: towards the Gordo, close under the hole's rim. */
    int[] geyser() {
        return new int[]{(int) Math.floor(x) + HOLE[0] - 3, (int) Math.floor(z) + HOLE[1] - 1};
    }

    /** What the cave makes of a block: AIR, WATER, or null for the rock. */
    Mat hollow(int px, int y, int pz) {
        double dx = px + 0.5 - x - HOLE[0], dz = pz + 0.5 - z - HOLE[1];
        if (dx < -16 || dx > 62 || Math.abs(dz) > 16) return null;
        double r = Math.hypot(dx, dz) + 0.9 * n.fbm(px, pz + y * 0.7, 7, 1), f = chamberFloor();
        if (r < 13) {
            double q = r / 13;
            if (y >= f && y < f + 11.5 * Math.sqrt(1 - q * q)) return Mat.AIR;
            int[] g = geyser();
            boolean rock = Math.abs(px - g[0]) + Math.abs(pz - g[1]) <= 1;   // no wider: who falls back down the hole lands in the water
            if (!rock && r < 8 && y < f && y >= f - 2) return Mat.WATER;
        }
        if (Math.hypot(dx, dz) + 0.7 * n.fbm(px, pz, 5, 1) < HOLE_R && y >= f) return Mat.AIR;
        if (dx > 6) {   // the way in: 9 wide, climbing one in three from the springs' ground
            double t = Math.clamp((dx - 10) / 38, 0, 1), lf = Math.floor(lerp(f, floor, t) + 0.3);
            double side = (dz - 3 * Math.sin(dx * 0.09) + 1.2 * n.fbm(px, y, 8, 1)) / 4.8;
            if (Math.abs(side) < 1 && y >= lf && y < lf + 7.5 * Math.sqrt(1 - side * side)) return Mat.AIR;
        }
        return null;
    }

    /** No tree: the cliffs, the path, the hole, the pools, the pillars, the ring's floor and before the cave. */
    boolean clear(double px, double pz) {
        if (!near(px, pz)) return false;
        double e = edge(px, pz), t = along(px, pz);
        if (e > -5 && e < 6) return true;
        if (e >= 6 && e < 26 && t > -0.2 && t < 1.15) return true;
        double dx = px - x, dz = pz - z;
        if (Math.hypot(dx - HOLE[0], dz - HOLE[1]) < HOLE_R + 5 || Math.hypot(dx - SABER[0], dz - SABER[1]) < FLAT + 4) return true;
        for (double[] p : new double[][]{POOL, MUSHROOM}) if (Math.hypot(dx - p[0], dz - p[1]) < p[2] + 5) return true;
        for (double[] p : PILLARS) if (Math.hypot(dx - p[0], dz - p[1]) < 10) return true;
        return dx > 40 && dx < 72 && Math.abs(dz - HOLE[1]) < 9;
    }

    /** The smooth pink rock: round the ring, the pool and the hole and on the path ({@code ground}: the column's height); ruby grass everywhere else. */
    boolean pink(double px, double pz, double ground) {
        double e = edge(px, pz), dx = px - x, dz = pz - z, w = 7 * n.fbm(px + 300, pz, 16, 2);
        double p = path(px, pz, e);
        if (e > -2 && !Double.isNaN(p) && Math.abs(ground - p) < 1.2) return e < PATH - 1.5 + 0.2 * w;
        if (e > -1.5) return false;
        if (Math.hypot(dx - SABER[0], dz - SABER[1]) < FLAT + 7 + w) return true;
        if (Math.hypot(dx - POOL[0], dz - POOL[1]) < POOL[2] + 6 + w) return true;
        return Math.hypot(dx - HOLE[0], dz - HOLE[1]) < HOLE_R + 5 + 0.6 * w;
    }

    /** A streak of thin snow on the pink floor. */
    boolean snowStreak(double px, double pz) {
        return n.fbm((px + pz) * 0.45, (px - pz) * 1.1 + 900, 7, 2) > 0.2;
    }

    /** The puddles on the pink floor, {x, z, radius} from the middle: flush with it, one deep. */
    static final double[][] PUDDLES = {{-7, -21, 3.2}, {-33, 3, 3.6}, {-21, 8, 2.6}, {-4, 2, 2.3}, {-36, -16, 2.4}};

    /** True for a column whose top block is a puddle. */
    boolean puddle(double px, double pz) {
        for (double[] p : PUDDLES) {
            double dx = px - x - p[0], dz = (pz - z - p[1]) * 1.5;
            if (Math.hypot(dx, dz) + 0.8 * n.fbm(px, pz, 5, 1) < p[2]) return true;
        }
        return false;
    }

    /** The rim's boulders on the west and north, {x, z, radius} from the middle; the gap in them is where the path comes up. */
    static final double[][] BOULDERS = {{-44, -9, 4.5}, {-43, 3, 5}, {-40, 14, 4}, {-25, -30, 3}, {-8, -33, 4}, {-16, -34, 3}, {33, -23, 4}};
    /** Red bushes and palms, from the middle. */
    static final int[][] SHRUBS = {{-38, -5}, {-20, -30}, {-13, -31}, {-1, -27}, {-37, 9}, {26, -20}, {31, 3}};
    static final int[][] PALMS = {{-33, 16}, {-24, 22}, {-37, 23}, {-10, 25}, {31, -9}, {9, 26}, {27, 24}};

    /** The great rocks leaning on the cliffs: heading from the middle, half width, height over the springs' ground. */
    static final double[][] BUTTRESSES = {{3.02, 9, 33}, {2.72, 10, 29}, {2.42, 9, 24}, {2.1, 8, 17}, {1.35, 7, 14}, {1.02, 9, 22}, {0.72, 7, 13}};

    /** The cliff's foot along a heading: {x, z}. */
    double[] foot(double a) {
        double r = 30;
        while (r < 80 && edge(x + r * Math.cos(a), z + r * Math.sin(a)) < 0) r += 0.5;
        return new double[]{x + r * Math.cos(a), z + r * Math.sin(a)};
    }
}
