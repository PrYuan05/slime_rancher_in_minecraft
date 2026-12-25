package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.datagen.StoryStructureBuilder.TemplateGrid;

/**
 * SR2 Gordo homes: the natural place each Gordo sits in, built into its own story template so every Gordo has a
 * place of its own (SR2 "All Gordo Locations"). Three kinds of place:
 * <ul>
 *   <li>{@link Hill}: a rounded rock hill with a grass skin, hollowed into a cave (a low overhang, a tall crevice,
 *   a winding tunnel) whose mouth opens to template z+;</li>
 *   <li>{@link #nook}: an open grass hollow ringed by big rounded boulders, open toward z+ (Pink Gordo);</li>
 *   <li>{@link #seaStack}: a sea stack rising out of the water to a carved stone ring platform, with a ledge path
 *   winding up its side (Tabby Gordo).</li>
 * </ul>
 * Shapes are ellipsoids roughened by value noise so they read as weathered rock, not as boxes. Every cell a home
 * leaves unset keeps the world's own terrain; explicit air carves the cave and clears the hollow.
 */
final class GordoHomes {
    private GordoHomes() {}

    static final String AIR = "minecraft:air";

    // ---- noise

    static double hash(long seed, int x, int y, int z) {
        long h = seed ^ x * 0x9E3779B97F4A7C15L ^ y * 0xC2B2AE3D27D4EB4FL ^ z * 0x165667B19E3779F9L;
        h = (h ^ (h >>> 33)) * 0xFF51AFD7ED558CCDL;
        h = (h ^ (h >>> 33)) * 0xC4CEB9FE1A85EC53L;
        h ^= h >>> 33;
        return (h >>> 11) * 0x1.0p-53;
    }

    /** Smooth value noise, about -1..1. */
    static double noise(long seed, double x, double y, double z) {
        int x0 = (int) Math.floor(x), y0 = (int) Math.floor(y), z0 = (int) Math.floor(z);
        double fx = s(x - x0), fy = s(y - y0), fz = s(z - z0);
        double v = 0;
        for (int dx = 0; dx <= 1; dx++) for (int dy = 0; dy <= 1; dy++) for (int dz = 0; dz <= 1; dz++) {
            double w = (dx == 0 ? 1 - fx : fx) * (dy == 0 ? 1 - fy : fy) * (dz == 0 ? 1 - fz : fz);
            v += w * hash(seed, x0 + dx, y0 + dy, z0 + dz);
        }
        return v * 2 - 1;
    }

    private static double s(double t) {
        return t * t * (3 - 2 * t);
    }

    /** Two octaves of {@link #noise} at a scale of {@code scale} blocks. */
    static double rough(long seed, double x, double y, double z, double scale) {
        return 0.65 * noise(seed, x / scale, y / scale, z / scale) + 0.35 * noise(seed + 7, x / (scale * 0.45), y / (scale * 0.45), z / (scale * 0.45));
    }

    /** Block ids a home is dressed in: grass skin, the soil under it, two rock tones, the cave floor and its lights. */
    record Skin(String top, String sub, String rock, String band, String floor, String light) {}

    static final Skin RAINBOW = new Skin("mcslime:rainbow_grass_block", "mcslime:sr2_soil", "mcslime:sr2_soft_rock",
            "mcslime:sr2_soft_rock_light", "mcslime:sr2_soil", "minecraft:pearlescent_froglight");

    // ---- the cave's inside: SR2 cave rock (docs/art_spec_v7/terrain/paint_sr2_cave_rock.py, as the terrain caves)

    /** An invisible light block: SR2's caves light softly with no visible source. */
    static final String HIDDEN_LIGHT = "minecraft:light[level=11]";

    /**
     * The inside of a hill's cave: one rock for the floor, walls and roof (within 0.08 of each other in brightness),
     * one accent {@code band} running along a rock layer of the walls (never single scattered blocks), lava-seam veins
     * hanging from it when {@code vein} / {@code cross} are set, and {@code light} (or null) hidden over the floor.
     */
    record Cave(String floor, String wall, String roof, String band, String vein, String cross, String light) {
        /** The rock lumps and ledges heaped in the cave are its wall rock, with floor patches. */
        Skin furnishing(Skin outside) {
            return new Skin(floor, floor, wall, wall, floor, outside.light());
        }

        Cave withBand(String accent) {
            return new Cave(floor, wall, roof, accent, null, null, light);
        }

        Cave withLight(String l) {
            return new Cave(floor, wall, roof, band, vein, cross, l);
        }
    }

    /** The SR2 cave set: lavender layered walls with a cracked-plate roof stratum, pebbly floor, hidden lights. */
    static final Cave SR2_CAVE = new Cave("mcslime:sr2_cave_floor", "mcslime:sr2_cave_wall", "mcslime:sr2_cave_roof",
            "mcslime:sr2_cave_roof", null, null, HIDDEN_LIGHT);
    /** Ember: lava-plate rock all round, lit by dark-red lava seams (a layer and veins hanging from it). */
    static final Cave EMBER_CAVE = new Cave("mcslime:ev_cave_plate_rock", "mcslime:ev_cave_plate_rock", "mcslime:ev_cave_plate_rock",
            "mcslime:ev_cave_lava_seam", "mcslime:ev_cave_lava_seam_vertical", "mcslime:ev_cave_lava_seam_cross", null);

    /** True on one rock layer about a block thick every 8 blocks of height, gently warped. */
    static boolean stratum(long seed, int x, int y, int z) {
        double w = (y + 2.5 * noise(seed + 91, x / 23.0, 0.5, z / 23.0)) / 8.0;
        return w - Math.floor(w) < 0.14;
    }

    /** A vein column hanging about 5 blocks under a layer (about 1 wall column in 22). */
    static boolean vein(long seed, int x, int y, int z) {
        if (hash(seed + 93, x, 0, z) >= 0.045) return false;
        double w = (y + 2.5 * noise(seed + 91, x / 23.0, 0.5, z / 23.0)) / 8.0;
        double fr = w - Math.floor(w);
        return fr < 0.14 || fr > 0.36;
    }

    /**
     * Skins the rock around a hill's cave in {@code cave}'s rock (floor where air is above, roof where it is below,
     * wall beside it), then hides lights on a 5-block grid up to 4 over the floor. Call it after {@link #build} and
     * before the furnishing and floor scatter.
     */
    static void skinCave(TemplateGrid g, Hill h, int sx, int sy, int sz, Cave cave) {
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) for (int y = 0; y < sy; y++) {
            if (!h.rock(x, y, z) || h.air(x, y, z)) continue;
            if (h.air(x, y + 1, z)) {
                g.set(x, y, z, cave.floor());
            } else if (h.air(x, y - 1, z)) {
                g.set(x, y, z, cave.roof());
            } else if (h.air(x + 1, y, z) || h.air(x - 1, y, z) || h.air(x, y, z + 1) || h.air(x, y, z - 1)) {
                boolean layer = stratum(h.seed, x, y, z), down = cave.vein() != null && vein(h.seed, x, y, z);
                g.set(x, y, z, layer && down ? cave.cross() : layer ? cave.band() : down ? cave.vein() : cave.wall());
            }
        }
        if (cave.light() == null) return;
        for (int x = 2; x < sx; x += 5) for (int z = 2; z < sz; z += 5) {
            for (int y = 1; y < sy - 1; y++) {
                if (!h.air(x, y, z) || h.air(x, y - 1, z)) continue;
                int ly = y;
                while (ly < y + 4 && ly + 1 < sy && h.air(x, ly + 1, z)) ly++;
                g.set(x, ly, z, cave.light());
                break;
            }
        }
    }

    // ---- the cave hill

    /**
     * A rounded hill whose foot sits on template y {@code base} (the cave floor's own block is {@code base}; air starts
     * one above), with a cave chamber inside and a tunnel out along template z+.
     */
    static final class Hill {
        final long seed;
        final double cx, cz;
        final int base;
        double rx = 14, ry = 13, rz = 14;
        /** Chamber centre (template x, z; its floor is the hill's base) and radii; its roof height is {@link #cry}. */
        double kx, kz, crx = 8, cry = 7, crz = 8;
        /** The mouth: half-width and height of the tunnel, and its wander. */
        double mouthHalf = 3.5, mouthHigh = 5, wander = 1.5;
        /** Where the floor stays flat and open (template x, z radius around the chamber centre). */
        double stageR = 5;

        Hill(long seed, double cx, double cz, int base) {
            this.seed = seed;
            this.cx = cx;
            this.cz = cz;
            this.base = base;
            this.kx = cx;
            this.kz = cz;
        }

        Hill size(double rx, double ry, double rz) {
            this.rx = rx;
            this.ry = ry;
            this.rz = rz;
            return this;
        }

        Hill chamber(double kx, double kz, double crx, double cry, double crz, double stageR) {
            this.kx = kx;
            this.kz = kz;
            this.crx = crx;
            this.cry = cry;
            this.crz = crz;
            this.stageR = stageR;
            return this;
        }

        Hill mouth(double half, double high, double wander) {
            this.mouthHalf = half;
            this.mouthHigh = high;
            this.wander = wander;
            return this;
        }

        /** Rock of the hill (cave not yet removed): a lumpy dome above the base, a footing under it. */
        boolean rock(int x, int y, int z) {
            double dx = x + 0.5 - cx, dz = z + 0.5 - cz;
            double warp = 1.6 * rough(seed, x, 0, z, 9);
            double flat = (dx * dx) / (rx * rx) + (dz * dz) / (rz * rz);
            // the footing: a scree skirt that flares out as it goes down, so where the ground falls away from the hill
            // its foot steps down into it as a slope (grass on every step) instead of ending in a ledge
            if (y < base) return Math.sqrt(flat) * Math.max(rx, rz) + warp < Math.max(rx, rz) + 0.3 + 1.5 * (base - y);
            double ly = y + 0.5 - base;
            // a lumpy, lopsided top: broad swells, a shoulder off to one side, small knobs
            double lump = 3.4 * rough(seed + 11, x, 0, z, 11) + 1.3 * rough(seed + 3, x, y, z, 4)
                    + 3.0 * Math.exp(-((dx + rx * 0.35) * (dx + rx * 0.35) + (dz - rz * 0.25) * (dz - rz * 0.25)) / (rx * rx * 0.12));
            double top = ry + lump;
            double e = flat + (ly * ly) / (top * top);
            return e + 0.10 * rough(seed + 5, x, y, z, 5) < 1;
        }

        /** The cave: the chamber (domed, rough walls, flat open stage) and the tunnel out to z+. */
        boolean air(int x, int y, int z) {
            int ly = y - base;
            if (ly < 1) return false;
            double wx = x + 0.5, wy = ly + 0.5, wz = z + 0.5;
            double dx = wx - kx, dz = wz - kz;
            double e = (dx * dx) / (crx * crx) + (dz * dz) / (crz * crz);
            double roof = cry * Math.sqrt(Math.max(0, 1 - e)) + 1.4 * rough(seed + 21, x, y, z, 3.5);
            if (Math.hypot(dx, dz) <= stageR) roof = Math.max(roof, Math.min(cry, 8));
            boolean chamber = e + 0.18 * rough(seed + 23, x, y, z, 4) < 1 && wy < roof;
            if (chamber) return true;
            // tunnel: from inside the chamber out past the hill's z+ edge, an arch section that wanders sideways
            double a = wz - kz;
            if (a < crz * 0.5 || a > (cz + rz + 4) - kz) return false;
            double off = wander * noise(seed + 31, a / 6.0, 0.5, 0.5);
            double u = (wx - kx - off) / mouthHalf, v = wy / mouthHigh;
            return u * u + v * v + 0.22 * rough(seed + 33, x, y, z, 3) < 1;
        }

        boolean solid(int x, int y, int z) {
            return rock(x, y, z) && !air(x, y, z);
        }
    }

    /**
     * Writes a hill into the grid: explicit air for its cave, grass on the gentle outside, soil just under the grass,
     * banded rock everywhere else, the cave floor in the skin's floor block, and a few lights set into the cave roof.
     */
    static void build(TemplateGrid g, Hill h, Skin skin, int sx, int sy, int sz, double lightChance) {
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) for (int y = 0; y < sy; y++) {
            if (h.air(x, y, z)) {
                g.set(x, y, z, AIR);
                continue;
            }
            if (!h.rock(x, y, z)) continue;
            boolean caveAbove = h.air(x, y + 1, z);
            boolean openAbove = !h.rock(x, y + 1, z);
            if (caveAbove) {
                g.set(x, y, z, y == h.base ? skin.floor() : rockAt(h.seed, skin, x, y, z));
                continue;
            }
            boolean caveBelow = h.air(x, y - 1, z);
            if (caveBelow && hash(h.seed + 41, x, y, z) < lightChance) {
                g.set(x, y, z, skin.light());
                continue;
            }
            if (openAbove) {
                int around = 0;
                if (h.rock(x + 1, y, z)) around++;
                if (h.rock(x - 1, y, z)) around++;
                if (h.rock(x, y, z + 1)) around++;
                if (h.rock(x, y, z - 1)) around++;
                g.set(x, y, z, around >= 2 || y < h.base ? skin.top() : rockAt(h.seed, skin, x, y, z));
                continue;
            }
            // soil only straight under the grass and hidden on every side (no brown rings on the terrace steps)
            boolean nearTop = !h.rock(x, y + 2, z) || !h.rock(x, y + 3, z);
            boolean hidden = h.rock(x + 1, y, z) && h.rock(x - 1, y, z) && h.rock(x, y, z + 1) && h.rock(x, y, z - 1);
            g.set(x, y, z, nearTop && hidden && !h.air(x, y + 2, z) ? skin.sub() : rockAt(h.seed, skin, x, y, z));
        }
    }

    /**
     * Rock in irregular patches of the second tone, a little flattened so they lean toward the strata, never in
     * level rings (level bands turn a dome into a layer cake).
     */
    static String rockAt(long seed, Skin skin, int x, int y, int z) {
        double p = noise(seed + 51, x / 4.5, y / 2.6, z / 4.5) + 0.35 * noise(seed + 53, x / 2.0, y / 2.0, z / 2.0);
        return p > 0.32 ? skin.band() : skin.rock();
    }

    /** Scatters {@code block} on open cave floor cells (floor solid, two air above, outside the keep-out circles). */
    static void floorScatter(TemplateGrid g, Hill h, int sx, int sz, String block, double chance, long salt, double[]... keepOut) {
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
            int y = h.base + 1;
            if (!h.air(x, y, z) || !h.air(x, y + 1, z) || h.air(x, y - 1, z)) continue;
            if (!AIR.equals(g.idAt(x, y, z))) continue;   // already furnished
            if (hash(h.seed + salt, x, 0, z) >= chance) continue;
            boolean kept = false;
            for (double[] k : keepOut) if (Math.hypot(x + 0.5 - k[0], z + 0.5 - k[1]) < k[2]) kept = true;
            if (!kept) g.set(x, y, z, block);
        }
    }

    /**
     * Fills a cave so it is not a bare hall: rock lumps and ledges heaped against the walls (one or two blocks, more
     * where the noise swells), stalactites hanging from the roof, and the skin's top block in mossy patches on the
     * floor. Nothing goes inside the keep-out circles {x, z, r} (the Gordo, its stage and the things players use) or
     * in the tunnel's middle, so the way in stays clear.
     */
    static void furnish(TemplateGrid g, Hill h, Skin skin, int sx, int sy, int sz, long salt, double[]... keepOut) {
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
            boolean kept = false;
            for (double[] k : keepOut) if (Math.hypot(x + 0.5 - k[0], z + 0.5 - k[1]) < k[2]) kept = true;
            boolean lane = Math.abs(x + 0.5 - h.kx) < 1.6 && z + 0.5 > h.kz;   // the walk from the mouth to the Gordo
            int y = h.base + 1;
            boolean floor = h.air(x, y, z) && !h.air(x, y - 1, z);
            if (floor && !kept && !lane) {
                // how close is the wall (in this layer)?
                int near = 9;
                for (int r = 1; r <= 3 && near == 9; r++) {
                    for (int[] d : new int[][]{{r, 0}, {-r, 0}, {0, r}, {0, -r}, {r, r}, {-r, -r}, {r, -r}, {-r, r}}) {
                        if (!h.air(x + d[0], y, z + d[1])) {
                            near = r;
                            break;
                        }
                    }
                }
                double swell = noise(h.seed + salt, x / 3.0, 0.5, z / 3.0);
                int heap = near == 1 ? (swell > -0.1 ? 1 : 0) + (swell > 0.3 ? 1 : 0) + (swell > 0.65 ? 1 : 0)
                        : near == 2 && swell > 0.5 ? 1 : 0;
                for (int k = 0; k < heap; k++) if (h.air(x, y + k, z) && h.air(x, y + k + 2, z)) g.set(x, y + k, z, rockAt(h.seed, skin, x, y + k, z));
                if (heap == 0 && noise(h.seed + salt + 7, x / 2.5, 0.5, z / 2.5) > 0.35) g.set(x, y - 1, z, skin.top());
            }
            // stalactites: from roof cells with at least four clear blocks under them
            for (int yy = sy - 2; yy > h.base + 4; yy--) {
                if (!h.air(x, yy, z) || h.air(x, yy + 1, z)) continue;
                if (kept || hash(h.seed + salt + 3, x, yy, z) > 0.16) break;
                int clear = 0;
                while (clear < 8 && h.air(x, yy - clear, z)) clear++;
                int len = clear >= 6 ? 1 + (int) (hash(h.seed + salt + 5, x, 0, z) * 3) : clear >= 4 ? 1 : 0;
                for (int k = 0; k < len; k++) g.set(x, yy - k, z, rockAt(h.seed, skin, x, yy - k, z));
                break;
            }
        }
    }

    /** Swaps some outside surface cells of {@code top} (open sky above) for {@code block}, in small patches. */
    static void topSpeckle(TemplateGrid g, int sx, int sy, int sz, String top, String block, double chance, long salt) {
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
            for (int y = sy - 1; y >= 0; y--) {
                String id = g.idAt(x, y, z);
                if (id == null || AIR.equals(id)) continue;
                if (top.equals(id) && noise(salt, x / 2.2, 0.5, z / 2.2) + 0.6 * (hash(salt, x, y, z) - 0.5) > 1 - 4 * chance) g.set(x, y, z, block);
                break;
            }
        }
    }

    /** Sets {@code block} on wall cells of the cave (rock beside cave air) with chance {@code chance}. */
    static void wallSpeckle(TemplateGrid g, Hill h, int sx, int sy, int sz, String block, double chance, long salt) {
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) for (int y = h.base + 1; y < sy; y++) {
            if (!h.solid(x, y, z)) continue;
            boolean wall = h.air(x + 1, y, z) || h.air(x - 1, y, z) || h.air(x, y, z + 1) || h.air(x, y, z - 1);
            if (wall && hash(h.seed + salt, x, y, z) < chance) g.set(x, y, z, block);
        }
    }

    /** A round platform of {@code radius} on template y {@code y} centred on (cx, cz). */
    static void disc(TemplateGrid g, double cx, double cz, int y, double radius, String block) {
        for (int x = (int) Math.floor(cx - radius); x <= (int) Math.ceil(cx + radius); x++) {
            for (int z = (int) Math.floor(cz - radius); z <= (int) Math.ceil(cz + radius); z++) {
                if (Math.hypot(x + 0.5 - cx, z + 0.5 - cz) <= radius) g.set(x, y, z, block);
            }
        }
    }

    // ---- the boulder nook (Pink)

    /**
     * An open grass hollow of radius {@code r} (floor block at template y {@code base}) ringed by big rounded boulders
     * with a gap toward z+, the ground under it filled down to y 0 and the air over it cleared.
     */
    static void nook(TemplateGrid g, long seed, double cx, double cz, int base, double r, int sx, int sy, int sz, Skin skin) {
        // the boulder ring: six big loaves, the gap at z+ (angle pi/2)
        int n = 6;
        double[][] boulders = new double[n][];
        for (int i = 0; i < n; i++) {
            double a = Math.PI / 2 + Math.PI / 5 + i * (2 * Math.PI - 2 * Math.PI / 5) / (n - 1) + 0.18 * (hash(seed, i, 1, 0) - 0.5);
            double d = r - 1.5 + 1.5 * hash(seed, i, 2, 0);
            double brx = 3.6 + 1.6 * hash(seed, i, 3, 0), bry = 4.5 + 4.0 * hash(seed, i, 4, 0), brz = 3.4 + 1.4 * hash(seed, i, 5, 0);
            boulders[i] = new double[]{cx + Math.cos(a) * d, base + bry * 0.55, cz + Math.sin(a) * d, brx, bry, brz, a};
        }
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
            double dx = x + 0.5 - cx, dz = z + 0.5 - cz, d = Math.hypot(dx, dz);
            double edge = r + 4 + 1.5 * rough(seed, x, 0, z, 6);
            for (int y = 0; y < sy; y++) {
                boolean boulder = false;
                for (double[] b : boulders) {
                    double ux = x + 0.5 - b[0], uy = y + 0.5 - b[1], uz = z + 0.5 - b[2];
                    double ca = Math.cos(b[6]), sa = Math.sin(b[6]);
                    double rx = ux * ca + uz * sa, rz = -ux * sa + uz * ca;   // loaves lie along the ring's radius
                    double e = rx * rx / (b[3] * b[3]) + uy * uy / (b[4] * b[4]) + rz * rz / (b[5] * b[5]);
                    if (e + 0.16 * rough(seed + 9, x, y, z, 3.5) < 1) boulder = true;
                }
                if (boulder) {
                    boolean openAbove = true;
                    for (double[] b : boulders) {
                        double ux = x + 0.5 - b[0], uy = y + 1.5 - b[1], uz = z + 0.5 - b[2];
                        double ca = Math.cos(b[6]), sa = Math.sin(b[6]);
                        double rx = ux * ca + uz * sa, rz = -ux * sa + uz * ca;
                        if (rx * rx / (b[3] * b[3]) + uy * uy / (b[4] * b[4]) + rz * rz / (b[5] * b[5]) + 0.16 * rough(seed + 9, x, y + 1, z, 3.5) < 1) openAbove = false;
                    }
                    g.set(x, y, z, openAbove && y > base + 3 ? skin.top() : rockAt(seed, skin, x, y, z));
                    continue;
                }
                // the ground disc flares out as it goes down (a grassy slope where the land falls away, no ledge)
                double edgeHere = y >= base ? edge : edge + 1.5 * (base - y), edgeAbove = y + 1 >= base ? edge : edge + 1.5 * (base - y - 1);
                if (d > edgeHere) continue;
                if (y < base && d > edgeAbove) g.set(x, y, z, skin.top());
                else if (y < base - 2) g.set(x, y, z, rockAt(seed, skin, x, y, z));
                else if (y < base) g.set(x, y, z, skin.sub());
                else if (y == base) g.set(x, y, z, skin.top());
                else if (d < r + 1 && y <= base + 12) g.set(x, y, z, AIR);
            }
        }
    }

    // ---- the sea stack (Tabby)

    /**
     * A sea stack centred on (cx, cz) from template y 0 (under the sea floor) up to its top surface at y {@code top},
     * the water line at y {@code water}. Shore stone below and around the water line, banded soft rock above, a grass
     * rim round the top, and a ledge path winding up from the water to the rim. Returns the top's radius.
     */
    static double seaStack(TemplateGrid g, long seed, double cx, double cz, int water, int top, int sx, int sz, Skin skin) {
        double foot = 12.2, topR = 10.6;   // wide enough at the top for the portal ring the Gordo sits in
        for (int y = 0; y <= top; y++) {
            double t = (double) y / top;
            double r = foot - 1.6 * t + (y >= top - 1 ? 0.8 : 0);   // tapers upward, a slight lip at the very top
            for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
                double dx = x + 0.5 - cx, dz = z + 0.5 - cz;
                double rr = r + 0.9 * rough(seed, x, y, z, 4) + 0.6 * noise(seed + 2, Math.atan2(dz, dx) * 2.2, y / 5.0, 0.5);
                if (Math.hypot(dx, dz) >= rr) continue;
                String b;
                if (y == top) b = Math.hypot(dx, dz) > rr - 1.6 ? skin.top() : skin.sub();
                else if (y <= water + 2) b = (y + (int) (2 * hash(seed, x, y, z))) % 4 == 0 ? "mcslime:sr2_sand" : "mcslime:sr2_sandstone";
                else b = rockAt(seed, skin, x, y, z);
                g.set(x, y, z, b);
            }
        }
        // the ledge path: a shelf of rock that winds once round the stack, rising a block every 22.5 degrees
        int steps = top - water;
        for (int k = 0; k < steps; k++) {
            int y = water + k;
            double r = foot - 1.6 * ((double) y / top);
            for (double a = k * 2 * Math.PI / 16; a < (k + 1) * 2 * Math.PI / 16 + 0.02; a += 0.05) {
                for (double out = r + 0.2; out <= r + 2.0; out += 0.5) {
                    int x = (int) Math.floor(cx + Math.cos(a) * out), z = (int) Math.floor(cz + Math.sin(a) * out);
                    if (x < 0 || z < 0 || x >= sx || z >= sz) continue;
                    g.set(x, y, z, rockAt(seed, skin, x, y, z));
                    for (int up = 1; up <= 3 && y + up < top; up++) {
                        String above = g.idAt(x, y + up, z);
                        if (above != null) g.set(x, y + up, z, AIR);   // headroom through the stack's flank
                    }
                }
            }
        }
        return topR;
    }
}
