package com.pryuan.mcslime.world.terrain;

import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Night audit: nothing the zone kits draw may hang in the air. Builds windows of every island zone as the archipelago
 * binds them and flood-fills from the window floor and sides through touching (face-sharing) blocks; any block the
 * fill does not reach is floating (a leaf puff past its branch, a vine under nothing, a rock with air all round).
 */
class KitPropsGroundedTest {
    private static final long SEED = 777L;
    private static final int HALF = 40;

    /** Sample centres (world x, z) on land in each zone, picked from the kit layouts (groves, cliffs, ruins, trees). */
    private static final int[][] RAINBOW = {{160, 160}, {-200, -150}, {-386, -165}, {250, -200}, {-150, 250}};
    private static final int[][] EMBER = {{-1000, -900}, {-860, -180}, {-1250, -1100}, {-800, -600}, {-745, -690}, {-680, 20}};
    private static final int[][] STARLIGHT = {{1240, 1020}, {1100, 1200}, {1400, 900}, {900, 700}};
    private static final int[][] POWDERFALL = {{0, -1450}, {150, -1800}, {-150, -1300}, {8, -1720}};

    record Group(int size, String mats, int x, int y, int z) {}

    /** Floating groups in the window of half-size {@link #HALF} around (cx, cz). */
    static List<Group> floating(TerrainKits.Field f, int cx, int cz) {
        Sculpt s = f.sculpt(cx - HALF, cz - HALF, cx + HALF, cz + HALF, null);
        int w = 2 * HALF + 1, h = s.height;
        BitSet filled = new BitSet(w * w * h), reached = new BitSet(w * w * h);
        ArrayDeque<Integer> q = new ArrayDeque<>();
        for (int dx = 0; dx < w; dx++)
            for (int dz = 0; dz < w; dz++)
                for (int y = 0; y < h; y++) {
                    Mat m = s.get(s.x0 + dx, y, s.z0 + dz);
                    // the aurora bridges are drawn hanging in the sky, and hidden cave lights are invisible
                    if (m == Mat.AIR || m == Mat.AURORA_BRIDGE || m == Mat.CAVE_LIGHT || m == Mat.SHADE_LIGHT || m == Mat.SHADE_LIGHT_DIM) continue;
                    int i = (y * w + dz) * w + dx;
                    filled.set(i);
                    if (y == 0 || dx == 0 || dz == 0 || dx == w - 1 || dz == w - 1) {
                        reached.set(i);
                        q.add(i);
                    }
                }
        while (!q.isEmpty()) {
            int c = q.poll();
            for (int n : neighbours(c, w, h)) if (n >= 0 && filled.get(n) && !reached.get(n)) { reached.set(n); q.add(n); }
            // an outdoor tree's slanting limb runs from cell to cell over their edges: its wood holds together across them
            int x = c % w, z = (c / w) % w, y = c / (w * w);
            if (s.get(s.x0 + x, y, s.z0 + z) != Mat.TREE_WOOD) continue;
            for (int i = 0; i < 27; i++) {
                int px = x + i % 3 - 1, pz = z + i / 3 % 3 - 1, py = y + i / 9 - 1;
                if (px < 0 || pz < 0 || px >= w || pz >= w || s.get(s.x0 + px, py, s.z0 + pz) != Mat.TREE_WOOD) continue;
                int n = (py * w + pz) * w + px;
                if (!reached.get(n)) { reached.set(n); q.add(n); }
            }
        }
        BitSet loose = (BitSet) filled.clone();
        loose.andNot(reached);
        List<Group> out = new ArrayList<>();
        BitSet seen = new BitSet(w * w * h);
        for (int i = loose.nextSetBit(0); i >= 0; i = loose.nextSetBit(i + 1)) {
            if (seen.get(i)) continue;
            Map<String, Integer> mats = new TreeMap<>();
            int size = 0;
            q.add(i);
            seen.set(i);
            while (!q.isEmpty()) {
                int c = q.poll();
                size++;
                mats.merge(s.get(s.x0 + c % w, c / (w * w), s.z0 + (c / w) % w).name(), 1, Integer::sum);
                for (int n : neighbours(c, w, h)) if (n >= 0 && loose.get(n) && !seen.get(n)) { seen.set(n); q.add(n); }
            }
            int gx = s.x0 + i % w, gy = i / (w * w), gz = s.z0 + (i / w) % w;
            StringBuilder neighbourhood = new StringBuilder();
            for (int[] d : new int[][]{{0, -1, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}})
                neighbourhood.append(s.get(gx + d[0], gy + d[1], gz + d[2]).name().charAt(0));
            out.add(new Group(size, mats + " nb " + neighbourhood + " below " + s.get(gx, gy - 1, gz) + "/" + s.get(gx, gy - 2, gz), gx, gy, gz));
        }
        return out;
    }

    private static int[] neighbours(int c, int w, int h) {
        int dx = c % w, dz = (c / w) % w, y = c / (w * w);
        return new int[]{dx > 0 ? c - 1 : -1, dx < w - 1 ? c + 1 : -1, dz > 0 ? c - w : -1, dz < w - 1 ? c + w : -1,
                y > 0 ? c - w * w : -1, y < h - 1 ? c + w * w : -1};
    }

    private static void check(TerrainKits.Field f, String zone, int[][] centres) {
        List<String> bad = new ArrayList<>();
        int total = 0;
        for (int[] c : centres) {
            List<Group> g = floating(f, c[0], c[1]);
            for (Group gr : g) {
                total += gr.size();
                if (bad.size() < 12) bad.add(gr.toString());
            }
            System.out.println("[audit] " + zone + " " + c[0] + "," + c[1] + ": " + g.size() + " floating groups, "
                    + g.stream().filter(x -> x.size() == 1).count() + " single; bigger: " + g.stream().filter(x -> x.size() > 1).toList());
        }
        assertTrue(bad.isEmpty(), zone + ": " + total + " floating blocks, e.g. " + bad);
    }

    private static TerrainKits.Field field(TerrainKits.Zone zone) {
        ArchipelagoTerrain.bind(SEED);
        return switch (zone) {
            case RAINBOW_FIELDS -> ArchipelagoTerrain.rainbow();
            case EMBER_VALLEY -> ArchipelagoTerrain.ember();
            case STARLIGHT_STRAND -> ArchipelagoTerrain.starlight();
            default -> ArchipelagoTerrain.powderfall();
        };
    }

    @Test
    void rainbowPropsTouchTheGround() {
        check(field(TerrainKits.Zone.RAINBOW_FIELDS), "rainbow", RAINBOW);
    }

    @Test
    void emberPropsTouchTheGround() {
        check(field(TerrainKits.Zone.EMBER_VALLEY), "ember", EMBER);
    }

    @Test
    void starlightPropsTouchTheGround() {
        check(field(TerrainKits.Zone.STARLIGHT_STRAND), "starlight", STARLIGHT);
    }

    @Test
    void powderfallPropsTouchTheGround() {
        check(field(TerrainKits.Zone.POWDERFALL_BLUFFS), "powderfall", POWDERFALL);
    }
}
