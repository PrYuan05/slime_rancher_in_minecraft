package com.pryuan.mcslime.world.terrain;

import java.util.Locale;
import java.util.SplittableRandom;

/**
 * Terrain kits: one unbounded, seeded terrain field per Rainbow Island zone, built only from the
 * zone's terrain vocabulary (docs/collab/rainbow_island_worldgen_plan.md section 2 and the walkthrough
 * reference sheets in docs/art_spec_v7/references/worldgen_walkthrough/).
 *
 * <p>Continuity: big landforms (coasts, canyons, glacier walls, the Starlight dividing line) are
 * low-frequency noise of position, and every placed object (domes, slabs, mesas, pillars, trees) comes
 * from a seeded cell grid. Any window of a field therefore matches its neighbours exactly, so the
 * terrain reads as one world instead of separate stamped patches.
 *
 * <p>Pure Java: no Minecraft classes, so kits can be unit tested and later driven per chunk in Phase 2.
 */
public final class TerrainKits {
    /** Local y of the reference level (sea level for water zones). */
    public static final int BASE = 32;
    public static final int HEIGHT = 112;

    public enum Zone {
        RAINBOW_FIELDS, EMBER_VALLEY, STARLIGHT_STRAND, POWDERFALL_BLUFFS, GREY_LABYRINTH;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Zone byId(String id) {
            for (Zone z : values()) if (z.id().equals(id)) return z;
            return null;
        }

        /** Builds the window [x0, x1] x [z0, z1] of this zone's field (field coordinates). */
        public Sculpt generate(long seed, int x0, int z0, int x1, int z1, Sculpt.Feather feather) {
            return switch (this) {
                case RAINBOW_FIELDS -> new RainbowFields(seed).sculpt(x0, z0, x1, z1, feather);
                case EMBER_VALLEY -> new EmberValley(seed).sculpt(x0, z0, x1, z1, feather);
                case STARLIGHT_STRAND -> new StarlightStrand(seed).sculpt(x0, z0, x1, z1, feather);
                case POWDERFALL_BLUFFS -> new PowderfallBluffs(seed).sculpt(x0, z0, x1, z1, feather);
                case GREY_LABYRINTH -> new GreyLabyrinth(seed).sculpt(x0, z0, x1, z1, feather);
            };
        }

        /** Window of radius {@code r} around the field origin, no feathering. */
        public Sculpt generate(long seed, int r) {
            return generate(seed, -r, -r, r, r, null);
        }

        /**
         * A point near the field origin where this zone shows its signature landform (a coast, a canyon,
         * the dividing line, a glacier wall), for previews and screenshots.
         */
        public int[] focus(long seed) {
            Field f = switch (this) {
                case RAINBOW_FIELDS -> new RainbowFields(seed);
                case EMBER_VALLEY -> new EmberValley(seed);
                case STARLIGHT_STRAND -> new StarlightStrand(seed);
                case POWDERFALL_BLUFFS -> new PowderfallBluffs(seed);
                case GREY_LABYRINTH -> new GreyLabyrinth(seed);
            };
            for (int ring = 0; ring <= 900; ring += 8) {
                for (int i = 0; i < Math.max(1, ring / 4); i++) {
                    double a = i * Math.PI * 2 / Math.max(1, ring / 4);
                    int x = (int) Math.round(Math.cos(a) * ring), z = (int) Math.round(Math.sin(a) * ring);
                    if (f.isFocus(x, z)) return new int[]{x, z};
                }
            }
            return new int[]{0, 0};
        }
    }

    private TerrainKits() {}

    // ================================================================== shared machinery

    /** One zone's field. */
    abstract static class Field {
        final long seed;
        final Noise n, n2;

        Field(long seed) {
            this.seed = seed;
            this.n = new Noise(seed);
            this.n2 = new Noise(seed + 1);
        }

        abstract Sculpt sculpt(int x0, int z0, int x1, int z1, Sculpt.Feather feather);

        boolean isFocus(int x, int z) {
            return x == 0 && z == 0;
        }

        double hash(long salt, int x, int z) {
            return Noise.hash01(seed ^ salt, x, 0, z);
        }
    }

    @FunctionalInterface
    interface CellFn {
        /** {@code ox, oz}: the cell's corner; {@code size}: the cell size. */
        void at(SplittableRandom r, double ox, double oz, int size);
    }

    /** Runs {@code fn} once for every cell of a grid that can reach the window (plus {@code margin}). */
    static void forCells(Sculpt s, int size, int margin, long salt, CellFn fn) {
        int cx0 = Math.floorDiv(s.x0 - margin, size), cx1 = Math.floorDiv(s.x1 + margin, size);
        int cz0 = Math.floorDiv(s.z0 - margin, size), cz1 = Math.floorDiv(s.z1 + margin, size);
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                long h = s.seed * 0x9E3779B97F4A7C15L ^ salt * 0xC2B2AE3D27D4EB4FL ^ cx * 0x165667B19E3779F9L ^ cz * 0x27D4EB2F165667C5L;
                fn.at(new SplittableRandom(h), (double) cx * size, (double) cz * size, size);
            }
        }
    }

    @FunctionalInterface
    interface TreeFn {
        void draw(Sculpt s, SplittableRandom r, int x, int y, int z);
    }

    /**
     * One tree candidate per cell at a jittered point, kept when the surface there is {@code ground}
     * and dry. Candidates just outside the window still draw the part of their crown that reaches in.
     */
    static void trees(Sculpt s, int size, long salt, double chance, Mat ground, TreeFn fn) {
        forCells(s, size, 8, salt, (r, ox, oz, sz) -> {
            if (r.nextDouble() > chance) return;
            int x = (int) Math.floor(ox + 1 + r.nextDouble() * (sz - 2));
            int z = (int) Math.floor(oz + 1 + r.nextDouble() * (sz - 2));
            if (s.weight(x, z) < 0.95) return;
            Sculpt.Surface su = s.surface(x, z);
            if (su.y() < 0 || su.mat() != ground || su.wet()) return;
            fn.draw(s, r, x, su.y() + 1, z);
        });
    }

    /** Grass tufts and flowers on exposed {@code ground}, chosen by position hash (continuous). */
    static void plants(Sculpt s, Field f, long salt, Mat ground, double grass, Mat grassMat, double flowers, Mat... flowerMats) {
        for (int x = s.x0; x <= s.x1; x++) {
            for (int z = s.z0; z <= s.z1; z++) {
                int y = s.top(x, z);
                if (y < 0 || s.get(x, y, z) != ground || s.get(x, y + 1, z) != Mat.AIR) continue;
                double roll = f.hash(salt, x, z);
                if (roll < flowers && flowerMats.length > 0) {
                    s.set(x, y + 1, z, flowerMats[(int) (f.hash(salt + 1, x, z) * flowerMats.length)]);
                } else if (roll < flowers + grass) {
                    s.set(x, y + 1, z, grassMat);
                }
            }
        }
    }

    static double smoothstep(double a, double b, double x) {
        double t = Math.max(0, Math.min(1, (x - a) / (b - a)));
        return t * t * (3 - 2 * t);
    }

    static double lerp(double a, double b, double t) {
        return a + (b - a) * t;
    }

    /** Cake-layer terraces: flat treads of height {@code step} joined by short steep risers. */
    static double terrace(double h, double step, double riser) {
        double base = Math.floor(h / step) * step;
        double f = (h - base) / step;
        return base + smoothstep(1 - riser, 1, f) * step;
    }

    static double range(SplittableRandom r, double a, double b) {
        return a + r.nextDouble() * (b - a);
    }

    /** Horizontal-ish rock strata, warped a little so bands are not ruler-straight. */
    static Mat band(Noise n, Sculpt.Cell c, double bandHeight, Mat... mats) {
        double w = c.y + 1.6 * n.noise(c.x / 23.0, c.y / 17.0, c.z / 23.0);
        return mats[Math.floorMod((int) Math.floor(w / bandHeight), mats.length)];
    }

    /** Upward component of the surface normal of {@code s} at a voxel (1 = flat top, 0 = wall). */
    static double normalY(Shape s, Sculpt.Cell c) {
        double x = c.x, y = c.y + 0.5, z = c.z;
        double gx = s.dist(x + 1, y, z) - s.dist(x - 1, y, z);
        double gy = s.dist(x, y + 1, z) - s.dist(x, y - 1, z);
        double gz = s.dist(x, y, z + 1) - s.dist(x, y, z - 1);
        double len = Math.sqrt(gx * gx + gy * gy + gz * gz);
        return len < 1e-9 ? 0 : gy / len;
    }

    /** Painter that gives a shape a cap where its surface faces up, and rock elsewhere. */
    static Sculpt.Painter capped(Shape s, Sculpt.Painter top, Mat under, double minNy, Sculpt.Painter rock) {
        return c -> {
            if (c.depth <= 1 && normalY(s, c) > minNy) return c.depth == 0 ? top.paint(c) : under;
            return rock.paint(c);
        };
    }

    /** A straight thin trunk of {@code h} log blocks starting at (x, y, z). */
    static void trunk(Sculpt s, int x, int y, int z, int h, Mat log) {
        for (int k = 0; k < h; k++) s.set(x, y + k, z, log);
    }

    /** A thin, gently curved trunk from (x, y, z) up {@code h} blocks; returns the tip. */
    static double[] curvedTrunk(Sculpt s, SplittableRandom r, double x, double y, double z, double h,
                                double lean, double radius, Mat log) {
        double a = r.nextDouble() * Math.PI * 2;
        double mx = x + Math.cos(a) * lean * 0.4, mz = z + Math.sin(a) * lean * 0.4;
        double tx = x + Math.cos(a) * lean, tz = z + Math.sin(a) * lean;
        s.stamp(Shape.capsule(x, y, z, mx, y + h * 0.55, mz, radius, radius), log, true);
        s.stamp(Shape.capsule(mx, y + h * 0.55, mz, tx, y + h, tz, radius, radius * 0.9), log, true);
        return new double[]{tx, y + h, tz};
    }

    // ================================================================== Rainbow Fields

    /**
     * Rolling meadows on a winding coastline that steps down to the sea in cake-layer terraces, soft
     * dome mountains inland, lens-shaped rock slabs, natural arches standing in the shallows. Pale
     * lavender-blue rock with white bands, thin grass lips, cuberry and pogofruit trees.
     */
    static final class RainbowFields extends Field {
        final int sea = BASE;

        RainbowFields(long seed) {
            super(seed);
        }

        double land(double x, double z) {
            return smoothstep(-0.30, -0.04, n.fbm(x + 517, z - 311, 320, 2) + 0.35 * n2.fbm(x, z, 90, 2));
        }

        double meadow(double x, double z) {
            return sea + 6 + 3.5 * n.fbm(x, z, 70, 2) + 1.2 * n.fbm(x, z, 22, 1);
        }

        double ground(double x, double z) {
            double l = land(x, z);
            double h = lerp(sea - 6, meadow(x, z), l);
            double tw = smoothstep(0.1, 0.6, 4 * l * (1 - l));
            return lerp(h, terrace(h, 6, 0.3), tw);
        }

        @Override
        boolean isFocus(int x, int z) {
            double l = land(x, z);
            return l > 0.45 && l < 0.55;
        }

        Mat rock(Sculpt.Cell c) {
            return c.y < sea - 6 ? Mat.RF_ROCK_DEEP
                    : band(n, c, 5, Mat.RF_ROCK, Mat.RF_ROCK, Mat.RF_ROCK_BAND, Mat.RF_ROCK, Mat.RF_ROCK_DEEP);
        }

        @Override
        Sculpt sculpt(int x0, int z0, int x1, int z1, Sculpt.Feather feather) {
            Sculpt s = new Sculpt(x0, z0, x1, z1, HEIGHT, sea, seed).feather(feather);
            s.ground(this::ground, c -> {
                boolean shore = c.y <= sea + 1;
                if (c.depth == 0) return shore ? Mat.SAND : (c.slope > 1.6 ? rock(c) : Mat.GRASS);
                if (c.depth == 1) return shore ? Mat.SAND : Mat.DIRT;
                return rock(c);
            });
            Sculpt.Painter grass = c -> Mat.GRASS;

            // dome mountains inland
            forCells(s, 84, 60, 11, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.75) return;
                double x = ox + range(r, 10, sz - 10), z = oz + range(r, 10, sz - 10);
                if (land(x, z) < 0.9) return;
                double rx = range(r, 14, 22), ry = rx * range(r, 1.5, 2.0);
                Shape dome = Shape.wobble(Shape.superquadric(x, ground(x, z) - ry * 0.25, z, rx, ry, rx * range(r, 0.8, 1.1),
                        2.0, range(r, 2.2, 2.8), r.nextDouble() * Math.PI, 0), n2, 14, 1.6);
                s.add(dome, capped(dome, grass, Mat.DIRT, 0.82, this::rock), 4);
            });
            // lens-shaped slabs, sometimes stacked
            forCells(s, 30, 20, 12, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.55) return;
                double x = ox + r.nextDouble() * sz, z = oz + r.nextDouble() * sz;
                if (land(x, z) < 0.8) return;
                double rx = range(r, 7, 13), rz = range(r, 5, 9), ry = range(r, 2.2, 3.4), yaw = r.nextDouble() * Math.PI;
                double y = ground(x, z) + range(r, 1.5, 6);
                Shape slab = Shape.superquadric(x, y, z, rx, ry, rz, 2.5, 5, yaw, range(r, -0.08, 0.08));
                s.add(slab, capped(slab, grass, Mat.DIRT, 0.55, this::rock), 1.5);
                if (r.nextDouble() < 0.45) {
                    Shape upper = Shape.superquadric(x + range(r, -3, 3), y + ry * 1.7, z + range(r, -3, 3),
                            rx * 0.65, ry * 0.9, rz * 0.65, 2.5, 5, yaw + range(r, -0.6, 0.6), 0);
                    s.add(upper, capped(upper, grass, Mat.DIRT, 0.55, this::rock), 1.0);
                }
            });
            // smooth boulders
            forCells(s, 22, 8, 13, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.5) return;
                double x = ox + r.nextDouble() * sz, z = oz + r.nextDouble() * sz;
                if (land(x, z) < 0.6) return;
                double rad = range(r, 2, 4.5);
                Shape b = Shape.wobble(Shape.ellipsoid(x, ground(x, z) + rad * 0.3, z, rad, rad * 0.8, rad * 1.1), n2, 6, 0.6);
                s.add(b, capped(b, grass, Mat.DIRT, 0.9, this::rock), 0.8);
            });
            // natural arches standing in the shallows, spanning along the coast
            forCells(s, 110, 20, 14, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.7) return;
                for (int k = 0; k < 16; k++) {
                    double x = ox + r.nextDouble() * sz, z = oz + r.nextDouble() * sz;
                    double l = land(x, z);
                    if (l < 0.2 || l > 0.4) continue;
                    double gx = land(x + 2, z) - land(x - 2, z), gz = land(x, z + 2) - land(x, z - 2);
                    double yaw = Math.atan2(gx, -gz);   // ring plane follows the coastline
                    Shape arch = Shape.wobble(Shape.arch(x, sea - 1, z, range(r, 9, 12), range(r, 2.6, 3.2), yaw, -6), n2, 9, 0.8);
                    s.add(arch, capped(arch, grass, Mat.DIRT, 0.75, this::rock), 1.5);
                    return;
                }
            });

            s.build();

            // cuberry (teardrop crown) and pogofruit (round crown) trees
            trees(s, 12, 21, 0.55, Mat.GRASS, (sc, r, x, y, z) -> {
                if (r.nextDouble() < 0.6) {
                    int th = 3 + r.nextInt(3);
                    trunk(sc, x, y, z, th, Mat.CUBERRY_LOG);
                    double ry = range(r, 4.5, 6.5);
                    sc.stamp(Shape.superquadric(x, y + th + ry * 0.6, z, range(r, 2.3, 3.0), ry, range(r, 2.3, 3.0), 2, 1.7, 0, 0),
                            Mat.CUBERRY_LEAVES, false);
                } else {
                    int th = 3 + r.nextInt(2);
                    trunk(sc, x, y, z, th, Mat.POGO_LOG);
                    double rad = range(r, 2.6, 3.4);
                    sc.stamp(Shape.wobble(Shape.sphere(x, y + th + rad * 0.6, z, rad), n2, 4, 0.4), Mat.POGO_LEAVES, false);
                }
            });
            plants(s, this, 22, Mat.GRASS, 0.32, Mat.SHORT_GRASS, 0.05, Mat.CORNFLOWER, Mat.ALLIUM, Mat.OXEYE_DAISY);
            return s;
        }
    }

    // ================================================================== Ember Valley

    /**
     * Mesa plateaus cut by a network of meandering canyons with lava rivers, cave chambers breaking out
     * of the canyon walls with lava pools, plains of dark plates split by glowing lava cracks, and
     * stacks of rounded purple boulders. Amber grass, sandstone and terracotta strata, ember cypresses
     * and prickle pear trees.
     */
    static final class EmberValley extends Field {
        final int base = BASE;

        EmberValley(long seed) {
            super(seed);
        }

        double ridge(double x, double z) {
            return Math.abs(n.fbm(x, z, 150, 2));
        }

        double wallT(double x, double z) {
            return smoothstep(0.035, 0.13, ridge(x, z));
        }

        double plateau(double x, double z) {
            return base + 12 + 3 * n.fbm(x + 101, z, 80, 2);
        }

        double plain(double x, double z) {
            return smoothstep(0.15, 0.25, n2.fbm(x - 707, z + 211, 170, 1)) * smoothstep(0.9, 1.0, wallT(x, z));
        }

        double ground(double x, double z) {
            double t = wallT(x, z);
            double floor = base - 2 + n.fbm(x, z, 20, 1);
            double h = lerp(floor, plateau(x, z), t);
            double tw = smoothstep(0, 0.1, t) * (1 - smoothstep(0.9, 1, t));
            h = lerp(h, terrace(h, 5, 0.3), tw);
            return lerp(h, plateau(x, z) - 1.5 + 0.6 * n2.fbm(x, z, 12, 1), plain(x, z));
        }

        @Override
        boolean isFocus(int x, int z) {
            return ridge(x, z) < 0.012 && plain(x + 40, z + 40) + plain(x - 40, z - 40) > 0.5;
        }

        Mat strata(Sculpt.Cell c) {
            return band(n, c, 3.5, Mat.EV_ORANGE, Mat.SMOOTH_SANDSTONE, Mat.EV_TERRACOTTA,
                    Mat.EV_ORANGE, Mat.EV_RED, Mat.EV_YELLOW, Mat.SMOOTH_SANDSTONE);
        }

        @Override
        Sculpt sculpt(int x0, int z0, int x1, int z1, Sculpt.Feather feather) {
            Sculpt s = new Sculpt(x0, z0, x1, z1, HEIGHT, -1, seed).feather(feather);
            s.ground(this::ground, c -> {
                if (plain(c.x, c.z) > 0.5 && c.depth <= 1) {
                    if (Noise.voronoiEdge(seed, c.x, c.z, 7) < 0.85) return Mat.MAGMA;
                    return c.depth == 0 ? (c.hash() < 0.3 ? Mat.BLACKSTONE : Mat.POLISHED_BLACKSTONE) : Mat.BLACKSTONE;
                }
                if (c.depth == 0) return c.slope > 1.4 ? strata(c) : Mat.EMBER_GRASS;
                if (c.depth <= 2) return Mat.COARSE_DIRT;
                return strata(c);
            });
            // lava rivers along canyon floors, caverns with lava pools inside the plateaus
            s.volume((x, y, z, g) -> {
                if (ridge(x, z) < 0.022 && y >= Math.floor(g) - 2) return Mat.LAVA;
                if (wallT(x, z) > 0.55 && y >= base + 1 && y <= base + 9 && y < g - 3) {
                    double c = n.noise(x / 22.0, y / 9.0, z / 22.0) + 0.3 * n2.noise(x / 9.0, y / 6.0, z / 9.0);
                    if (c > 0.42) return y <= base + 1 ? Mat.LAVA : Mat.AIR;
                }
                return null;
            });
            // rounded purple boulder stacks on the plateaus
            Sculpt.Painter boulder = c -> c.hash() < 0.12 ? Mat.EV_BOULDER_DARK : Mat.EV_BOULDER;
            forCells(s, 56, 20, 31, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.6) return;
                double x = ox + r.nextDouble() * sz, z = oz + r.nextDouble() * sz;
                if (wallT(x, z) < 0.97 || plain(x, z) > 0.3) return;
                double rad = range(r, 5, 7), y = ground(x, z) + rad * 0.3;
                int count = 2 + r.nextInt(3);
                for (int k = 0; k < count; k++) {
                    s.add(Shape.wobble(Shape.ellipsoid(x, y, z, rad, rad * 0.85, rad * range(r, 0.85, 1.1)), n2, 7, 0.7), boulder, 0.6);
                    y += rad * 1.35;
                    rad *= range(r, 0.6, 0.78);
                    x += range(r, -1.5, 1.5);
                    z += range(r, -1.5, 1.5);
                }
            });

            s.build();

            trees(s, 9, 41, 0.4, Mat.EMBER_GRASS, (sc, r, x, y, z) -> {
                trunk(sc, x, y, z, 2, Mat.ACACIA_LOG);
                double ry = range(r, 5.5, 8);
                sc.stamp(Shape.superquadric(x, y + 2 + ry * 0.85, z, 1.9, ry, 1.9, 2, 1.6, 0, 0), Mat.EMBER_CYPRESS_LEAVES, false);
            });
            trees(s, 17, 42, 0.5, Mat.EMBER_GRASS, (sc, r, x, y, z) -> {
                int th = 3 + r.nextInt(2);
                trunk(sc, x, y, z, th, Mat.PRICKLE_LOG);
                double rad = range(r, 2.3, 3.0);
                sc.stamp(Shape.superquadric(x, y + th + rad * 0.5, z, rad * 1.2, rad * 0.8, rad * 1.2, 2, 2, 0, 0), Mat.PRICKLE_LEAVES, false);
            });
            for (int x = s.x0; x <= s.x1; x++) {
                for (int z = s.z0; z <= s.z1; z++) {
                    int y = s.top(x, z);
                    if (y < 0 || s.get(x, y + 1, z) != Mat.AIR) continue;
                    Mat t = s.get(x, y, z);
                    double roll = hash(43, x, z);
                    if (t == Mat.EMBER_GRASS) {
                        if (roll < 0.012) s.set(x, y + 1, z, Mat.RED_SHRUB);
                        else if (roll < 0.035) s.set(x, y + 1, z, Mat.DEAD_BUSH);
                        else if (roll < 0.26) s.set(x, y + 1, z, Mat.DRY_GRASS);
                    } else if ((t == Mat.BLACKSTONE || t == Mat.POLISHED_BLACKSTONE) && roll < 0.25) {
                        s.set(x, y + 1, z, Mat.ASH_LAYER);
                    }
                }
            }
            return s;
        }
    }

    // ================================================================== Starlight Strand

    /**
     * Low marsh full of shallow pools, cut by tall flat-topped cliff islands in cake tiers, split by a
     * winding line into a coral-pink Sunset half and a lavender-blue Sunrise half: grass, shores, cliff
     * strata, tree crowns and flowers all change colour across it. Midday Trees stand on the line;
     * puffball and mint mango trees, lily pads and shores fill the rest.
     */
    static final class StarlightStrand extends Field {
        final int sea = BASE;
        final double nx, nz;

        StarlightStrand(long seed) {
            super(seed);
            double phi = new SplittableRandom(seed).nextDouble() * Math.PI * 2;
            nx = Math.cos(phi);
            nz = Math.sin(phi);
        }

        /** Positive on the pink (Sunset) side, negative on the blue (Sunrise) side. */
        double side(double x, double z) {
            return x * nx + z * nz + 18 * n2.fbm(x, z, 70, 2);
        }

        boolean pink(double x, double z) {
            return side(x, z) >= 0;
        }

        double ground(double x, double z) {
            return sea + 1.4 + 1.8 * n.fbm(x, z, 24, 2) + 1.4 * n.fbm(x, z, 70, 1);
        }

        @Override
        boolean isFocus(int x, int z) {
            return Math.abs(side(x, z)) < 2;
        }

        Mat rock(Sculpt.Cell c) {
            return pink(c.x, c.z)
                    ? band(n, c, 3, Mat.SS_PINK_ROCK, Mat.SS_PINK_ROCK, Mat.SS_WHITE_ROCK, Mat.SS_MAGENTA_ROCK)
                    : band(n, c, 3, Mat.SS_BLUE_ROCK, Mat.SS_CYAN_ROCK, Mat.SS_WHITE_ROCK, Mat.SS_BLUE_ROCK);
        }

        Mat grass(Sculpt.Cell c) {
            return pink(c.x, c.z) ? Mat.SS_PINK_GRASS : Mat.SS_BLUE_GRASS;
        }

        Mat leaves(double x, double z) {
            return pink(x, z) ? Mat.SS_PINK_LEAVES : Mat.SS_BLUE_LEAVES;
        }

        @Override
        Sculpt sculpt(int x0, int z0, int x1, int z1, Sculpt.Feather feather) {
            Sculpt s = new Sculpt(x0, z0, x1, z1, HEIGHT, sea, seed).feather(feather);
            s.ground(this::ground, c -> {
                boolean p = pink(c.x, c.z);
                boolean shore = c.y <= sea;   // only the waterline, so the marsh shows its pink / blue grass
                Mat shoreMat = p ? Mat.RED_SAND : Mat.CLAY;
                if (c.depth == 0) return shore ? shoreMat : grass(c);
                if (c.depth <= 2) return shore ? shoreMat : Mat.DIRT;
                return rock(c);
            });

            // flat-topped cliff islands in cake tiers
            forCells(s, 60, 24, 51, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.7) return;
                double x = ox + range(r, 12, sz - 12), z = oz + range(r, 12, sz - 12);
                double rx = range(r, 9, 14), rz = rx * range(r, 0.7, 1.0), ry = range(r, 12, 18), yaw = r.nextDouble() * Math.PI;
                double cy = sea + ry * 0.9 - 6;
                Shape lower = Shape.wobble(Shape.superquadric(x, cy, z, rx, ry, rz, 2.3, 9, yaw, 0), n2, 12, 1.5);
                s.add(lower, capped(lower, this::grass, Mat.DIRT, 0.6, this::rock), 2);
                if (r.nextDouble() < 0.7) {
                    double ry2 = ry * range(r, 0.45, 0.6);
                    Shape upper = Shape.wobble(Shape.superquadric(x + range(r, -2, 2), cy + ry + ry2 * 0.8 - 2, z + range(r, -2, 2),
                            rx * 0.6, ry2, rz * 0.6, 2.3, 9, yaw + range(r, -0.5, 0.5), 0), n2, 10, 1.2);
                    s.add(upper, capped(upper, this::grass, Mat.DIRT, 0.6, this::rock), 1);
                }
            });

            s.build();

            // Midday Trees: one every 260 blocks along the dividing line
            double tx = -nz, tz = nx;
            double along0 = s.x0 * tx + s.z0 * tz, along1 = s.x1 * tx + s.z1 * tz;
            double lo = Math.min(along0, along1) - 200, hi = Math.max(along0, along1) + 200;
            for (long k = (long) Math.floor(lo / 260); k * 260 <= hi; k++) {
                double px = tx * k * 260, pz = tz * k * 260;
                double a = -60, b = 60;   // walk across the line to where side() changes sign
                for (int i = 0; i < 30; i++) {
                    double m = (a + b) / 2;
                    if (side(px + nx * m, pz + nz * m) >= 0) b = m; else a = m;
                }
                int mx = (int) Math.round(px + nx * a), mz = (int) Math.round(pz + nz * a);
                if (mx < s.x0 - 45 || mx > s.x1 + 45 || mz < s.z0 - 45 || mz > s.z1 + 45) continue;
                if (s.weight(mx, mz) < 0.95) continue;
                Sculpt.Surface su = s.surface(mx, mz);
                middayTree(s, new SplittableRandom(seed ^ k * 31), mx, Math.max(su.y(), sea) + 1, mz);
            }
            // puffball trees and mint mango trees
            puffballs(s, Mat.SS_PINK_GRASS);
            puffballs(s, Mat.SS_BLUE_GRASS);
            for (Mat g : new Mat[]{Mat.SS_PINK_GRASS, Mat.SS_BLUE_GRASS}) {
                trees(s, 19, 54, 0.45, g, (sc, r, x, y, z) -> {
                    int th = 3 + r.nextInt(3);
                    trunk(sc, x, y, z, th, Mat.MANGO_LOG);
                    sc.stamp(Shape.superquadric(x, y + th + 1.2, z, range(r, 2.8, 3.5), range(r, 2.0, 2.6), range(r, 2.8, 3.5), 2, 2.2, 0, 0),
                            Mat.MANGO_LEAVES, false);
                });
            }

            // lily pads, flowers and grass
            for (int x = s.x0; x <= s.x1; x++) {
                for (int z = s.z0; z <= s.z1; z++) {
                    if (s.get(x, sea, z) == Mat.WATER && s.get(x, sea + 1, z) == Mat.AIR && hash(55, x, z) < 0.07) {
                        s.set(x, sea + 1, z, Mat.LILY_PAD);
                    }
                }
            }
            plants(s, this, 56, Mat.SS_PINK_GRASS, 0.15, Mat.SHORT_GRASS, 0.07, Mat.PINK_TULIP, Mat.ALLIUM);
            plants(s, this, 57, Mat.SS_BLUE_GRASS, 0.15, Mat.SHORT_GRASS, 0.07, Mat.BLUE_ORCHID, Mat.CORNFLOWER);
            return s;
        }

        private void puffballs(Sculpt s, Mat ground) {
            trees(s, 13, ground == Mat.SS_PINK_GRASS ? 58 : 59, 0.5, ground, (sc, r, x, y, z) -> {
                double[] tip = curvedTrunk(sc, r, x, y, z, range(r, 6, 9), range(r, 1, 3), 0.75, Mat.CHERRY_LOG);
                double rad = range(r, 2.6, 3.6);
                sc.stamp(Shape.wobble(Shape.sphere(tip[0], tip[1] + rad * 0.7, tip[2], rad), n2, 4, 0.5), leaves(tip[0], tip[2]), false);
            });
        }

        /** Curved trunk with antler-like branches ending in flat fan crowns, each coloured by its side of the line. */
        private void middayTree(Sculpt s, SplittableRandom r, double x, double y, double z) {
            double h = range(r, 24, 30);
            double la = r.nextDouble() * Math.PI * 2, lean = range(r, 4, 8);
            double[][] pts = new double[7][];
            for (int i = 0; i < pts.length; i++) {
                double t = i / (double) (pts.length - 1);
                double l = lean * t * t;
                pts[i] = new double[]{x + Math.cos(la) * l, y + h * t, z + Math.sin(la) * l};
            }
            for (int i = 0; i < pts.length - 1; i++) {
                double ra = lerp(3.4, 1.8, i / 6.0), rb = lerp(3.4, 1.8, (i + 1) / 6.0);
                s.stamp(Shape.capsule(pts[i][0], pts[i][1], pts[i][2], pts[i + 1][0], pts[i + 1][1], pts[i + 1][2], ra, rb), Mat.CHERRY_WOOD, true);
            }
            for (int i = 0; i < 4; i++) {
                double a = i * Math.PI / 2 + range(r, -0.4, 0.4);
                s.stamp(Shape.capsule(x, y + 2, z, x + Math.cos(a) * 6, y - 1, z + Math.sin(a) * 6, 1.8, 0.8), Mat.CHERRY_WOOD, true);
            }
            int branches = 6;
            for (int i = 0; i < branches; i++) {
                double[] from = pts[4 + r.nextInt(3)];
                double a = i * Math.PI * 2 / branches + range(r, -0.3, 0.3);
                double out = range(r, 7, 11), up = range(r, 4, 8);
                double mx = from[0] + Math.cos(a) * out * 0.5, my = from[1] + up * 0.7, mz = from[2] + Math.sin(a) * out * 0.5;
                double ex = from[0] + Math.cos(a) * out, ey = from[1] + up, ez = from[2] + Math.sin(a) * out;
                s.stamp(Shape.capsule(from[0], from[1], from[2], mx, my, mz, 1.3, 0.9), Mat.CHERRY_WOOD, true);
                s.stamp(Shape.capsule(mx, my, mz, ex, ey, ez, 0.9, 0.6), Mat.CHERRY_WOOD, true);
                s.stamp(Shape.superquadric(ex, ey + 1.2, ez, range(r, 6, 8), 2.2, range(r, 5, 7), 2.2, 3,
                        r.nextDouble() * Math.PI, 0), leaves(ex, ez), false);
            }
        }
    }

    // ================================================================== Powderfall Bluffs

    /**
     * Rolling snowfields between tall glacier plateaus whose cliff faces open into ice caves, scattered
     * with big rounded ice cubes, red-crowned trees and red pines. Glowing lights hang in cave ceilings.
     */
    static final class PowderfallBluffs extends Field {
        final int base = BASE;

        PowderfallBluffs(long seed) {
            super(seed);
        }

        double wallT(double x, double z) {
            return smoothstep(0.10, 0.22, n.fbm(x + 311, z + 907, 190, 2) + 0.05 * n2.fbm(x, z, 30, 1));
        }

        double snow(double x, double z) {
            return base + 4 + 2.5 * n.fbm(x, z, 55, 2) + 0.8 * n.fbm(x, z, 15, 1);
        }

        double ground(double x, double z) {
            return lerp(snow(x, z), base + 30 + 5 * n.fbm(x - 77, z, 30, 2), wallT(x, z));
        }

        @Override
        boolean isFocus(int x, int z) {
            double t = wallT(x, z);
            return t > 0.45 && t < 0.55;
        }

        @Override
        Sculpt sculpt(int x0, int z0, int x1, int z1, Sculpt.Feather feather) {
            Sculpt s = new Sculpt(x0, z0, x1, z1, HEIGHT, -1, seed).feather(feather);
            s.ground(this::ground, c -> {
                boolean wall = c.y > snow(c.x, c.z) + 5;
                if (c.depth == 0) return Mat.SNOW_BLOCK;
                if (wall) return c.depth == 1 ? Mat.SNOW_BLOCK : band(n, c, 4, Mat.PACKED_ICE, Mat.BLUE_ICE, Mat.PACKED_ICE, Mat.GLACIER_STONE);
                if (c.depth <= 2) return c.depth == 1 ? Mat.SNOW_BLOCK : Mat.PACKED_ICE;
                return c.hash() < 0.15 ? Mat.GLACIER_STONE : Mat.FROZEN_STONE;
            });
            // ice caves inside the glacier plateaus; they break out where the cliff face cuts through them
            s.volume((x, y, z, g) -> {
                if (wallT(x, z) < 0.45) return null;
                double sl = snow(x, z);
                if (y < Math.floor(sl) + 1 || y > sl + 12 || y >= g - 2) return null;
                double c = n.noise(x / 20.0, y / 8.0, z / 20.0) + 0.3 * n2.noise(x / 8.0, y / 5.0, z / 8.0);
                return c > 0.30 ? Mat.AIR : null;
            });
            // big rounded ice cubes
            forCells(s, 34, 12, 61, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.6) return;
                double x = ox + r.nextDouble() * sz, z = oz + r.nextDouble() * sz;
                if (wallT(x, z) > 0.05) return;
                double a = range(r, 5, 9);
                Shape cube = Shape.superquadric(x, snow(x, z) + a * 0.3, z, a, a * range(r, 0.8, 1.0), a, 4.5, 4.5,
                        r.nextDouble() * Math.PI, range(r, -0.3, 0.3));
                s.add(cube, c -> c.depth == 0 && normalY(cube, c) > 0.75 ? Mat.PACKED_ICE : Mat.BLUE_ICE, 0);
            });

            s.build();

            trees(s, 12, 62, 0.5, Mat.SNOW_BLOCK, (sc, r, x, y, z) -> {
                if (wallT(x, z) > 0.05) return;
                int th = 3 + r.nextInt(3);
                trunk(sc, x, y, z, th, Mat.SPRUCE_LOG);
                if (r.nextDouble() < 0.6) {
                    double rad = range(r, 2.4, 3.4);
                    sc.stamp(Shape.wobble(Shape.sphere(x, y + th + rad * 0.6, z, rad), n2, 4, 0.4), Mat.RED_SHRUB, false);
                } else {
                    double ry = range(r, 4.5, 6);
                    sc.stamp(Shape.superquadric(x, y + th + ry * 0.55, z, 2.6, ry, 2.6, 2, 1.4, 0, 0), Mat.RED_SHRUB, false);
                }
            });
            for (int x = s.x0; x <= s.x1; x++) {
                for (int z = s.z0; z <= s.z1; z++) {
                    int top = s.top(x, z);
                    if (top >= 0 && s.get(x, top, z) == Mat.SNOW_BLOCK && s.get(x, top + 1, z) == Mat.AIR && hash(63, x, z) < 0.45) {
                        s.set(x, top + 1, z, Mat.SNOW_LAYER);
                    }
                    for (int y = 1; y < top; y++) {
                        Mat above = s.get(x, y + 1, z);
                        boolean roof = above == Mat.FROZEN_STONE || above == Mat.GLACIER_STONE
                                || above == Mat.PACKED_ICE || above == Mat.SNOW_BLOCK;
                        if (s.get(x, y, z) == Mat.AIR && roof && Noise.hash01(seed ^ 64, x, y, z) < 0.05) {
                            s.set(x, y + 1, z, Mat.FROGLIGHT);
                        }
                    }
                }
            }
            return s;
        }
    }

    // ================================================================== Grey Labyrinth (Impossible Sky)

    /**
     * No ground: a lumpy pink-and-white cloud sea, round stone pillars rising out of it with garden
     * platforms on top (some carrying broken arches), and rounded floating islands higher up. Pale
     * stone with trim bands and a rare fleck of gold; polaricherry trees in the gardens.
     */
    static final class GreyLabyrinth extends Field {
        static final int CLOUD = 8;

        GreyLabyrinth(long seed) {
            super(seed);
        }

        Mat stone(Sculpt.Cell c) {
            if (c.hash() < 0.008) return Mat.GL_GOLD;
            return Math.floorMod(c.y, 7) == 0 ? Mat.GL_TRIM : Mat.GL_STONE;
        }

        @Override
        Sculpt sculpt(int x0, int z0, int x1, int z1, Sculpt.Feather feather) {
            Sculpt s = new Sculpt(x0, z0, x1, z1, HEIGHT, -1, seed).feather(feather);
            s.ground((x, z) -> CLOUD + 3 * n.fbm(x, z, 20, 2) + 1.5 * n.fbm(x, z, 7, 1),
                    c -> n2.noise(c.x / 14.0, c.y / 6.0, c.z / 14.0) > 0.12 ? Mat.CLOUD_PINK : Mat.CLOUD_WHITE);
            Sculpt.Painter grass = c -> Mat.GRASS;

            // stone pillars with garden platforms, some carrying a broken arch
            forCells(s, 28, 14, 71, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.6) return;
                double x = ox + range(r, 6, sz - 6), z = oz + range(r, 6, sz - 6);
                double rad = range(r, 3.2, 5), top = range(r, 26, 50);
                s.add(Shape.superquadric(x, (6 + top) / 2, z, rad, (top - 6) / 2, rad, 2, 12, 0, 0), this::stone, 0);
                Shape plat = Shape.superquadric(x, top + 1.5, z, range(r, 7, 11), 2.4, range(r, 6, 10), 2.4, 4, r.nextDouble() * Math.PI, 0);
                s.add(plat, capped(plat, grass, Mat.DIRT, 0.6, c -> c.y >= top + 2 ? Mat.GL_STONE : Mat.GL_TRIM), 1.5);
                if (r.nextDouble() < 0.25) {
                    Shape arch = Shape.arch(x, top + 3, z, range(r, 6, 8), 1.8, r.nextDouble() * Math.PI, range(r, -1, 3));
                    s.add(arch, c -> c.hash() < 0.01 ? Mat.GL_GOLD : (Math.floorMod(c.y, 5) == 0 ? Mat.GL_ACCENT : Mat.GL_STONE), 0);
                }
            });
            // floating islands with rounded undersides, above the pillar tops
            forCells(s, 44, 16, 72, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.35) return;
                double x = ox + r.nextDouble() * sz, z = oz + r.nextDouble() * sz;
                double y = range(r, 58, 72), rx = range(r, 8, 12), rz = rx * range(r, 0.7, 1);
                double yaw = r.nextDouble() * Math.PI;
                Shape top = Shape.superquadric(x, y, z, rx, 2.5, rz, 2.4, 6, yaw, 0);
                s.add(top, capped(top, grass, Mat.DIRT, 0.6, this::stone), 0);
                s.add(Shape.wobble(Shape.superquadric(x, y - 3, z, rx * 0.85, 6, rz * 0.85, 2.2, 1.6, yaw, 0), n2, 6, 1.0), this::stone, 2.0);
            });

            s.build();

            trees(s, 9, 73, 0.3, Mat.GRASS, (sc, r, x, y, z) -> {
                int th = 2 + r.nextInt(2);
                trunk(sc, x, y, z, th, Mat.POLARI_LOG);
                sc.stamp(Shape.sphere(x, y + th + 1.2, z, range(r, 1.9, 2.5)), Mat.POLARI_LEAVES, false);
            });
            for (int x = s.x0; x <= s.x1; x++) {
                for (int z = s.z0; z <= s.z1; z++) {
                    int y = s.top(x, z);
                    if (y < 0 || s.get(x, y, z) != Mat.GRASS || s.get(x, y + 1, z) != Mat.AIR) continue;
                    if (hash(74, x, z) < 0.03) s.set(x, y + 1, z, Mat.FLOWERING_AZALEA_LEAVES);
                }
            }
            plants(s, this, 75, Mat.GRASS, 0.25, Mat.SHORT_GRASS, 0.08, Mat.ALLIUM, Mat.PINK_TULIP);
            return s;
        }
    }
}
