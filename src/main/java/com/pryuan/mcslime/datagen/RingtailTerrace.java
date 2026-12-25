package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.datagen.StoryStructureBuilder.TemplateGrid;
import com.pryuan.mcslime.world.terrain.TreeShapes;

/**
 * SR2's Ringtail Gordo (scene file zoneStrand_Area3): out in the open on a round terrace, in the middle of a great portal
 * ring, before a broken arch of framed stone that stands up behind it like the back of a theatre, tall pale rocks round
 * it an umbrella tree at its edge and a broken stair up the front. Portal flow type B: the way home to Rainbow Fields rises where the Gordo sat.
 * <p>
 * Its front is toward x+ (the marsh's causeway); {@code mcslime:fixed_template} puts it down without turning it, on the
 * level ground {@code ArchipelagoTerrain.RINGTAIL_PAD} lays, ground at {@link #BASE}. It takes the place of the cave the
 * Ringtail had (template ss_gordo_caves, kept for the worlds that hold one).
 */
final class RingtailTerrace {
    /** The template's size, the ground's level, the ring's middle and the terrace's level. */
    static final int NX = 48, NY = 42, NZ = 48, BASE = 4, CX = 26, CZ = 24, TOP = BASE + 8;
    /** The arch: it stands across z, its middle six over the terrace. */
    private static final int AY = TOP + 6, AX0 = 11, AX1 = 15;
    private static final double OUT = 17.4, IN = 11.6;
    private static final String AIR = "minecraft:cave_air", PALE = "mcslime:ss_ruin_stone_pale", STONE = "mcslime:ss_ruin_stone", ROSE = "mcslime:ss_ruin_stone_rose";
    private static final GordoHomes.Skin SKIN = new GordoHomes.Skin("mcslime:starlight_blue_grass", "mcslime:ss_blue_sand", "mcslime:ss_blue_rock",
            "mcslime:ss_cyan_rock", "mcslime:ss_blue_sand", "mcslime:ss_star_glow");
    private static final GordoHomes.Skin WHITE = new GordoHomes.Skin("mcslime:starlight_blue_grass", "mcslime:ss_blue_sand", "mcslime:ss_white_rock",
            "mcslime:ss_white_rock", "mcslime:ss_blue_sand", "mcslime:ss_star_glow");

    private RingtailTerrace() {}

    static TemplateGrid build() {
        TemplateGrid g = new TemplateGrid(NX, NY, NZ);
        // the rocks behind and beside it first: the terrace and the arch cut into them
        for (double[] r : new double[][]{{5, 24, 5.4, 27}, {5.5, 13, 5.2, 32}, {5, 35.5, 5, 23}, {13, 4.5, 4.4, 24}, {21, 4.5, 4, 15}, {13, 43, 4.6, 28}, {22, 43.5, 3.8, 18}, {30, 42, 3.4, 10}, {30, 6, 3.2, 9}})
            spire(g, r[0], r[1], r[2], BASE, (int) r[3]);
        for (int x = 0; x < NX; x++) for (int z = 0; z < NZ; z++) terrace(g, x, z);
        arch(g);
        for (double[] r : new double[][]{{17.5, 36.5, 2.6, 4}, {21, 38.5, 1.9, 2}, {17.8, 10.5, 2.2, 3}}) spire(g, r[0], r[1], r[2], TOP + 1, (int) r[3]);
        stair(g);
        parapet(g);
        // the ring, the portal under the Gordo and the Gordo, looking out over the stair
        for (int dx = -9; dx <= 9; dx++) for (int dz = -9; dz <= 9; dz++) if (Math.hypot(dx, dz) < 9.6) for (int y = TOP + 1; y <= TOP + 6; y++) {
            String at = g.idAt(CX + dx, y, CZ + dz);
            if (at == null || at.contains("rock") || at.contains("grass")) g.set(CX + dx, y, CZ + dz, AIR);
        }
        StoryStructureBuilder.portalRing(g, CX, TOP, CZ, false);
        StoryStructureBuilder.hiddenPad(g, CX, TOP, CZ, StoryStructureBuilder.portalNbt("portal:shortcut_starlight", "link:ss_ringtail_return",
                "portal:niche_starlight", "minecraft:overworld", 0, 73, 0));
        g.addGordo(CX + 0.5, TOP + 1.0, CZ + 0.5, "ringtail", "link:ss_ringtail_return", -90);
        // the zone's map node in its small ruin on the grass beside the stair
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) if (Math.hypot(dx, dz) < 4.2 && 44 + dx < NX) {
            g.set(44 + dx, BASE, 40 + dz, SKIN.top());
            g.set(44 + dx, BASE - 1, 40 + dz, SKIN.sub());
            for (int y = BASE + 1; y <= BASE + 4; y++) g.set(44 + dx, y, 40 + dz, AIR);
        }
        StoryStructureBuilder.nodeRuin(g, 44, BASE + 1, 40, "node:starlight_coast", new double[]{44.5, 36.5, 2.6}, new double[]{47.5, 40.5, 2.6});
        tree(g, 31, CZ + 11, 1);
        // round shrubs as in SR2: either side of the niche and at the terrace's edge
        for (double[] b : new double[][]{{17.5, CZ - 9.5, 2.4, 3.4, 0}, {18, CZ + 10, 2.0, 2.6, 0}, {31.5, CZ - 10.5, 2.2, 2.6, 1}}) shrub(g, b);
        plants(g);
        return g;
    }

    /** How far (x, z) lies outside the terrace's edge; negative inside. Its front half is round. */
    private static double edge(int x, int z) {
        return x >= CX ? Math.hypot(x - CX, z - CZ) - 14.5 : Math.min(Math.hypot(x - CX, z - CZ) - 14.5, Math.max(Math.abs(z - CZ) - 18.6, 8 - x));
    }

    /** The terrace, and round its front a lower one four wide: walls of dressed stone in pale frames, grass on top. */
    private static void terrace(TemplateGrid g, int x, int z) {
        double e = edge(x, z);
        boolean front = x > CX - 6 && Math.abs(z - CZ) < 20;
        if (e > (front ? 4 : 2)) return;
        int top = e <= 0 ? TOP : front ? BASE + 4 : BASE + 5 - 2 * (int) Math.ceil(e);
        double wall = e <= 0 ? e : e - 4;     // how far behind the face of its own wall
        double turn = Math.toDegrees(Math.atan2(z - CZ, x - CX)) / 22.5;
        boolean post = Math.abs(turn - Math.rint(turn)) * Math.toRadians(22.5) * Math.hypot(x - CX, z - CZ) < 0.6;
        for (int y = BASE - 3; y <= top; y++) {
            if (e > 0 && g.idAt(x, y, z) != null) continue;     // a rock stands there
            boolean faced = front && wall > -1.5 && (e > 0 || y > BASE + 4);
            boolean frame = post || y == top || y == BASE || e <= 0 && y == BASE + 5;
            g.set(x, y, z, faced ? frame ? PALE : STONE : y == top ? SKIN.top() : GordoHomes.rockAt(0x4174L, SKIN, x, y, z));
        }
        if (e <= 0) for (int y = TOP + 1; y <= TOP + 4; y++) if (x > AX1 && Math.abs(z - CZ) < 13 && g.idAt(x, y, z) != null) g.set(x, y, z, AIR);
    }

    /** A tall rounded rock standing on y {@code foot}: it narrows a little on the way up to a domed head. */
    private static void spire(TemplateGrid g, double cx, double cz, double r, int foot, int high) {
        long seed = Double.hashCode(cx * 91 + cz);
        for (int x = 0; x < NX; x++) for (int z = 0; z < NZ; z++) {
            double e = Math.hypot(x - cx, z - cz) / r + 0.06 * GordoHomes.noise(seed, x / 4.0, 0.5, z / 4.0);
            if (e >= 1) continue;
            int top = foot + (int) Math.round(high * Math.pow(1 - Math.pow(e, 3), 0.6));
            for (int y = foot - 3; y <= Math.min(top, NY - 1); y++) if (foot == BASE || g.idAt(x, y, z) == null) g.set(x, y, z, GordoHomes.rockAt(seed, WHITE, x, y, z));
        }
    }

    /** The arch: a ring of framed blocks five thick, two of its blocks gone, a lower niche with a framed back wall inside it. */
    private static void arch(TemplateGrid g) {
        for (int z = 0; z < NZ; z++) for (int y = BASE - 3; y < NY; y++) {
            double dz = z - CZ, dy = Math.max(0, y - AY), r = y >= AY ? Math.hypot(dz, dy) : Math.abs(dz);
            if (r > OUT) continue;
            // the blocks: eight round the half circle, the legs' six high
            double turn = Math.toDegrees(Math.atan2(dy, dz)) / 22.5, along = y >= AY ? (turn - Math.rint(turn)) * Math.toRadians(22.5) * r : Math.floorMod(AY - y + 3, 6) - 3;
            int block = y >= AY ? Math.clamp((int) Math.floor(turn), 0, 7) : -1;
            boolean joint = Math.abs(along) < 0.56;
            if (r >= IN) {
                if (y >= AY && gone(block, turn, r)) continue;
                for (int x = AX0; x <= AX1; x++) {
                    int edges = (r < IN + 1 || r > OUT - 1 ? 1 : 0) + (x == AX0 || x == AX1 ? 1 : 0) + (joint || y >= AY && brink(turn) ? 1 : 0);
                    g.set(x, y, z, edges >= 2 ? PALE : Math.floorMod(block, 3) == 1 ? ROSE : STONE);
                }
            } else if (y > TOP) {
                // the niche: an inner arch from eight out, two deeper, and the wall behind it
                boolean inner = r >= 7.6;
                int front = inner ? AX0 + 2 : AX0;
                for (int x = AX0 - 2; x <= AX1; x++) {
                    if (x > front) {
                        g.set(x, y, z, AIR);
                        continue;
                    }
                    boolean line = r >= 7.6 && r < 8.7 || inner && (r > IN - 1 || y >= AY && Math.abs((turn / 2 - Math.rint(turn / 2)) * Math.toRadians(45) * r) < 0.56) || !inner && y == TOP + 6;
                    g.set(x, y, z, line && x == front ? PALE : inner ? STONE : ROSE);
                }
            }
        }
        g.set(AX0 + 3, TOP + 3, CZ - 6, "minecraft:light[level=11]");
        g.set(AX0 + 3, TOP + 3, CZ + 6, "minecraft:light[level=11]");
    }

    /** SR2's has lost a block at one shoulder, and the one after it stands half as thick. */
    private static boolean gone(int block, double turn, double r) {
        return block == 2 || block == 1 && r > 14.6;
    }

    private static boolean brink(double turn) {
        return Math.abs(turn - 3) < 0.18 || Math.abs(turn - 2) < 0.18;
    }

    /** The stair up the front, eight steps of one block, seven across, its sides broken. */
    private static void stair(TemplateGrid g) {
        for (int k = -2; k < 8; k++) for (int z = CZ - 3; z <= CZ + 3; z++) {
            int x = 40 + k, y = Math.min(TOP, TOP - 1 - k);
            boolean side = Math.abs(z - CZ) == 3;
            if (side && k > 0 && (k * 3 + (z > CZ ? 1 : 0)) % 4 == 0) y--;
            for (int q = BASE - 3; q < y; q++) g.set(x, q, z, STONE);
            g.set(x, y, z, PALE);
            for (int q = y + 1; q <= TOP + 4; q++) g.set(x, q, z, AIR);
        }
    }

    /** What is left of the wall round the terrace's front edge: whole stretches one or two high, others gone, and a post either side of the stair. */
    private static void parapet(TemplateGrid g) {
        for (int x = CX + 3; x < 41; x++) for (int z = 0; z < NZ; z++) {
            double e = edge(x, z);
            if (e > 0 || e <= -1.5 || Math.abs(z - CZ) <= 4) continue;
            int part = (int) Math.floor((Math.toDegrees(Math.atan2(z - CZ, x - CX)) + 90) / 13);
            int high = new int[]{2, 1, 0, 2, 1, 1, 1, 0, 1, 2, 0, 1, 2, 1}[Math.clamp(part, 0, 13)];
            for (int k = 1; k <= high; k++) g.set(x, TOP + k, z, k == high ? PALE : STONE);
        }
        for (int s = -1; s <= 1; s += 2) for (int x = 37; x <= 38; x++) for (int k = 0; k < 2; k++) {
            int z = CZ + s * (5 + k), high = s < 0 ? 5 : 3;
            for (int y = BASE; y <= TOP + high; y++) g.set(x, y, z, y == TOP + high || y == TOP + 1 ? PALE : STONE);
        }
    }

    /** One of the strand's own umbrella trees (TreeShapes) at the terrace's edge, its crown over the wall. */
    private static void tree(TemplateGrid g, int x0, int z0, int turn) {
        for (int[] c : TreeShapes.cells(TreeShapes.Kind.SS_UMBRELLA, turn, turn)) {
            int x = x0 + c[0], y = TOP + 1 + c[1], z = z0 + c[2];
            String was = g.idAt(x, y, z);
            if (was == null || StoryStructureBuilder.isOpen(was))
                g.set(x, y, z, c[3] < 0 ? "mcslime:starlight_blue_leaves" : "mcslime:ss_umbrella_tree[facing=" + new String[]{"north", "east", "south", "west"}[turn] + ",part=" + c[3] + "]");
        }
    }

    /** A round shrub {x, z, radius, height, 1 a pink one} on the terrace's grass. */
    private static void shrub(TemplateGrid g, double[] b) {
        for (int x = (int) (b[0] - b[2]); x <= b[0] + b[2]; x++) for (int z = (int) (b[1] - b[2]); z <= b[1] + b[2]; z++) {
            double e = Math.hypot(x - b[0], z - b[1]) / b[2];
            if (e >= 1) continue;
            String over = g.idAt(x, TOP + 1, z);
            if (!SKIN.top().equals(g.idAt(x, TOP, z)) || over != null && !StoryStructureBuilder.isOpen(over)) continue;
            int high = Math.max(1, (int) Math.round(b[3] * Math.sqrt(1 - e * e)));
            for (int q = 1; q <= high; q++) g.set(x, TOP + q, z, b[4] == 1 ? "mcslime:starlight_pink_leaves" : "mcslime:starlight_blue_leaves");
        }
    }

    private static void plants(TemplateGrid g) {
        for (int x = AX1 + 1; x < NX; x++) for (int z = 5; z < NZ - 5; z++) {
            if (Math.hypot(x - CX, z - CZ) < 9.8 || x > 34 && Math.abs(z - CZ) <= 4) continue;
            for (int y : new int[]{BASE, TOP}) {
                String at = g.idAt(x, y + 1, z);
                if (!SKIN.top().equals(g.idAt(x, y, z)) || at != null && !StoryStructureBuilder.isOpen(at)) continue;
                double h = GordoHomes.hash(0x4175L, x, y, z);
                if (h < 0.24) g.set(x, y + 1, z, h < 0.05 ? "mcslime:starlight_glow_shroom_pink" : "mcslime:ss_blue_tuft");
            }
        }
    }
}
