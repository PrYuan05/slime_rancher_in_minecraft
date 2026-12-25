package com.pryuan.mcslime.datagen;

/**
 * SR2's arrival at Powderfall Bluffs (cellSaberLandingTeleporterCave), in the template of story_pb_saber_return: the
 * way out of the vault is a great ring on the floor of an ice cave with near upright walls, a snowy ledge along its
 * back, slabs of ice, icicles under a roof with a hole in it, and one tall mouth out onto the snow. SR2's cave is about
 * 60 long and 20 high over the ring; here it is 32 across and 17 high, as the summit also holds the Saber Gordo, which
 * the mouth looks out at (south, toward the hot springs). Outside it is an ice cliff with snow on its ledges, let into
 * a snow hill that runs down on the other three sides.
 */
final class PowderfallCave {
    /** The arrival ring's middle (template x, z), and how far the cave reaches from it: inside, and with its walls. */
    static final int X = 29, Z = 29;
    static final double IN = 15.5, OUT = 19.5;
    /** The roof's height over the floor, inside and outside. */
    static final double ROOF = 17, TOP = 20.5;
    /** The mouth, toward the Saber Gordo (z+): half its width at the ground, and its height. */
    static final double MOUTH = 7.5, MOUTH_HIGH = 11.5;
    /** The hole in the roof (offset from the middle) and its radius. */
    private static final double HOLE_X = -5, HOLE_Z = 5, HOLE_R = 4;
    private static final long SEED = 0x5ABECL;

    private PowderfallCave() {}

    private static double pow(double v, double p) {
        return Math.pow(Math.max(0, v), p);
    }

    /** The room alone, {@code wall} wider than it is: under 1 is inside. */
    private static double room(double dx, double up, double dz, double wall) {
        double rough = 0.11 * GordoHomes.rough(SEED, dx + 90, up * 0.6, dz + 90, 7);
        return pow(Math.hypot(dx, dz * 0.97) / (IN + wall) + rough, 3.4) + pow(up / (ROOF + wall + 2.2 * GordoHomes.noise(SEED + 1, dx / 6, 0.5, dz / 6)), 3.4);
    }

    /** How deep inside the cave's open space a cell {@code up} over the floor lies: under 1 is open. */
    private static double inside(double dx, double up, double dz) {
        double rough = 0.11 * GordoHomes.rough(SEED, dx + 90, up * 0.6, dz + 90, 7);
        double out = dz > 0 ? 9 : pow(Math.abs(dx + 1.5 * GordoHomes.noise(SEED + 2, up / 4, 0.5, 0.5)) / MOUTH + rough, 2.4) + pow(up / MOUTH_HIGH, 2.4);
        double hole = up < 9 ? 9 : Math.hypot(dx - HOLE_X, dz - HOLE_Z) / HOLE_R + 2.2 * rough;
        return Math.min(room(dx, up, dz, 0), Math.min(out, hole));
    }

    /** Under 1 is within the hump's outside: lumpy, wider at its foot. */
    private static double outside(double dx, double up, double dz) {
        double foot = 2.4 * pow(1 - up / 7, 1.5), rough = 0.16 * GordoHomes.noise(SEED + 3, (dx + 70) / 8, up / 9, (dz + 70) / 8);
        double ledge = 0.05 * (Math.floorMod((int) Math.floor(up + 2 * GordoHomes.noise(SEED + 4, dx / 9, 0.5, dz / 9)), 6) < 3 ? 1 : 0);
        return pow(Math.hypot(dx, dz) / (OUT + foot) + rough + ledge, 2.7) + pow(up / (TOP + 2.6 * GordoHomes.noise(SEED + 5, dx / 7, 0.5, dz / 7)), 2.7);
    }

    /** The snow hill's height over the ground: up the back and the sides, none before the mouth. */
    private static double hill(double dx, double dz) {
        double d = Math.hypot(dx, dz), back = smooth((dz + 9 + 3 * GordoHomes.noise(SEED + 9, dx / 7, 0.5, 0.5)) / 13);
        return back * (15 + 3 * GordoHomes.noise(SEED + 10, dx / 9, 0.5, dz / 9)) * (1 - smooth((d - 14 - 2.5 * GordoHomes.noise(SEED + 11, dx / 6, 0.5, dz / 6)) / 14));
    }

    /** The bluffs' own rock: packed ice with a seam of frozen stone every nine blocks. */
    private static String rock(int x, int y, int z) {
        return Math.floorMod((int) Math.floor(y + 4 + 3 * GordoHomes.noise(SEED + 6, x / 14.0, 0.5, z / 14.0)), 9) < 2 ? "mcslime:frozen_stone" : "minecraft:packed_ice";
    }

    /** The hump and the room in it, round the ring's middle on ground level {@code y}. The ring goes in afterwards. */
    static void cave(StoryStructureBuilder.TemplateGrid g, int y) {
        for (int x = 0; x < g.sizeX(); x++) for (int z = 0; z < g.sizeZ(); z++) {
            double dx = x - X, dz = Z - z, hill = hill(dx, dz);   // dz grows toward the back wall
            if (Math.hypot(dx, dz) > OUT + 6 && hill < 0.5) continue;
            int covered = 0;
            for (int k = g.sizeY() - 1 - y; k >= 1; k--) {
                boolean open = inside(dx, k - 1, dz) < 1, cliff = outside(dx, k - 1, dz) < 1 || room(dx, k - 1, dz, 2.5) < 1;
                if (!cliff && k > Math.round(hill)) {
                    covered = 0;
                    continue;
                }
                if (open) {
                    g.set(x, y + k, z, "minecraft:cave_air");
                    covered = 0;
                } else {
                    // snow lies on whatever faces up, deeper on the hill
                    g.set(x, y + k, z, covered++ < (cliff ? 1 : 3) ? "minecraft:snow_block" : rock(x, y + k, z));
                }
            }
            if (outside(dx, 0, dz) < 1 || hill >= 0.5) {
                boolean floor = inside(dx, 0, dz) < 1;
                g.set(x, y, z, floor ? GordoHomes.noise(SEED + 7, x / 4.0, 0.5, z / 4.0) < -0.1 ? "mcslime:frozen_stone" : "minecraft:snow_block" : outside(dx, 0, dz) < 1 && hill < 0.5 ? rock(x, y, z) : "minecraft:snow_block");
                g.set(x, y - 1, z, "mcslime:frozen_stone");
            }
        }
    }

    /** What stands and hangs in the cave, once the ring and its ruins are in: the ledge, the slabs, the icicles, light. */
    static void dress(StoryStructureBuilder.TemplateGrid g, int y) {
        // the ledge along the back wall, two steps up, dying away toward the mouth
        for (int x = 0; x < g.sizeX(); x++) for (int z = 0; z < g.sizeZ(); z++) {
            double dx = x - X, dz = Z - z, d = Math.hypot(dx, dz), a = Math.atan2(dz, dx + 0.001);
            double h = (4.4 * Math.sin(a + 0.35) + 0.6) * smooth((d - 11.4) / 2.6) + 0.8 * GordoHomes.noise(SEED + 8, x / 4.0, 0.5, z / 4.0);
            for (int k = 1; k <= Math.round(h) && air(g, x, y + k, z); k++) g.set(x, y + k, z, k == Math.round(h) ? "minecraft:snow_block" : rock(x, y + k, z));
        }
        // slabs of ice (SR2's iceCube03) by the wall: two by two, three or four high
        java.util.Random r = new java.util.Random(SEED);
        double[] at = {0.35, 1.2, 2.2, 2.95, 3.6, 5.85};
        for (double q : at) {
            int x = X + (int) Math.round(Math.cos(q) * 12.6), z = Z - (int) Math.round(Math.sin(q) * 12.6), high = 3 + r.nextInt(3);
            String ice = r.nextBoolean() ? "minecraft:blue_ice" : "minecraft:packed_ice";
            for (int i = 0; i < 2; i++) for (int j = 0; j < 2; j++) {
                int foot = y + 1;
                while (foot < y + 8 && !air(g, x + i, foot, z + j)) foot++;
                for (int k = 0; k < high - (i == 1 && j == 1 ? 1 : 0) && air(g, x + i, foot + k, z + j); k++) g.set(x + i, foot + k, z + j, ice);
            }
        }
        // icicles: thick cones under the roof, none over the ring's middle or in the way through the mouth
        for (int n = 0, tries = 0; n < 11 && tries < 400; tries++) {
            double a = r.nextDouble() * Math.PI * 2, d = 6 + r.nextDouble() * 8;
            int x = X + (int) Math.round(Math.cos(a) * d), z = Z + (int) Math.round(Math.sin(a) * d), top = y + 7;
            if (Math.abs(x - X) < 5 && z > Z || Math.hypot(x - X - HOLE_X, Z - z - HOLE_Z) < HOLE_R + 2.5 || !air(g, x, top, z)) continue;
            while (top < g.sizeY() - 2 && air(g, x, top + 1, z)) top++;
            if (top < y + 10) continue;
            int len = 4 + r.nextInt(5);
            for (int i = -2; i <= 2; i++) for (int j = -2; j <= 2; j++) {
                double off = Math.hypot(i, j);
                int down = (int) Math.round(len * (1 - off / (1.2 + len / 8.0)));
                for (int k = 0; k <= 3; k++) if (off <= 1.5 && down > 0 && air(g, x + i, top + k, z + j)) g.set(x + i, top + k, z + j, "minecraft:packed_ice");
                for (int k = 0; k < down && top - k > y + 5; k++) if (air(g, x + i, top - k, z + j)) g.set(x + i, top - k, z + j, off > 0 && k < 2 ? "minecraft:packed_ice" : "minecraft:blue_ice");
            }
            n++;
        }
        for (int dx = -12; dx <= 12; dx += 6) for (int dz = -12; dz <= 12; dz += 6) for (int k : new int[]{5, 11})
            if (air(g, X + dx, y + k, Z + dz)) g.set(X + dx, y + k, Z + dz, "minecraft:light[level=11]");
    }

    private static double smooth(double t) {
        double v = Math.max(0, Math.min(1, t));
        return v * v * (3 - 2 * v);
    }

    private static boolean air(StoryStructureBuilder.TemplateGrid g, int x, int y, int z) {
        return "minecraft:cave_air".equals(g.idAt(x, y, z));
    }
}
