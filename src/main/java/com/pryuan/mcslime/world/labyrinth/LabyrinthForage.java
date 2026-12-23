package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mech;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Module;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Room;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Warp;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * Resource nodes, food and chickens of the Grey Labyrinth (pure Java: the plan; {@link LabyrinthForagePlacer} lays
 * it down with each chunk). What goes in which area follows the SR2 wiki's location pages and GREY_LABYRINTH_SPEC 4.1-4.5:
 * <ul>
 *   <li>Lava Depths: Magma Comb hives (its own), Black Indigonium / Lava Dust ores, a Strange Diamond; Pogofruit and a
 *   Heart Beet patch with Odd Onions. No chickens (no source places any there).</li>
 *   <li>Waterworks: Aqua Glass spouts (its own), ores; Water Lettuce by the water, Carrots; Sea Hens.</li>
 *   <li>Impossible Sky (with the Strand court): ores, Royal Jelly hives, a Strange Diamond; hanging Polaricherry trees
 *   (its own), Cuberry, Mint Mango; Hen Hens.</li>
 *   <li>Dream Land: Dream Bubble spouts (its own), Royal Jelly hives, Tin Petal ores; Candied Hens in the north and
 *   west only (the wiki: none in the central area). No Moondew (the wiki has it in the Terrarium only).</li>
 *   <li>Terrarium: Black Indigonium, Sun Sap on its trees' trunks, one node of each area (a seed bank); Turbo Tater
 *   (its own), Moondew, one tree of each fruit and a patch of each veggie. No chickens (no source places any there).</li>
 * </ul>
 * Rules every spot keeps (LabyrinthForageTest): on a floor that holds it with room above; against a wall with the way
 * past it open (never across a walk); 6 or more from any mechanism (doors, statues, pods, projectors, pads) and warp;
 * out of the treasure and vault rooms; more than 2 from the slime spawn anchors; nothing that burns within 4 of lava;
 * nodes 6 apart.
 */
public final class LabyrinthForage {

    public enum Kind {
        MINERAL(1, false), GEYSER(1, false), HIVE(1, true), TREE(1, true), CROP(1, true), MOONDEW(0, true), CHICKENS(0, true);

        /** Half-width of the footprint (1: a 3 x 3 floor). */
        public final int r;
        /** Burns (kept 4 from lava). */
        public final boolean burns;

        Kind(int r, boolean burns) { this.r = r; this.burns = burns; }

        public boolean node() { return this == MINERAL || this == GEYSER || this == HIVE; }
    }

    /**
     * One thing to place: {@code (x, y, z)} the block it stands in (the floor is under it). {@code what}: the node's
     * resource name, the tree's sapling id, the crop block id (",odd_onion" mixes Odd Onions in), the chicken group
     * ("sea", "hen", "candied"); {@code sap}: a tree with Sun Sap on its trunk.
     */
    public record Spot(int x, int y, int z, Kind kind, String what, LabyrinthZone zone, boolean sap) {}

    private record Want(Kind kind, String what, int count, boolean sap) {}

    /** Distances (blocks). */
    public static final int MECH_CLEAR = 6, ROOM_CLEAR = 8, ANCHOR_CLEAR = 2, LAVA_CLEAR = 4, NODE_SPACING = 6, SPACING = 4;

    private static volatile List<Spot> plan;

    private LabyrinthForage() {}

    public static List<Spot> get() {
        List<Spot> p = plan;
        if (p == null) {
            synchronized (LabyrinthForage.class) {
                if (plan == null) plan = Collections.unmodifiableList(plan(LabyrinthLayout.get()));
                p = plan;
            }
        }
        return p;
    }

    private static List<Want> wants(LabyrinthZone z) {
        return switch (z) {
            case LAVA -> List.of(new Want(Kind.HIVE, "magma_comb", 6, false), new Want(Kind.MINERAL, "black_indigonium", 3, false),
                    new Want(Kind.MINERAL, "lava_dust", 2, false), new Want(Kind.MINERAL, "strange_diamond", 1, false),
                    new Want(Kind.TREE, "pogofruit_sapling", 2, false), new Want(Kind.CROP, "heart_beet_crop,odd_onion", 2, false));
            // the Waterworks' floors are few and narrow: its food picks its places before the spouts and ores take them
            case WATER -> List.of(new Want(Kind.CROP, "water_lettuce_crop", 3, false), new Want(Kind.CROP, "slime_carrot_crop", 2, false),
                    new Want(Kind.GEYSER, "aqua_glass", 7, false), new Want(Kind.MINERAL, "tin_petal", 2, false),
                    new Want(Kind.MINERAL, "black_indigonium", 2, false), new Want(Kind.CHICKENS, "sea", 2, false));
            case SKY -> List.of(new Want(Kind.MINERAL, "black_indigonium", 3, false), new Want(Kind.MINERAL, "tin_petal", 3, false),
                    new Want(Kind.MINERAL, "strange_diamond", 1, false), new Want(Kind.HIVE, "royal_jelly", 2, false),
                    new Want(Kind.TREE, "polaricherry_sapling", 3, false), new Want(Kind.TREE, "cuberry_sapling", 2, false),
                    new Want(Kind.TREE, "mint_mango_sapling", 2, false), new Want(Kind.CHICKENS, "hen", 2, false));
            case DREAM -> List.of(new Want(Kind.GEYSER, "dream_bubble", 7, false), new Want(Kind.HIVE, "royal_jelly", 2, false),
                    new Want(Kind.MINERAL, "tin_petal", 3, false), new Want(Kind.CHICKENS, "candied", 3, false));
            case TERRARIUM -> List.of(new Want(Kind.MINERAL, "black_indigonium", 4, false),
                    new Want(Kind.HIVE, "magma_comb", 1, false), new Want(Kind.GEYSER, "aqua_glass", 1, false),
                    new Want(Kind.GEYSER, "dream_bubble", 1, false), new Want(Kind.CROP, "turbo_tater_crop", 4, false),
                    new Want(Kind.MOONDEW, "moondew_flower", 3, false),
                    new Want(Kind.TREE, "pogofruit_sapling", 1, true), new Want(Kind.TREE, "cuberry_sapling", 1, true),
                    new Want(Kind.TREE, "mint_mango_sapling", 1, true), new Want(Kind.TREE, "pomegranite_sapling", 1, false),
                    new Want(Kind.TREE, "prickle_pear_sapling", 1, false), new Want(Kind.TREE, "polaricherry_sapling", 1, false),
                    new Want(Kind.CROP, "slime_carrot_crop", 1, false), new Want(Kind.CROP, "heart_beet_crop", 1, false),
                    new Want(Kind.CROP, "water_lettuce_crop", 1, false));
            case CORE -> List.of();
        };
    }

    /** Module kinds that are ways through (never furnished) and names of rooms kept clear. */
    static boolean furnishable(Module m) {
        String k = m.kind(), n = m.name();
        return !(k.equals("bridge") || k.equals("corridor") || k.equals("gate") || k.equals("deck") || k.equals("room")
                || n.contains("vault") || n.contains("treasure") || n.contains("stash"));
    }

    static List<Spot> plan(LabyrinthLayout layout) {
        LabyrinthLayout.Sampler s = new LabyrinthLayout.Sampler(layout);
        List<Spot> out = new ArrayList<>();
        for (LabyrinthZone z : LabyrinthZone.values()) {
            List<Want> wants = wants(z);
            if (wants.isEmpty()) continue;
            List<int[]> cand = candidates(layout, s, z);
            for (Want w : wants) {
                int got = 0;
                // Water Lettuce by the water first; where no spot by the water is free, anywhere in the area
                for (boolean byWater : new boolean[]{true, false}) {
                    for (int[] c : cand) {
                        if (got >= w.count()) break;
                        Spot sp = new Spot(c[0], c[1], c[2], w.kind(), w.what(), z, w.sap());
                        if (fits(layout, s, sp, out, byWater)) {
                            out.add(sp);
                            got++;
                        }
                    }
                    if (got > 0 || !w.what().startsWith("water_lettuce")) break;
                }
            }
        }
        return out;
    }

    /** Every open floor cell of the zone's furnishable modules, in a fixed scattered order. */
    private static List<int[]> candidates(LabyrinthLayout layout, LabyrinthLayout.Sampler s, LabyrinthZone z) {
        List<int[]> c = new ArrayList<>();
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (Module m : layout.modules()) {
            if (m.zone() != z || !furnishable(m)) continue;
            for (int x = m.x0(); x <= m.x1(); x++) for (int zz = m.z0(); zz <= m.z1(); zz++) {
                if (LabyrinthZone.at(x, zz) != z) continue;
                for (int y = Math.min(m.y1(), LabyrinthLayout.HEIGHT - 3); y >= Math.max(m.y0(), 1); y--) {
                    Mat b = s.at(x, y - 1, zz);
                    if (s.at(x, y, zz) == null && s.at(x, y + 1, zz) == null && b != null && floor(b) && seen.add(key(x, y, zz)))
                        c.add(new int[]{x, y, zz});
                }
            }
        }
        c.sort(Comparator.comparingLong(a -> hash(a[0], a[1], a[2])));
        return c;
    }

    /** A block a node, tree or crop can stand on: solid, dry, not glass, cloud or a warp. */
    static boolean floor(Mat m) {
        return m.supports() && !m.passable() && m != Mat.WARP && m != Mat.WARP_STONE && m != Mat.WARP_LIGHT
                && !m.name().startsWith("GLASS") && !m.name().contains("STAIR") && !m.name().contains("SLAB")
                && !m.name().startsWith("TROUGH_") && !m.name().startsWith("GLILY") && m != Mat.LEAVES && m != Mat.FLOWER_LEAVES
                && m != Mat.COBALT_LEAVES && m != Mat.CHERRY && m != Mat.BARS_X && m != Mat.BARS_Z && m != Mat.DISPLAY
                && m != Mat.LOG && m != Mat.AZALEA && m != Mat.AZALEA_FLOWERING && m != Mat.CYPRESS && m != Mat.BOUNCE && m != Mat.UNSEEN;
    }

    /** Solid enough to count as a wall. */
    static boolean wall(Mat m) { return m != null && m.supports() && !m.passable(); }

    static boolean fits(LabyrinthLayout layout, LabyrinthLayout.Sampler s, Spot sp, List<Spot> placed, boolean byWater) {
        int x = sp.x(), y = sp.y(), z = sp.z(), r = sp.kind().r;
        int head = sp.kind() == Kind.TREE ? 7 : 2;
        // floor under the whole footprint, open above it
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            Mat b = s.at(x + dx, y - 1, z + dz);
            if (b == null || !floor(b)) return false;
            for (int dy = 0; dy < head; dy++) if (s.at(x + dx, y + dy, z + dz) != null) return false;
        }
        if (sp.kind() == Kind.TREE) {   // the crown (5 x 5 from two up)
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = 2; dy < head; dy++)
                if (s.at(x + dx, y + dy, z + dz) != null) return false;
        }
        // against a wall, the way past it open: a wall cell just outside the footprint (two high) on one side, open
        // floor at walking height on the opposite side
        int[][] D = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        boolean hugs = false;
        int reach = sp.kind() == Kind.TREE ? r + 2 : r + 1;
        for (int[] d : D) {
            boolean w = false;
            for (int k = r + 1; k <= reach && !w; k++)
                w = wall(s.at(x + d[0] * k, y, z + d[1] * k)) && wall(s.at(x + d[0] * k, y + 1, z + d[1] * k));
            if (!w) continue;
            int ox = x - d[0] * (r + 1), oz = z - d[1] * (r + 1);
            Mat ob = s.at(ox, y - 1, oz);
            if (ob != null && ob.supports() && pass(s.at(ox, y, oz)) && pass(s.at(ox, y + 1, oz))) { hugs = true; break; }
        }
        if (!hugs) return false;
        // clear of mechanisms, warps, rooms and the slime anchors
        for (Mech m : layout.mechs())
            if (Math.abs(m.y() - y) <= 8 && near(m.x(), m.z(), x, z, MECH_CLEAR + r)) return false;
        for (Warp w : layout.warps())
            if (Math.abs(w.y() - y) <= 8 && near(w.x(), w.z(), x, z, MECH_CLEAR + r)) return false;
        for (Room rm : layout.rooms()) {
            if (Math.abs(rm.center()[1] - y) <= 10 && near(rm.center()[0], rm.center()[2], x, z, ROOM_CLEAR + r)) return false;
            if (Math.abs(rm.doorFront()[1] - y) <= 8 && near(rm.doorFront()[0], rm.doorFront()[2], x, z, MECH_CLEAR + r)) return false;
        }
        for (SpawnAnchor a : layout.spawnAnchors())
            if (Math.abs(a.y() - y) <= 3 && Math.abs(a.x() - x) <= ANCHOR_CLEAR + r && Math.abs(a.z() - z) <= ANCHOR_CLEAR + r) return false;
        // nothing that burns near lava
        if (sp.kind().burns) {
            int c = LAVA_CLEAR + r;
            for (int dx = -c; dx <= c; dx++) for (int dz = -c; dz <= c; dz++) for (int dy = -LAVA_CLEAR; dy <= LAVA_CLEAR + 2; dy++) {
                Mat m = s.at(x + dx, y + dy, z + dz);
                if (m == Mat.LAVA || m == Mat.FALL_LAVA) return false;
            }
        }
        // Water Lettuce grows by the water
        if (byWater && sp.what().startsWith("water_lettuce") && !waterNear(s, x, y, z, 6)) return false;
        // Candied Hens: Dream Land's north and west, not its central area
        if (sp.kind() == Kind.CHICKENS && sp.zone() == LabyrinthZone.DREAM
                && LabyrinthZone.subzoneAt(x, z) == LabyrinthZone.Subzone.DREAM_CENTRAL) return false;
        // spacing
        for (Spot o : placed) {
            if (Math.abs(o.y() - y) > 6) continue;
            int need = o.kind().node() && sp.kind().node() ? NODE_SPACING : SPACING + o.kind().r + r;
            if (near(o.x(), o.z(), x, z, need)) return false;
        }
        return true;
    }

    private static boolean waterNear(LabyrinthLayout.Sampler s, int x, int y, int z, int d) {
        for (int dx = -d; dx <= d; dx++) for (int dz = -d; dz <= d; dz++) for (int dy = -4; dy <= 1; dy++) {
            Mat m = s.at(x + dx, y + dy, z + dz);
            if (m == Mat.WATER || m == Mat.FALL_WATER) return true;
        }
        return false;
    }

    static boolean pass(Mat m) { return m == null || m.passable(); }

    /** Horizontal distance under {@code d}. */
    static boolean near(int ax, int az, int bx, int bz, int d) {
        long dx = ax - bx, dz = az - bz;
        return dx * dx + dz * dz < (long) d * d;
    }

    private static long key(int x, int y, int z) { return ((long) (x + 4096) << 40) | ((long) (z + 4096) << 16) | y; }

    private static long hash(int x, int y, int z) {
        long h = x * 0x9E3779B97F4A7C15L ^ z * 0xC2B2AE3D27D4EB4FL ^ y * 0x165667B19E3779F9L ^ 0xF04A6EL;
        h ^= h >>> 31;
        h *= 0xBF58476D1CE4E5B9L;
        return h ^ (h >>> 29);
    }
}
