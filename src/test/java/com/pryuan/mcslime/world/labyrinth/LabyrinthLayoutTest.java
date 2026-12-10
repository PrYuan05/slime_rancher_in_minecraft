package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Dir;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mech;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Room;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.RoomKind;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Zone;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Route A M4: the rebuilt Grey Labyrinth is walkable, sized like the blueprint and its puzzles can be solved. */
class LabyrinthLayoutTest {
    static LabyrinthLayout layout;
    static LabyrinthLayout.Sampler s;
    static Set<Long> reach;

    @BeforeAll
    static void build() {
        layout = LabyrinthLayout.get();
        s = new LabyrinthLayout.Sampler(layout);
        reach = walk(LabyrinthLayout.LAVA_ENTRY);
    }

    static boolean pass(Mat m) { return m == null || m.passable(); }

    static boolean standable(int x, int y, int z) {
        Mat below = s.at(x, y - 1, z);
        return below != null && below.supports() && pass(s.at(x, y, z)) && pass(s.at(x, y + 1, z));
    }

    static long key(int x, int y, int z) { return ((long) (x + 2048) << 40) | ((long) (z + 2048) << 16) | y; }

    /** Flood fill of everywhere a player can walk to (step up 1, drop up to 3). */
    static Set<Long> walk(int[] start) {
        assertTrue(standable(start[0], start[1], start[2]), "start must be standable");
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(start);
        seen.add(key(start[0], start[1], start[2]));
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] d : dirs) {
                int nx = c[0] + d[0], nz = c[2] + d[1];
                if (Math.abs(nx - 8) > 360 || Math.abs(nz - 8) > 360) continue;
                for (int dy : new int[]{0, 1, -1, -2, -3}) {
                    int ny = c[1] + dy;
                    if (dy == 1 && !pass(s.at(c[0], c[1] + 2, c[2]))) continue;
                    if (dy < 0 && !(pass(s.at(nx, c[1], nz)) && pass(s.at(nx, c[1] + 1, nz)))) continue;
                    if (!standable(nx, ny, nz)) continue;
                    if (seen.add(key(nx, ny, nz))) q.add(new int[]{nx, ny, nz});
                    break;
                }
            }
        }
        return seen;
    }

    static boolean reached(int[] p) { return reach.contains(key(p[0], p[1], p[2])); }

    @Test
    void entriesAndTheCoreAreConnectedByWalkingAndEveryRoomDoorIsReachable() {
        assertTrue(reach.size() > 15_000, "the walkable network is suspiciously small: " + reach.size());
        assertTrue(reached(LabyrinthLayout.WATER_ENTRY), "Waterworks entry is not reachable from the Lava entry");
        assertTrue(reached(LabyrinthLayout.PRISMACORE), "Prisma Core arena is not reachable on foot");
        assertEquals(9, layout.rooms().size());
        for (Room r : layout.rooms()) {
            assertTrue(standable(r.doorFront()[0], r.doorFront()[1], r.doorFront()[2]), "room door front not standable: " + r);
            assertTrue(reached(r.doorFront()), "cannot walk to the " + r.kind() + " room of " + r.zone());
        }
    }

    @Test
    void entryLandingsHaveFloorAndHeadroom() {
        for (int[] p : new int[][]{LabyrinthLayout.LAVA_ENTRY, LabyrinthLayout.WATER_ENTRY, LabyrinthLayout.PRISMACORE}) {
            assertTrue(standable(p[0], p[1], p[2]), "no landing at " + p[0] + "," + p[1] + "," + p[2]);
            assertTrue(pass(s.at(p[0], p[1] + 2, p[2])), "landing lacks a third block of headroom");
        }
        assertEquals(Mat.STEEL, s.at(-288, 71, 8), "Ember arrival should be the steel bridge over the lava river");
        assertEquals(Mat.LAVA, s.at(-288 + 3, 70, 8 + 8), "the lava river runs under the arrival bridge");
    }

    @Test
    void coreHallIsFortyEightAcrossAndAboutFiftyHigh() {
        int top = 60;
        while (s.at(8, top, 8) == null || s.at(8, top, 8) == Mat.CHAIN || s.at(8, top, 8) == Mat.LIGHT && top < 95
                || s.at(8, top, 8) == Mat.STEEL && top < 95) top++;
        assertTrue(top >= 108 && top <= 112, "core crown should be ~Y109, was " + top);
        // radius along the four axes and the diagonals at a height free of niches and doors
        for (int[] d : new int[][]{{1, 0}, {0, 1}, {-1, 0}, {0, -1}}) {
            int r = 0;
            while (s.at(8 + d[0] * (r + 1), 76, 8 + d[1] * (r + 1)) == null) r++;
            assertTrue(r >= 22 && r <= 24, "core inner radius along " + d[0] + "," + d[1] + " was " + r);
        }
        // the 15x15 tarr spawn square of the purification battle is flat floor with air above
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            assertTrue(s.at(8 + dx, 59, 8 + dz) != null && s.at(8 + dx, 59, 8 + dz).stopsBeam(), "arena floor hole at " + dx + "," + dz);
            assertNull(s.at(8 + dx, 60, 8 + dz), "arena clutter at " + dx + "," + dz);
        }
    }

    @Test
    void corridorsAreSixToTenWideAndTenToEighteenHigh() {
        for (Zone z : Zone.values()) {
            LabyrinthLayout.Frame f = z.frame();
            int u = 241, x = f.x(u, 0), zz = f.z(u, 0), F = z.floor;
            int h = 0;
            while (s.at(x, F + 1 + h, zz) == null || s.at(x, F + 1 + h, zz).passable()) h++;
            assertTrue(h >= 10 && h <= 18, z + " gallery height " + h);
            int w = 1;
            for (int v = 1; v <= 8 && s.at(f.x(u, v), F + 5, f.z(u, v)) == null; v++) w++;
            for (int v = -1; v >= -8 && s.at(f.x(u, v), F + 5, f.z(u, v)) == null; v--) w++;
            assertTrue(w >= 6 && w <= 10, z + " gallery width " + w);
            // the hub hall is about 30 high
            int[] c = z.hubXZ();
            int hh = 0;
            int hx = c[0] + (z == Zone.TERRARIUM ? 10 * f.px : 0), hz = c[1] + (z == Zone.TERRARIUM ? 10 * f.pz : 0);
            int y = F + 1;
            while (y < F + 40 && (s.at(hx + 6 * f.px, y, hz + 6 * f.pz) == null || s.at(hx + 6 * f.px, y, hz + 6 * f.pz).passable()
                    || s.at(hx + 6 * f.px, y, hz + 6 * f.pz) == Mat.CHERRY)) { y++; hh++; }
            assertTrue(hh >= 18 && hh <= 34, z + " hub height " + hh);
        }
    }

    @Test
    void fiveHarmonizersStandInNichesWithRoomForTwoTallModels() {
        Set<String> colors = new HashSet<>();
        for (Mech m : layout.mechs()) {
            if (m.kind() != MechKind.HARMONIZER) continue;
            colors.add(m.id());
            assertEquals(Mat.PALE, s.at(m.x(), m.y() - 1, m.z()), "Harmonizer pedestal");
            for (int dy = 0; dy <= 3; dy++) assertNull(s.at(m.x(), m.y() + dy, m.z()), "Harmonizer needs headroom");
            assertTrue(reached(new int[]{m.x() + Integer.signum(8 - m.x()), 60, m.z() + Integer.signum(8 - m.z())})
                    || reached(new int[]{m.x() + 2 * Integer.signum(8 - m.x()), 60, m.z() + 2 * Integer.signum(8 - m.z())}),
                    "cannot walk up to the " + m.id() + " Harmonizer");
        }
        assertEquals(Set.of("gold", "blue", "red", "violet", "emerald"), colors);
        assertEquals(1, layout.mechs().stream().filter(m -> m.kind() == MechKind.CONSOLE).count());
    }

    @Test
    void beamPuzzlesAreUnsolvedAtFirstAndSolvableByTurningTheProjectors() {
        Map<String, List<Mech>> byGate = new HashMap<>();
        for (Mech m : layout.mechs()) {
            if (m.kind() == MechKind.LIGHT_SOURCE || m.kind() == MechKind.PROJECTOR || m.kind() == MechKind.ORB || m.kind() == MechKind.PLORT_DOOR)
                byGate.computeIfAbsent(m.id(), k -> new java.util.ArrayList<>()).add(m);
        }
        assertEquals(Set.of(LabyrinthLayout.SKY_BEAM_GATE, LabyrinthLayout.TERRARIUM_BEAM_GATE), byGate.keySet());
        for (var e : byGate.entrySet()) {
            List<Mech> ms = e.getValue();
            assertEquals(1, ms.stream().filter(m -> m.kind() == MechKind.PLORT_DOOR).count(), "one 3 x 3 plort door slab for " + e.getKey());
            assertFalse(trace(ms, false), e.getKey() + " must not start solved");
            assertTrue(trace(ms, true), e.getKey() + " beam cannot reach its orb when solved");
            for (Mech m : ms) for (int dy = 1; dy <= 2; dy++)
                if (m.kind() != MechKind.PLORT_DOOR) assertNull(s.at(m.x(), m.y() + dy, m.z()), "beam device needs headroom for its 2-tall model");
        }
    }

    static boolean trace(List<Mech> ms, boolean solved) {
        Mech src = ms.stream().filter(m -> m.kind() == MechKind.LIGHT_SOURCE).findFirst().orElseThrow();
        int x = src.x(), y = src.y(), z = src.z();
        Dir d = src.facing();
        Set<Long> used = new HashSet<>();
        for (int bounce = 0; bounce <= 8; bounce++) {
            boolean turned = false;
            for (int step = 1; step <= 48 && !turned; step++) {
                int cx = x + d.dx * step, cz = z + d.dz * step;
                for (Mech m : ms) {
                    if (m.x() != cx || m.y() != y || m.z() != cz) continue;
                    if (m.kind() == MechKind.ORB) return true;
                    if (m.kind() == MechKind.PROJECTOR && used.add(key(cx, y, cz))) {
                        x = cx; z = cz; d = solved ? m.solution() : m.facing(); turned = true;
                    } else if (m.kind() != MechKind.PROJECTOR) return false;
                }
                if (turned) break;
                Mat b = s.at(cx, y, cz);
                if (b != null && b.stopsBeam()) return false;
            }
            if (!turned) return false;
        }
        return false;
    }

    @Test
    void vaultDoorwaysAreFilledByTheirMechanism() {
        Map<RoomKind, MechKind> fill = new EnumMap<>(RoomKind.class);
        fill.put(RoomKind.UNSTABLE_VAULT, MechKind.UNSTABLE_WALL);
        fill.put(RoomKind.GATE_VAULT, MechKind.STABILIZING_GATE);
        fill.put(RoomKind.SUNDIAL_VAULT, MechKind.SUNDIAL_DOOR);
        for (Room r : layout.rooms()) {
            MechKind k = fill.get(r.kind());
            if (k == null) continue;
            long n = layout.mechs().stream().filter(m -> m.kind() == k).count();
            assertTrue(n >= 13 && n <= 64, r.kind() + " doorway blocks: " + n);
            for (Mech m : layout.mechs()) if (m.kind() == k) assertNull(s.at(m.x(), m.y(), m.z()), "doorway block sits in terrain");
        }
        assertTrue(layout.mechs().stream().filter(m -> m.kind() == MechKind.TREASURE_POD).count() >= 20);
    }

    @Test
    void theCloudSeaNeverCatchesAFall() {
        for (int x = -400; x <= 400; x += 37) for (int z = -400; z <= 400; z += 41) {
            for (int y = 0; y < 34; y++) {
                Mat m = s.at(x, y, z);
                if (m == Mat.CLOUD) continue;
                double r = Math.hypot(x - 8, z - 8);
                if (r < 37) continue;   // the core's keel hangs into the clouds on purpose
                final int fx = x, fz = z;
                assertTrue(m == null || layout.fragments().stream().anyMatch(f -> Math.hypot(f[0] - fx, f[2] - fz) < f[3] + 3),
                        "solid block below the safe line at " + x + "," + y + "," + z + ": " + m);
            }
        }
        assertTrue(layout.column(1000, 1000)[28] == Mat.CLOUD || layout.column(1000, 1000)[28] == null);
    }

    /** Not an assertion: writes top-down and section previews to build/labyrinth_preview for a quick look. */
    @Test
    void writePreviews() throws Exception {
        File dir = new File("build/labyrinth_preview");
        dir.mkdirs();
        int lo = -336, hi = 352, n = hi - lo;
        LabyrinthLayout.Sampler s = new LabyrinthLayout.Sampler(layout);
        BufferedImage top = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        for (int x = lo; x < hi; x++) for (int z = lo; z < hi; z++) {
            if ((x & 15) == 0 && z == lo) s.clear();
            int rgb = 0x2a2440;
            for (int y = 140; y >= 0; y--) {
                Mat m = s.at(x, y, z);
                if (m == null) continue;
                rgb = shade(color(m), 0.55 + 0.45 * Math.min(1, Math.max(0, (y - 25) / 90.0)));
                break;
            }
            top.setRGB(x - lo, z - lo, rgb);
        }
        s.clear();
        ImageIO.write(top, "png", new File(dir, "top.png"));
        for (int axis = 0; axis < 2; axis++) {
            BufferedImage sec = new BufferedImage(n, 120, BufferedImage.TYPE_INT_RGB);
            for (int t = lo; t < hi; t++) for (int y = 20; y < 140; y++) {
                Mat m = axis == 0 ? s.at(t, y, 8) : s.at(8, y, t);
                sec.setRGB(t - lo, 139 - y, m == null ? 0x2a2440 : color(m));
            }
            ImageIO.write(sec, "png", new File(dir, axis == 0 ? "section_x.png" : "section_z.png"));
        }
    }

    static int shade(int rgb, double f) {
        int r = (int) (((rgb >> 16) & 255) * f), g = (int) (((rgb >> 8) & 255) * f), b = (int) ((rgb & 255) * f);
        return (r << 16) | (g << 8) | b;
    }

    static int color(Mat m) {
        String n = m.name();
        if (n.contains("STAIR") || n.contains("SLAB")) return n.startsWith("P") ? 0xa1a5b0 : 0x696f7a;
        return switch (m) {
            case BRICK -> 0x696f7a; case DARK -> 0x383c45; case PALE -> 0xa1a5b0; case GILDED -> 0xc8a848;
            case BRONZE -> 0x705144; case STEEL -> 0x556a71; case CLOUD -> 0xf2c4e0; case GLASS -> 0xbfe6ee;
            case LIGHT, LIGHT_WARM, LIGHT_GREEN -> 0xfff2b0; case WATER, FALL_WATER -> 0x3f76e4; case LAVA, FALL_LAVA -> 0xff6a00;
            case MOSS, MOSS_CARPET, LEAVES, FLOWER_LEAVES, SHORT_GRASS, FERN -> 0x5d8a3a; case RAINBOW_GRASS -> 0x319a94;
            case CHERRY, PETALS -> 0xf0a0c8; case AMETHYST, AMETHYST_CLUSTER -> 0x9a5cc6; case EMBER_DARK, EMBER_ROCK, BASALT -> 0x3a2a30;
            case LOG -> 0x6b5232;
            default -> 0x888888;
        };
    }
}
