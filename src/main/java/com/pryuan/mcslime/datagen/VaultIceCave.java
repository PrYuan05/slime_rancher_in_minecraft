package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.block.VaultSealBlockEntity;
import net.minecraft.nbt.CompoundTag;

import static com.pryuan.mcslime.datagen.StoryStructureBuilder.RUIN_DRESSED;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.RUIN_ROCK;
import static com.pryuan.mcslime.datagen.StoryStructureBuilder.RUIN_WEATHERED;

/**
 * SR2's way from Ember Valley to Powderfall Bluffs, in the waterfall vault (story_ev_waterfall_vault): the Boom, Tabby
 * and Batty statues stand in stone niches round a round seal in the chamber floor, all facing it. Feeding all three
 * opens {@code gate:ev_waterfall_vault}; the seal grinds down {@link #DEPTH} blocks ({@link VaultSealBlockEntity}),
 * carrying whoever stands on it into an ice crystal cave under the floor, where the 3 x 3 portal to Powderfall waits on
 * a frozen stone dais (lit by the same flag). Once the seal is down a geyser opens in its middle: the way back up.
 *
 * <p>The vault template's chamber floor is level {@link #DEPTH} (the room's jigsaw sits there, so the room stays
 * where the Ember kit carved it); levels 0 .. DEPTH - 1 are the ice cave, carved out of the kit's rock.
 */
final class VaultIceCave {
    /** How far under the chamber floor the ice cave's floor lies: the seal's fall. */
    static final int DEPTH = 7;
    /** The seal's middle (template x, z) and radius. */
    static final int SEAL_X = 8, SEAL_Z = 9;
    static final double SEAL_R = 2.5;
    /** The statues' spots round the seal (template x, z): west, east, south, on the room's tested spots. */
    static final int[][] STATUE_SPOTS = {{4, 9}, {12, 9}, {8, 12}};
    /** The Powderfall portal's middle in the ice cave (template x, z). */
    static final int PORTAL_X = 8, PORTAL_Z = 14;
    static final String GATE = "gate:ev_waterfall_vault";

    private VaultIceCave() {}

    /**
     * The seal on chamber level {@code v}: a disc of seal stones flush with the floor, its rim a ring of glowing ones,
     * the works right under it in the ice cave's floor, and a paved ring round it with carved stones at its four sides.
     */
    static void seal(StoryStructureBuilder.TemplateGrid g, int v) {
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
            double d = Math.hypot(dx, dz);
            if (d <= SEAL_R + 0.01 || d > 4.6) continue;
            g.set(SEAL_X + dx, v, SEAL_Z + dz, (dx == 0 || dz == 0) && Math.round(d) == 4 ? RUIN_WEATHERED
                    : GordoHomes.hash(0x7A17L, dx, 0, dz) < 0.3 ? RUIN_WEATHERED : RUIN_DRESSED);
        }
        for (int[] c : VaultSealBlockEntity.discCells(SEAL_R)) {
            boolean ring = c[0] * c[0] + c[1] * c[1] > (SEAL_R - 1) * (SEAL_R - 1);
            g.set(SEAL_X + c[0], v, SEAL_Z + c[1], "mcslime:vault_seal[ring=" + ring + "]");
            for (int y = 1; y < v; y++) g.set(SEAL_X + c[0], y, SEAL_Z + c[1], "minecraft:cave_air");   // the shaft it falls down
        }
        CompoundTag core = new CompoundTag();
        core.putString("id", "mcslime:vault_seal");
        core.putString("GateId", GATE);
        core.putInt("Top", v);
        core.putInt("Radius10", (int) Math.round(SEAL_R * 10));
        g.set(SEAL_X, 0, SEAL_Z, "mcslime:vault_seal_core", core);
    }

    /** The statue facing that looks from {@code spot} at the seal's middle. */
    static String facingSeal(int[] spot) {
        double dx = SEAL_X - spot[0], dz = SEAL_Z - spot[1];
        if (Math.abs(dx) >= Math.abs(dz)) return dx > 0 ? "east" : "west";
        return dz > 0 ? "south" : "north";
    }

    /**
     * The three statues on level {@code v + 1}, each in its niche and facing the seal; which species stands where
     * changes with the layout (0, 1, 2). Returns the spots in the statues' order.
     */
    static java.util.List<int[]> statues(StoryStructureBuilder.TemplateGrid g, int v, int layout, CompoundTag... nbts) {
        java.util.List<int[]> spots = new java.util.ArrayList<>(java.util.Arrays.asList(STATUE_SPOTS));
        java.util.Collections.rotate(spots, layout);
        for (int i = 0; i < nbts.length; i++) {
            int[] s = spots.get(i);
            niche(g, s[0], v, s[1]);
            g.set(s[0], v + 1, s[1], "mcslime:plort_statue[facing=" + facingSeal(s) + "]", nbts[i]);
        }
        return spots.subList(0, nbts.length);
    }

    /** A stone niche round a statue at (x, z) on floor {@code y}, open toward the seal: a back wall, two sides and a lintel. */
    static void niche(StoryStructureBuilder.TemplateGrid g, int x, int y, int z) {
        int ux = Integer.signum(x - SEAL_X), uz = Integer.signum(z - SEAL_Z);
        if (Math.abs(x - SEAL_X) < Math.abs(z - SEAL_Z)) ux = 0; else uz = 0;
        int px = uz, pz = ux;   // across the niche
        g.set(x, y, z, RUIN_DRESSED);
        for (int k = -1; k <= 1; k++) for (int h = 1; h <= 4; h++) {
            g.set(x + ux + k * px, y + h, z + uz + k * pz, h == 4 && k == 0 ? RUIN_WEATHERED : RUIN_DRESSED);   // the back wall
        }
        for (int k : new int[]{-1, 1}) for (int h = 0; h <= 4; h++) {
            g.set(x + k * px, y + h, z + k * pz, h == 4 ? RUIN_WEATHERED : RUIN_DRESSED);   // the sides
        }
        g.set(x, y + 4, z, RUIN_WEATHERED);   // the lintel
        for (int h = 1; h <= 3; h++) g.set(x, y + h, z, "minecraft:cave_air");
    }

    /**
     * The ice crystal cave under the chamber floor (template levels 0 .. {@code v - 1}): a low dome of packed and blue
     * ice round the seal's shaft, frozen stone underfoot, ice spikes along the walls and hidden lights, and the
     * Powderfall portal ({@code pad}, its 3 x 3) on a frozen stone dais at the far end. Nothing is placed on the chamber
     * level itself: the room's floor stays the room's.
     */
    static void cave(StoryStructureBuilder.TemplateGrid g, int v, CompoundTag pad) {
        double cx = SEAL_X + 0.5, cz = SEAL_Z + 2.0;
        long seed = 0x1CE5L;
        for (int x = 0; x < g.sizeX(); x++) for (int z = 0; z < g.sizeZ(); z++) for (int y = 0; y < v; y++) {
            double dx = (x + 0.5 - cx) / 5.8, dz = (z + 0.5 - cz) / 6.6;
            double flat = Math.sqrt(dx * dx + dz * dz) + 0.10 * GordoHomes.rough(seed, x, y, z, 3);
            double roof = 5.2 * Math.sqrt(Math.max(0, 1 - flat * flat)) + 0.6;
            boolean air = y >= 1 && flat < 1 && y < roof;
            boolean shell = !air && flat < 1.28 && y <= roof + 1.6;
            if (air) g.set(x, y, z, "minecraft:cave_air");
            else if (shell) {
                double h = GordoHomes.hash(seed, x, y, z);
                g.set(x, y, z, y == 0 ? (h < 0.25 ? "minecraft:packed_ice" : "mcslime:frozen_stone")
                        : h < 0.22 ? "minecraft:blue_ice" : h < 0.55 ? "minecraft:packed_ice" : "mcslime:icy_glacier_stone");
            }
        }
        // ice spikes along the walls, clear of the shaft and the dais
        java.util.Random r = new java.util.Random(seed);
        for (int i = 0; i < 40; i++) {
            int x = 2 + r.nextInt(14), z = 4 + r.nextInt(13);
            if (Math.hypot(x - SEAL_X, z - SEAL_Z) < SEAL_R + 1.5 || Math.hypot(x - PORTAL_X, z - PORTAL_Z) < 3.2) continue;
            if (!"minecraft:cave_air".equals(g.idAt(x, 1, z)) || !wallBeside(g, x, z)) continue;
            int h = 1 + r.nextInt(3);
            for (int k = 1; k <= h && "minecraft:cave_air".equals(g.idAt(x, k, z)); k++) g.set(x, k, z, k == h ? "minecraft:blue_ice" : "minecraft:packed_ice");
        }
        for (int[] l : new int[][]{{5, 4, 8}, {11, 4, 8}, {8, 4, 16}, {5, 3, 13}, {11, 3, 13}}) {
            if ("minecraft:cave_air".equals(g.idAt(l[0], l[1], l[2]))) g.set(l[0], l[1], l[2], "minecraft:light[level=12]");
        }
        // the portal on its dais: frozen stone under the pads, a rim of the vault's stone round them, one clear block round
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            boolean corner = Math.abs(dx) == 2 && Math.abs(dz) == 2;
            if (!corner) g.set(PORTAL_X + dx, 0, PORTAL_Z + dz, Math.abs(dx) == 2 || Math.abs(dz) == 2 ? RUIN_DRESSED : "mcslime:frozen_stone");
            for (int y = 2; y <= 3; y++) g.set(PORTAL_X + dx, y, PORTAL_Z + dz, "minecraft:cave_air");
            if (Math.abs(dx) == 2 || Math.abs(dz) == 2) g.set(PORTAL_X + dx, 1, PORTAL_Z + dz, "minecraft:cave_air");
        }
        StoryStructureBuilder.pad3(g, PORTAL_X, 1, PORTAL_Z, pad);
        g.set(SEAL_X, 0, SEAL_Z - 3, RUIN_ROCK);   // a stone in the ice floor at the foot of the shaft
    }

    /** True when the cell beside (x, 1, z) on some side is ice or rock (a wall to lean an ice spike on). */
    private static boolean wallBeside(StoryStructureBuilder.TemplateGrid g, int x, int z) {
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            String id = g.idAt(x + d[0], 1, z + d[1]);
            if (id != null && (id.contains("ice") || id.contains("frozen") || id.contains("glacier"))) return true;
        }
        return false;
    }
}
