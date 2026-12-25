package com.pryuan.mcslime.world.terrain;

import java.util.ArrayList;
import java.util.List;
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

        /** This zone's field for a seed. Fields are immutable and safe to share between worldgen threads. */
        public Field field(long seed) {
            return switch (this) {
                case RAINBOW_FIELDS -> new RainbowFields(seed);
                case EMBER_VALLEY -> new EmberValley(seed);
                case STARLIGHT_STRAND -> new StarlightStrand(seed);
                case POWDERFALL_BLUFFS -> new PowderfallBluffs(seed);
                case GREY_LABYRINTH -> new GreyLabyrinth(seed);
            };
        }

        /** Builds the window [x0, x1] x [z0, z1] of this zone's field (field coordinates). */
        public Sculpt generate(long seed, int x0, int z0, int x1, int z1, Sculpt.Feather feather) {
            return field(seed).sculpt(x0, z0, x1, z1, feather);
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
            Field f = field(seed);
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

    /** One zone's field: unbounded, seeded, evaluable over any window or single column. */
    public abstract static class Field {
        final long seed;
        final Noise n, n2;

        Field(long seed) {
            this.seed = seed;
            this.n = new Noise(seed);
            this.n2 = new Noise(seed + 1);
        }

        /** Window with ground, volumes and every shape that can reach it, not yet voxelised. */
        abstract Sculpt prepare(int x0, int z0, int x1, int z1, Sculpt.Feather feather);

        /** Trees, plants and covers on a built window. */
        abstract void decorate(Sculpt s);

        /** Builds and decorates the window [x0, x1] x [z0, z1]. */
        public final Sculpt sculpt(int x0, int z0, int x1, int z1, Sculpt.Feather feather) {
            Sculpt s = prepare(x0, z0, x1, z1, feather);
            s.build();
            decorate(s);
            return s;
        }

        /** Raw terrain of one column (no decorations): cheap height queries for structures and /locate. */
        public final void column(int x, int z, Sculpt.Feather feather, Mat[] out) {
            prepare(x, z, x, z, feather).evalColumn(x, z, out);
        }

        /** Whether this water is a waterfall's own spring: meant to run over the edge, so it is not drained as a leak. */
        public boolean feedsFall(int x, int y, int z) {
            return false;
        }

        boolean isFocus(int x, int z) {
            return x == 0 && z == 0;
        }

        /** How the zone's trees are laid out ({@link TreePlan}), or null where they are not planned. */
        TreePlan.Style treeStyle() {
            return null;
        }

        /** Whether fruit trees can live on the ground round (x, z): where they cannot, the plan has woods instead of orchards. */
        boolean fruitGround(double x, double z) {
            return true;
        }

        /** Whether a tree may grow at (x, z) at all: away from the routes, the rooms' doors and the landmarks. */
        public boolean treeMayStand(int x, int z) {
            return true;
        }

        /**
         * The middles (x, z) of the great portal rings on the ground: no tree's crown and no boulder may hang over one. A
         * building wider than a ring says by how much in a third number.
         */
        private int[][] rings = {};

        public final void withPortalRings(int[][] middles) {
            rings = middles;
        }

        final boolean nearPortalRing(double x, double z, double dist) {
            for (int[] r : rings) if (Math.hypot(x - r[0] - 0.5, z - r[1] - 0.5) < dist + (r.length > 2 ? r[2] : 0)) return true;
            return false;
        }

        /** The ring's own reach (8.5) and the widest fruit tree's or wood tree's crown. */
        static final double RING_FRUIT = 13, RING_WOOD = 17;

        /** Where the zone's wild fruit trees stand in [x0, x1] x [z0, z1]; the ground there is for the caller to look at. */
        public final void fruitTrees(int x0, int z0, int x1, int z1, java.util.function.Consumer<TreePlan.Site> out) {
            if (treeStyle() == null) return;
            new TreePlan(seed, treeStyle(), this::fruitGround).fruits(x0, z0, x1, z1, t -> {
                if (treeMayStand(t.x(), t.z()) && !nearPortalRing(t.x(), t.z(), RING_FRUIT)) out.accept(t);
            });
        }

        /** The plan's woods, on dry ground; trees just outside the window still draw what reaches in. */
        final void woods(Sculpt s, TreePlan.Spacing spacing, WoodFn fn) {
            new TreePlan(seed, treeStyle(), this::fruitGround).woods(s.x0 - WOOD_REACH, s.z0 - WOOD_REACH, s.x1 + WOOD_REACH, s.z1 + WOOD_REACH, spacing, t -> {
                int x = t.x(), z = t.z();
                if (s.weight(x, z) < 0.95 || !treeMayStand(x, z) || nearPortalRing(x, z, RING_WOOD)) return;
                Sculpt.Surface su = s.surface(x, z);
                if (su.y() >= 0 && !su.wet()) fn.draw(t.random(), t.roll(), x, su.y() + 1, z, su.mat());
            });
        }

        /** The widest crown (charwood) from its trunk. */
        private static final int WOOD_REACH = 9;

        /** What curtain wall / plateau landform stands on this column, or null where the zone has none. */
        public Landforms.Kind landform(int x, int z) {
            return null;
        }

        double hash(long salt, int x, int z) {
            return Noise.hash01(seed ^ salt, x, 0, z);
        }

        /**
         * The rock right behind a story door (SR2's doors sit deep in rock): the throat a block or two behind the
         * door's 5 x 5 opening is bitten out a little past it here and there, so the door is framed by ragged rock,
         * not a clean square shaft. {@code side} across the door, {@code a} blocks behind it.
         */
        boolean doorThroat(int side, int ly, double a, int x, int z) {
            double u = side / 3.4, v = (ly + 0.5) / 6.6;
            return u * u + v * v * v * v + 0.55 * caveRough(x + 0.5, ly + 0.5 * a, z + 0.5) < 0.82 + 0.1 * a;
        }

        /**
         * Rock roughness for every carved cave wall and roof (about -1..1; positive means more rock): small knobs (~3
         * blocks), broader bulges (~7), shelves that follow the rock strata (every 3 blocks of height, warped), and a
         * per-voxel jitter that chips the edge. Added to a cave's smooth field so its walls read as broken rock, not
         * as the smooth inside of an ellipsoid. Window-independent: a pure function of the cell.
         */
        double caveRough(double x, double y, double z) {
            double knob = n2.noise(x / 3.1, y / 2.4, z / 3.1);
            double bulge = n.noise(x / 7.5 + 13.7, y / 4.5, z / 7.5);
            double w = y / 3.0 + 0.5 * n.noise(x / 11.0, 2.9, z / 11.0);
            double ledge = (w - Math.floor(w)) - 0.5;
            double jit = Noise.hash01(seed ^ 0xCA5EL, (int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z)) - 0.5;
            return 0.5 * knob + 0.3 * bulge + 0.35 * ledge + 0.45 * jit;
        }

        // ---- SR2 cave rock: every cave in the mod is skinned with the same SR2 cave set (paint_sr2_cave_rock.py):
        // lavender layered walls, dark violet pebbly floors and blue-grey cracked roofs, with the Ember and Powderfall
        // caves' own rock mixed in. Measured from SR2's envCavesWalls01 / _Grass / envCavesCeiling01 materials.

        /** Which way an exposed cave rock face looks: up out of the floor, sideways, or down out of the roof. */
        enum CaveFace { FLOOR, WALL, ROOF }

        /** True where an open voxel belongs to this cave (not to the sky, a lake or another feature). */
        @FunctionalInterface
        interface CaveAir {
            boolean at(int x, int y, int z);
        }

        /** The rock for one exposed face of a cave. */
        @FunctionalInterface
        interface CaveSkin {
            Mat at(int x, int y, int z, CaveFace f);
        }

        /** Rock the cave skin may replace: plain ground and rock, never lights, plants, wood, water, lava or built stone. */
        static final java.util.Set<Mat> CAVE_SKIP = skipSet();

        private static java.util.Set<Mat> skipSet() {
            java.util.Set<Mat> out = java.util.EnumSet.noneOf(Mat.class);
            for (Mat m : Mat.values()) {
                String k = m.name();
                if (!m.solid() || k.contains("GLOW") || k.contains("LIGHT") || k.contains("GEYSER") || k.contains("LOG")
                        || k.contains("LEAVES") || k.contains("WOOD") || k.contains("PLANK") || k.contains("BRICK") || k.contains("MAGMA")
                        || k.contains("RUIN") || k.contains("TILE") || k.contains("POLISHED") || k.contains("SHRUB") || k.contains("MUSHROOM")
                        || k.contains("FROGLIGHT") || k.contains("CRYSTAL") || k.contains("STATUE") || m == Mat.SMOOTH_STONE || m == Mat.SMOOTH_QUARTZ
                        || k.startsWith("GL_") || k.startsWith("LAB_") || k.contains("CORAL") || k.contains("CLOUD") || k.contains("ICICLE")
                        || k.contains("MONOLITH") || k.contains("AURORA") || k.contains("ICE_CORE") || k.contains("SPIRE")) out.add(m);
            }
            return out;
        }

        /**
         * Reskins the rock around a cave in the box [xa, xb] x [ya, yb] x [za, zb]: every solid voxel touching the cave's
         * open air takes {@code skin}'s rock for the way it faces (floor first, then roof, then wall). Window-independent:
         * {@code air} is a pure function of the position, and a neighbour outside the window is read from the raw
         * terrain column (so two overlapping windows skin the same voxels). Call it before other decorations.
         */
        void skinCave(Sculpt s, int xa, int xb, int za, int zb, int ya, int yb, CaveAir air, CaveSkin skin) {
            xa = Math.max(xa, s.x0); xb = Math.min(xb, s.x1); za = Math.max(za, s.z0); zb = Math.min(zb, s.z1);
            ya = Math.max(ya, 1); yb = Math.min(yb, s.height - 2);
            if (xa > xb || za > zb || ya > yb) return;
            java.util.Map<Long, Mat[]> raw = new java.util.HashMap<>();
            java.util.List<int[]> lone = new java.util.ArrayList<>();
            for (int x = xa; x <= xb; x++) {
                for (int z = za; z <= zb; z++) {
                    for (int y = ya; y <= yb; y++) {
                        Mat m = s.get(x, y, z);
                        if (CAVE_SKIP.contains(m)) continue;
                        boolean up = caveOpen(s, air, raw, x, y + 1, z), down = caveOpen(s, air, raw, x, y - 1, z);
                        int sides = (caveOpen(s, air, raw, x + 1, y, z) ? 1 : 0) + (caveOpen(s, air, raw, x - 1, y, z) ? 1 : 0)
                                + (caveOpen(s, air, raw, x, y, z + 1) ? 1 : 0) + (caveOpen(s, air, raw, x, y, z - 1) ? 1 : 0);
                        if (up && down && sides == 4 || hangingPair(s, air, raw, x, y, z)) {
                            // a single rock (or a pair of them) the carving left hanging in the cave
                            lone.add(new int[]{x, y, z});
                            continue;
                        }
                        CaveFace f = up ? CaveFace.FLOOR : down ? CaveFace.ROOF : sides > 0 ? CaveFace.WALL : null;
                        if (f != null) s.set(x, y, z, skin.at(x, y, z, f));
                    }
                }
            }
            // cleared after the pass, so every voxel above was judged against the same rock (window-independent)
            for (int[] p : lone) s.set(p[0], p[1], p[2], Mat.AIR);
        }

        private static final int[][] FACES = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};

        /** The one face of (x, y, z) that is not open cave air (its index in FACES), or -1 when not exactly one. */
        private int onlyClosedFace(Sculpt s, CaveAir air, java.util.Map<Long, Mat[]> raw, int x, int y, int z) {
            int closed = -1;
            for (int i = 0; i < 6; i++) {
                if (caveOpen(s, air, raw, x + FACES[i][0], y + FACES[i][1], z + FACES[i][2])) continue;
                if (closed >= 0) return -1;
                closed = i;
            }
            return closed;
        }

        /** Two rocks touching only each other in the cave's open air: decided the same way from either one. */
        private boolean hangingPair(Sculpt s, CaveAir air, java.util.Map<Long, Mat[]> raw, int x, int y, int z) {
            int f = onlyClosedFace(s, air, raw, x, y, z);
            if (f < 0) return false;
            int nx = x + FACES[f][0], ny = y + FACES[f][1], nz = z + FACES[f][2];
            if (ny < 1 || ny >= s.height) return false;
            Mat m = matAt(s, raw, nx, ny, nz);
            if (m == null || !m.solid()) return false;
            return onlyClosedFace(s, air, raw, nx, ny, nz) == (f ^ 1);
        }

        private Mat matAt(Sculpt s, java.util.Map<Long, Mat[]> raw, int x, int y, int z) {
            if (s.inside(x, y, z)) return s.get(x, y, z);
            return raw.computeIfAbsent(((long) x << 32) ^ (z & 0xFFFFFFFFL), k -> {
                Mat[] col = new Mat[s.height];
                s.evalColumn(x, z, col);
                return col;
            })[y];
        }

        /** True where (x, y, z) is the cave's open air: in its air and neither rock nor water / lava. */
        private boolean caveOpen(Sculpt s, CaveAir air, java.util.Map<Long, Mat[]> raw, int x, int y, int z) {
            if (y < 0 || y >= s.height || !air.at(x, y, z)) return false;
            Mat m;
            if (s.inside(x, y, z)) {
                m = s.get(x, y, z);
            } else {
                m = raw.computeIfAbsent(((long) x << 32) ^ (z & 0xFFFFFFFFL), k -> {
                    Mat[] col = new Mat[s.height];
                    s.evalColumn(x, z, col);
                    return col;
                })[y];
            }
            return m != null && !m.solid() && !m.fluid();
        }

        /**
         * One rock layer in the cave walls: a surface about one block thick every 8 blocks of height, gently warped,
         * so an accent rock reads as a continuous stratum line along the wall (about 14% of it), never as single dots.
         */
        boolean stratum(int x, int y, int z) {
            double w = (y + 2.5 * n.noise(x / 23.0, 5.1, z / 23.0)) / 8.0;
            return w - Math.floor(w) < 0.14;
        }

        /**
         * The SR2 cave set: lavender layered walls with one stratum of the cracked-plate roof rock, cracked-plate roofs
         * and pebbly floors. The three are within 0.08 of each other in brightness (only their grain differs), so a
         * stepped slope that alternates faces never reads as a checkerboard.
         */
        Mat sr2Cave(int x, int y, int z, CaveFace f) {
            return switch (f) {
                case FLOOR -> Mat.CAVE_FLOOR;
                case ROOF -> Mat.CAVE_ROOF;
                case WALL -> stratum(x, y, z) ? Mat.CAVE_ROOF : Mat.CAVE_WALL;
            };
        }

        /**
         * Hidden light blocks (SR2's caves light softly with no visible source): on a regular {@code spacing} grid,
         * up to five blocks over each cave floor in that column (under the roof where it is lower; every floor of
         * stacked caves gets one), so every floor cell is a few blocks from one and nothing stands in a walker's way.
         */
        void lightCave(Sculpt s, int xa, int xb, int za, int zb, int ya, int yb, CaveAir air, int spacing) {
            xa = Math.max(xa, s.x0); xb = Math.min(xb, s.x1); za = Math.max(za, s.z0); zb = Math.min(zb, s.z1);
            ya = Math.max(ya, 1); yb = Math.min(yb, s.height - 3);
            for (int x = xa; x <= xb; x++) {
                if (Math.floorMod(x, spacing) != spacing / 2) continue;
                for (int z = za; z <= zb; z++) {
                    if (Math.floorMod(z, spacing) != spacing / 2) continue;
                    for (int y = ya; y <= yb; y++) {
                        if (s.get(x, y, z) != Mat.AIR || !s.get(x, y - 1, z).solid() || !air.at(x, y, z)) continue;
                        int ly = y;   // up to 5 over the floor (over a walker's head and the room pieces' headroom)
                        while (ly < y + 5 && ly + 1 <= yb + 1 && s.get(x, ly + 1, z) == Mat.AIR && air.at(x, ly + 1, z)) ly++;
                        s.set(x, ly, z, Mat.CAVE_LIGHT);
                        // on up past this room's air: a cave over another cave gets its own light (one per floor)
                        y = ly;
                        while (y + 1 <= yb && s.get(x, y + 1, z) == Mat.AIR) y++;
                    }
                }
            }
        }
    }

    @FunctionalInterface
    interface CellFn {
        /** {@code ox, oz}: the cell's corner; {@code size}: the cell size. */
        void at(SplittableRandom r, double ox, double oz, int size);
    }

    /** Runs {@code fn} once for every cell of a grid that can reach the window (plus {@code margin}). */
    static void forCells(Sculpt s, int size, int margin, long salt, CellFn fn) {
        forCells(s.seed, s.x0, s.z0, s.x1, s.z1, size, margin, salt, fn);
    }

    /** {@link #forCells(Sculpt, int, int, long, CellFn)} over a bare area, without sculpting it. */
    static void forCells(long seed, int x0, int z0, int x1, int z1, int size, int margin, long salt, CellFn fn) {
        int cx0 = Math.floorDiv(x0 - margin, size), cx1 = Math.floorDiv(x1 + margin, size);
        int cz0 = Math.floorDiv(z0 - margin, size), cz1 = Math.floorDiv(z1 + margin, size);
        for (int cx = cx0; cx <= cx1; cx++) {
            for (int cz = cz0; cz <= cz1; cz++) {
                long h = seed * 0x9E3779B97F4A7C15L ^ salt * 0xC2B2AE3D27D4EB4FL ^ cx * 0x165667B19E3779F9L ^ cz * 0x27D4EB2F165667C5L;
                fn.at(new SplittableRandom(h), (double) cx * size, (double) cz * size, size);
            }
        }
    }

    /** A tree of the plan's woods; {@code roll} (0 to 1) is the same all over one wood, so that it can be of one kind. */
    @FunctionalInterface
    interface WoodFn {
        void draw(SplittableRandom r, double roll, int x, int y, int z, Mat ground);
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

    static double sq(double v) {
        return v * v;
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

    /**
     * SR2's Powderfall crimson spruce (icetree01..04): a plum trunk half a block wide under a salmon-red crown
     * that narrows to a spire. {@code sparse} is the tall, half-bare kind (icetree03/04): a few tufts up a long trunk. Sun sap grows on the trunk.
     */
    static void crimsonSpruce(Sculpt s, SplittableRandom r, int x, int y, int z, boolean sparse) {
        TreeShapes.grow(s, TreeShapes.Kind.CRIMSON_SPRUCE, (sparse ? 2 : 0) + r.nextInt(2), r.nextInt(4), x, y, z, (lx, lz) -> Mat.CRIMSON_SPRUCE_LEAVES);
    }

    /**
     * SR2's magma palm (magmaPalmTree01..03): a bent grey-violet trunk in rings, thick at the foot, under a crown of broad
     * thin leaves, green with a crimson rim, and a crimson bud on a stalk. {@code dwarf} is the knee-high one (magmaPalmTree03).
     */
    static void magmaPalm(Sculpt s, SplittableRandom r, int x, int y, int z, boolean dwarf) {
        TreeShapes.grow(s, TreeShapes.Kind.MAGMA_PALM, dwarf ? 2 : r.nextInt(2), r.nextInt(4), x, y, z, (lx, lz) -> Mat.MAGMA_PALM_LEAVES);
    }

    // ================================================================== Rainbow Fields

    /**
     * Route A Rainbow Fields: soft meadows on domain-warped contours, clusters of rounded "bread loaf" boulders
     * (2-5 overlapping superellipsoids smooth-blended into each other and the ground) instead of terraces and
     * straight cliff cuts, a dense rainbow grass sea (60-75 % cover), flowers and shrubs clustered at boulder feet
     * and water edges, cypress crowns on boulder tops. Soft grey-violet rock, warm soil, beige sandstone shore.
     * <p>
     * {@link #withLayout()} adds the SR2 layout around the world centre: the north-west boulder highland, the
     * western ravine with its arch bridge, south-east hills, walkable routes (ground steps of at most one block,
     * no boulders on them) from the spawn plateau to the island's story structures, and three Gordo geyser
     * grottos. {@link #withSpawnPlateau} adds the empty spawn plateau ringed by a low boulder wall with two gaps
     * and three portal niches.
     */
    public static final class RainbowFields extends Field {
        final int sea = BASE;
        private boolean laid;
        private double plateauX, plateauZ, plateauTop = Double.NaN;
        /** The western ravine's centre line (world x, z pairs), crossed by the arch bridge at its middle point. */
        private static final double[][] RAVINE = {{-170, 120}, {-150, -90}, {-40, -260}};
        /** Walkable routes (world x, z polylines) from the spawn plateau's two gaps to the Rainbow story structures. */
        public static final double[][][] ROUTES = {
                {{-34, -20}, {-62, -38}, {-150, -90}, {-190, -150}, {-216, -184}},   // NW gap -> arch bridge -> pink geyser ledge
                {{0, 38}, {0, 64}, {110, 140}, {232, 232}},                             // S gap -> cotton cave
                {{0, 64}, {-110, 150}, {-248, 264}}                                      // S gap -> phosphor rift
        };
        static final double ROUTE_HALF_WIDTH = 3.0;
        /** Spawn plateau: flat radius, boulder rim radius, blend radius; rim gaps and portal niches (angle = atan2(dz, dx)). */
        public static final double PLATEAU_FLAT = 50, RIM_R = 41, PLATEAU_BLEND = 92;
        static final double[] GAPS = {Math.atan2(-20, -34), Math.PI / 2};
        /** The rim gaps' angles (NW route gap, south gap): the plateau's two travel portal pads stand just outside them. */
        public static final double[] GAP_ANGLES = GAPS.clone();
        public static final double[] NICHES = {-Math.PI / 4, Math.toRadians(20), Math.toRadians(150)};
        /** Niche floor centres sit this far from the plateau centre (the rim's inner face is at about RIM_R - 6). */
        public static final double NICHE_R = RIM_R - 4;
        /** Gordo geyser grottos (world x, z): a boulder mound with a chamber, a 6 x 7 entrance and a skylight shaft. */
        public static final int[][] GROTTOS = {{130, -120}, {-60, -130}, {230, 30}};

        RainbowFields(long seed) {
            super(seed);
        }

        /** Turns on the SR2 sub-regions (north-west highland, western ravine and bridge, south-east hills, routes, grottos). */
        public RainbowFields withLayout() {
            this.laid = true;
            return this;
        }

        /** The empty spawn plateau at (x, z) whose ground surface is local height {@code top} (top block + 1). */
        public RainbowFields withSpawnPlateau(double x, double z, double top) {
            this.plateauX = x;
            this.plateauZ = z;
            this.plateauTop = top;
            return this;
        }

        /** Domain warp: contours bent by two noise octaves so coasts, hills and the highland edge never run straight. */
        double wx(double x, double z) {
            return x + 30 * n.fbm(x + 911, z - 433, 210, 2) + 7 * n2.fbm(x - 57, z + 12, 48, 1);
        }

        double wz(double x, double z) {
            return z + 30 * n.fbm(x - 271, z + 655, 210, 2) + 7 * n2.fbm(x + 13, z - 7, 48, 1);
        }

        double land(double x, double z) {
            return smoothstep(-0.30, -0.04, n.fbm(x + 517, z - 311, 320, 2) + 0.35 * n2.fbm(x, z, 90, 2));
        }

        /** Land mask at a world column, after the domain warp. */
        double landAt(double x, double z) {
            return land(wx(x, z), wz(x, z));
        }

        double meadow(double x, double z) {
            return sea + 6 + 3.5 * n.fbm(x, z, 70, 2) + 1.2 * n.fbm(x, z, 22, 1) + hummocks(x, z) + (laid ? hills(x, z) : 0);
        }

        /**
         * Rolling meadow hummocks (about 2 blocks, 18-block wavelength): long, even slopes voxelise into parallel
         * one-block terraces that read as cut contour lines; hummocks curl them into short closed loops instead.
         */
        double hummocks(double x, double z) {
            return 1.7 * n2.fbm(x + 600, z - 900, 18, 2);
        }

        /** 1 on the north-west highland, 0 elsewhere; a 40-block ramp between them keeps it walkable. */
        double highT(double x, double z) {
            if (!laid) return 0;
            double d = -(x + z) * 0.7071 + 26 * n2.fbm(x + 77, z - 19, 70, 2);
            return smoothstep(248, 290, d);
        }

        /** The highland's smooth height, climbing toward the north-west coast (boulder clusters give it its relief). */
        double highland(double x, double z) {
            double d = -(x + z) * 0.7071;
            return sea + 18 + 0.11 * Math.max(0, d - 265) + 4 * n.fbm(x - 41, z + 7, 60, 2);
        }

        /** Gentle south-east hills (about +9 at their crest), rising from the lawn and easing off before the coast. */
        double hills(double x, double z) {
            double d = (x + z) * 0.7071;
            return 9 * smoothstep(110, 210, d) * (1 - smoothstep(300, 370, d)) * (0.65 + 0.35 * n2.fbm(x, z, 50, 2));
        }

        /** Distance to the western ravine's centre line, and (in {@code at[0]}) the 0..1 position along it. */
        double ravineDist(double x, double z, double[] at) {
            if (!laid) return Double.POSITIVE_INFINITY;
            // meander: the centre line wanders up to ~16 blocks sideways
            x += 16 * n.fbm(x + 300, z - 40, 70, 2);
            z += 16 * n.fbm(x - 120, z + 300, 70, 2);
            double best = Double.POSITIVE_INFINITY, total = 0, along = 0, run = 0;
            for (int i = 0; i + 1 < RAVINE.length; i++) total += Math.hypot(RAVINE[i + 1][0] - RAVINE[i][0], RAVINE[i + 1][1] - RAVINE[i][1]);
            for (int i = 0; i + 1 < RAVINE.length; i++) {
                double ax = RAVINE[i][0], az = RAVINE[i][1], vx = RAVINE[i + 1][0] - ax, vz = RAVINE[i + 1][1] - az;
                double len = Math.hypot(vx, vz), t = Math.max(0, Math.min(1, ((x - ax) * vx + (z - az) * vz) / (len * len)));
                double d = Math.hypot(x - ax - vx * t, z - az - vz * t);
                if (d < best) {
                    best = d;
                    along = (run + t * len) / total;
                }
                run += len;
            }
            if (at != null) at[0] = along;
            return best;
        }

        /** Distance from the nearest walkable route's centre line (infinite without the layout). */
        public double routeDist(double x, double z) {
            if (!laid) return Double.POSITIVE_INFINITY;
            double best = Double.POSITIVE_INFINITY;
            for (double[][] route : ROUTES) {
                for (int i = 0; i + 1 < route.length; i++) {
                    double ax = route[i][0], az = route[i][1], vx = route[i + 1][0] - ax, vz = route[i + 1][1] - az;
                    double t = Math.max(0, Math.min(1, ((x - ax) * vx + (z - az) * vz) / (vx * vx + vz * vz)));
                    best = Math.min(best, Math.hypot(x - ax - vx * t, z - az - vz * t));
                }
            }
            return best;
        }

        /** Distance from the spawn plateau centre (infinite when there is no plateau). */
        public double plateauDist(double x, double z) {
            return Double.isNaN(plateauTop) ? Double.POSITIVE_INFINITY : Math.hypot(x - plateauX, z - plateauZ);
        }

        double grottoDist(double x, double z) {
            if (!laid) return Double.POSITIVE_INFINITY;
            double best = Double.POSITIVE_INFINITY;
            for (int[] g : GROTTOS) best = Math.min(best, Math.hypot(x - g[0], z - g[1]));
            return best;
        }

        /** True when a shape of footprint radius {@code rad} at (x, z) keeps off the routes, plateau, ravine and grottos. */
        boolean clear(double x, double z, double rad) {
            return routeDist(x, z) > rad + ROUTE_HALF_WIDTH + 2
                    && plateauDist(x, z) > rad + PLATEAU_FLAT + 4
                    && ravineDist(x, z, null) > rad + 8
                    && grottoDist(x, z) > rad + 20;
        }

        // ---- rocky hills and chains of round hills (SR2's zoneFields: ridges of rounded rock with ponds and meadows between), see EmberCrags

        private EmberCrags crags;

        /** The hills laid by {@link #withCrags}, or null; for the tests. */
        EmberCrags crags() {
            return crags;
        }

        /**
         * Lays SR2's hills over the meadow; call after the layout and the spawn plateau are set. The plateau, the routes,
         * the ravine, the grottos, the north-west highland and the shore stay as they are.
         *
         * @param keep {x, z, radius} of the buildings whose ground stays as it is
         * @param mountains {x, z, foot radius, height over the meadow}
         * @param ridges {x, z, radius, from, to (radians), half width, height}
         * @param share how much of the height at (x, z) is this zone's own, see {@link EmberCrags.Land#share}
         */
        public RainbowFields withCrags(double[][] keep, double[][] mountains, double[][] ridges, java.util.function.DoubleBinaryOperator share) {
            EmberCrags.Land land = new EmberCrags.Land() {
                @Override
                public double plateau(double x, double z) {
                    return Math.max(sea + 1, openLand(x, z));
                }

                @Override
                public double toCanyon(double x, double z, boolean slot) {
                    return 80;   // the ravine is kept clear by the room
                }

                @Override
                public double room(double x, double z) {
                    double d = Math.min(60, plateauDist(x, z) - PLATEAU_BLEND - 12);
                    d = Math.min(d, Math.min(routeDist(x, z) - ROUTE_HALF_WIDTH - 6, Math.min(ravineDist(x, z, null) - 14, grottoDist(x, z) - 30)));
                    for (double[] k : keep) d = Math.min(d, Math.hypot(x - k[0], z - k[1]) - k[2]);
                    for (int r = 0; r <= 24 && d >= 5; r += 8) for (int k = 0; k < 8; k++) {   // dry meadow all round, off the highland
                        double px = x + r * Math.cos(k * Math.PI / 4), pz = z + r * Math.sin(k * Math.PI / 4);
                        if (landAt(px, pz) < 0.8 || highT(wx(px, pz), wz(px, pz)) > 0.02) d = Math.min(d, r - 3);
                    }
                    return d;
                }

                @Override
                public double share(double x, double z) {
                    return share.applyAsDouble(x, z);
                }
            };
            java.util.List<EmberCrags.Mountain> ms = new java.util.ArrayList<>();
            for (double[] m : mountains) ms.add(new EmberCrags.Mountain(m[0], m[1], m[2], m[3]));
            java.util.List<EmberCrags.Ridge> rs = new java.util.ArrayList<>();
            for (double[] g : ridges) rs.add(new EmberCrags.Ridge(g[0], g[1], g[2], g[3], g[4], g[5], g[6]));
            crags = new EmberCrags(seed, land, ms, rs, HEIGHT - 6, false, 1.75);
            return this;
        }

        /** Lavender rock with broad, gently dipping lighter beds, as SR2's smooth hills in the fields. */
        private Mat hillRock(EmberCrags.Slab slab, int x, int y, int z) {
            double bed = y + 0.12 * (x * slab.cos() + z * slab.sin()) + 2.5 * n.fbm(x + 300, z + 91, 26, 2) + slab.tone() * 3;
            double k = bed - Math.floor(bed / 13) * 13;
            return k < 3 || k > 6 && k < 7.2 ? Mat.RF_ROCK_BAND : Mat.RF_ROCK;
        }

        /** True on or beside one of the hills: the meadow's own boulders and domes stay away. */
        private boolean onCrags(double x, double z) {
            return crags != null && crags.rise(x, z) > 0;
        }

        double ground(double x, double z) {
            double h = openLand(x, z);
            return crags == null ? h : Math.max(h, crags.apply(x, z, h));
        }

        /** The ground without the rocky hills. */
        double openLand(double x, double z) {
            double ax = wx(x, z), az = wz(x, z);
            double l = land(ax, az);
            double h = lerp(sea - 6, meadow(ax, az), l);
            if (h < sea + 1) {
                // Under water the bed first runs on as a beach and a strip of shallows, then drops up to 1.8 times
                // faster than the land rises and keeps going to 13-19 deep, so bays and straits are real sea (SR2:
                // sand, light shallows, then deep blue-green). The plain lerp left a broad shelf only 1-6 deep whose
                // voxel steps, several blocks wide each, read as sandbar terraces.
                double d = sea + 1 - h, deep = 16 + 3 * n.fbm(x - 230, z + 410, 90, 1);
                double steep = d * (1 + 0.8 * smoothstep(1, 6, d));
                double ripple = 1.2 * n2.fbm(x + 77, z - 31, 11, 1) * smoothstep(2, 5, d);
                h = sea + 1 - deep * (1 - Math.exp(-steep / deep)) + ripple;
            }
            if (!laid) return h;
            double ht = highT(ax, az);
            if (ht > 0) h = lerp(h, highland(ax, az), ht * smoothstep(0.35, 0.7, l));
            // routes never wade: across an inlet they run on a low sand causeway (2-3 blocks above the water) that
            // slopes down into the sea on each side; on dry land they follow the ground as it is
            // (the slope widens with the water's depth, ~1.6 blocks out per block down, so a causeway over the
            // deep lagoons is a sandbank with sloping sides, not a wall)
            double cw = 1 - smoothstep(ROUTE_HALF_WIDTH, ROUTE_HALF_WIDTH + 10 + 1.6 * Math.max(0, sea - h), routeDist(x, z));
            if (cw > 0) h = Math.max(h, lerp(h, sea + 2.5, cw));
            double[] at = new double[1];
            double rd = ravineDist(x, z, at);
            if (rd < 12) {
                double taper = smoothstep(0, 0.12, at[0]) * smoothstep(1, 0.88, at[0]);
                // the route corridor stays solid across the ravine: layout() hollows a tunnel under it, which turns
                // the crossing into a natural stone-arch land bridge wherever the meandering ravine meets the route
                double keep = smoothstep(ROUTE_HALF_WIDTH + 1, ROUTE_HALF_WIDTH + 5, routeDist(x, z));
                h = lerp(h, sea - 4, (1 - smoothstep(4, 10, rd)) * taper * smoothstep(0.8, 0.95, l) * keep);
            }
            double pd = plateauDist(x, z);
            if (pd < PLATEAU_BLEND + 12) {
                // the blend ring wanders by up to 12 blocks (the flat floor inside PLATEAU_FLAT never moves)
                double pw = pd + Math.max(0, pd - PLATEAU_FLAT) / (PLATEAU_BLEND - PLATEAU_FLAT) * 12 * n2.fbm(x + 41, z - 87, 34, 2);
                h = lerp(plateauTop, h, smoothstep(PLATEAU_FLAT, PLATEAU_BLEND, pw));
            }
            return h;
        }

        @Override
        boolean isFocus(int x, int z) {
            double l = landAt(x, z);
            return l > 0.45 && l < 0.55;
        }

        Mat rock(Sculpt.Cell c) {
            if (c.y < sea - 6) return Mat.RF_ROCK_DEEP;
            if (c.y <= sea + 4) return Mat.RF_SANDSTONE;   // warm beige shore rock
            return band(n, c, 6, Mat.RF_ROCK, Mat.RF_ROCK_BAND, Mat.RF_ROCK, Mat.RF_ROCK, Mat.RF_ROCK_DEEP);
        }

        /** True on the 5 x 5 round stone base in front of each plateau portal niche. */
        boolean nicheBase(int x, int z) {
            if (Double.isNaN(plateauTop)) return false;
            for (double a : NICHES) {
                if (Math.hypot(x - (plateauX + Math.cos(a) * NICHE_R), z - (plateauZ + Math.sin(a) * NICHE_R)) < 2.7) return true;
            }
            return false;
        }

        @FunctionalInterface
        interface LoafFn {
            /** One loaf boulder of a cluster; {@code main} for the cluster's first (largest) loaf. */
            void at(SplittableRandom r, double x, double y, double z, double rx, double ry, double rz, double yaw, boolean main);
        }

        /**
         * A rounded bread-loaf boulder: a soft dome with a gently lumpy surface. Callers sink its centre below the
         * ground so only the domed upper part shows; standing on its widest girth it would read as a straight wall.
         */
        Shape loaf(double x, double y, double z, double rx, double ry, double rz, double yaw) {
            return Shape.wobble(Shape.superquadric(x, y, z, rx, ry, rz, 2.1, 2.2, yaw, 0), n2, 16, 1.4);
        }

        /**
         * Clusters of 2-5 overlapping bread-loaf boulders, denser on the highland and along the coast. The same
         * clusters are walked in {@link #prepare} (shapes) and {@link #decorate} (foot flowers, crown cypress).
         */
        void loafs(Sculpt s, LoafFn fn) {
            forCells(s, 72, 72, 31, (r, ox, oz, sz) -> {
                double x = ox + range(r, 8, sz - 8), z = oz + range(r, 8, sz - 8);
                double roll = r.nextDouble();
                int count = 2 + r.nextInt(4);
                double scale = range(r, 0.75, 1.2), a = r.nextDouble() * Math.PI * 2;
                double l = landAt(x, z), high = highT(wx(x, z), wz(x, z));
                double chance = 0.4 + 0.45 * high + (l > 0.25 && l < 0.6 ? 0.25 : 0);
                if (roll > chance || l < 0.3 || onCrags(x, z)) return;
                scale *= 1 + 0.35 * high;
                double baseY = Math.floor(ground(x, z));
                for (int k = 0; k < count; k++) {
                    double rx = range(r, 8, 15) * scale, rz = range(r, 6, 11) * scale, ry = range(r, 9, 15) * scale;
                    double off = k == 0 ? 0 : range(r, 0.5, 0.95) * Math.max(rx, rz);
                    double ang = a + k * range(r, 1.6, 2.6);
                    double stack = r.nextDouble(), lift = range(r, -0.56, -0.36), yaw = r.nextDouble() * Math.PI;
                    SplittableRandom rr = r.split();
                    double bx = x + Math.cos(ang) * off, bz = z + Math.sin(ang) * off;
                    if (!clear(bx, bz, Math.max(rx, rz)) || landAt(bx, bz) < 0.3) continue;
                    double gy = Math.min(baseY, Math.floor(ground(bx, bz)));
                    double by = gy + ry * lift + (k > 0 && stack < 0.3 ? ry * 0.75 : 0);   // some loaves sit on the others
                    fn.at(rr, bx, by, bz, rx, ry, rz, yaw, k == 0);
                }
            });
        }

        @Override
        Sculpt prepare(int x0, int z0, int x1, int z1, Sculpt.Feather feather) {
            Sculpt s = new Sculpt(x0, z0, x1, z1, HEIGHT, sea, seed).feather(feather);
            EmberCrags.Column rocks = new EmberCrags.Column();   // the sculptor goes through one column at a time
            s.ground(this::ground, c -> {
                if (crags != null) {
                    crags.column(rocks, c.x, c.z, this::openLand);
                    EmberCrags.Slab slab = crags.rockFor(rocks, c.y);
                    if (slab != null && (slab.dome() > 0 || c.depth > 0 || c.slope > 1.4 || c.y < rocks.top - 4)) return hillRock(slab, c.x, c.y, c.z);
                }
                boolean shore = c.y <= sea + 1;
                if (c.depth <= 1 && nicheBase(c.x, c.z)) return Mat.RF_ROCK_BAND;
                if (c.depth == 0) {
                    if (shore) return Mat.RF_SAND;
                    return c.slope > 1.7 ? rock(c) : Mat.GRASS;
                }
                if (c.depth <= 2) return shore ? Mat.RF_SAND : c.slope > 1.7 ? rock(c) : Mat.RF_SOIL;
                return rock(c);
            });
            if (crags != null) s.volume((x, y, z, g) -> {   // creases between the rounded layers and overhangs
                crags.column(rocks, x, z, this::openLand);
                return y > sea && crags.open(rocks, y) ? Mat.AIR : null;
            });
            Sculpt.Painter grass = c -> Mat.GRASS;

            // rounded bread-loaf boulder clusters: the island's main relief
            loafs(s, (r, x, y, z, rx, ry, rz, yaw, main) -> {
                Shape b = loaf(x, y, z, rx, ry, rz, yaw);
                s.add(b, capped(b, grass, Mat.RF_SOIL, 0.6, this::rock), 3);
            });
            // soft dome hills inland
            forCells(s, 84, 60, 11, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.5) return;
                double x = ox + range(r, 10, sz - 10), z = oz + range(r, 10, sz - 10);
                double rx = range(r, 14, 22), ry = rx * range(r, 1.2, 1.6), rz = rx * range(r, 0.8, 1.1), yaw = r.nextDouble() * Math.PI;
                if (landAt(x, z) < 0.9 || highT(wx(x, z), wz(x, z)) > 0 || !clear(x, z, Math.max(rx, rz)) || onCrags(x, z)) return;
                Shape dome = Shape.wobble(Shape.superquadric(x, ground(x, z) - ry * 0.35, z, rx, ry, rz, 2.0, 2.4, yaw, 0), n2, 14, 1.6);
                s.add(dome, capped(dome, grass, Mat.RF_SOIL, 0.8, this::rock), 4);
            });
            // small smooth boulders scattered through the meadows
            forCells(s, 22, 8, 13, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.4) return;
                double x = ox + r.nextDouble() * sz, z = oz + r.nextDouble() * sz;
                double rad = range(r, 2, 4.5);
                if (landAt(x, z) < 0.6 || !clear(x, z, rad)) return;
                Shape b = Shape.wobble(Shape.ellipsoid(x, ground(x, z) + rad * 0.3, z, rad, rad * 0.8, rad * 1.1), n2, 6, 0.6);
                s.add(b, capped(b, grass, Mat.RF_SOIL, 0.9, this::rock), 0.8);
            });
            // natural arches standing in the shallows, spanning along the coast
            forCells(s, 110, 20, 14, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.7) return;
                for (int k = 0; k < 16; k++) {
                    double x = ox + r.nextDouble() * sz, z = oz + r.nextDouble() * sz;
                    double l = landAt(x, z), gy = ground(x, z);
                    // in real shallows (the final ground, after plateau / causeway / highland), clear of the routes and plateau
                    if (l > 0.55 || gy < sea - 5 || gy > sea + 0.5 || !clear(x, z, 12)) continue;
                    double gx = landAt(x + 2, z) - landAt(x - 2, z), gz = landAt(x, z + 2) - landAt(x, z - 2);
                    double yaw = Math.atan2(gx, -gz);   // ring plane follows the coastline
                    Shape arch = Shape.wobble(Shape.arch(x, sea - 1, z, range(r, 9, 12), range(r, 2.6, 3.2), yaw, -6), n2, 9, 0.8);
                    s.add(arch, capped(arch, grass, Mat.RF_SOIL, 0.75, this::rock), 1.5);
                    return;
                }
            });
            if (laid) layout(s);
            if (!Double.isNaN(plateauTop)) plateau(s);
            return s;
        }

        /**
         * Where the first route crosses the western ravine: {x, z, ravine direction x, z} (unit), or null when it
         * does not. Deterministic per seed (the ravine's meander is seeded), so every window finds the same point.
         */
        public double[] ravineCrossing() {
            double[][] route = ROUTES[0];
            double best = Double.POSITIVE_INFINITY, bx = 0, bz = 0;
            for (int i = 0; i + 1 < route.length; i++) {
                double ax = route[i][0], az = route[i][1], vx = route[i + 1][0] - ax, vz = route[i + 1][1] - az;
                int steps = (int) Math.ceil(Math.hypot(vx, vz));
                for (int k = 0; k <= steps; k++) {
                    double x = ax + vx * k / steps, z = az + vz * k / steps, d = ravineDist(x, z, null);
                    if (d < best) {
                        best = d;
                        bx = x;
                        bz = z;
                    }
                }
            }
            if (best > 6) return null;
            // the ravine's local direction: along the iso-line of ravineDist, i.e. perpendicular to its gradient
            double gx = ravineDist(bx + 3, bz, null) - ravineDist(bx - 3, bz, null);
            double gz = ravineDist(bx, bz + 3, null) - ravineDist(bx, bz - 3, null);
            double gl = Math.hypot(gx, gz);
            if (gl < 1e-6) return new double[]{bx, bz, 0, 1};
            return new double[]{bx, bz, -gz / gl, gx / gl};
        }

        /** One arch-kit ruin site on the highland: world (x, z), a gate (else a pillar colonnade) and a 0..1 turn. */
        public interface RuinSite {
            void at(double x, double z, boolean gate, double turn);
        }

        /**
         * The north-west highland's ancient ruin sites reaching [x0, x1] x [z0, z1]: one in about half of the 64-block
         * cells, deep on the highland and clear of the routes, ravine, plateau and grottos. Deterministic per seed.
         */
        public void ruinSites(int x0, int z0, int x1, int z1, RuinSite fn) {
            if (!laid) return;
            forCells(seed, x0, z0, x1, z1, 64, 0, 77, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.5) return;
                double x = ox + range(r, 16, sz - 16), z = oz + range(r, 16, sz - 16);
                boolean gate = r.nextDouble() < 0.5;
                double turn = r.nextDouble();
                if (x < x0 || x > x1 + 1 || z < z0 || z > z1 + 1) return;
                if (highT(wx(x, z), wz(x, z)) < 0.85 || landAt(x, z) < 0.85 || !clear(x, z, 12)) return;
                fn.at(x, z, gate, turn);
            });
        }

        /** How far a bonsai trunk keeps from a highland ruin site: the ruin's tree clearing (~17) plus the crown's spread. */
        static final int BONSAI_RUIN_GAP = 34;

        /** True within {@code d} blocks of a highland ruin site (see {@link #ruinSites}). */
        boolean nearRuinSite(double x, double z, double d) {
            boolean[] hit = {false};
            int id = (int) Math.ceil(d);
            ruinSites((int) Math.floor(x) - id, (int) Math.floor(z) - id, (int) Math.floor(x) + id, (int) Math.floor(z) + id,
                    (rx, rz, gate, turn) -> { if (Math.hypot(rx - x, rz - z) < d) hit[0] = true; });
            return hit[0];
        }

        /** True on or near the north-west highland (where {@link #ruinSites} places the ruins). */
        public boolean nearHighland(double x, double z) {
            return laid && highT(wx(x, z), wz(x, z)) > 0.3;
        }

        /** True when a footprint of radius {@code rad} keeps off the routes, plateau, ravine and grottos. */
        public boolean clearOfLayout(double x, double z, double rad) {
            return clear(x, z, rad);
        }

        /**
         * Where an ancient arch bridge crosses the western ravine, away from the route's natural land bridge:
         * {x, z, across x, across z} (across: unit vector from bank to bank), or null without the layout.
         */
        public double[] ruinBridgeSite() {
            if (!laid) return null;
            double tx = RAVINE[0][0] + (RAVINE[1][0] - RAVINE[0][0]) * 0.45, tz = RAVINE[0][1] + (RAVINE[1][1] - RAVINE[0][1]) * 0.45;
            double best = Double.POSITIVE_INFINITY, bx = tx, bz = tz;
            for (int i = -14; i <= 14; i++)
                for (int j = -14; j <= 14; j++) {
                    double x = tx + i * 2, z = tz + j * 2, d = ravineDist(x, z, null) + 0.02 * Math.hypot(i, j);
                    if (d < best) { best = d; bx = x; bz = z; }
                }
            double gx = ravineDist(bx + 3, bz, null) - ravineDist(bx - 3, bz, null);
            double gz = ravineDist(bx, bz + 3, null) - ravineDist(bx, bz - 3, null);
            double gl = Math.hypot(gx, gz);
            if (gl < 1e-6) return new double[]{bx, bz, 1, 0};
            return new double[]{bx, bz, gx / gl, gz / gl};
        }

        /** The SR2 pieces that are shapes: the ravine's arch bridge, the west gate arch, highland ruins, shore pillars, grottos. */
        private void layout(Sculpt s) {
            Sculpt.Painter grass = c -> Mat.GRASS;
            // the natural stone-arch land bridge where the north-west route crosses the western ravine: ground()
            // leaves the route corridor standing across the ravine, and a tunnel along the ravine hollows it out
            double[] cross = ravineCrossing();
            if (cross != null) {
                double cx = cross[0], cz = cross[1], dx = cross[2], dz = cross[3];
                double deck = ground(cx, cz) - 2.5;   // keep at least 2.5 blocks of rock over the tunnel
                double r = Math.max(2.5, (deck - (sea - 4)) / 2);
                double cy = deck - r;
                s.carve(Shape.capsule(cx - dx * 15, cy, cz - dz * 15, cx + dx * 15, cy, cz + dz * 15, r, r));
            }
            // a free-standing stone gate arch on the western lawn, walked through east-west
            Shape gate = Shape.wobble(Shape.arch(-230, Math.floor(ground(-230, -30)) - 2, -30, 8, 2.2, Math.PI / 2, -2), n2, 7, 0.5);
            s.add(gate, capped(gate, grass, Mat.RF_SOIL, 0.8, this::rock), 0);
            // the highland's ancient ruins are no longer blobs of brick here: the arch kit builds them as real
            // architecture (gates, colonnades) at ruinSites() during decoration (world/archkit/ArchRuins)
            // pink coral pillars in clusters of 3-7 along the shore and in the shallows (SR2: the coast's pink coral
            // stands), each a rounded column with pale bands; the tallest stands mid-cluster, the rest step down
            forCells(s, 44, 10, 16, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.6) return;
                for (int k = 0; k < 8; k++) {
                    double x = ox + range(r, 8, sz - 8), z = oz + range(r, 8, sz - 8), l = landAt(x, z);
                    if (l < 0.12 || l > 0.42 || !clear(x, z, 6)) continue;
                    int count = 3 + r.nextInt(5);
                    double tall = range(r, 9, 15);
                    for (int j = 0; j < count; j++) {
                        double a = j * 2.399 + r.nextDouble() * 0.6, d = j == 0 ? 0 : range(r, 4.5, 9);   // golden-angle spread: no two merge
                        double px = x + Math.cos(a) * d, pz = z + Math.sin(a) * d;
                        double top = sea + tall * (j == 0 ? 1 : range(r, 0.35, 0.8)), rad = range(r, 1.3, 2.2) * (j == 0 ? 1.3 : 1);
                        double bottom = Math.min(sea - 4, Math.floor(ground(px, pz)) - 2);
                        Shape pillar = Shape.wobble(Shape.superquadric(px, (top + bottom) / 2, pz, rad, (top - bottom) / 2, rad, 2, 5, 0, 0), n2, 4, 0.5);
                        s.add(pillar, c -> band(n, c, 2, Mat.RF_CORAL, Mat.RF_CORAL, Mat.RF_CORAL_LIGHT), 0.6);
                    }
                    return;
                }
            });
            // Gordo geyser grottos: a boulder mound with a chamber, a 6 wide / 7 high entrance from the south and a
            // skylight shaft; the geyser in the chamber floor throws players ~22 blocks up, out onto the mound top
            for (int[] gr : GROTTOS) {
                double x = gr[0], z = gr[1], gy = Math.floor(ground(x, z));
                Shape mound = grottoMound(gr);
                s.add(mound, capped(mound, grass, Mat.RF_SOIL, 0.55, this::rock), 3);
                // broken rock walls (small knobs and a chipped edge), the entrance kept a little smoother so it stays 6 x 7
                for (Shape room : grottoRooms(gr)) s.carve(room);
                s.carve(Shape.ragged(Shape.wobble(Shape.capsule(x, gy + 8, z, x, gy + 40, z, 2.4, 2.4), n2, 2.3, 0.5), 0x6E73L, 0.35));
            }
        }

        /** A Gordo geyser grotto's boulder mound. */
        Shape grottoMound(int[] gr) {
            double x = gr[0], z = gr[1], gy = Math.floor(ground(x, z));
            return loaf(x, gy + 3, z, 15, 15, 13, 0.4);
        }

        /** A Gordo geyser grotto's chamber and its south entrance (the skylight shaft apart). */
        Shape[] grottoRooms(int[] gr) {
            double x = gr[0], z = gr[1], gy = Math.floor(ground(x, z));
            return new Shape[]{
                    Shape.ragged(Shape.wobble(Shape.ellipsoid(x, gy + 5, z, 7, 5, 7), n2, 2.3, 0.9), 0x6E71L, 0.45),
                    Shape.ragged(Shape.wobble(Shape.superquadric(x, gy + 3.5, z + 11, 3.0, 3.5, 7, 6, 3, 0, 0), n2, 2.3, 0.4), 0x6E72L, 0.25)};
        }

        /** The spawn plateau's rim: a ring of low loaf boulders with two gaps and three portal niches facing the centre. */
        private void plateau(Sculpt s) {
            Sculpt.Painter grass = c -> Mat.GRASS;
            SplittableRandom r = new SplittableRandom(seed ^ 0x5EEDA11L);
            // overlapping domes of uneven size (radial depth rz stays under 7 so the flat floor inside 32 stays open);
            // each sits sunk to a third of its height, and one in three carries a smaller loaf on its shoulder
            int count = 15;
            for (int i = 0; i < count; i++) {
                double a = i * Math.PI * 2 / count + range(r, -0.08, 0.08);
                double big = r.nextDouble();
                double rx = range(r, 7, 12) * (0.8 + 0.4 * big), ry = range(r, 9, 14) * (0.8 + 0.4 * big), rz = range(r, 5, 6.8);
                double rad = RIM_R + range(r, -1, 3.5), top = r.nextDouble();
                if (nearAngle(a, GAPS, 0.3)) continue;
                double x = plateauX + Math.cos(a) * rad, z = plateauZ + Math.sin(a) * rad;
                double cy = plateauTop - ry * range(r, 0.42, 0.56);
                Shape b = loaf(x, cy, z, rx, ry, rz, a + Math.PI / 2);
                s.add(b, capped(b, grass, Mat.RF_SOIL, 0.6, this::rock), 2.5);
                if (top < 0.35) {
                    double sa = a + range(r, -0.1, 0.1), sr = rad + range(r, 1.5, 3.5);
                    Shape t = loaf(plateauX + Math.cos(sa) * sr, cy + ry * 0.75, plateauZ + Math.sin(sa) * sr,
                            rx * 0.55, ry * 0.55, rz * 0.7, a + Math.PI / 2 + range(r, -0.5, 0.5));
                    s.add(t, capped(t, grass, Mat.RF_SOIL, 0.6, this::rock), 1.5);
                }
            }
            for (double a : NICHES) {
                double x = plateauX + Math.cos(a) * NICHE_R, z = plateauZ + Math.sin(a) * NICHE_R;
                // a solid boulder behind the niche, then a 5 wide, 6 high, 5 deep alcove opening toward the centre
                Shape back = loaf(x + Math.cos(a) * 5, plateauTop - 5.5, z + Math.sin(a) * 5, 9, 14, 7, a + Math.PI / 2);   // sunk: a dome, not a wall
                s.add(back, capped(back, grass, Mat.RF_SOIL, 0.6, this::rock), 2);
                s.carve(Shape.superquadric(x + Math.cos(a) * 0.5, plateauTop + 3, z + Math.sin(a) * 0.5, 2.6, 3, 3.0, 6, 4, a + Math.PI / 2, 0));
            }
        }

        static boolean nearAngle(double a, double[] angles, double tol) {
            for (double b : angles) {
                double d = Math.abs(Math.IEEEremainder(a - b, Math.PI * 2));
                if (d < tol) return true;
            }
            return false;
        }

        @Override
        TreePlan.Style treeStyle() {
            return TreePlan.Style.RAINBOW;
        }

        @Override
        public boolean treeMayStand(int x, int z) {
            return routeDist(x, z) >= ROUTE_HALF_WIDTH + 3 && plateauDist(x, z) >= PLATEAU_BLEND;
        }

        @Override
        void decorate(Sculpt s) {
            // the Gordo geyser grottos' chamber and entrance in SR2 cave rock (the skylight shaft's foot stays as it is)
            for (int[] gr : GROTTOS) {
                int gx = gr[0], gz = gr[1], gy = (int) Math.floor(ground(gx, gz));
                Shape[] rooms = grottoRooms(gr);
                Shape mound = grottoMound(gr);
                // the rooms' air under the mound (not the open air the entrance reaches past the mound's foot)
                CaveAir in = (x, y, z) -> mound.dist(x + 0.5, y + 2.5, z + 0.5) < 0
                        && (rooms[0].dist(x + 0.5, y + 0.5, z + 0.5) < 0 || rooms[1].dist(x + 0.5, y + 0.5, z + 0.5) < 0);
                skinCave(s, gx - 11, gx + 11, gz - 11, gz + 21, gy - 1, gy + 13, in, this::sr2Cave);
                lightCave(s, gx - 8, gx + 8, gz - 8, gz + 8, gy + 1, gy + 11, (x, y, z) -> in.at(x, y, z) && Math.hypot(x + 0.5 - gx, z + 0.5 - gz) > 2.5, 5);
            }
            // (the fruit groves are the plan's orchards, planted by the planned_fruit_trees feature)
            // boulders: a cypress (or a pink bonsai on the highland) on the crown, flower and shrub clusters at the foot
            java.util.List<double[]> cluster = new java.util.ArrayList<>();   // the crowns on this cluster so far: x, z, radius
            loafs(s, (r, x, y, z, rx, ry, rz, yaw, main) -> {
                int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
                double crown = r.nextDouble(), kind = r.nextDouble();
                int h = 10 + r.nextInt(5);   // slender skyline cypress, 10-14 tall
                // The crown tree is drawn by every window it can reach, not only the one holding its trunk (a bonsai's
                // pads spread ~7 blocks: drawn by the trunk's chunk alone, its crown was cut off at chunk borders and
                // hung in broken pieces). Every window must draw the same tree: it reads the raw terrain under the
                // trunk (as all windows see it) and has its own random stream, split off whether or not it is drawn.
                SplittableRandom tr = r.split();
                // a bonsai's crown spreads ~7 blocks: next to a ruin (which clears the trees round it) it would be cut and
                // left hanging, so a slim cypress grows there instead
                boolean spreads = highT(wx(x, z), wz(x, z)) > 0.5 && kind < 0.35 && !nearRuinSite(ix, iz, BONSAI_RUIN_GAP);
                if (main) cluster.clear();
                boolean grows = main || crown < 0.4;
                for (double[] t : cluster) grows &= Math.hypot(t[0] - x, t[1] - z) >= t[2] + (spreads ? 9 : 4);   // crowns never meet
                if (grows) cluster.add(new double[]{x, z, spreads ? 9 : 4});
                if (grows && !nearPortalRing(ix, iz, RING_WOOD)
                        && Math.abs(ix - Math.max(s.x0, Math.min(s.x1, ix))) <= TREE_REACH
                        && Math.abs(iz - Math.max(s.z0, Math.min(s.z1, iz))) <= TREE_REACH) {
                    Sculpt.Surface su = s.surface(ix, iz);
                    if (su.y() > 0 && su.mat() == Mat.GRASS && !su.wet()) {
                        if (spreads) bonsai(s, tr, ix, su.y() + 1, iz);
                        else cypress(s, ix, su.y() + 1, iz, main ? h : h - 2);
                    }
                }
                int clusters = 2 + r.nextInt(3);
                for (int k = 0; k < clusters; k++) {
                    double a = r.nextDouble() * Math.PI * 2, d = Math.max(rx, rz) * range(r, 0.95, 1.2) + range(r, 1, 3);
                    footCluster(s, r, x + Math.cos(a) * d, z + Math.sin(a) * d, r.nextDouble() < 0.5);
                }
            });
            grassSea(s);
            // Gordo geyser vents in the grotto floors
            if (laid) {
                for (int[] g : GROTTOS) {
                    if (!s.inside(g[0], 0, g[1])) continue;
                    int gy = (int) Math.floor(ground(g[0], g[1]));
                    for (int y = gy + 4; y > 0; y--) {
                        if (s.get(g[0], y, g[1]).solid()) {
                            s.set(g[0], y, g[1], Mat.GORDO_GEYSER);
                            break;
                        }
                    }
                }
            }
        }

        /** 4-12 flowers (and maybe one round shrub) within ~2.5 blocks of (cx, cz), on exposed grass. */
        private void footCluster(Sculpt s, SplittableRandom r, double cx, double cz, boolean shrub) {
            Mat[] flowers = {Mat.DANDELION, Mat.OXEYE_DAISY, Mat.CORNFLOWER, Mat.ALLIUM, Mat.PINK_TULIP};
            Mat pick = flowers[r.nextInt(flowers.length)], pick2 = flowers[r.nextInt(flowers.length)];
            int count = 4 + r.nextInt(9);
            for (int k = 0; k < count; k++) {
                int x = (int) Math.floor(cx + range(r, -2.5, 2.5)), z = (int) Math.floor(cz + range(r, -2.5, 2.5));
                Mat m = r.nextDouble() < 0.7 ? pick : pick2;
                if (!s.inside(x, 0, z) || routeDist(x, z) < ROUTE_HALF_WIDTH) continue;
                int y = s.top(x, z);
                if (y > 0 && s.get(x, y, z) == Mat.GRASS && s.get(x, y + 1, z) == Mat.AIR) s.set(x, y + 1, z, m);
            }
            if (shrub) {
                int x = (int) Math.floor(cx), z = (int) Math.floor(cz);
                double rx = range(r, 1.3, 2.0), ry = range(r, 1.0, 1.5), rz = range(r, 1.3, 2.0);
                if (!s.inside(x, 0, z) || routeDist(x, z) < ROUTE_HALF_WIDTH + 2 || nearPortalRing(x, z, 11.5)) return;
                int y = s.top(x, z);
                if (y > 0 && s.get(x, y, z) == Mat.GRASS) {
                    s.stamp(Shape.ragged(Shape.wobble(Shape.ellipsoid(x, y + 1.6, z, rx, ry, rz), n2, 3, 0.3), 41, 0.55),
                            Mat.RF_CYPRESS_LEAVES, false);
                }
            }
        }

        /** Water within 3 blocks (judged from the raw ground, so every window agrees). */
        private boolean nearWater(int x, int z) {
            return ground(x + 3, z) < sea - 0.5 || ground(x - 3, z) < sea - 0.5 || ground(x, z + 3) < sea - 0.5 || ground(x, z - 3) < sea - 0.5;
        }

        /**
         * The grass sea: 60-75 % of exposed grass carries short or tall rainbow grass, in soft patches; water edges get
         * orchids and tulips. The spawn plateau keeps a thin cover so it reads as open, buildable ground.
         */
        private void grassSea(Sculpt s) {
            for (int x = s.x0; x <= s.x1; x++) {
                for (int z = s.z0; z <= s.z1; z++) {
                    int y = s.top(x, z);
                    if (y < 0 || y + 2 >= s.height || s.get(x, y, z) != Mat.GRASS || s.get(x, y + 1, z) != Mat.AIR) continue;
                    double roll = hash(22, x, z);
                    if (plateauDist(x, z) < RIM_R - 6) {
                        if (roll < 0.2) s.set(x, y + 1, z, Mat.SHORT_GRASS);
                        continue;
                    }
                    if (y <= sea + 3 && nearWater(x, z)) {
                        if (roll < 0.18) {
                            s.set(x, y + 1, z, hash(23, x, z) < 0.6 ? Mat.BLUE_ORCHID : Mat.PINK_TULIP);
                            continue;
                        }
                    }
                    double cover = 0.70 + 0.06 * n.fbm(x - 300, z + 120, 36, 2);   // 65-75 % over any stretch
                    if (roll < cover * 0.16 && s.get(x, y + 2, z) == Mat.AIR) {
                        s.set(x, y + 1, z, Mat.RF_TALL_GRASS_LOWER);
                        s.set(x, y + 2, z, Mat.RF_TALL_GRASS_UPPER);
                    } else if (roll < cover) {
                        s.set(x, y + 1, z, Mat.SHORT_GRASS);
                    } else if (roll < cover + 0.006) {
                        s.set(x, y + 1, z, Mat.DANDELION);
                    }
                }
            }
        }

        /** An emerald cypress (SR2's FieldsTree01, 02) as near to {@code h} tall as its three shapes come: 7, 8 or 11 blocks. */
        private void cypress(Sculpt s, int x, int y, int z, int h) {
            int face = (int) (hash(33, x, z) * 4);
            TreeShapes.grow(s, TreeShapes.Kind.RF_CYPRESS, h >= 12 ? 1 : h >= 10 ? 0 : 2, face, x, y, z, (lx, lz) -> Mat.RF_CYPRESS_LEAVES);
        }

        /** How far from its trunk a boulder's crown tree reaches (a bonsai's pads, puffs and vines), in blocks. */
        private static final int TREE_REACH = 24;

        /**
         * A pink bonsai (SR2's fieldsTreeBonsai01..03, the larger ones): 6 to 7 high, up to 9 wide, its pads on two or
         * three round limbs, strands of glowing blossom vines under them.
         */
        private void bonsai(Sculpt s, SplittableRandom r, int x, int y, int z) {
            TreeShapes.grow(s, TreeShapes.Kind.RF_BONSAI, r.nextInt(3), r.nextInt(4), x, y, z, (lx, lz) -> Mat.RF_BONSAI_LEAVES);
            // glowing blossom vines under the crowns: one strand in four columns, from the lowest leaf down into the air
            int rr = 10;
            for (int dx = -rr; dx <= rr; dx++) {
                for (int dz = -rr; dz <= rr; dz++) {
                    int vx = x + dx, vz = z + dz;
                    if (hash(31, vx, vz) > 0.25 || !s.inside(vx, 0, vz)) continue;
                    int low = Integer.MIN_VALUE;
                    for (int vy = y + 7; vy >= y + 1; vy--) {
                        if (!s.inside(vx, vy, vz)) continue;
                        if (s.get(vx, vy, vz) == Mat.RF_BONSAI_LEAVES) low = vy;
                        else if (low != Integer.MIN_VALUE) break;
                    }
                    if (low == Integer.MIN_VALUE) continue;
                    int len = 1 + (int) (hash(32, vx, vz) * 3);
                    for (int k = 1; k <= len && s.inside(vx, low - k, vz) && s.get(vx, low - k, vz) == Mat.AIR; k++) {
                        s.set(vx, low - k, vz, k == 1 ? Mat.RF_GLOW_VINE_TOP : Mat.RF_GLOW_VINE);   // droops out of the leaves
                    }
                }
            }
        }
    }

    // ================================================================== Ember Valley

    /**
     * Mesa plateaus cut by a network of meandering canyons with lava rivers, cave chambers breaking out
     * of the canyon walls with lava pools, plains of dark plates split by glowing lava cracks, and
     * stacks of rounded purple boulders. Amber grass, sandstone and terracotta strata, ember cypresses
     * and prickle pear trees.
     * <p>
     * {@link #withLayout} splits it the SR2 way: an amber creek valley in the east (water in the canyons, poppies
     * and sun daisies), a higher teal waterfall-canyon country in the north (pale weathered rock, teal grass,
     * pools, palms and tall amber cypress) and a charred volcanic highland in the west (basalt and ash ground,
     * lava rivers and magma-cracked plates, a volcano cone with a lava crater, twisted ashwood with red
     * spiky crowns).
     */
    public static final class EmberValley extends Field {
        final int base = BASE;
        private java.util.function.DoubleBinaryOperator volcanoFn;
        private double northZ0, northZ1, coneX = Double.NaN, coneZ, coneR;

        EmberValley(long seed) {
            super(seed);
        }

        /**
         * @param volcano 0 on the basin, 1 on the volcanic highland (the biome split)
         * @param northZ0 z where the northern waterfall country starts, {@code northZ1} where it is complete
         * @param coneX the volcano cone's centre; {@code coneR} its footprint radius
         */
        public EmberValley withLayout(java.util.function.DoubleBinaryOperator volcano, double northZ0, double northZ1,
                                      double coneX, double coneZ, double coneR) {
            this.volcanoFn = volcano;
            this.northZ0 = northZ0;
            this.northZ1 = northZ1;
            this.coneX = coneX;
            this.coneZ = coneZ;
            this.coneR = coneR;
            return this;
        }

        /** 1 on the western volcanic highland. */
        double volcano(double x, double z) {
            return volcanoFn == null ? 0 : volcanoFn.applyAsDouble(x, z);
        }

        /** 1 in the northern waterfall-canyon country (basin side only). */
        double north(double x, double z) {
            if (volcanoFn == null) return 0;
            return smoothstep(northZ0, northZ1, z + 150 * n2.fbm(x - 9, z + 31, 160, 2)) * (1 - volcano(x, z));
        }

        double ridge(double x, double z) {
            return Math.abs(n.fbm(x, z, 150, 2));
        }

        double wallT(double x, double z) {
            return smoothstep(0.035, 0.13, ridge(x, z));
        }

        double plateau(double x, double z) {
            double p = base + 12 + 3 * n.fbm(x + 101, z, 80, 2);
            if (volcanoFn == null) return p;
            // the north climbs to high cliffs (world ~y90-106); the volcanic side sits a little higher too
            return p + north(x, z) * (18 + 8 * n2.fbm(x + 3, z - 5, 90, 2)) + volcano(x, z) * 5;
        }

        double plain(double x, double z) {
            double p = smoothstep(0.15, 0.25, n2.fbm(x - 707, z + 211, 170, 1)) * smoothstep(0.9, 1.0, wallT(x, z));
            return volcanoFn == null ? p : p * volcano(x, z);   // magma-cracked plates only on the volcanic side
        }

        double coneDist(double x, double z) {
            return Double.isNaN(coneX) ? Double.POSITIVE_INFINITY : Math.hypot(x - coneX, z - coneZ) + 6 * n.fbm(x, z + 50, 40, 2);
        }

        /** The volcano cone's height (rim around a sunken crater), or -inf off its footprint. */
        double cone(double x, double z) {
            double d = coneDist(x, z);
            if (d >= coneR) return Double.NEGATIVE_INFINITY;
            double t = 1 - d / coneR, rim = coneR * 0.14;
            double h = base + 8 + 50 * tiers(Math.pow(t, 1.15) / Math.pow(1 - 0.14, 1.15));   // stacked rounded lava tiers
            if (d < rim) h -= 12 * (1 - (d / rim) * (d / rim));
            return h;
        }

        /** Three lava channels from the main volcano's crater rim down its flanks. */
        boolean mainLavaFall(double x, double z) {
            double dx = x - coneX, dz = z - coneZ, d = Math.hypot(dx, dz);
            if (d < coneR * 0.12 || d > coneR * 0.9) return false;
            double a = Math.atan2(dz, dx);
            for (int k = 0; k < 3; k++) {
                double ak = k * 2.1 + 0.4 + 0.25 * n2.noise(d / 18.0, k * 3.7);
                double da = Math.abs(Math.IEEEremainder(a - ak, Math.PI * 2)) * d;
                if (da < 1.3 + 0.6 * (d / coneR)) return true;
            }
            return false;
        }

        /** The valley's floor, walls and plateaus, before any crag, cone or cave stands on them. */
        double openGround(double x, double z) {
            double t = wallT(x, z);
            double floor = base - 2 + n.fbm(x, z, 20, 1);
            double h = lerp(floor, plateau(x, z), t);   // route A: smooth canyon walls, no cake-layer terraces
            // rolling hummocks (~2 blocks, 18-block wavelength) break long even slopes into soft swells instead of
            // rings of 1-block contour steps; strongest on the plateau tops, faint on the canyon floors
            h += (0.5 + 1.3 * t) * n2.fbm(x + 600, z - 900, 18, 2);
            // the volcanic plates roll too (they were flat slabs at the plateau height)
            return lerp(h, plateau(x, z) - 1.5 + 2.2 * n2.fbm(x, z, 26, 2), plain(x, z));
        }

        double ground(double x, double z) {
            double h = openGround(x, z);
            if (crags != null) h = crags.apply(x, z, h);
            h = Math.max(h, Math.max(cone(x, z), sideCones(x, z)));
            return vaultSite(x, z, grottoSite(x, z, h));
        }

        // ---- rock mountains, curved ridges, outcrops and sunken bowls (SR2's zoneGorge), see EmberCrags

        private EmberCrags crags;

        /** The rock country laid by {@link #withCrags}, or null; for the tests. */
        EmberCrags crags() {
            return crags;
        }

        /**
         * Lays SR2's rock country over the valley; call after the vault, the caves and the Donut are set.
         *
         * @param keep {x, z, radius} of the buildings and paths whose ground stays as it is
         * @param mountains {x, z, foot radius, height over the plateau}
         * @param ridges {x, z, radius, from, to (radians), half width, height}
         * @param share how much of the height at (x, z) is this zone's own, see {@link EmberCrags.Land#share}
         */
        public EmberValley withCrags(double[][] keep, double[][] mountains, double[][] ridges, java.util.function.DoubleBinaryOperator share) {
            EmberCrags.Land land = new EmberCrags.Land() {
                @Override
                public double plateau(double x, double z) {
                    return EmberValley.this.plateau(x, z);
                }

                @Override
                public double toCanyon(double x, double z, boolean slot) {
                    double f = n.fbm(x, z, 150, 2), gx = n.fbm(x + 3, z, 150, 2) - f, gz = n.fbm(x, z + 3, 150, 2) - f, g = Math.hypot(gx, gz) / 3;
                    return Math.min(80, (Math.abs(f) - (slot ? 0.05 : 0.085)) / Math.max(g, 1e-4));
                }

                @Override
                public double room(double x, double z) {
                    double d = Math.min(200, coneDist(x, z) - coneR - 6);
                    if (volcano(x, z) > 0.4) {
                        int gx = Math.floorDiv((int) Math.floor(x), CONE_CELL), gz = Math.floorDiv((int) Math.floor(z), CONE_CELL);
                        for (int cx = gx - 1; cx <= gx + 1; cx++) for (int cz = gz - 1; cz <= gz + 1; cz++) {
                            Cone c = sideCone(cx, cz);
                            if (c != null) d = Math.min(d, Math.hypot(x - c.x, z - c.z) - c.r - 5);
                        }
                    }
                    for (double[] k : keep) d = Math.min(d, Math.hypot(x - k[0], z - k[1]) - k[2]);
                    if (!Double.isNaN(donutX)) d = Math.min(d, Math.hypot(x - donutX, z - donutZ) - 36);
                    for (Grotto g : grottos) d = Math.min(d, Math.hypot(x - g.cx, z - g.cz) - GROTTO_R - GROTTO_APRON);
                    if (!Double.isNaN(vaultX)) d = Math.min(d, Math.max(Math.abs(x - vaultX) - 62, Math.max(-102 - (z - vaultZ), z - vaultZ - 58)));
                    return d;
                }

                @Override
                public double share(double x, double z) {
                    return share.applyAsDouble(x, z);
                }
            };
            java.util.List<EmberCrags.Mountain> ms = new java.util.ArrayList<>();
            for (double[] m : mountains) ms.add(new EmberCrags.Mountain(m[0], m[1], m[2], m[3]));
            java.util.List<EmberCrags.Ridge> rs = new java.util.ArrayList<>();
            for (double[] g : ridges) rs.add(new EmberCrags.Ridge(g[0], g[1], g[2], g[3], g[4], g[5], g[6]));
            crags = new EmberCrags(seed, land, ms, rs, HEIGHT - 6);
            return this;
        }

        /** What a whole column shares, worked out once for it: its slabs, and the fields that say which country it lies in. */
        private final class Here extends EmberCrags.Column {
            private int atX = Integer.MIN_VALUE, atZ;
            double plateau, volcano, north, ridge;

            Here at(int x, int z) {
                if (atX == x && atZ == z) return this;
                atX = x;
                atZ = z;
                plateau = EmberValley.this.plateau(x, z);
                volcano = EmberValley.this.volcano(x, z);
                north = EmberValley.this.north(x, z);
                ridge = EmberValley.this.ridge(x, z);
                if (crags != null) crags.column(this, x, z, EmberValley.this::openGround);
                return this;
            }
        }

        /**
         * The rock of one slab: every layer has one plain colour. SR2's crags are a grey lavender by day (the walls at 0:23:15
         * and 0:23:50 of the walkthrough average 113, 107, 115), which is the boulder rock; the lowest layers keep the valley's
         * orange clay, so that a mountain grows out of the canyon's own bands.
         */
        private Mat slabRock(EmberCrags.Slab s, Sculpt.Cell c, Here here) {
            int thick = EmberCrags.layer(s), k = ((int) s.top() - c.y) / thick;
            double mid = s.top() - (k + 0.5) * thick - here.plateau + (s.tone() - 2.5) * 1.6;   // the layer's height over the land
            if (here.volcano > 0.5) return mid > 26 || k == 0 ? Mat.TUFF : Mat.BASALT;   // charred rock
            if (here.north > 0.5) return mid < 6 ? Mat.EV_ORANGE : mid < 20 ? Mat.EV_YELLOW : Mat.SMOOTH_SANDSTONE;
            return mid < 3 ? Mat.EV_ORANGE : Mat.EV_BOULDER;
        }

        // ---- the volcanic highland's side cones (reshape): rounded, stacked blackstone cones with lava channels

        /** One side cone: centre, footprint radius, height over the plateau, and the angle of its lava channel. */
        record Cone(double x, double z, double r, double h, double lavaA) {}

        private static final int CONE_CELL = 150;

        /** The side cone in grid cell (cx, cz), or null: about half the volcanic cells hold one. */
        Cone sideCone(int cx, int cz) {
            if (volcanoFn == null) return null;
            SplittableRandom r = new SplittableRandom(seed * 0x9E3779B97F4A7C15L ^ cx * 0x7F4A7C15L ^ cz * 0x2545F491L ^ 0xC0E5L);
            if (r.nextDouble() > 0.55) return null;
            double x = (cx + range(r, 0.25, 0.75)) * CONE_CELL, z = (cz + range(r, 0.25, 0.75)) * CONE_CELL;
            double rad = range(r, 28, 42), h = range(r, 16, 26), a = r.nextDouble() * Math.PI * 2;
            if (volcano(x, z) < 0.85 || coneDist(x, z) < coneR + rad + 20 || nearGrotto(x, z, rad + 30)) return null;
            if (Math.hypot(x + 1784, z + 696) < rad + 50) return null;   // the labyrinth gate keeps its own ground
            return new Cone(x, z, rad, h, a);
        }

        /**
         * Rounded layered profile of a volcanic cone, 0 at the foot (t = 0) to 1 at the rim (t = 1): three tiers, each
         * rising steeply and rounding over into a convex shoulder (pow 0.55), so the cone reads as stacked rounded
         * lava flows rather than a smooth spike or cut steps.
         */
        static double tiers(double t) {
            double v = Math.max(0, Math.min(1, t)) * 3;
            int k = (int) Math.min(2, Math.floor(v));
            return (k + Math.pow(v - k, 0.55)) / 3;
        }

        /** Height of the side cones at (x, z), or -inf off all of them. */
        double sideCones(double x, double z) {
            if (volcanoFn == null || volcano(x, z) < 0.5) return Double.NEGATIVE_INFINITY;
            int gx = Math.floorDiv((int) Math.floor(x), CONE_CELL), gz = Math.floorDiv((int) Math.floor(z), CONE_CELL);
            double best = Double.NEGATIVE_INFINITY;
            for (int cx = gx - 1; cx <= gx + 1; cx++) {
                for (int cz = gz - 1; cz <= gz + 1; cz++) {
                    Cone c = sideCone(cx, cz);
                    if (c == null) continue;
                    double d = Math.hypot(x - c.x, z - c.z) + 4 * n.fbm(x - 31, z + 17, 30, 2);
                    if (d >= c.r) continue;
                    double t = 1 - d / c.r, rimT = 0.16;
                    double h = plateau(c.x, c.z) - 2 + c.h * tiers(t / (1 - rimT));
                    if (t > 1 - rimT) h = plateau(c.x, c.z) - 2 + c.h - 5 * smoothstep(1 - rimT, 1, t);   // the crater
                    best = Math.max(best, h);
                }
            }
            return best;
        }

        /** Distance from (x, z) to the nearest side cone's lava channel (a radial line from its crater). */
        double lavaChannel(double x, double z) {
            if (volcanoFn == null || volcano(x, z) < 0.5) return Double.POSITIVE_INFINITY;
            int gx = Math.floorDiv((int) Math.floor(x), CONE_CELL), gz = Math.floorDiv((int) Math.floor(z), CONE_CELL);
            double best = Double.POSITIVE_INFINITY;
            for (int cx = gx - 1; cx <= gx + 1; cx++) {
                for (int cz = gz - 1; cz <= gz + 1; cz++) {
                    Cone c = sideCone(cx, cz);
                    if (c == null) continue;
                    double ux = Math.cos(c.lavaA), uz = Math.sin(c.lavaA);
                    double px = x - c.x, pz = z - c.z, along = px * ux + pz * uz;
                    if (along < c.r * 0.1 || along > c.r * 0.95) continue;
                    double side = Math.abs(px * uz - pz * ux) - 1.6 * n2.noise(along / 6.0, 3.3 + c.lavaA);
                    best = Math.min(best, side);
                }
            }
            return best;
        }

        // ---- the two big caves (reshape): the Rock Gordo's geyser cavern (basin) and the Batty lava cave (volcanic)

        /** Massif footprint radius and peak over the cave floor; cavern radius, flat stage radius, roof height; apron width. */
        // snug rooms (SR2's Gordo caves are barely bigger than their Gordo and pieces), not halls
        // (the rock cavern is bigger: its three Boom statues, 3.3 times life size, stand round the back door, one of them over it)
        static final double ROCK_CAVE_R = 15, ROCK_ROOF = 16;
        static final double GROTTO_R = 36, GROTTO_PEAK = 31, GROTTO_CAVE_R = 10.5, GROTTO_STAGE_R = 6.5, GROTTO_ROOF = 11, GROTTO_APRON = 20;

        /**
         * A story cave room (16 x 16 template, corner on the jigsaw pivot, floor block at local {@code floor}, turned
         * {@code rot} quarter turns) that the kit raises into a rounded rock massif and hollows into a natural cavern
         * 33 wide and up to 21 tall. Kind 0 (rock cavern): purple boulder rock, a skylight shaft over the geyser.
         * Kind 1 (lava cave): ash and basalt, lava pools around the floor. A wide arch tunnel runs south to an apron at
         * floor level (where the Gordo shortcut pad is built, 26 south of the chunk centre).
         */
        final class Grotto {
            final double px, pz, cx, cz;
            final int floor, rot, kind;
            /** The cavern's radius and the height of its roof. */
            final double caveR, roof;
            /**
             * Minimum corner (block x, z) of the square the turned 16 x 16 template covers: the room's processor list
             * undoes the turn (mcslime:fixed_facing), so template (tx, tz) lands at (mx + tx, mz + tz) and its z+ is
             * world south whichever way the jigsaw turned it.
             */
            final int mx, mz;
            /** Distance north of the back door where its passage comes out of the massif (lazy). */
            private volatile double exit = Double.NaN;

            Grotto(double px, double pz, int floor, int rot, int kind) {
                this.px = px;
                this.pz = pz;
                this.floor = floor;
                this.rot = rot & 3;
                this.kind = kind;
                caveR = kind == 0 ? ROCK_CAVE_R : GROTTO_CAVE_R;
                roof = kind == 0 ? ROCK_ROOF : GROTTO_ROOF;
                mx = (int) Math.floor(px) - (this.rot == 1 || this.rot == 2 ? 15 : 0);
                mz = (int) Math.floor(pz) - (this.rot >= 2 ? 15 : 0);
                double[] c = world(8, 8);
                cx = c[0];
                cz = c[1];
            }

            /** World (x, z) of a template point (continuous; the template is never turned, see {@link #mx}). */
            double[] world(double tx, double tz) {
                return new double[]{mx + tx, mz + tz};
            }

            /** Block x of the back door's centre and block z of its plane (template x 8, z {@link #GROTTO_DOOR_TZ}). */
            int doorX() {
                return mx + 8;
            }

            int doorZ() {
                return mz + GROTTO_DOOR_TZ;
            }

            /** How far north of the door its passage runs before it comes out where the ground is down near the floor. */
            double exit() {
                double e = exit;
                if (Double.isNaN(e)) {
                    e = GROTTO_R + GROTTO_APRON;
                    for (int a = 4; a < GROTTO_R + GROTTO_APRON; a++) {
                        if (ground(doorX() + 0.5, doorZ() - a + 0.5) <= floor + 2.5) {
                            e = a;
                            break;
                        }
                    }
                    exit = e;
                }
                return e;
            }
        }

        /**
         * The back door of a cave room (template z 0): a 5 x 5 plort door in a flat rock face across the cavern's
         * north side, a short vestibule in front of it and a passage behind it north out of the massif, so the cave
         * has a second way out that only the door opens (SR2: the Rock Gordo cave's triple Boom door and the Batty
         * shortcut). Everything else north of the door's plane stays rock, so nobody walks round the door.
         */
        static final int GROTTO_DOOR_TZ = 0;

        private final java.util.List<Grotto> grottos = new java.util.ArrayList<>();

        /** Adds a story cave room the kit raises into a massif and hollows (see {@link Grotto}). */
        public EmberValley withGrotto(double pivotX, double pivotZ, int floor, int rotation, int kind) {
            grottos.add(new Grotto(pivotX, pivotZ, floor, rotation, kind));
            return this;
        }

        /** World (x, z) of the cave room centres and their floor block's local y, kind order (capture stages). */
        public java.util.List<double[]> grottoCentres() {
            java.util.List<double[]> out = new java.util.ArrayList<>();
            for (Grotto g : grottos) out.add(new double[]{g.cx, g.cz, g.floor, g.kind});
            return out;
        }

        boolean nearGrotto(double x, double z, double dist) {
            for (Grotto g : grottos) if (Math.hypot(x - g.cx, z - g.cz) < dist) return true;
            return false;
        }

        /** The massif over a cave room and its apron, blended into the kit ground {@code kit}. */
        double grottoSite(double x, double z, double kit) {
            for (Grotto g : grottos) {
                double d = Math.hypot(x - g.cx, z - g.cz);
                if (d > GROTTO_R + GROTTO_APRON + 8) continue;
                double apron = g.floor + 1 + 1.3 * n2.fbm(x + 11, z - 7, 14, 2);
                double h = lerp(apron, kit, smoothstep(GROTTO_R * 0.75, GROTTO_R + GROTTO_APRON, d + 5 * n2.noise(x / 23.0, z / 23.0 + 1.7)));
                double e = Math.max(0, d + 4 * n.noise(x / 19.0, z / 19.0 + 5.1)) / GROTTO_R;
                if (e < 1) {
                    double prof = Math.pow(1 - Math.pow(e, 1.7), 1.25);   // a rounded dome, no flat top
                    double lump = 3.5 * n.fbm(x + 77, z - 31, 12, 2) + 4 * Math.exp(-sq(Math.hypot(x - g.cx + 11, z - g.cz - 8) / 7.0));
                    h = Math.max(h, g.floor + 1 + prof * (GROTTO_PEAK + lump));
                }
                return h;
            }
            return kit;
        }

        /** The air (or lava) a cave room's massif is hollowed into, or null; {@code y} is local. */
        Mat grottoVolume(int x, int y, int z) {
            for (Grotto g : grottos) {
                double wx = x + 0.5, wz = z + 0.5, dx = wx - g.cx, dz = wz - g.cz;
                if (dx * dx + dz * dz > sq(GROTTO_R + GROTTO_APRON + 8)) continue;
                int ly = y - g.floor;
                Boolean door = grottoBackDoor(g, x, z, ly);
                if (door != null) return door ? Mat.AIR : null;
                if (g.kind == 1 && ly == 0 && grottoLavaPool(g, wx, wz, dx, dz)) return Mat.LAVA;
                if (ly < 1) return null;
                return grottoCavern(g, wx, wz, dx, dz, ly) || grottoTunnel(g, wx, wz, dx, dz, ly) || grottoShaft(g, wx, wz, ly) ? Mat.AIR : null;
            }
            return null;
        }

        private double grottoE(Grotto g, double wx, double wz, double dx, double dz, int ly) {
            double warpX = 3.2 * n2.noise(wx / 17.0, wz / 17.0 + 3.3), warpZ = 3.2 * n2.noise(wx / 17.0 + 8.1, wz / 17.0);
            return Math.hypot(dx + warpX, dz + warpZ) / g.caveR + 0.10 * n.noise(wx / 9.0, ly / 6.0, wz / 9.0)
                    + 2.0 * caveRough(wx, ly, wz) / g.caveR;   // broken rock, not a smooth bowl
        }

        /** A domed cavern (vanilla "cheese" style): flat stage under the room's pieces, rubble slopes to the walls, stalactites. */
        private boolean grottoCavern(Grotto g, double wx, double wz, double dx, double dz, int ly) {
            double e = grottoE(g, wx, wz, dx, dz, ly);
            boolean statues = g.kind == 0 && Math.abs(dx - 0.5) <= 7.5 && dz <= -2;   // round the back door, where the Boom statues stand
            boolean stage = statues || Math.hypot(dx, dz) <= (g.kind == 0 ? GROTTO_STAGE_R + 2 : GROTTO_STAGE_R);
            if (e >= 1 && !stage) return false;
            double rubble = stage ? 0 : Math.max(0, e - 0.78) * 26 + 1.3 * Math.max(0, n.noise(wx / 3.0, 5.5, wz / 3.0)) * smoothstep(0.78, 0.92, e);
            if (ly < Math.floor(1 + rubble)) return false;
            double ee = Math.min(1, e);
            double roof = 1 + (g.roof - 1) * Math.sqrt(Math.max(0, 1 - ee * ee)) + 1.8 * n2.noise(wx / 6.0, wz / 6.0)
                    - 1.7 * caveRough(wx, ly + 40, wz);
            double drip = n.noise(wx / 2.4, 1.7 + g.kind, wz / 2.4);       // stalactites (rock) / lava drips (lava)
            if (drip > 0.45) roof -= Math.min(5, (drip - 0.45) * 15);
            if (stage) roof = Math.max(roof, 6);                          // headroom over the room's pieces and Gordo
            if (statues) roof = Math.max(roof, Math.abs(dx - 0.5) <= 3 ? 12.6 : 8.6 + 0.8 * n.noise(wx / 3.0, 8.2, wz / 3.0));   // and over their heads
            return ly + 0.5 < Math.min(roof, g.roof + 1.5);
        }

        /**
         * The back door's say over a cell ({@code ly} over the cave floor): true for air (the door's 5 x 5 opening,
         * its vestibule, the passage behind it), false for rock (the face round the door, everything else north of
         * it), null where the cavern decides.
         */
        private Boolean grottoBackDoor(Grotto g, int x, int z, int ly) {
            int bx = x - g.doorX(), bz = z - g.doorZ();
            if (bz >= 1) {
                if (bz > 3 || Math.abs(bx) > 3 || ly < 0 || ly > 6) return null;
                return ly >= 1;   // the vestibule in front of the door (solid floor, no lava)
            }
            if (ly < 1) return false;
            if (bz == 0) return Math.abs(bx) <= 2 && ly <= 5;   // the door's opening in the face
            double a = -bz;
            if (a > g.exit() + 2) return false;
            if (a <= 2) return Math.abs(bx) <= 2 && ly <= 5 || doorThroat(bx, ly, a, x, z);   // door-sized right behind it, ragged
            double off = 1.6 * n2.noise(a / 7.0, 2.9 + g.kind) * smoothstep(3, 9, a);
            double half = 2.5 + 0.9 * smoothstep(2, 6, a) + 0.5 * n.noise(a / 4.0, 6.1);
            double top = 5.5 + 1.2 * smoothstep(2, 6, a) + 0.6 * n.noise(a / 5.0, 3.3);
            double u = (bx - off) / half, v = (ly + 0.5) / top;
            return u * u + v * v * v * v + 0.25 * caveRough(x + 0.5, ly, z + 0.5) < 1;
        }

        /** The way in: a wide arch tunnel south from the stage out to the apron (9 wide, 7 tall at the mouth). */
        private boolean grottoTunnel(Grotto g, double wx, double wz, double dx, double dz, int ly) {
            double a = dz, side = dx;   // south (+z)
            if (a < GROTTO_STAGE_R - 3 || a > GROTTO_R + 8) return false;
            double cxo = 2.5 * n2.noise(a / 7.0, 4.1 + g.kind) * smoothstep(GROTTO_STAGE_R, GROTTO_STAGE_R + 6, a) * smoothstep(GROTTO_R + 4, GROTTO_R - 6, a);
            double cy = 2.8 + 0.8 * n.noise(a / 6.0, 7.3);
            double rh = 3.0 + 1.2 * (0.5 + 0.5 * n2.noise(a / 4.0, 1.7));
            double rv = 4.8 + 0.8 * n.noise(a / 5.0, 9.9);
            double u = (side - cxo) / rh, v = (ly + 0.5 - cy) / rv;
            return u * u + v * v + 0.3 * n.noise(wx / 4.0, ly / 3.0, wz / 4.0) + 0.32 * caveRough(wx, ly, wz) < 1;
        }

        /** Rock cavern only: a ragged skylight shaft over the geyser (the template's centre), flaring toward the top. */
        private boolean grottoShaft(Grotto g, double wx, double wz, int ly) {
            if (g.kind != 0 || ly < 6) return false;
            double ox = 0.9 * n2.noise(ly / 5.0, 3.3), oz = 0.9 * n2.noise(ly / 5.0, 8.8);
            double rad = 2.7 + 0.6 * n.noise(wx / 3.0, ly / 3.0, wz / 3.0) + 0.14 * Math.max(0, ly - 16) - 0.7 * caveRough(wx, ly, wz);
            return Math.hypot(wx - g.cx - ox, wz - g.cz - oz) < rad;
        }

        /** Lava cave only: pools in the cavern floor outside the stage, kept clear of the tunnel. */
        private boolean grottoLavaPool(Grotto g, double wx, double wz, double dx, double dz) {
            double r = Math.hypot(dx, dz);
            if (r < GROTTO_STAGE_R + 0.5 || (dz > 0 && Math.abs(dx) < 4)) return false;
            double e = grottoE(g, wx, wz, dx, dz, 1);
            return e < 0.88 && n.noise(wx / 6.0, 2.2, wz / 6.0) > -0.25;
        }

        /** Rock of a cave room's massif: banded purple boulder rock (rock cavern) or ash and basalt (lava cave). */
        Mat grottoRock(Grotto g, Sculpt.Cell c) {
            return g.kind == 0 ? band(n, c, 3, Mat.EV_BOULDER, Mat.EV_BOULDER_DARK, Mat.EV_BOULDER, Mat.EV_ORANGE, Mat.EV_BOULDER)
                    : band(n, c, 3, Mat.BASALT, Mat.BLACKSTONE, Mat.TUFF, Mat.BASALT);
        }

        Grotto grottoAt(double x, double z, double dist) {
            for (Grotto g : grottos) if (Math.hypot(x - g.cx, z - g.cz) < dist) return g;
            return null;
        }

        // ---- The Donut (reshape): a giant hollow stone ring standing in the amber valley

        private double donutX = Double.NaN, donutZ, donutYaw;

        /** Stands the Donut, a vertical stone ring (major radius 15, tube 5) half sunk in the ground at (x, z). */
        public EmberValley withDonut(double x, double z, double yaw) {
            donutX = x;
            donutZ = z;
            donutYaw = yaw;
            return this;
        }

        boolean nearDonut(double x, double z, double dist) {
            return !Double.isNaN(donutX) && Math.hypot(x - donutX, z - donutZ) < dist;
        }

        // ---- the waterfall vault cliff (route A M2, blueprint 1.1-4)

        /** Mesa half-sizes around the vault pivot; its north face is where the cave mouth opens. */
        static final int VAULT_FACE = 28, CURTAIN_W = 7, SPRING_BACK = 3;
        /** Jump platform: its centre this far north of the face, its top this far below the mouth floor. */
        static final int PLATFORM_OUT = 16, PLATFORM_DROP = 16;

        private double vaultX = Double.NaN, vaultZ;
        private int vaultFloor;

        /**
         * Raises the cliff of the three-statue vault ({@code ev_waterfall_vault}), whose 18x18 room the world places
         * at a fixed height with its corner on the pivot ({@code pivotX}, {@code pivotZ}) and its floor block at local
         * {@code floor}, turned any of four ways. The room's own box walls are ignored (processor list
         * {@code mcslime:ev_waterfall_vault}): the kit carves a natural cavern around the pivot that holds the room's
         * statues, door and portal whichever way it turned, reached by a winding tunnel from a 7 wide, 7 tall arch in
         * the mesa's north face; a 7 wide spring three blocks back from the lip whose water falls as a curtain in front of the
         * mouth into a plunge pool, and a jump platform 16 out from the face, 16 below the mouth: too high for the
         * plain jetpack (12), easy with the Refinery booster (24).
         */
        public EmberValley withVault(double pivotX, double pivotZ, int floor) {
            this.vaultX = pivotX;
            this.vaultZ = pivotZ;
            this.vaultFloor = floor;
            return this;
        }

        /** True within the vault cliff's footprint (mesa, bowl, pool and platform), where the kit's own canyons, caves, boulders, trees and springs stay out. */
        boolean nearVault(double x, double z) {
            if (Double.isNaN(vaultX)) return false;
            double dx = x - vaultX, dz = z - vaultZ;
            return Math.abs(dx) < 60 && dz > -100 && dz < 56;
        }

        /** Mesa norm: at most 1 on the mesa top; its north face runs straight for 14 either side of the mouth. */
        private double mesaNorm(double dx, double dz) {
            return Math.pow(Math.pow(Math.abs(dx) / 31.0, 4) + Math.pow(Math.abs(dz - 1) / 29.5, 4), 0.25);
        }

        /** 1 on the sheer stretch of the north face around the mouth, 0 elsewhere. */
        private double sheer(double dx, double dz) {
            return smoothstep(14, 8, Math.abs(dx)) * smoothstep(-VAULT_FACE + 14, -VAULT_FACE + 6, dz);
        }

        /** Mesa top block: a few layers of rock over the cavern's roof ({@link #VAULT_ROOF}). */
        int vaultMesaTop() {
            return vaultFloor + 20;
        }

        /** Bowl / plunge-pool top block in front of the face. */
        int vaultBowlTop() {
            return vaultFloor - PLATFORM_DROP - 2;
        }

        /** Jump platform's top block. */
        int vaultPlatformTop() {
            return vaultFloor - PLATFORM_DROP;
        }

        double vaultSite(double x, double z, double kit) {
            if (!nearVault(x, z)) return kit;
            double dx = x - vaultX, dz = z - vaultZ;
            double bd = Math.hypot(dx, (dz + VAULT_FACE + 12) * 0.9);
            double bowl = lerp(vaultBowlTop() + 1, kit, smoothstep(18, 44, bd));
            double sh = sheer(dx, dz);
            double m = mesaNorm(dx, dz) + 0.07 * n2.fbm(x + 5, z - 9, 18, 2) * (1 - sh);
            // the top rolls away from the lip (a low dome and soft swells, never under the roof's two layers), and
            // off the sheer face it eases down into the land in a broad slope instead of stopping at a square edge
            // (it stood as a flat slab with right-angled edges over the slopes)
            double crown = vaultMesaTop() + 1 + (1 - sh) * (2.8 * Math.max(0, 1 - m * m) + 1.6 * Math.max(0, n.fbm(x - 41, z + 17, 16, 2)));
            if (m <= 1) return crown;
            double w = 0.7 * (1 - sh);
            if (w < 1e-3) return bowl;
            return lerp(crown, bowl, smoothstep(1, 1 + w, m));
        }

        private boolean inPool(int dx, int dz) {
            double ex = dx / 10.0, ez = (dz + VAULT_FACE + 7) / 6.5;
            return dz <= -VAULT_FACE - 1 && ex * ex + ez * ez <= 1;
        }

        /** Cavern radius around the pivot: SR2's round chamber, a seal 12 across inside a C-shaped wall 10 to 13 out, with a way round behind it. */
        static final double CAVERN_R = 17;
        /** Radius of the flat, open floor around the pivot (the seal's middle), where the room's pieces stand. */
        static final double STAGE_R = 14.5;
        /** The highest open level over the cavern's floor. */
        static final int VAULT_ROOF = 15;

        @Override
        public boolean feedsFall(int x, int y, int z) {
            return !Double.isNaN(vaultX) && y == vaultMesaTop() && Math.abs(Math.round(x - vaultX)) <= CURTAIN_W / 2
                    && Math.round(z - vaultZ) == -VAULT_FACE + SPRING_BACK;
        }

        /** The vault spring and the channel its water runs along to the lip. */
        private boolean inSpringChannel(int x, int z) {
            long dx = Math.round(x - vaultX), dz = Math.round(z - vaultZ);
            return Math.abs(dx) <= CURTAIN_W / 2 && dz >= -VAULT_FACE && dz <= -VAULT_FACE + SPRING_BACK;
        }

        /**
         * What the vault cliff hollows out of solid rock: the cave (mouth, tunnel and cavern), the spring and the pool.
         * The room's floor block stays flat rock (statues and portal stand on it) and two layers of roof stay under
         * the mesa top.
         */
        Mat vaultVolume(int x, int y, int z) {
            int dx = (int) Math.round(x - vaultX), dz = (int) Math.round(z - vaultZ), f = vaultFloor;
            if (y == vaultMesaTop() && Math.abs(dx) <= CURTAIN_W / 2) {
                if (dz >= -VAULT_FACE && dz < -VAULT_FACE + SPRING_BACK) return Mat.AIR;   // the channel to the lip
                if (dz == -VAULT_FACE + SPRING_BACK) return Mat.WATER;                    // the spring
            }
            if (y > vaultBowlTop() - 4 && y <= vaultBowlTop() && inPool(dx, dz)) return Mat.WATER;
            if (y <= f || y > f + VAULT_ROOF) return null;
            return vaultTunnel(dx, y - f, dz) || vaultCavern(dx, y - f, dz) ? Mat.AIR : null;
        }

        /**
         * The way in, carved like vanilla's old worm carver: an arch-section tube whose centre line and radius wander
         * along its length. At the face it is a clean natural arch (7 wide at the floor, 3 at the top, 7 tall) behind the curtain;
         * the deeper it runs the more its walls are roughened by 3D noise. {@code ly} is the height above the floor block.
         */
        boolean vaultTunnel(int dx, int ly, int dz) {
            int face = -VAULT_FACE;
            if (dz < face - 3 || dz > face + 23) return false;   // runs on until it opens into the cavern
            double t = smoothstep(face + 1, face + 7, dz);               // 0 at the mouth, 1 inside
            double cx = t * 3.0 * n2.noise(dz / 6.0, 4.1);               // the centre line wanders sideways ...
            double cy = 2.5 + t * 1.0 * n.noise(dz / 6.0, 7.3);          // ... and up and down
            double rh = 3.6 + t * 2.4 * (0.5 + 0.5 * n2.noise(dz / 4.0, 1.7));   // and swells and pinches
            double rv = 5.5 + t * 1.0 * n.noise(dz / 5.0, 9.9);
            double u = (dx - cx) / rh, v = (ly + 0.5 - cy) / rv;          // an ellipse whose lower part the floor cuts off: an arch
            double d = u * u + v * v + t * 0.5 * n.noise((vaultX + dx) / 4.0, ly / 3.0, (vaultZ + dz) / 4.0)
                    + t * 0.32 * caveRough(vaultX + dx, ly, vaultZ + dz);   // the arch at the face stays clean
            return d < 1;
        }

        /**
         * The vault itself, carved like vanilla's "cheese" noise caves: a domed cavern around the pivot whose outline
         * is a warped ellipse bent by 3D noise, a floor that is flat where the room's pieces stand and rises in rubble
         * slopes toward the walls, a lumpy roof and stalactites hanging from it.
         */
        boolean vaultCavern(int dx, int ly, int dz) {
            if (dz < -VAULT_FACE + 4) return false;                      // keep the north face whole around the mouth
            double wx = vaultX + dx, wz = vaultZ + dz;
            double warpX = 3.0 * n2.noise(wx / 17.0, wz / 17.0 + 3.3), warpZ = 3.0 * n2.noise(wx / 17.0 + 8.1, wz / 17.0);
            double r = dz < 0 ? CAVERN_R - 2 : CAVERN_R;                  // a little shallower toward the face
            double e = Math.hypot(dx + warpX, dz + warpZ) / r + 0.10 * n.noise(wx / 9.0, ly / 5.0, wz / 9.0) + 1.8 * caveRough(wx, ly, wz) / r;
            boolean stage = Math.hypot(dx, dz) <= STAGE_R;               // where the room's pieces may stand: always open
            if (e >= 1 && !stage) return false;
            double rubble = stage ? 0 : Math.max(0, e - 0.80) * 24 + 1.2 * Math.max(0, n.noise(wx / 3.0, 5.5, wz / 3.0)) * smoothstep(0.8, 0.92, e);
            if (ly < Math.floor(1 + rubble)) return false;
            double roof = 1 + 12.5 * Math.sqrt(Math.max(0, 1 - Math.min(1, e) * Math.min(1, e))) + 1.4 * n2.noise(wx / 6.0, wz / 6.0)
                    - 1.4 * caveRough(wx, ly + 40, wz);
            double drip = n.noise(wx / 2.2, 1.7, wz / 2.2);              // stalactites: thin bumps hanging from the roof
            if (drip > 0.45) roof -= Math.min(4.5, (drip - 0.45) * 14);
            if (stage) roof = Math.max(roof, 9.5);                        // headroom over the ring wall, the statues and the Gordo
            return ly + 0.5 < Math.min(roof, VAULT_ROOF - 0.5);
        }

        @Override
        boolean isFocus(int x, int z) {
            return ridge(x, z) < 0.012 && plain(x + 40, z + 40) + plain(x - 40, z - 40) > 0.5;
        }

        Mat strata(Sculpt.Cell c) {
            if (volcanoFn != null) {
                double v = volcano(c.x, c.z);
                if (v > 0.5) return band(n, c, 3, Mat.BASALT, Mat.BLACKSTONE, Mat.TUFF, Mat.BASALT, Mat.BLACKSTONE);
                // warm sandstone with amber seams (the purple tuff stripes made the vault mesa read as a striped can)
                if (north(c.x, c.z) > 0.5) return band(n, c, 6, Mat.SMOOTH_SANDSTONE, Mat.EV_YELLOW, Mat.SMOOTH_SANDSTONE, Mat.CALCITE, Mat.EV_ORANGE);
            }
            return band(n, c, 3.5, Mat.EV_ORANGE, Mat.SMOOTH_SANDSTONE, Mat.EV_TERRACOTTA,
                    Mat.EV_ORANGE, Mat.EV_RED, Mat.EV_YELLOW, Mat.SMOOTH_SANDSTONE);
        }

        @Override
        Sculpt prepare(int x0, int z0, int x1, int z1, Sculpt.Feather feather) {
            Sculpt s = new Sculpt(x0, z0, x1, z1, HEIGHT, -1, seed).feather(feather);
            Here rocks = new Here();   // the sculptor goes through one column at a time
            s.ground(this::ground, c -> {
                if (crags != null) {
                    rocks.at(c.x, c.z);
                    if (c.y > rocks.base - 3 && c.y < rocks.top && (c.depth > 1 || c.slope > 1.4 || c.y < rocks.top - 3)) {
                        EmberCrags.Slab slab = crags.rockAt(rocks, c.y);
                        if (slab != null) return slabRock(slab, c, rocks);
                    }
                }
                Grotto gr = grottoAt(c.x, c.z, GROTTO_R + 2);
                if (gr != null) {
                    if (c.depth > 0 || c.y < Math.floor(ground(c.x, c.z)) - 1) return grottoRock(gr, c);   // walls and cave floor
                    if (gr.kind == 1) return c.slope > 1.3 ? grottoRock(gr, c) : Mat.BASALT;
                    return c.slope > 1.5 ? grottoRock(gr, c) : Mat.EMBER_GRASS;
                }
                if (nearVault(c.x, c.z)) {
                    if (inSpringChannel(c.x, c.z) && c.y <= vaultMesaTop() && c.y > vaultMesaTop() - 3) return Mat.SMOOTH_SANDSTONE;   // no soil under the spring: a crop growing in it holds the water back
                    boolean inMesa = mesaNorm(c.x - vaultX, c.z - vaultZ) <= 1.02;
                    if (c.y < vaultMesaTop() - 2 && c.y > vaultBowlTop() && (inMesa || c.depth > 0)) return strata(c);   // cliff rock, tunnel and hub
                    if (c.y <= vaultBowlTop() && inPool((int) Math.round(c.x - vaultX), (int) Math.round(c.z - vaultZ))) return Mat.SMOOTH_SANDSTONE;
                }
                if (plain(c.x, c.z) > 0.5 && c.depth <= 1) {
                    if (Noise.voronoiEdge(seed, c.x, c.z, 7) < 0.85) return Mat.MAGMA;
                    // one stone over a whole plate between the cracks, not two mixed block by block
                    return c.depth == 0 && Noise.voronoiCell(seed, c.x, c.z, 7) >= 0.3 ? Mat.POLISHED_BLACKSTONE : Mat.BLACKSTONE;
                }
                if (volcanoFn != null && volcano(c.x, c.z) > 0.5) {
                    // charred basalt and dark ash ground
                    if (c.depth == 0) {
                        if (c.slope > 1.4) return strata(c);
                        double a = n2.fbm(c.x + 13, c.z, 48, 2);
                        return a > 0.3 ? Mat.BASALT : a > -0.25 ? Mat.TUFF : Mat.BLACKSTONE;
                    }
                    return c.depth <= 2 ? Mat.TUFF : strata(c);
                }
                if (c.depth == 0) {
                    if (c.slope > 1.4) return strata(c);
                    if (volcanoFn != null && north(c.x, c.z) > 0.5 && (n2.fbm(c.x, c.z, 60, 2) > -0.05 || ridge(c.x, c.z) < 0.07)) return Mat.TEAL_GRASS;
                    return Mat.EMBER_GRASS;
                }
                if (c.depth <= 2) return Mat.COARSE_DIRT;
                return strata(c);
            });
            // canyon rivers: lava on the volcanic side, creeks and pools elsewhere; caverns inside the plateaus
            s.volume((x, y, z, g) -> {
                if (nearVault(x, z)) return vaultVolume(x, y, z);
                if (nearGrotto(x, z, GROTTO_R + GROTTO_APRON + 8)) return grottoVolume(x, y, z);
                rocks.at(x, z);
                if (crags != null && crags.open(rocks, y)) return Mat.AIR;
                // lava channels down the side cones (lava sources the whole way, so the fall reaches the foot)
                if (y >= Math.floor(g) - 1 && lavaChannel(x + 0.5, z + 0.5) < 1.1) return Mat.LAVA;
                double rdg = rocks.ridge;
                boolean hot = volcanoFn == null || rocks.volcano > 0.5;
                double width = hot ? 0.022 : rocks.north > 0.5 ? 0.04 : 0.026;
                // (only the ground's own top blocks: a stone bridge over the river stays stone)
                if (rdg < width && y >= Math.floor(g) - 2 && (crags == null || y <= g) && coneDist(x, z) > coneR && !nearDonut(x, z, 26)) return hot ? Mat.LAVA : Mat.WATER;
                if (crags != null && y >= Math.floor(g) - 2 && crags.pond(x + 0.5, z + 0.5)) return hot ? Mat.LAVA : Mat.WATER;
                if (wallCave(x, y, z, g)) return y <= base + 1 ? (hot ? Mat.LAVA : Mat.WATER) : Mat.AIR;
                // the volcano's crater lake, and three lava channels spilling from its rim down the flanks
                if (!Double.isNaN(coneX) && y >= Math.floor(g) - 2 && coneDist(x, z) < coneR * 0.1) return Mat.LAVA;
                if (!Double.isNaN(coneX) && y >= Math.floor(g) - 1 && mainLavaFall(x + 0.5, z + 0.5)) return Mat.LAVA;
                // side cones' craters
                if (volcanoFn != null && y >= Math.floor(g) - 1 && volcano(x, z) > 0.5) {
                    int gx = Math.floorDiv(x, CONE_CELL), gz = Math.floorDiv(z, CONE_CELL);
                    for (int cx = gx - 1; cx <= gx + 1; cx++) for (int cz = gz - 1; cz <= gz + 1; cz++) {
                        Cone c = sideCone(cx, cz);
                        if (c != null && Math.hypot(x + 0.5 - c.x, z + 0.5 - c.z) < c.r * 0.1) return Mat.LAVA;
                    }
                }
                return null;
            });
            // The Donut: a stone ring (strata of amber clay and boulder rock), half sunk, its hole open to walk through
            if (!Double.isNaN(donutX)) {
                double gy = ground(donutX, donutZ);
                Shape ring = Shape.wobble(Shape.arch(donutX, gy + 10, donutZ, 15, 5.2, donutYaw, -15), n2, 9, 0.9);
                s.add(ring, c -> c.depth == 0 && normalY(ring, c) > 0.75 ? Mat.EMBER_GRASS
                        : band(n, c, 2.5, Mat.EV_ORANGE, Mat.EV_BOULDER, Mat.EV_YELLOW, Mat.EV_ORANGE, Mat.EV_RED), 3);
                // two rounded boulders leaning on its feet
                for (int side = -1; side <= 1; side += 2) {
                    double fx = donutX + Math.cos(donutYaw) * 15 * side, fz = donutZ + Math.sin(donutYaw) * 15 * side;
                    Shape b = Shape.wobble(Shape.superquadric(fx + Math.sin(donutYaw) * 5 * side, ground(fx, fz) + 1, fz - Math.cos(donutYaw) * 5 * side,
                            6, 5, 5.5, 2.1, 2.2, donutYaw, 0), n2, 7, 0.8);
                    s.add(b, c -> c.hash() < 0.12 ? Mat.EV_BOULDER_DARK : Mat.EV_BOULDER, 2.5);
                }
            }
            // natural stone bridges over the gorges at the mountains' feet, low and flat-topped (SR2's cliffArch02: 24 to 30
            // wide and 21 to 26 tall, five of them in the zone)
            if (crags != null) for (EmberCrags.Bridge b : crags.bridges()) {
                double reach = b.half() + 18;
                if (b.x() + reach < x0 || b.x() - reach > x1 || b.z() + reach < z0 || b.z() - reach > z1) continue;
                double ux = Math.cos(b.yaw()), uz = Math.sin(b.yaw()), big = b.half() + 9;
                double bank = (openGround(b.x() + ux * (b.half() + 6), b.z() + uz * (b.half() + 6)) + openGround(b.x() - ux * (b.half() + 6), b.z() - uz * (b.half() + 6))) / 2;
                Shape span = Shape.wobble(Shape.arch(b.x(), bank + 2.5 - big * 0.78, b.z(), big, 4.4, b.yaw(), -big), n2, 8, 0.8);
                boolean ash = volcano(b.x(), b.z()) > 0.5, teal = north(b.x(), b.z()) > 0.5;
                s.add(span, capped(span, c -> ash ? Mat.TUFF : teal ? Mat.TEAL_GRASS : Mat.EMBER_GRASS, ash ? Mat.BASALT : Mat.COARSE_DIRT, 0.7,
                        c -> ash ? Mat.BASALT : teal ? Mat.EV_YELLOW : Mat.EV_BOULDER), 2.5);
            }
            // flat-topped rock tables on thin necks, over the lava country (SR2's zoneGorge_Area4)
            if (crags != null) forCells(s, 88, 16, 57, (r, ox, oz, sz) -> {
                double x = ox + range(r, 0.2, 0.8) * sz, z = oz + range(r, 0.2, 0.8) * sz, wide = range(r, 7, 11), tall = range(r, 9, 17);
                if (r.nextDouble() > 0.6 || volcano(x, z) < 0.7 || crags.landRoom(x, z) < wide + 4 || crags.rise(x, z) > 0 || wallT(x, z) < 0.35) return;
                double y = openGround(x, z), turn = r.nextDouble() * Math.PI;
                Shape neck = Shape.wobble(Shape.superquadric(x, y + tall * 0.35, z, 3.4, tall * 0.75, 3.1, 2.2, 3, turn, 0), n2, 6, 0.7);
                Shape plate = Shape.wobble(Shape.superquadric(x + range(r, -1.5, 1.5), y + tall, z + range(r, -1.5, 1.5), wide, 2.6, wide * range(r, 0.72, 0.95), 2.3, 3.4, turn, 0), n2, 7, 0.7);
                s.add(neck, c -> Mat.BASALT, 2);
                s.add(plate, c -> c.depth == 0 ? Mat.TUFF : Mat.BASALT, 1.5);
            });
            // the cave massifs: big rounded boulders piled over the dome, so it reads as a heap of rock (SR2) and not as a
            // stepped mound; the tunnel's mouth (south) and the skylight stay open
            for (int gi = 0; gi < grottos.size(); gi++) {
                Grotto g = grottos.get(gi);
                if (g.cx + GROTTO_R + 12 < x0 || g.cx - GROTTO_R - 12 > x1 || g.cz + GROTTO_R + 12 < z0 || g.cz - GROTTO_R - 12 > z1) continue;
                SplittableRandom r = new SplittableRandom(seed ^ 0xB0A1DL ^ gi * 0x9E3779B9L);
                for (int k = 0; k < 22; k++) {
                    double a = r.nextDouble() * Math.PI * 2, d = range(r, 6, GROTTO_R * 0.95);
                    double bx = g.cx + Math.cos(a) * d, bz = g.cz + Math.sin(a) * d;
                    double rad = range(r, 5, 9) * (1.15 - 0.35 * d / GROTTO_R);
                    if (bz - g.cz > 0 && Math.abs(bx - g.cx) < 9 + rad) continue;          // the tunnel's mouth
                    if (g.kind == 0 && d < 5 + rad) continue;                               // the skylight
                    double by = ground(bx, bz) - rad * range(r, 0.25, 0.45);
                    Shape b = Shape.ragged(Shape.wobble(Shape.superquadric(bx, by, bz, rad, rad * range(r, 0.6, 0.8), rad * range(r, 0.8, 1.1),
                            2.2, 2.4, r.nextDouble() * Math.PI, range(r, -0.25, 0.25)), n2, 6, 0.9), 0xB0A1EL + k, 0.5);
                    Sculpt.Painter rock = c -> grottoRock(g, c);
                    s.add(b, g.kind == 0 ? capped(b, c -> Mat.EMBER_GRASS, Mat.EV_BOULDER, 0.8, rock) : rock, 1.5);
                }
            }
            // the volcanic cones: rounded lava-flow lobes stacked on their tiers' shoulders (圓弧層疊), not a smooth stepped pyramid
            if (volcanoFn != null) {
                Sculpt.Painter flow = c -> c.depth == 0 ? (c.hash() < 0.2 ? Mat.BLACKSTONE : Mat.BASALT) : band(n, c, 2, Mat.BASALT, Mat.BLACKSTONE, Mat.TUFF);
                java.util.List<double[]> cones = new java.util.ArrayList<>();   // x, z, radius, salt
                if (!Double.isNaN(coneX)) cones.add(new double[]{coneX, coneZ, coneR, 0});
                for (int cx = Math.floorDiv(x0 - 60, CONE_CELL); cx <= Math.floorDiv(x1 + 60, CONE_CELL); cx++)
                    for (int cz = Math.floorDiv(z0 - 60, CONE_CELL); cz <= Math.floorDiv(z1 + 60, CONE_CELL); cz++) {
                        Cone c = sideCone(cx, cz);
                        if (c != null) cones.add(new double[]{c.x(), c.z(), c.r(), cx * 31 + cz + 7});
                    }
                for (double[] c : cones) {
                    if (c[0] + c[2] + 12 < x0 || c[0] - c[2] - 12 > x1 || c[1] + c[2] + 12 < z0 || c[1] - c[2] - 12 > z1) continue;
                    SplittableRandom r = new SplittableRandom(seed ^ 0x10BEL ^ (long) c[3] * 0x2545F491L);
                    int lobes = (int) Math.round(c[2] * 0.55);
                    for (int k = 0; k < lobes; k++) {
                        double tier = r.nextInt(3), a = r.nextDouble() * Math.PI * 2;
                        double d = c[2] * (1 - (tier + range(r, 0.55, 0.95)) / 3 * 0.86);   // on a tier's shoulder
                        double lx = c[0] + Math.cos(a) * d, lz = c[1] + Math.sin(a) * d;
                        if (lavaChannel(lx, lz) < 6 || mainLavaFall(lx, lz) || nearGrotto(lx, lz, GROTTO_R + 6)) continue;
                        double rr = c[2] * range(r, 0.13, 0.2);
                        Shape lobe = Shape.ragged(Shape.wobble(Shape.superquadric(lx, ground(lx, lz) - rr * 0.35, lz, rr * 0.75, rr * 0.42, rr * 1.25,
                                2.3, 2.4, a + Math.PI / 2, 0), n2, 7, 0.8), 0x10BFL + k, 0.45);
                        s.add(lobe, flow, 2);
                    }
                }
            }
            // the vault mesa: big rounded rock shoulders piled around its sides and over its rim, so it reads as a
            // rocky massif rather than a striped cylinder; the face around the waterfall's mouth stays sheer
            if (!Double.isNaN(vaultX) && vaultX + 60 > x0 && vaultX - 60 < x1 && vaultZ + 60 > z0 && vaultZ - 60 < z1) {
                SplittableRandom r = new SplittableRandom(seed ^ 0x3E5AL);
                for (int k = 0; k < 26; k++) {
                    double a = r.nextDouble() * Math.PI * 2;
                    double ex = Math.cos(a), ez = Math.sin(a);
                    double scale = 1 / Math.pow(Math.pow(Math.abs(ex) / 31.0, 4) + Math.pow(Math.abs(ez) / 29.5, 4), 0.25);   // to the mesa's edge
                    double bx = vaultX + ex * scale * range(r, 0.95, 1.1), bz = vaultZ + 1 + ez * scale * range(r, 0.95, 1.1);
                    if (bz - vaultZ < -8 && Math.abs(bx - vaultX) < 24) continue;   // the sheer face, the pool, the platform
                    double rad = range(r, 7, 12), by = range(r, vaultBowlTop() + 2, vaultMesaTop() - 1);
                    Shape b = Shape.ragged(Shape.wobble(Shape.superquadric(bx, by, bz, rad, rad * range(r, 0.7, 0.9), rad * range(r, 0.8, 1.1),
                            2.2, 2.3, r.nextDouble() * Math.PI, range(r, -0.2, 0.2)), n2, 7, 0.9), 0x3E5BL + k, 0.5);
                    s.add(b, capped(b, c -> Mat.TEAL_GRASS, Mat.COARSE_DIRT, 0.75, this::strata), 2);
                }
            }
            // rounded purple boulder stacks on the plateaus
            Sculpt.Painter boulder = c -> c.hash() < 0.12 ? Mat.EV_BOULDER_DARK : Mat.EV_BOULDER;
            if (!Double.isNaN(vaultX)) {   // the vault cliff's jump platform: a flat-topped 5x5 boulder pillar
                s.add(Shape.superquadric(vaultX, vaultPlatformTop() - 2.5, vaultZ - VAULT_FACE - PLATFORM_OUT, 2.5, 3.2, 2.5, 8, 9, 0, 0), boulder, 0);
            }
            forCells(s, 56, 20, 31, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.6) return;
                double x = ox + r.nextDouble() * sz, z = oz + r.nextDouble() * sz;
                if (wallT(x, z) < 0.97 || plain(x, z) > 0.3 || volcano(x, z) > 0.5 || coneDist(x, z) < coneR + 10 || nearVault(x, z)
                        || nearGrotto(x, z, GROTTO_R + 12) || nearDonut(x, z, 30) || nearPortalRing(x, z, 20)) return;
                if (crags != null && r.nextInt(5) < 3) {   // SR2's pillarDrum: a column of stone drums, sometimes one has rolled off
                    drums(s, r, x, z, boulder);
                    return;
                }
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

            return s;
        }

        /** Two to four stone drums on top of each other, each a little off the one below; every third column has a fallen one. */
        private void drums(Sculpt s, SplittableRandom r, double x, double z, Sculpt.Painter rock) {
            double rad = range(r, 4.2, 6.2), y = ground(x, z) - 1.5, turn = r.nextDouble() * Math.PI;
            int count = 2 + r.nextInt(3);
            boolean teal = north(x, z) > 0.5;
            for (int k = 0; k < count; k++) {
                double tall = range(r, 6, 9);
                Shape drum = Shape.superquadric(x, y + tall / 2, z, rad, tall / 2, rad, 2, 7, turn, 0);
                s.add(drum, k == count - 1 ? capped(drum, c -> teal ? Mat.TEAL_GRASS : Mat.EMBER_GRASS, Mat.COARSE_DIRT, 0.8, rock) : rock, 0);
                y += tall;
                x += range(r, -1, 1);
                z += range(r, -1, 1);
                rad *= range(r, 0.86, 1);
            }
            if (r.nextInt(3) == 0) {   // the one that rolled off lies half sunk beside it
                double fx = x + Math.cos(turn) * (rad + 9), fz = z + Math.sin(turn) * (rad + 9);
                if (wallT(fx, fz) > 0.9) s.add(Shape.superquadric(fx, ground(fx, fz) + rad * 0.45, fz, rad * 0.95, 3.6, rad * 0.95, 2, 7, turn, 1.15), rock, 0.5);
            }
        }

        /** True for open air of the vault cave (mouth, tunnel or cavern); {@code ly} is the height above the floor block. */
        boolean vaultCave(int dx, int ly, int dz) {
            return ly >= 1 && ly <= VAULT_ROOF && (vaultTunnel(dx, ly, dz) || vaultCavern(dx, ly, dz));
        }

        /**
         * Lights and plants of the vault cave, the way vanilla dresses its caves with glow lichen and moss: clusters of
         * amber shroomlight grow in the roof and, more sparsely, in the walls and tunnel, so the cavern is lit from
         * above; teal tufts root on the rubble slopes. The flat stage where the room's pieces stand stays bare.
         */
        void vaultDecor(Sculpt s) {
            int f = vaultFloor, vx = (int) vaultX, vz = (int) vaultZ;
            int xa = Math.max(s.x0, vx - 30), xb = Math.min(s.x1, vx + 30);
            int za = Math.max(s.z0, vz - VAULT_FACE - 4), zb = Math.min(s.z1, vz + 30);
            for (int x = xa; x <= xb; x++) {
                for (int z = za; z <= zb; z++) {
                    int dx = x - vx, dz = z - vz;
                    if (dz < -VAULT_FACE + 2) continue;                    // keep the arch behind the curtain clean
                    for (int ly = 1; ly <= 11; ly++) {
                        int y = f + ly;
                        if (vaultCave(dx, ly, dz) && ly <= 4 && Math.hypot(dx, dz) > STAGE_R + 0.5 && !vaultCave(dx, ly - 1, dz)
                                && s.get(x, y, z) == Mat.AIR && s.get(x, y - 1, z).solid() && hash(61, x, z) < 0.2) s.set(x, y, z, Mat.WARPED_ROOTS);
                    }
                }
            }
        }

        /** The caverns inside the plateau walls (their lowest layer holds lava or water). */
        boolean wallCave(int x, int y, int z, double g) {
            if (wallT(x, z) <= 0.55 || y < base + 1 || y > base + 9 || y >= g - 3) return false;
            return n.noise(x / 22.0, y / 9.0, z / 22.0) + 0.3 * n2.noise(x / 9.0, y / 6.0, z / 9.0) - 0.14 * caveRough(x, y, z) > 0.42;
        }

        /**
         * Ember caves: SR2's purple lava-plate rock (envMagma_DarkRock) all round, with one dark-red lava seam along a
         * stratum of the walls, which is also the caves' only light.
         */
        Mat evCave(int x, int y, int z, CaveFace f) {
            if (f != CaveFace.WALL) return Mat.EV_CAVE_PLATE;
            boolean layer = stratum(x, y, z), vein = seamVein(x, y, z);
            return layer && vein ? Mat.EV_CAVE_SEAM_X : layer ? Mat.EV_CAVE_SEAM : vein ? Mat.EV_CAVE_SEAM_V : Mat.EV_CAVE_PLATE;
        }

        /**
         * A lava vein hanging from a seam layer: in a few wall columns (about 1 in 22) the seam turns down and runs
         * about 5 blocks below the layer, so the seams join up and down as well as along the wall.
         */
        boolean seamVein(int x, int y, int z) {
            if (hash(0x5EA, x, z) >= 0.045) return false;
            double w = (y + 2.5 * n.noise(x / 23.0, 5.1, z / 23.0)) / 8.0;
            double fr = w - Math.floor(w);
            return fr < 0.14 || fr > 0.36;   // the layer itself, and the ~5 blocks under the next layer up
        }

        /** Every Ember cave (Gordo grottos, the waterfall vault, the plateau caverns) in the SR2 cave rock. */
        void skinCaves(Sculpt s) {
            for (Grotto g : grottos) {
                int cx = (int) Math.floor(g.cx), cz = (int) Math.floor(g.cz), r = (int) g.caveR + 8;
                skinCave(s, cx - r, cx + r, cz - r, cz + (int) GROTTO_R + 10, g.floor - 1, g.floor + (int) g.roof + 4,
                        (x, y, z) -> grottoVolume(x, y, z) == Mat.AIR, this::evCave);
                // the lava seams alone left the Batty lava cave and the rock cavern too dark (review round 2)
                lightCave(s, cx - r, cx + r, cz - r, cz + (int) GROTTO_R + 10, g.floor + 1, g.floor + (int) g.roof + 3,
                        (x, y, z) -> grottoVolume(x, y, z) == Mat.AIR, 5);
            }
            if (!Double.isNaN(vaultX)) {
                int vx = (int) Math.floor(vaultX), vz = (int) Math.floor(vaultZ), r = (int) CAVERN_R + 6;
                skinCave(s, vx - r, vx + r, vz - VAULT_FACE - 4, vz + r, vaultFloor - 1, vaultFloor + VAULT_ROOF + 2,
                        (x, y, z) -> vaultVolume(x, y, z) == Mat.AIR, this::sr2Cave);
                lightCave(s, vx - r, vx + r, vz - VAULT_FACE + 2, vz + r, vaultFloor + 1, vaultFloor + VAULT_ROOF + 1,
                        (x, y, z) -> vaultVolume(x, y, z) == Mat.AIR, 4);
            }
            java.util.Map<Long, Double> tops = new java.util.HashMap<>();
            skinCave(s, s.x0, s.x1, s.z0, s.z1, base, base + 10, (x, y, z) -> y > base + 1 && wallCave(x, y, z,
                    tops.computeIfAbsent(((long) x << 32) ^ (z & 0xFFFFFFFFL), k -> ground(x, z))),
                    (x, y, z, f) -> volcanoFn == null || volcano(x, z) > 0.5 ? evCave(x, y, z, f) : sr2Cave(x, y, z, f));
        }

        @Override
        TreePlan.Style treeStyle() {
            return TreePlan.Style.EMBER;
        }

        @Override
        public boolean treeMayStand(int x, int z) {
            return !nearVault(x, z) && !nearGrotto(x, z, ROCK_CAVE_R + 6) && !nearDonut(x, z, 22);
        }

        @Override
        boolean fruitGround(double x, double z) {
            return volcanoFn == null || volcano(x, z) <= 0.5;
        }

        @Override
        void decorate(Sculpt s) {
            skinCaves(s);   // lava seams and hidden lights in the grottos; hidden lights in the vault
            if (!Double.isNaN(vaultX)) vaultDecor(s);

            if (volcanoFn != null) waterfalls(s);
            // the plan's woods: amber cypress on the ember grass; the north is palm country, a quarter of its woods the tall
            // amber cypress; twisted ashwood on the volcanic ash
            woods(s, (x, z) -> volcano(x, z) > 0.5 ? 14.5 : north(x, z) > 0.4 ? 15 : 8.5, (r, roll, x, y, z, ground) -> {
                if (ground == Mat.EMBER_GRASS || ground == Mat.TEAL_GRASS && roll >= 0.75) {
                    boolean tall = ground == Mat.TEAL_GRASS || north(x, z) > 0.5;
                    TreeShapes.grow(s, TreeShapes.Kind.EV_AMBER, tall ? 1 : 2 * r.nextInt(2), r.nextInt(4), x, y, z, (lx, lz) -> Mat.EMBER_CYPRESS_LEAVES);
                } else if (ground == Mat.TEAL_GRASS) {
                    TreeShapes.grow(s, TreeShapes.Kind.EV_PALM, r.nextInt(2), r.nextInt(4), x, y, z, (lx, lz) -> Mat.EV_PALM_LEAVES);
                } else if (volcanoFn != null && (ground == Mat.TUFF || ground == Mat.BASALT)) {
                    if (lavaChannel(x, z) < 6) return;   // no wood beside the lava
                    // SR2's magmaTree01, 02: a tall charred trunk under one or two red puffs
                    TreeShapes.grow(s, TreeShapes.Kind.EV_CHARWOOD, r.nextInt(2), r.nextInt(4), x, y, z, (lx, lz) -> Mat.RED_SHRUB);
                }
            });
            for (int x = s.x0; x <= s.x1; x++) {
                for (int z = s.z0; z <= s.z1; z++) {
                    int y = s.top(x, z);
                    if (y < 0 || s.get(x, y + 1, z) != Mat.AIR) continue;
                    if (nearVault(x, z) && Math.abs(x - vaultX) <= 5 && Math.abs(z - vaultZ + VAULT_FACE) <= 4) continue;   // spring channel and curtain
                    Mat t = s.get(x, y, z);
                    double roll = hash(43, x, z);
                    if (t == Mat.EMBER_GRASS) {
                        if (roll < 0.012) s.set(x, y + 1, z, Mat.RED_SHRUB);
                        else if (roll < 0.03) s.set(x, y + 1, z, Mat.EMBER_SPIKE);
                        else if (roll < 0.045) s.set(x, y + 1, z, Mat.DEAD_BUSH);
                        else if (volcanoFn != null && roll < 0.1) s.set(x, y + 1, z, hash(47, x, z) < 0.55 ? Mat.ORANGE_TULIP : Mat.EV_SUN_DAISY);   // ochre poppies, sun daisies
                        else if (roll < 0.26) s.set(x, y + 1, z, Mat.DRY_GRASS);
                    } else if (t == Mat.TEAL_GRASS) {
                        if (roll < 0.03) s.set(x, y + 1, z, Mat.EV_TEAL_BELL);
                        else if (roll < 0.2) s.set(x, y + 1, z, Mat.WARPED_ROOTS);
                    } else if (t == Mat.TUFF || t == Mat.BASALT) {
                        if (roll < 0.025) s.set(x, y + 1, z, Mat.EMBER_SPIKE);
                        else if (roll < 0.045) s.set(x, y + 1, z, Mat.DEAD_BUSH);
                        else if (roll < ashCover(x, z)) s.set(x, y + 1, z, Mat.ASH_LAYER);
                    } else if ((t == Mat.BLACKSTONE || t == Mat.POLISHED_BLACKSTONE) && roll < ashCover(x, z)) {
                        s.set(x, y + 1, z, Mat.ASH_LAYER);
                    }
                }
            }
        }

        /** The share of the ground under ash here: it lies in drifts some ten blocks across with bare rock between them. */
        private double ashCover(int x, int z) {
            return 0.9 * smoothstep(0.12, 0.38, n2.noise(x / 9.0, 3.3, z / 9.0));
        }

        /**
         * Waterfalls in the northern canyon country: a spring set into the plateau top a couple of blocks back from
         * a cliff edge, with a short notch to the lip. Kit water is marked for post-processing, so it flows over the
         * edge and falls into the canyon once the chunk is finished.
         */
        private void waterfalls(Sculpt s) {
            forCells(s, 48, 6, 48, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.7) return;
                for (int k = 0; k < 10; k++) {
                    double px = ox + r.nextDouble() * sz, pz = oz + r.nextDouble() * sz;
                    if (north(px, pz) < 0.6 || wallT(px, pz) < 0.97 || coneDist(px, pz) < coneR || nearVault(px, pz)) continue;
                    double gp = ground(px, pz);
                    double a = r.nextDouble() * Math.PI * 2;
                    for (int d = 0; d < 8; d++, a += Math.PI / 4) {
                        double dx = Math.cos(a), dz = Math.sin(a);
                        int edge = -1;
                        for (int t = 1; t <= 24; t++) {
                            if (ground(px + dx * t, pz + dz * t) < gp - 3) { edge = t; break; }
                        }
                        if (edge < 3 || ground(px + dx * (edge + 6), pz + dz * (edge + 6)) > gp - 14) continue;   // want a tall drop
                        for (int t = edge - 3; t < edge; t++) {
                            int x = (int) Math.round(px + dx * t), z = (int) Math.round(pz + dz * t);
                            if (x < s.x0 || x > s.x1 || z < s.z0 || z > s.z1) continue;
                            int y = s.top(x, z);
                            if (y < 1) continue;
                            if (t == edge - 3) s.set(x, y, z, Mat.WATER);   // the spring, set into the plateau top
                            else s.set(x, y, z, Mat.AIR);                  // the notch it runs out through
                            if (s.get(x, y + 1, z) != Mat.AIR && !s.get(x, y + 1, z).solid()) s.set(x, y + 1, z, Mat.AIR);
                        }
                        return;
                    }
                }
            });
        }
    }

    // ================================================================== Starlight Strand

    /**
     * Low marsh full of shallow pools, cut by tall flat-topped cliff islands in cake tiers, split by a
     * winding line into a coral-pink Sunset half and a lavender-blue Sunrise half: grass, shores, cliff
     * strata, tree crowns and flowers all change colour across it. Midday Trees stand on the line;
     * puffball and mint mango trees, lily pads and shores fill the rest.
     */
    public static final class StarlightStrand extends Field {
        final int sea = BASE;
        double nx, nz;
        /** Optional dividing line from a world layout (positive = pink); null uses the field's own line. */
        private Sculpt.Height sideOverride;

        /**
         * Makes the pink / blue split follow a layout's own line, e.g. the archipelago's biome split.
         * (lineNx, lineNz) is that line's normal, pointing to the pink side; Midday Trees are spaced along it.
         */
        public StarlightStrand withSide(Sculpt.Height side, double lineNx, double lineNz) {
            double len = Math.hypot(lineNx, lineNz);
            this.sideOverride = side;
            this.nx = lineNx / len;
            this.nz = lineNz / len;
            return this;
        }

        /** Curtain walls across the strand, tiered round plateaus and the ramps, stairs and bridges up them. */
        final Landforms forms;

        StarlightStrand(long seed) {
            super(seed);
            double phi = new SplittableRandom(seed).nextDouble() * Math.PI * 2;
            nx = Math.cos(phi);
            nz = Math.sin(phi);
            Landforms.Spec sp = new Landforms.Spec();
            sp.wallHeight = 26;
            sp.mesaChance = 0.65;
            sp.tierHMin = 6;
            sp.tierHMax = 9;
            forms = new Landforms(seed ^ 0x57A1L, sp, this::plain, (x, z) -> heartDist(x, z) > 140);
        }

        /** The great tree's trunk; NaN when the strand has none (the pink / blue line then runs straight). */
        private double heartX = Double.NaN, heartZ = Double.NaN;

        /**
         * Plants the great tree at (x, z): it stands on a low knoll with open ground around it (no walls or
         * plateaus within ~140 blocks), and the Midday Trees line up with it along the pink / blue seam.
         * Call with a {@link #withSide} line that passes through the same point.
         */
        public StarlightStrand withHeart(double x, double z) {
            this.heartX = x;
            this.heartZ = z;
            forms.maskWalls((wx, wz) -> smoothstep(110, 170, heartDist(wx, wz)));
            return this;
        }

        double heartDist(double x, double z) {
            return Double.isNaN(heartX) ? Double.POSITIVE_INFINITY : Math.hypot(x - heartX, z - heartZ);
        }

        // ---- island layout (SR2 map): golden sandstone heights in the north, the Labyrinth's giant wall in the south

        private boolean laid;
        /** World z of the strand's north shore; world radius of the giant wall's centre line; the wall's breach. */
        private double northZ, wallR, breachX, breachZ;

        /**
         * Lays the strand out like the SR2 map: the north end ({@code northZ}, facing Rainbow Fields) climbs into
         * warm golden sandstone terraces with natural stone arches; the far rim, around radius {@code wallR} from the
         * world centre, rises into a high platform of old pale paving and pink coral pillars before the Grey
         * Labyrinth's sky-high wall, broken open at the breach ({@code breachX, breachZ}).
         */
        public StarlightStrand withLayout(double northZ, double wallR, double breachX, double breachZ) {
            this.laid = true;
            this.northZ = northZ;
            this.wallR = wallR;
            this.breachX = breachX;
            this.breachZ = breachZ;
            return this;
        }

        /**
         * Route A (blueprint 1.1): no curtain walls, towers, stair runs or cake-tier mesas. The golden north climbs in
         * two rounded cliff steps, the south platform the same, the giant wall is weathered round, and chalk boulder
         * clusters replace the flat-topped cliff islands.
         */
        static final boolean ROUTE_A = true;

        /** Height of one golden cliff step: an early jetpack (12) climbs it, but not two at once. */
        static final double CLIFF_STEP = 11;

        /**
         * Walkable routes (world x, z polylines; ground steps of at most one block, ramps up the cliff steps): the
         * Rainbow portal at the Gordo caves to the great tree and on to the labyrinth rift, and up the golden north.
         * Both leave from {@link #GORDO_CAVES_MOUTH}, at the foot of the Ringtail's terrace, its stair leading up from there.
         */
        public static final double[][][] ROUTES = {
                {{972, 880}, {1090, 950}, {1240, 1020}},
                {{1240, 1020}, {1330, 1250}, {1450, 1440}, {1520, 1540}, {1545, 1577}},
                {{972, 880}, {975, 660}, {1050, 470}, {1130, 330}}
        };
        static final double ROUTE_HALF_WIDTH = 3.0;

        /** Where the Gordo caves' tunnel comes out onto the causeway, and both routes start (world x, z). */
        public static final double[] GORDO_CAVES_MOUTH = {972, 880};

        /** Distance from the nearest route's centre line (infinite without the layout). */
        public double routeDist(double x, double z) {
            if (!laid) return Double.POSITIVE_INFINITY;
            double best = Double.POSITIVE_INFINITY;
            for (double[][] route : ROUTES) {
                for (int i = 0; i + 1 < route.length; i++) {
                    double ax = route[i][0], az = route[i][1], vx = route[i + 1][0] - ax, vz = route[i + 1][1] - az;
                    double t = Math.max(0, Math.min(1, ((x - ax) * vx + (z - az) * vz) / (vx * vx + vz * vz)));
                    best = Math.min(best, Math.hypot(x - ax - vx * t, z - az - vz * t));
                }
            }
            return Math.min(best, caveLegDist(x, z));
        }

        /** 1 on a route corridor, easing to 0 over the next 14 blocks: cliff steps turn into ramps there. */
        double ramp(double x, double z) {
            return 1 - smoothstep(ROUTE_HALF_WIDTH + 2, ROUTE_HALF_WIDTH + 16, routeDist(x, z));
        }

        // ---- the labyrinth rift (story_ss_labyrinth_rift): a cleft through the giant wall around the gate room

        /** Half-width of the cleft's floor: half the room's 18-block square turned 45 degrees to the wall, plus room. */
        static final double RIFT_HALF_FLOOR = 13;
        private double riftPX = Double.NaN, riftPZ;
        private int riftFloor, riftRot;

        /**
         * Opens the giant wall around the gate room whose template corner (jigsaw pivot) is (pivotX, pivotZ), floor
         * block at local y {@code floor}, turned {@code rotation} quarter turns clockwise (see {@link #jigsawRotation}).
         * The room's 18 x 18 footprint gets flat floor; a cleft 26 wide at the floor (the room fits whichever way it
         * turns), widening upward, runs straight out from the world centre through the wall.
         */
        public StarlightStrand withRift(double pivotX, double pivotZ, int floor, int rotation) {
            // the room's processor (FixedFacingProcessor) undoes the jigsaw's turn inside the square the turned piece
            // covers: the room always faces template z+ toward world z+, from that square's minimum corner
            int rot = rotation & 3, n = RIFT_N;
            this.riftPX = rot == 1 || rot == 2 ? pivotX + 1 - n : pivotX;
            this.riftPZ = rot == 2 || rot == 3 ? pivotZ + 1 - n : pivotZ;
            this.riftFloor = floor;
            this.riftRot = 0;
            return this;
        }

        /** The rift room's square side (template x and z), and its wall's front face (template z): see StoryStructureBuilder. */
        static final int RIFT_N = 32, RIFT_WALL_Z = 22;

        /** True behind the room's wall face (and on past it): the cleft stays shut there, the wall stands whole. */
        boolean behindRiftWall(double x, double z) {
            return hasRift() && riftLocal(x, z)[1] > RIFT_WALL_Z;
        }

        /** True in front of the room's wall, inside its footprint: the garden's open ground. */
        boolean inRiftGarden(double x, double z) {
            if (!hasRift()) return false;
            double[] t = riftLocal(x, z);
            return t[0] >= -1 && t[0] <= RIFT_N + 1 && t[1] >= -1 && t[1] <= RIFT_WALL_Z;
        }

        /** World (x, z) to the rift room's template coordinates (continuous: block (x, z) spans x..x+1, z..z+1). */
        double[] riftLocal(double x, double z) {
            double dx = x - riftPX, dz = z - riftPZ;
            return switch (riftRot) {
                case 1 -> new double[]{dz, 1 - dx};          // clockwise 90: template (tx, tz) -> (1 - tz, tx)
                case 2 -> new double[]{1 - dx, 1 - dz};
                case 3 -> new double[]{1 - dz, dx};          // counter-clockwise 90: (tx, tz) -> (tz, 1 - tx)
                default -> new double[]{dx, dz};
            };
        }

        /** World (x, z) of a template point of the rift room. */
        public double[] riftWorld(double tx, double tz) {
            return switch (riftRot) {
                case 1 -> new double[]{riftPX + 1 - tz, riftPZ + tx};
                case 2 -> new double[]{riftPX + 1 - tx, riftPZ + 1 - tz};
                case 3 -> new double[]{riftPX + tz, riftPZ + 1 - tx};
                default -> new double[]{riftPX + tx, riftPZ + tz};
            };
        }

        boolean hasRift() {
            return !Double.isNaN(riftPX);
        }

        /** Distance outside the rift room's footprint (template 0..18, plus 2), 0 inside; infinite without a rift. */
        double riftRoomDist(double x, double z) {
            if (!hasRift()) return Double.POSITIVE_INFINITY;
            double[] t = riftLocal(x, z);
            double ox = Math.max(0, Math.max(-2 - t[0], t[0] - RIFT_N - 2)), oz = Math.max(0, Math.max(-2 - t[1], t[1] - RIFT_N - 2));
            return Math.hypot(ox, oz);
        }

        /** The highest the ground may stand here because of the cleft (infinite away from it). */
        double riftCap(double x, double z) {
            if (inRiftGarden(x, z)) return riftFloor + 1;   // the Flutter Gordo's garden, open to the sky before its wall
            double e = riftEdge(x, z);
            if (e == Double.POSITIVE_INFINITY || e > 0) return Double.POSITIVE_INFINITY;
            double[] c = riftWorld(RIFT_N / 2.0, RIFT_N / 2.0);
            double cr = Math.hypot(c[0], c[1]);
            double along = Math.abs((x - c[0]) * c[0] / cr + (z - c[1]) * c[1] / cr) - 40;
            return riftFloor + 1 + Math.max(0, along) * 4;   // past the wall the floor climbs out of the crack
        }

        /**
         * Signed distance (blocks) outside the Breach: the crack through the giant wall (SR2: a jagged split in the
         * smooth stone, glowing from inside). Its sides wander jaggedly but never come inside the gate room's floor;
         * infinite away from it.
         */
        double riftEdge(double x, double z) {
            if (!hasRift() || behindRiftWall(x, z)) return Double.POSITIVE_INFINITY;   // shut behind the Gordo's wall
            double[] c = riftWorld(RIFT_N / 2.0, RIFT_N / 2.0);
            double cr = Math.hypot(c[0], c[1]), ux = c[0] / cr, uz = c[1] / cr;   // radial: through the wall
            double px = x - c[0], pz = z - c[1];
            double rad = px * ux + pz * uz, perp = px * uz - pz * ux;
            if (Math.abs(rad) - 40 > 30) return Double.POSITIVE_INFINITY;
            double sgn = perp >= 0 ? 1 : -1;
            double jag = 2.2 * Math.abs(n.noise(rad / 7.0, 3.1 * sgn, 0.4)) + 1.4 * Math.abs(n.noise(rad / 2.6, 7.7 * sgn, 1.9));
            return Math.abs(perp) - RIFT_HALF_FLOOR - jag;
        }

        // ---- the old Gordo caves (story_ss_gordo_caves): a rounded knoll in the blue marsh, a natural cave inside. No world
        // makes them any more: the Ringtail sits out in the open, as in SR2 (datagen.RingtailTerrace)

        /** Knoll footprint radius and height over the cave floor at its top (outline and top are noise-warped). */
        static final double KNOLL_R = 30, KNOLL_PEAK = 18;
        /** Cavern radius around the room's centre, and the always-open flat floor where its statues, door and Gordos stand. */
        static final double GC_CAVERN_R = 11, GC_STAGE_R = 8.5;
        private double gcPX = Double.NaN, gcPZ;
        private int gcFloor, gcRot;

        /**
         * Raises a knoll over the Gordo caves room whose template corner (jigsaw pivot) is (pivotX, pivotZ), floor block
         * at local y {@code floor}, turned {@code rotation} quarter turns clockwise, and hollows it into a cave: a domed
         * cavern around the room, a wandering tunnel out to {@link #GORDO_CAVES_MOUTH}, and a ragged skylight shaft
         * over the Ringtail Gordo so it sees the sky. The room's template keeps only its statues, door, node, portal
         * and Gordos (processor list mcslime:ss_gordo_caves skips its rock and air).
         */
        public StarlightStrand withGordoCaves(double pivotX, double pivotZ, int floor, int rotation) {
            this.gcPX = pivotX;
            this.gcPZ = pivotZ;
            this.gcFloor = floor;
            this.gcRot = rotation & 3;
            return this;
        }

        boolean hasGordoCaves() {
            return !Double.isNaN(gcPX);
        }

        /**
         * World (x, z) of a template point of the Gordo caves room (continuous). The room's processor list undoes the
         * jigsaw's turn (mcslime:fixed_facing): the 20 x 20 template keeps its own z+ toward world south and lands in
         * the square the turned piece covers, so template (tx, tz) is at that square's minimum corner + (tx, tz).
         */
        public double[] gordoCavesWorld(double tx, double tz) {
            double mx = Math.floor(gcPX) - (gcRot == 1 || gcRot == 2 ? 19 : 0), mz = Math.floor(gcPZ) - (gcRot >= 2 ? 19 : 0);
            return new double[]{mx + tx, mz + tz};
        }

        /** The back door's plane (template x 3) and centre (template z 10), facing west, away from the mouth. */
        static final int GC_DOOR_TX = 3, GC_DOOR_TZ = 10;
        private volatile double gcExit = Double.NaN;

        /** How far west of the back door its passage runs before it comes out where the ground is down near the floor. */
        private double gcExit() {
            double e = gcExit;
            if (Double.isNaN(e)) {
                double[] d = gordoCavesWorld(GC_DOOR_TX + 0.5, GC_DOOR_TZ + 0.5);
                e = KNOLL_R + 12;
                for (int a = 4; a < KNOLL_R + 12; a++) {
                    if (ground(d[0] - a, d[1]) <= gcFloor + 2.5) {
                        e = a;
                        break;
                    }
                }
                gcExit = e;
            }
            return e;
        }

        /**
         * The Hunter door's say over a cell of the Gordo caves (SR2: the Hunter door right behind the portal, a
         * shortcut): a 5 x 5 opening in a flat rock face across the cavern's west side, a vestibule in front of it and
         * a passage behind it west out of the knoll; everything else west of the face stays rock. True for air, false
         * for rock, null where the cavern decides. {@code ly} is over the cave floor (at least 1).
         */
        private Boolean gcBackDoor(int x, int z, int ly) {
            double[] d = gordoCavesWorld(GC_DOOR_TX + 0.5, GC_DOOR_TZ + 0.5);
            int bi = x - (int) Math.floor(d[0]), bl = z - (int) Math.floor(d[1]);
            if (bi >= 1) {
                if (bi > 3 || Math.abs(bl) > 3 || ly > 6) return null;
                return true;   // the vestibule in front of the door
            }
            if (bi == 0) return Math.abs(bl) <= 2 && ly <= 5;
            double a = -bi;
            if (a > gcExit() + 2) return false;
            if (a <= 2) return Math.abs(bl) <= 2 && ly <= 5 || doorThroat(bl, ly, a, x, z);
            double off = 1.6 * n2.noise(a / 7.0, 5.7) * smoothstep(3, 9, a);
            double half = 2.5 + 0.9 * smoothstep(2, 6, a) + 0.5 * n.noise(a / 4.0, 6.1);
            double top = 5.5 + 1.2 * smoothstep(2, 6, a) + 0.6 * n.noise(a / 5.0, 3.3);
            double u = (bl - off) / half, v = (ly + 0.5) / top;
            return u * u + v * v * v * v + 0.25 * caveRough(x + 0.5, ly, z + 0.5) < 1;
        }

        /** The cave floor block's local y. */
        public int gordoCavesFloor() {
            return gcFloor;
        }

        /** Distance from the room's centre (infinite without the caves). */
        double gcDist(double x, double z) {
            if (!hasGordoCaves()) return Double.POSITIVE_INFINITY;
            double[] c = gordoCavesWorld(10, 10);
            return Math.hypot(x - c[0], z - c[1]);
        }

        /** Distance from the cave leg: the tunnel's line from the room's centre out to the mouth on the causeway. */
        double caveLegDist(double x, double z) {
            if (!hasGordoCaves() || !laid) return Double.POSITIVE_INFINITY;
            double[] c = gordoCavesWorld(10, 10);
            double vx = GORDO_CAVES_MOUTH[0] - c[0], vz = GORDO_CAVES_MOUTH[1] - c[1];
            double t = Math.max(0, Math.min(1, ((x - c[0]) * vx + (z - c[1]) * vz) / (vx * vx + vz * vz)));
            return Math.hypot(x - c[0] - vx * t, z - c[1] - vz * t);
        }

        /** The knoll's ground over the caves (negative infinity off it): a lumpy dome, not a flat-topped box. */
        double knoll(double x, double z) {
            if (!hasGordoCaves()) return Double.NEGATIVE_INFINITY;
            double[] c = gordoCavesWorld(10, 10);
            double e = Math.max(0, Math.hypot(x - c[0], z - c[1]) + 3.5 * n2.noise(x / 19.0, z / 19.0 + 5.1)) / KNOLL_R;
            if (e >= 1) return Double.NEGATIVE_INFINITY;
            double p = Math.pow(1 - Math.pow(e, 1.6), 1.5);   // a rounded summit, no broad flat top
            // a lumpy, lopsided top: rolling noise, and a summit shoulder off to one side
            double lump = 3.0 * n.fbm(x + 77, z - 31, 11, 2) + 3.0 * Math.exp(-sq(Math.hypot(x - c[0] + 9, z - c[1] - 6) / 6.0));
            return gcFloor + 1 + p * (KNOLL_PEAK + lump);
        }

        /**
         * The Gordo caves' air, carved like the vault's (vanilla's "cheese" cavern and worm tunnel): a domed cavern of
         * warped outline with rubble slopes toward its walls, a lumpy roof and stalactites, flat open floor under the
         * room's pieces, the tunnel out and the skylight. {@code y} is local; the floor block (gcFloor) stays rock.
         */
        public boolean gcAir(int x, int y, int z) {
            if (!hasGordoCaves()) return false;
            int ly = y - gcFloor;
            if (ly < 1) return false;
            double wx = x + 0.5, wz = z + 0.5;
            double[] c = gordoCavesWorld(10, 10);
            double dx = wx - c[0], dz = wz - c[1];
            if (dx * dx + dz * dz > 70 * 70) return false;
            Boolean door = gcBackDoor(x, z, ly);
            if (door != null) return door;
            return gcCavern(wx, wz, dx, dz, ly) || gcTunnel(wx, wz, dx, dz, ly) || gcShaft(wx, wz, ly);
        }

        private boolean gcCavern(double wx, double wz, double dx, double dz, int ly) {
            double warpX = 3.0 * n2.noise(wx / 17.0, wz / 17.0 + 3.3), warpZ = 3.0 * n2.noise(wx / 17.0 + 8.1, wz / 17.0);
            double e = Math.hypot(dx + warpX, dz + warpZ) / GC_CAVERN_R + 0.10 * n.noise(wx / 9.0, ly / 5.0, wz / 9.0)
                    + 1.8 * caveRough(wx, ly, wz) / GC_CAVERN_R;
            boolean stage = Math.hypot(dx, dz) <= GC_STAGE_R;
            if (e >= 1 && !stage) return false;
            double rubble = stage ? 0 : Math.max(0, e - 0.80) * 24 + 1.2 * Math.max(0, n.noise(wx / 3.0, 5.5, wz / 3.0)) * smoothstep(0.8, 0.92, e);
            if (ly < Math.floor(1 + rubble)) return false;
            double ee = Math.min(1, e);
            double roof = 1 + 7.5 * Math.sqrt(Math.max(0, 1 - ee * ee)) + 1.4 * n2.noise(wx / 6.0, wz / 6.0) - 1.4 * caveRough(wx, ly + 40, wz);
            double drip = n.noise(wx / 2.2, 1.7, wz / 2.2);              // stalactites: thin bumps hanging from the roof
            if (drip > 0.45) roof -= Math.min(4.5, (drip - 0.45) * 14);
            if (stage) roof = Math.max(roof, 6);                          // headroom over the statues, door, portal and Gordos
            return ly + 0.5 < Math.min(roof, 11.5);
        }

        /** The way out: an arch-section tube whose centre line wanders and whose radius swells and pinches. */
        private boolean gcTunnel(double wx, double wz, double dx, double dz, int ly) {
            double[] c = gordoCavesWorld(10, 10);
            double vx = GORDO_CAVES_MOUTH[0] - c[0], vz = GORDO_CAVES_MOUTH[1] - c[1], len = Math.hypot(vx, vz);
            double ux = vx / len, uz = vz / len;
            double a = dx * ux + dz * uz, side = dz * ux - dx * uz;
            if (a < GC_STAGE_R - 3 || a > len + 2) return false;
            double cx = 2.5 * n2.noise(a / 7.0, 4.1) * smoothstep(GC_STAGE_R, GC_STAGE_R + 6, a);
            double cy = 2.6 + 0.8 * n.noise(a / 6.0, 7.3);
            double rh = 3.0 + 1.2 * (0.5 + 0.5 * n2.noise(a / 4.0, 1.7));
            double rv = 4.6 + 0.8 * n.noise(a / 5.0, 9.9);
            double u = (side - cx) / rh, v = (ly + 0.5 - cy) / rv;
            return u * u + v * v + 0.35 * n.noise(wx / 4.0, ly / 3.0, wz / 4.0) + 0.32 * caveRough(wx, ly, wz) < 1;
        }

        /** The skylight: a ragged shaft over the Ringtail Gordo (template 14, 11), flaring toward the knoll's top. */
        private boolean gcShaft(double wx, double wz, int ly) {
            if (ly < 4) return false;
            double[] r = gordoCavesWorld(14, 11);
            double ox = 0.8 * n2.noise(ly / 5.0, 3.3), oz = 0.8 * n2.noise(ly / 5.0, 8.8);
            double rad = 2.4 + 0.6 * n.noise(wx / 3.0, ly / 3.0, wz / 3.0) + 0.15 * Math.max(0, ly - 9) - 0.6 * caveRough(wx, ly, wz);
            return Math.hypot(wx - r[0] - ox, wz - r[1] - oz) < rad;
        }

        /** Rounded rock crags breaking through the knoll's top (clear of the skylight and the way out). */
        void knollCrags(Sculpt s) {
            double[] c = gordoCavesWorld(10, 10), r = gordoCavesWorld(14, 11);
            SplittableRandom rnd = new SplittableRandom(seed ^ 0x6C0DL);
            for (int k = 0, placed = 0; k < 16 && placed < 5; k++) {
                double a = rnd.nextDouble() * Math.PI * 2, d = range(rnd, 3, 15);
                double x = c[0] + Math.cos(a) * d, z = c[1] + Math.sin(a) * d;
                double rx = range(rnd, 3.2, 5.5), rz = range(rnd, 2.8, 4.8), ry = range(rnd, 3.0, 5.0);
                if (Math.hypot(x - r[0], z - r[1]) < Math.max(rx, rz) + 5 || caveLegDist(x, z) < Math.max(rx, rz) + 5) continue;
                double g = knoll(x, z);
                if (g == Double.NEGATIVE_INFINITY) continue;
                Shape b = Shape.wobble(Shape.superquadric(x, Math.floor(g) - ry * 0.3, z, rx, ry, rz, 2.0, 2.2, rnd.nextDouble() * Math.PI, 0), n2, 9, 1.0);
                s.add(b, capped(b, this::grass, Mat.DIRT, 0.7, this::rock), 2);
                placed++;
            }
        }

        /** Dresses the Gordo caves like the exploration caves (rock walls, rubble floor, shrooms and froglights). */
        void gordoCavesDress(Sculpt s) {
            if (!hasGordoCaves()) return;
            double[] c = gordoCavesWorld(10, 10);
            int xa = Math.max(s.x0, (int) Math.floor(c[0]) - 72), xb = Math.min(s.x1, (int) Math.ceil(c[0]) + 72);
            int za = Math.max(s.z0, (int) Math.floor(c[1]) - 72), zb = Math.min(s.z1, (int) Math.ceil(c[1]) + 72);
            if (xa > xb || za > zb) return;
            java.util.Map<Long, Double> tops = new java.util.HashMap<>();   // ground per column: the dressing asks often
            dressCave(s, xa, xb, za, zb, gcFloor - 1, (int) Math.min(s.height - 2, gcFloor + KNOLL_PEAK + 6), (x, y, z) -> {
                int ix = (int) Math.floor(x), iy = (int) Math.floor(y), iz = (int) Math.floor(z);
                return gcAir(ix, iy, iz) && iy + 0.5 < tops.computeIfAbsent(((long) ix << 32) ^ (iz & 0xFFFFFFFFL), k -> ground(ix + 0.5, iz + 0.5));
            });
        }

        /**
         * Rotation (quarter turns clockwise, 0-3) that the world gives a single-piece jigsaw structure started in chunk
         * (chunkX, chunkZ): its first draw from the structure's chunk random (WorldgenRandom.setLargeFeatureSeed, the
         * same LCG as java.util.Random). Checked in game against the waterfall vault's statues.
         */
        public static int jigsawRotation(long worldSeed, int chunkX, int chunkZ) {
            java.util.Random r = new java.util.Random(worldSeed);
            long a = r.nextLong(), b = r.nextLong();
            r.setSeed((long) chunkX * a ^ (long) chunkZ * b ^ worldSeed);
            return r.nextInt(4);
        }

        /** 1 on the golden north heights, 0 in the twin forests. */
        double northT(double x, double z) {
            if (!laid) return 0;
            return smoothstep(northZ + 300, northZ + 120, z + 45 * n2.fbm(x + 900, z, 120, 2));
        }

        /** 0..1 along the outer rim's south-facing arc; the wall and its platform fade out at the arc's ends. */
        double rimArc(double x, double z) {
            double a = Math.atan2(z, x);
            return smoothstep(0.16, 0.34, a) * smoothstep(1.42, 1.24, a);
        }

        /** 1 on the high platform before the giant wall. */
        double southT(double x, double z) {
            if (!laid) return 0;
            double r = Math.hypot(x, z) + 30 * n2.fbm(x - 400, z + 700, 140, 2);
            return smoothstep(wallR - 190, wallR - 105, r) * rimArc(x, z);
        }

        /** Top of the giant wall at this column, or -infinity off it. */
        double giantWall(double x, double z) {
            if (!laid) return Double.NEGATIVE_INFINITY;
            double arc = rimArc(x, z);
            if (arc < 0.05) return Double.NEGATIVE_INFINITY;
            double d = Math.abs(Math.hypot(x, z) - wallR - 16 * n2.fbm(x + 50, z - 50, 260, 1));
            if (ROUTE_A) {
                // the core of the Grey Labyrinth's wall (SR2: courses of huge smooth stones): an upright slab whose
                // height steps by whole courses over long stretches; its stones, crown, rings and fallen blocks are
                // added in wallRuins
                if (Math.abs(wallCell(x, z).d()) > WALL_HALF) return Double.NEGATIVE_INFINITY;
                int rows = wallRows(x, z, arc);
                if (rows == 0) return Double.NEGATIVE_INFINITY;
                return Math.min(wallBase() + STONE_H * rows, riftCap(x, z));
            }
            double half = 5, top = Math.min(HEIGHT - 4, sea + 70);
            if (d > half + 14) return Double.NEGATIVE_INFINITY;
            double h = d <= half ? top + (d > half - 1.2 && (((int) Math.floor(x / 2) + (int) Math.floor(z / 2)) & 1) == 0 ? 1 : 0)
                    : top - (d - half) * 6;
            double low = plain(x, z);
            return lerp(low, h, smoothstep(0.05, 0.6, arc));   // the wall's ends sink into the rim
        }

        /** Half-thickness of the giant wall's core. */
        static final double WALL_HALF = 8;
        /** One course of the wall's stones: each stone is STONE_LEN along the wall and STONE_H high, in running bond. */
        static final double STONE_LEN = 12, STONE_H = 6;

        /** Top of the platform the giant wall stands on (kit-local y): its first course starts here. */
        double wallBase() {
            return sea + 24;
        }

        double wallAlong(double x, double z) {
            return Math.atan2(z, x) * wallR;
        }

        /** How many courses of the giant wall stand here: 7 (42 blocks), falling away course by course toward the arc's ends. */
        int wallRows(double x, double z, double arc) {
            return Math.max(0, Math.min(7, (int) Math.floor(8 * smoothstep(0.05, 0.6, arc))));
        }

        /** 0..1: how worn the wall's crown is here, in long stretches along the wall (never per block); 0 beside the Breach. */
        double crownDecay(double x, double z) {
            if (hasRift()) {
                double[] g = riftWorld(RIFT_N / 2.0, RIFT_N / 2.0);
                if (Math.hypot(x - g[0], z - g[1]) < 90) return 0;
            }
            return smoothstep(0.15, 0.55, n.noise(wallAlong(x, z) / 110.0, 4.4, 0.7));
        }

        /**
         * One 8-block section of the giant wall. The wall follows the rim's arc, but each section runs straight along
         * the x axis (where the rim runs more east-west) or the z axis, stepping in or out from the next section to
         * follow the curve: flat faces, never a diagonal of one-block jogs. {@code d}: signed distance across the
         * section from its centre line (positive outward); around a ring gate the sections share the gate's line.
         */
        record WallCell(boolean runX, long cell, double perp, double d) {
            /** The section's coordinate along its run where it starts. */
            double start() {
                return cell * STONE_LEN;
            }
        }

        WallCell wallCell(double x, double z) {
            boolean runX = Math.abs(z) >= Math.abs(x);   // the rim runs more east-west north of the diagonal
            double u = runX ? x : z;
            long cell = (long) Math.floor(u / STONE_LEN);
            double cu = (cell + 0.5) * STONE_LEN, perp = wallPerp(runX, cu);
            double[] g = nearGate(runX, cu);
            if (g != null && Math.abs(cu - g[0]) < 26) perp = g[1];
            Double rp = riftStraight(runX, cu);
            if (rp != null) {   // straight by the Gordo's wall, then easing back to the ring in a gentle slant
                double[] c = riftWorld(RIFT_N / 2.0, RIFT_WALL_Z);
                perp = lerp(rp, perp, smoothstep(RIFT_STRAIGHT_HALF - 60, RIFT_STRAIGHT_HALF, Math.abs(cu - c[0])));
            }
            return new WallCell(runX, cell, perp, (runX ? z : x) - perp);
        }

        /** Half-length of the straight stretch of giant wall around the Flutter Gordo's wall (blocks along the run). */
        static final double RIFT_STRAIGHT_HALF = 110;

        /**
         * Around the Flutter Gordo's room the giant wall runs straight along x, its inner face flush with the room's
         * wall face (template z {@link #RIFT_WALL_Z}), so the room's square wall meets it without diagonal jogs.
         * Returns that section's centre line (z), or null away from the room.
         */
        Double riftStraight(boolean runX, double cu) {
            if (!hasRift() || !runX) return null;
            double[] c = riftWorld(RIFT_N / 2.0, RIFT_WALL_Z);
            if (Math.abs(cu - c[0]) > RIFT_STRAIGHT_HALF) return null;
            return c[1] + WALL_HALF;
        }

        /** Where the (wobbling) centre line of the wall crosses the line at run coordinate cu: the other coordinate. */
        double wallPerp(boolean runX, double cu) {
            double p0 = Math.sqrt(Math.max(0, wallR * wallR - cu * cu));
            double px = runX ? cu : p0, pz = runX ? p0 : cu;
            double rc = wallR + 16 * n2.fbm(px + 50, pz - 50, 260, 1);
            return Math.sqrt(Math.max(0, rc * rc - cu * cu));
        }

        /** The ring gate nearest the section at run coordinate cu, as {run coordinate, centre-line coordinate}; null if none. */
        double[] nearGate(boolean runX, double cu) {
            double a = runX ? Math.acos(Math.max(-1, Math.min(1, cu / wallR))) : Math.asin(Math.max(-1, Math.min(1, cu / wallR)));
            long k = Math.round(a * wallR / 96 - 0.5);
            double ag = (k + 0.5) * 96 / wallR, gx = wallR * Math.cos(ag), gz = wallR * Math.sin(ag);
            if ((Math.abs(gz) >= Math.abs(gx)) != runX || !gateActive(k)) return null;
            double gu = runX ? gx : gz;
            return new double[]{gu, wallPerp(runX, gu)};
        }

        /**
         * Gate k stands at (k + 0.5) * 96 blocks along the rim, away from its ends, from the Breach, and from the straight
         * stretch of wall around the Breach (that wall stands in front of the rim, so a gate there would be buried in it).
         */
        boolean gateActive(long k) {
            double ag = (k + 0.5) * 96 / wallR, gx = wallR * Math.cos(ag), gz = wallR * Math.sin(ag);
            if (rimArc(gx, gz) < 0.6) return false;
            if (hasRift() && Math.abs(gz) >= Math.abs(gx)
                    && Math.abs(gx - riftWorld(RIFT_N / 2.0, RIFT_WALL_Z)[0]) < RIFT_STRAIGHT_HALF + 14) return false;
            return !hasRift() || riftEdge(gx, gz) > 40;
        }

        /**
         * The motifs carved into the wall's stones (SR2: the labyrinth's stones carry incised curves, rings and the
         * gate's triangle). Each is 11 x 5 blocks, the face of one stone inside its seams; '#' is carved. Rows top first.
         */
        static final String[][] STONE_MOTIFS = {
                {"....###....", "..##...##..", "..#..#..#..", "..##...##..", "....###...."},   // ring around a boss
                {".....#.....", "....#.#....", "...#...#...", "..#.....#..", ".#########."},   // the labyrinth's triangle
                {"..##....##.", ".#..#..#..#", "#....##....", "...........", "..........."},   // a wave
                {"...........", "#####.#####", "....#.#....", "#####.#####", "..........."},   // a band with a gap
                {"..#######..", "..#.....#..", "..#.###.#..", "..#...#....", "..#####...."},   // a squared spiral
                {"#.........#", ".#.......#.", "..#.....#..", "...#...#...", "....###...."},   // a chevron
        };

        /** The carved motif cell of one stone's face (fa, fy: blocks from the stone's lower-left corner, inside the seams). */
        boolean carvedCell(long id, int row, double fa, double fy) {
            double h = hash(0x5703L, (int) id, row);
            if (h > 0.55) return false;   // about half the stones are left plain
            String[] m = STONE_MOTIFS[(int) Math.floor(h / 0.55 * STONE_MOTIFS.length)];
            int mx = (int) Math.floor(fa) - 1, my = 4 - ((int) Math.floor(fy) - 1);
            if (mx < 0 || mx > 10 || my < 0 || my > 4) return false;
            if (hash(0x5704L, (int) id, row) < 0.5) mx = 10 - mx;   // some mirrored
            return m[my].charAt(mx) == '#';
        }

        int stoneRow(double y) {
            return (int) Math.floor((y - wallBase()) / STONE_H);
        }

        /** One stone's tone, the same over the whole stone: most mid lavender, some paler, a few rose-lit. */
        Mat stoneTone(long col, int row) {
            double h = hash(0x570EL, (int) col, row);
            return h < 0.55 ? Mat.SS_RUIN : h < 0.85 ? Mat.SS_RUIN_PALE : Mat.SS_RUIN_ROSE;
        }

        /**
         * The giant wall dressed the SR2 way: stones standing proud of the inner face, a crown of round-topped slabs of
         * uneven height, gates of three concentric rings of voussoirs (each ring a step further back: three layers
         * deep) framing a round recess, and great blocks fallen and tilted at the foot.
         */
        void wallRuins(Sculpt s) {
            double cxw = (s.x0 + s.x1) * 0.5, czw = (s.z0 + s.z1) * 0.5;
            double halfDiag = Math.hypot(s.x1 - s.x0, s.z1 - s.z0) * 0.5;
            if (Math.abs(Math.hypot(cxw, czw) - wallR) > halfDiag + 60) return;
            double base = wallBase();
            for (int axis = 0; axis < 2; axis++) {
                boolean runX = axis == 0;
                int u0 = (runX ? s.x0 : s.z0) - 40, u1 = (runX ? s.x1 : s.z1) + 40;
                for (long cell = Math.floorDiv(u0, (long) STONE_LEN); cell * STONE_LEN <= u1; cell++) {
                    double cu = (cell + 0.5) * STONE_LEN;
                    WallCell w = runX ? wallCell(cu, wallPerp(true, cu)) : wallCell(wallPerp(false, cu), cu);
                    if (w.runX() != runX) continue;
                    double cx = runX ? cu : w.perp(), cz = runX ? w.perp() : cu;
                    double arc = rimArc(cx, cz);
                    if (arc < 0.05) continue;
                    int rows = wallRows(cx, cz, arc);
                    double fx = runX ? cu : w.perp() - WALL_HALF, fz = runX ? w.perp() - WALL_HALF : cu;   // on the inner face
                    if (hasRift() && riftEdge(fx, fz) < 4) continue;
                    long id = cell * 2 + axis;
                    for (int row = 0; row < rows; row++) {
                        double ph = hash(0x5701L, (int) id, row);
                        if (ph > 0.45) continue;   // about one stone in two stands proud, by 1 to 3 blocks (SR2's jumbled blocks)
                        Mat tone = stoneTone(id, row);
                        double cy = base + row * STONE_H + STONE_H / 2.0, al = STONE_LEN / 2 - 0.45, ac = 1.2 + 4 * ph;
                        s.add(Shape.superquadric(runX ? cu : fx - 0.2, cy, runX ? fz - 0.2 : cu, runX ? al : ac, STONE_H / 2.0 - 0.35,
                                runX ? ac : al, 5, 5, 0, 0), c -> tone, 0);
                        if (row > 0 && hash(0x5705L, (int) id, row) < 0.18) {   // a few carry a round hole in their face
                            double off = hash(0x5706L, (int) id, row) * 6 - 3, out = ac + 0.2;
                            s.carve(Shape.sphere(runX ? cu + off : fx - 0.2 - out, cy, runX ? fz - 0.2 - out : cu + off, 1.7));
                        }
                    }
                    if (rows > 0) {   // the crown: a round-topped slab on every section, of uneven height
                        double worn = crownDecay(cx, cz), hh = hash(0x5702L, (int) id, rows);
                        if (hh < 0.7 * worn) continue;   // fallen from worn stretches
                        double top = base + rows * STONE_H;
                        double extra = Math.min(HEIGHT - 3 - top, 2 + 7 * hh * (1 - 0.6 * worn));
                        Mat tone = stoneTone(id, rows);
                        double al = STONE_LEN / 2 - 0.4, ac = WALL_HALF - 0.6;
                        s.add(Shape.superquadric(cx, top, cz, runX ? al : ac, extra, runX ? ac : al, 5, 2.4, 0, 0), c -> tone, 0);
                    }
                }
            }
            // ring gates, and great blocks fallen before the face around each of them
            double ac = Math.atan2(czw, cxw), span = (halfDiag + 60) / wallR;
            for (long k = (long) Math.floor((ac - span) * wallR / 96); k * 96 <= (ac + span) * wallR; k++) {
                double ag = (k + 0.5) * 96 / wallR, gx = wallR * Math.cos(ag), gz = wallR * Math.sin(ag);
                if (rimArc(gx, gz) < 0.05) continue;
                boolean runX = Math.abs(gz) >= Math.abs(gx);
                double gu = runX ? gx : gz, gp = wallPerp(runX, gu) - WALL_HALF;   // the gate's point on the inner face
                double fx = runX ? gu : gp, fz = runX ? gp : gu, nx = runX ? 0 : 1, nz = runX ? 1 : 0;   // n: outward
                if (gateActive(k)) ringGate(s, fx, fz, nx, nz, runX ? Math.PI / 2 : 0, k);
                SplittableRandom r = new SplittableRandom(seed ^ k * 0x9E3779B97F4A7C15L ^ 0xFA11L);
                int fallen = 2 + r.nextInt(3);
                for (int i = 0; i < fallen; i++) {
                    double side = range(r, -44, 44), out = range(r, 3, 16);
                    double bx = fx - nx * out + nz * side, bz = fz - nz * out + nx * side;
                    if (hasRift() && (riftEdge(bx, bz) < 6 || riftRoomDist(bx, bz) < 10)) continue;
                    if (routeDist(bx, bz) < ROUTE_HALF_WIDTH + 6) continue;
                    double len = range(r, 3, 5), h = range(r, 1.8, 2.8), dep = range(r, 1.8, 3);
                    Mat tone = r.nextDouble() < 0.6 ? Mat.SS_RUIN : Mat.SS_RUIN_PALE;
                    s.add(Shape.superquadric(bx, base + h * range(r, 0.3, 0.8), bz, dep, h, len, 5, 5,
                            r.nextDouble() * Math.PI, range(r, 0.15, 0.6)), c -> tone, 0);
                }
            }
        }

        /**
         * A gate on the wall's inner face at (fx, fz), facing -n: three concentric rings of voussoirs (outer radius
         * 14, then 11.1, then 8.4), each standing 1.6 blocks further back than the one before, the lowest part of each
         * sunk in the platform; inside the smallest ring the wall is cut back into a round recess. 28 across: SR2's 40
         * at the Grey Labyrinth's 70% (it used to be 46).
         */
        void ringGate(Sculpt s, double fx, double fz, double nx, double nz, double yaw, long id) {
            double base = wallBase(), cy = base + 4;
            // SR2's gate rings are the wall's boldest shape: big, each ring standing well proud of the one inside it
            double[][] rings = {{12.7, 2.6, 3.2}, {10, 2.2, 1.6}, {7.5, 1.8, 0}};   // radius, thickness, how far in front of the face
            double ca = Math.cos(yaw), sa = Math.sin(yaw);
            for (int i = 0; i < rings.length; i++) {
                double R = rings[i][0], t = rings[i][1], off = rings[i][2];
                double x = fx - nx * (off + 1.5), z = fz - nz * (off + 1.5);
                int segs = (int) Math.round(2 * Math.PI * R / 3.2);
                long ringId = id * 4 + i;
                Shape ring = new Shape(x, cy, z, yaw, 0, R + t + 1, R + t, R + t + 1) {
                    @Override
                    protected double local(double lx, double ly, double lz) {
                        return Math.max(Math.abs(Math.hypot(lz, ly) - R) - t / 2, Math.abs(lx) - 1.5);
                    }
                };
                s.add(ring, c -> {   // voussoirs: a darker joint between stones, each stone its own tone
                    double dx = c.x + 0.5 - x, dz = c.z + 0.5 - z, lz = -dx * sa + dz * ca, ly = c.y + 0.5 - cy;
                    double u = (Math.atan2(ly, lz) + Math.PI) / (2 * Math.PI) * segs, f = u - Math.floor(u);
                    if (f < 0.1 || f > 0.9) return Mat.SS_RUIN_SEAM;
                    return stoneTone(ringId * 64 + (long) Math.floor(u), 99);
                }, 0);
            }
            double rx = fx + nx, rz = fz + nz, floorY = Math.floor(base) + 1;
            s.carve(new Shape(rx, cy, rz, yaw, 0, 8, 7, 8) {
                @Override
                protected double local(double lx, double ly, double lz) {
                    return Math.max(Math.max(Math.hypot(lz, ly) - 6.5, Math.abs(lx) - 3), floorY - (cy + ly));
                }
            });
        }

        /**
         * The weathered ancient stone arch over the north route where it starts down the golden rise into the forest:
         * a half ring of banded sandstone 30 blocks across, its legs well off the path.
         */
        void northGate(Sculpt s) {
            double[] a = ROUTES[2][2], b = ROUTES[2][3];
            double gx = Double.NaN, gz = 0;
            for (int i = 0; i <= 60; i++) {   // the first point down from the top where the rise is half way
                double t = i / 60.0, x = lerp(b[0], a[0], t), z = lerp(b[1], a[1], t);
                if (northU(x, z) < 0.5) { gx = x; gz = z; break; }
            }
            if (Double.isNaN(gx) || Math.abs(gx - (s.x0 + s.x1) * 0.5) > 120 || Math.abs(gz - (s.z0 + s.z1) * 0.5) > 120) return;
            double yaw = Math.atan2(b[1] - a[1], b[0] - a[0]) + Math.PI / 2;   // the ring stands across the route
            double major = 15, minor = 3.4, y = Math.floor(plain(gx, gz)) - 1;
            Shape arch = Shape.ragged(Shape.wobble(Shape.arch(gx, y, gz, major, minor, yaw, -1), n2, 6, 0.7), 0xA7DL, 0.35);
            s.add(arch, capped(arch, c -> Mat.SS_GOLD_SAND, Mat.SS_SANDSTONE, 0.7, this::sandstone), 0);
            for (int side = -1; side <= 1; side += 2) {   // footing boulders where the legs meet the rise
                double fx = gx + Math.cos(yaw) * major * side, fz = gz + Math.sin(yaw) * major * side;
                Shape foot = Shape.wobble(Shape.superquadric(fx, Math.floor(plain(fx, fz)), fz, 5.5, 4, 5, 2.4, 2.6, yaw, 0), n2, 5, 0.8);
                s.add(foot, capped(foot, c -> Mat.SS_GOLD_SAND, Mat.SS_SANDSTONE, 0.7, this::sandstone), 1.5);
            }
        }

        boolean onGiantWall(double x, double z) {
            return giantWall(x, z) > (ROUTE_A ? plain(x, z) : forms.over(x, z, plain(x, z))) + 0.5;
        }

        @Override
        public Landforms.Kind landform(int x, int z) {
            return ROUTE_A ? Landforms.Kind.GROUND : forms.kind(x, z, plain(x, z));
        }

        /** Positive on the pink (Sunset) side, negative on the blue (Sunrise) side. */
        double side(double x, double z) {
            Sculpt.Height o = sideOverride;
            if (o != null) return o.at(x, z);
            return x * nx + z * nz + 18 * n2.fbm(x, z, 70, 2);
        }

        /** Within 3 blocks of the seam the two colours interleave block by block instead of meeting on a hard line. */
        boolean pink(double x, double z) {
            double sd = side(x, z);
            if (Math.abs(sd) >= 3) return sd >= 0;
            return sd + 3 * (2 * hash(0x5EA3L, (int) Math.floor(x), (int) Math.floor(z)) - 1) >= 0;
        }

        /** Domain warp (route A): contours bent by two noise octaves so shores and cliff edges never run straight. */
        double wx(double x, double z) {
            return x + 32 * n.fbm(x + 911, z - 433, 200, 2) + 8 * n2.fbm(x - 57, z + 12, 50, 1);
        }

        double wz(double x, double z) {
            return z + 32 * n.fbm(x - 271, z + 655, 200, 2) + 8 * n2.fbm(x + 13, z - 7, 50, 1);
        }

        /** Two rounded cliff steps of {@link #CLIFF_STEP} at 0.3 and 0.68 of {@code u} (0..1); ramps where {@code ramp} is 1. */
        static double steps(double u, double ramp) {
            double w = lerp(0.015, 0.22, ramp);   // off route: an 11-block rise over ~5 blocks; on route: a long ramp
            return CLIFF_STEP * (smoothstep(0.3 - w, 0.3 + w, u) + smoothstep(0.68 - w, 0.68 + w, u));
        }

        /** 0..1 across the golden north's rise (0 at the forest edge, 1 on the top), after the warp. */
        double northU(double x, double z) {
            return (northZ + 300 - (z + 45 * n2.fbm(x + 900, z, 120, 2) + 10 * n.fbm(x - 77, z + 31, 30, 1))) / 180;
        }

        /** 0..1 across the south platform's rise toward the giant wall, after the warp. */
        double southU(double x, double z) {
            double r = Math.hypot(x, z) + 30 * n2.fbm(x - 400, z + 700, 140, 2) + 8 * n.fbm(x + 5, z - 9, 30, 1);
            return (r - (wallR - 200)) / 100;
        }

        /** The marsh itself, before walls and plateaus. */
        double plain(double x, double z) {
            if (ROUTE_A) return plainA(x, z);
            double h = sea + 1.4 + 1.8 * n.fbm(x, z, 24, 2) + 1.4 * n.fbm(x, z, 70, 1);
            double d = heartDist(x, z);
            if (d < 90) h += 7 * (1 - smoothstep(18, 90, d));   // the great tree's knoll
            double nt = northT(x, z);
            if (nt > 0) {   // golden heights: broad sandstone terraces stepping gently down to the south
                double cliff = sea + 22 + 3 * n.fbm(x + 300, z, 60, 2);
                double b = lerp(h, cliff, nt);
                h = lerp(b, terrace(b, 5, 0.3), smoothstep(0.02, 0.3, nt));
            }
            double st = southT(x, z);
            if (st > 0) {   // the high platform before the giant wall
                double plat = sea + 24 + 2 * n.fbm(x, z - 300, 50, 2);
                double b = lerp(h, plat, st);
                h = lerp(b, terrace(b, 6, 0.3), smoothstep(0.02, 0.3, st));
            }
            return h;
        }

        /**
         * Route A ground: the twin marsh on warped contours; the golden north and the south platform climb in two
         * steps of {@link #CLIFF_STEP} (steep rounded cliffs off the routes, ramps on them); the route corridors never
         * wade (a low causeway over the water); the rift room's footprint is flat at its floor.
         */
        double plainA(double x, double z) {
            double ax = wx(x, z), az = wz(x, z);
            double h = sea + 1.4 + 1.8 * n.fbm(ax, az, 24, 2) + 1.4 * n.fbm(ax, az, 70, 1);
            double d = heartDist(x, z);
            if (d < 90) h += 7 * (1 - smoothstep(18, 90, d));   // the great tree's knoll
            if (!laid) return h;
            double rp = ramp(x, z);
            if (northT(x, z) > 0) {
                double u = northU(x, z);
                double top = sea + 2 + steps(u, rp) + 2.5 * n.fbm(x + 300, z, 60, 2) * smoothstep(0.7, 1, u);
                h = Math.max(h, lerp(h, top, smoothstep(0, 0.25, u)));   // the marsh keeps its pools below the rise
            }
            double arc = rimArc(x, z);
            if (arc > 0) {
                double u = southU(x, z);
                double top = sea + 2 + steps(u, rp) * smoothstep(0.05, 0.5, arc) + 1.5 * n.fbm(x, z - 300, 50, 2) * smoothstep(0.7, 1, u);
                h = Math.max(h, lerp(h, top, smoothstep(0, 0.25, u)));
            }
            double cw = 1 - smoothstep(ROUTE_HALF_WIDTH, ROUTE_HALF_WIDTH + 8, routeDist(x, z));
            if (cw > 0) h = Math.max(h, lerp(h, sea + 2.2, cw));   // causeway over the marsh pools
            double rd = riftRoomDist(x, z);
            if (rd < 14) h = lerp(riftFloor + 1, h, smoothstep(0, 14, rd));
            if (hasGordoCaves()) {
                double cl = caveLegDist(x, z);
                if (cl < 10) h = lerp(gcFloor + 1, h, smoothstep(3, 10, cl));   // the walk out of the cave, level with its floor
                h = Math.max(h, knoll(x, z));
            }
            return h;
        }

        // ---- rock mountains, ridges and outcrops in the marsh (SR2's zoneStrand: clusters of round-topped rocks), see EmberCrags

        private EmberCrags crags;

        /** The rock country laid by {@link #withCrags}, or null; for the tests. */
        EmberCrags crags() {
            return crags;
        }

        /**
         * Lays SR2's rock clusters over the twin marsh; call after the layout, the rift and the Gordo caves are set. The
         * routes, the great tree, the Midday Trees, the golden north and the platform before the giant wall stay clear.
         *
         * @param keep {x, z, radius} of the buildings whose ground stays as it is
         * @param mountains {x, z, foot radius, height over the marsh}
         * @param ridges {x, z, radius, from, to (radians), half width, height}
         * @param share how much of the height at (x, z) is this zone's own, see {@link EmberCrags.Land#share}
         */
        public StarlightStrand withCrags(double[][] keep, double[][] mountains, double[][] ridges, java.util.function.DoubleBinaryOperator share) {
            EmberCrags.Land land = new EmberCrags.Land() {
                @Override
                public double plateau(double x, double z) {
                    return Math.max(sea, plain(x, z));
                }

                @Override
                public double toCanyon(double x, double z, boolean slot) {
                    return 80;   // no gorges in the marsh
                }

                @Override
                public double room(double x, double z) {
                    double d = Math.min(200, heartDist(x, z) - 46);
                    d = Math.min(d, Math.min(-northU(x, z) * 180, -southU(x, z) * 100) - 4);
                    d = Math.min(d, Math.min(routeDist(x, z) - ROUTE_HALF_WIDTH - 5, Math.min(riftRoomDist(x, z) - 40, gcDist(x, z) - KNOLL_R - 10)));
                    for (double[] k : keep) d = Math.min(d, Math.hypot(x - k[0], z - k[1]) - k[2]);
                    if (d < 5) return d;
                    int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
                    for (int[] t : middayTrees(ix - 60, iz - 60, ix + 60, iz + 60)) d = Math.min(d, Math.hypot(x - t[0], z - t[1]) - 20);
                    return d;
                }

                @Override
                public double share(double x, double z) {
                    return share.applyAsDouble(x, z);
                }
            };
            java.util.List<EmberCrags.Mountain> ms = new java.util.ArrayList<>();
            for (double[] m : mountains) ms.add(new EmberCrags.Mountain(m[0], m[1], m[2], m[3]));
            java.util.List<EmberCrags.Ridge> rs = new java.util.ArrayList<>();
            for (double[] g : ridges) rs.add(new EmberCrags.Ridge(g[0], g[1], g[2], g[3], g[4], g[5], g[6]));
            crags = new EmberCrags(seed, land, ms, rs, HEIGHT - 6, false, 1);
            return this;
        }

        /**
         * The rock of the crags: its side's pink or blue at the foot, chalk white above, and one thin coloured seam in the white.
         * The beds belong to the whole mountain and rise and fall gently, so they run on from one rock to the next (SR2's rocks
         * go from blue to pale toward the top, 0:50:50 of the walkthrough). A dome has one colour.
         *
         * @param up the height over the land under the crags
         */
        private Mat slabRock(EmberCrags.Slab s, int x, int z, double up, double[] bed) {
            if (bed[0] != x || bed[1] != z) {   // how high the coloured foot reaches: once a column
                bed[0] = x;
                bed[1] = z;
                bed[2] = 9 + 11 * n2.fbm(x + 77, z - 31, 58, 2);
            }
            boolean white = s.dome() > 0 ? s.tone() % 3 > 0 : up > bed[2] && (up < bed[2] + 8 || up > bed[2] + 10);
            return white ? Mat.SS_WHITE_ROCK : pink(x, z) ? Mat.SS_PINK_ROCK : Mat.SS_BLUE_ROCK;
        }

        double ground(double x, double z) {
            double h = openLand(x, z);
            return crags == null ? h : Math.max(h, crags.apply(x, z, h));
        }

        /** The ground without the rock country. */
        double openLand(double x, double z) {
            if (ROUTE_A) return Math.max(Math.min(plain(x, z), riftCap(x, z)), giantWall(x, z));
            return Math.max(forms.over(x, z, plain(x, z)), giantWall(x, z));
        }

        /** Warm golden sandstone of the north heights, in weathered bands. */
        Mat sandstone(Sculpt.Cell c) {
            return band(n, c, 3, Mat.SS_SANDSTONE, Mat.SS_SANDSTONE_AMBER, Mat.SS_SANDSTONE, Mat.SS_SANDSTONE_ROSE);
        }

        /** The giant wall: dark courses low, pale high, gilded bands; gold and glow thicken around the breach. */
        Mat wallBrick(Sculpt.Cell c) {
            if (ROUTE_A) {
                // big smooth stones in running bond, one tone per stone, a darker seam on each stone's lower and left
                // edges; along the Breach the crack's faces glow in veins
                double e = riftEdge(c.x + 0.5, c.z + 0.5);
                if (e > 0 && e < 1.6 && n2.noise(c.x / 3.0, c.y / 6.0, c.z / 3.0) > 0.05) return Mat.SS_STAR_GLOW;
                WallCell w = wallCell(c.x + 0.5, c.z + 0.5);
                int row = stoneRow(c.y);
                double fy = c.y - wallBase() - row * STONE_H, fa = (w.runX() ? c.x : c.z) - w.start();
                long id = w.cell() * 2 + (w.runX() ? 0 : 1);
                // SR2's stones meet in soft pale joints; only about one stone in four keeps a dark seam
                Mat seam = hash(0x5EA1L, (int) id, row) < 0.25 ? Mat.SS_RUIN_SEAM : Mat.SS_RUIN_PALE;
                if (fy < 1) return seam;   // each section a stack of stones, seams between
                if (fa < 1) {   // the joint with the section before, unless this end stands out on its own past a step
                    double bx = c.x + 0.5 - (w.runX() ? 1 : 0), bz = c.z + 0.5 - (w.runX() ? 0 : 1);
                    if (Math.abs(wallCell(bx, bz).d()) <= WALL_HALF) return seam;
                }
                if (Math.abs(w.d()) > WALL_HALF - 1.2 && carvedCell(id, row, fa, fy)) return Mat.SS_RUIN_CARVING;   // on the faces only
                Mat tone = stoneTone(id, row);
                return fy >= STONE_H - 1 ? Mat.SS_RUIN_PALE : tone;   // the lit, bevelled top edge of every stone
            }
            double nearBreach = 1 - smoothstep(60, 150, Math.hypot(c.x - breachX, c.z - breachZ));
            if (nearBreach > 0 && c.hash() < 0.06 * nearBreach) return Mat.SS_STAR_GLOW;
            if (c.hash() < 0.02 + 0.3 * nearBreach) return Mat.LAB_GILDED_BRICK;
            if (Math.floorMod(c.y, 12) == 0) return Mat.LAB_GILDED_BRICK;
            double y = c.y + 3 * n2.noise(c.x / 9.0, c.y / 7.0, c.z / 9.0);
            return y < sea + 18 ? Mat.LAB_DARK_BRICK : y < sea + 46 ? Mat.LAB_STONE_BRICK : Mat.LAB_PALE_BRICK;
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

        /** SR2's chalk-white Strand rock, banded with its side's pink or blue. */
        Mat chalk(Sculpt.Cell c) {
            return pink(c.x, c.z) ? band(n, c, 3, Mat.SS_WHITE_ROCK, Mat.SS_WHITE_ROCK, Mat.SS_PINK_ROCK, Mat.SS_WHITE_ROCK, Mat.SS_MAGENTA_ROCK)
                    : band(n, c, 3, Mat.SS_WHITE_ROCK, Mat.SS_WHITE_ROCK, Mat.SS_BLUE_ROCK, Mat.SS_WHITE_ROCK, Mat.SS_CYAN_ROCK);
        }

        /** True where a boulder cluster or tree of footprint {@code rad} may stand: the open marsh, off routes and landmarks. */
        boolean openGround(double x, double z, double rad) {
            if (heartDist(x, z) < rad + 34) return false;
            if (!laid) return true;
            return northT(x, z) < 0.15 && southT(x, z) < 0.15 && giantWall(x, z) == Double.NEGATIVE_INFINITY
                    && routeDist(x, z) > rad + ROUTE_HALF_WIDTH + 3 && riftRoomDist(x, z) > rad + 20 && gcDist(x, z) > rad + KNOLL_R + 4;
        }

        /** Trees and plants stay off route corridors and the rift room (route A), or off walls and stairs (before). */
        boolean keepClear(double x, double z) {
            if (!ROUTE_A) return forms.keepClear(x, z, plain(x, z));
            return routeDist(x, z) < ROUTE_HALF_WIDTH + 2 || riftRoomDist(x, z) < 22 || riftCap(x, z) < riftFloor + 10   // and the cleft
                    || gcDist(x, z) < GC_CAVERN_R + 6;   // and the cave's roof and skylight
        }

        /** Clusters of 2-5 overlapping rounded chalk boulders (superellipsoids, smooth-blended) across the marsh. */
        void chalkBoulders(Sculpt s) {
            forCells(s, 64, 44, 51, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.62) return;
                double x = ox + range(r, 10, sz - 10), z = oz + range(r, 10, sz - 10);
                int count = 2 + r.nextInt(4);
                double scale = range(r, 0.8, 1.25), a = r.nextDouble() * Math.PI * 2;
                if (!openGround(x, z, 14 * scale) || crags != null && crags.rise(x, z) > 0) return;   // the mountains have their own rocks
                double baseY = Math.floor(ground(x, z));
                for (int k = 0; k < count; k++) {
                    double rx = range(r, 7, 13) * scale, rz = range(r, 5, 10) * scale, ry = range(r, 5, 11) * scale;
                    double off = k == 0 ? 0 : range(r, 0.5, 0.95) * Math.max(rx, rz), ang = a + k * range(r, 1.6, 2.6);
                    double lift = range(r, -0.1, 0.3), yaw = r.nextDouble() * Math.PI;
                    double bx = x + Math.cos(ang) * off, bz = z + Math.sin(ang) * off;
                    if (!openGround(bx, bz, Math.max(rx, rz))) continue;
                    double by = Math.min(baseY, Math.floor(ground(bx, bz))) + ry * lift;
                    Shape b = Shape.wobble(Shape.superquadric(bx, by, bz, rx, ry, rz, 2.4, 2.8, yaw, 0), n2, 14, 1.2);
                    s.add(b, capped(b, this::grass, Mat.DIRT, 0.6, this::chalk), 3);
                }
            });
        }

        /** One exploration cave: its open air (cavern lobes, then tunnel pieces) and the rock formations in it. */
        public record Cave(Shape[] air, Shape[] rock) {
            /** The cavern's heart (the central lobe's centre, kit-local y). */
            public double[] centre() {
                Shape lobe = air[0];
                return new double[]{lobe.cx, lobe.cy, lobe.cz};
            }
        }

        static boolean inside(java.util.List<Shape> shapes, double x, double y, double z) {
            for (Shape p : shapes) if (p.dist(x, y, z) < 0) return true;
            return false;
        }

        /**
         * Exploration caves in the golden north, carved the way vanilla carves its caves: a "cheese" cavern of 3-5
         * noise-warped lobes under the top step (an uneven roof that keeps at least 2 blocks of rock under the top),
         * stalactites hanging from that roof and stalagmites rising from the floor, and a "worm" tunnel that wanders
         * down the rise, swelling and pinching, until it breaks out of the upper cliff onto the lower step's ledge.
         * The same caves are found again by {@link #decorate}.
         */
        java.util.List<Cave> caves(Sculpt s) {
            return caves(s.x0, s.z0, s.x1, s.z1);
        }

        /** The caves near an area (world x, z); each cave's first air shape is its cavern's central lobe. */
        public java.util.List<Cave> caves(int x0, int z0, int x1, int z1) {
            java.util.List<Cave> out = new java.util.ArrayList<>();
            if (!laid) return out;
            forCells(seed, x0, z0, x1, z1, 90, 70, 0xCA7EL, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.8) return;
                // one cave per cell column at most: pick x, then find the band under the top step (u 0.77-0.87)
                double x = ox + range(r, 15, sz - 15), want = range(r, 0.77, 0.87), z = Double.NaN;
                for (double zz = oz; zz < oz + sz; zz += 1) {
                    if (Math.abs(northU(x, zz) - want) < 0.006) { z = zz; break; }
                }
                if (Double.isNaN(z) || northT(x, z) < 0.9 || routeDist(x, z) < 30) return;
                double floor = sea + 2 + CLIFF_STEP;            // the lower step's ledge (ground value)
                double roof = sea + 2 + 2 * CLIFF_STEP - 3.2;   // highest the cavern may reach
                java.util.List<Shape> air = new java.util.ArrayList<>(), rock = new java.util.ArrayList<>();
                int lobes = 3 + r.nextInt(3);
                double[][] lobe = new double[lobes][];
                for (int k = 0; k < lobes; k++) {
                    double a = r.nextDouble() * Math.PI * 2, d = k == 0 ? 0 : range(r, 5, 10);
                    double lx = x + Math.cos(a) * d, lz = z + Math.sin(a) * d;
                    double rx = range(r, 5, 8.5), rz = range(r, 4.5, 7.5), ry = range(r, 3.2, 4.4);
                    double cy = Math.min(floor - 0.8 + ry * range(r, 0.75, 1.0), roof - ry - 1.6);
                    lobe[k] = new double[]{lx, cy, lz, rx, ry, rz};
                    air.add(Shape.ragged(Shape.wobble(Shape.wobble(Shape.superquadric(lx, cy, lz, rx, ry, rz, 2, 2, r.nextDouble() * Math.PI, 0),
                            n2, 4.5, 1.6), n, 2.2, 0.8), 0xCA7E1L, 0.45));   // broken rock walls
                }
                // the worm tunnel: heads down the rise with a wandering heading, radius 2.4-3.6, floor rising and dipping
                double px = x, pz = z, rad = 3.0, py = floor + rad - 0.4, wander = 0;
                for (int k = 0; k < 20; k++) {
                    double gx = northU(px + 2, pz) - northU(px - 2, pz), gz = northU(px, pz + 2) - northU(px, pz - 2);
                    wander = Math.max(-0.8, Math.min(0.8, wander + range(r, -0.35, 0.35)));
                    double h = Math.atan2(-gz, -gx) + wander, step = range(r, 4, 6);
                    double nr = Math.max(2.4, Math.min(3.6, rad + range(r, -0.5, 0.5)));
                    double ny = floor + nr - 0.4 + range(r, -0.6, 0.6);
                    double nx = px + Math.cos(h) * step, nz = pz + Math.sin(h) * step;
                    air.add(Shape.ragged(Shape.wobble(Shape.wobble(Shape.capsule(px, py, pz, nx, ny, nz, rad, nr), n2, 3.5, 0.9), n, 2.0, 0.55),
                            0xCA7E2L, 0.35));
                    px = nx;
                    pz = nz;
                    py = ny;
                    rad = nr;
                    if (northU(px, pz) < 0.6) break;
                }
                // stalactites from the cavern roof (and every third one a stalagmite from its floor)
                int drips = 7 + r.nextInt(6);
                for (int k = 0; k < drips; k++) {
                    double[] l = lobe[r.nextInt(lobes)];
                    double a = r.nextDouble() * Math.PI * 2, d = Math.sqrt(r.nextDouble()) * 0.7;
                    double qx = l[0] + Math.cos(a) * l[3] * d, qz = l[2] + Math.sin(a) * l[5] * d;
                    double top = Double.NaN, bottom = Double.NaN;
                    for (double y = roof + 2; y >= floor - 4; y -= 0.5) {
                        if (inside(air, qx, y, qz)) {
                            if (Double.isNaN(top)) top = y;
                            bottom = y;
                        } else if (!Double.isNaN(top)) break;
                    }
                    if (Double.isNaN(top) || top - bottom < 4.5) continue;
                    double len = Math.min(range(r, 1.5, 3.8), (top - bottom) * 0.4);
                    if (k % 3 == 2) rock.add(Shape.capsule(qx, bottom - 1, qz, qx, bottom + len, qz, range(r, 0.9, 1.3), 0.25));
                    else rock.add(Shape.capsule(qx, top + 1, qz, qx, top + 0.5 - len, qz, range(r, 0.8, 1.2), 0.2));
                }
                out.add(new Cave(air.toArray(new Shape[0]), rock.toArray(new Shape[0])));
            });
            return out;
        }

        /** Cave rock for stalactites and walls: SR2's lavender cave wall with its blue-grey and violet bands. */
        Mat caveRock(int x, int y, int z) {
            return sr2Cave(x, y, z, CaveFace.WALL);
        }

        /**
         * Dresses the caves like vanilla's: no grass or soil inside (walls turn to sandstone and calcite flowstone),
         * tuff and coarse-dirt rubble on the floors, a few glow shrooms on the floor and pearl froglights in the roof.
         */
        void caveDress(Sculpt s) {
            for (Cave cave : caves(s)) {
                java.util.List<Shape> air = java.util.Arrays.asList(cave.air());
                double ax0 = Double.MAX_VALUE, ax1 = -Double.MAX_VALUE, az0 = Double.MAX_VALUE, az1 = -Double.MAX_VALUE, ay0 = Double.MAX_VALUE, ay1 = -Double.MAX_VALUE;
                for (Shape p : air) {
                    ax0 = Math.min(ax0, p.cx - p.bx); ax1 = Math.max(ax1, p.cx + p.bx);
                    az0 = Math.min(az0, p.cz - p.bz); az1 = Math.max(az1, p.cz + p.bz);
                    ay0 = Math.min(ay0, p.cy - p.by); ay1 = Math.max(ay1, p.cy + p.by);
                }
                int xa = Math.max(s.x0, (int) Math.floor(ax0) - 1), xb = Math.min(s.x1, (int) Math.ceil(ax1) + 1);
                int za = Math.max(s.z0, (int) Math.floor(az0) - 1), zb = Math.min(s.z1, (int) Math.ceil(az1) + 1);
                int ya = Math.max(1, (int) Math.floor(ay0) - 1), yb = Math.min(s.height - 2, (int) Math.ceil(ay1) + 1);
                dressCave(s, xa, xb, za, zb, ya, yb, (x, y, z) -> inside(air, x, y, z));
            }
        }

        interface AirTest {
            /** True where (continuous x, y, z) is in the cave's air. */
            boolean at(double x, double y, double z);
        }

        /** Dresses the cave walls, floors and roofs in a box (see {@link #caveDress}). */
        void dressCave(Sculpt s, int xa, int xb, int za, int zb, int ya, int yb, AirTest air) {
            {
                for (int x = xa; x <= xb; x++) {
                    for (int z = za; z <= zb; z++) {
                        for (int y = ya; y <= yb; y++) {
                            Mat m = s.get(x, y, z);
                            if (m == Mat.AIR) {
                                // the Gordo cave keeps its room clear: nothing on its stage (statues, door, portal, node, Gordos)
                                if (air.at(x + 0.5, y + 0.5, z + 0.5) && s.get(x, y - 1, z).solid() && s.get(x, y + 1, z) == Mat.AIR
                                        && gcDist(x + 0.5, z + 0.5) > GC_STAGE_R + 0.5
                                        && hash(0xC1, x, z) < (gcDist(x, z) > KNOLL_R + 4 ? 0.11 : 0.07)) {
                                    double k = hash(0xC3, x, z);
                                    s.set(x, y, z, k < 0.6 ? (pink(x, z) ? Mat.GLOW_SHROOM_PINK : Mat.GLOW_SHROOM_BLUE) : k < 0.88 ? Mat.SS_SPIRAL_SHROOM : Mat.STAR_BLOOM);
                                }
                                continue;
                            }
                            if (!m.solid()) continue;
                            boolean below = s.get(x, y - 1, z) == Mat.AIR && air.at(x + 0.5, y - 0.5, z + 0.5);
                            boolean above = s.get(x, y + 1, z) == Mat.AIR && air.at(x + 0.5, y + 1.5, z + 0.5);
                            boolean side = !below && !above && (
                                    s.get(x + 1, y, z) == Mat.AIR && air.at(x + 1.5, y + 0.5, z + 0.5)
                                    || s.get(x - 1, y, z) == Mat.AIR && air.at(x - 0.5, y + 0.5, z + 0.5)
                                    || s.get(x, y, z + 1) == Mat.AIR && air.at(x + 0.5, y + 0.5, z + 1.5)
                                    || s.get(x, y, z - 1) == Mat.AIR && air.at(x + 0.5, y + 0.5, z - 0.5));
                            if (!below && !above && !side) continue;
                            if (above) {
                                s.set(x, y, z, sr2Cave(x, y, z, CaveFace.FLOOR));
                            } else if (below) {
                                s.set(x, y, z, sr2Cave(x, y, z, CaveFace.ROOF));
                            } else {
                                s.set(x, y, z, caveRock(x, y, z));
                            }
                        }
                    }
                }
            }
        }

        private static final double[] MANGROVE_LIFT = {5.0, 5.5, 4.6};   // big.py's mangrove(): how high each one's trunk begins

        /**
         * Starlight mangroves (spec 三.3: 12-18 tall): the trunk stands 4.5-5.5 blocks up on 6-7 arching aerial roots, so
         * a player walks upright under it (3-4 clear blocks between the roots); a wide umbrella crown in its side's
         * colour (blue in the west, pink in the east) with lower side crowns, and thick root walkways slung between
         * neighbouring trees at crown-base height. They stand in the low marsh. The wood is baked (big.py).
         */
        java.util.List<double[]> mangroves(Sculpt s) {
            java.util.List<double[]> stand = new java.util.ArrayList<>();   // x, z, ground y, lift, trunk top
            forCells(s, 22, 44, 0x3A9L, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.66) return;
                // in the middle of its cell, so that two neighbours' crowns do not grow into each other
                double x = Math.floor(ox + range(r, 8, sz - 8)) + 0.5, z = Math.floor(oz + range(r, 8, sz - 8)) + 0.5;
                // the real ground (the kit blends into the topology toward the coast, where the marsh is lowest)
                int ix = (int) Math.floor(x), iz = (int) Math.floor(z);
                if (s.weight(ix, iz) < 0.3 || !openGround(x, z, 7) || nearPortalRing(x, z, RING_WOOD)) return;
                double g = s.blendedGround(ix, iz);
                if (g > sea + 3.2 || g < sea - 2) return;
                double y = Math.max(Math.floor(g), sea + 1);
                if (s.surface(ix, iz).y() > y + 2) return;   // inside a rock terrace: the trunk would be buried and only its crown stick out
                int shape = r.nextInt(3), facing = r.nextInt(4), cx = ix, cz = iz, cy = (int) y;
                double lift = MANGROVE_LIFT[shape], ty = TreeShapes.grow(s, TreeShapes.Kind.SS_MANGROVE, shape, facing, cx, cy, cz, null)[1];
                Mat leaf = leaves(x, z);
                boolean first = true;
                s.crown(true);
                for (double[] c : TreeShapes.crown(TreeShapes.Kind.SS_MANGROVE, shape, facing, cx, cy, cz)) {   // the wide umbrella, then the lower side crowns
                    s.stamp(Shape.ragged(Shape.wobble(Shape.superquadric(c[0], c[1], c[2], c[3], c[4], c[5], 2.2, 2.4, 0, 0), n2, first ? 5 : 4, first ? 0.9 : 0.5),
                            first ? 0x3AAL : 0x3ABL, first ? 0.45 : 0.4), leaf, false);
                    first = false;
                }
                s.crown(false);
                stand.add(new double[]{x, z, y, lift, ty});
            });
            // root walkways: a thick root slung between two neighbouring trees, sagging in the middle, wide enough to walk
            for (int i = 0; i < stand.size(); i++) {
                for (int j = i + 1; j < stand.size(); j++) {
                    double[] p = stand.get(i), q = stand.get(j);
                    double d = Math.hypot(p[0] - q[0], p[1] - q[1]);
                    if (d < 9 || d > 21) continue;
                    if (hash(0x3ACL, (int) Math.floor(p[0] + q[0]), (int) Math.floor(p[1] + q[1])) > 0.55) continue;   // symmetric in the pair
                    double ya = p[2] + p[3] + 2.5, yb = q[2] + q[3] + 2.5;
                    double mx = (p[0] + q[0]) / 2, mz = (p[1] + q[1]) / 2, my = (ya + yb) / 2 - Math.min(1.8, d * 0.09);
                    double ux = (q[0] - p[0]) / d * 1.9, uz = (q[1] - p[1]) / d * 1.9;   // from bark to bark, not through the trunks
                    s.stamp(Shape.capsule(p[0] + ux, ya, p[1] + uz, mx, my, mz, 1.05, 0.95), Mat.CHERRY_WOOD, false);
                    s.stamp(Shape.capsule(mx, my, mz, q[0] - ux, yb, q[1] - uz, 0.95, 1.05), Mat.CHERRY_WOOD, false);
                }
            }
            return stand;
        }

        /**
         * Moondew flowers on the pink side (SR2: they open only at night and give one Moondew Nectar each): sparse on
         * pink tree crowns and rock tops, thick around the Flutter Gordo at the labyrinth rift, which only eats nectar.
         */
        void moondew(Sculpt s) {
            double[] gordo = hasRift() ? riftWorld(16, 20.6) : null;   // the Flutter Gordo on its platform
            for (int x = s.x0; x <= s.x1; x++) {
                for (int z = s.z0; z <= s.z1; z++) {
                    if (!pink(x, z)) continue;
                    int y = s.top(x, z);
                    if (y < 0 || y + 1 >= s.height) continue;
                    Mat above = s.get(x, y + 1, z);
                    if (above != Mat.AIR && (above.solid() || above.fluid())) continue;
                    Mat t = s.get(x, y, z);
                    double p = t == Mat.SS_PINK_LEAVES ? 0.02
                            : t == Mat.SS_PINK_GRASS || t == Mat.SS_PINK_ROCK || t == Mat.SS_WHITE_ROCK || t == Mat.SS_MAGENTA_ROCK ? 0.002 : 0;
                    if (gordo != null && p > 0) {
                        double d = Math.hypot(x + 0.5 - gordo[0], z + 0.5 - gordo[1]);
                        if (d < 48) p += 0.05 * (1 - d / 48);
                    }
                    if (p > 0 && riftRoomDist(x, z) > 0 && hash(0x300DL, x, z) < p) s.set(x, y + 1, z, Mat.MOONDEW);
                }
            }
        }

        @Override
        Sculpt prepare(int x0, int z0, int x1, int z1, Sculpt.Feather feather) {
            Sculpt s = new Sculpt(x0, z0, x1, z1, HEIGHT, sea, seed).feather(feather);
            int[] at = {Integer.MIN_VALUE, Integer.MIN_VALUE};
            Landforms.Kind[] kind = {Landforms.Kind.GROUND};
            int[] region = {0};   // 0 forest, 1 golden heights, 2 old paving, 3 giant wall
            EmberCrags.Column rocks = new EmberCrags.Column();   // the sculptor goes through one column at a time
            double[] bed = {Double.NaN, 0, 0};   // the rock beds of one column, see slabRock
            s.ground(this::ground, c -> {
                if (crags != null) {
                    crags.column(rocks, c.x, c.z, this::openLand);
                    EmberCrags.Slab slab = crags.rockFor(rocks, c.y);
                    if (slab != null && (slab.dome() > 0 || c.depth > 1 || c.slope > 1.4 || c.y < rocks.top - 3)) return slabRock(slab, c.x, c.z, c.y - rocks.base, bed);
                }
                if (c.x != at[0] || c.z != at[1]) {   // one landform lookup per column
                    at[0] = c.x;
                    at[1] = c.z;
                    kind[0] = landform(c.x, c.z);
                    region[0] = onGiantWall(c.x, c.z) ? 3 : 0;
                    if (region[0] == 0) {
                        double nt = northT(c.x, c.z), st = southT(c.x, c.z);
                        if (nt > 0.2 && hash(0x60D, c.x, c.z) < (nt - 0.2) / 0.3) region[0] = 1;
                        else if (st > 0.35 && n2.noise(c.x / 11.0, 0.5, c.z / 11.0) > 0.38 + 0.25 * (1 - st)) region[0] = 2;   // SR2: grass up to the wall, paving only in patches
                    }
                }
                if (region[0] == 3) return wallBrick(c);
                if (region[0] == 1 && kind[0] != Landforms.Kind.STAIRS) {
                    return c.depth == 0 && c.y > sea ? (hash(0x5A7, c.x, c.z) < 0.7 ? Mat.SS_GOLD_SAND : Mat.SS_SANDSTONE) : sandstone(c);
                }
                if (region[0] == 2 && c.depth == 0 && c.y > sea) {   // old paving breaking through the grass
                    return n2.noise(c.x / 6.0, 2.2, c.z / 6.0) > -0.15 ? Mat.SS_RUIN_PALE : Mat.SS_RUIN;   // flagstones, in patches
                }
                switch (kind[0]) {
                    case WALL, TOWER -> {   // banded rock curtain with a pale stone walkway
                        return c.depth == 0 ? Mat.SS_WHITE_ROCK : rock(c);
                    }
                    case STAIRS -> {
                        return c.depth <= 1 ? Mat.SS_WHITE_ROCK : rock(c);
                    }
                    default -> { }
                }
                boolean p = pink(c.x, c.z);
                // only under the water (and a ragged fringe at the waterline): the marsh flats at sea level show their grass
                boolean shore = c.y < sea || c.y == sea && n2.noise(c.x / 5.0, 8.8, c.z / 5.0) < -0.2;
                Mat shoreMat = p ? Mat.RED_SAND : Mat.CLAY;
                if (c.depth == 0) return shore ? shoreMat : grass(c);
                if (c.depth <= 2) return shore ? shoreMat : chalk(c);   // SR2: the grass carpet lies on pale rock, no brown soil
                return rock(c);
            });

            if (crags != null) s.volume((x, y, z, g) -> {   // creases between the rounded layers and overhangs, over the water
                crags.column(rocks, x, z, this::openLand);
                return y > sea && crags.open(rocks, y) ? Mat.AIR : null;
            });
            if (ROUTE_A) {
                if (hasGordoCaves()) {
                    s.volume((x, y, z, g) -> gcAir(x, y, z) ? Mat.AIR : null);
                    knollCrags(s);
                }
                chalkBoulders(s);
                if (laid) for (Cave cave : caves(s)) {
                    for (Shape part : cave.air()) s.carve(part);
                    for (Shape drip : cave.rock()) s.add(drip, c -> caveRock(c.x, c.y, c.z), 0);
                }
            }
            // flat-topped cliff islands in cake tiers
            if (!ROUTE_A) forCells(s, 60, 24, 51, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.7) return;
                double x = ox + range(r, 12, sz - 12), z = oz + range(r, 12, sz - 12);
                if (northT(x, z) > 0.2 || southT(x, z) > 0.2 || giantWall(x, z) > Double.NEGATIVE_INFINITY) return;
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
            if (laid) {
                // natural sandstone arches over the terraces of the golden north
                forCells(s, 150, 30, 0xA7C, (r, ox, oz, sz) -> {
                    if (r.nextDouble() > 0.75) return;
                    double x = ox + range(r, 25, sz - 25), z = oz + range(r, 25, sz - 25);
                    double nt = northT(x, z);
                    if (nt < 0.35 || nt > 0.9) return;
                    double major = range(r, 10, 16), minor = range(r, 2.2, 3.2);
                    Shape arch = Shape.wobble(Shape.arch(x, Math.floor(plain(x, z)) - 1, z, major, minor, r.nextDouble() * Math.PI, -1), n2, 7, 0.6);
                    s.add(arch, capped(arch, c -> Mat.SS_GOLD_SAND, Mat.SS_SANDSTONE, 0.7, this::sandstone), 0);
                });
                if (ROUTE_A) {
                    wallRuins(s);
                    northGate(s);
                    // weathered sandstone hoodoos and boulder stacks on the golden tops: no bare flat sand
                    forCells(s, 34, 14, 0xB0DL, (r, ox, oz, sz) -> {
                        if (r.nextDouble() > 0.6) return;
                        double x = ox + range(r, 5, sz - 5), z = oz + range(r, 5, sz - 5);
                        if (northT(x, z) < 0.55 || routeDist(x, z) < ROUTE_HALF_WIDTH + 9) return;
                        double g = Math.floor(plain(x, z)), y = g - 1;
                        int tiers = 1 + r.nextInt(3);
                        double rad = range(r, 2.4, 4.2);
                        for (int k = 0; k < tiers; k++) {
                            double ry = range(r, 2.2, 3.6) * (k == 0 ? 1.3 : 1);
                            Shape part = Shape.ragged(Shape.wobble(Shape.superquadric(x + range(r, -1, 1), y + ry, z + range(r, -1, 1),
                                    rad, ry, rad * range(r, 0.75, 1.0), 2.6, 3.4, r.nextDouble() * Math.PI, 0), n2, 5, 0.6), 0xB0EL, 0.35);
                            s.add(part, capped(part, c -> Mat.SS_GOLD_SAND, Mat.SS_SANDSTONE, 0.7, this::sandstone), 0.5);
                            y += ry * 1.7;
                            rad *= range(r, 0.6, 0.85);
                        }
                    });
                }
                // tall pink coral pillars along the platform before the giant wall
                forCells(s, 44, 12, 0xC07, (r, ox, oz, sz) -> {
                    if (r.nextDouble() > 0.6) return;
                    double x = ox + range(r, 6, sz - 6), z = oz + range(r, 6, sz - 6);
                    if (southT(x, z) < 0.6 || onGiantWall(x, z) || giantWall(x + 12, z) > Double.NEGATIVE_INFINITY) return;
                    double g = Math.floor(plain(x, z)), h = range(r, 14, 24), rad = range(r, 2.2, 3.4);
                    Shape pillar = Shape.wobble(Shape.superquadric(x, g + h / 2 - 1, z, rad, h / 2, rad, 2, 10, 0, 0), n2, 5, 0.7);
                    s.add(pillar, c -> band(n, c, 2, Mat.SS_PINK_ROCK, Mat.SS_MAGENTA_ROCK, Mat.SS_PINK_ROCK, Mat.SS_WHITE_ROCK), 0);
                });
            }

            return s;
        }

        @Override
        TreePlan.Style treeStyle() {
            return TreePlan.Style.STRAND;
        }

        @Override
        public boolean treeMayStand(int x, int z) {
            return !keepClear(x, z) && heartDist(x, z) >= 36;
        }

        @Override
        void decorate(Sculpt s) {
            // every underground hollow (the caves, their side pockets and breakthroughs) in SR2 cave rock, before
            // anything else stands in it (the caves' own dressing below then adds its shrooms)
            java.util.Map<Long, Double> tops = new java.util.HashMap<>();
            CaveAir underground = (x, y, z) -> y < tops.computeIfAbsent(((long) x << 32) ^ (z & 0xFFFFFFFFL), k -> openLand(x, z)) - 1.5;   // the creases of the rock country are no caves
            if (ROUTE_A) skinCave(s, s.x0, s.x1, s.z0, s.z1, 1, s.height - 2, underground, this::sr2Cave);
            if (ROUTE_A) redVines(s);

            if (!Double.isNaN(heartX)) {
                if (Math.abs(heartX - (s.x0 + s.x1) * 0.5) < 60 && Math.abs(heartZ - (s.z0 + s.z1) * 0.5) < 60) {
                    greatTree(s, heartX, Math.floor(plain(heartX, heartZ)) + 1, heartZ);
                }
            }
            lineMiddayTrees(s);
            java.util.List<double[]> stand = java.util.List.of();
            if (ROUTE_A) {
                stand = mangroves(s);
                if (laid) caveDress(s);
                gordoCavesDress(s);
                lightCave(s, s.x0, s.x1, s.z0, s.z1, 1, s.height - 2, underground, 5);   // the glow shrooms alone left them dark (8 apart was still dim)
            }
            umbrellas(s, stand);

            // lily pads, flowers and grass: a few SR2 big 2×2 pads on open water, then the single pads
            Mat[] bigPad = {Mat.LILY_PAD_BIG_NW, Mat.LILY_PAD_BIG_NE, Mat.LILY_PAD_BIG_SW, Mat.LILY_PAD_BIG_SE};
            for (int x = s.x0; x < s.x1; x++) {
                for (int z = s.z0; z < s.z1; z++) {
                    if (hash(56, x, z) >= 0.025) continue;
                    boolean open = true;
                    for (int c = 0; c < 4 && open; c++) {
                        int xx = x + (c & 1), zz = z + (c >> 1);
                        open = s.get(xx, sea, zz) == Mat.WATER && s.get(xx, sea + 1, zz) == Mat.AIR;
                    }
                    if (!open) continue;
                    for (int c = 0; c < 4; c++) s.set(x + (c & 1), sea + 1, z + (c >> 1), bigPad[c]);
                }
            }
            for (int x = s.x0; x <= s.x1; x++) {
                for (int z = s.z0; z <= s.z1; z++) {
                    if (s.get(x, sea, z) == Mat.WATER && s.get(x, sea + 1, z) == Mat.AIR && hash(55, x, z) < 0.07) {
                        s.set(x, sea + 1, z, Mat.LILY_PAD);
                    }
                }
            }
            rockFootCoral(s);
            rockFootShrooms(s);
            goldShorePlants(s);
            lushGrass(s);
            plants(s, this, 56, Mat.SS_PINK_GRASS, 0.15, Mat.SS_PINK_TUFT, 0.08, Mat.STAR_BLOOM, Mat.STAR_BLOOM, Mat.SS_SPIRAL_SHROOM, Mat.GLOW_SHROOM_PINK);
            plants(s, this, 57, Mat.SS_BLUE_GRASS, 0.15, Mat.SS_BLUE_TUFT, 0.08, Mat.STAR_BLOOM, Mat.SS_SPIRAL_SHROOM, Mat.GLOW_SHROOM_BLUE);
            if (ROUTE_A) moondew(s);
        }

        /**
         * SR2 2:20:00: the golden north's rocks stand in clumps of coral (branches, fans and dark blue tubes), one clump
         * here and the next some way off, never on a walkway.
         */
        void rockFootCoral(Sculpt s) {
            for (int x = s.x0; x <= s.x1; x++) {
                for (int z = s.z0; z <= s.z1; z++) {
                    int y = s.top(x, z);
                    if (y < 0 || y + 2 >= s.height || s.get(x, y, z) != Mat.SS_GOLD_SAND || s.get(x, y + 1, z) != Mat.AIR) continue;
                    double clump = n2.noise(x / 8.0, 4.4, z / 8.0);
                    if (clump < 0.12 || hash(0xC0A1L, x, z) > 0.75 || !(rockAt(s, x + 1, y, z) || rockAt(s, x - 1, y, z) || rockAt(s, x, y, z + 1)
                            || rockAt(s, x, y, z - 1) || rockAt(s, x + 1, y, z + 1) || rockAt(s, x - 1, y, z - 1)) || keepClear(x, z)) continue;
                    double k = hash(0xC0A2L, x, z);
                    s.set(x, y + 1, z, k < 0.45 ? Mat.SS_CORAL : k < 0.75 ? Mat.SS_CORAL_FAN : Mat.SS_ANEMONE);
                }
            }
        }

        /** A rock face at least two blocks high rising from the ground at {@code y}. */
        private static boolean rockAt(Sculpt s, int x, int y, int z) {
            return isRock(s.get(x, y + 1, z)) && isRock(s.get(x, y + 2, z));
        }

        /** The golden north's tufts and flowers grow in drifts, with bare sand between them (SR2 2:20:00), not sprinkled evenly. */
        void goldShorePlants(Sculpt s) {
            for (int x = s.x0; x <= s.x1; x++) {
                for (int z = s.z0; z <= s.z1; z++) {
                    int y = s.top(x, z);
                    if (y < 0 || y + 1 >= s.height || s.get(x, y, z) != Mat.SS_GOLD_SAND || s.get(x, y + 1, z) != Mat.AIR) continue;
                    double drift = smoothstep(0.08, 0.4, n2.noise(x / 9.0, 9.2, z / 9.0));
                    double bloom = smoothstep(0.3, 0.5, n2.noise(x / 6.0, 2.7, z / 6.0));
                    double roll = hash(61, x, z);
                    if (roll < 0.004 + 0.3 * bloom) s.set(x, y + 1, z, hash(62, x, z) < 0.6 ? Mat.STAR_BLOOM : Mat.SS_SPIRAL_SHROOM);
                    else if (hash(63, x, z) < 0.01 + 0.55 * drift) s.set(x, y + 1, z, Mat.SS_DUNE_TUFT);
                }
            }
        }

        /**
         * Glowing blue / pink mushrooms, violet spiral shrooms and star blooms crowding the foot of every rock: on open
         * ground right beside a rock face that rises at least two blocks.
         */
        void rockFootShrooms(Sculpt s) {
            for (int x = s.x0; x <= s.x1; x++) {
                for (int z = s.z0; z <= s.z1; z++) {
                    int y = s.top(x, z);
                    if (y < 0 || y + 2 >= s.height || s.get(x, y + 1, z) != Mat.AIR) continue;
                    Mat t = s.get(x, y, z);
                    if (t != Mat.SS_PINK_GRASS && t != Mat.SS_BLUE_GRASS && t != Mat.SS_GOLD_SAND && t != Mat.RED_SAND && t != Mat.CLAY) continue;
                    boolean foot = false;
                    for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                        Mat m1 = s.get(x + d[0], y + 1, z + d[1]), m2 = s.get(x + d[0], y + 2, z + d[1]);
                        if (isRock(m1) && isRock(m2)) { foot = true; break; }
                    }
                    if (!foot || hash(0xF007L, x, z) > 0.42) continue;
                    double k = hash(0xF008L, x, z);
                    s.set(x, y + 1, z, k < 0.55 ? (pink(x, z) ? Mat.GLOW_SHROOM_PINK : Mat.GLOW_SHROOM_BLUE) : k < 0.85 ? Mat.SS_SPIRAL_SHROOM : Mat.STAR_BLOOM);
                }
            }
        }

        /**
         * SR2's strand floor is a deep carpet of grass, not bare blocks: tufts on most open grass, in drifts of the
         * side's own colour and of warm gold (never block-by-block noise).
         */
        void lushGrass(Sculpt s) {
            for (int x = s.x0; x <= s.x1; x++) {
                for (int z = s.z0; z <= s.z1; z++) {
                    int y = s.top(x, z);
                    if (y < 0 || y + 1 >= s.height || s.get(x, y + 1, z) != Mat.AIR) continue;
                    Mat t = s.get(x, y, z);
                    if (t != Mat.SS_PINK_GRASS && t != Mat.SS_BLUE_GRASS) continue;
                    double drift = n2.noise(x / 9.0, 6.6, z / 9.0);
                    if (hash(0x6A55L, x, z) > 0.55 + 0.25 * drift) continue;
                    s.set(x, y + 1, z, drift > 0.35 ? Mat.SS_DUNE_TUFT : t == Mat.SS_PINK_GRASS ? Mat.SS_PINK_TUFT : Mat.SS_BLUE_TUFT);
                }
            }
        }

        static boolean isRock(Mat m) {
            return m == Mat.SS_PINK_ROCK || m == Mat.SS_MAGENTA_ROCK || m == Mat.SS_BLUE_ROCK || m == Mat.SS_CYAN_ROCK || m == Mat.SS_WHITE_ROCK
                    || m == Mat.SS_SANDSTONE || m == Mat.SS_SANDSTONE_AMBER || m == Mat.SS_SANDSTONE_ROSE || m == Mat.SS_CAVE_ROCK || m == Mat.SS_WHITE_ROCK;
        }

        /**
         * The great tree, after SR2's own (overgrownHeroTree01): a trunk twisted into an S that parts into two arms, on
         * roots that arch out of the ground and crawl away over it, ~58 blocks high under a crown of round clouds of
         * leaves. The wood is baked (big.py). Every leaf takes the colour of its side, so the seam that splits the strand
         * runs on through the crown: half pink, half blue.
         */
        private void greatTree(Sculpt s, double x, double y, double z) {
            double h = 52;
            int cx = (int) Math.floor(x), cy = (int) y, cz = (int) Math.floor(z);
            TreeShapes.grow(s, TreeShapes.Kind.SS_GREAT, 0, 0, cx, cy, cz, null);
            s.crown(true);
            for (double[] c : TreeShapes.crown(TreeShapes.Kind.SS_GREAT, 0, 0, cx, cy, cz)) {
                s.stamp(Shape.wobble(Shape.superquadric(c[0], c[1], c[2], c[3], c[4], c[5], 2.2, 2.6, 0, 0), n2, 7, 1.0), (lx, lz) -> leaves(lx, lz), false);
            }
            s.crown(false);
            shadeLights(s, x, y, z, 26, h);
        }

        /**
         * Daylight falling through a big crown, where its shade was nearly black (user, 2026-12-23: 下方太暗): soft
         * pools of hidden light in the open air, scattered unevenly, dim round the trunk and brighter toward the
         * crown's edge, where the sky takes over. The ground between them stays dark, so the night's monsters keep
         * their places. Higher up, out of the ground's reach, a few more light the trunk and the crown from below.
         */
        private void shadeLights(Sculpt s, double x, double y, double z, double reach, double h) {
            final int pitch = 10;
            for (int cx = Math.floorDiv(Math.max(s.x0, (int) (x - reach)), pitch); cx * pitch <= Math.min(s.x1, x + reach); cx++) {
                for (int cz = Math.floorDiv(Math.max(s.z0, (int) (z - reach)), pitch); cz * pitch <= Math.min(s.z1, z + reach); cz++) {
                    int gx = cx * pitch + (int) (hash(0x5AD1L, cx, cz) * (pitch - 2)), gz = cz * pitch + (int) (hash(0x5AD2L, cx, cz) * (pitch - 2));
                    double d = Math.hypot(gx - x, gz - z);
                    if (d > reach || gx < s.x0 || gx > s.x1 || gz < s.z0 || gz > s.z1) continue;
                    int foot = (int) Math.max(s.surface(gx, gz).y() + 1, y - 3);
                    if (s.top(gx, gz) < foot + 6) continue;   // open sky
                    shadeLight(s, gx, foot + 3 + (int) (hash(0x5AD3L, cx, cz) * 3), gz, d > reach * 0.5 ? Mat.SHADE_LIGHT : Mat.SHADE_LIGHT_DIM);
                    if (d < 20) for (int ly = foot + 19; ly < y + h - 6; ly += 14) shadeLight(s, gx, ly, gz, Mat.CAVE_LIGHT);
                }
            }
        }

        private static void shadeLight(Sculpt s, int x, int y, int z, Mat light) {
            if (s.inside(x, y, z) && s.get(x, y, z) == Mat.AIR) s.set(x, y, z, light);
        }

        private void lineMiddayTrees(Sculpt s) {
            for (int[] t : middayTrees(s.x0 - 45, s.z0 - 45, s.x1 + 45, s.z1 + 45)) {
                int mx = t[0], mz = t[1];
                if (s.weight(mx, mz) < 0.95) continue;
                if (keepClear(mx, mz)) continue;
                Sculpt.Surface su = s.surface(mx, mz);
                middayTree(s, new SplittableRandom(seed ^ t[2] * 31L), mx, Math.max(su.y(), sea) + 1, mz);
            }
        }

        /** The Midday Trees on the dividing line in [x0, x1] x [z0, z1]: x, z and which one it is. */
        private java.util.List<int[]> middayTrees(int x0, int z0, int x1, int z1) {
            java.util.List<int[]> out = new java.util.ArrayList<>();
            // Midday Trees: one every 260 blocks along the dividing line (counted from the great tree, if any)
            double tx = -nz, tz = nx;
            double ox = Double.isNaN(heartX) ? 0 : heartX, oz = Double.isNaN(heartX) ? 0 : heartZ;
            double along0 = (x0 - ox) * tx + (z0 - oz) * tz, along1 = (x1 - ox) * tx + (z1 - oz) * tz;
            double lo = Math.min(along0, along1) - 200, hi = Math.max(along0, along1) + 200;
            for (long k = (long) Math.floor(lo / 260); k * 260 <= hi; k++) {
                if (k == 0 && !Double.isNaN(heartX)) continue;   // the great tree stands there
                double px = ox + tx * k * 260, pz = oz + tz * k * 260;
                double a = -150, b = 150;   // walk across the line to where side() changes sign
                for (int i = 0; i < 30; i++) {
                    double m = (a + b) / 2;
                    if (side(px + nx * m, pz + nz * m) >= 0) b = m; else a = m;
                }
                int mx = (int) Math.round(px + nx * a), mz = (int) Math.round(pz + nz * a);
                if (Math.abs(side(mx, mz)) > 4) continue;   // the line does not pass near this spot
                if (mx >= x0 && mx <= x1 && mz >= z0 && mz <= z1) out.add(new int[]{mx, mz, (int) k});
            }
            return out;
        }

        /** Whether an umbrella tree at (x, z) would grow into a mangrove, a Midday tree, the giant wall or the rift's garden. */
        private boolean crowded(int x, int z, java.util.List<double[]> stand) {
            for (double[] m : stand) if (Math.hypot(m[0] - x, m[1] - z) < 12.5) return true;
            for (int[] m : middayTrees(x - 26, z - 26, x + 26, z + 26)) if (Math.hypot(m[0] - x, m[1] - z) < 25) return true;
            return Math.abs(wallCell(x + 0.5, z + 0.5).d()) < WALL_HALF + 6 || hasRift() && riftEdge(x + 0.5, z + 0.5) < 8;
        }

        /** The plan's woods: SR2's umbrella trees, each in the colour of its side. */
        private void umbrellas(Sculpt s, java.util.List<double[]> stand) {
            woods(s, (x, z) -> 12, (r, roll, x, y, z, ground) -> {
                if (ground != Mat.SS_PINK_GRASS && ground != Mat.SS_BLUE_GRASS || crowded(x, z, stand)) return;
                // SR2's umbrella trees (overgrownTree01..03): a flat crown on a bent trunk that stands on its roots, sunk to
                // the lowest ground under them so none hangs over a slope
                int low = y;
                for (int[] d : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) low = Math.min(low, s.surface(x + d[0], z + d[1]).y() + 1);
                if (y - low > 2) return;
                Mat leaf = leaves(x, z);   // a tree on the seam is one colour
                TreeShapes.grow(s, TreeShapes.Kind.SS_UMBRELLA, r.nextInt(3), r.nextInt(4), x, low, z, (lx, lz) -> leaf);
            });
        }

        /**
         * SR2's red vines draped over the giant wall's blocks: from the underside of a proud stone or the crown, 3-9
         * blocks down the face, ending in a tip. Only from a solid ruin block, never into anything solid, never over
         * the routes, the rift's garden or room, and always ending 3 clear blocks above the ground below.
         */
        void redVines(Sculpt s) {
            double cxw = (s.x0 + s.x1) * 0.5, czw = (s.z0 + s.z1) * 0.5;
            if (Math.abs(Math.hypot(cxw, czw) - wallR) > Math.hypot(s.x1 - s.x0, s.z1 - s.z0) * 0.5 + 40) return;
            int base = (int) Math.floor(wallBase());
            for (int x = s.x0; x <= s.x1; x++) for (int z = s.z0; z <= s.z1; z++) {
                if (rimArc(x, z) < 0.05 || Math.abs(wallCell(x + 0.5, z + 0.5).d()) > WALL_HALF + 6) continue;
                if (keepClear(x, z) || (hasRift() && riftEdge(x + 0.5, z + 0.5) < 6)) continue;
                int floor = (int) Math.floor(plain(x, z));
                for (int y = base + 8; y < s.height - 1; y++) {
                    Mat m = s.get(x, y, z);
                    if (m != Mat.SS_RUIN && m != Mat.SS_RUIN_PALE && m != Mat.SS_RUIN_ROSE) continue;
                    if (s.get(x, y - 1, z) != Mat.AIR || hash(0x7E1AL, x * 31 + y, z) > 0.14) continue;
                    int len = 3 + (int) Math.floor(hash(0x7E1BL, x, z * 31 + y) * 7);
                    int bottom = y - len;
                    if (bottom - floor < 4) bottom = floor + 4;   // three clear blocks under the tip
                    if (bottom >= y) continue;
                    boolean clear = true;
                    for (int v = y - 1; v >= bottom - 1 && clear; v--) clear = s.get(x, v, z) == Mat.AIR;
                    if (!clear) continue;
                    for (int v = y - 1; v > bottom; v--) s.set(x, v, z, Mat.SS_RED_VINE);
                    s.set(x, bottom, z, Mat.SS_RED_VINE_TIP);
                }
            }
        }

        /** Curved trunk with antler-like branches ending in flat fan crowns, each coloured by its side of the line; the wood is baked (big.py). */
        private void middayTree(Sculpt s, SplittableRandom r, int x, int y, int z) {
            int shape = r.nextInt(2), facing = r.nextInt(4);
            double h = TreeShapes.grow(s, TreeShapes.Kind.SS_MIDDAY, shape, facing, x, y, z, null)[1] - y;
            s.crown(true);
            for (double[] c : TreeShapes.crown(TreeShapes.Kind.SS_MIDDAY, shape, facing, x, y, z)) {
                s.stamp(Shape.superquadric(c[0], c[1], c[2], c[3], c[4], c[5], 2.2, 3, 0, 0), leaves(c[0], c[2]), false);
            }
            s.crown(false);
            shadeLights(s, x, y, z, 14, h);
        }
    }

    // ================================================================== Powderfall Bluffs

    /**
     * Rolling snowfields between tall glacier plateaus whose cliff faces open into ice caves, scattered
     * with big rounded ice cubes, red-crowned trees and red pines. Glowing lights hang in cave ceilings.
     */
    public static final class PowderfallBluffs extends Field {
        final int base = BASE;

        /** Ice curtain walls, tiered ice plateaus on the snowfields and the ways up them. */
        final Landforms forms;

        PowderfallBluffs(long seed) {
            super(seed);
            Landforms.Spec sp = new Landforms.Spec();
            sp.wallHeight = 28;
            sp.mesaCell = 95;
            sp.mesaChance = 0.8;
            sp.tiersMin = 2;
            sp.tiersMax = 3;
            sp.tierHMin = 7;
            sp.tierHMax = 10;
            forms = new Landforms(seed ^ 0x9F0DL, sp, this::plain, (x, z) -> {
                if (wallT(x, z) > 0.02 || oasisE(x, z) < 1.45 || summitDist(x, z) < summitR + 50) return false;
                double c = plateauT(x, z);
                boolean low = c < 0.05;
                if (!low && c < 0.95) return false;
                // a snowfield plateau may lean on a bench cliff (it reads as a butte stepping out of it), but a
                // bench plateau must not hang over the bench edge
                if (low) return true;
                for (int k = 0; k < 8; k++) {
                    double a = k * Math.PI / 4, rr = sp.r1Max + sp.rampWidth + 6;
                    if (plateauT(x + Math.cos(a) * rr, z + Math.sin(a) * rr) < 0.95) return false;
                }
                return true;
            });
        }

        /**
         * Route A (blueprint 7-f): no ice curtain walls, towers or stepped plateaus any more. The glaciers, their
         * ramps and icy cliff steps, the oasis ring and the summit are the land. {@code forms} stays built so a test
         * or an old world can still ask it, but nothing draws it.
         */
        static final boolean ROUTE_A = true;

        @Override
        public Landforms.Kind landform(int x, int z) {
            return ROUTE_A ? Landforms.Kind.GROUND : forms.kind(x, z, plain(x, z));
        }

        // ---- island layout (SR2 map): snow slope in the south, sunken hot-spring oasis, high glaciers in the north

        private boolean laid;
        private double southZ, northZ, oasisX, oasisZ, oasisRx, oasisRz;

        /**
         * Lays the bluffs out like the SR2 map, south ({@code southZ}) to north ({@code northZ}): an open snow slope
         * at the southern landing; a sunken red-grass oasis with hot springs, ringed by ice walls with a pass to the
         * south and one to the north; and glaciers that grow taller and denser toward the north end.
         */
        public PowderfallBluffs withLayout(double southZ, double northZ, double oasisX, double oasisZ, double oasisRx, double oasisRz) {
            this.laid = true;
            this.southZ = southZ;
            this.northZ = northZ;
            this.oasisX = oasisX;
            this.oasisZ = oasisZ;
            this.oasisRx = oasisRx;
            this.oasisRz = oasisRz;
            forms.maskWalls((x, z) -> smoothstep(1.25, 1.55, oasisE(x, z)) * smoothstep(summitR + 10, summitR + 40, summitDist(x, z)));
            return this;
        }

        /** True inside the thawed oasis basin and its inner rim (cheap box test first). */
        public boolean inWarmOasis(int x, int z) {
            if (!laid || Math.abs(x - oasisX) > oasisRx * 1.3 || Math.abs(z - oasisZ) > oasisRz * 1.3) return false;
            return oasisE(x, z) < 1.0;   // the ruby-grass floor; the snow-block rim stays cold
        }

        private double summitX = Double.NaN, summitZ, summitTop, summitR;

        /**
         * A cliff-walled glacier summit of radius {@code r} with a flat top at local {@code top}, e.g. a story shelf
         * the world raises; aurora bridges climb to it from the snowfields at night.
         */
        public PowderfallBluffs withSummit(double x, double z, double top, double r) {
            this.summitX = x;
            this.summitZ = z;
            this.summitTop = top;
            this.summitR = r;
            return this;
        }

        // ---- SR2's Steamy Falls: the table the Saber Gordo sits on, and the way down to it from the summit

        private SteamyFalls falls;

        /** Raises the Steamy Falls table with its middle at (x, z) in the hot-spring basin; call after {@link #withLayout}. */
        public PowderfallBluffs withFalls(double x, double z) {
            falls = new SteamyFalls(x, z, base + 1, n2);
            return this;
        }

        private double nodeX = Double.NaN, nodeZ;

        /** Level, bare ground for the map node's ruin in the basin; call after {@link #withLayout}. */
        public PowderfallBluffs withMapNode(double x, double z) {
            nodeX = x;
            nodeZ = z;
            return this;
        }

        /** Blocks from the map node, or infinity. */
        private double nodeDist(double x, double z) {
            return Double.isNaN(nodeX) ? Double.POSITIVE_INFINITY : Math.hypot(x - nodeX - 0.5, z - nodeZ - 0.5);
        }

        /** The table, or null. */
        SteamyFalls falls() {
            return falls;
        }

        /** The snow road off the summit: a shelf {@link #ROAD_WIDE} wide round its cliff, from the south-west edge down to the south bridge's ground. */
        static final double ROAD_WIDE = 9, ROAD_FOOT = Math.PI / 2 + 0.1, ROAD_HEAD = ROAD_FOOT + 0.82;

        /** The ground with the snow road on it ({@code h}: without); only where there is a table to walk to. */
        private double summitRoad(double x, double z, double h) {
            if (falls == null || Double.isNaN(summitX)) return h;
            double rx = x - summitX, rz = z - summitZ, r = Math.hypot(rx, rz);
            if (r < summitR - 10 || r > summitR + 24 || rz < 0) return h;
            double a = Math.atan2(rz, rx);
            if (a < Math.PI / 2 - 0.05 || a > ROAD_HEAD + 0.16) return h;
            double low = Math.floor(summitTop) + 4 - AURORA_GAIN - 1, t = Math.clamp((a - ROAD_FOOT) / (ROAD_HEAD - ROAD_FOOT), 0, 1);
            double road = lerp(low, summitTop, t), mid = summitR + 9, half = ROAD_WIDE / 2;
            double in = lerp(mid - half, summitR - 6, smoothstep(ROAD_HEAD - 0.1, ROAD_HEAD, a));   // at its head it runs on into the summit
            double w = smoothstep(in - 4, in, r) * (1 - smoothstep(mid + half, mid + half + 4, r)) * (1 - smoothstep(ROAD_HEAD + 0.08, ROAD_HEAD + 0.16, a));
            return lerp(h, road, w);
        }

        double summitDist(double x, double z) {
            return Double.isNaN(summitX) ? Double.POSITIVE_INFINITY : Math.hypot(x - summitX, z - summitZ);
        }

        // ---- the skyline (SR2 art: Norma Martinez's melted ice encasement, Kate Probeck's ice monoliths): around the
        // hot-spring basin a giant wave of melted ice curls in from the west rim with round windows and icicles, a
        // hooked fang answers it from the east rim with a rib arch before it, and monolith peaks crown the north

        private final List<IceSculpture> skyline = new ArrayList<>();
        /** Columnar orange pines at the skyline's feet: {x, z, trunk height}. */
        private final List<int[]> skylinePines = new ArrayList<>();

        /** The skyline's landmarks, far taller than the kit: worldgen places them as a decoration after the terrain. */
        public List<IceSculpture> skyline() {
            return List.copyOf(skyline);
        }

        /**
         * Raises the skyline around the oasis basin laid out by {@link #withLayout} (call after it and after
         * {@link #withSummit}): the wave arch on the west rim (crest 95-110 over the basin floor), the hooked fang on
         * the east rim (40-60 over its foot), the rib arch before it (about 30), and the two monolith peaks on the
         * highest northern glaciers (45-65 over them).
         */
        public PowderfallBluffs withSkyline() {
            skyline.clear();
            skylinePines.clear();
            // each piece draws from its own stream, so reshaping one never moves the others
            double floor = Math.floor(oasisFloor(oasisX, oasisZ));
            waveArch(pieceRandom(1), oasisX - oasisRx * 1.12 - 32, oasisZ - 18, floor);
            double fx = oasisX + oasisRx * 1.12 + 12, fz = oasisZ + 28;
            fang(pieceRandom(2), fx, fz, Math.floor(plain(fx, fz)));
            ribArch(pieceRandom(3), fx - 58, fz - 14);
            peaks(pieceRandom(4));
            terraces(pieceRandom(5));
            outcrops(pieceRandom(6));
            snowfieldBlocks();
            index();
            return this;
        }

        private void index() {
            near.clear();
            for (IceSculpture q : skyline) {
                for (int cx = Math.floorDiv(q.minX, 16); cx <= Math.floorDiv(q.maxX, 16); cx++)
                    for (int cz = Math.floorDiv(q.minZ, 16); cz <= Math.floorDiv(q.maxZ, 16); cz++)
                        near.computeIfAbsent(((long) cx << 32) ^ (cz & 0xffffffffL), k -> new ArrayList<>()).add(q);
            }
        }

        // ---- the snow terraces (SR2's zoneBluffs: shelf upon shelf of layered ice rock under snow, 7:08:20 of the
        // walkthrough, with huddles of square ice blocks on them, 7:16:40), see EmberCrags

        private EmberCrags crags;
        private double[][] cragMountains;

        /** The terraces laid by {@link #withCrags}, or null; for the tests. */
        EmberCrags crags() {
            return crags;
        }

        /**
         * Lays SR2's snow terraces over the empty snowfields; call after {@link #withSkyline}. The oasis, the skyline's arches and
         * walls, the glaciers with their ramps and caves, the summit, the aurora bridges and the way in from the south stay clear.
         *
         * @param mountains {x, z, foot radius, height over the snowfield}
         * @param ridges {x, z, radius, from, to (radians), half width, height}
         * @param share how much of the height at (x, z) is this zone's own, see {@link EmberCrags.Land#share}
         */
        public PowderfallBluffs withCrags(double[][] mountains, double[][] ridges, java.util.function.DoubleBinaryOperator share) {
            skyline.removeIf(q -> q.name().startsWith("block_"));   // laid again below, on the new ground
            List<IceSculpture> pieces = List.copyOf(skyline);
            EmberCrags.Land land = new EmberCrags.Land() {
                @Override
                public double plateau(double x, double z) {
                    return snow(x, z);
                }

                @Override
                public double toCanyon(double x, double z, boolean slot) {
                    return 80;   // no gorges in the snow
                }

                @Override
                public double room(double x, double z) {
                    double sd = summitDist(x, z), d = Math.min(200, sd - summitR - 26);
                    if (sd < summitR + 200) d = Math.min(d, auroraLane(x, z) - 24);
                    d = Math.min(d, (oasisE(x, z) - 1.42) * Math.min(oasisRx, oasisRz));
                    if (z > oasisZ) d = Math.min(d, Math.abs(x - oasisX) - 44);   // the way in from the southern landing
                    for (IceSculpture q : pieces) {
                        if (d < 5) return d;
                        double dx = Math.max(0, Math.max(q.minX - x, x - q.maxX)), dz = Math.max(0, Math.max(q.minZ - z, z - q.maxZ));
                        d = Math.min(d, Math.hypot(dx, dz) - 8);
                    }
                    return d < 5 ? d : Math.min(d, toGlacier(x, z) - 5);
                }

                @Override
                public double share(double x, double z) {
                    return share.applyAsDouble(x, z);
                }
            };
            List<EmberCrags.Mountain> ms = new ArrayList<>();
            for (double[] m : mountains) ms.add(new EmberCrags.Mountain(m[0], m[1], m[2], m[3]));
            List<EmberCrags.Ridge> rs = new ArrayList<>();
            for (double[] g : ridges) rs.add(new EmberCrags.Ridge(g[0], g[1], g[2], g[3], g[4], g[5], g[6]));
            crags = new EmberCrags(seed, land, ms, rs, HEIGHT - 6, false, 0);
            cragMountains = mountains;
            iceHuddles(pieceRandom(7), share);
            snowfieldBlocks();
            index();
            return this;
        }

        /** Where the glaciers stand, on a grid {@link #ICE_STEP} apart: 0 not looked at yet, 1 snowfield, 2 glacier (looked up some hundred times a slab). */
        private final byte[] iceGrid = new byte[ICE_GRID * ICE_GRID];
        private static final int ICE_STEP = 5, ICE_GRID = 260, ICE_NEAR = 35;

        /** Blocks to the nearest glacier, a cliff's foot included; {@link #ICE_NEAR} or more is far. */
        private double toGlacier(double x, double z) {
            int cx = (int) Math.floor((x - summitX) / ICE_STEP), cz = (int) Math.floor((z - summitZ) / ICE_STEP), n = ICE_NEAR / ICE_STEP + 1;
            double best = 200;
            for (int i = cx - n; i <= cx + n; i++) for (int j = cz - n; j <= cz + n; j++) {
                double gx = summitX + i * ICE_STEP, gz = summitZ + j * ICE_STEP, dist = Math.hypot(gx - x, gz - z);
                if (dist > ICE_NEAR || dist >= best) continue;
                int k = (j + ICE_GRID / 2) * ICE_GRID + i + ICE_GRID / 2;
                boolean known = i >= -ICE_GRID / 2 && i < ICE_GRID / 2 && j >= -ICE_GRID / 2 && j < ICE_GRID / 2, ice;
                if (known && iceGrid[k] != 0) ice = iceGrid[k] == 2;
                else {
                    ice = plateauT(gx, gz) > 0.03;
                    if (known) iceGrid[k] = (byte) (ice ? 2 : 1);   // the same answer whichever thread writes it
                }
                if (ice) best = dist;
            }
            return best;
        }

        /** How much the ground differs between the middle and the rim of a circle. */
        private double uneven(double x, double z, double rad) {
            double g = ground(x, z), worst = 0;
            for (int k = 0; k < 8; k++) worst = Math.max(worst, Math.abs(ground(x + rad * Math.cos(k * Math.PI / 4), z + rad * Math.sin(k * Math.PI / 4)) - g));
            return worst;
        }

        /**
         * SR2's huddles of square ice blocks: a big one (12-18 wide, as tall), leaning a little, with smaller ones pressed
         * round it. Every terrace mountain has one at its foot and, where it is broad enough, one on a high shelf.
         */
        private void iceHuddles(SplittableRandom rnd, java.util.function.DoubleBinaryOperator share) {
            int n = 0;
            for (double[] m : cragMountains) for (int high = 0; high < 2; high++) for (int tries = 0; tries < 40; tries++) {
                double a = rnd.nextDouble() * Math.PI * 2, d = m[2] * (high == 0 ? range(rnd, 0.85, 1.25) : range(rnd, 0, 0.55));
                double x = m[0] + Math.cos(a) * d, z = m[1] + Math.sin(a) * d, half = high == 0 ? range(rnd, 6, 9) : range(rnd, 4, 6);
                double g = ground(x, z);
                if (high == 0 ? g > plain(x, z) + 0.5 : g < plain(x, z) + 7) continue;
                if (plateauT(x, z) > 0.02 || oasisE(x, z) < 1.4 || summitDist(x, z) < summitR + 52 || auroraLane(x, z) < 46) continue;
                if (z > oasisZ && Math.abs(x - oasisX) < 50 || plain(x, z) < base + 1 || nearSkyline(x, z, 28) || uneven(x, z, half + 2) > 2.5) continue;
                boolean coast = false;   // the world takes the zone's height in full there: not on the slope down to the sea
                for (int k = 0; k < 8 && !coast; k++) coast = share.applyAsDouble(x + 24 * Math.cos(k * Math.PI / 4), z + 24 * Math.sin(k * Math.PI / 4)) < 0.9;
                if (coast) continue;
                IceSculpture s = new IceSculpture("huddle_" + (++n));
                double yaw = rnd.nextDouble() * Math.PI, tilt = Math.toRadians(range(rnd, 4, 13)) * (rnd.nextBoolean() ? 1 : -1);
                s.block(x, Math.floor(g) - 3, z, half, half * range(rnd, 0.95, 1.15) + 1, half * range(rnd, 0.85, 1), yaw, tilt);
                int more = 3 + rnd.nextInt(3);
                for (int i = 0; i < more; i++) {
                    double b = half * range(rnd, 0.32, 0.6), at = yaw + (i + range(rnd, 0.1, 0.9)) * 2 * Math.PI / more, off = half * 1.12 + b * range(rnd, 0.7, 1.1);
                    double bx = x + Math.cos(at) * off, bz = z + Math.sin(at) * off, bg = ground(bx, bz);
                    if (Math.abs(bg - g) > 4) continue;
                    s.block(bx, Math.floor(bg) - 2, bz, b, b * range(rnd, 0.8, 1.2) + 1, b * range(rnd, 0.85, 1), yaw + range(rnd, -0.6, 0.6), Math.toRadians(range(rnd, -14, 14)));
                }
                skyline.add(s.finish());
                break;
            }
        }

        /** True where a block of the open snow (up to 9 from its middle to a corner) would touch a huddle. */
        private boolean nearHuddle(double x, double z) {
            for (IceSculpture q : skyline) if (q.name().startsWith("huddle_") && x > q.minX - 11 && x < q.maxX + 11 && z > q.minZ - 11 && z < q.maxZ + 11) return true;
            return false;
        }

        /** The rock of a terrace: layered ice rock with a thin, gently dipping seam of blue frozen stone every nine blocks. */
        private Mat terraceRock(int x, int y, int z, double[] bed) {
            if (bed[0] != x || bed[1] != z) {   // the seams' height: once a column
                bed[0] = x;
                bed[1] = z;
                bed[2] = 10 * n2.fbm(x + 77, z - 31, 70, 2);
            }
            return Math.floorMod((int) Math.floor(y + bed[2]), 9) < 2 ? Mat.FROZEN_STONE : Mat.PACKED_ICE;
        }

        /** True on a frozen pond: ovals of bare cracked ice, 14-26 across, on level snow (SR2 has them on its shelves). */
        boolean frozenPond(double x, double z) {
            int gx = (int) Math.floor(x / 88), gz = (int) Math.floor(z / 88);
            for (int cx = gx - 1; cx <= gx + 1; cx++) for (int cz = gz - 1; cz <= gz + 1; cz++) {
                SplittableRandom r = new SplittableRandom(seed * 0x9E3779B97F4A7C15L ^ 71 * 0xC2B2AE3D27D4EB4FL ^ cx * 0x165667B19E3779F9L ^ cz * 0x27D4EB2F165667C5L);
                if (r.nextDouble() > 0.6) continue;
                double px = (cx + range(r, 0.2, 0.8)) * 88, pz = (cz + range(r, 0.2, 0.8)) * 88, a = r.nextDouble() * Math.PI, rx = range(r, 8, 13), rz = rx * range(r, 0.55, 0.8);
                double dx = x - px, dz = z - pz, u = (dx * Math.cos(a) + dz * Math.sin(a)) / rx, v = (dz * Math.cos(a) - dx * Math.sin(a)) / rz;
                if (u * u + v * v < 1 + 0.35 * n2.fbm(x, z, 9, 1)) return true;
            }
            return false;
        }

        private SplittableRandom pieceRandom(int piece) {
            return new SplittableRandom(seed ^ 0x5C1A11EL ^ piece * 0x9E3779B97F4A7C15L);
        }

        /** Skyline pieces by the 16x16 cells their boxes touch: a quick "is something built here" lookup. */
        private final java.util.Map<Long, List<IceSculpture>> near = new java.util.HashMap<>();

        /** True when a skyline piece's box comes within {@code margin} of column ({@code x}, {@code z}). */
        boolean underSkyline(double x, double z, double margin) {
            for (int cx = Math.floorDiv((int) Math.floor(x - margin), 16); cx <= Math.floorDiv((int) Math.floor(x + margin), 16); cx++)
                for (int cz = Math.floorDiv((int) Math.floor(z - margin), 16); cz <= Math.floorDiv((int) Math.floor(z + margin), 16); cz++) {
                    List<IceSculpture> l = near.get(((long) cx << 32) ^ (cz & 0xffffffffL));
                    if (l == null) continue;
                    for (IceSculpture q : l)
                        if (x > q.minX - margin && x < q.maxX + margin && z > q.minZ - margin && z < q.maxZ + margin) return true;
                }
            return false;
        }

        /**
         * The lowest tier of the inner ice: chiseled blocks beside the snow paths on the open snowfields, 8-12 wide
         * and 7-10 tall or 4-7 wide and 3-6 tall, the big ones sometimes carrying a smaller block off-centre.
         */
        private void snowfieldBlocks() {
            if (!laid) return;
            int k = 0;
            for (int cx = Math.floorDiv(-520, 34); cx <= Math.floorDiv(520, 34); cx++) {
                for (int cz = Math.floorDiv((int) northZ, 34); cz <= Math.floorDiv((int) southZ, 34); cz++) {
                    SplittableRandom r = new SplittableRandom(seed * 0x9E3779B97F4A7C15L ^ 61 * 0xC2B2AE3D27D4EB4FL
                            ^ cx * 0x165667B19E3779F9L ^ cz * 0x27D4EB2F165667C5L);
                    if (r.nextDouble() > 0.6) continue;
                    double x = cx * 34 + r.nextDouble() * 34, z = cz * 34 + r.nextDouble() * 34;
                    if (wallT(x, z) > 0.05 || oasisE(x, z) < 1.3 || summitDist(x, z) < summitR + 34 || auroraLane(x, z) < 16) continue;
                    if (plain(x, z) < base + 1) continue;   // the shore
                    if (crags != null && (nearHuddle(x, z) || ground(x, z) > plain(x, z) && uneven(x, z, 4) > 1.5)) continue;   // on the terraces only where it is level
                    boolean big = r.nextDouble() < 0.4;
                    double a = big ? range(r, 4, 6) : range(r, 2, 3.5), hy = big ? range(r, 3.5, 5) : range(r, 1.5, 3);
                    double yaw = r.nextDouble() * Math.PI, g = Math.floor(ground(x, z)) - 1;
                    IceSculpture q = new IceSculpture("block_" + (++k)).block(x, g, z, a, hy, a * range(r, 0.8, 1.0), yaw, 0);
                    if (big && r.nextDouble() < 0.5) {
                        double b = a * range(r, 0.45, 0.6);
                        q.block(x + range(r, -1.5, 1.5), g + hy * 2 - 0.5, z + range(r, -1.5, 1.5), b, range(r, 1.5, 2.5), b, yaw + range(r, -0.4, 0.4), 0);
                    }
                    skyline.add(q.finish());
                }
            }
        }

        /**
         * The middle tier of the inner ice: retaining walls of chiseled ice blocks (10-18 wide, the odd one 20-25, 8-14
         * thick, 10-18 tall, some tipped 10-25 degrees) set into the glacier cliffs along the climb north, each with a
         * lower block or two stepping down beside it.
         */
        private void terraces(SplittableRandom rnd) {
            if (!laid) return;
            int k = 0;
            for (double z = oasisZ - oasisRz * 1.25; z >= northZ + 40; z -= 34) {
                for (double x = -440; x <= 440; x += 34) {
                    double px = x + range(rnd, -12, 12), pz = z + range(rnd, -12, 12);
                    if (rnd.nextDouble() > 0.35 + 0.35 * northness(px, pz)) continue;
                    double t = plateauT(px, pz);
                    if (t < 0.25 || t > 0.8 || glacierSteps(px, pz)) continue;
                    if (summitDist(px, pz) < summitR + 40 || auroraLane(px, pz) < 30 || oasisE(px, pz) < 1.35) continue;
                    boolean near = false;
                    for (IceSculpture o : skyline) if (px > o.minX - 12 && px < o.maxX + 12 && pz > o.minZ - 12 && pz < o.maxZ + 12) near = true;
                    if (near) continue;
                    // along the cliff: the long side runs across the glacier's slope
                    double gx = plateauT(px + 3, pz) - plateauT(px - 3, pz), gz = plateauT(px, pz + 3) - plateauT(px, pz - 3);
                    double yaw = Math.atan2(gz, gx) + Math.PI / 2;
                    double hx = rnd.nextDouble() < 0.15 ? range(rnd, 10, 12.5) : range(rnd, 5, 9), hz = range(rnd, 4, 7), hy = range(rnd, 5, 9);
                    double low = Double.MAX_VALUE;
                    for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++)
                        low = Math.min(low, plain(px + Math.cos(yaw) * hx * i - Math.sin(yaw) * hz * j, pz + Math.sin(yaw) * hx * i + Math.cos(yaw) * hz * j));
                    IceSculpture s = new IceSculpture("wall_" + (++k));
                    double tilt = rnd.nextDouble() < 0.45 ? Math.toRadians(range(rnd, 10, 25)) * (rnd.nextBoolean() ? 1 : -1) : 0;
                    s.block(px, Math.floor(low) - 3, pz, hx, hy, hz, yaw, tilt);
                    int steps = 1 + rnd.nextInt(2);
                    for (int i = 0; i < steps; i++) {   // lower blocks stepping down beside it, 8-12 then 4-7 wide
                        double side = rnd.nextBoolean() ? 1 : -1, off = hx + range(rnd, 2, 5) + i * 7;
                        double bx = px + Math.cos(yaw) * off * side, bz = pz + Math.sin(yaw) * off * side;
                        double bh = i == 0 ? range(rnd, 3.5, 5) : range(rnd, 1.5, 3), bw = i == 0 ? range(rnd, 4, 6) : range(rnd, 2, 3.5);
                        s.block(bx, Math.floor(plain(bx, bz)) - 2, bz, bw, bh, bw * range(rnd, 0.8, 1.0), yaw + range(rnd, -0.3, 0.3), 0);
                        // the gap between this block and the one before it glows with aurora light
                        double gap = hx + range(rnd, 0.8, 1.6) + i * 7, ux = Math.cos(yaw), uz = Math.sin(yaw), w = hz * 0.8;
                        double sx = px + ux * gap * side, sz = pz + uz * gap * side;
                        s.seam(sx + uz * w, sz - ux * w, sx - uz * w, sz + ux * w, this::plain);
                    }
                    // and a seam along the wall's foot, where it meets the snow
                    double fx = px - Math.sin(yaw) * (hz + 1.2), fz = pz + Math.cos(yaw) * (hz + 1.2);
                    s.seam(fx - Math.cos(yaw) * hx * 0.7, fz - Math.sin(yaw) * hx * 0.7, fx + Math.cos(yaw) * hx * 0.7,
                            fz + Math.sin(yaw) * hx * 0.7, this::plain);
                    skyline.add(s.finish());
                }
            }
        }

        /**
         * SR2's chiseled glacier faces: slanted outcrops of blue ice (4-10 across, tipped 10-30 degrees, the upward
         * faces snowed over) breaking out of the glacier cliffs, and at the cliff tops an overhanging ice cornice
         * with icicles hanging from its lip.
         */
        private void outcrops(SplittableRandom rnd) {
            if (!laid) return;
            int k = 0;
            List<double[]> placed = new ArrayList<>();
            for (double z = oasisZ - oasisRz * 1.2; z >= northZ + 30; z -= 9) {
                for (double x = -460; x <= 460; x += 9) {
                    double px = x + range(rnd, -4, 4), pz = z + range(rnd, -4, 4);
                    boolean go = rnd.nextDouble() < 0.3;
                    double t = plateauT(px, pz);
                    if (!go || t < 0.15 || t > 0.75 || glacierSteps(px, pz)) continue;
                    if (summitDist(px, pz) < summitR + 50 || auroraLane(px, pz) < 26 || oasisE(px, pz) < 1.35) continue;
                    if (nearSkyline(px, pz, 10)) continue;
                    boolean crowded = false;
                    for (double[] o : placed) if (Math.hypot(o[0] - px, o[1] - pz) < 30) crowded = true;
                    if (crowded) continue;
                    placed.add(new double[]{px, pz});
                    // uphill direction across the cliff
                    double gx = plateauT(px + 3, pz) - plateauT(px - 3, pz), gz = plateauT(px, pz + 3) - plateauT(px, pz - 3);
                    double gl = Math.hypot(gx, gz);
                    if (gl < 1e-6) continue;
                    gx /= gl;
                    gz /= gl;
                    double along = Math.atan2(gz, gx) + Math.PI / 2;
                    IceSculpture s = new IceSculpture("outcrop_" + (++k));
                    // two to four slanted blocks stacked into the face, leaning out downhill
                    int blocks = 2 + rnd.nextInt(3);
                    for (int i = 0; i < blocks; i++) {
                        double off = range(rnd, -7, 7), up = range(rnd, -4, 3);
                        double bx = px + Math.cos(along) * off + gx * up, bz = pz + Math.sin(along) * off + gz * up;
                        double hx = range(rnd, 2.5, 5), hz = hx * range(rnd, 0.6, 1.0), hy = range(rnd, 2.5, 5.5);
                        double g = Math.floor(plain(bx, bz));
                        double tilt = Math.toRadians(range(rnd, 10, 30)) * (rnd.nextBoolean() ? 1 : -1);
                        s.add(Shape.superquadric(bx, g - 2 + hy, bz, hx, hy, hz, 6, 6, along + range(rnd, -0.5, 0.5), tilt), IceSculpture.Role.ICE, 0);
                    }
                    // the cornice: walk uphill to the cliff's top, then hang a slab out over the drop
                    double cx = px, cz = pz;
                    for (int i = 0; i < 40 && plateauT(cx, cz) < 0.93; i++) {
                        cx += gx;
                        cz += gz;
                    }
                    if (rnd.nextDouble() < 0.7 && plateauT(cx, cz) >= 0.93 && !nearSkyline(cx, cz, 6)
                            && summitDist(cx, cz) > summitR + 50 && auroraLane(cx, cz) > 26) {
                        double top = Math.floor(plain(cx, cz));
                        double len = range(rnd, 6, 10), deep = range(rnd, 3.2, 4.5), thick = range(rnd, 1.6, 2.3);
                        double ox = cx - gx * deep * 0.7, oz = cz - gz * deep * 0.7;
                        s.add(Shape.superquadric(ox, top - thick + 1.2, oz, len, thick, deep, 5, 4, along, 0), IceSculpture.Role.ICE, 0);
                        // icicles from the lip, wherever the ground has dropped away under it
                        for (double w = -len + 1.5; w <= len - 1.5; w += range(rnd, 1.6, 2.8)) {
                            double ix = ox + Math.cos(along) * w - gx * (deep - 1.2), iz = oz + Math.sin(along) * w - gz * (deep - 1.2);
                            double lip = top - 2 * thick + 1.6;
                            if (plain(ix, iz) > lip - 5) continue;
                            s.icicle(ix, lip, iz, range(rnd, 2.5, Math.min(7, lip - plain(ix, iz) - 2)), range(rnd, 0.7, 1.3));
                        }
                    }
                    skyline.add(s.finish());
                }
            }
        }

        /** True when a skyline piece already planned this bind comes within {@code margin} of the column. */
        private boolean nearSkyline(double x, double z, double margin) {
            for (IceSculpture o : skyline)
                if (x > o.minX - margin && x < o.maxX + margin && z > o.minZ - margin && z < o.maxZ + margin) return true;
            return false;
        }

        /** A point of a wave profile: u inward (east), v up from the basin floor, w along the rim, r the radius. */
        private static double[] wp(double x0, double y0, double z0, double u, double v, double w, double r) {
            return new double[]{x0 + u, y0 + v, z0 + w, r};
        }

        private void waveArch(SplittableRandom rnd, double x0, double z0, double floor) {
            IceSculpture s = new IceSculpture("wave_arch");
            // the wave's profile: a wide foot outside the rim, rising steeply, curling over the basin and hanging its
            // crest down toward the rim's cliff
            double[][] prof = {{-4, -8, 21}, {2, 26, 19}, {10, 58, 17}, {22, 84, 15}, {36, 97, 13.5}, {50, 93, 11},
                    {59, 79, 8}, {62, 65, 5}};
            // w along the rim, radius, height and reach scales: a wall about 70 wide whose middle crests highest
            double[][] lanes = {{-26, 0.75, 0.78, 0.82}, {-13, 0.92, 0.92, 0.95}, {0, 1, 1, 1}, {13, 0.95, 0.95, 0.97},
                    {25, 0.78, 0.82, 0.85}};
            for (double[] lane : lanes) {
                double[][] pts = new double[prof.length][];
                for (int i = 0; i < prof.length; i++) {
                    double drift = 3 * Math.sin(i * 0.9 + lane[0]);
                    pts[i] = wp(x0, floor, z0, prof[i][0] * lane[3], prof[i][1] * lane[2], lane[0] + drift, prof[i][2] * lane[1]);
                }
                s.add(Shape.sweep(pts), IceSculpture.Role.ICE, 7);
            }
            // melted lumps along the back and flanks so the mass reads as one poured flow
            for (int k = 0; k < 7; k++) {
                double u = range(rnd, -2, 26), v = range(rnd, 8, 78), w = range(rnd, -30, 30);
                s.add(Shape.sphere(x0 + u - 6, floor + v, z0 + w, range(rnd, 8, 12)), IceSculpture.Role.ICE, 7);
            }
            // the main arch: a tunnel through the wall's foot, framing the dark rim cliff behind it from the basin
            s.hole(Shape.capsule(x0 - 40, floor + 16, z0 + 2, x0 + 40, floor + 20, z0 + 2, 15, 15));
            // round windows through the rising wall, and one down through the crest's turn
            s.hole(Shape.capsule(x0 - 30, floor + 56, z0 - 17, x0 + 34, floor + 60, z0 - 15, 8, 8));
            s.hole(Shape.capsule(x0 - 30, floor + 44, z0 + 20, x0 + 30, floor + 47, z0 + 19, 6.5, 6.5));
            s.hole(Shape.capsule(x0 + 41, floor + 78, z0 - 2, x0 + 43, floor + 115, z0 - 2, 6, 6));
            // long sharp icicles under every lane's curling crest, following that lane's own (scaled) underside
            for (double[] lane : lanes) {
                for (double u = 36; u <= 60; u += 2.5) {
                    double cx = x0 + u * lane[3], cy = floor + profileAt(prof, u) * lane[2], cz = z0 + lane[0] + laneDrift(prof, u, lane[0]);
                    double under = cy - radiusAt(prof, u) * lane[1] * 0.8;
                    for (int k = 0; k < 2; k++) {
                        if (rnd.nextDouble() < 0.3) continue;
                        double ix = cx + range(rnd, -1, 1), iz = cz + range(rnd, -5, 5);
                        double len = rnd.nextDouble() < 0.3 ? range(rnd, 26, 40) : range(rnd, 12, 22);
                        hang(s, ix, under + 1, iz, len, range(rnd, 2.4, 3.4));
                    }
                }
                if (lane[0] == 0) continue;   // the middle lane's tip carries the support pillar
                // a cluster under the curl's very end: one long, two shorter
                double ex = x0 + 62 * lane[3], ey = floor + 65 * lane[2] - 5 * lane[1] + 1, ez = z0 + lane[0] + laneDrift(prof, 62, lane[0]);
                hang(s, ex, ey, ez, range(rnd, 24, 34), 3.0);
                hang(s, ex - 3, ey + 2, ez + range(rnd, -3, 3), range(rnd, 12, 18), 2.4);
                hang(s, ex - 1, ey + 1, ez + range(rnd, 3, 5) * (rnd.nextBoolean() ? 1 : -1), range(rnd, 10, 16), 2.2);
            }
            double tx = x0 + 61, tz = z0 + 1, ty = floor + 66;
            double ground = Math.floor(plain(tx, tz));
            s.icicle(tx, ty, tz, Math.max(12, ty - ground + 2), 4.6);
            for (int k = 0; k < 5; k++) {   // shorter fangs around the support pillar
                double a = k * Math.PI * 2 / 5 + range(rnd, -0.4, 0.4);
                hang(s, tx + Math.cos(a) * 6, ty + 1, tz + Math.sin(a) * 7, range(rnd, 12, 24), range(rnd, 2.2, 3.0));
            }
            skyline.add(s.finish());
            pinesAround(rnd, x0 + 30, z0, 70, 8);
        }

        /** A sharp icicle from ({@code x}, {@code top}, {@code z}) that stops a few blocks above the ground. */
        private void hang(IceSculpture s, double x, double top, double z, double len, double r) {
            double room = top - Math.floor(plain(x, z)) - 4;
            if (room < 6) return;
            s.sharpIcicle(x, top, z, Math.min(len, room), r);
        }

        /** A lane's sideways drift at {@code u}: the sweep's control points wander 3 sin(i 0.9 + w), eased between them. */
        private static double laneDrift(double[][] prof, double u, double w) {
            for (int i = 0; i + 1 < prof.length; i++) {
                if (u <= prof[i + 1][0]) {
                    double t = (u - prof[i][0]) / (prof[i + 1][0] - prof[i][0]);
                    return lerp(3 * Math.sin(i * 0.9 + w), 3 * Math.sin((i + 1) * 0.9 + w), t);
                }
            }
            return 3 * Math.sin((prof.length - 1) * 0.9 + w);
        }

        /** Height of a profile {u, v, r} at {@code u}, linear between its points. */
        private static double profileAt(double[][] prof, double u) {
            for (int i = 0; i + 1 < prof.length; i++) {
                if (u <= prof[i + 1][0]) return lerp(prof[i][1], prof[i + 1][1], (u - prof[i][0]) / (prof[i + 1][0] - prof[i][0]));
            }
            return prof[prof.length - 1][1];
        }

        private static double radiusAt(double[][] prof, double u) {
            for (int i = 0; i + 1 < prof.length; i++) {
                if (u <= prof[i + 1][0]) return lerp(prof[i][2], prof[i + 1][2], (u - prof[i][0]) / (prof[i + 1][0] - prof[i][0]));
            }
            return prof[prof.length - 1][2];
        }

        private void fang(SplittableRandom rnd, double x0, double z0, double foot) {
            IceSculpture s = new IceSculpture("fang");
            // rises from the east rim and hooks over toward the island's centre (west), its tip pointing down
            double[][] prof = {{0, -8, 13}, {-2, 20, 12}, {-4, 40, 10}, {-10, 53, 7.5}, {-20, 59, 5.5}, {-30, 57, 4},
                    {-36, 50, 2.6}, {-37, 45, 1.7}};
            double[][] pts = new double[prof.length][], back = new double[prof.length - 2][];
            for (int i = 0; i < prof.length; i++) pts[i] = new double[]{x0 + prof[i][0], foot + prof[i][1], z0, prof[i][2]};
            for (int i = 0; i < back.length; i++)   // a thick smooth back behind the curve
                back[i] = new double[]{x0 + prof[i][0] + 3, foot + prof[i][1] - 2, z0 + 2, prof[i][2] * 0.8};
            s.add(Shape.sweep(pts), IceSculpture.Role.ICE, 0).add(Shape.sweep(back), IceSculpture.Role.ICE, 4);
            // two sharp icicles hang from the hook's tip, one long, one short
            s.icicle(x0 - 36, foot + 47, z0, range(rnd, 18, 22), 2.2);
            s.icicle(x0 - 31, foot + 52, z0 + 2, range(rnd, 9, 12), 1.8);
            skyline.add(s.finish());
            pinesAround(rnd, x0 - 20, z0, 45, 5);
        }

        private void ribArch(SplittableRandom rnd, double x0, double z0) {
            IceSculpture s = new IceSculpture("rib_arch");
            double g = Math.min(Math.floor(plain(x0, z0 - 15)), Math.floor(plain(x0, z0 + 15)));
            // a smooth horseshoe rib spanning north-south, so it frames the fang seen from the basin
            double[][] pts = {{x0, g - 4, z0 - 15, 5}, {x0 + 1, g + 14, z0 - 15, 4.6}, {x0 + 1, g + 27, z0 - 9, 4.2},
                    {x0, g + 31, z0, 4}, {x0 - 1, g + 27, z0 + 9, 4.2}, {x0 - 1, g + 14, z0 + 15, 4.6}, {x0, g - 4, z0 + 15, 5}};
            s.add(Shape.sweep(pts), IceSculpture.Role.ICE, 0);
            skyline.add(s.finish());
        }

        /** The two monolith peaks: clusters of huge upright ice blocks ringed by tilted prisms on the highest glaciers. */
        private void peaks(SplittableRandom rnd) {
            if (!laid) return;
            List<double[]> best = new ArrayList<>();
            for (double z = northZ + 60; z <= northZ + 300; z += 20) {
                for (double x = -420; x <= 420; x += 20) {
                    if (summitDist(x, z) < summitR + 60 || auroraLane(x, z) < 40) continue;
                    double h = plain(x, z);
                    if (plateauT(x, z) < 0.98) continue;
                    best.add(new double[]{x, z, h});
                }
            }
            best.sort((a, b) -> Double.compare(b[2], a[2]));
            List<double[]> chosen = new ArrayList<>();
            for (double[] c : best) {
                boolean far = true;
                for (double[] o : chosen) if (Math.hypot(c[0] - o[0], c[1] - o[1]) < 220) far = false;
                if (far) chosen.add(c);
                if (chosen.size() == 2) break;
            }
            for (int k = 0; k < chosen.size(); k++) {
                double[] c = chosen.get(k);
                IceSculpture s = new IceSculpture("peak_" + (k + 1));
                double base = Math.floor(c[2]) - 4;
                // core pillars: each a stack of 2-4 chiseled blocks, staggered and turned, the tallest 45-65 high
                int cores = 3 + rnd.nextInt(2);
                for (int i = 0; i < cores; i++) {
                    double a = rnd.nextDouble() * Math.PI * 2, d = i == 0 ? 0 : range(rnd, 10, 16);
                    double px = c[0] + Math.cos(a) * d, pz = c[1] + Math.sin(a) * d;
                    double tall = i == 0 ? range(rnd, 50, 64) : range(rnd, 26, 44), y = base, yaw = rnd.nextDouble() * Math.PI;
                    double half = i == 0 ? range(rnd, 7, 9) : range(rnd, 6, 8);
                    while (y < base + tall - 4) {
                        double hy = Math.min(range(rnd, 5, 9), (base + tall - y) / 2);
                        s.block(px, y, pz, half, hy, half * range(rnd, 0.8, 1.0), yaw, range(rnd, -0.06, 0.06));
                        y += hy * 2 - 0.5;
                        px += range(rnd, -2.5, 2.5);
                        pz += range(rnd, -2.5, 2.5);
                        yaw += range(rnd, -0.35, 0.35);
                        half *= range(rnd, 0.82, 0.95);
                    }
                }
                // aurora seams running out between the core pillars
                for (int i = 0; i < 5; i++) {
                    double a = i * Math.PI * 2 / 5 + range(rnd, -0.3, 0.3);
                    s.seam(c[0] + Math.cos(a) * 9, c[1] + Math.sin(a) * 9, c[0] + Math.cos(a) * 17, c[1] + Math.sin(a) * 17, this::plain);
                }
                // sharp prisms leaning out 20-35 degrees all around
                int prisms = 6 + rnd.nextInt(3);
                for (int i = 0; i < prisms; i++) {
                    double a = i * Math.PI * 2 / prisms + range(rnd, -0.3, 0.3), d = range(rnd, 17, 24);
                    double len = range(rnd, 20, 32), tilt = Math.toRadians(range(rnd, 20, 35)), r0 = range(rnd, 2.6, 3.8);
                    // pitched about the axis across its heading so the tip leans away from the cluster
                    s.add(Shape.superquadric(c[0] + Math.cos(a) * d, base + len * 0.42, c[1] + Math.sin(a) * d,
                            r0, len / 2, r0, 4, 1.3, a, -tilt), IceSculpture.Role.MONOLITH, 0);
                }
                skyline.add(s.finish());
            }
        }

        /** Distance to the nearest aurora bridge corridor's centre line (only past the summit's rim). */
        double auroraLane(double x, double z) {
            if (Double.isNaN(summitX)) return Double.POSITIVE_INFINITY;
            double rx = x - summitX, rz = z - summitZ, best = Double.POSITIVE_INFINITY;
            for (double a : AURORA_ANGLES) {
                double ax = Math.cos(a), az = Math.sin(a);
                if (rx * ax + rz * az <= 0) continue;
                best = Math.min(best, Math.abs(rx * az - rz * ax));
            }
            return best;
        }

        private void pinesAround(SplittableRandom rnd, double x, double z, double reach, int count) {
            for (int tries = 0; tries < count * 6 && count > 0; tries++) {
                double a = rnd.nextDouble() * Math.PI * 2, d = range(rnd, reach * 0.35, reach);
                int px = (int) Math.round(x + Math.cos(a) * d), pz = (int) Math.round(z + Math.sin(a) * d);
                boolean ok = oasisE(px, pz) > 1.35;
                for (int[] p : skylinePines) if (Math.hypot(px - p[0], pz - p[1]) < 8) ok = false;
                if (!ok) continue;
                skylinePines.add(new int[]{px, pz, 14 + rnd.nextInt(8)});
                count--;
            }
        }

        /**
         * A tall columnar pine: a straight redwood trunk wrapped from 3 up in a narrow column of orange needles with
         * a slightly wider skirt every three blocks, narrowing to a spire.
         */
        private static void columnPine(Sculpt s, int x, int y, int z, int th) {
            TreeShapes.grow(s, TreeShapes.Kind.REDWOOD, th >= 18 ? 0 : 1, Math.floorMod(x * 31 + z, 4), x, y, z, (lx, lz) -> Mat.PB_SPIRE_LEAVES);
        }

        /** 0 at the southern shore, 1 at the northern one. */
        double northness(double x, double z) {
            if (!laid) return 0.5;
            double t = (southZ - z + 40 * n2.fbm(x + 123, z, 160, 2)) / (southZ - northZ);
            return Math.max(0, Math.min(1, t));
        }

        /** Oasis distance: below 1 is the basin, about 1.12 the ring of ice walls; infinity without a layout. */
        double oasisE(double x, double z) {
            if (!laid) return Double.POSITIVE_INFINITY;
            return Math.hypot((x - oasisX) / oasisRx, (z - oasisZ) / oasisRz) + 0.12 * n2.fbm(x - 77, z + 31, 80, 2);
        }

        /** Shift of the glacier noise: none in the south and the oasis, more and more toward the north. */
        double glacierShift(double x, double z) {
            if (!laid) return 0;
            double f = northness(x, z);
            return 0.22 * smoothstep(0.5, 0.85, f) - 0.6 * (1 - smoothstep(0.12, 0.3, f)) - 0.7 * (1 - smoothstep(1.1, 1.5, oasisE(x, z)));
        }

        double wallT(double x, double z) {
            return smoothstep(0.10, 0.22, n.fbm(x + 311, z + 907, 190, 2) + 0.05 * n2.fbm(x, z, 30, 1) + glacierShift(x, z));
        }

        /** Floor of the oasis basin, a few blocks below the snowfield. */
        double oasisFloor(double x, double z) {
            return base + 1 + 1.2 * n.fbm(x, z, 40, 2);
        }

        /** Height of the ice walls ringing the oasis (0 off the ring and in its two passes). */
        double oasisRing(double x, double z) {
            if (!laid) return 0;
            double e = oasisE(x, z), q = (e - 1.12) / 0.11;
            if (Math.abs(q) > 3) return 0;
            double a = Math.atan2(z - oasisZ, x - oasisX);   // +pi/2 = south (+z), -pi/2 = north
            double pass = Math.max(Math.exp(-Math.pow((a - Math.PI / 2) / 0.2, 2)), Math.exp(-Math.pow((a + Math.PI / 2) / 0.2, 2)));
            return (17 + 4 * n.fbm(x, z, 40, 1)) * Math.exp(-q * q) * (1 - pass);
        }

        double snow(double x, double z) {
            return base + 4 + 2.5 * n.fbm(x, z, 55, 2) + 0.8 * n.fbm(x, z, 15, 1);
        }

        /** -1..1: high values ease a glacier cliff into a long walkable ramp, low values into an icy staircase. */
        double access(double x, double z) {
            return n2.fbm(x - 640, z + 280, 150, 1);
        }

        /** Glacier height fraction, with the cliffs widened into ramps and staircases where {@link #access} says so. */
        double plateauT(double x, double z) {
            double a = access(x, z);
            double widen = 0.30 * smoothstep(0.22, 0.36, a) + 0.22 * smoothstep(-0.22, -0.36, a);
            return smoothstep(0.10 - widen, 0.22, n.fbm(x + 311, z + 907, 190, 2) + 0.05 * n2.fbm(x, z, 30, 1) + glacierShift(x, z));
        }

        /** True on the stepped parts of a glacier cliff. */
        boolean glacierSteps(double x, double z) {
            double t = plateauT(x, z);
            return t > 0.02 && t < 0.98 && access(x, z) < -0.30;
        }

        /** Snowfields and glaciers, before walls and plateaus. */
        double plain(double x, double z) {
            double top = base + 30 + 5 * n.fbm(x - 77, z, 30, 2);
            if (laid) top += 22 * smoothstep(0.55, 0.95, northness(x, z));   // the northern glaciers stand 22-30 higher
            double h = lerp(snow(x, z), top, plateauT(x, z));
            if (laid) {
                double e = oasisE(x, z);
                if (e < 1.05) h = lerp(h, oasisFloor(x, z), 1 - smoothstep(0.8, 1.05, e));
                h += oasisRing(x, z);
            }
            double sd = summitDist(x, z) + 5 * n2.fbm(x + 19, z - 23, 30, 2);
            if (sd < summitR + 10) h = lerp(h, summitTop + 0.8 * n.fbm(x, z, 25, 1), smoothstep(summitR + 10, summitR, sd));
            h = auroraCorridor(x, z, summitRoad(x, z, h));
            double nd = nodeDist(x, z);
            if (nd < 14) h = lerp(h, base + 1.5, smoothstep(14, 6, nd));
            return falls == null ? h : falls.over(x, z, h);
        }

        /**
         * Bare glacier face: big slanted facets of clear ice, deep blue ice and dark glacier rock (SR2's chiseled ice
         * cliffs), each cell 6-8 across on a grid turned and tipped by the region so the seams run on the diagonal.
         */
        Mat iceFacet(int x, int y, int z) {
            double a = 1.3 * n2.fbm(x + 401, z - 211, 220, 1), ca = Math.cos(a), sa = Math.sin(a);
            double u = x * ca + z * sa + 0.45 * y, v = -x * sa + z * ca - 0.3 * y, w = y - 0.4 * u;
            double r = Noise.hash01(seed ^ 0x1CEFACEL, (int) Math.floor(u / 7), (int) Math.floor(v / 8), (int) Math.floor(w / 6));
            return r < 0.42 ? Mat.GLACIER_ICE_CORE : r < 0.8 ? Mat.GLACIER_DEEP_ICE : Mat.GLACIER_STONE;
        }

        /** Height the aurora bridges climb from their foot to the summit's landing (blueprint 3.1 asks 26-32). */
        static final int AURORA_GAIN = 28;

        /**
         * The ground under and before each aurora bridge: a flat ice floor {@link #AURORA_GAIN} below the bridge's
         * head from the summit cliff out past the bridge's foot, then a 1-in-3.5 snow ramp down to the land around.
         * Glaciers in the way are cut into a gully, snowfields raised into a causeway, so on every seed the bridge
         * climbs the same height and its foot can be walked to.
         */
        private double auroraCorridor(double x, double z, double h) {
            if (Double.isNaN(summitX)) return h;
            double rx = x - summitX, rz = z - summitZ, sd = Math.hypot(rx, rz);
            double flat = summitR + 70;
            if (sd < summitR + 4 || sd > flat + 95) return h;
            double floor = Math.floor(summitTop) + 4 - AURORA_GAIN - 1;
            double ramp = Math.max(base + 3, floor - Math.max(0, sd - flat) / 3.5);
            double radial = smoothstep(summitR + 4, summitR + 10, sd) * (1 - smoothstep(flat + 60, flat + 90, sd));
            for (double a : AURORA_ANGLES) {
                double ax = Math.cos(a), az = Math.sin(a);
                double along = rx * ax + rz * az;
                if (along <= 0) continue;
                double w = radial * (1 - smoothstep(9, 22, Math.abs(rx * az - rz * ax)));
                if (w > 0) h = lerp(h, ramp, w);
            }
            return h;
        }

        double ground(double x, double z) {
            double h = plain(x, z);
            if (!ROUTE_A) return forms.over(x, z, h);
            return crags == null ? h : Math.max(h, crags.apply(x, z, h));
        }

        @Override
        boolean isFocus(int x, int z) {
            double t = wallT(x, z);
            return t > 0.45 && t < 0.55;
        }

        @Override
        Sculpt prepare(int x0, int z0, int x1, int z1, Sculpt.Feather feather) {
            Sculpt s = new Sculpt(x0, z0, x1, z1, HEIGHT, -1, seed).feather(feather);
            int[] at = {Integer.MIN_VALUE, Integer.MIN_VALUE};
            boolean[] steps = {false}, oasis = {false}, pond = {false}, pink = {false}, table = {false}, puddle = {false};
            EmberCrags.Column rocks = new EmberCrags.Column();   // the sculptor goes through one column at a time
            double[] bed = {Double.NaN, 0, 0};
            s.ground(this::ground, c -> {
                if (c.x != at[0] || c.z != at[1]) {   // one landform lookup per column
                    at[0] = c.x;
                    at[1] = c.z;
                    steps[0] = landform(c.x, c.z) == Landforms.Kind.STAIRS || glacierSteps(c.x, c.z);
                    oasis[0] = oasisE(c.x, c.z) < 1.0;
                    pond[0] = crags != null && c.slope < 0.7 && oasisE(c.x, c.z) > 1.4 && plateauT(c.x, c.z) < 0.01 && plain(c.x, c.z) > base + 1
                            && summitDist(c.x, c.z) > summitR + 20 && auroraLane(c.x, c.z) > 26 && frozenPond(c.x, c.z);
                    table[0] = falls != null && falls.near(c.x, c.z) && ground(c.x, c.z) > oasisFloor(c.x, c.z) + 1.5;
                    pink[0] = falls != null && falls.near(c.x, c.z) && falls.pink(c.x, c.z, ground(c.x, c.z));
                    puddle[0] = table[0] && falls.puddle(c.x, c.z);
                }
                if (table[0] || pink[0]) {   // Steamy Falls: smooth pink rock and ruby grass on it, the terraces' layered rock in its cliffs
                    if (c.y < falls.top - 6 && falls.edge(c.x, c.z) < -2)   // in the cave: the way is pink rock too
                        return c.depth == 0 && n2.fbm(c.x + 40, c.z, 9, 2) > -0.25 ? Mat.SS_PINK_ROCK : terraceRock(c.x, c.y, c.z, bed);
                    if (puddle[0] && c.depth == 0) return Mat.WATER;
                    if (pink[0] && c.depth <= 2) return Mat.SS_PINK_ROCK;
                    if (c.slope < 2.2 && c.depth <= 2) return c.depth == 0 ? Mat.BIOME_GRASS : Mat.DIRT;
                    return c.depth == 0 ? Mat.PACKED_ICE : terraceRock(c.x, c.y, c.z, bed);   // bare frozen stone grows wild crops
                }
                if (pond[0] && c.depth == 0) return Mat.CRACKED_GROUND_ICE;
                if (crags != null) {   // a terrace: snow on every shelf and over its rim, the layered rock in its walls
                    crags.column(rocks, c.x, c.z, this::plain);
                    if (crags.rockFor(rocks, c.y) != null) return c.depth < 2 ? Mat.SNOW_BLOCK : terraceRock(c.x, c.y, c.z, bed);
                }
                if (steps[0] && c.depth <= 1) return c.depth == 0 ? Mat.CRACKED_GROUND_ICE : Mat.GLACIER_STONE;
                if (oasis[0]) {   // thawed ground: ruby grass (the biome tints it red) over warm brown earth
                    if (c.depth == 0) return Mat.BIOME_GRASS;
                    if (c.depth <= 3) return Mat.DIRT;
                }
                // SR2's snowfields are smooth: on slopes gentler than about 50 degrees the snow runs deep enough to dress
                // each step's whole face, so a mound reads as one snow cover instead of rings of ice; bare ice shows
                // only where the ground drops two or more blocks a column, cut into big slanted facets
                boolean wall = c.y > snow(c.x, c.z) + 5;
                if (c.slope < 1.3) {
                    if (c.depth <= (int) Math.ceil(c.slope) + 1) return Mat.SNOW_BLOCK;
                } else if (c.depth == 0 && c.slope < 2.2) {
                    return Mat.SNOW_BLOCK;
                }
                if (wall || c.slope >= 1.3) return c.depth <= 6 ? iceFacet(c.x, c.y, c.z) : Mat.BLUE_ICE;
                if (c.depth <= 3) return Mat.PACKED_ICE;
                return c.hash() < 0.15 ? Mat.GLACIER_STONE : Mat.FROZEN_STONE;
            });
            if (crags != null) s.volume((x, y, z, g) -> {   // creases between the rounded layers
                crags.column(rocks, x, z, this::plain);
                return crags.open(rocks, y) ? Mat.AIR : null;
            });
            // ice caves inside the glacier plateaus; they break out where the cliff face cuts through them
            CaveColumns caves = new CaveColumns(x0, z0, x1, z1);
            s.volume((x, y, z, g) -> caves.at(x, y, z, g) ? Mat.AIR : falls == null ? null : falls.hollow(x, y, z));
            if (falls != null) steamyFalls(s);
            // steaming hot springs in the oasis, rimmed with pale travertine
            forCells(s, 30, 10, 0x5B1, (r, ox, oz, sz) -> {
                if (r.nextDouble() > 0.55) return;
                double x = ox + range(r, 6, sz - 6), z = oz + range(r, 6, sz - 6);
                if (oasisE(x, z) > 0.78 || nodeDist(x, z) < 22 || falls != null && falls.near(x, z) && falls.edge(x, z) < 28) return;
                double fl = Math.floor(oasisFloor(x, z)), rx = range(r, 4, 8), rz = rx * range(r, 0.6, 1.0), yaw = r.nextDouble() * Math.PI;
                s.add(Shape.superquadric(x, fl - 0.5, z, rx + 1.6, 1.6, rz + 1.6, 2.2, 3, yaw, 0), c -> Mat.CALCITE, 0);
                s.carve(Shape.superquadric(x, fl + 0.5, z, rx, 2.6, rz, 2.2, 3, yaw, 0), Mat.WATER, fl);
            });
            return s;
        }

        /** What stands on the Steamy Falls table: the round pools with their spikes, the pillars and the rim's boulders. */
        private void steamyFalls(Sculpt s) {
            if (!falls.near(s.x0, s.z0) && !falls.near(s.x1, s.z1) && !falls.near(s.x0, s.z1) && !falls.near(s.x1, s.z0)) return;
            double[] bed = {Double.NaN, 0, 0};
            Sculpt.Painter rock = c -> terraceRock(c.x, c.y, c.z, bed);
            {
                double[] p = SteamyFalls.POOL;
                double x = falls.x + p[0], z = falls.z + p[1], g = Math.floor(falls.surface(x, z, -20)), r = p[2];
                s.add(Shape.superquadric(x, g, z, r + 2, 2.2, r + 2, 2, 4, 0, 0), rock, 0);
                s.carve(Shape.superquadric(x, g + 2, z, r, 3.4, r, 2, 4, 0, 0), Mat.WATER, g);
                double[] m = SteamyFalls.MUSHROOM;
                double mx = falls.x + m[0], mz = falls.z + m[1], mg = Math.floor(falls.surface(mx, mz, -20));
                s.add(Shape.superquadric(mx, mg, mz, 4.2, 5, 4.2, 2, 5, 0, 0), rock, 0);
                Shape cap = Shape.superquadric(mx, mg + 4, mz, m[2], 2, m[2], 2, 3, 0, 0);
                s.add(cap, capped(cap, c -> Mat.BIOME_GRASS, Mat.DIRT, 0.7, rock), 0);
            }
            for (double[] p : SteamyFalls.BUTTRESSES) {
                double[] f = falls.foot(p[0]);
                double h = p[2] / 2 + 3;
                Shape b = Shape.superquadric(f[0], falls.floor - 6 + h, f[1], p[1] * 0.8, h, p[1], 2.6, 3.4, p[0] + 0.35 * Math.sin(p[1] * 7 + p[2]), 0.16);
                s.add(b, capped(b, c -> Mat.SNOW_BLOCK, Mat.SNOW_BLOCK, 0.6, c -> c.depth <= 1 ? Mat.PACKED_ICE : Mat.FROZEN_STONE), 0);   // bare frozen stone grows wild crops
            }
            for (double[] p : SteamyFalls.PILLARS) {
                double x = falls.x + p[0], z = falls.z + p[1], tall = p[2] + 8;
                s.add(Shape.superquadric(x, falls.top - 8 + tall / 2, z, 5.4, tall / 2, 4.7, 3.4, 9, p[0] * 0.05, 0.03), rock, 0);
            }
            for (double[] p : SteamyFalls.BOULDERS) {
                double x = falls.x + p[0], z = falls.z + p[1], r = p[2];
                Shape b = Shape.superquadric(x, falls.top + r * 0.35, z, r, r * 0.95, r * 0.85, 2.8, 3, p[0] * 0.31 + p[1], 0.18);
                s.add(b, capped(b, c -> Mat.BIOME_GRASS, Mat.DIRT, 0.75, rock), 0);
            }
        }

        /** The table's palms, red bushes and snow streaks, the lights in its cave and the geyser on its rock in the cave's pool. */
        private void steamyFallsPlants(Sculpt s) {
            if (s.x1 < falls.x - 80 || s.x0 > falls.x + 80 || s.z1 < falls.z - 72 || s.z0 > falls.z + 72) return;
            int cx = (int) falls.x, cz = (int) falls.z, low = (int) falls.floor;
            lightCave(s, cx - 20, cx + 62, cz - 10, cz + 28, low - 1, (int) falls.top - 5, (x, y, z) -> falls.hollow(x, y, z) == Mat.AIR, 5);
            int[] g = falls.geyser();
            int gy = (int) falls.chamberFloor() - 1;
            if (s.inside(g[0], gy, g[1])) s.set(g[0], gy, g[1], Mat.GORDO_GEYSER);
            SplittableRandom r = new SplittableRandom(seed ^ 0x57EA3F);
            for (int[] p : SteamyFalls.SHRUBS) TreeShapes.grow(s, TreeShapes.Kind.REDWOOD, 2 + r.nextInt(2), r.nextInt(4), cx + p[0], tableTop(p[0], p[1]), cz + p[1], (lx, lz) -> Mat.CRIMSON_SPRUCE_LEAVES);
            for (int[] p : SteamyFalls.PALMS) magmaPalm(s, r, cx + p[0], tableTop(p[0], p[1]), cz + p[1], false);
            double[] m = SteamyFalls.MUSHROOM;
            magmaPalm(s, r, cx + (int) m[0], tableTop(m[0], m[1]) + 5, cz + (int) m[1], false);
            for (int x = s.x0; x <= s.x1; x++) for (int z = s.z0; z <= s.z1; z++) {
                int top = s.top(x, z);
                if (top > falls.top - 8 && s.get(x, top, z) == Mat.SS_PINK_ROCK && s.get(x, top + 1, z) == Mat.AIR && falls.near(x, z) && falls.edge(x, z) < -2 && falls.snowStreak(x, z))
                    s.set(x, top + 1, z, Mat.SNOW_LAYER);
            }
        }

        /** The first open block over the table's own ground, {@code dx, dz} from its middle. */
        private int tableTop(double dx, double dz) {
            double x = falls.x + dx, z = falls.z + dz;
            return (int) Math.floor(falls.surface(x, z, Math.min(0, falls.edge(x, z))));
        }

        /** A roomy ice cave floor spot in column (x, z): {x, y, z, dx, dz} looking along the longest open run, or null. */
        public double[] iceCaveSpot(int x, int z) {
            if (wallT(x, z) < 0.45) return null;
            double sl = snow(x, z);
            for (int y = (int) Math.floor(sl) + 1; y <= sl + 6; y++) {
                if (iceCave(x, y - 1, z, ground(x, z)) || !iceCave(x, y, z, ground(x, z)) || !iceCave(x, y + 2, z, ground(x, z))) continue;
                int best = 0, bdx = 0, bdz = 0;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int k = 1;
                    while (k < 16 && iceCave(x + d[0] * k, y + 1, z + d[1] * k, ground(x + d[0] * k, z + d[1] * k))) k++;
                    if (k > best) { best = k; bdx = d[0]; bdz = d[1]; }
                }
                if (best >= 10 && iceCave(x - bdx * 3, y + 1, z - bdz * 3, ground(x - bdx * 3, z - bdz * 3)))
                    return new double[]{x, y, z, bdx, bdz};
            }
            return null;
        }

        /** The ice caves inside the glacier plateaus. */
        boolean iceCave(int x, int y, int z, double g) {
            return wallT(x, z) >= 0.45 && iceCave(x, y, z, g, snow(x, z));
        }

        private boolean iceCave(int x, int y, int z, double g, double sl) {
            if (y < Math.floor(sl) + 1 || y > sl + 12 || y >= g - 2) return false;
            return n.noise(x / 20.0, y / 8.0, z / 20.0) + 0.3 * n2.noise(x / 8.0, y / 5.0, z / 8.0) - 0.14 * caveRough(x, y, z) > 0.30;
        }

        /**
         * {@link #iceCave} for one piece of land: a column's glacier, snow line and height are worked out once instead of for
         * every block of it (that was three quarters of the zone's generation time).
         */
        private final class CaveColumns {
            private static final int MARGIN = 8;
            private final int x0, z0, w, d;
            /** The column's snow line; NaN not looked at yet, -infinity no glacier and so no cave. */
            private final double[] line, top;

            CaveColumns(int x0, int z0, int x1, int z1) {
                this.x0 = x0 - MARGIN;
                this.z0 = z0 - MARGIN;
                w = x1 - x0 + 1 + 2 * MARGIN;
                d = z1 - z0 + 1 + 2 * MARGIN;
                line = new double[w * d];
                top = new double[w * d];
                java.util.Arrays.fill(line, Double.NaN);
                java.util.Arrays.fill(top, Double.NaN);
            }

            /** {@code g}: the column's height where the caller has it, or NaN for {@link #ground}. */
            boolean at(int x, int y, int z, double g) {
                int i = x - x0, j = z - z0;
                if (i < 0 || j < 0 || i >= w || j >= d) return iceCave(x, y, z, Double.isNaN(g) ? ground(x, z) : g);
                int k = j * w + i;
                double sl = line[k];
                if (Double.isNaN(sl)) line[k] = sl = wallT(x, z) < 0.45 ? Double.NEGATIVE_INFINITY : snow(x, z);
                if (sl == Double.NEGATIVE_INFINITY) return false;
                if (Double.isNaN(g)) {
                    if (Double.isNaN(top[k])) top[k] = ground(x, z);
                    g = top[k];
                }
                return iceCave(x, y, z, g, sl);
            }
        }

        /**
         * Ice caves: SR2's bright blue cracked ice rock (envIceArea_Rock01) all round, on a floor of the same ice in packed
         * chips (snow read grey-green in the teal fog against the blue walls). No accent layer:
         * in Powderfall's teal fog a lavender stratum read as a rust-brown line.
         */
        Mat pbCave(int x, int y, int z, CaveFace f) {
            return f == CaveFace.FLOOR ? Mat.PB_CAVE_ICE_FLOOR : Mat.PB_CAVE_ICE;
        }

        @Override
        TreePlan.Style treeStyle() {
            return TreePlan.Style.POWDER;
        }

        @Override
        public boolean treeMayStand(int x, int z) {
            return wallT(x, z) <= 0.05 && plateauT(x, z) <= 0.02 && !underSkyline(x, z, 3) && (falls == null || !falls.clear(x, z)) && nodeDist(x, z) > 13 && (ROUTE_A || !forms.keepClear(x, z, plain(x, z)));
        }

        @Override
        boolean fruitGround(double x, double z) {
            return oasisE(x, z) < 1;
        }

        @Override
        void decorate(Sculpt s) {
            CaveColumns columns = new CaveColumns(s.x0, s.z0, s.x1, s.z1);
            CaveAir ice = (x, y, z) -> columns.at(x, y, z, Double.NaN);
            skinCave(s, s.x0, s.x1, s.z0, s.z1, 1, s.height - 2, ice, this::pbCave);
            lightCave(s, s.x0, s.x1, s.z0, s.z1, 1, s.height - 2, ice, 4);   // soft light with no visible source (6 apart was dim)
            caveIcicles(s, ice);

            if (!Double.isNaN(summitX)) for (double a : AURORA_ANGLES) auroraBridge(s, a);
            if (falls != null) steamyFallsPlants(s);

            // columnar orange pines at the skyline's feet
            for (int[] p : skylinePines) {
                if (p[0] < s.x0 - 5 || p[0] > s.x1 + 5 || p[1] < s.z0 - 5 || p[1] > s.z1 + 5) continue;
                Sculpt.Surface su = s.surface(p[0], p[1]);
                if (su.y() < 0 || su.mat() != Mat.SNOW_BLOCK || su.wet() || su.y() + p[2] + 6 >= HEIGHT) continue;
                columnPine(s, p[0], su.y() + 1, p[1], p[2]);
            }

            // the plan's woods. The oasis (SR2's cellHotSprings / cellSteamyFalls): magma palms on the warm ground round the
            // springs, crimson spruces behind them. SR2 keeps its magma palms to those cells: the snow has crimson spruces,
            // red-crowned shrubs and glowing aurora pines, each in woods of its own
            woods(s, (x, z) -> oasisE(x, z) < 0.8 ? 15 : 9.5, (r, roll, x, y, z, ground) -> {
                if (ground == Mat.BIOME_GRASS && oasisE(x, z) < 0.75) {
                    magmaPalm(s, r, x, y, z, r.nextDouble() < 0.2);
                } else if (ground == Mat.BIOME_GRASS || ground == Mat.SNOW_BLOCK && roll < 0.5) {   // SR2 crimson spruce (icetree), a third of them the tall half-bare kind
                    crimsonSpruce(s, r, x, y, z, r.nextDouble() < 0.3);
                } else if (ground == Mat.SNOW_BLOCK && roll < 0.7) {
                    TreeShapes.grow(s, TreeShapes.Kind.REDWOOD, 2 + r.nextInt(2), r.nextInt(4), x, y, z, (lx, lz) -> Mat.PB_FROST_SHRUB);
                } else if (ground == Mat.SNOW_BLOCK) {
                    TreeShapes.grow(s, TreeShapes.Kind.AURORA_PINE, 0, r.nextInt(4), x, y, z, (lx, lz) -> Mat.AURORA_PINE_LEAVES);
                }
            });
            plants(s, this, 0x0A6, Mat.BIOME_GRASS, 0.3, Mat.BIOME_SHORT_GRASS, 0.05, Mat.PB_FROST_FLOWER, Mat.OXEYE_DAISY);

            for (int x = s.x0; x <= s.x1; x++) {
                for (int z = s.z0; z <= s.z1; z++) {
                    int top = s.top(x, z);
                    if (top >= 0 && s.get(x, top, z) == Mat.SNOW_BLOCK && s.get(x, top + 1, z) == Mat.AIR && top + 1 < s.height
                            && snowDrift(s, x, top, z)) {
                        // a drift banked against the step: done (no flower or loose layer on it)
                    } else if (top >= 0 && s.get(x, top, z) == Mat.SNOW_BLOCK && s.get(x, top + 1, z) == Mat.AIR) {
                        double roll = hash(63, x, z);
                        if (roll < 0.03) s.set(x, top + 1, z, Mat.AURORA_FLOWER);
                        else if (roll < 0.45) s.set(x, top + 1, z, Mat.SNOW_LAYER);
                    }
                    for (int y = 1; y < top; y++) {
                        Mat above = s.get(x, y + 1, z);
                        boolean roof = above == Mat.FROZEN_STONE || above == Mat.GLACIER_STONE
                                || above == Mat.PACKED_ICE || above == Mat.SNOW_BLOCK;
                        // a hidden light under the roof, not a froglight set into it (no glow blocks scattered over cave rock)
                        if (s.get(x, y, z) == Mat.AIR && roof && Noise.hash01(seed ^ 64, x, y, z) < 0.05 && (crags == null || ground(x, z) <= plain(x, z))) {
                            s.set(x, y, z, Mat.CAVE_LIGHT);
                        }
                    }
                }
            }
        }

        /** Air kept under the lowest icicle: a player walks under, and a jump does not hit it. */
        static final int ICICLE_CLEAR = 4;

        /**
         * Icicles under the ice caves' roofs, one to three blocks long and ending in a tip, in loose groups. Where they
         * hang depends on the position alone, so overlapping windows agree.
         */
        void caveIcicles(Sculpt s, CaveAir ice) {
            for (int x = s.x0; x <= s.x1; x++) {
                for (int z = s.z0; z <= s.z1; z++) {
                    double roll = hash(0x1C1CL, x, z);
                    if (roll > 0.45) continue;
                    for (int y = s.height - 3; y > ICICLE_CLEAR + 1; y--) {
                        if (s.get(x, y, z) != Mat.AIR || s.get(x, y + 1, z) != Mat.PB_CAVE_ICE || !ice.at(x, y, z)) continue;
                        if (roll > 0.45 * smoothstep(0.0, 0.35, n2.noise(x / 7.0, y / 7.0, z / 7.0))) continue;
                        int open = 0, len = 1 + (int) (3 * Noise.hash01(seed ^ 0x1C1DL, x, y, z));
                        while (open < len + ICICLE_CLEAR && s.get(x, y - open, z) == Mat.AIR) open++;
                        len = Math.min(len, open - ICICLE_CLEAR);
                        for (int k = 0; k < len; k++) s.set(x, y - k, z, k == len - 1 ? Mat.ICICLE_TIP : Mat.GLACIER_ICICLE);
                    }
                }
            }
        }

        /**
         * Banks a snow drift (snow layers 4 high, 6 where two sides or a taller step rise) in front of a one-block step
         * up, on bare snow terrain only: the column must stand at the kit's own ground height (no tree, ruin or ice
         * piece on it) and keep clear of the glowing skyline ice, whose light would melt it, and of the walkways.
         * Neighbour heights come from the ground function, so overlapping windows agree. True when one was placed.
         */
        private boolean snowDrift(Sculpt s, int x, int top, int z) {
            if (groundTop(s, x, z) != top) return false;
            int up = 0;
            boolean tall = false;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int t = groundTop(s, x + d[0], z + d[1]);
                if (t == top + 1) up++;
                else if (t >= top + 2) tall = true;
            }
            if (up == 0 && !tall) return false;
            if (underSkyline(x, z, 5) || auroraLane(x, z) < 14 || (!ROUTE_A && forms.keepClear(x, z, plain(x, z)))) return false;
            s.set(x, top + 1, z, up >= 2 || tall ? Mat.SNOW_DRIFT_HIGH : Mat.SNOW_DRIFT);
            return true;
        }

        /** Top solid block of the bare ground at a column (inside the window or not), or -1. */
        private static int groundTop(Sculpt s, int x, int z) {
            double g = s.blendedGround(x, z);
            return Double.isNaN(g) ? -1 : (int) Math.ceil(g - 0.5) - 1;
        }

        /**
         * A night-only aurora light bridge (solid at night, passable by day) from the snowfield up to the summit's
         * rim, heading out at {@code angle}: 3 wide, rising one block every 2.2 so it is walkable.
         */
        /** The three bridges' headings: south, and 115 degrees either side of it. */
        static final double[] AURORA_ANGLES = {Math.PI / 2 - 2.0, Math.PI / 2, Math.PI / 2 + 2.0};

        /**
         * One aurora bridge's ends, {ax, az, ya, bx, bz, yb}: the foot (a, its first block's local y) on the
         * snowfield or glacier and the head (b) over the summit's rim. Its height gain {@code yb - ya} is what
         * the jetpack-free climb asks of the player (blueprint 3.1: 26-32).
         */
        public double[] auroraBridgeEnds(double angle) {
            double dx = Math.cos(angle), dz = Math.sin(angle);
            // ends 3 above the summit's top (the story shelf may sit a little higher than the kit's), then a flat landing
            double bx = summitX + dx * (summitR - 4), bz = summitZ + dz * (summitR - 4), yb = Math.floor(summitTop) + 4;
            double len = 60, ya = yb;
            for (int it = 0; it < 4; it++) {   // settle the foot where the slope meets the ground
                ya = Math.floor(plain(bx + dx * len, bz + dz * len)) + 1;
                len = Math.max(20, (yb - ya) * 2.2);
            }
            return new double[]{bx + dx * len, bz + dz * len, ya, bx, bz, yb};
        }

        /**
         * Every column cell an aurora bridge can occupy, {x, local y, z} with duplicates removed: the same walk
         * {@link #auroraBridge} paints, so the server can resync the bridges' look in small batches at dusk and dawn.
         */
        public List<int[]> auroraBridgeCells() {
            List<int[]> out = new ArrayList<>();
            if (Double.isNaN(summitX)) return out;
            java.util.Set<Long> seen = new java.util.HashSet<>();
            for (double angle : AURORA_ANGLES) {
                double dx = Math.cos(angle), dz = Math.sin(angle);
                double[] e = auroraBridgeEnds(angle);
                double len = Math.hypot(e[0] - e[3], e[1] - e[4]);
                int steps = (int) Math.ceil(len + 16) * 2;
                for (int k = 0; k <= steps; k++) {
                    double d = k * 0.5, t = Math.min(1, d / len);
                    double px = e[0] - dx * d, pz = e[1] - dz * d;
                    int y = (int) Math.floor(lerp(e[2], e[5], t));
                    for (int w = -1; w <= 1; w++) {
                        int x = (int) Math.round(px - dz * w), z = (int) Math.round(pz + dx * w);
                        if (seen.add(((long) x << 40) ^ ((long) (z & 0xFFFFF) << 12) ^ (y & 0xFFF))) out.add(new int[]{x, y, z});
                    }
                }
            }
            return out;
        }

        private void auroraBridge(Sculpt s, double angle) {
            double dx = Math.cos(angle), dz = Math.sin(angle);
            double[] e = auroraBridgeEnds(angle);
            double ax = e[0], az = e[1], ya = e[2], bx = e[3], bz = e[4], yb = e[5];
            double len = Math.hypot(ax - bx, az - bz);
            double ex = bx - dx * 16, ez = bz - dz * 16;
            if (Math.max(ax, ex) + 2 < s.x0 || Math.min(ax, ex) - 2 > s.x1 || Math.max(az, ez) + 2 < s.z0 || Math.min(az, ez) - 2 > s.z1) return;
            double land = 16;
            int steps = (int) Math.ceil(len + land) * 2;
            for (int k = 0; k <= steps; k++) {
                double d = k * 0.5, t = Math.min(1, d / len);
                double px = ax - dx * d, pz = az - dz * d;
                int y = (int) Math.floor(lerp(ya, yb, t));
                if (y < 0 || y >= HEIGHT) continue;
                for (int w = -1; w <= 1; w++) {
                    int x = (int) Math.round(px - dz * w), z = (int) Math.round(pz + dx * w);
                    if (x < s.x0 || x > s.x1 || z < s.z0 || z > s.z1) continue;
                    if (s.get(x, y, z) == Mat.AIR || !s.get(x, y, z).solid()) s.set(x, y, z, Mat.AURORA_BRIDGE);
                }
            }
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
        Sculpt prepare(int x0, int z0, int x1, int z1, Sculpt.Feather feather) {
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

            return s;
        }

        @Override
        void decorate(Sculpt s) {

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
        }
    }
}
