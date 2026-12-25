package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.block.PlortStatuePartBlock;
import com.pryuan.mcslime.block.VaultSealBlockEntity;
import net.minecraft.nbt.CompoundTag;

import static com.pryuan.mcslime.datagen.StoryStructureBuilder.RUIN_DRESSED;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.RUIN_WEATHERED;

/**
 * SR2's way from Ember Valley to Powderfall Bluffs, in the waterfall vault (story_ev_waterfall_vault): a round chamber
 * with a great seal in its floor (12.9 x 11.3 in SR2) inside a C-shaped wall 10 to 13 out, open toward the way in, and
 * the Boom, Tabby and Batty statues let into that wall on plinths, all facing the seal. Feeding all three opens
 * {@code gate:ev_waterfall_vault}; the seal grinds down {@link #DEPTH} blocks ({@link VaultSealBlockEntity}), carrying
 * whoever stands on it into an ice crystal cave under the floor, where the 3 x 3 portal to Powderfall waits inside its
 * great ring (lit by the same flag), broken stonework round it. Once the seal is down a geyser opens in its middle: the
 * way back up.
 *
 * <p>The vault template's chamber floor is level {@link #DEPTH} (the room's jigsaw sits there, so the room stays
 * where the Ember kit carved it); levels 0 .. DEPTH - 1 are the ice cave, carved out of the kit's rock. The room keeps
 * its own z+ toward world south ({@code mcslime:fixed_facing}): the way in, the kit's tunnel, comes from the north.
 */
final class VaultIceCave {
    /** How far under the chamber floor the ice cave's floor lies: the seal's fall (19 in SR2). */
    static final int DEPTH = 16;
    /** The template's side: the middle cell is the seal's. */
    static final int SIZE = 63;
    /** The seal's middle (template x, z) and radius. */
    static final int SEAL_X = SIZE / 2, SEAL_Z = SIZE / 2;
    static final double SEAL_R = 6;
    /** The C-shaped wall round the seal: its inner and outer radius, and how far round from north (radians) its two ends stand. */
    static final double WALL_IN = 10.3, WALL_OUT = 12.7, WALL_END = Math.toRadians(62);
    /** The big statues' middles round the seal (template x, z): west, east, south. */
    static final int[][] STATUE_SPOTS = {{SEAL_X - 9, SEAL_Z}, {SEAL_X + 9, SEAL_Z}, {SEAL_X, SEAL_Z + 9}};
    /** How high each spot's plinth is (SR2's statues stand at different heights). */
    static final int[] PLINTH = {2, 1, 3};
    /** The Powderfall portal's middle in the ice cave (template x, z). */
    static final int PORTAL_X = SEAL_X, PORTAL_Z = SEAL_Z + 16;
    /** The Crystal Gordo's middle and the geyser beside it (template x, z), in the wall's gap west of the way in. */
    static final int GORDO_X = SEAL_X - 7, GORDO_Z = SEAL_Z - 9, GEYSER_X = SEAL_X - 10, GEYSER_Z = SEAL_Z - 8;
    static final String GATE = "gate:ev_waterfall_vault";
    /** The highest open level of the ice cave: two layers of rock stay under the chamber floor. */
    private static final int ROOF = DEPTH - 3;

    private VaultIceCave() {}

    /**
     * The seal on chamber level {@code v}: a disc of seal stones flush with the floor, its rim a ring of glowing ones,
     * the works right under it in the ice cave's floor, and the paving out to the wall: a border, then slabs with four
     * spokes, and a paved way out through the wall's gap.
     */
    static void seal(StoryStructureBuilder.TemplateGrid g, int v) {
        for (int dx = -12; dx <= 12; dx++) for (int dz = -12; dz <= 12; dz++) {
            double d = Math.hypot(dx, dz);
            if (d <= SEAL_R + 0.01) continue;
            boolean way = Math.abs(dx) <= 2 && dz < 0;
            if (d > WALL_IN && !way) continue;
            boolean spoke = Math.abs(dx) == Math.abs(dz), border = d < SEAL_R + 1.05;
            g.set(SEAL_X + dx, v, SEAL_Z + dz, border || spoke || way && Math.abs(dx) == 2 ? RUIN_WEATHERED : RUIN_DRESSED);
        }
        for (int[] c : VaultSealBlockEntity.discCells(SEAL_R)) {
            boolean ring = c[0] * c[0] + c[1] * c[1] > (SEAL_R - 1) * (SEAL_R - 1);
            g.set(SEAL_X + c[0], v, SEAL_Z + c[1], "mcslime:vault_seal[ring=" + ring + "]");
        }
        CompoundTag core = new CompoundTag();
        core.putString("id", "mcslime:vault_seal");
        core.putString("GateId", GATE);
        core.putInt("Top", v);
        core.putInt("Radius10", (int) Math.round(SEAL_R * 10));
        g.set(SEAL_X, 0, SEAL_Z, "mcslime:vault_seal_core", core);
    }

    /** The C-shaped wall on floor {@code v}: a base course and a cap of worn stone, falling away toward its two broken ends. */
    static void wall(StoryStructureBuilder.TemplateGrid g, int v) {
        for (int dx = -13; dx <= 13; dx++) for (int dz = -13; dz <= 13; dz++) {
            double d = Math.hypot(dx, dz), round = Math.abs(Math.atan2(dx, -dz));
            if (d < WALL_IN || d > WALL_OUT || round < WALL_END) continue;
            int h = (int) Math.round(3 + 6 * Math.min(1, (round - WALL_END) / Math.toRadians(40)));
            g.set(SEAL_X + dx, v, SEAL_Z + dz, RUIN_DRESSED);
            for (int y = 1; y <= h; y++) g.set(SEAL_X + dx, v + y, SEAL_Z + dz, y == 1 || y == h ? RUIN_WEATHERED : RUIN_DRESSED);
        }
    }

    /** The statue facing that looks from {@code spot} at the seal's middle. */
    static String facingSeal(int[] spot) {
        double dx = SEAL_X - spot[0], dz = SEAL_Z - spot[1];
        if (Math.abs(dx) >= Math.abs(dz)) return dx > 0 ? "east" : "west";
        return dz > 0 ? "south" : "north";
    }

    /**
     * The three big statues over level {@code v}, each on its plinth against the wall and facing the seal; which species
     * stands where changes with the layout (0, 1, 2). Returns the spots in the statues' order.
     */
    static java.util.List<int[]> statues(StoryStructureBuilder.TemplateGrid g, int v, int layout, CompoundTag... nbts) {
        java.util.List<Integer> order = new java.util.ArrayList<>(java.util.List.of(0, 1, 2));
        java.util.Collections.rotate(order, layout);
        java.util.List<int[]> spots = new java.util.ArrayList<>();
        for (int i = 0; i < nbts.length; i++) {
            int[] s = STATUE_SPOTS[order.get(i)];
            int h = PLINTH[order.get(i)];
            plinth(g, s[0], v, s[1], h);
            nbts[i].putFloat("Scale", PlortStatuePartBlock.SCALE);
            g.set(s[0], v + h + 1, s[1], "mcslime:plort_statue[facing=" + facingSeal(s) + "]", nbts[i]);
            StoryStructureBuilder.statueBody(g, s[0], v + h + 1, s[1], facingSeal(s), null);
            spots.add(s);
        }
        return spots;
    }

    /** A plinth {@code h} high on floor {@code y} under the statue at (x, z): five wide, back to the wall, a lantern at each front corner. */
    private static void plinth(StoryStructureBuilder.TemplateGrid g, int x, int y, int z, int h) {
        int ux = Integer.signum(x - SEAL_X), uz = Integer.signum(z - SEAL_Z);
        for (int out = -1; out <= 2; out++) for (int k = -2; k <= 2; k++) {
            int px = x + out * ux + k * uz, pz = z + out * uz + k * ux;
            for (int up = 1; up <= h; up++) g.set(px, y + up, pz, up == h ? RUIN_WEATHERED : RUIN_DRESSED);
            if (Math.abs(k) == 2 && out == -1) g.set(px, y + h + 1, pz, "minecraft:lantern");
        }
    }

    /** How far out of the ice cave's two domes (round the seal's foot, round the portal's ring) a column lies: under 1 is inside. */
    private static double[] dome(int x, int y, int z) {
        double rough = 0.10 * GordoHomes.rough(0x1CE5L, x, y, z, 5);
        double a = Math.hypot(x - SEAL_X, z - SEAL_Z) / 10.5 + rough, b = Math.hypot(x - PORTAL_X, z - PORTAL_Z) / 14.0 + rough;
        double ra = 11.5 * Math.sqrt(Math.max(0, 1 - a * a)) + 0.6, rb = 14.5 * Math.sqrt(Math.max(0, 1 - b * b)) + 0.6;
        double sag = 1.6 + 1.6 * GordoHomes.noise(0x1CE7L, x / 4.5, 0.5, z / 4.5);   // the roof hangs in soft swells, never a flat lid
        return new double[]{Math.min(a, b), Math.min(ROOF + 0.5 - sag, Math.max(ra, rb))};
    }

    /** The ice of the cave's walls, in patches a few blocks across. */
    private static String ice(int x, int y, int z) {
        double n = GordoHomes.noise(0x1CE5L, x / 3.5, y / 2.5, z / 3.5);
        return n < -0.35 ? "minecraft:blue_ice" : n < 0.15 ? "minecraft:packed_ice" : "mcslime:icy_glacier_stone";
    }

    /**
     * The ice crystal cave under the chamber floor (template levels 0 .. {@code v - 1}): two domes of ice running into
     * each other, one round the seal's shaft and a greater one round the Powderfall portal ({@code pad}, its 3 x 3) and
     * its great ring, frozen stone underfoot, clusters of ice spikes along the walls, icicles and hidden lights. The
     * shaft above the ice is lined with the vault's stone. Nothing is placed on the chamber level itself: the room's
     * floor stays the room's.
     */
    static void cave(StoryStructureBuilder.TemplateGrid g, int v, CompoundTag pad) {
        long seed = 0x1CE5L;
        for (int x = 0; x < g.sizeX(); x++) for (int z = 0; z < g.sizeZ(); z++) for (int y = 0; y < v - 1; y++) {
            double[] d = dome(x, y, z);
            if (y >= 1 && d[0] < 1 && y < d[1]) g.set(x, y, z, "minecraft:cave_air");
            else if (d[0] < 1.14 && y < d[1] + 1.6) g.set(x, y, z, y == 0 ? "mcslime:frozen_stone" : ice(x, y, z));
        }
        // the shaft the seal comes down, lined with stone where it runs through the rock
        for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) for (int y = 1; y < v; y++) {
            double d = Math.hypot(dx, dz);
            if (d <= SEAL_R + 0.01) g.set(SEAL_X + dx, y, SEAL_Z + dz, "minecraft:cave_air");
            else if (d <= SEAL_R + 1.05 && !"minecraft:cave_air".equals(g.idAt(SEAL_X + dx, y, SEAL_Z + dz))) g.set(SEAL_X + dx, y, SEAL_Z + dz, RUIN_DRESSED);
        }
        // the portal in its great ring, flush with the frozen floor, a broken arch and stumps of stone round it
        StoryStructureBuilder.portalSite(g, PORTAL_X, 0, PORTAL_Z, pad, 0x1CE6L, SEAL_X + 0.5, SEAL_Z + 0.5, new double[]{SEAL_X + 0.5, SEAL_Z + 0.5, 8});
        for (int x = 0; x < g.sizeX(); x++) for (int z = 0; z < g.sizeZ(); z++) {
            String id = g.idAt(x, 0, z);
            if (id != null && (id.startsWith("minecraft:infested") || id.equals("minecraft:cave_air"))) g.set(x, 0, z, "mcslime:frozen_stone");
        }
        // clusters of ice spikes along the walls and icicles, clear of the shaft, the ring and the way between them
        java.util.Random r = new java.util.Random(seed);
        for (int i = 0; i < 900; i++) {
            int x = r.nextInt(g.sizeX()), z = r.nextInt(g.sizeZ());
            double wall = dome(x, 1, z)[0];
            if (wall >= 1 || !air(g, x, 1, z)) continue;
            boolean clear = Math.hypot(x - SEAL_X, z - SEAL_Z) > SEAL_R + 1.8 && Math.hypot(x - PORTAL_X, z - PORTAL_Z) > 9.6
                    && !(Math.abs(x - SEAL_X) <= 4 && z > SEAL_Z && z < PORTAL_Z);
            if (clear && wall > 0.80 && i % 3 == 0) {   // a cluster: a tall spike and lower ones beside it
                int h = 3 + r.nextInt(4);
                spike(g, x, z, h);
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) if (r.nextInt(3) > 0) spike(g, x + d[0], z + d[1], 1 + r.nextInt(h - 1));
            } else if (wall < 0.9 && r.nextInt(3) == 0 && Math.hypot(x - SEAL_X, z - SEAL_Z) > SEAL_R + 1.5) {   // an icicle
                int top = 1;
                while (air(g, x, top + 1, z)) top++;
                int len = Math.min(1 + r.nextInt(4), top - 5);
                for (int k = 0; k < len; k++) g.set(x, top - k, z, k == len - 1 ? "minecraft:blue_ice" : "minecraft:packed_ice");
            }
        }
        // hidden lights: every six blocks, low over the floor and again higher up
        for (int x = SEAL_X - 12; x <= SEAL_X + 12; x += 6) for (int z = SEAL_Z - 6; z <= PORTAL_Z + 12; z += 6) for (int y : new int[]{4, 9}) {
            if (air(g, x, y, z) && Math.hypot(x - SEAL_X, z - SEAL_Z) > SEAL_R + 0.5) g.set(x, y, z, "minecraft:light[level=11]");
        }
    }

    private static boolean air(StoryStructureBuilder.TemplateGrid g, int x, int y, int z) {
        return "minecraft:cave_air".equals(g.idAt(x, y, z));
    }

    /** An ice spike {@code h} high on the cave floor, blue at its tip; not where something stands or over the ring. */
    private static void spike(StoryStructureBuilder.TemplateGrid g, int x, int z, int h) {
        if (Math.hypot(x - PORTAL_X, z - PORTAL_Z) <= 9.6 || Math.hypot(x - SEAL_X, z - SEAL_Z) <= SEAL_R + 1.8) return;
        for (int k = 1; k <= h && air(g, x, k, z); k++) g.set(x, k, z, k == h ? "minecraft:blue_ice" : "minecraft:packed_ice");
    }
}
