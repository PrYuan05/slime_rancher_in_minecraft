package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Dir;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mech;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.MechKind;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Module;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Room;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.RoomKind;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * L1 (docs/collab/grey_labyrinth/GREY_LABYRINTH_SPEC.md section 7): the new Grey Labyrinth skeleton puts the six zones
 * where the spec's table says, both entries lead on foot to the Prisma Core once the puzzle doors are solved (and not
 * before), every spawn anchor has floor and headroom, and nothing hangs in the air.
 */
class LabyrinthLayoutTest {
    static LabyrinthLayout layout;
    static LabyrinthLayout.Sampler s;
    /** Mechanism cells (doors, statues, devices): passable once solved, solid before. */
    static Set<Long> mechCells;
    static Set<Long> reachLava, reachWater;
    /** The Dream Land's walked-on pipes (the isles on the way to the Sloomber): solid, and stood on. */
    static Set<Long> dreamPipeCells = new HashSet<>();

    static final int X_MIN = -490, X_MAX = 450, Z_MIN = -360, Z_MAX = 490;

    @BeforeAll
    static void build() {
        layout = LabyrinthLayout.get();
        s = new LabyrinthLayout.Sampler(layout);
        mechCells = new HashSet<>();
        for (Mech m : layout.mechs()) mechCells.addAll(cellsOf(m));
        for (LabyrinthLayout.PipeRun r : layout.pipes()) {
            if (r.core() || LabyrinthZone.at(r.x(), r.z()) != LabyrinthZone.DREAM) continue;
            for (int i = 0; i < r.len(); i++) for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
                int[] c = r.at(i, a, b);
                dreamPipeCells.add(key(c[0], c[1], c[2]));
            }
        }
        reachLava = walk(LabyrinthLayout.LAVA_ENTRY, false);
        reachWater = walk(LabyrinthLayout.WATER_ENTRY, false);
    }

    /** The cells a mechanism blocks until it is solved: a plort door's 3 x 3, else its own block (and the one above a device). */
    static Set<Long> cellsOf(Mech m) {
        Set<Long> cells = new HashSet<>();
        if (m.kind() == MechKind.PLORT_DOOR) {
            for (int i = -1; i <= 1; i++) for (int j = 0; j < 3; j++)
                cells.add(key(m.x() + i * m.facing().dx, m.y() + j, m.z() + i * m.facing().dz));
        } else {
            cells.add(key(m.x(), m.y(), m.z()));
            if (m.kind() == MechKind.PROJECTOR || m.kind() == MechKind.LIGHT_SOURCE || m.kind() == MechKind.ORB)
                cells.add(key(m.x(), m.y() + 1, m.z()));
        }
        return cells;
    }

    static boolean pass(Mat m) { return m == null || m.passable(); }

    static boolean passAt(int x, int y, int z, boolean mechsSolid) { return passAt(x, y, z, mechsSolid ? mechCells : Set.of()); }

    /** {@code closed}: the mechanism cells still shut. */
    static boolean passAt(int x, int y, int z, Set<Long> closed) {
        if (closed.contains(key(x, y, z)) || dreamPipeCells.contains(key(x, y, z))) return false;
        return pass(s.at(x, y, z));
    }

    static boolean standable(int x, int y, int z, boolean mechsSolid) { return standable(x, y, z, mechsSolid ? mechCells : Set.of()); }

    static boolean standable(int x, int y, int z, Set<Long> closed) {
        Mat below = s.at(x, y - 1, z);
        boolean onPipe = dreamPipeCells.contains(key(x, y - 1, z));
        return (onPipe || below != null && below.supports()) && passAt(x, y, z, closed) && passAt(x, y + 1, z, closed);
    }

    static long key(int x, int y, int z) { return ((long) (x + 4096) << 40) | ((long) (z + 4096) << 16) | y; }

    /** Flood fill of everywhere a player can walk to (step up 1, drop up to 3). Mechs are open doors unless {@code mechsSolid}. */
    static Set<Long> walk(int[] start, boolean mechsSolid) { return walk(start, mechsSolid ? mechCells : Set.of()); }

    /** The same walk with only the mechanism cells in {@code closed} shut. */
    static Set<Long> walk(int[] start, Set<Long> closed) {
        assertTrue(standable(start[0], start[1], start[2], closed), "start must be standable: " + start[0] + "," + start[1] + "," + start[2]);
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(start);
        seen.add(key(start[0], start[1], start[2]));
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] d : dirs) {
                int nx = c[0] + d[0], nz = c[2] + d[1];
                if (nx < X_MIN || nx > X_MAX || nz < Z_MIN || nz > Z_MAX) continue;
                for (int dy : new int[]{0, 1, -1, -2, -3}) {
                    int ny = c[1] + dy;
                    if (dy == 1 && !passAt(c[0], c[1] + 2, c[2], closed)) continue;
                    if (dy < 0 && !(passAt(nx, c[1], nz, closed) && passAt(nx, c[1] + 1, nz, closed))) continue;
                    if (!standable(nx, ny, nz, closed)) continue;
                    if (seen.add(key(nx, ny, nz))) q.add(new int[]{nx, ny, nz});
                    break;
                }
            }
        }
        return seen;
    }

    static boolean reached(Set<Long> r, int[] p) { return r.contains(key(p[0], p[1], p[2])); }

    // ------------------------------------------------------------------ zones (spec section 2)

    @Test
    void zonesSitWhereTheSpecTableSays() {
        // x0, x1, z0, z1, yMin, yMax from the spec's table
        int[][] table = {
                {-120, 140, -110, 140, 70, 115},   // Impossible Sky
                {-70, 90, -300, -130, 59, 110},     // Prismacore
                {170, 430, -80, 170, 40, 100},      // Lava Depths
                {-290, 10, 150, 390, 50, 95},       // Waterworks
                {-470, -140, -330, 130, 80, 135},   // Dream Land, 10 east (2026-12-20) for SR2's entry on the Sky bridge landing
                {150, 390, -340, -110, 75, 120}};   // Terrarium
        LabyrinthZone[] order = {LabyrinthZone.SKY, LabyrinthZone.CORE, LabyrinthZone.LAVA, LabyrinthZone.WATER, LabyrinthZone.DREAM, LabyrinthZone.TERRARIUM};
        for (int i = 0; i < order.length; i++) {
            LabyrinthZone z = order[i];
            int[] t = table[i];
            assertEquals(List.of(t[0], t[1], t[2], t[3], t[4], t[5]), List.of(z.x0, z.x1, z.z0, z.z1, z.yMin, z.yMax), z + " bounds");
            assertEquals(z, LabyrinthZone.at(z.centreX(), z.centreZ()), z + " owns its centre");
            assertTrue(z.floor >= z.yMin && z.floor <= z.yMax, z + " main floor inside its height band");
        }
        // relative placement: core north of the sky, lava east, waterworks south, dream west, terrarium north-east
        assertTrue(LabyrinthZone.CORE.z1 < LabyrinthZone.SKY.z0);
        assertTrue(LabyrinthZone.LAVA.x0 > LabyrinthZone.SKY.x1);
        assertTrue(LabyrinthZone.WATER.z0 > LabyrinthZone.SKY.z1);
        assertTrue(LabyrinthZone.DREAM.x1 < LabyrinthZone.SKY.x0);
        assertTrue(LabyrinthZone.TERRARIUM.x0 > LabyrinthZone.CORE.x1 && LabyrinthZone.TERRARIUM.z1 <= LabyrinthZone.SKY.z0);
        // Dream Land is the biggest
        for (LabyrinthZone z : LabyrinthZone.values())
            if (z != LabyrinthZone.DREAM) assertTrue(area(LabyrinthZone.DREAM) > area(z), "Dream Land must be the largest zone");
        // bodies never overlap
        for (LabyrinthZone a : LabyrinthZone.values()) for (LabyrinthZone b : LabyrinthZone.values()) {
            if (a.ordinal() >= b.ordinal()) continue;
            assertFalse(a.x0 <= b.x1 && b.x0 <= a.x1 && a.z0 <= b.z1 && b.z0 <= a.z1, a + " overlaps " + b);
        }
        // the entries belong to their zones; the core arena to the core
        assertEquals(LabyrinthZone.LAVA, LabyrinthZone.at(LabyrinthLayout.LAVA_ENTRY[0], LabyrinthLayout.LAVA_ENTRY[2]));
        assertEquals(LabyrinthZone.WATER, LabyrinthZone.at(LabyrinthLayout.WATER_ENTRY[0], LabyrinthLayout.WATER_ENTRY[2]));
        assertEquals(LabyrinthZone.CORE, LabyrinthZone.at(LabyrinthLayout.PRISMACORE[0], LabyrinthLayout.PRISMACORE[2]));
        assertEquals(LabyrinthZone.SKY, LabyrinthZone.at(0, 20));
        // Dream Land's three sub-zones
        assertEquals(LabyrinthZone.Subzone.DREAM_CENTRAL, LabyrinthZone.subzoneAt(-240, 10));
        assertEquals(LabyrinthZone.Subzone.DREAM_NORTH, LabyrinthZone.subzoneAt(-300, -230));
        assertEquals(LabyrinthZone.Subzone.DREAM_WEST, LabyrinthZone.subzoneAt(-390, 30));
        assertEquals(LabyrinthZone.Subzone.NONE, LabyrinthZone.subzoneAt(0, 20));
    }

    static int area(LabyrinthZone z) { return (z.x1 - z.x0) * (z.z1 - z.z0); }

    @Test
    void everyModuleStandsInItsZoneAndHeightBand() {
        assertTrue(layout.modules().size() >= 35, "modules: " + layout.modules().size());
        Map<LabyrinthZone, Integer> perZone = new EnumMap<>(LabyrinthZone.class);
        for (Module m : layout.modules()) {
            assertEquals(m.zone(), LabyrinthZone.at(m.cx(), m.cz()), m.name() + " centre is in " + LabyrinthZone.at(m.cx(), m.cz()));
            perZone.merge(m.zone(), 1, Integer::sum);
        }
        for (LabyrinthZone z : LabyrinthZone.values())
            if (z != LabyrinthZone.CORE) assertTrue(perZone.getOrDefault(z, 0) >= 3, z + " has only " + perZone.get(z) + " modules");
        // each zone's walking floors keep to its height band
        for (Module m : layout.modules()) {
            if (!m.kind().equals("hall") && !m.kind().equals("island") && !m.kind().equals("landing") && !m.kind().equals("dome")) continue;
            int floor = m.kind().equals("hall") ? m.y0() + 7 : m.kind().equals("dome") ? m.y0() + 6 : m.y1() - (m.kind().equals("island") ? 9 : 4);
            assertTrue(floor >= m.zone().yMin && floor <= m.zone().yMax, m.name() + " floor " + floor + " outside " + m.zone().yMin + ".." + m.zone().yMax);
        }
    }

    // ------------------------------------------------------------------ routes

    @Test
    void bothEntriesWalkToThePrismaCoreOnceTheDoorsAreSolved() {
        assertTrue(reachLava.size() > 40_000, "the walkable network is suspiciously small: " + reachLava.size());
        assertTrue(reached(reachLava, LabyrinthLayout.PRISMACORE), "Prisma Core arena is not reachable from the Lava entry");
        assertTrue(reached(reachWater, LabyrinthLayout.PRISMACORE), "Prisma Core arena is not reachable from the Waterworks entry");
        assertTrue(reached(reachLava, LabyrinthLayout.WATER_ENTRY), "the two entries should be one network");
        assertTrue(reached(reachLava, LabyrinthLayout.SKY_PLAZA), "the Sky plaza is not reachable");
        for (Room r : layout.rooms()) {
            assertTrue(standable(r.doorFront()[0], r.doorFront()[1], r.doorFront()[2], false), "room door front not standable: " + r);
            assertTrue(reached(reachLava, r.doorFront()), "cannot walk to the " + r.kind() + " room of " + r.zone());
        }
        // every zone's islands, halls and landings are on the network
        for (Module m : layout.modules()) {
            if (m.kind().equals("bridge") || m.kind().equals("corridor") || m.kind().equals("gate")) continue;
            if (m.kind().equals("deck")) continue;   // the Sky's jetpack deck chain: reached by jetpack, not on foot
            boolean any = layout.spawnAnchors().stream().anyMatch(a -> a.room().equals(m.name()) && reached(reachLava, new int[]{a.x(), a.y(), a.z()}));
            if (m.zone() != LabyrinthZone.CORE && !m.kind().equals("room")) assertTrue(any, "no walkable anchor in " + m.name());
        }
    }

    @Test
    void theDoorsReallyGateTheWay() {
        Set<Long> lava = walk(LabyrinthLayout.LAVA_ENTRY, true), water = walk(LabyrinthLayout.WATER_ENTRY, true);
        assertFalse(reached(lava, LabyrinthLayout.PRISMACORE), "the Lava statue door must hold the way to the core");
        assertFalse(reached(water, LabyrinthLayout.PRISMACORE), "the Waterworks statue door must hold the way to the core");
        assertFalse(reached(lava, LabyrinthLayout.SKY_PLAZA));
        assertFalse(reached(water, LabyrinthLayout.SKY_PLAZA));
        assertTrue(lava.size() > 2000 && water.size() > 2000, "the entry zones themselves stay open: " + lava.size() + ", " + water.size());
        // from the Sky plaza, the Dream gate, the two Dream sub-zone doors and the Terrarium door hold too
        Set<Long> sky = walk(LabyrinthLayout.SKY_PLAZA, true);
        assertTrue(reached(sky, LabyrinthLayout.PRISMACORE), "core is open from the sky (its Harmonizers are the finale, not a door)");
        assertFalse(sky.contains(key(-240, 93, 10)) || reached(sky, anchorIn("dream_central")), "the 2-projector door must hold Dream Land");
        assertFalse(reached(sky, anchorIn("terrarium_dome")), "the four-pipe building's door must hold the Terrarium");
        Set<Long> central = walk(anchorIn("dream_central"), true);
        assertFalse(reached(central, anchorIn("dream_north")), "the 4-projector door must hold Dream Land north");
        assertFalse(reached(central, anchorIn("dream_west")), "the 4-projector door must hold Dream Land west");
        Set<Long> west = walk(anchorIn("dream_west"), true);
        assertFalse(reached(west, anchorIn("water_hub")), "the Shadow plort door must hold shortcut 6");
        assertTrue(reached(reachLava, anchorIn("dream_west")) && reached(reachLava, anchorIn("water_hub")));
    }

    /**
     * SR2's route (user: 「照 SR2 改」, docs/reference/slime_rancher_wiki/Locations/the_grey_labyrinth_*): the Starlight
     * Strand's Flutter rift lands in the Waterworks and the Ember Valley's Boom gate in the Lava Depths, never straight
     * in the Impossible Sky, which is only walked into through each zone's plort statue door (Angler, Puddle, Tabby to
     * the Waterworks gatehouse and bridge 4; three Rock and a Boom to bridge 3).
     */
    @Test
    void sr2RouteStrandToWaterworksEmberToLavaAndTheSkyOnlyThroughTheStatueDoors() {
        var water = com.pryuan.mcslime.dimension.LabyrinthDimension.entryPosForAnchor("portal:labyrinth_water_dim");
        var lava = com.pryuan.mcslime.dimension.LabyrinthDimension.entryPosForAnchor("portal:labyrinth_lava_dim");
        assertEquals(com.pryuan.mcslime.dimension.LabyrinthDimension.WATER_ENTRY_POS, water, "the Strand's rift lands at WATER_ENTRY_POS");
        assertEquals(com.pryuan.mcslime.dimension.LabyrinthDimension.LAVA_ENTRY_POS, lava, "the Ember Valley gate lands at LAVA_ENTRY_POS");
        assertTrue(java.util.Arrays.equals(LabyrinthLayout.WATER_ENTRY, new int[]{water.getX(), water.getY(), water.getZ()}),
                "the dimension's water landing is the layout's arrival cave");
        assertTrue(java.util.Arrays.equals(LabyrinthLayout.LAVA_ENTRY, new int[]{lava.getX(), lava.getY(), lava.getZ()}),
                "the dimension's lava landing is the layout's arrival cave");
        assertEquals(LabyrinthZone.WATER, LabyrinthZone.at(water.getX(), water.getZ()), "the Strand's rift lands in the Waterworks");
        assertEquals(LabyrinthZone.LAVA, LabyrinthZone.at(lava.getX(), lava.getZ()), "the Ember Valley gate lands in the Lava Depths");

        Set<Long> waterDoor = new HashSet<>(), lavaDoor = new HashSet<>(), shortcut = new HashSet<>();
        for (Mech m : layout.mechs()) {
            if (m.id().equals(LabyrinthLayout.WATER_STATUE_GATE)) waterDoor.addAll(cellsOf(m));
            if (m.id().equals(LabyrinthLayout.LAVA_STATUE_GATE)) lavaDoor.addAll(cellsOf(m));
            if (m.id().equals(LabyrinthLayout.DREAM_SUNDIAL)) shortcut.addAll(cellsOf(m));
        }
        assertFalse(waterDoor.isEmpty() || lavaDoor.isEmpty() || shortcut.isEmpty(), "both statue doors and the Shadow shortcut door are in the layout");
        // every other door open, only the two statue doors shut, and the Shadow door on Dream Land west's shortcut back
        // to the Waterworks (SR2 opens it from the Dream side, so only after the Sky): neither arrival walks into the Sky
        Set<Long> statueDoors = new HashSet<>(waterDoor);
        statueDoors.addAll(lavaDoor);
        statueDoors.addAll(shortcut);
        assertFalse(reached(walk(LabyrinthLayout.WATER_ENTRY, statueDoors), LabyrinthLayout.SKY_PLAZA), "the Waterworks reaches the Sky only through its statue door");
        assertFalse(reached(walk(LabyrinthLayout.LAVA_ENTRY, statueDoors), LabyrinthLayout.SKY_PLAZA), "the Lava Depths reach the Sky only through their statue door");
        // every other door shut, only the zone's own statue door open: that door is enough
        Set<Long> allButWater = new HashSet<>(mechCells), allButLava = new HashSet<>(mechCells);
        allButWater.removeAll(waterDoor);
        allButLava.removeAll(lavaDoor);
        assertTrue(reached(walk(LabyrinthLayout.WATER_ENTRY, allButWater), LabyrinthLayout.SKY_PLAZA), "the Waterworks statue door opens the way to the Sky");
        assertTrue(reached(walk(LabyrinthLayout.LAVA_ENTRY, allButLava), LabyrinthLayout.SKY_PLAZA), "the Lava statue door opens the way to the Sky");
    }

    /**
     * Dream Land on SR2's ground (user 2026-12-20): from the Sky bridge's landing, with the doors open, a walk reaches
     * both sides of the Dream gate, the north and west doors and the Shadow door, and the Sloomber Gordo's dais.
     */
    @Test
    void dreamLandWalksFromTheSkyLandingThroughEveryDoorToTheSloomber() {
        // doors open, but the walk kept in Dream Land: shut where the Sky bridge comes onto the landing and where the
        // shortcut corridor leaves the node (so it stays small)
        Set<Long> fence = new HashSet<>();
        for (int y = 80; y <= 115; y++) {
            for (int z = 5; z <= 35; z++) fence.add(key(-153, y, z));
            for (int x = -150; x <= -130; x++) fence.add(key(x, y, 95));
        }
        Set<Long> open = walk(new int[]{-165, LabyrinthZone.DREAM.floor + 1, 20}, fence);
        for (String gate : List.of(LabyrinthLayout.SKY_BEAM_GATE, LabyrinthLayout.DREAM_NORTH_GATE, LabyrinthLayout.DREAM_WEST_GATE, LabyrinthLayout.DREAM_SUNDIAL)) {
            boolean through = false;
            for (var m : layout.mechs()) {
                if (!m.id().equals(gate) || !(m.kind() == MechKind.PLORT_DOOR || m.kind() == MechKind.SUNDIAL_DOOR)) continue;
                boolean xa = false, xb = false, za = false, zb = false;
                for (int a = 2; a <= 6; a++) for (int b = -1; b <= 1; b++) for (int y = m.y() - 3; y <= m.y() + 3; y++) {
                    xa |= reached(open, new int[]{m.x() + a, y, m.z() + b});
                    xb |= reached(open, new int[]{m.x() - a, y, m.z() + b});
                    za |= reached(open, new int[]{m.x() + b, y, m.z() + a});
                    zb |= reached(open, new int[]{m.x() + b, y, m.z() - a});
                }
                through |= (xa && xb) || (za && zb);
            }
            assertTrue(through, "from the Sky landing a walk goes through the " + gate + " door");
        }
        int[] c = LabyrinthLayout.SLOOMBER_PAD;
        assertTrue(reached(open, new int[]{c[0], c[1] + 1, c[2] - 4}), "from the Sky landing a walk reaches the Sloomber's dais");
        // and back: the isles' pipes step down a block at a time, so nothing on the way there is too high to climb
        // back (coordinator 2026-12-20: a player who walks to the Sloomber must not be stuck there)
        Set<Long> back = walk(new int[]{c[0], c[1] + 1, c[2] - 4}, fence);
        assertTrue(reached(back, new int[]{-165, LabyrinthZone.DREAM.floor + 1, 20}), "from the Sloomber's dais a walk gets back to the Sky landing");
        for (String room : List.of("dream_central", "dream_north", "dream_west", "dream_secret"))
            assertTrue(reached(open, anchorIn(room)), "from the Sky landing a walk reaches " + room);
    }

    static int[] anchorIn(String room) {
        SpawnAnchor a = layout.spawnAnchors().stream().filter(x -> x.room().equals(room)).findFirst().orElseThrow(() -> new AssertionError("no anchor in " + room));
        return new int[]{a.x(), a.y(), a.z()};
    }

    @Test
    void entryHallsHaveTheirLandmarks() {
        for (int[] p : new int[][]{LabyrinthLayout.LAVA_ENTRY, LabyrinthLayout.WATER_ENTRY, LabyrinthLayout.PRISMACORE, LabyrinthLayout.SKY_PLAZA}) {
            assertTrue(standable(p[0], p[1], p[2], false), "no landing at " + p[0] + "," + p[1] + "," + p[2]);
            assertTrue(pass(s.at(p[0], p[1] + 2, p[2])), "landing lacks a third block of headroom");
        }
        // the Lava arrival is a natural cave (video 7:41): rock, pools, a little glow, old arches in the walls, and the
        // corridor's facade at the mouth; the Waterworks' is a built hall now (waterArrivalIsABuiltHall)
        for (int[] e : new int[][]{LabyrinthLayout.LAVA_ENTRY}) {
            boolean lavaCave = e == LabyrinthLayout.LAVA_ENTRY;
            Map<Mat, Integer> n = new EnumMap<>(Mat.class);
            for (int dx = -16; dx <= 16; dx++) for (int dz = -LabyrinthLayout.CAVE_MOUTH; dz <= 16; dz++) for (int y = e[1] - 8; y < e[1] + 24; y++) {
                Mat m = s.at(e[0] + dx, y, e[2] + dz);
                if (m != null) n.merge(m, 1, Integer::sum);
            }
            int rock = n.getOrDefault(Mat.CAVE_ROCK, 0) + n.getOrDefault(Mat.CAVE_ROCK_LIGHT, 0);
            // one rock: no black basalt or grey boulder rock, the light shade only in patches; the Lava cave's shadows
            // (the user's SR2 analysis: back-lit roof and deep walls in dark plum) stay the lesser part of its rock
            for (Mat black : new Mat[]{Mat.BASALT, Mat.EMBER_ROCK}) assertEquals(0, n.getOrDefault(black, 0), "black rock in the cave: " + black);
            assertTrue(lavaCave || n.getOrDefault(Mat.EMBER_DARK, 0) == 0, "the Water cave has no dark plum rock");
            assertTrue(n.getOrDefault(Mat.EMBER_DARK, 0) < 0.6 * rock, "the dark rock is shadow, not the cave: " + n.getOrDefault(Mat.EMBER_DARK, 0));
            assertTrue(n.getOrDefault(Mat.CAVE_ROCK_LIGHT, 0) < 0.3 * rock, "the light rock should stay patches");
            int pool = n.getOrDefault(lavaCave ? Mat.LAVA : Mat.WATER, 0);
            // the Lava cave's glow is warm shroomlight in the rock (round 12), never green lichen (SR2 footage review)
            int glow = lavaCave ? Math.min(n.getOrDefault(Mat.SHROOMLIGHT, 0), 100) : n.getOrDefault(Mat.GLOW_F, 0) + n.getOrDefault(Mat.GLOW_C, 0);
            System.out.println("[labyrinth] arrival cave at " + e[0] + "," + e[2] + ": " + n);
            assertTrue(rock > 3000, "arrival cave should be rock: " + rock);
            assertTrue(pool > 20, "arrival cave needs its pools: " + pool);
            assertTrue(glow > 10 && glow < 200, "arrival cave: a little glow to find the way: " + glow);
            assertTrue(n.getOrDefault(Mat.PALE, 0) + n.getOrDefault(Mat.BRICK, 0) > 60, "old stone arches and the corridor facade");
        }
    }

    /**
     * The Lava Depths' spouts are great pipes (user: 「溶岩噴口改大水管」): a 4 x 4 shell of half-pipes round a 2 x 2 of
     * lava, a brass collar at the wall; and nothing that burns lies within 4 of any live lava (coordinator: no ruby
     * grass, ember fungus, wood, leaves or wool-like decor where it could catch).
     */
    @Test
    void lavaSpoutsAreGreatPipesAndNothingBurnsNearThem() {
        int lavaCored = 0;
        for (LabyrinthLayout.PipeRun r : layout.pipes()) {
            if (!r.core()) continue;
            int[] q = r.at(r.mouth(), 0, 0);
            if (s.at(q[0], q[1], q[2]) == Mat.LAVA) lavaCored++;
        }
        assertEquals(2, lavaCored, "the arrival's and the hub's lava spouts are cored great pipes");
        java.util.Set<String> burns = java.util.Set.of("LOG", "LEAVES", "FLOWER_LEAVES", "WISTERIA", "WISTERIA_TOP", "AZALEA_FLOWERING",
                "SHORT_GRASS", "FERN", "MOSS", "MOSS_CARPET", "FLAME_GRASS", "EMBER_FUNGUS", "WART", "RAINBOW_GRASS");
        java.util.function.Predicate<Mat> burnable = m -> m != null && (burns.contains(m.name()) || m.name().startsWith("VINE_")
                || m.name().endsWith("_FLOWER") || m.name().startsWith("FLOWER_") || m.name().startsWith("SHELF_FUNGUS"));
        java.util.List<String> near = new java.util.ArrayList<>();
        int cells = 0;
        for (int[] c : layout.liveFluids()) for (int y = c[2]; y <= c[3]; y++) {
            Mat m = s.at(c[0], y, c[1]);
            if (m != Mat.LAVA && m != Mat.FALL_LAVA) continue;
            cells++;
            for (int dx = -4; dx <= 4; dx++) for (int dy = -4; dy <= 4; dy++) for (int dz = -4; dz <= 4; dz++) {
                Mat b = s.at(c[0] + dx, y + dy, c[1] + dz);
                if (burnable.test(b)) near.add(b + "@" + (c[0] + dx) + "," + (y + dy) + "," + (c[1] + dz));
            }
        }
        assertTrue(cells > 40, "live lava cells checked: " + cells);
        assertTrue(near.isEmpty(), "burnable blocks within 4 of live lava: " + near.stream().distinct().limit(20).toList());
    }

    /**
     * The Waterworks arrival (user chose option B; SR2 11:28-11:39): a rock antechamber round the landing, a bronze
     * round-headed doorway, then a hall of the labyrinth's stone with lit niches, green diamonds and a bronze-rimmed
     * sunken pool; the three sluices still pour from its east wall into their pools.
     */
    @Test
    void waterArrivalIsABuiltHall() {
        int[] e = LabyrinthLayout.WATER_ENTRY;
        int F = e[1] - 1;
        Map<Mat, Integer> n = new EnumMap<>(Mat.class);
        for (int dx = -17; dx <= 17; dx++) for (int dz = -LabyrinthLayout.CAVE_MOUTH; dz <= 16; dz++) for (int y = F - 4; y <= F + 22; y++) {
            Mat m = s.at(e[0] + dx, y, e[2] + dz);
            if (m != null) n.merge(m, 1, Integer::sum);
        }
        System.out.println("[labyrinth] water arrival hall: " + n);
        int stone = n.getOrDefault(Mat.PALE, 0) + n.getOrDefault(Mat.BRICK, 0);
        assertTrue(stone > 4000, "the hall is built stone: " + stone);
        assertTrue(n.getOrDefault(Mat.CAVE_ROCK, 0) > 1000, "the landing is in a rock antechamber");
        assertTrue(n.getOrDefault(Mat.BRASS, 0) > 40, "the brass doorway: " + n.getOrDefault(Mat.BRASS, 0));
        assertTrue(n.getOrDefault(Mat.BRONZE, 0) > 12, "the pool's bronze rim: " + n.getOrDefault(Mat.BRONZE, 0));
        assertTrue(n.getOrDefault(Mat.LAMP, 0) >= 8, "lit niches: " + n.getOrDefault(Mat.LAMP, 0));
        assertTrue(n.getOrDefault(Mat.PRISMARINE, 0) >= 8, "green diamonds between the niches");
        assertTrue(n.getOrDefault(Mat.WATER, 0) > 60, "the round pool and the sluice pools");
        // the doorway (user: 「圓框也要在大一點」): open 9 wide and a half circle high, its broad ring bright brass
        int dz = e[2] - LabyrinthLayout.DOOR_U;
        for (int dx = -4; dx <= 4; dx++) for (int y = F + 1; y <= F + 5; y++) assertTrue(pass(s.at(e[0] + dx, y, dz)), "the doorway is open at " + dx + "," + y);
        assertTrue(pass(s.at(e[0], F + 9, dz)), "the doorway's round head is open");
        assertEquals(Mat.BRASS, s.at(e[0], F + 11, dz), "the doorway's brass ring");
        assertEquals(Mat.BRASS, s.at(e[0] + 5, F + 3, dz), "the doorway's brass jamb");
        // the pool (user: 「一層薄水就好」): one layer of water level with the floor on stone, a bronze ring flush with
        // it, nothing over it; every pool cell is one step out
        int pz = (int) Math.round(e[2] - LabyrinthLayout.HALL_POOL_U), px = (int) Math.round(e[0] + LabyrinthLayout.HALL_POOL_V);
        for (int dx = -4; dx <= 4; dx++) for (int dzz = -4; dzz <= 4; dzz++) {
            Mat w = s.at(px + dx, F, pz + dzz);
            if (w != Mat.WATER && !(w != null && w.name().startsWith("CORAL"))) continue;   // coral grows in it
            assertNotEquals(Mat.WATER, s.at(px + dx, F - 1, pz + dzz), "the pool is one layer thin at " + dx + "," + dzz);
            assertTrue(pass(s.at(px + dx, F + 1, pz + dzz)), "nothing over the pool");
        }
        Mat mid = s.at(px, F, pz);
        assertTrue(mid == Mat.WATER || (mid != null && mid.name().startsWith("CORAL")), "the pool's water: " + mid);
        assertEquals(Mat.BRONZE, s.at(px + 5, F, pz), "the pool's bronze rim");
        assertTrue(standable(e[0] + 6, F + 1, pz, false), "the floor beside the pool can be walked");
    }

    /** The hall stays inside its own module's box, and no other module's box reaches into it (coordinator). */
    @Test
    void waterArrivalHallOverlapsNoOtherModule() {
        LabyrinthLayout.Module hall = layout.modules().stream().filter(m -> m.name().equals("water_entry_cave")).findFirst().orElseThrow();
        int[] e = LabyrinthLayout.WATER_ENTRY;
        int W = LabyrinthLayout.HALL_WALL_V + 1, F = e[1] - 1;
        int x0 = e[0] - W, x1 = e[0] + W, z0 = e[2] - (LabyrinthLayout.CAVE_MOUTH - 1), z1 = e[2] + 16;
        assertTrue(hall.x0() <= x0 && hall.x1() >= x1 && hall.z0() <= z0 && hall.z1() >= z1 && hall.y1() >= F + LabyrinthLayout.HALL_H + 2,
                "the hall's walls inside its module: " + hall);
        for (LabyrinthLayout.Module m : layout.modules()) {
            if (m == hall) continue;
            boolean over = m.x0() <= x1 && m.x1() >= x0 && m.z0() <= z1 && m.z1() >= z0 && m.y0() <= F + 22 && m.y1() >= F - 3;
            assertFalse(over, "module " + m.name() + " reaches into the water arrival hall: " + m);
        }
    }

    /**
     * Every great pipe goes into its wall through a thick round frame (SR2 7:41:09; user: 「加牆上大圓框」): stone round
     * its 4 x 4 shell in the wall's slice, green in the Waterworks; the brass collar a slice out stays, the covered cell
     * and the fall ahead of the mouth stay fluid, and no frame cell is a collar's or a fluid's.
     */
    @Test
    void greatPipesGoIntoTheirWallsThroughRoundFrames() {
        java.util.Set<Long> collars = new java.util.HashSet<>();
        for (int[] c : layout.pipeCollars()) collars.add(((long) c[0] << 40) ^ ((long) c[1] << 20) ^ (c[2] & 0xFFFFFL));
        int pipes = 0;
        for (LabyrinthLayout.PipeRun r : layout.pipes()) {
            if (!r.core()) continue;
            pipes++;
            int in = r.mouth() == 0 ? 1 : -1;
            int[] c0 = r.at(r.mouth(), 0, 0);
            boolean lava = s.at(c0[0], c0[1], c0[2]) == Mat.LAVA;
            Mat want = lava ? Mat.BRASS : Mat.PRISMARINE;
            int frame = 0, collar = 0;
            for (int a = -5; a <= 6; a++) for (int b = -5; b <= 6; b++) {
                boolean shell = a >= -1 && a <= 2 && b >= -1 && b <= 2;
                int[] q = r.at(r.mouth() + 2 * in, a, b);
                Mat m = s.at(q[0], q[1], q[2]);
                if (!shell && m == want) {
                    frame++;
                    assertFalse(collars.contains(((long) q[0] << 40) ^ ((long) q[1] << 20) ^ (q[2] & 0xFFFFFL)), "a frame cell on a collar: " + r);
                }
                int[] k = r.at(r.mouth() + in, a, b);
                if (shell && !(a >= 0 && a <= 1 && b >= 0 && b <= 1) && collars.contains(((long) k[0] << 40) ^ ((long) k[1] << 20) ^ (k[2] & 0xFFFFFL))) collar++;
                if (a >= 0 && a <= 1 && b >= 0 && b <= 1) {
                    int[] w = r.at(r.mouth() - in, a, b);
                    Mat cw = s.at(w[0], w[1], w[2]);
                    assertTrue(cw == Mat.LAVA || cw == Mat.WATER, "the covered cell ahead of the mouth still holds its fluid: " + r + " " + cw);
                }
            }
            System.out.println("[labyrinth] wall frame " + r + ": " + frame + " frame cells, " + collar + " collar cells");
            assertTrue(frame >= 8, "a round frame in the wall round " + r + ": " + frame);
            assertEquals(12, collar, "the brass collar a slice out of the wall stays: " + r);
        }
        assertEquals(5, pipes, "the Waterworks' three sluices and the Lava Depths' two spouts");
    }

    // ------------------------------------------------------------------ spawn anchors (L2 API)

    private static boolean solid(Mat m) {
        // a block fluid cannot take: full blocks, glass, slabs (never a plant, which fluid washes away)
        return m != null && m != Mat.AIR && m != Mat.LAVA && m != Mat.WATER && m != Mat.FALL_LAVA && m != Mat.FALL_WATER && !m.plant();
    }

    @Test
    void waterworksSluicesPipeAndSandMounds() {
        // SR2 t=27669: three round ring-mouthed sluices high in the arrival hall's wall, each pouring a waterfall, and a
        // thick pipe across it (t=27667); t=28093 / t=28351: pink sand heaped at the walls' feet
        int F = LabyrinthLayout.WATER_ENTRY[1] - 1, sluices = 0, across = 0, falls = 0, mounds = 0;
        for (LabyrinthLayout.PipeRun r : layout.pipes()) {
            if (LabyrinthZone.at(r.x(), r.z()) != LabyrinthZone.WATER || Math.abs(r.z() - 440) > 15) continue;
            if (r.y() == F + LabyrinthLayout.SLUICE_H && r.mouth() >= 0) sluices++;
            if (r.y() == F + LabyrinthLayout.ACROSS_H && r.len() > 15) across++;
        }
        for (int x = -140; x <= -120; x++) for (int z = 425; z <= 445; z++) for (int y = F; y <= F + 9; y++)
            if (s.at(x, y, z) == Mat.FALL_WATER) falls++;
        for (int x = -260; x <= 20; x++) for (int z = 160; z <= 470; z++) for (int y = 60; y <= 100; y++)
            if (s.at(x, y, z) == Mat.SAND && s.at(x, y - 1, z) == Mat.SAND && s.at(x, y + 1, z) == null) mounds++;
        System.out.println("[LabWaterSR2] sluices " + sluices + " across " + across + " falls " + falls + " mound tops " + mounds);
        assertEquals(3, sluices, "three sluice mouths");
        assertEquals(1, across, "one pipe across the arrival cave");
        assertTrue(falls >= 3 * 2 * 6, "a sheet from each sluice: " + falls);
        assertTrue(mounds >= 20, "sand heaped at the walls: " + mounds);
    }

    @Test
        void spoutsPourFromTheirMouthsIntoPools() {
        // user: 「讓岩漿與水真的會從雕像與水管出來」 - every ring-mouthed spout holds its source in the mouth's lower row
        // (open: no pipe there), and every live column falls into a pool of its own fluid; the generator ticks them
        int mouths = 0;
        for (LabyrinthLayout.PipeRun r : layout.pipes()) {
            if (r.mouth() < 0) continue;
            int open = 0;
            for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
                int[] q = r.at(r.mouth(), a, b);
                Mat m = s.at(q[0], q[1], q[2]);
                if (q[1] == r.y() && (m == Mat.LAVA || m == Mat.WATER)) open++;
            }
            assertEquals(2, open, "a source in each lower cell of the mouth of " + r);
            mouths++;
        }
        int cols = 0;
        for (int[] c : layout.liveFluids()) {
            int lo = Integer.MAX_VALUE;
            Mat kind = null;
            for (int y = c[2]; y <= c[3]; y++) {
                Mat m = s.at(c[0], y, c[1]);
                if (m == Mat.FALL_LAVA || m == Mat.FALL_WATER) { lo = Math.min(lo, y); kind = m; }
            }
            if (kind == null) continue;
            Mat under = s.at(c[0], lo - 1, c[1]);
            assertEquals(kind == Mat.FALL_LAVA ? Mat.LAVA : Mat.WATER, under, "the sheet at " + c[0] + "," + c[1] + " lands in a pool");
            cols++;
        }
        // user: 「岩漿讓他只往雕像與水管前面流 不要左右流」 - every live source standing on a floor (a mouth, a trough, a
        // step) has solid curbs round it: no open side but the pipe it comes out of, so it only runs forward and down
        java.util.Set<Long> pipeCells = new java.util.HashSet<>();
        for (LabyrinthLayout.PipeRun r : layout.pipes()) for (int i = 0; i < r.len(); i++) for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
            int[] q = r.at(i, a, b);
            pipeCells.add(((long) q[0] << 40) ^ ((long) q[1] << 20) ^ (q[2] & 0xFFFFFL));
        }
        int curbed = 0;
        // a source over its own sheet (the statue's mouth) is open on one side only, the way it pours: in game it flows
        // to every open side, and one open to the back ran over the statue's plinth onto the floor
        for (int[] c : layout.liveFluids()) for (int y = c[2] + 1; y <= c[3]; y++) {
            Mat m = s.at(c[0], y, c[1]);
            if ((m != Mat.LAVA && m != Mat.WATER) || solid(s.at(c[0], y - 1, c[1]))) continue;
            int open = 0;
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c[0] + o[0], z = c[1] + o[1];
                if (!pipeCells.contains(((long) x << 40) ^ ((long) y << 20) ^ (z & 0xFFFFFL)) && !solid(s.at(x, y, z))
                        && s.at(x, y, z) != Mat.LAVA && s.at(x, y, z) != Mat.WATER) open++;
            }
            assertTrue(open <= 1, "the source over its sheet at " + c[0] + "," + y + "," + c[1] + " is open on " + open + " sides");
        }
        // (a column's lowest cell is the pool it falls into, its plants under water: not an outlet)
        for (int[] c : layout.liveFluids()) for (int y = c[2] + 1; y <= c[3]; y++) {
            Mat m = s.at(c[0], y, c[1]);
            if ((m != Mat.LAVA && m != Mat.WATER) || !solid(s.at(c[0], y - 1, c[1]))) continue;
            // user: 「一條圓弧水管」 - it runs in an open half-pipe: a trough piece under it and its arc walls both sides
            assertTrue(s.at(c[0], y - 1, c[1]).name().startsWith("TROUGH_"),
                    "the live source at " + c[0] + "," + y + "," + c[1] + " runs in the half-pipe: " + s.at(c[0], y - 1, c[1]));
            int walls = 0;
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                Mat n = s.at(c[0] + o[0], y, c[1] + o[1]);
                if (n != null && n.name().startsWith("TROUGH_")) walls++;
            }
            assertTrue(walls >= 1, "the half-pipe's arc wall beside the live source at " + c[0] + "," + y + "," + c[1]);
            for (int[] o : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c[0] + o[0], z = c[1] + o[1];
                Mat n = s.at(x, y, z);
                boolean pipe = pipeCells.contains(((long) x << 40) ^ ((long) y << 20) ^ (z & 0xFFFFFL));
                assertTrue(pipe || n == Mat.LAVA || n == Mat.WATER || n == Mat.FALL_LAVA || n == Mat.FALL_WATER || solid(n),
                        "a live source at " + c[0] + "," + y + "," + c[1] + " is open to the side at " + x + "," + z + ": " + n);
                assertNotEquals(Mat.MAGMA, n, "the curb beside the live source at " + c[0] + "," + y + "," + c[1] + " stays trim brick");
                Mat top = s.at(x, y + 1, z);
                assertTrue(pipe || !solid(n) || top == null || !(top.plant() || top.name().contains("CORAL")),
                        "nothing grows on the curb beside the live source at " + c[0] + "," + y + "," + c[1] + ": " + top);
            }
            curbed++;
        }
        System.out.println("[LabLiveFluid] mouths " + mouths + " sheets " + cols + " columns " + layout.liveFluids().size() + " curbed sources " + curbed);
        assertTrue(mouths >= 2 && cols >= 4, "spouts: " + mouths + " sheets: " + cols);
        // coordinator: nothing but the stair's own lava within 6 of the statue's stair, and no fall within 8 (cave pools there read as a spill)
        java.util.Set<Long> live = new java.util.HashSet<>();
        for (int[] c : layout.liveFluids()) for (int y = c[2]; y <= c[3]; y++) live.add(((long) c[0] << 40) ^ ((long) y << 20) ^ (c[1] & 0xFFFFFL));
        int stray = 0;
        for (int x = 281; x <= 306; x++) for (int z = 217; z <= 235; z++) for (int y = 66; y <= 82; y++) {
            Mat m = s.at(x, y, z);
            // pools keep well off (12; 6 is checked, the arrival spout's own pool stands 7 off), magma 4, falls 8
            boolean in6 = x >= 283 && x <= 304 && z >= 219 && z <= 233, in4 = x >= 285 && x <= 302 && z >= 221 && z <= 231;
            if ((m == Mat.FALL_LAVA || (in6 && m == Mat.LAVA) || (in4 && m == Mat.MAGMA)) && !live.contains(((long) x << 40) ^ ((long) y << 20) ^ (z & 0xFFFFFL))) stray++;
        }
        assertEquals(0, stray, "lava or magma beside the statue's stair");
    }

    @Test
    void lavaArrivalSpoutAndBrokenBridge() {
        // the user's SR2 Lava Depths description: in the arrival cave a short wall pipe pours lava into a pool; in the
        // great cave the broken bridge is cool grey-blue slabs
        int F = LabyrinthLayout.LAVA_ENTRY[1] - 1, falls = 0, pool = 0, mouth = 0, pave = 0;
        LabyrinthLayout.PipeRun spout = null;
        for (LabyrinthLayout.PipeRun r : layout.pipes())
            if (r.y() == F + LabyrinthLayout.ARRIVAL_SPOUT_H && LabyrinthZone.at(r.x(), r.z()) == LabyrinthZone.LAVA) spout = r;
        assertNotNull(spout, "a spout pipe in the arrival cave");
        for (int x = 300; x <= 316; x++) for (int z = 220; z <= 232; z++) for (int y = F - 1; y <= F + 10; y++) {
            Mat m = s.at(x, y, z);
            if (m == Mat.FALL_LAVA) falls++;
            if (m == Mat.LAVA && y == F - 1) pool++;
            if (m == Mat.BRONZE) mouth++;
        }
        for (int x = 311; x <= 314; x++) for (int z = -10; z <= 40; z++) for (int y = 50; y <= 63; y++)
            if (s.at(x, y, z) == Mat.PAVE) pave++;
        // the statue across the cave (t=33040): a gateless plort statue on its plinth, lava in its two basins
        LabyrinthLayout.Mech statue = null;
        for (LabyrinthLayout.Mech m : layout.mechs())
            if (m.kind() == LabyrinthLayout.MechKind.PLORT_STATUE && m.id().isEmpty() && Math.abs(m.z() - 226) < 6 && m.x() < 300) statue = m;
        assertNotNull(statue, "a lava statue in the arrival cave");
        int basin = 0;
        for (int x = statue.x() + 1; x <= statue.x() + 8; x++) for (int z = statue.z() - 2; z <= statue.z() + 2; z++)
            for (int y = F; y <= statue.y() + 3; y++) if (s.at(x, y, z) == Mat.LAVA || s.at(x, y, z) == Mat.FALL_LAVA) basin++;
        System.out.println("[LabArrivalSpout] " + spout + " falls " + falls + " pool " + pool + " bronze " + mouth + "; statue " + statue
                + " basin lava " + basin + "; broken bridge paving " + pave);
        assertTrue(spout.mouth() >= 0, "the spout pipe ends in a ring mouth");
        assertTrue(falls >= 14, "a sheet of lava from the spout: " + falls);
        assertTrue(pool >= 12, "a pool under the spout: " + pool);
        assertEquals(0, mouth, "round ring mouths now, no bronze square");
        assertTrue(basin >= 10, "lava from the statue's mouth through its basins: " + basin);
        assertTrue(s.at(statue.x(), statue.y(), statue.z()) == null || s.at(statue.x(), statue.y(), statue.z()) == Mat.AIR, "the statue's cell is clear");
        assertTrue(pave > 20, "the broken bridge in grey-blue paving: " + pave);
    }

    @Test
    void lavaDepthsGreatPipes() {
        // the user's SR2 Lava Depths analysis: a great pipe across the river as a bridge, its top at the walk, over lava
        // for a good stretch, and a second out of the north wall spilling a sheet of lava into the river
        int fh = LabyrinthZone.LAVA.floor, overLava = 0, walkable = 0, spoutAir = 0, falls = 0;
        LabyrinthLayout.PipeRun bridge = null, spout = null;
        for (LabyrinthLayout.PipeRun r : layout.pipes()) {
            if (LabyrinthZone.at(r.x(), r.z()) != LabyrinthZone.LAVA || r.z() > 60) continue;   // the great cave's, not the arrival's
            if (r.y() == fh - 1) bridge = r; else if (r.y() > fh) spout = r;
        }
        assertNotNull(bridge, "a pipe bridge in the great cave");
        assertNotNull(spout, "a spout pipe in the great cave");
        for (int i = 0; i < bridge.len(); i++) for (int a = 0; a < 2; a++) {
            int[] top = bridge.at(i, a, 1);
            Mat here = s.at(top[0], top[1], top[2]);
            if (here != null && here != Mat.AIR) continue;              // in the rock: not drawn
            boolean over = false;
            for (int d = 1; d <= 10 && !over; d++) over = s.at(top[0], top[1] - d, top[2]) == Mat.LAVA;
            if (over) overLava++;
            if (pass(s.at(top[0], top[1] + 1, top[2])) && pass(s.at(top[0], top[1] + 2, top[2]))) walkable++;
        }
        // a great pipe now (user: 「溶岩噴口改大水管」): count the slices with open air over the shell's top
        for (int i = 0; i < spout.len(); i++) {
            int[] p = spout.at(i, 0, 3);
            Mat here = s.at(p[0], p[1], p[2]);
            if (here == null || here == Mat.AIR) spoutAir++;
        }
        for (int x = 280; x <= 320; x++) for (int z = -10; z <= 30; z++) for (int y = fh; y <= fh + 9; y++)
            if (s.at(x, y, z) == Mat.FALL_LAVA) falls++;
        System.out.println("[LabPipes] bridge " + bridge + " over lava " + overLava + " walkable " + walkable + "; spout " + spout + " in the air " + spoutAir + "; falling lava " + falls);
        assertTrue(overLava >= 16, "the pipe bridge spans the river: " + overLava);
        assertTrue(walkable >= overLava, "two clear over the pipe bridge's back: " + walkable);
        assertTrue(spoutAir >= 3, "the spout pipe stands out of the wall: " + spoutAir);
        assertTrue(falls >= 20, "lava falling from the spout: " + falls);
    }

    @Test
    void lavaDepthsAreOneCaveWithALavaRiver() {
        // the great cave (old hub at 300,20): grey-purple rock, a lava river under a stone bridge, no black rock
        Map<Mat, Integer> n = new EnumMap<>(Mat.class);
        for (int x = 270; x <= 330; x++) for (int z = -10; z <= 50; z++) for (int y = 54; y < 92; y++) {
            Mat m = s.at(x, y, z);
            if (m != null) n.merge(m, 1, Integer::sum);
        }
        System.out.println("[labyrinth] lava depths cave: " + n);
        int rock = n.getOrDefault(Mat.CAVE_ROCK, 0) + n.getOrDefault(Mat.CAVE_ROCK_LIGHT, 0);
        assertTrue(rock > 20_000, "the Lava Depths should be a rock cave: " + rock);
        assertTrue(n.getOrDefault(Mat.LAVA, 0) > 150, "a lava river through the cave: " + n.getOrDefault(Mat.LAVA, 0));
        for (Mat black : new Mat[]{Mat.BASALT, Mat.EMBER_ROCK}) assertEquals(0, n.getOrDefault(black, 0), "black rock: " + black);
        // the shadows in dark plum (and the river's islands) stay the lesser part of the cave's rock
        assertTrue(n.getOrDefault(Mat.EMBER_DARK, 0) < 0.6 * rock, "the dark rock is shadow, not the cave: " + n.getOrDefault(Mat.EMBER_DARK, 0));
        // the bridge to the north vault crosses the river at x 297-303; since the layered-terrain rework the river runs
        // in a gorge, so the lava lies some way under the deck
        int deck = 0;
        for (int x = 298; x <= 302; x++) for (int z = 0; z <= 20; z++) {
            if (s.at(x, LabyrinthZone.LAVA.floor, z) != Mat.PALE) continue;
            boolean over = false;
            for (int d = 1; d <= 10 && !over; d++) over = s.at(x, LabyrinthZone.LAVA.floor - d, z) == Mat.LAVA;
            if (over) deck++;
        }
        assertTrue(deck >= 10, "a stone bridge over the lava river: " + deck);
        // the two tunnels are rock, not masonry, away from their ends and doors
        int pale = 0, tunnelRock = 0;
        for (int z = 80; z <= 180; z++) for (int x = 290; x <= 310; x++) for (int y = 55; y < 90; y++) {
            Mat m = s.at(x, y, z);
            if (m == Mat.PALE || m == Mat.BRICK) pale++;
            if (m == Mat.CAVE_ROCK || m == Mat.CAVE_ROCK_LIGHT) tunnelRock++;
        }
        assertTrue(tunnelRock > 20 * pale, "the arrival tunnel is a rock tunnel: rock " + tunnelRock + ", stone " + pale);
        long lavaAnchors = layout.spawnAnchors().stream().filter(a -> a.zone() == LabyrinthZone.LAVA).count();
        System.out.println("[labyrinth] Lava Depths anchors: " + lavaAnchors + " " + layout.spawnAnchors().stream()
                .filter(a -> a.zone() == LabyrinthZone.LAVA).map(a -> a.room()).toList());
    }

    @Test
    void waterworksPipesRunThroughOpenAir() {
        assertFalse(layout.pipes().isEmpty(), "the Waterworks halls carry pipes");
        for (LabyrinthLayout.PipeRun r : layout.pipes()) {
            if (r.core()) continue;   // a great pipe is in the block grid (theSluicesAreGreatPipesFullOfWater)
            int air = 0, all = 0;
            for (int i = 0; i < r.len(); i++) for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
                int[] p = r.at(i, a, b);
                Mat m = s.at(p[0], p[1], p[2]);
                all++;
                // a spout's source in its open mouth counts as the run's (its opening, not rock)
                if (m == null || m == Mat.AIR || (i == r.mouth() && (m == Mat.WATER || m == Mat.LAVA))) air++;
            }
            System.out.println("[labyrinth] pipe " + r + " open " + air + "/" + all);
            assertTrue(air > all / 2, "most of a pipe run is drawn: " + r + " " + air + "/" + all);
        }
        // every hall's cross pipe meets both wall pipes at a bend joint, and the joints are drawn whole
        // (round 9: the corridors' crossing pipes run wall to wall with no joints; only the halls' cross pipes have them)
        // one cross pipe in every Waterworks hall
        long hallCross = layout.modules().stream().filter(m -> m.kind().equals("hall") && m.zone() == LabyrinthZone.WATER).count();
        // round 10: plus one floor-to-vault elbow in the hub and the junction
        assertEquals(2 * hallCross + 2, layout.pipeJoints().size());
        for (LabyrinthLayout.PipeJoint j : layout.pipeJoints()) {
            int air = 0;
            for (int dx = 0; dx < 2; dx++) for (int dy = 0; dy < 2; dy++) for (int dz = 0; dz < 2; dz++)
                if (s.at(j.x() + dx, j.y() + dy, j.z() + dz) == null) air++;
            assertEquals(8, air, "bend joint in open air: " + j);
            // every joint joins at least two runs, each ending flush against one of its faces
            long joined = layout.pipes().stream().filter(r -> {
                int[] o = {r.x(), r.y(), r.z()}, jj = {j.x(), j.y(), j.z()};
                for (int k = 0; k < 3; k++) if (k != r.axis() && o[k] != jj[k]) return false;
                return o[r.axis()] == jj[r.axis()] + 2 || o[r.axis()] + r.len() == jj[r.axis()];
            }).count();
            assertTrue(joined >= 2, "joint " + j + " joins two runs: " + joined);
        }
    }

    // ------------------------------------------------------------------ terrain variety and interactive plants

    @Test
    void islandsHaveTerracesReachedByABounceBloom() {
        System.out.println("[labyrinth] ledges " + layout.ledges() + " joints " + layout.pipeJoints());
        assertTrue(layout.ledges().size() >= 4, "a terrace on the Sky plaza and each Dream island: " + layout.ledges());
        for (LabyrinthLayout.Ledge l : layout.ledges()) {
            // the bloom is 2 x 2 (bx, bz its north-west block)
            for (int i = 0; i < 4; i++) {
                int bx = l.bx() + i % 2, bz = l.bz() + i / 2;
                assertEquals(Mat.BOUNCE, s.at(bx, l.floor() + 1, bz), "bounce bloom at the foot of " + l);
                Mat under = s.at(bx, l.floor(), bz);
                assertTrue(under != null && under.supports(), "the bloom stands on ground " + l);
                for (int y = l.floor() + 2; y <= l.floor() + l.top() + 3; y++)
                    assertTrue(pass(s.at(bx, y, bz)), "clear flight up from the bloom " + l + " at " + bx + "," + y + "," + bz + ": " + s.at(bx, y, bz));
            }
            Mat top = s.at(l.x(), l.floor() + l.top(), l.z());
            assertTrue(top != null && top.supports(), "terrace top " + l + ": " + top);
            assertTrue(pass(s.at(l.x(), l.floor() + l.top() + 1, l.z())) && pass(s.at(l.x(), l.floor() + l.top() + 2, l.z())), "room to stand on " + l + ": " + s.at(l.x(), l.floor() + l.top() + 1, l.z()) + ", " + s.at(l.x(), l.floor() + l.top() + 2, l.z()));
            // the terrace is within a bounce's reach: the bloom lifts you about 7 blocks, 2 out from the terrace's edge
            assertTrue(l.top() <= 6 && Math.hypot(l.bx() + 1 - l.x(), l.bz() + 1 - l.z()) <= l.r() + 3.6, "bounce reach " + l);
        }
    }

    @Test
    void islandFloorsAreBrokenUpAndDreamSoilLiesUnderTheGrass() {
        int soil = 0;
        for (Module m : layout.modules()) {
            if (!m.kind().equals("island")) continue;
            Map<Integer, Integer> heights = new TreeMap<>();
            int water = 0;
            for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) {
                for (int y = m.y1(); y >= m.y0(); y--) {
                    Mat a = s.at(x, y, z);
                    if (a == null || a.plant() || a == Mat.SHORT_GRASS || a == Mat.FERN || a == Mat.PETALS || a == Mat.LEAVES || a == Mat.CHERRY || a == Mat.LOG
                            || a == Mat.CYPRESS || a.name().startsWith("VINE") || a == Mat.MOSS_CARPET) continue;
                    if (a == Mat.WATER) water++;
                    if (a == Mat.RAINBOW_GRASS || a == Mat.MOSS) heights.merge(y, 1, Integer::sum);
                    if (m.zone() == LabyrinthZone.DREAM && a == Mat.RAINBOW_GRASS && s.at(x, y - 1, z) == Mat.SOIL) soil++;
                    break;
                }
            }
            System.out.println("[labyrinth] " + m.name() + " grass heights " + heights + " pond water " + water);
            assertTrue(heights.size() >= 3, m.name() + " has mounds and a terrace, not one flat grass level: " + heights);
            assertTrue(water >= 6, m.name() + " has a small pond");
        }
        assertTrue(soil > 500, "dream soil under Dream Land's grass: " + soil);
    }

    @Test
    void noWarpsBetweenTheLabyrinthsOwnAreas() {
        // SR2's labyrinth has no teleporters between its own areas (user #93: 「照SR2做，拿掉內部傳送門」)
        assertTrue(layout.warps().stream().allMatch(LabyrinthLayout.Warp::exits), "no labyrinth-internal warps: " + layout.warps());
    }

    /**
     * #93 round 8 (user 「拱門要做SR2出入口」): four ways out, each a full gate over its pad, centred where it stands,
     * with a clear way through and floor on both sides: a return gate in each arrival cave behind the arrival point,
     * the Twin gordo's gate in the Sky plaza. (The Sloomber gordo's way home is no gate: SR2 has its portal rise in
     * Dream Land north once it bursts, a hidden return pad like the Twin's: user 「照 SR2 搬」.)
     */
    @Test
    void sr2ExitGatesStandInTheArrivalCavesTheSkyPlazaAndDreamLand() {
        Map<String, String> want = Map.of("exit_lava_entry", LabyrinthLayout.Warp.EXIT_ENTRY_LAVA, "exit_water_entry", LabyrinthLayout.Warp.EXIT_ENTRY_WATER,
                "exit_twin_rainbow", LabyrinthLayout.Warp.EXIT_RAINBOW);
        assertEquals(want.size(), layout.warps().size(), "exactly the three SR2 exit gates: " + layout.warps());
        for (LabyrinthLayout.Warp w : layout.warps()) {
            assertEquals(want.get(w.name()), w.exit(), w.name());
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
                assertNotEquals(Mat.WARP, s.at(w.x() + dx, w.y(), w.z() + dz), w.name() + ": no pad (round 15), a flush sill");
            for (int[] c : w.gate()) {
                Mat m = s.at(c[0], c[1], c[2]);
                assertTrue(m == Mat.WARP_STONE || m == Mat.WARP_LIGHT, w.name() + " gate cell " + java.util.Arrays.toString(c) + " is " + m);
            }
            // walk through: from 4 in front to 4 behind, along the door's axis, standing all the way
            int fx = w.opensNorthSouth() ? 0 : 1, fz = w.opensNorthSouth() ? 1 : 0;
            for (int f = -4; f <= 4; f++) {
                if (f == 0) continue;   // the gate's own plane is the door of light (walk-through, no collision)
                assertTrue(standable(w.x() + fx * f, w.y() + 1, w.z() + fz * f, false), w.name() + " way through blocked at f " + f);
            }
        }
        // the arrival points stay clear of their gates (land, then walk away from the gate)
        assertTrue(standable(LabyrinthLayout.LAVA_ENTRY[0], LabyrinthLayout.LAVA_ENTRY[1], LabyrinthLayout.LAVA_ENTRY[2], false), "lava arrival");
        assertTrue(standable(LabyrinthLayout.WATER_ENTRY[0], LabyrinthLayout.WATER_ENTRY[1], LabyrinthLayout.WATER_ENTRY[2], false), "water arrival");
    }

    /** #93 round 8 targets: lava falls in the Lava Depths, waterfalls in the Waterworks (zone audit, section D). */
    @Test
    void lavaAndWaterFlowWhereSr2HasThem() {
        Map<LabyrinthZone, Map<Mat, Integer>> n = new EnumMap<>(LabyrinthZone.class);
        for (Module m : layout.modules()) {
            for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) for (int y = m.y0(); y <= m.y1(); y++) {
                Mat mat = s.at(x, y, z);
                if (mat == Mat.FALL_LAVA || mat == Mat.FALL_WATER) n.computeIfAbsent(m.zone(), k -> new EnumMap<>(Mat.class)).merge(mat, 1, Integer::sum);
            }
        }
        System.out.println("[labyrinth] falls " + n);
        System.out.println("[labyrinth] Mat count " + Mat.values().length);
        // count separate falls: columns of falling lava in the Lava Depths, grouped by 3-block proximity
        List<int[]> cols = new ArrayList<>();
        for (Module m : layout.modules()) {
            if (m.zone() != LabyrinthZone.LAVA) continue;
            for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) {
                for (int y = m.y0(); y <= m.y1(); y++) if (s.at(x, y, z) == Mat.FALL_LAVA && s.at(x, y + 1, z) == Mat.FALL_LAVA) { cols.add(new int[]{x, z}); break; }
            }
        }
        List<int[]> falls = new ArrayList<>();
        for (int[] c : cols) if (falls.stream().noneMatch(f -> Math.abs(f[0] - c[0]) <= 3 && Math.abs(f[1] - c[1]) <= 3)) falls.add(c);
        System.out.println("[labyrinth] lava falls at " + falls.stream().map(java.util.Arrays::toString).toList());
        assertTrue(falls.size() >= 2, "at least 2 visible lava flows (falls) in the Lava Depths: " + falls.size());
        assertTrue(n.getOrDefault(LabyrinthZone.WATER, Map.of()).getOrDefault(Mat.FALL_WATER, 0) >= 40, "waterfalls in the Waterworks");
    }

    /** #93 round 8 target: the Terrarium's garden covers at least 40% of its walkable ground, with at least 6 kinds of plant. */
    @Test
    void terrariumIsAGarden() {
        int walk = 0, planted = 0;
        Map<Mat, Integer> kinds = new EnumMap<>(Mat.class);
        for (Module m : layout.modules()) {
            if (m.zone() != LabyrinthZone.TERRARIUM) continue;
            for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) for (int y = m.y0(); y <= m.y1(); y++) {
                Mat at = s.at(x, y, z), below = s.at(x, y - 1, z);
                if (below == null || !below.supports() || floraLike(below)) continue;
                if (at == null || pass(at)) {
                    // walkable ground: where a player can really walk (reached on foot from either entry)
                    if (!pass(s.at(x, y + 1, z)) || !(reachLava.contains(key(x, y, z)) || reachWater.contains(key(x, y, z)))) continue;
                    walk++;
                    if (floraLike(at)) { planted++; kinds.merge(at, 1, Integer::sum); }
                } else if ((at == Mat.LEAVES || at == Mat.FLOWER_LEAVES || at == Mat.CYPRESS || at == Mat.AZALEA || at == Mat.AZALEA_FLOWERING || at == Mat.LOG)
                        && below != Mat.LEAVES && below != Mat.FLOWER_LEAVES && below != Mat.CYPRESS && below != Mat.LOG
                        && !(below.name().startsWith("GLASS") || below == Mat.GLASS)) {   // a bush or trunk on the ground, not a crown
                    walk++; planted++; kinds.merge(at, 1, Integer::sum);
                }
                if (y == m.y1()) continue;
            }
        }
        System.out.println("[labyrinth] terrarium ground " + walk + " planted " + planted + " " + kinds);
        assertTrue(planted >= 0.4 * walk, "Terrarium planted " + planted + " of " + walk);
        assertTrue(kinds.size() >= 6, "at least 6 kinds of plant: " + kinds.keySet());
    }

    @Test
    void warpGateIsAnOpenRingAsWideAsItsPad() {
        // #93 round 14 (user: 「圓環不夠圓 在大一點」): a full stone O 13 across, 2 thick, 2 deep, its centre 4 over the
        // floor so its foot sinks into the floor; the round hole is the doorway (the veil, f = 0 only); stairs smooth the
        // curve's diagonals; a plinth of floor stone before and behind its foot
        double R = LabyrinthLayout.Warp.RING_OUT, r = LabyrinthLayout.Warp.RING_IN;
        int cy = LabyrinthLayout.Warp.RING_CY;
        assertTrue(R >= 6 && R - r >= 2 - 1e-9, "a big ring, 2 thick");
        for (boolean ns : new boolean[]{true, false}) {
            LabyrinthLayout.Warp w = new LabyrinthLayout.Warp("t", 0, 0, 0, 9, 0, 9, ns, "t");
            java.util.Map<String, Integer> kind = new java.util.HashMap<>();
            for (int[] c : w.gate()) {
                kind.put(c[4] + "," + c[5] + "," + c[6], c[3]);
                assertEquals(c[6], ns ? c[2] : c[0], "f runs through the door");
                assertEquals(c[4], ns ? c[0] : c[2], "u runs across the door");
                if (c[5] >= 1) assertTrue(c[6] == 0 || c[6] == 1, "two courses deep above the floor: " + java.util.Arrays.toString(c));
                if (c[3] == LabyrinthLayout.Warp.LIGHT) {
                    assertEquals(0, c[6], "the veil is one course");
                    assertTrue(LabyrinthLayout.Warp.inHole(c[4], c[5]), "veil only in the hole " + java.util.Arrays.toString(c));
                }
            }
            int stairs = 0, top = 0, wide = 0;
            for (int f = 0; f <= 1; f++) for (int u = -8; u <= 8; u++) for (int h = 1; h <= 12; h++) {
                double d = Math.hypot(u, h - cy);
                Integer k = kind.get(u + "," + h + "," + f);
                if (d < r) assertEquals(f == 0 ? Integer.valueOf(LabyrinthLayout.Warp.LIGHT) : null, k, "the hole at " + u + "," + h + "," + f);
                else if (d <= R) {
                    assertNotNull(k, "ring at " + u + "," + h + "," + f);
                    if (k != LabyrinthLayout.Warp.TRIM) stairs++;
                    top = Math.max(top, h); wide = Math.max(wide, Math.abs(u));
                } else assertNull(k, "outside the ring at " + u + "," + h + "," + f);
            }
            assertTrue(stairs >= 16, "stairs smooth the curve: " + stairs);
            assertEquals(10, top, "the ring stands 11 tall from the floor block");
            assertEquals(6, wide, "the ring is 13 across");
            int gap = 0;
            for (int u = -8; u <= 8; u++) if (Integer.valueOf(LabyrinthLayout.Warp.LIGHT).equals(kind.get(u + ",1,0"))) gap++;
            assertTrue(gap >= 5 && gap <= 7, "walk-through gap at your feet: " + gap);
            for (int u = -2; u <= 2; u++) {   // round 15: no pad, a flush sill of the ring's stone across the threshold
                assertEquals(LabyrinthLayout.Warp.TRIM, kind.get(u + ",0,0"), "sill at " + u);
                assertNull(kind.get(u + ",0,-1"), "the path's own floor in front at " + u);
            }
            for (int u : new int[]{-5, 5}) for (int f : new int[]{-1, 2}) assertEquals(LabyrinthLayout.Warp.PLINTH, kind.get(u + ",0," + f), "plinth at the foot " + u + "," + f);
        }
    }

    @Test
    void exitGateRingsStandFree() {
        // round 14: every gate site has room for the ring: open air just outside it, before and behind and over it
        for (LabyrinthLayout.Warp w : layout.warps()) {
            int bad = 0; String first = null;
            for (int f = -2; f <= 3; f++) for (int u = -8; u <= 8; u++) for (int h = 1; h <= 11; h++) {
                double d = Math.hypot(u, h - LabyrinthLayout.Warp.RING_CY);
                boolean around = (f < 0 || f > 1) ? d <= LabyrinthLayout.Warp.RING_OUT + 0.5 : d > LabyrinthLayout.Warp.RING_OUT && d <= LabyrinthLayout.Warp.RING_OUT + 1.5;
                if (!around) continue;
                int x = w.x() + (w.opensNorthSouth() ? u : f), z = w.z() + (w.opensNorthSouth() ? f : u);
                Mat m = s.at(x, w.y() + h, z);
                if (m != null && !pass(m)) { bad++; if (first == null) first = u + "," + h + "," + f + "=" + m; }
            }
            assertTrue(bad <= 4, w.name() + ": ring crowded by " + bad + " solid cells, first " + first);
        }
    }

    @Test
    void spawnAnchorsHaveFloorHeadroomAndTheirZonesSpecies() {
        List<SpawnAnchor> all = layout.spawnAnchors();
        assertTrue(all.size() >= 40, "anchors: " + all.size());
        for (LabyrinthZone z : LabyrinthZone.values()) {
            if (z == LabyrinthZone.CORE) { assertTrue(layout.spawnAnchors(z).isEmpty(), "no natural spawns in the Prisma Core"); continue; }
            assertTrue(layout.spawnAnchors(z).size() >= 4, z + " anchors: " + layout.spawnAnchors(z).size());
        }
        for (SpawnAnchor a : all) {
            Mat below = s.at(a.x(), a.y() - 1, a.z());
            assertTrue(below != null && below.supports(), "anchor floor " + a);
            assertTrue(pass(s.at(a.x(), a.y(), a.z())) && pass(s.at(a.x(), a.y() + 1, a.z())), "anchor needs 2 blocks of air " + a);
            assertEquals(a.zone(), LabyrinthZone.at(a.x(), a.z()));
            assertEquals(a.zone().speciesFor(a.subzone()), a.species());
            assertFalse(a.species().isEmpty(), "anchor without species " + a);
            assertTrue(reached(reachLava, new int[]{a.x(), a.y(), a.z()}), "anchor off the walkable network " + a);
            if (a.species().contains("sloomber"))
                assertTrue(a.subzone() == LabyrinthZone.Subzone.DREAM_NORTH || a.subzone() == LabyrinthZone.Subzone.DREAM_WEST, "Sloomber only in Dream north / west");
        }
        assertTrue(all.stream().anyMatch(SpawnAnchor::nearLava), "some Lava anchors must be by lava (Fire)");
        assertTrue(all.stream().anyMatch(SpawnAnchor::nearWater), "some anchors must be by water (Puddle)");
        assertTrue(all.stream().anyMatch(a -> a.subzone() == LabyrinthZone.Subzone.DREAM_CENTRAL && !a.species().contains("sloomber")));
        // the query a spawner uses
        assertFalse(layout.spawnAnchorsNear(0, 81, 20, 0, 48).isEmpty());
        assertTrue(layout.spawnAnchorsNear(0, 81, 20, 16, 48).stream().allMatch(a -> a.distanceSq(0, 81, 20) >= 256));
    }

    @Test
    void spawnAnchorsStayOffLedgesAndAwayFromPodsAndDevices() {
        // spawn audit D, E: no anchor on a ledge's lip (slimes fell off), none by a treasure pod or a puzzle device
        // (slimes crowded them), none in a vault behind its shut door
        for (SpawnAnchor a : layout.spawnAnchors()) {
            int foot = 0;
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) if (standable(a.x() + dx, a.y(), a.z() + dz, false)) foot++;
            assertTrue(foot >= LabyrinthLayout.ANCHOR_MIN_FOOTING, "anchor on a ledge (" + foot + " cells to stand on) " + a);
            for (Mech m : layout.mechs())
                if (LabyrinthLayout.anchorShy(m.kind()) && Math.abs(m.y() - a.y()) <= LabyrinthLayout.ANCHOR_DEVICE_CLEAR)
                    assertTrue(Math.hypot(m.x() - a.x(), m.z() - a.z()) > LabyrinthLayout.ANCHOR_DEVICE_CLEAR, "anchor by a " + m.kind() + " " + a);
            assertTrue(!a.room().startsWith("room_") || a.room().equals("room_beam"), "anchor inside a vault " + a);
        }
    }

    @Test
    void everyZoneTopsUpWhereverYouWalkAndFireLivesByTheLava() {
        // spawn audit B, C: the spawner fills from anchors 16-48 blocks off; walk the network and count the places a
        // player stands with none in that ring (the Waterworks arrival hall, the Strand court and the lava corridors
        // had none at all)
        java.util.Map<LabyrinthZone, int[]> cov = new java.util.EnumMap<>(LabyrinthZone.class);
        for (long k : reachLava) {
            int x = (int) ((k >> 40) - 4096), z = (int) (((k >> 16) & 0xFFFFFF) - 4096), y = (int) (k & 0xFFFF);
            if (Math.floorMod(x, 4) != 0 || Math.floorMod(z, 4) != 0) continue;
            LabyrinthZone zn = LabyrinthZone.at(x, z);
            if (zn == LabyrinthZone.CORE) continue;
            int[] c = cov.computeIfAbsent(zn, q -> new int[2]);
            c[0]++;
            if (layout.spawnAnchorsNear(x + 0.5, y, z + 0.5, 16, 48).isEmpty()) c[1]++;
        }
        System.out.println("[LabSpawnCover] " + cov.entrySet().stream().map(e -> e.getKey() + " " + e.getValue()[1] + "/" + e.getValue()[0]).toList());
        for (var e : cov.entrySet())
            assertTrue(e.getValue()[1] * 100 <= e.getValue()[0] * MAX_UNCOVERED_PERCENT, e.getKey() + " has no spawn anchor in reach at "
                    + e.getValue()[1] + " of " + e.getValue()[0] + " walkable spots");
        List<SpawnAnchor> lava = layout.spawnAnchors(LabyrinthZone.LAVA);
        assertTrue(lava.size() >= 12, "Lava Depths anchors: " + lava.size());
        assertTrue(lava.stream().filter(SpawnAnchor::nearLava).count() >= 4, "Fire needs anchors by the lava: " + lava.stream().filter(SpawnAnchor::nearLava).count());
    }

    /** The share of walkable spots (per zone) that may have no spawn anchor 16-48 blocks off (bridges, stairs). */
    static final int MAX_UNCOVERED_PERCENT = 8;

    /**
     * The 2 x 2 pipes' brass fittings (SR2 labyPipeDecoCap / labyPipeGrate / labyPipeConnectorWall): each kind is
     * somewhere; every block of one is open air in the layout, on no other fitting's block; a cap or grate stands
     * on the end of a pipe; a flange's ring lies flat on solid wall and its sleeve on the pipe; and every block's
     * state has a real model (not the empty one) in its blockstate file.
     */
    @Test
    void pipeFittingsSitOnThePipesAndWalls() throws Exception {
        LabyrinthLayout l = LabyrinthLayout.get();
        LabyrinthLayout.Sampler sm = new LabyrinthLayout.Sampler(l);
        Set<Long> pipeCells = new HashSet<>();
        for (LabyrinthLayout.PipeRun r : l.pipes()) {
            if (r.core()) continue;
            for (int i = 0; i < r.len(); i++) for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) {
                int[] c = r.at(i, a, b);
                pipeCells.add(key(c[0], c[1], c[2]));
            }
        }
        Map<LabyrinthLayout.FittingKind, Integer> centres = new EnumMap<>(LabyrinthLayout.FittingKind.class);
        Set<Long> seen = new HashSet<>();
        Map<String, com.google.gson.JsonObject> states = new HashMap<>();
        for (LabyrinthLayout.PipeFitting f : l.pipeFittings()) {
            assertTrue(seen.add(key(f.x(), f.y(), f.z())), "two fittings on one block: " + f);
            int a = f.part() % 4, b = f.part() / 4;
            boolean inner = a >= 1 && a <= 2 && b >= 1 && b <= 2;
            Mat here = sm.at(f.x(), f.y(), f.z());
            assertTrue(here == null || here == Mat.AIR, "a fitting in the layout's solid: " + f + " " + here);
            int[] back = {f.x(), f.y(), f.z()};
            back[f.axis()] += f.positive() ? -1 : 1;   // across the fitting's plane
            long behind = key(back[0], back[1], back[2]);
            if (f.kind() == LabyrinthLayout.FittingKind.FLANGE) {
                if (inner) assertTrue(pipeCells.contains(key(f.x(), f.y(), f.z())), "a flange's sleeve off its pipe: " + f);
                else {
                    Mat w = sm.at(back[0], back[1], back[2]);
                    assertTrue(w != null && w.supports(), "a flange's ring not on a wall: " + f + " " + w);
                }
            } else {
                assertTrue(inner, "a cap or grate outside the pipe's 2 x 2: " + f);
                assertTrue(pipeCells.contains(behind), "a cap or grate not on a pipe's end: " + f);
            }
            if (inner) centres.merge(f.kind(), 1, Integer::sum);
            String name = "labyrinth_pipe_" + f.kind().name().toLowerCase();
            com.google.gson.JsonObject bs = states.computeIfAbsent(name, n -> {
                try (var in = LabyrinthLayoutTest.class.getResourceAsStream("/assets/mcslime/blockstates/" + n + ".json")) {
                    return com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in)).getAsJsonObject();
                } catch (Exception e) { throw new RuntimeException(n, e); }
            });
            String v = "axis=" + "xyz".charAt(f.axis()) + ",part=" + f.part() + ",positive=" + f.positive();
            String model = bs.getAsJsonObject("variants").getAsJsonObject(v).get("model").getAsString();
            assertNotEquals("mcslime:block/pipe_fitting/empty", model, "a fitting block with nothing to draw: " + f);
        }
        System.out.println("[PipeFittings] pipe-side blocks by kind " + centres);
        for (LabyrinthLayout.FittingKind k : LabyrinthLayout.FittingKind.values())
            assertTrue(centres.getOrDefault(k, 0) > 0, "no " + k + " anywhere");
        assertTrue(centres.get(LabyrinthLayout.FittingKind.FLANGE) >= 16, "too few wall flanges: " + centres);
        // and no forage spot (#179's resource nodes, trees, crops, chickens) stands on or under a fitting
        int clashes = 0;
        for (LabyrinthForage.Spot sp : LabyrinthForage.get()) {
            int r = sp.kind().r, top = sp.kind() == LabyrinthForage.Kind.TREE ? 8 : 3;
            for (int x = sp.x() - r; x <= sp.x() + r; x++) for (int z = sp.z() - r; z <= sp.z() + r; z++)
                for (int y = sp.y() - 1; y <= sp.y() + top; y++)
                    if (seen.contains(key(x, y, z))) { clashes++; System.out.println("[PipeFittings] forage clash " + sp); }
        }
        assertEquals(0, clashes, "forage spots on pipe fittings");
    }

    /**
     * SR2's Shadow Plort collectors: each a mech in the middle of its own 3 x 3 x 3 of open air, standing on 3 x 3 of
     * floor with a wall behind its back and room in front of its dial; its reward "item:<id>*<n>"; no forage spot,
     * spawn anchor or pipe fitting in its 3 x 3 x 3; ids unique.
     */
    @Test
    void shadowCollectorsStandOnFloorAgainstAWall() {
        LabyrinthLayout l = LabyrinthLayout.get();
        LabyrinthLayout.Sampler sm = new LabyrinthLayout.Sampler(l);
        Set<String> ids = new HashSet<>();
        assertFalse(LabyrinthLayout.SHADOW_COLLECTORS.isEmpty(), "no collectors");
        for (LabyrinthLayout.ShadowCollector c : LabyrinthLayout.SHADOW_COLLECTORS) {
            assertTrue(ids.add(c.id()), "two collectors share " + c.id());
            if (c.door() == 0) assertTrue(c.reward().matches("(item:[a-z0-9_]+:[a-z0-9_/]+\\*[0-9]+)(;item:[a-z0-9_]+:[a-z0-9_/]+\\*[0-9]+)*"), "reward " + c.reward());
            assertTrue(c.count() > 0, "count");
            assertTrue(l.mechs().stream().anyMatch(m -> m.kind() == LabyrinthLayout.MechKind.SHADOW_COLLECTOR && m.x() == c.x()
                    && m.y() == c.floor() + 2 && m.z() == c.z() && m.id().equals(c.id()) && m.data().equals(c.reward())), "no mech for " + c.name());
            int fx = c.facing().dx, fz = c.facing().dz;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                Mat f = sm.at(c.x() + dx, c.floor(), c.z() + dz);
                assertTrue(f != null && f.supports(), c.name() + ": no floor at " + dx + "," + dz + " " + f);
                // a full block (no slab, stair or path): the collector's base sits flush on it (user 2026-12-18: a gap under it)
                assertTrue(!f.name().contains("SLAB") && !f.name().contains("STAIR") && !f.plant() && f != Mat.GLASS,
                        c.name() + ": not a full block under it at " + dx + "," + dz + " " + f);
                Mat below = sm.at(c.x() + dx, c.floor() - 1, c.z() + dz);
                assertTrue(below != null && below.supports(), c.name() + ": open under its floor at " + dx + "," + dz);
                for (int h = 1; h <= 3; h++)
                    assertNull(sm.at(c.x() + dx, c.floor() + h, c.z() + dz), c.name() + ": not open at " + dx + "," + h + "," + dz);
            }
            for (int k = -1; k <= 1; k++) for (int h = 1; h <= 3; h++) {
                int bx = c.x() - 2 * fx + k * Math.abs(fz), bz = c.z() - 2 * fz + k * Math.abs(fx);
                Mat w = sm.at(bx, c.floor() + h, bz);
                assertTrue(w != null && w.supports(), c.name() + ": no wall behind at " + k + "," + h + " " + w);
                int ax = c.x() + 2 * fx + k * Math.abs(fz), az = c.z() + 2 * fz + k * Math.abs(fx);
                Mat front = sm.at(ax, c.floor() + h, az);
                if (h <= 2) assertTrue(front == null || front.passable(), c.name() + ": blocked in front at " + k + "," + h + " " + front);
            }
            for (LabyrinthForage.Spot sp : LabyrinthForage.get())
                assertFalse(Math.abs(sp.x() - c.x()) <= 2 + sp.kind().r && Math.abs(sp.z() - c.z()) <= 2 + sp.kind().r
                        && Math.abs(sp.y() - c.floor() - 1) <= 3, c.name() + ": forage spot on it " + sp);
            for (SpawnAnchor a : l.spawnAnchors())
                assertFalse(Math.abs(a.x() - c.x()) <= 2 && Math.abs(a.z() - c.z()) <= 2 && Math.abs(a.y() - c.floor() - 1) <= 3,
                        c.name() + ": spawn anchor on it " + a);
            for (LabyrinthLayout.PipeFitting pf : l.pipeFittings())
                assertFalse(Math.abs(pf.x() - c.x()) <= 1 && Math.abs(pf.z() - c.z()) <= 1 && pf.y() > c.floor() && pf.y() <= c.floor() + 3,
                        c.name() + ": a pipe fitting in it " + pf);
            if (c.door() != 0) {
                // its secret gate: the plort door on the collector's flag in the wall 4 along, the room open behind, the pod
                int lx = c.doorLateral().dx, lz = c.doorLateral().dz;
                int dx = c.x() + 4 * lx - 2 * fx, dz = c.z() + 4 * lz - 2 * fz;
                assertTrue(l.mechs().stream().anyMatch(m -> m.kind() == LabyrinthLayout.MechKind.PLORT_DOOR && m.x() == dx && m.z() == dz
                        && m.y() == c.floor() + 1 && m.id().equals(c.id())), c.name() + ": no plort door at " + dx + "," + dz);
                for (int h = 1; h <= 3; h++) assertNull(sm.at(dx, c.floor() + h, dz), c.name() + ": the doorway is not open");
                int px = c.x() + 4 * lx - 7 * fx, pz = c.z() + 4 * lz - 7 * fz;
                assertTrue(l.mechs().stream().anyMatch(m -> m.kind() == LabyrinthLayout.MechKind.TREASURE_POD && m.x() == px && m.z() == pz),
                        c.name() + ": no pod in the secret room");
                Mat back = sm.at(c.x() + 4 * lx - 8 * fx, c.floor() + 2, c.z() + 4 * lz - 8 * fz);
                assertTrue(back != null && back.supports(), c.name() + ": the secret room's back wall is open");
            }
            System.out.println("[Collectors] " + c.name() + " in " + LabyrinthZone.at(c.x(), c.z()) + " at " + c.x() + "," + c.floor() + "," + c.z());
        }
    }

    /**
     * SR2's other two big Shadow doors: each a sundial door 3 wide and 5 high (its top corners stone) on the vault's
     * gate id, a clear way from the forecourt through the doorway into the room, the room 9 x 9 x 7 open with two pods
     * at its far end, the room walled and floored.
     */
    @Test
    void shadowVaultsOpenFromTheirForecourt() {
        LabyrinthLayout l = LabyrinthLayout.get();
        LabyrinthLayout.Sampler sm = new LabyrinthLayout.Sampler(l);
        assertEquals(2, LabyrinthLayout.SHADOW_VAULTS.size());
        for (LabyrinthLayout.ShadowVault v : LabyrinthLayout.SHADOW_VAULTS) {
            int fx = -v.facing().dx, fz = -v.facing().dz, px = -fz, pz = fx, F = v.floor(), a0 = 3 + v.wall(), a1 = a0 + 10;
            java.util.function.BiFunction<Integer, Integer, int[]> at = (u, w) -> new int[]{v.x() + u * fx + w * px, v.z() + u * fz + w * pz};
            int doors = 0;
            // one picture over the 5 x 6 arch, set into the gate wall behind the arch of voussoirs
            for (int w = -2; w <= 2; w++) for (int h = 1; h <= 6; h++) {
                if ((h <= 4 ? Math.abs(w) : Math.hypot(w, h - 4)) > 2.5) continue;
                int[] c = at.apply(1, w);
                int hh = h;
                assertTrue(l.mechs().stream().anyMatch(m -> m.kind() == LabyrinthLayout.MechKind.SUNDIAL_DOOR && m.x() == c[0] && m.z() == c[1]
                        && m.y() == F + hh && m.id().equals(v.gate()) && m.count() == v.count() && m.data() != null && m.data().startsWith("vault:")),
                        v.name() + ": no sundial cell at " + w + "," + h);
                doors++;
            }
            assertEquals(28, doors);
            assertEquals(28, l.mechs().stream().filter(m -> m.kind() == LabyrinthLayout.MechKind.SUNDIAL_DOOR && m.id().equals(v.gate())).count(),
                    v.name() + ": stray door cells");
            for (int u = 0; u >= -3; u--) for (int h = 1; h <= 4; h++) {
                int[] c = at.apply(u, 0);
                Mat m = sm.at(c[0], F + h, c[1]);
                assertTrue(m == null || m.passable(), v.name() + ": the forecourt is blocked at " + u + "," + h + " " + m);
            }
            for (int u = 2; u <= a0; u++) for (int h = 1; h <= 4; h++) {
                int[] c = at.apply(u, 0);
                Mat m = sm.at(c[0], F + h, c[1]);
                assertTrue(m == null || m.passable(), v.name() + ": the doorway is shut at " + u + "," + h + " " + m);
            }
            for (int u = a0 + 1; u <= a1 - 1; u++) for (int w = -4; w <= 4; w++) {
                int[] c = at.apply(u, w);
                Mat fl = sm.at(c[0], F, c[1]);
                assertTrue(fl != null && fl.supports(), v.name() + ": no floor in the room at " + u + "," + w);
                for (int h = 2; h <= 7; h++) {
                    Mat m = sm.at(c[0], F + h, c[1]);
                    assertTrue(m == null || m.passable(), v.name() + ": the room is not open at " + u + "," + w + "," + h + " " + m);
                }
            }
            for (int w = -5; w <= 5; w++) for (int h = 1; h <= 7; h++) {
                int[] c = at.apply(a1, w);
                Mat m = sm.at(c[0], F + h, c[1]);
                assertTrue(m != null && m.supports(), v.name() + ": the back wall is open at " + w + "," + h);
            }
            for (int w : new int[]{-3, 3}) {
                int[] c = at.apply(a1 - 1, w);
                assertTrue(l.mechs().stream().anyMatch(m -> m.kind() == LabyrinthLayout.MechKind.TREASURE_POD && m.x() == c[0] && m.z() == c[1]),
                        v.name() + ": no pod at " + w);
            }
            // SR2's dressing round the gate (shadowVaultDecor): a lantern on a chain either side, at least one pillar's lamp
            int hang = 0, lamp = 0, vines = 0;
            for (int u = -2; u <= 0; u++) for (int w = -10; w <= 10; w++) for (int h = 1; h <= 10; h++) {
                int[] c = at.apply(u, w);
                Mat m = sm.at(c[0], F + h, c[1]);
                if (m == Mat.LANTERN_HANG) hang++;
                if (m == Mat.LANTERN) lamp++;
                if (m != null && m.name().startsWith("VINE_")) vines++;
            }
            assertEquals(2, hang, v.name() + ": hanging lanterns");
            assertTrue(lamp >= 1, v.name() + ": no pillar by the gate");
            assertTrue(vines >= 2, v.name() + ": no vines on the gate");
            System.out.println("[Vaults] " + v.name() + " in " + LabyrinthZone.at(v.x(), v.z()) + " gate at " + at.apply(1, 0)[0] + "," + (F + 1) + "," + at.apply(1, 0)[1]);
        }
    }

    // ------------------------------------------------------------------ L6: the Strand court

    /**
     * L6 (video ALl5YeG1MZw 2026-2160, the coordinator's plan): a tunnel out of the Waterworks arrival cave's west wall
     * leads on foot to the Strand court, and from it to the temple's porch, the plaza, the towers' doors and the jump
     * route's bloom.
     */
    @Test
    void theStrandCourtIsAWalkFromTheWaterworksArrival() {
        for (int x = LabyrinthLayout.SC_EXIT[0]; x <= LabyrinthLayout.SC_TUNNEL_X_IN; x++)
            for (int z = LabyrinthLayout.SC_TUNNEL_Z0; z <= LabyrinthLayout.SC_TUNNEL_Z1; z++)
                assertTrue(standable(x, LabyrinthLayout.SC_F + 1, z, false), "the tunnel and its bridge at " + x + "," + z);
        assertTrue(reached(reachWater, LabyrinthLayout.SC_EXIT), "the court's edge is a walk from the Waterworks arrival");
        int[][] sights = {
                {LabyrinthLayout.SC_TEMPLE[0], LabyrinthLayout.SC_F + 8, LabyrinthLayout.SC_TEMPLE[1] - 11},   // the temple's porch
                {LabyrinthLayout.SC_PLAZA[0] + 6, LabyrinthLayout.SC_F + 1, LabyrinthLayout.SC_PLAZA[1]},      // the plaza
                {LabyrinthLayout.SC_GEM[0], LabyrinthLayout.SC_F + 1, LabyrinthLayout.SC_GEM[1] + 7},          // before the gem door
                {LabyrinthLayout.SC_TOWER_A[0], LabyrinthLayout.SC_F + 1, LabyrinthLayout.SC_TOWER_A[1] + 7},  // tower A's door
                {LabyrinthLayout.SC_TOWER_B[0], LabyrinthLayout.SC_F + 1, LabyrinthLayout.SC_TOWER_B[1] - 6},  // tower B's door
                {LabyrinthLayout.SC_ROUTE[0][0] + 1, LabyrinthLayout.SC_F + 1, LabyrinthLayout.SC_ROUTE[0][1] - 3}};   // by the bloom
        for (int[] p : sights) assertTrue(reached(reachWater, p), "the court's " + p[0] + "," + p[1] + "," + p[2] + " is off the walk");
    }

    /**
     * The court's Shadow doors (user: the temple's, the gem door, the plaza tower's foot and its top room's door onto
     * the sky bridge): every pod behind one stands before an open cell a player walks up to from the Waterworks with
     * the doors open, and not with that door shut; the tower's top pods need its foot door too.
     */
    @Test
    void strandCourtDoorsGuardTheirTreasure() {
        int F = LabyrinthLayout.SC_F;
        int[] t = LabyrinthLayout.SC_TEMPLE, g = LabyrinthLayout.SC_GEM, p = LabyrinthLayout.SC_PLAZA, b = LabyrinthLayout.SC_TOWER_B;
        Map<String, int[][]> boxes = Map.of(   // {x0, z0, x1, z1} round each door's treasure, its lowest y
                LabyrinthLayout.STRAND_TEMPLE_SUNDIAL, new int[][]{{t[0] - 8, t[1] - 8, t[0] + 8, t[1] + 8}},
                LabyrinthLayout.STRAND_GEM_SUNDIAL, new int[][]{{g[0] - 3, g[1] - 3, g[0] + 3, g[1] + 3}},
                LabyrinthLayout.STRAND_TOWER_SUNDIAL, new int[][]{{p[0] - 4, p[1] - 4, p[0] + 4, p[1] + 4}, {b[0] - 4, b[1] - 4, b[0] + 4, b[1] + 4}},
                LabyrinthLayout.STRAND_TOWER_TOP_SUNDIAL, new int[][]{{b[0] - 4, b[1] - 4, b[0] + 4, b[1] + 4}});
        for (var e : boxes.entrySet()) {
            Set<Long> shut = new HashSet<>();
            List<Mech> door = layout.mechs().stream().filter(m -> m.kind() == MechKind.SUNDIAL_DOOR && m.id().equals(e.getKey())).toList();
            assertEquals(28, door.size(), e.getKey());
            for (Mech m : door) shut.addAll(cellsOf(m));
            Set<Long> closed = walk(LabyrinthLayout.WATER_ENTRY, shut);
            int n = 0;
            for (int[] box : e.getValue())
                for (Mech pod : layout.mechs()) {
                    if (pod.kind() != MechKind.TREASURE_POD || pod.y() <= F || pod.x() < box[0] || pod.x() > box[2] || pod.z() < box[1] || pod.z() > box[3]) continue;
                    int[] front = {pod.x() + pod.facing().dx, pod.y(), pod.z() + pod.facing().dz};
                    assertTrue(reached(reachWater, front), "cannot reach the court's pod " + pod);
                    assertFalse(reached(closed, front), e.getKey() + " does not guard " + pod);
                    n++;
                }
            assertTrue(n >= 1, "no treasure behind " + e.getKey());
        }
        // the tower's foot door leaves the plaza's walks round it as they were
        for (int[] q : new int[][]{{p[0] + 6, p[1]}, {p[0] - 6, p[1]}, {p[0], p[1] + 6}, {p[0], p[1] - 6}})
            assertTrue(reached(reachWater, new int[]{q[0], F + 1, q[1]}), "the plaza round the tower at " + q[0] + "," + q[1]);
    }

    /**
     * The court is in the Sky's light (coordinator: a Sky box, added at the end of the zone's boxes); the Waterworks
     * arrival hall's box, its cave included, is still the Waterworks.
     */
    @Test
    void theStrandCourtLiesInASkyBoxAndTheWaterworksHallStaysWaterworks() {
        for (int[] p : new int[][]{LabyrinthLayout.SC_EXIT, LabyrinthLayout.SC_TEMPLE, LabyrinthLayout.SC_PLAZA, LabyrinthLayout.SC_MILLS[1],
                LabyrinthLayout.SC_ROUTE[LabyrinthLayout.SC_ROUTE.length - 1]})
            assertEquals(LabyrinthZone.SKY, LabyrinthZone.at(p[0], p.length == 3 && p == LabyrinthLayout.SC_EXIT ? p[2] : p[1]), "court " + p[0]);
        for (int x = -170; x <= -110; x++) for (int z = 391; z <= 472; z++)
            assertEquals(LabyrinthZone.WATER, LabyrinthZone.at(x, z), "the Waterworks arrival hall's box at " + x + "," + z);
        assertEquals(LabyrinthZone.WATER, LabyrinthZone.at(-200, 300), "the Waterworks' body stays the Waterworks");
    }

    /**
     * The court's three windmills (SR2 2080, 2159-2160; coordinator round 2: scale 4, 23 across, over the top of a
     * stone tower that rises whole from the cloud sea, its blades never sweeping the tower): each hub cell is left for the hub block in front of a bronze
     * housing, and the disc the blades sweep (the hub's plane and the 0.3 of the next one they reach into) is clear.
     */
    /**
     * Strand court round 4 (user): tower B's door and tower A's side windows are the Sky Shadow doors' bronze grille; the
     * temple's and the gem tower's round doors sit in crest rings d7 before pale stone, the hole behind rounded with
     * stairs; each windmill's crown is a dome closed over the axle's root, the axle leaving it from the side.
     */
    @Test
    void theStrandCourtHasBronzeGrillesCrestDoorsAndDomedMills() {
        var g = layout.strandGrilles();
        int tb = 0, ta = 0;
        for (int[] c : g) {
            assertTrue(c[3] >= 21 && c[3] <= 25, "only the bars' row of the Shadow door picture: " + java.util.Arrays.toString(c));
            Mat m = s.at(c[0], c[1], c[2]);
            assertTrue(m == null || m == Mat.AIR, "a grille cell is left for the grille: " + java.util.Arrays.toString(c) + " " + m);
            if (c[2] == LabyrinthLayout.SC_TOWER_B[1] - 4) tb++; else ta++;
        }
        assertEquals(10, tb, "tower B's arched door: 3 x 3 and its head");
        assertTrue(ta >= 6, "tower A's two side windows: " + ta);
        java.util.Set<String> rings = new java.util.HashSet<>();
        for (int[] r : layout.strandRings()) rings.add(r[0] + "," + r[1] + "," + r[2] + ":" + r[4]);
        int tx = LabyrinthLayout.SC_TEMPLE[0], tz = LabyrinthLayout.SC_TEMPLE[1], F = LabyrinthLayout.SC_F;
        assertTrue(rings.contains(tx + "," + (F + 8) + "," + (tz - 10) + ":7"), "the temple door's crest ring d7: " + rings);
        assertTrue(rings.contains(LabyrinthLayout.SC_GEM[0] + "," + (F + 1) + "," + (LabyrinthLayout.SC_GEM[1] + 5) + ":7"), "the gem door's: " + rings);
        assertNull(s.at(tx, F + 11, tz - 9), "the temple door's hole");
        assertTrue(layout.mechs().stream().anyMatch(m -> m.kind() == MechKind.SUNDIAL_DOOR && m.x() == tx && m.y() == F + 11 && m.z() == tz - 8),
                "its Shadow door, set back where the copper leaf was");
        assertTrue(s.at(tx + 2, F + 13, tz - 9).name().startsWith("PSTAIR_T"), "a top corner of the hole is an upside-down stair");
        assertTrue(s.at(tx - 2, F + 9, tz - 9).name().startsWith("PSTAIR_") && !s.at(tx - 2, F + 9, tz - 9).name().startsWith("PSTAIR_T"),
                "a bottom corner is an upright stair");
        assertEquals(Mat.AMETHYST, s.at(LabyrinthLayout.SC_GEM[0], F + 8, LabyrinthLayout.SC_GEM[1] + 4), "the gem, over the ring");
        assertTrue(layout.mechs().stream().anyMatch(m -> m.kind() == MechKind.SUNDIAL_DOOR && m.x() == LabyrinthLayout.SC_GEM[0]
                && m.y() == F + 4 && m.z() == LabyrinthLayout.SC_GEM[1] + 3), "the gem door's Shadow door, set back in the hole");
        assertNull(s.at(LabyrinthLayout.SC_GEM[0], F + 4, LabyrinthLayout.SC_GEM[1] + 4), "the gem door's hole");
        for (var h : strandHubs()) {
            int k = LabyrinthLayout.SC_MILL_HOUSING + 1;
            int cx = h.x() - k * h.facing().dx, cz = h.z() - k * h.facing().dz;
            assertEquals(Mat.COPPER_ROOF, s.at(cx, h.y() + 2, cz), "the dome closes over the axle's root: " + h);
            int ax = cx + 5 * h.facing().dx, az = cz + 5 * h.facing().dz;
            assertEquals(Mat.BRONZE, s.at(ax, h.y(), az), "the axle leaves the dome's side: " + h);
            assertNull(s.at(ax, h.y() + 1, az), "out of the dome there: " + h);
        }
    }

    /** The Strand court's windmills (scale 4); the Dreamland skyline's turn at {@link LabyrinthLayout#DREAM_MILL_SCALE}. */
    private java.util.List<LabyrinthLayout.WindmillHub> strandHubs() {
        return layout.windmillHubs().stream().filter(h -> h.scale() == LabyrinthLayout.SC_MILL_SCALE).toList();
    }

    @Test
    void theDreamlandSkylineStandsTallWithItsWindmillsClear() {
        int mills = 0;
        assertTrue(layout.dreamGroundColumns() > 10_000, "SR2's ground is laid: " + layout.dreamGroundColumns());
        assertTrue(layout.dreamRockBlocks() > 200_000, "SR2's rock spires stand round the towers: " + layout.dreamRockBlocks());
        System.out.println("Dreamland towers left out (over the Sky landing or a door's bridge): " + layout.dreamTowersLeftOut().stream().map(java.util.Arrays::toString).toList());
        // the ground is SR2's now (dream_ground.bin): every tower stands but the two of SR2's entry that stand where our
        // Sky bridge's landing is
        assertTrue(layout.dreamTowersBuilt().size() >= LabyrinthLayout.DREAM_TOWERS.length - 2,
                 "SR2's towers stand: " + layout.dreamTowersBuilt().size() + " of " + LabyrinthLayout.DREAM_TOWERS.length);
        for (int[] t : layout.dreamTowersBuilt()) {
            assertTrue(t[5] + t[4] + 8 < LabyrinthLayout.HEIGHT, "under the world's top: " + java.util.Arrays.toString(t));
            // from the cloud sea, or (user 2026-12-20: 「上方有建築就加浮島」) from the floating isle it stands on, a few
            // blocks down into the isle's rock
            int foot = LabyrinthLayout.WALL_FOOT;
            for (int[] i : layout.dreamTowerIsles()) if (i[0] == t[0] && i[2] == t[1]) foot = i[1] - 3;
            for (int y = foot; y <= t[5]; y++)
                assertNotNull(s.at(t[0], y, t[1]), "the tower rises whole from the cloud sea or its isle, at y " + y + ": " + java.util.Arrays.toString(t));
            if (t[6] == 1) mills++;
        }
        var hubs = layout.windmillHubs().stream().filter(h -> h.scale() == LabyrinthLayout.DREAM_MILL_SCALE).toList();
        assertEquals(mills, hubs.size(), "one rotor per windmill tower: " + hubs);
        for (var h : hubs) {
            assertNull(s.at(h.x(), h.y(), h.z()), "the hub cell is left for the hub block: " + h);
            assertEquals(Mat.BRONZE, s.at(h.x() - h.facing().dx, h.y(), h.z() - h.facing().dz), "the axle housing behind the hub: " + h);
            int d = (int) Math.ceil(h.reach() + 0.5);
            for (int ahead = 0; ahead <= 1; ahead++)
                for (int a = -d; a <= d; a++) for (int y = -d; y <= d; y++) {
                    if (Math.hypot(a, y) > h.reach() + 0.5 || (ahead == 0 && a == 0 && y == 0)) continue;
                    int x = h.x() + ahead * h.facing().dx + a * h.facing().dz, z = h.z() + ahead * h.facing().dz + a * h.facing().dx;
                    assertNull(s.at(x, h.y() + y, z), "the blades sweep into a block at " + x + "," + (h.y() + y) + "," + z + ": " + h);
                }
        }
    }

    @Test
    void theStrandCourtWindmillsTurnClearOfTheirTowers() {
        var hubs = strandHubs();
        assertEquals(LabyrinthLayout.SC_MILLS.length, hubs.size(), "the court's three windmills: " + hubs);
        for (var h : hubs) {
            assertEquals(4, h.scale(), "scale 4, 23 across: " + h);
            assertNull(s.at(h.x(), h.y(), h.z()), "the hub cell is left for the hub block: " + h);
            assertEquals(Mat.BRONZE, s.at(h.x() - h.facing().dx, h.y(), h.z() - h.facing().dz), "the axle housing behind the hub: " + h);
            int cx = h.x() - (LabyrinthLayout.SC_MILL_HOUSING + 1) * h.facing().dx, cz = h.z() - (LabyrinthLayout.SC_MILL_HOUSING + 1) * h.facing().dz;
            for (int y = LabyrinthLayout.WALL_FOOT; y < h.y(); y++)
                assertNotNull(s.at(cx, y, cz), "the tower rises whole from the cloud sea to the axle, at y " + y + ": " + h);
            assertTrue(h.y() - h.reach() > LabyrinthLayout.SC_MILL_BASE + 1, "the blades turn over the tower's plinth: " + h);
            int d = (int) Math.ceil(h.reach() + 0.5);
            for (int ahead = 0; ahead <= 1; ahead++)
                for (int a = -d; a <= d; a++) for (int y = -d; y <= d; y++) {
                    if (Math.hypot(a, y) > h.reach() + 0.5 || (ahead == 0 && a == 0 && y == 0)) continue;
                    int x = h.x() + ahead * h.facing().dx + a * h.facing().dz, z = h.z() + ahead * h.facing().dz + a * h.facing().dx;
                    assertNull(s.at(x, h.y() + y, z), "the blades sweep into a block at " + x + "," + (h.y() + y) + "," + z + ": " + h);
                }
        }
    }

    /**
     * The court's brass (coordinator round 3, #136): every hoop band sits in an open cell against the tower or column it
     * rings, all three windmill towers and the plaza column have their hoops, and the swirl emblem's ring has its cells
     * left open in front of the wall.
     */
    @Test
    void theStrandCourtBrassHoopsHugTheirWallsAndTheRingHasRoom() {
        var bands = layout.strandBands();
        for (int[] b : bands) {
            assertNull(s.at(b[0], b[1], b[2]), "a band's cell is open: " + java.util.Arrays.toString(b));
            boolean touch = false;
            for (int ax = -1; ax <= 1; ax++) for (int az = -1; az <= 1; az++) {
                Mat m = s.at(b[0] + ax, b[1], b[2] + az);
                touch |= m != null && m.supports();
            }
            assertTrue(touch, "a band touches its wall: " + java.util.Arrays.toString(b));
        }
        for (int[] c : LabyrinthLayout.SC_MILLS)
            assertTrue(bands.stream().filter(b -> Math.abs(b[0] - c[0]) <= 9 && Math.abs(b[2] - c[1]) <= 9).count() >= 5 * 30,
                    "five hoops round the windmill tower at " + c[0] + "," + c[1]);
        assertTrue(bands.stream().filter(b -> Math.abs(b[0] - LabyrinthLayout.SC_PLAZA[0]) <= 6 && Math.abs(b[2] - LabyrinthLayout.SC_PLAZA[1]) <= 6).count() >= 3 * 28,
                "three hoops round the plaza tower");
        assertEquals(3, layout.strandRings().stream().filter(r -> r[0] < -150).count(), "the swirl emblem's ring, then (round 4) the temple's and the gem door's");
        int[] r = layout.strandRings().get(0);
        for (int dz = -2; dz <= 2; dz++) for (int dy = 0; dy < r[4]; dy++)
            assertNull(s.at(r[0], r[1] + dy, r[2] + dz), "the ring's cell is open at dz " + dz + " up " + dy);
        assertNotNull(s.at(r[0] + 1, r[1] + 2, r[2]), "the swirl set in the wall behind it");
    }

    /**
     * The jump route (SR2 2109/2133; coordinator: a 2x2 bounce bloom in the middle of each disc, 4-5 up a step, gaps a
     * bounce clears): each bloom is there on ground with a clear flight over it, each step rises less than the bloom's
     * lift (velocity 1.2, about 8.2 up) leaves room for, and lands within a bounce's reach as measured in game: the
     * bloom throws a player from its near edge, 1.3 short of its middle, and they come down at +4 4.0-4.5 on walking
     * and 5.8 sprinting, so the next disc's near edge is at most 3.8 from the launch and its far edge past 6.8.
     */
    @Test
    void theStrandCourtJumpRouteIsBloomToBloomWithinABounce() {
        int[][] r = LabyrinthLayout.SC_ROUTE;
        assertEquals(r.length - 1, layout.strandBlooms().size(), "a bloom on the island and on every disc");
        double apex = 0, v = 1.2;
        for (int t = 0; t < 60; t++) { apex += Math.max(0, v); v = (v - 0.08) * 0.98; }
        for (int i = 0; i + 1 < r.length; i++) {
            int[] a = r[i], b = r[i + 1];
            for (int q = 0; q < 4; q++) {
                int bx = a[0] - 1 + q % 2, bz = a[1] - 1 + q / 2;
                assertEquals(Mat.BOUNCE, s.at(bx, a[2] + 1, bz), "the bloom on step " + i);
                Mat under = s.at(bx, a[2], bz);
                assertTrue(under != null && under.supports(), "the bloom on step " + i + " stands on " + under);
                for (int y = a[2] + 2; y <= b[2] + 3; y++) assertTrue(pass(s.at(bx, y, bz)), "clear flight up from step " + i + " at y " + y);
            }
            int rise = b[2] - a[2];
            assertTrue(rise >= 4 && rise <= 5 && rise + 2 < apex, "step " + i + " rises " + rise + " (the bloom lifts " + apex + ")");
            double dist = Math.hypot(b[0] - a[0], b[1] - a[1]);
            double rb = i + 1 == r.length - 1 ? LabyrinthLayout.SC_TOP_R : LabyrinthLayout.SC_DISC_R;
            assertTrue(dist - rb + 1.3 <= 3.8 && dist + rb + 1.3 >= 5.8 + 1.0, "step " + i + ": the next disc from " + (dist - rb + 1.3) + " to " + (dist + rb + 1.3) + " from the launch");
            if (i > 0) assertTrue(dist - rb - LabyrinthLayout.SC_DISC_R <= 4.0, "the gap after disc " + i + " is over 4");
            Mat top = s.at(b[0], b[2], b[1]);
            assertTrue(top != null && top.supports() && standable(b[0], b[2] + 1, b[1], false) || i + 1 < r.length - 1,
                    "the top is ground with room to stand: " + top);
        }
    }

    // ------------------------------------------------------------------ nothing floats

    /**
     * #77's grounded scan, adapted to a place where everything floats on purpose: within each module's window (plus a
     * margin), every block must belong to a connected piece of at least 40 blocks or touch the window edge. Small
     * loose groups are debris hanging in the air (a lamp past its post, a leaf puff off its island).
     */
    @Test
    void nothingHangsLooseInTheAir() {
        List<String> bad = new ArrayList<>();
        int checked = 0;
        for (Module m : layout.modules()) {
            int pad = 4;
            int x0 = m.x0() - pad, x1 = m.x1() + pad, z0 = m.z0() - pad, z1 = m.z1() + pad, y0 = Math.max(0, m.y0() - 18), y1 = Math.min(LabyrinthLayout.HEIGHT - 1, m.y1() + 18);
            int w = x1 - x0 + 1, d = z1 - z0 + 1, h = y1 - y0 + 1;
            BitSet filled = new BitSet(w * d * h), seen = new BitSet(w * d * h);
            for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) for (int x = x0; x <= x1; x++) {
                Mat mat = s.at(x, y, z);
                if (mat == null || mat == Mat.CLOUD || mat == Mat.AIR) continue;
                filled.set(((y - y0) * d + (z - z0)) * w + (x - x0));
            }
            ArrayDeque<Integer> q = new ArrayDeque<>();
            for (int i = filled.nextSetBit(0); i >= 0; i = filled.nextSetBit(i + 1)) {
                if (seen.get(i)) continue;
                int size = 0;
                boolean edge = false;
                Map<String, Integer> mats = new TreeMap<>();
                q.add(i);
                seen.set(i);
                while (!q.isEmpty()) {
                    int c = q.poll();
                    size++;
                    int cx = c % w, cz = (c / w) % d, cy = c / (w * d);
                    if (cx == 0 || cz == 0 || cy == 0 || cx == w - 1 || cz == d - 1 || cy == h - 1) edge = true;
                    if (mats.size() < 6) mats.merge(s.at(x0 + cx, y0 + cy, z0 + cz).name(), 1, Integer::sum);
                    int[] nb = {cx > 0 ? c - 1 : -1, cx < w - 1 ? c + 1 : -1, cz > 0 ? c - w : -1, cz < d - 1 ? c + w : -1,
                            cy > 0 ? c - w * d : -1, cy < h - 1 ? c + w * d : -1};
                    for (int n : nb) if (n >= 0 && filled.get(n) && !seen.get(n)) { seen.set(n); q.add(n); }
                }
                checked++;
                if (!edge && size < 40 && bad.size() < 15)
                    bad.add(m.name() + " @" + (x0 + i % w) + "," + (y0 + i / (w * d)) + "," + (z0 + (i / w) % d) + " size " + size + " " + mats);
            }
        }
        System.out.println("[labyrinth] grounded scan: " + checked + " connected pieces checked, " + bad.size() + " loose");
        assertTrue(bad.isEmpty(), "loose blocks: " + bad);
    }

    /** A plant, tuft or carpet: things that must stand on, hang from or float on something. */
    static boolean floraLike(Mat m) {
        return m != null && (m.plant() || m == Mat.MOSS_CARPET || m == Mat.SHORT_GRASS || m == Mat.FERN || m == Mat.PETALS
                || m == Mat.AMETHYST_CLUSTER) && m != Mat.WARP_LIGHT;
    }

    /** Why a plant at (x, y, z) stays put, or null if it floats. */
    static String heldBy(int x, int y, int z, Mat m) {
        Mat below = s.at(x, y - 1, z), above = s.at(x, y + 1, z);
        String n = m.name();
        if (n.startsWith("VINE_")) {
            Dir d = Dir.valueOf(switch (n.charAt(5)) { case 'N' -> "NORTH"; case 'E' -> "EAST"; case 'S' -> "SOUTH"; default -> "WEST"; });
            Mat wall = s.at(x + d.dx, y, z + d.dz);
            if (wall != null && wall.supports() && !floraLike(wall)) return "wall";
            return above == m ? "vine above" : null;
        }
        if (n.startsWith("SHELF_FUNGUS_")) {   // the Waterworks' wall-hung fungus (#121): a full block behind it
            Dir d = Dir.valueOf(switch (n.charAt(n.length() - 1)) { case 'N' -> "NORTH"; case 'E' -> "EAST"; case 'S' -> "SOUTH"; default -> "WEST"; });
            Mat wall = s.at(x + d.dx, y, z + d.dz);
            return wall != null && wall.stopsBeam() ? "wall" : null;
        }
        if (m == Mat.KELP || m == Mat.KELP_TIP)   // hanging kelp (#124): under a full block or more of itself
            return above == Mat.KELP || above != null && above.stopsBeam() ? "hangs" : null;
        if (m == Mat.WISTERIA || m == Mat.WISTERIA_TOP || m == Mat.GLOW_C || m == Mat.GLOW_VINE)
            return above != null && (above.supports() || above == Mat.WISTERIA_TOP || above == Mat.WISTERIA || above == Mat.GLOW_VINE) ? "hangs" : null;
        if (n.startsWith("LILY_") || n.startsWith("GLILY_"))
            // coral and anemones stand waterlogged in the pool, so a pad over one still floats on water
            return below == Mat.WATER || below == Mat.CORAL_PINK || below == Mat.CORAL_FAN_PINK || below == Mat.ANEMONE ? "water" : null;
        if (below != null && below.supports() && !floraLike(below)) return "ground";
        if (m == Mat.FALL_WATER || m == Mat.FALL_LAVA) return "fall";
        return null;
    }

    /**
     * #103 (user: 「請你讓各區的蘚苔方塊上面可以稍微放一些植物 然後在大區一點」): the moss zones keep at least a sixth of
     * their open moss tops planted, every plant on moss stands on a whole moss block with open air over it, and the
     * Waterworks' and the Terrarium's moss (blocks and carpets) covers well over a thousand cells (it was 1142 before).
     */
    @Test
    void mossCarriesPlants() {
        Map<LabyrinthZone, int[]> c = new EnumMap<>(LabyrinthZone.class);
        Set<Long> done = new HashSet<>();
        List<String> bad = new ArrayList<>();
        for (Module m : layout.modules()) {
            if (m.zone() == LabyrinthZone.SKY) continue;
            for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++)
                for (int y = Math.max(2, m.y0()); y <= Math.min(LabyrinthLayout.HEIGHT - 4, m.y1()); y++) {
                    Mat a = s.at(x, y, z);
                    if (a != Mat.MOSS && a != Mat.MOSS_CARPET || !done.add(((long) x << 40) ^ ((long) z << 16) ^ y)) continue;
                    LabyrinthZone zn = LabyrinthZone.at(x, z);
                    if (zn == LabyrinthZone.SKY) continue;
                    int[] v = c.computeIfAbsent(zn, k -> new int[3]);
                    Mat up = s.at(x, y + 1, z);
                    if (a == Mat.MOSS_CARPET) { v[0]++; continue; }
                    if (up != null && up.supports()) continue;
                    v[0]++;
                    v[1]++;
                    if (up == null) continue;
                    v[2]++;
                    Mat over = s.at(x, y + 2, z);
                    if (over != null && over.supports() && bad.size() < 10) bad.add(zn + " " + up + " at " + x + "," + (y + 1) + "," + z + " under " + over);
                }
        }
        c.forEach((zn, v) -> System.out.println("[LabMoss] " + zn + " moss " + v[0] + ", open moss tops " + v[1] + ", planted " + v[2]));
        assertTrue(bad.isEmpty(), "plants on moss with no air over them: " + bad);
        for (LabyrinthZone zn : new LabyrinthZone[]{LabyrinthZone.WATER, LabyrinthZone.TERRARIUM}) {
            int[] v = c.get(zn);
            assertNotNull(v, zn + " has no moss");
            assertTrue(v[2] * 100 >= v[1] * 15, zn + ": only " + v[2] + " of " + v[1] + " open moss tops carry a plant");
        }
        // the Terrarium's moss (723 cells before) grows at the beds and wall feet but stays out of the plaza
        // (terrariumAndCoreCentresClean); the Waterworks' keeps only its dry moss (waterworksMossStaysDry)
        assertTrue(c.get(LabyrinthZone.TERRARIUM)[0] >= 750, "the moss did not grow");
    }

    /** Runs {@code cell} once over every cell of every module's box (2 around) in {@code zone}. */
    private static void eachCell(LabyrinthZone zone, java.util.function.Consumer<int[]> cell) {
        // a bit per cell of the zone's box (Dream Land's SR2 ground boxes are too big for a set of longs)
        int d = zone.z1 - zone.z0 + 1, H = LabyrinthLayout.HEIGHT;
        java.util.BitSet done = new java.util.BitSet((zone.x1 - zone.x0 + 1) * d * H);
        Set<Long> outside = new HashSet<>();
        for (Module m : layout.modules())
            for (int x = m.x0() - 2; x <= m.x1() + 2; x++) for (int z = m.z0() - 2; z <= m.z1() + 2; z++) {
                if (LabyrinthZone.at(x, z) != zone) continue;
                boolean in = x >= zone.x0 && x <= zone.x1 && z >= zone.z0 && z <= zone.z1;
                for (int y = Math.max(1, m.y0() - 2); y <= Math.min(LabyrinthLayout.HEIGHT - 3, m.y1() + 2); y++) {
                    int i = ((x - zone.x0) * d + (z - zone.z0)) * H + y;
                    boolean fresh = in ? !done.get(i) : outside.add(((long) x << 40) ^ ((long) z << 16) ^ y);
                    if (!fresh) continue;
                    if (in) done.set(i);
                    cell.accept(new int[]{x, y, z});
                }
            }
    }

    /** [LabGreen] SR2 footage review: the Lava Depths show no green at all (no moss, grass, ferns, leaves, vines). */
    @Test
    void lavaHasNoGreen() {
        Map<Mat, Integer> green = new TreeMap<>();
        eachCell(LabyrinthZone.LAVA, c -> {
            Mat m = s.at(c[0], c[1], c[2]);
            if (m != null && LabyrinthLayout.lavaForbidden(m)) green.merge(m, 1, Integer::sum);
        });
        System.out.println("[LabGreen] LAVA " + green);
        assertTrue(green.isEmpty(), "green in the Lava Depths: " + green);
    }

    /** [LabWetMoss] SR2 footage review: the Waterworks' lilac moss grows only on dry ground, never by water or the tubes. */
    @Test
    void waterworksMossStaysDry() {
        int[] n = new int[2];
        List<String> wet = new ArrayList<>();
        eachCell(LabyrinthZone.WATER, c -> {
            Mat m = s.at(c[0], c[1], c[2]);
            if (m != Mat.MOSS && m != Mat.MOSS_CARPET) return;
            if (LabyrinthLayout.nearWater(s, c[0], c[1], c[2])) { n[0]++; if (wet.size() < 8) wet.add(m + " " + c[0] + "," + c[1] + "," + c[2]); }
            else n[1]++;
        });
        System.out.println("[LabWetMoss] WATER wet " + n[0] + ", dry " + n[1]);
        assertEquals(0, n[0], "moss by the water: " + wet);
        assertTrue(n[1] >= 300, "the dry moss went too: " + n[1]);
    }

    /** [LabCurb] SR2 footage review: Dream Land's grass beds end at a stone curb; no tuft or flower on a path. */
    @Test
    void dreamPathsHaveCurbs() {
        int[] n = new int[2];
        List<String> bad = new ArrayList<>();
        eachCell(LabyrinthZone.DREAM, c -> {
            int x = c[0], y = c[1], z = c[2];
            Mat m = s.at(x, y, z), up = s.at(x, y + 1, z);
            if (LabyrinthLayout.paving(m) && up != null && LabyrinthLayout.bedPlant(up)) { n[0]++; if (bad.size() < 8) bad.add(up + " on path " + x + "," + y + "," + z); }
            if (m != Mat.RAINBOW_GRASS || up != null && up.supports()) return;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                Mat b = s.at(x + d[0], y, z + d[1]), b1 = s.at(x + d[0], y + 1, z + d[1]), b2 = s.at(x + d[0], y + 2, z + d[1]);
                if (LabyrinthLayout.pathStone(b) && (b1 == null || !b1.supports()) && b2 == null) {
                    n[1]++; if (bad.size() < 8) bad.add("grass meets path at " + x + "," + y + "," + z); break;
                }
            }
        });
        System.out.println("[LabCurb] DREAM plants on paths " + n[0] + ", grass without a curb " + n[1]);
        assertEquals(0, n[0] + n[1], String.valueOf(bad));
    }

    /** [LabClean] SR2 footage review: the Terrarium's plaza and the Core's aisle are clean paving (plants in planters). */
    @Test
    void terrariumAndCoreCentresClean() {
        for (LabyrinthZone zn : new LabyrinthZone[]{LabyrinthZone.TERRARIUM, LabyrinthZone.CORE}) {
            int[] n = new int[2];
            List<String> bad = new ArrayList<>();
            eachCell(zn, c -> {
                int x = c[0], y = c[1], z = c[2];
                if (!LabyrinthLayout.openPaving(s, x, y, z)) return;
                n[1]++;
                Mat up = s.at(x, y + 1, z);
                if (up == null || !(up.plant() || LabyrinthLayout.bedPlant(up) || up == Mat.MOSS_CARPET)) return;
                if (zn == LabyrinthZone.TERRARIUM && LabyrinthLayout.wallFoot(s, x, y, z)) return;
                n[0]++;
                if (bad.size() < 8) bad.add(up + " at " + x + "," + (y + 1) + "," + z);
            });
            System.out.println("[LabClean] " + zn + " plants on open paving " + n[0] + " of " + n[1]);
            assertEquals(0, n[0], zn + ": " + bad);
        }
    }

    /** [LabFloat]: no plant in any zone hangs in the air (round 8 audit target: 0 per zone). */
    @Test
    void noPlantFloats() {
        Map<LabyrinthZone, Integer> floating = new EnumMap<>(LabyrinthZone.class), plants = new EnumMap<>(LabyrinthZone.class);
        List<String> examples = new ArrayList<>();
        Set<Long> done = new HashSet<>();
        for (Module md : layout.modules()) {
            for (int x = md.x0() - 2; x <= md.x1() + 2; x++) for (int z = md.z0() - 2; z <= md.z1() + 2; z++)
                for (int y = Math.max(1, md.y0()); y <= Math.min(LabyrinthLayout.HEIGHT - 2, md.y1() + 2); y++) {
                    Mat m = s.at(x, y, z);
                    if (!floraLike(m) || !done.add(key(x, y, z))) continue;
                    LabyrinthZone zn = LabyrinthZone.at(x, z);
                    plants.merge(zn, 1, Integer::sum);
                    if (heldBy(x, y, z, m) != null) continue;
                    floating.merge(zn, 1, Integer::sum);
                    if (examples.size() < 20) examples.add(zn + " " + m + " @" + x + "," + y + "," + z + " below " + s.at(x, y - 1, z));
                }
        }
        for (LabyrinthZone zn : LabyrinthZone.values())
            System.out.println("[LabFloat] " + zn + " " + floating.getOrDefault(zn, 0) + " of " + plants.getOrDefault(zn, 0) + " plants");
        examples.forEach(e -> System.out.println("[LabFloat] e.g. " + e));
        for (LabyrinthZone zn : LabyrinthZone.values()) {
            assertEquals(0, floating.getOrDefault(zn, 0), "[LabFloat] floating plants in " + zn + ": " + examples);
        }
    }

    // ------------------------------------------------------------------ vegetation (a little, spec 4.1-4.5)

    @Test
    void eachZoneGrowsAndTheCoreWaysInArePlanted() {
        Map<LabyrinthZone, Map<Mat, Integer>> found = new java.util.EnumMap<>(LabyrinthZone.class);
        Map<LabyrinthZone, Integer> stone = new java.util.EnumMap<>(LabyrinthZone.class);
        Map<Mat, int[]> example = new java.util.EnumMap<>(Mat.class);
        for (Module m : layout.modules()) {
            if (m.kind().equals("gate")) continue;
            for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) for (int y = m.y0(); y <= m.y1(); y++) {
                Mat mat = s.at(x, y, z);
                if (mat == null) continue;
                if (mat == Mat.PALE || mat == Mat.BRICK || mat == Mat.PAVE || mat == Mat.PAVE_ALT || mat == Mat.CAVE_ROCK || mat == Mat.CAVE_ROCK_LIGHT || mat == Mat.WARP_STONE) {   // warp gates are brick too
                    // exposed stone faces only, as the eye sees them
                    if (s.at(x, y + 1, z) == null) stone.merge(m.zone(), 1, Integer::sum);
                    continue;
                }
                boolean veg = (mat.plant() && mat != Mat.GLOW_F && mat != Mat.GLOW_C && mat != Mat.WARP_LIGHT) || mat == Mat.MOSS_CARPET || mat == Mat.BLACK_CRYSTAL || mat == Mat.CYPRESS;
                if (!veg) continue;
                found.computeIfAbsent(m.zone(), k -> new java.util.EnumMap<>(Mat.class)).merge(mat, 1, Integer::sum);
                example.putIfAbsent(mat, new int[]{x, y, z});
            }
        }
        System.out.println("[labyrinth] vegetation " + found + " exposed stone " + stone);
        for (var e : example.entrySet()) System.out.println("[labyrinth] e.g. " + e.getKey() + " at " + java.util.Arrays.toString(e.getValue()));
        // the Core hall is no module: its ways in are scanned on the hall's floor (#93 round 8), the arena itself stays clear
        Map<Mat, Integer> core = new java.util.EnumMap<>(Mat.class);
        int arena = 0, y = LabyrinthLayout.CORE_FLOOR + 1;
        for (int x = LabyrinthLayout.CX - 35; x <= LabyrinthLayout.CX + 35; x++) for (int z = LabyrinthLayout.CZ - 35; z <= LabyrinthLayout.CZ + 35; z++) {
            Mat mat = s.at(x, y, z);
            if (mat == null || !(mat.plant() || mat == Mat.MOSS_CARPET)) continue;
            if (Math.hypot(x - LabyrinthLayout.CX, z - LabyrinthLayout.CZ) < 12) arena++;
            else core.merge(mat, 1, Integer::sum);
        }
        System.out.println("[labyrinth] core garden " + core + " in the arena " + arena);
        assertTrue(core.size() >= 4 && core.values().stream().mapToInt(Integer::intValue).sum() >= 150, "the Core's ways in are planted (#93 round 8): " + core);
        assertEquals(0, arena, "the Core's arena floor stays clear for the fight");
        assertTrue(found.get(LabyrinthZone.LAVA).containsKey(Mat.FLAME_GRASS), "flame grass by the lava");
        assertFalse(found.values().stream().anyMatch(m -> m.containsKey(Mat.BLACK_CRYSTAL)), "no tinted-glass black crystals (#93)");
        assertTrue(found.get(LabyrinthZone.WATER).containsKey(Mat.CORAL_PINK) && found.get(LabyrinthZone.WATER).containsKey(Mat.GLILY_0),
                "coral and 3x3 giant lily pads in the Waterworks");
        assertTrue(found.get(LabyrinthZone.LAVA).containsKey(Mat.POTTED_LAVA), "a few potted lava plants by the lava");
        assertTrue(found.get(LabyrinthZone.SKY).containsKey(Mat.CYPRESS), "a cypress on the big Sky island");
        assertTrue(found.get(LabyrinthZone.DREAM).keySet().stream().anyMatch(k -> k.name().startsWith("VINE")), "wisteria in Dream Land");
        assertTrue(found.get(LabyrinthZone.TERRARIUM).containsKey(Mat.BLUE_FLOWER), "blue flowers in the Terrarium");
        // filled in but never overgrown (#91 follow-up: the user asked for the bare patches filled): no zone's plants
        // outnumber 45% of its exposed stone (was a quarter)
        for (var e : found.entrySet()) {
            // the garden (at least 40% planted, #93 round 8) and Dream Land (round 9: "lusher, not repeated") may be dense
            if (e.getKey() == LabyrinthZone.TERRARIUM || e.getKey() == LabyrinthZone.DREAM) continue;
            int plants = e.getValue().values().stream().mapToInt(Integer::intValue).sum();
            assertTrue(plants < 0.45 * stone.getOrDefault(e.getKey(), 1), e.getKey() + " is overgrown: " + plants + " plants on " + stone.get(e.getKey()));
        }
    }

    // ------------------------------------------------------------------ the Prisma Core, moved north

    @Test
    void coreHallIsFortyEightAcrossAndAboutFiftyHigh() {
        int cx = LabyrinthLayout.CX, cz = LabyrinthLayout.CZ;
        int top = 60;
        while (s.at(cx, top, cz) == null || s.at(cx, top, cz) == Mat.CHAIN || s.at(cx, top, cz) == Mat.LIGHT && top < 95
                || s.at(cx, top, cz) == Mat.BRICK && top < 95
                || s.at(cx, top, cz) == Mat.LIGHT_GREEN && top < 95) top++;   // the hanging lamp and its collar
        assertTrue(top >= 108 && top <= 112, "core crown should be ~Y109, was " + top);
        for (int[] d : new int[][]{{1, 0}, {0, 1}, {-1, 0}, {0, -1}}) {
            int r = 1;   // from the green beam's edge (round 10: a 3-wide column at the centre)
            while (s.at(cx + d[0] * (r + 1), 76, cz + d[1] * (r + 1)) == null) r++;
            assertTrue(r >= 22 && r <= 24, "core inner radius along " + d[0] + "," + d[1] + " was " + r);
        }
        for (int dx = -7; dx <= 7; dx++) for (int dz = -7; dz <= 7; dz++) {
            assertTrue(s.at(cx + dx, 59, cz + dz) != null && s.at(cx + dx, 59, cz + dz).stopsBeam(), "arena floor hole at " + dx + "," + dz);
            assertNull(s.at(cx + dx, 60, cz + dz), "arena clutter at " + dx + "," + dz);
        }
    }

    @Test
    void fiveHarmonizersStandInNichesWithRoomForTwoTallModels() {
        Set<String> colors = new HashSet<>();
        int cx = LabyrinthLayout.CX, cz = LabyrinthLayout.CZ;
        for (Mech m : layout.mechs()) {
            if (m.kind() != MechKind.HARMONIZER) continue;
            colors.add(m.id());
            assertEquals(Mat.PALE, s.at(m.x(), m.y() - 1, m.z()), "Harmonizer pedestal");
            for (int dy = 0; dy <= 3; dy++) assertNull(s.at(m.x(), m.y() + dy, m.z()), "Harmonizer needs headroom");
            assertTrue(reached(reachLava, new int[]{m.x() + Integer.signum(cx - m.x()), 60, m.z() + Integer.signum(cz - m.z())})
                    || reached(reachLava, new int[]{m.x() + 2 * Integer.signum(cx - m.x()), 60, m.z() + 2 * Integer.signum(cz - m.z())}),
                    "cannot walk up to the " + m.id() + " Harmonizer");
        }
        assertEquals(Set.of("gold", "blue", "red", "violet", "emerald"), colors);
        assertEquals(1, layout.mechs().stream().filter(m -> m.kind() == MechKind.CONSOLE).count());
    }

    // ------------------------------------------------------------------ puzzles

    @Test
    void beamPuzzlesAreUnsolvedAtFirstAndSolvableByTurningTheProjectors() {
        Map<String, List<Mech>> byGate = new HashMap<>();
        for (Mech m : layout.mechs()) {
            if (m.id().isEmpty()) continue;   // decoration: no gate, no puzzle
            if (m.id().equals(LabyrinthLayout.SKY_WHEEL_GATE)) continue;   // L6's deck chain: its own test (wheel door, beam up)
            if (m.kind() == MechKind.LIGHT_SOURCE || m.kind() == MechKind.PROJECTOR || m.kind() == MechKind.ORB)
                byGate.computeIfAbsent(m.id(), k -> new ArrayList<>()).add(m);
        }
        assertEquals(Set.of(LabyrinthLayout.SKY_BEAM_GATE, LabyrinthLayout.TERRARIUM_BEAM_GATE, LabyrinthLayout.DREAM_NORTH_GATE, LabyrinthLayout.DREAM_WEST_GATE),
                byGate.keySet());
        Map<String, Integer> projectors = Map.of(LabyrinthLayout.SKY_BEAM_GATE, 2, LabyrinthLayout.TERRARIUM_BEAM_GATE, 3,
                LabyrinthLayout.DREAM_NORTH_GATE, 4, LabyrinthLayout.DREAM_WEST_GATE, 4);
        for (var e : byGate.entrySet()) {
            List<Mech> ms = e.getValue();
            assertEquals(projectors.get(e.getKey()), (int) ms.stream().filter(m -> m.kind() == MechKind.PROJECTOR).count(), e.getKey() + " projectors (spec 3)");
            assertEquals(1, layout.mechs().stream().filter(m -> m.kind() == MechKind.PLORT_DOOR && m.id().equals(e.getKey())).count(), "one 3 x 3 door for " + e.getKey());
            assertFalse(trace(ms, false), e.getKey() + " must not start solved");
            assertTrue(trace(ms, true), e.getKey() + " beam cannot reach its orb when solved");
            for (Mech m : ms) {
                assertTrue(s.at(m.x(), m.y() - 1, m.z()) != null && s.at(m.x(), m.y() - 1, m.z()).supports(), "beam device needs a floor " + m);
                for (int dy = 0; dy <= 2; dy++) assertNull(s.at(m.x(), m.y() + dy, m.z()), "beam device needs room for its 2-tall model " + m);
            }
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
    void statueDoorsAskForTheSpecsSpecies() {
        Map<String, List<String>> want = Map.of(
                LabyrinthLayout.LAVA_STATUE_GATE, List.of("boom", "rock", "rock", "rock"),
                LabyrinthLayout.WATER_STATUE_GATE, List.of("angler", "puddle", "tabby"));
        for (var e : want.entrySet()) {
            List<Mech> st = layout.mechs().stream().filter(m -> m.kind() == MechKind.PLORT_STATUE && m.id().equals(e.getKey())).toList();
            assertEquals(e.getValue(), st.stream().map(m -> m.data().split("\\|")[0]).sorted().toList(), e.getKey());
            Set<String> parts = new HashSet<>();
            for (Mech m : st) {
                String[] d = m.data().split("\\|");
                parts.add(d[1]);
                assertEquals(st.size(), d[2].split(",").length, "every statue lists all its door's parts");
                assertNotNull(s.at(m.x(), m.y() - 1, m.z()), "statue pedestal");
                assertNull(s.at(m.x(), m.y(), m.z()), "statue cell is free for the block");
                assertTrue(reached(reachLava, new int[]{m.x() + m.facing().dx, m.y() - 1, m.z() + m.facing().dz})
                        || reached(reachLava, new int[]{m.x() + 2 * m.facing().dx, m.y() - 1, m.z() + 2 * m.facing().dz}), "cannot walk up to statue " + m);
            }
            assertEquals(st.size(), parts.size(), "part ids are unique per door");
            assertEquals(1, layout.mechs().stream().filter(m -> m.kind() == MechKind.PLORT_DOOR && m.id().equals(e.getKey())).count());
        }
        List<Mech> sundial = layout.mechs().stream().filter(m -> m.kind() == MechKind.SUNDIAL_DOOR).toList();
        assertTrue(sundial.size() >= 13, "shadow door cells: " + sundial.size());
        for (Mech m : sundial) {
            assertTrue(m.id().equals(LabyrinthLayout.DREAM_SUNDIAL) || LabyrinthLayout.SKY_SUNDIALS.contains(m.id())
                    || LabyrinthLayout.STRAND_SUNDIALS.contains(m.id())
                    || LabyrinthLayout.SHADOW_VAULTS.stream().anyMatch(v -> v.gate().equals(m.id())), "shadow door " + m.id());
            assertTrue(m.count() >= 10 && m.count() <= 60, "a shadow door costs 10-60 plorts (spec 3)");
            assertNull(s.at(m.x(), m.y(), m.z()), "doorway block sits in terrain " + m);
        }
    }

    @Test
    void vaultDoorwaysAreFilledByTheirMechanism() {
        Map<RoomKind, MechKind> fill = new EnumMap<>(RoomKind.class);
        fill.put(RoomKind.UNSTABLE_VAULT, MechKind.UNSTABLE_WALL);
        fill.put(RoomKind.GATE_VAULT, MechKind.STABILIZING_GATE);
        for (Room r : layout.rooms()) {
            MechKind k = fill.get(r.kind());
            if (k == null) continue;
            long n = layout.mechs().stream().filter(m -> m.kind() == k).count();
            assertTrue(n >= 13 && n <= 64, r.kind() + " doorway blocks: " + n);
            for (Mech m : layout.mechs()) if (m.kind() == k) assertNull(s.at(m.x(), m.y(), m.z()), "doorway block sits in terrain");
        }
        assertTrue(layout.mechs().stream().filter(m -> m.kind() == MechKind.TREASURE_POD).count() >= 12);
    }

    // ------------------------------------------------------------------ cloud sea, sky colours, arch gates

    /**
     * Round 9 (user: 不可能天空牆面或是拱門還在用舊的材質): everything the Impossible Sky places is either one of its
     * stone Mats (each mapped to the Sky's own stone by the generator, checked by the sky_walls_use_sky_stone
     * GameTest) or plainly not wall or arch stone; no calcite or quartz is left in its walls and arches.
     */
    /**
     * P0 rolled out (the user approved the Twin plaza prototype): discs up and down terrace stairs off the main bridges,
     * curved ruin walls round the plaza and the Shadow vault, and from the Twin island the view south runs out over
     * the clouds: its ruin wall there is broken down below the floor, two broken pillars framing the entry.
     */
    @Test
    void theSkyIsLayeredAndTheTwinIslandLooksOutSouth() {
        int up = 0, down = 0, ruins = 0;
        for (Module m : layout.modules()) {
            if (m.name().startsWith("sky_layer_disc_") && !m.name().endsWith("_stair")) {
                int top = m.y1() - 4;
                if (top > 85) up++; else down++;
            }
            if (m.name().startsWith("sky_plaza_ruin_") || m.name().startsWith("sky_vault_ruin_")) ruins++;
        }
        assertTrue(up >= 2 && down >= 2, "discs up " + up + " down " + down);
        assertTrue(ruins >= 2, "ruin walls round the plaza and the vault: " + ruins);
        int tx = LabyrinthLayout.TWIN_PAD[0], tz = LabyrinthLayout.TWIN_PAD[2], F = 80;
        int hi = 0, frame = 0;
        for (int a = 70; a <= 110; a++) for (double r = 24; r <= 28; r += 0.5) {   // the gap, past its 5-degree shoulders
            int x = tx + (int) Math.floor(Math.cos(Math.toRadians(a)) * r), z = tz + (int) Math.floor(Math.sin(Math.toRadians(a)) * r);
            if (Math.abs(x - tx) <= 4) continue;   // the stair down crosses it there
            for (int y = 110; y > F - 12; y--) {
                Mat m = s.at(x, y, z);
                if (m != null && m != Mat.AIR && m != Mat.CLOUD && !floraLike(m)) { hi = Math.max(hi, y); break; }
            }
        }
        assertTrue(hi <= F - 2, "the Twin's ruin wall stands to y" + hi + " south of the island");
        for (int x = tx - 9; x <= tx + 9; x++) for (int z = tz + 14; z <= tz + 19; z++)
            if (s.at(x, F + 5, z) != null && s.at(x, F + 5, z).supports() && s.at(x, F + 4, z) != null && s.at(x, F + 4, z).supports()) frame++;
        assertTrue(frame >= 2, "no broken pillars framing the Twin island's south entry");
        // round 2: and past them the ring wall is breached below the island's floor, so the view runs out
        int wallHi = 0;
        for (int x = tx - 20; x <= tx + 20; x++) for (int z = LabyrinthLayout.WALL_S - 3; z <= LabyrinthLayout.WALL_S + 3; z++)
            for (int y = LabyrinthLayout.WALL_TOP + 2; y > 40; y--) {
                Mat m = s.at(x, y, z);
                if (m != null && m != Mat.AIR && m != Mat.CLOUD && !floraLike(m)) { wallHi = Math.max(wallHi, y); break; }
            }
        assertTrue(wallHi <= F - 6, "the ring wall south of the Twin island stands to y" + wallHi);
    }

    /**
     * Round 10 (SR2 footage review): pierced balustrades along the Sky's big stairs and round its islands, two or three
     * small stones drifting off the island rims, and the walkways' centres mostly clean paving (at least 60%).
     */
    @Test
    void theSkyHasPiercedBalustradesDriftingStonesAndCleanWalkways() {
        int posts = 0, arches = 0;
        for (int z = -12; z <= 52; z++) for (int x = -32; x <= 32; x++) {
            if (s.at(x, 81, z) == Mat.PALE) posts++;
            Mat m = s.at(x, 82, z);
            if (m != null && m.name().startsWith("PSTAIR_T") && (s.at(x, 81, z) == null || s.at(x, 81, z) == Mat.AIR)) arches++;
        }
        assertTrue(posts >= 60 && arches >= 30, "the plaza's balustrade: " + posts + " posts, " + arches + " arches");
        int stairArches = 0;
        for (LabyrinthLayout.SkyRun r : layout.skyRuns) for (int u = 1; u < r.len(); u++) {
            if (!LabyrinthLayout.runStair(u, r.len(), r.f0(), r.f1())) continue;
            int H = LabyrinthLayout.runFloor(u, r.len(), r.f0(), r.f1());
            for (int v : new int[]{-4, 4}) {
                Mat m = s.at(r.f().x(u, v), H + 2, r.f().z(u, v));
                if (m != null && m.name().startsWith("PSTAIR_T")) stairArches++;
            }
            for (int v = -3; v <= 3; v++) {   // nothing stands on the climb itself
                Mat m = s.at(r.f().x(u, v), H + 1, r.f().z(u, v));
                assertTrue(m == null || m == Mat.AIR || floraLike(m), r.name() + " u " + u + " v " + v + " blocked by " + m);
            }
        }
        assertTrue(stairArches >= 20, "pierced arches along the big stairs: " + stairArches);
        assertTrue(layout.skyDebris().size() >= 2 && layout.skyDebris().size() <= 3, "drifting stones: " + layout.skyDebris().size());
        for (int[] d : layout.skyDebris()) assertTrue(d[1] < d[3] - 1, "a drifting stone rises to the deck at " + d[0] + "," + d[2]);
        int tot = 0, clean = 0;
        for (LabyrinthLayout.SkyRun r : layout.skyRuns) for (int u = 1; u < r.len(); u++) for (int v = -1; v <= 1; v++) {
            int x = r.f().x(u, v), z = r.f().z(u, v);
            if (x < LabyrinthLayout.WALL_W + 8 || x > LabyrinthLayout.WALL_E - 8 || z < LabyrinthLayout.WALL_N + 8 || z > LabyrinthLayout.WALL_S - 8) continue;
            int H = LabyrinthLayout.runFloor(u, r.len(), r.f0(), r.f1());
            Mat m = s.at(x, H, z), up = s.at(x, H + 1, z);
            if (m == null) continue;
            tot++;
            if (m.name().startsWith("PAVE") && (up == null || up == Mat.AIR)) clean++;
        }
        System.out.println("[labyrinth] Sky walkway centres: " + clean + "/" + tot + " clean paving");
        assertTrue(clean >= tot * 0.6, "Sky walkway centres clean paving " + clean + "/" + tot);
    }

    @Test
    void theSkyBuildsOnlyInItsOwnStone() {
        java.util.Set<Mat> stray = new java.util.TreeSet<>(), seen = new java.util.TreeSet<>();
        for (int x = -280; x <= 300; x += 2) for (int z = -280; z <= 300; z += 2) {
            if (LabyrinthZone.at(x, z) != LabyrinthZone.SKY) continue;
            for (int y = 26; y < 160; y++) {
                Mat m = s.at(x, y, z);
                if (m == null) continue;
                seen.add(m);
                if (!LabyrinthLayout.skyStone(m) && !LabyrinthLayout.skyNotStone(m)) stray.add(m);
            }
        }
        assertTrue(stray.isEmpty(), "Sky blocks neither its stone nor plainly something else: " + stray);
        assertTrue(seen.contains(Mat.PATH_STONE) && seen.contains(Mat.ASHLAR) && seen.contains(Mat.KEYSTONE), "the sample missed the Sky's walls: " + seen);
    }

    @Test
    void theCloudSeaLiesBetweenY26And30AndNeverCatchesAFall() {
        for (int x = -480; x <= 440; x += 37) for (int z = -350; z <= 480; z += 41) {
            for (int y = 0; y < 34; y++) {
                Mat m = s.at(x, y, z);
                if (m == Mat.CLOUD) {
                    // round 9: the sea itself Y26-30 with puffy mounds over it to Y35 (clouds never catch a fall)
                    assertTrue(y >= 26 && y <= LabyrinthLayout.CLOUD_MOUND_MAX, "cloud outside Y26-35 at " + y);
                    continue;
                }
                if (Math.hypot(x - LabyrinthLayout.CX, z - LabyrinthLayout.CZ) < 37) continue;   // the core's keel hangs into the clouds
                assertNull(m, "solid block below the safe line at " + x + "," + y + "," + z + ": " + m);
            }
        }
        int clouds = 0;
        for (int x = 0; x < 64; x++) for (int z = 0; z < 64; z++) if (layout.column(1000 + x, 1000 + z)[28] == Mat.CLOUD) clouds++;
        assertTrue(clouds > 1000, "the cloud sea goes on beyond the labyrinth: " + clouds);
    }

    @Test
    void eachZoneHasItsOwnSkyColour() {
        Set<Integer> seen = new HashSet<>();
        for (LabyrinthZone z : LabyrinthZone.values()) seen.add(z.fogRgb);
        assertEquals(6, seen.size());
        for (LabyrinthZone z : LabyrinthZone.values()) {
            if (z == LabyrinthZone.CORE) continue;
            // deep inside each body (away from neighbours' fade) the colour is the zone's own
            float[] c = LabyrinthZone.fogRgbAt(z == LabyrinthZone.SKY ? 10 : z.centreX(), z == LabyrinthZone.SKY ? 15 : z.centreZ(), 0F);
            float[] w = z.fogRgbF();
            for (int k = 0; k < 3; k++) assertEquals(w[k], c[k], 0.12F, z + " fog channel " + k);
        }
        float[] a = LabyrinthZone.fogRgbAt(LabyrinthZone.CORE.centreX(), LabyrinthZone.CORE.centreZ(), 0F);
        float[] b = LabyrinthZone.fogRgbAt(LabyrinthZone.CORE.centreX(), LabyrinthZone.CORE.centreZ(), 0.4F);
        assertTrue(Math.abs(a[0] - b[0]) + Math.abs(a[1] - b[1]) + Math.abs(a[2] - b[2]) > 0.1F, "the core's rainbow cycles");
        // crossing from the sky into the lava depths blends instead of snapping
        float prev = LabyrinthZone.fogRgbAt(100, 20, 0F)[2];
        for (int x = 101; x <= 220; x++) {
            float cur = LabyrinthZone.fogRgbAt(x, 20, 0F)[2];
            assertTrue(Math.abs(cur - prev) < 0.05F, "fog jumps at x=" + x);
            prev = cur;
        }
    }

    @Test
    void bridgesCarryTempleGates() {
        assertTrue(layout.bridgeGates().size() >= 6, "gates: " + layout.bridgeGates().size());
        for (LabyrinthLayout.BridgeGate g : layout.bridgeGates())
            assertTrue(standable(g.x(), g.y(), g.z(), false), "a gate must stand on its bridge deck " + g);
    }

    // ------------------------------------------------------------------ L6: the Impossible Sky's landmarks

    @Test
    void theTwinGordoSitsOnItsHiddenReturnPad() {
        int[] c = LabyrinthLayout.TWIN_PAD;
        List<Mech> pads = layout.mechs().stream().filter(m -> m.kind() == MechKind.RETURN_PAD && m.id().equals(LabyrinthLayout.TWIN_RETURN_FLAG)).toList();
        assertEquals(9, pads.size(), "one 3 x 3 return pad");
        Set<String> cells = new HashSet<>();
        for (Mech m : pads) {
            assertEquals(LabyrinthLayout.TWIN_RETURN_FLAG, m.id(), "the pad opens with the Gordo's link");
            assertEquals(c[1] - 1, m.y(), "the pad lies hidden one under the floor");
            assertTrue(Math.abs(m.x() - c[0]) <= 1 && Math.abs(m.z() - c[2]) <= 1, "pad cell off the dais: " + m);
            assertTrue(m.data().equals((m.x() - c[0]) + "," + (m.z() - c[2]) + "|" + LabyrinthLayout.TWIN_RETURN_PAD), m.data());
            assertNotNull(s.at(m.x(), m.y() + 1, m.z()), "dais stone over the pad");
            assertTrue(m.x() >> 4 == c[0] >> 4 && m.z() >> 4 == c[2] >> 4, "the 3 x 3 stays in one chunk");
            cells.add(m.x() + "," + m.z());
        }
        assertEquals(9, cells.size());
        List<Mech> gordo = layout.mechs().stream()
                .filter(m -> m.kind() == MechKind.GORDO && "twin".equals(m.data())).toList();
        assertEquals(1, gordo.size());
        Mech g = gordo.get(0);
        assertEquals("twin", g.data());
        assertEquals(LabyrinthLayout.TWIN_RETURN_FLAG, g.id());
        assertTrue(g.x() == c[0] && g.y() == c[1] + 1 && g.z() == c[2], "the Gordo sits on the middle of the dais");
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = 1; dy <= 4; dy++)
            assertTrue(pass(s.at(c[0] + dx, c[1] + dy, c[2] + dz)), "room for the Gordo and the risen pad");
        assertTrue(reached(reachLava, new int[]{c[0], c[1] + 1, c[2] - 4}), "the Twin island is not on the network");
        assertEquals(LabyrinthZone.SKY, LabyrinthZone.at(c[0], c[2]));
    }

    @Test
    void sloomberAndHyperGordosStandInDreamAndTerrarium() {
        List<Mech> gordos = layout.mechs().stream().filter(m -> m.kind() == MechKind.GORDO).toList();
        assertEquals(List.of("hyper", "sloomber", "twin"), gordos.stream().map(Mech::data).sorted().toList(),
                "Grey Labyrinth must spawn all three SR2 Story Gordos");
        Mech sloomber = gordos.stream().filter(m -> "sloomber".equals(m.data())).findFirst().orElseThrow();
        Mech hyper = gordos.stream().filter(m -> "hyper".equals(m.data())).findFirst().orElseThrow();
        assertEquals(LabyrinthZone.DREAM, LabyrinthZone.at(sloomber.x(), sloomber.z()));
        assertEquals(LabyrinthZone.TERRARIUM, LabyrinthZone.at(hyper.x(), hyper.z()));
        for (Mech g : List.of(sloomber, hyper)) {
            assertTrue(solid(s.at(g.x(), g.y() - 1, g.z())), g.data() + " Gordo needs solid floor");
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy <= 3; dy++)
                assertTrue(pass(s.at(g.x() + dx, g.y() + dy, g.z() + dz)), g.data() + " Gordo needs clear headroom at " + dx + "," + dy + "," + dz);
        }
        // user 「照 SR2 搬」: the Sloomber Gordo sits in Dream Land north on a hidden 3 x 3 return pad its burst raises
        int[] c = LabyrinthLayout.SLOOMBER_PAD;
        assertEquals(LabyrinthZone.Subzone.DREAM_NORTH, LabyrinthZone.subzoneAt(sloomber.x(), sloomber.z()), "SR2: the Sloomber Gordo is in Dream Land north");
        assertTrue(sloomber.x() == c[0] && sloomber.y() == c[1] + 1 && sloomber.z() == c[2], "the Gordo sits on the middle of its dais");
        assertEquals(LabyrinthLayout.SLOOMBER_GORDO_FLAG, sloomber.id(), "its burst sets the pad's flag");
        List<Mech> pads = layout.mechs().stream().filter(m -> m.kind() == MechKind.RETURN_PAD && m.id().equals(LabyrinthLayout.SLOOMBER_GORDO_FLAG)).toList();
        assertEquals(9, pads.size(), "one 3 x 3 return pad under the Sloomber Gordo");
        for (Mech m : pads) {
            assertEquals(c[1] - 1, m.y(), "the pad lies hidden one under the floor");
            assertEquals((m.x() - c[0]) + "," + (m.z() - c[2]) + "|" + LabyrinthLayout.SLOOMBER_RETURN_PAD, m.data());
            assertNotNull(s.at(m.x(), m.y() + 1, m.z()), "dais stone over the pad");
            assertTrue(m.x() >> 4 == c[0] >> 4 && m.z() >> 4 == c[2] >> 4, "the 3 x 3 stays in one chunk");
        }
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = 1; dy <= 4; dy++)
            assertTrue(pass(s.at(c[0] + dx, c[1] + dy, c[2] + dz)), "room for the Gordo and the risen pad");
        assertTrue(reached(reachLava, new int[]{c[0], c[1] + 1, c[2] - 4}), "the Sloomber dais is not on the network");
        assertTrue(layout.warps().stream().noneMatch(w -> w.name().equals("exit_sloomber_ranch")), "no always-open gate home in Dream Land central");
        // (no slime spawn anchor crowds the Gordo: spawnAnchorsStayOffLedgesAndAwayFromPodsAndDevices)
    }

    @Test
    void dreamLandIsLeftOnFootWithoutTheSloomberGate() {
        // the central gate home is gone: from each of Dream Land's sub-zones a player still walks (doors solved) to the
        // Sky plaza's Twin gate and the two arrival caves' return gates, so nobody is shut in before the Gordo bursts
        for (String room : List.of("dream_central", "dream_north", "dream_west")) {
            Set<Long> from = walk(anchorIn(room), false);
            for (LabyrinthLayout.Warp w : layout.warps())
                assertTrue(reached(from, new int[]{w.x(), w.y() + 1, w.z() + (w.opensNorthSouth() ? 2 : 0)})
                        || reached(from, new int[]{w.x() + (w.opensNorthSouth() ? 0 : 2), w.y() + 1, w.z()}), room + " cannot walk to " + w.name());
        }
    }

    @Test
    void gigiStandsInPrismaCoreBesideConsole() {
        List<Mech> gigis = layout.mechs().stream().filter(m -> m.kind() == MechKind.GIGI).toList();
        assertEquals(1, gigis.size(), "one natural Gigi NPC in the Prisma Core");
        Mech g = gigis.get(0);
        assertEquals(LabyrinthZone.CORE, LabyrinthZone.at(g.x(), g.z()));
        assertNotNull(s.at(g.x(), g.y() - 1, g.z()), "solid floor under Gigi");
        assertTrue(pass(s.at(g.x(), g.y(), g.z())), "Gigi lower body is clear");
        assertTrue(pass(s.at(g.x(), g.y() + 1, g.z())), "Gigi upper body is clear");
        assertEquals(1, layout.mechs().stream().filter(m -> m.x() == g.x() && m.y() == g.y() && m.z() == g.z()).count(),
                "no other mechanism overlaps Gigi");
        assertTrue(reached(reachLava, new int[]{g.x(), g.y(), g.z()}), "player must be able to reach Gigi in Prisma Core");
    }

    @Test
    void theAvenueToTheCoreHasTheThreeLabyrinthSlimesStatues() {
        // (the Lava arrival cave's lava statue is gateless too, and not one of the avenue's)
        List<Mech> deco = layout.mechs().stream().filter(m -> m.kind() == MechKind.PLORT_STATUE && m.id().isEmpty()
                && LabyrinthZone.at(m.x(), m.z()) == LabyrinthZone.SKY).toList();
        assertEquals(List.of("hyper", "sloomber", "twin"), deco.stream().map(m -> m.data().split("\\|")[0]).sorted().toList());
        for (Mech m : deco) {
            assertEquals(LabyrinthZone.SKY, LabyrinthZone.at(m.x(), m.z()));
            assertNotNull(s.at(m.x(), m.y() - 1, m.z()), "statue pedestal");
            assertNull(s.at(m.x(), m.y(), m.z()), "statue cell is free for the block");
            // the statue stands on a 3 x 3 plinth: walk up to the plinth's front
            assertTrue(reached(reachLava, new int[]{m.x() + 2 * m.facing().dx, m.y() - 1, m.z() + 2 * m.facing().dz}), "cannot walk up to statue " + m);
            assertEquals(String.valueOf(LabyrinthLayout.AVENUE_STATUE_SCALE), m.data().split("\\|", -1)[3], "avenue statues are drawn big");
        }
        List<Mech> sky = layout.mechs().stream().filter(m -> m.kind() == MechKind.SUNDIAL_DOOR && m.id().equals(LabyrinthLayout.SKY_SUNDIAL)).toList();
        assertEquals(28, sky.size(), "the sun-and-moon door fills a 5 x 6 round-topped doorway");
        // every Sky door shows the SR2 door picture: one cell each, no part twice in a door
        for (String id : java.util.stream.Stream.concat(LabyrinthLayout.SKY_SUNDIALS.stream(), LabyrinthLayout.STRAND_SUNDIALS.stream()).toList()) {
            List<String> parts = layout.mechs().stream().filter(m -> m.kind() == MechKind.SUNDIAL_DOOR && m.id().equals(id)).map(Mech::data).toList();
            assertEquals(28, parts.size(), id);
            assertEquals(28, Set.copyOf(parts).size(), id + " shows a cell twice");
            // the lattice pictures (and side pillars) on the temple's, the gem tower's and the plaza tower's two doors; the
            // Sky's four keep the shared straight bars (user 2026-12-19 「只有神殿與寶石需要改網格版」, then "Both ⑤ and ⑥")
            String picture = id.equals(LabyrinthLayout.STRAND_TEMPLE_SUNDIAL) || id.equals(LabyrinthLayout.STRAND_TOWER_SUNDIAL)
                    || id.equals(LabyrinthLayout.STRAND_TOWER_TOP_SUNDIAL) ? "temple"
                    : id.equals(LabyrinthLayout.STRAND_GEM_SUNDIAL) ? "gem" : "sr2";
            assertTrue(parts.stream().allMatch(d -> d.startsWith(picture + ":")), id + " should show the " + picture + " picture");
            com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style style = switch (picture) {
                case "temple" -> com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style.TEMPLE;
                case "gem" -> com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style.GEM;
                default -> com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style.SKY;
            };
            for (String d : parts) {
                assertEquals(style, com.pryuan.mcslime.block.ShadowSundialDoorBlock.Style.ofData(d), id + " " + d);
                int part = com.pryuan.mcslime.block.ShadowSundialDoorBlock.partOfData(d);
                assertTrue(part >= 1 && part <= 30, id + " " + d);
            }
        }
        assertEquals(4, LabyrinthLayout.SKY_SUNDIALS.size(), "the Sky's four vault doors");
        // spec 3: eight Shadow doors in the Sky (its four vaults and the Strand court's four, the court lying in a Sky
        // box), 10-60 plorts each, every one guarding treasure reached only through it (the court's: strandCourtDoors...)
        Set<String> skyDoors = new HashSet<>(LabyrinthLayout.SKY_SUNDIALS);
        skyDoors.addAll(LabyrinthLayout.STRAND_SUNDIALS);
        assertEquals(8, skyDoors.size());
        assertEquals(skyDoors, layout.mechs().stream()
                .filter(m -> m.kind() == MechKind.SUNDIAL_DOOR && LabyrinthZone.at(m.x(), m.z()) == LabyrinthZone.SKY).map(Mech::id).collect(java.util.stream.Collectors.toSet()));
        Set<Long> closed = walk(LabyrinthLayout.SKY_PLAZA, true);
        for (String vault : List.of("sky_shadow_vault", "sky_vault_east", "sky_vault_south", "sky_vault_west")) {
            Module md = layout.modules().stream().filter(x -> x.name().equals(vault)).findFirst().orElseThrow();
            List<Mech> pods = layout.mechs().stream().filter(m -> m.kind() == MechKind.TREASURE_POD
                    && m.x() >= md.x0() && m.x() <= md.x1() && m.z() >= md.z0() && m.z() <= md.z1()).toList();
            assertTrue(pods.size() >= 2, vault + " pods: " + pods.size());
            for (Mech pod : pods) {
                int[] front = {pod.x() + pod.facing().dx, pod.y(), pod.z() + pod.facing().dz};
                assertTrue(reached(reachLava, front), "cannot reach vault pod " + pod);
                assertFalse(reached(closed, front), "vault pod reachable without its Shadow door " + pod);
            }
        }
        int[] l = LabyrinthLayout.PORTAL_LANDING;
        assertTrue(reached(reachLava, new int[]{l[0], l[1] + 1, l[2]}), "the Grey Labyrinth Portal's landing is not on the network");
    }

    /**
     * Routes A3 (SR2 8:04:42): a jetpack chain of round decks off bridge 4, each a jump of 2-5 blocks across and no more
     * than 4 up from the last, its rim open toward its neighbours, the first one step up from the bridge through a
     * gap in its parapet; a decorative Radiant Projector with room for its model on one deck; and a wheel window of
     * bronze spokes over light sky glass in the south wall behind the last decks.
     */
    @Test
    void theSkyHasAJetpackDeckChainUnderAWheelWindow() {
        int[][] d = LabyrinthLayout.HOP_DECKS;
        assertTrue(d.length >= 5, "decks " + d.length);
        for (int i = 0; i < d.length; i++) {
            int[] k = d[i];
            assertTrue(s.at(k[0], k[3], k[1]).name().startsWith("PAVE"), "deck " + i + " paving");
            assertEquals(Mat.BRONZE, s.at(k[0] + k[2], k[3] - 1, k[1]), "deck " + i + " bronze edge band");
            for (int y = LabyrinthLayout.WALL_FOOT + 3; y < k[3] - 4; y++) assertNotNull(s.at(k[0], y, k[1]), "deck " + i + " shaft at y " + y);
            if (i == 0) continue;
            int[] p = d[i - 1];
            double gap = Math.hypot(k[0] - p[0], k[1] - p[1]) - k[2] - p[2];
            assertTrue(gap >= 2 && gap <= 5, "gap " + gap + " before deck " + i);
            assertTrue(k[3] - p[3] >= 0 && k[3] - p[3] <= 4, "rise before deck " + i);
            // the curb opens toward the deck before: the cell on the rim facing it is clear over the paving
            double a = Math.atan2(p[1] - k[1], p[0] - k[0]);
            int rx = k[0] + (int) Math.round(Math.cos(a) * k[2]), rz = k[1] + (int) Math.round(Math.sin(a) * k[2]);
            assertTrue(pass(s.at(rx, k[3] + 1, rz)), "deck " + i + " curb closed toward deck " + (i - 1));
        }
        int u0 = d[0][1];
        for (int dz = -1; dz <= 1; dz++) assertNull(s.at(-14, 81, u0 + dz), "bridge 4's parapet open toward the chain");
        int face = LabyrinthLayout.WALL_S - 1, wx = LabyrinthLayout.WHEEL_X, wy = LabyrinthLayout.WHEEL_Y;
        Set<Long> door = new HashSet<>(), glass = new HashSet<>();
        for (Mech m : layout.mechs())
            if (m.kind() == MechKind.WHEEL_DOOR) {
                assertEquals(LabyrinthLayout.SKY_WHEEL_GATE, m.id());
                door.add(key(m.x(), m.y(), m.z()));
                if (m.data().equals("glass")) glass.add(key(m.x(), m.y(), m.z()));
                assertNull(s.at(m.x(), m.y(), m.z()), "a wheel door cell is left for its block " + m);
            }
        assertTrue(door.contains(key(wx, wy, face)), "the wheel's hub is the door");
        assertTrue(door.contains(key(wx + 5, wy, face)), "a spoke is the door");
        assertFalse(door.contains(key(wx + 2, wy + 4, face)), "a pane open on the face");
        assertTrue(glass.contains(key(wx + 2, wy + 4, LabyrinthLayout.WALL_S)), "sky glass behind the pane, the door's too");
        // its frame: #136's crest ring d17 a block proud of the wall, a round recess inside its lip (coordinator)
        assertTrue(layout.strandRings().stream().anyMatch(r -> r[0] == wx && r[1] == wy - 8 && r[2] == face - 1 && r[4] == 17),
                "the wheel window's crest ring d17");
        var bl = com.pryuan.mcslime.block.LabyrinthBrassRingBlock.bottomLeftFromBottomMiddle(
                new net.minecraft.core.BlockPos(wx, wy - 8, face - 1), net.minecraft.core.Direction.NORTH, 17);
        for (int[] c : com.pryuan.mcslime.block.LabyrinthBrassRingBlock.cells(17)) {
            var p = com.pryuan.mcslime.block.BrassFrameGeometry.offset(bl, net.minecraft.core.Direction.NORTH, c[0], c[1]);
            Mat m = s.at(p.getX(), p.getY(), p.getZ());   // a vine on the wall's face gives way to the ring
            assertTrue(m == null || m.name().startsWith("VINE_"), "the ring's cell is open at " + p + ": " + m);
        }
        assertNull(s.at(wx, wy + 7, face), "the recess inside the ring's lip");
        assertEquals(Mat.ASHLAR, s.at(wx, wy + 7, LabyrinthLayout.WALL_S), "the recess's back");
        assertTrue(s.at(wx + 6, wy + 5, face).name().startsWith("PSTAIR_T"), "a top corner of the recess is an upside-down stair");
    }

    /**
     * The deck chain's beam puzzle (coordinator, from the old video's 29070-29121): every deck at y 90 and the beam level
     * at y 92 from the light source on bridge 4's parapet, deck to deck through the projectors (turned the wrong way at
     * first), to the last, aimed up, under the orb over the wheel window; the window is the door the orb's flag opens,
     * onto a garden in the Sky's light behind the south wall, its floor level with the window's threshold.
     */
    @Test
    void theDeckChainBeamOpensTheWheelWindowOntoAGarden() {
        List<Mech> ms = layout.mechs().stream().filter(m -> m.id().equals(LabyrinthLayout.SKY_WHEEL_GATE)
                && (m.kind() == MechKind.LIGHT_SOURCE || m.kind() == MechKind.PROJECTOR || m.kind() == MechKind.ORB)).toList();
        Mech src = ms.stream().filter(m -> m.kind() == MechKind.LIGHT_SOURCE).findFirst().orElseThrow();
        Mech orb = ms.stream().filter(m -> m.kind() == MechKind.ORB).findFirst().orElseThrow();
        List<Mech> pr = ms.stream().filter(m -> m.kind() == MechKind.PROJECTOR).toList();
        assertEquals(LabyrinthLayout.HOP_BEAM.length, pr.size());
        for (int[] d : LabyrinthLayout.HOP_DECKS) assertEquals(90, d[3], "every deck at y 90");
        for (Mech m : ms) {
            if (m.kind() == MechKind.ORB) continue;
            assertEquals(91, m.y(), "the beam runs at y 92, the devices' upper half: " + m);
            assertTrue(s.at(m.x(), m.y() - 1, m.z()) != null && s.at(m.x(), m.y() - 1, m.z()).supports(), "a beam device needs a floor " + m);
            for (int dy = 0; dy <= 2; dy++) assertNull(s.at(m.x(), m.y() + dy, m.z()), "room for the 2-tall model " + m);
        }
        for (boolean solved : new boolean[]{false, true}) {
            int x = src.x(), z = src.z();
            Dir d = src.facing();
            Mech up = null;
            for (int bounce = 0; bounce <= 8 && up == null; bounce++) {
                Mech hit = null;
                for (int step = 1; step <= 48 && hit == null; step++) {
                    int cx = x + d.dx * step, cz = z + d.dz * step;
                    for (Mech m : pr) if (m.x() == cx && m.z() == cz) hit = m;
                    if (hit == null) { Mat b = s.at(cx, src.y() + 1, cz); if (b != null && b.stopsBeam()) break; }
                }
                if (hit == null) break;
                if (hit.data().equals("up")) { up = hit; break; }
                x = hit.x(); z = hit.z(); d = solved ? hit.solution() : hit.facing();
            }
            if (!solved) { assertNull(up, "the deck chain must not start solved"); continue; }
            assertNotNull(up, "solved, the beam reaches the projector aimed up");
            assertEquals(up.x(), orb.x(), "the orb over the last projector");
            assertEquals(up.z(), orb.z(), "the orb over the last projector");
            for (int y = up.y() + 2; y < orb.y(); y++) assertTrue(pass(s.at(up.x(), y, up.z())), "the beam's way up is clear at y " + y);
        }
        assertTrue(orb.y() > LabyrinthLayout.WHEEL_Y + LabyrinthLayout.WHEEL_R, "the orb over the window");
        assertNotNull(s.at(orb.x(), orb.y(), orb.z() + 1), "the orb's bracket on the wall");
        // the garden: in the Sky's light, past the wall, level with the threshold and walkable from it
        assertEquals(LabyrinthZone.SKY, LabyrinthZone.at(LabyrinthLayout.GARDEN_X, LabyrinthLayout.GARDEN_Z), "the garden in the Sky's light");
        assertEquals(LabyrinthZone.WATER, LabyrinthZone.at(-140, 200), "the Waterworks stay the Waterworks");
        int th = LabyrinthLayout.WHEEL_Y - 7, wx = LabyrinthLayout.WHEEL_X;
        assertNotNull(s.at(wx, th, LabyrinthLayout.WALL_S), "the threshold");
        assertEquals(LabyrinthLayout.GARDEN_FLOOR, th, "the garden's floor level with the threshold");
        for (int z = LabyrinthLayout.WALL_S + 1; z <= LabyrinthLayout.GARDEN_Z - 4; z++) {
            assertTrue(s.at(wx, th, z) != null && s.at(wx, th, z).supports(), "the walk into the garden at z " + z);
            assertTrue(pass(s.at(wx, th + 1, z)) && pass(s.at(wx, th + 2, z)), "headroom on the walk at z " + z);
        }
    }

    /** LOOK_SPEC 0: the Impossible Sky is closed in by its ring wall, opened only where a walkway runs through. */
    @Test
    void theSkyIsWalledIn() {
        int openings = 0;
        for (int side = 0; side < 4; side++) {
            boolean alongX = side < 2;
            int fixed = side == 0 ? LabyrinthLayout.WALL_N : side == 1 ? LabyrinthLayout.WALL_S : side == 2 ? LabyrinthLayout.WALL_W : LabyrinthLayout.WALL_E;
            int a0 = alongX ? LabyrinthLayout.WALL_W : LabyrinthLayout.WALL_N, a1 = alongX ? LabyrinthLayout.WALL_E : LabyrinthLayout.WALL_S;
            boolean wasOpen = false;
            for (int t = a0; t <= a1; t++) {
                int x = alongX ? t : fixed, z = alongX ? fixed : t;
                // the one breach: south of the Twin island, so its view south opens out (user, P0 round 2)
                if (side == 1 && Math.abs(x - LabyrinthLayout.SOUTH_VIEW_X) <= LabyrinthLayout.SOUTH_VIEW_HALF) { wasOpen = false; continue; }
                assertNotNull(s.at(x, LabyrinthLayout.WALL_TOP, z), "the wall's top course is broken at " + x + "," + z);
                assertNotNull(s.at(x, LabyrinthLayout.WALL_TOP - 12, z), "the wall is open high up at " + x + "," + z);
                // an opening: air a person can walk through at some height of the walkway band
                boolean open = false;
                for (int y = 60; y <= 112 && !open; y++)
                    open = s.at(x, y, z) != null && s.at(x, y + 1, z) == null && s.at(x, y + 2, z) == null;
                if (open && !wasOpen) openings++;
                wasOpen = open;
            }
        }
        assertTrue(openings >= 4, "the wall should open where the bridges to the other zones run through: " + openings + " " + layout.wallOpenings);
        assertTrue(openings <= 12, "the wall has gaps nothing runs through: " + openings);
    }

    /**
     * NIGHT_PLAN A1-A6 (round 4): the ring wall tops out in a cornice (no merlons), its inner face is a two-tier
     * round-arch arcade (at least 4 arches every 32 blocks), every window the same profile under curved arch stones
     * (round 6), its copper bands lie at
     * least 10 apart; dark pillars of three heights or more rise from the cloud sea, giant arcades stand out in the
     * open sky on at least two sides, and the Sky's bridges carry low walls, mossy boulders and grass patches.
     */
    @Test
    void theSkyWallAndPathsFollowTheNightPlan() {
        int z2 = LabyrinthLayout.WALL_N + 1, z1 = LabyrinthLayout.WALL_N, top = LabyrinthLayout.WALL_TOP;
        int open = 0, blind = 0, upper = 0, merlons = 0, run = 0;
        for (int x = LabyrinthLayout.WALL_W; x <= LabyrinthLayout.WALL_E + 1; x++) {
            boolean solid = x <= LabyrinthLayout.WALL_E && s.at(x, top + 1, z2) != null;
            if (!solid && run == 1) merlons++;
            run = solid ? run + 1 : 0;
            if (x > LabyrinthLayout.WALL_E || Math.floorMod(x, LabyrinthLayout.BAY) != 4) continue;
            Mat low = s.at(x, LabyrinthLayout.ARCADE_LOW + 2, z2), back = s.at(x, LabyrinthLayout.ARCADE_LOW + 2, z1);
            if (low == null && back == Mat.SKY_SMOOTH) {
                open++;
                // round, not square: 5 straight rows, then curved arch stones in the top row's corners (its middle
                // open), then a keystone over the crown
                int head = LabyrinthLayout.ARCADE_LOW + LabyrinthLayout.ARCH_ROWS;
                assertEquals(Mat.KEYSTONE, s.at(x, head + 1, z2), "keystone over the arch at x " + x);
                assertNull(s.at(x, head, z2), "the arch's head is open in the middle at x " + x);
                for (int dx : new int[]{-2, -1, 1, 2})
                    assertTrue(s.at(x + dx, head, z2).name().startsWith("ARCH_R2"), "curved arch stone at x " + (x + dx));
                assertNull(s.at(x - 2, head - 1, z2), "arch at x " + x);
            }
            if (s.at(x, LabyrinthLayout.ARCADE_HIGH + 1, z2) == null && s.at(x, LabyrinthLayout.ARCADE_HIGH + 1, z1) == Mat.GLASS_SKY) upper++;
            // the blind arches in the plinth: smooth stone one deep under a keystone
            int ps = LabyrinthLayout.PLINTH_SILL;
            if (s.at(x, ps + 2, z2) == null && s.at(x, ps + 2, z1) == Mat.SKY_SMOOTH && s.at(x, ps + LabyrinthLayout.ARCH_ROWS + 1, z2) == Mat.KEYSTONE) blind++;
        }
        // every opening over a bridge is a round arch: a keystone over its crown, well above the deck
        for (String o : layout.wallOpenings) {
            String[] p = o.split("[:@]");
            int fixed = Integer.parseInt(p[0]), t0 = Integer.parseInt(p[1]), deck = Integer.parseInt(p[2]);
            boolean ns = fixed == LabyrinthLayout.WALL_N || fixed == LabyrinthLayout.WALL_S;
            int face = fixed + (fixed == LabyrinthLayout.WALL_N || fixed == LabyrinthLayout.WALL_W ? 1 : -1);
            boolean key = false;
            for (int t = t0 - 3; t <= t0 + 16 && !key; t++) for (int y = deck + 7; y <= deck + 18 && !key; y++)
                key = s.at(ns ? t : face, y, ns ? face : t) == Mat.KEYSTONE;
            assertTrue(key, "no round arch (keystone) over the opening " + o);
        }
        int len = LabyrinthLayout.WALL_E - LabyrinthLayout.WALL_W;
        System.out.println("[labyrinth] north wall arches: open " + open + " blind " + blind + " upper " + upper + " merlons " + merlons);
        assertEquals(0, merlons, "merlons on the ring wall's top");
        assertTrue((open + blind + upper) * 32.0 / len >= 4, "fewer than 4 arches every 32 blocks");
        int buried = 0;
        for (int x = LabyrinthLayout.WALL_W; x <= LabyrinthLayout.WALL_E; x++)
            if (Math.floorMod(x, 32) == 0 && s.at(x, LabyrinthLayout.BURIED_SILL + 4, z2) == Mat.KEYSTONE
                    && s.at(x, LabyrinthLayout.BURIED_SILL + 3, z1) == Mat.SKY_SMOOTH) buried++;
        System.out.println("[labyrinth] north wall half-buried arches " + buried);
        assertTrue(open > 0 && blind > 0 && buried > 0, "the wall has open, blind and half-buried arches");
        for (int i = 1; i < LabyrinthLayout.BANDS.length; i++) assertTrue(LabyrinthLayout.BANDS[i] - LabyrinthLayout.BANDS[i - 1] >= 10);
        Set<Integer> heights = new HashSet<>();
        for (int[] p : layout.skyPillars) heights.add(p[2]);
        assertTrue(layout.skyPillars.size() >= 20 && heights.size() >= 3, "pillars " + layout.skyPillars.size() + " heights " + heights);
        Set<Integer> sides = new HashSet<>();
        for (int[] b : layout.distantBays) sides.add(b[0]);
        assertTrue(sides.size() >= 2, "distant arcades stand on " + sides);
        for (var e : layout.pathStats.entrySet()) {
            int[] st = e.getValue();
            System.out.println("[labyrinth] path " + e.getKey() + " walled " + st[1] + "/" + st[0] + " boulders " + st[2] + " patches " + st[3]);
            assertTrue(st[2] >= 2, e.getKey() + " has fewer than two mossy boulders");
            if (st[0] >= 150) {
                assertTrue(st[1] >= 0.5 * st[0], e.getKey() + " is walled along under half its length");
                assertTrue(st[3] >= 1, e.getKey() + " has no grass patch");
                // round 7: a grass patch at least every 30 blocks along a long path, gates included (st[0] counts both sides)
                assertTrue(st[3] * 30 >= st[0] / 2, e.getKey() + " has only " + st[3] + " grass patches");
                // round 9: small teal-green moss inlays in the paving's edges and joints, about one every 5 blocks
                int inlays = layout.pathInlays.get(e.getKey())[0];
                assertTrue(inlays * 5 >= st[0] / 2, e.getKey() + " has only " + inlays + " moss inlays");
            }
        }
        // round 9: the Sky's decks are grey-blue paving, not the cream (PALE) of its walls
        LabyrinthLayout.Sampler ps = new LabyrinthLayout.Sampler(layout);
        int pave = 0, pale = 0;
        for (int u = 20; u < 140; u++) for (int v = -3; v <= 3; v++) {
            Mat m = ps.at(24 + u, 80, 20 + v);
            if (m == Mat.PAVE || m == Mat.PAVE_ALT) pave++;
            else if (m == Mat.PALE) pale++;
        }
        assertTrue(pave > 400 && pale == 0, "bridge 3's deck is paving: " + pave + " paving, " + pale + " cream");
    }

    // ------------------------------------------------------------------ preview

    /** Not an assertion: writes the top-down plan (zones outlined, routes, entries) to build/labyrinth_preview. */
    @Test
    void writePreviews() throws Exception {
        File dir = new File("build/labyrinth_preview");
        dir.mkdirs();
        int scale = 1;
        int w = (X_MAX - X_MIN) * scale, h = (Z_MAX - Z_MIN) * scale;
        LabyrinthLayout.Sampler s = new LabyrinthLayout.Sampler(layout);
        BufferedImage top = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int x = X_MIN; x < X_MAX; x++) {
            if ((x & 15) == 0) s.clear();
            for (int z = Z_MIN; z < Z_MAX; z++) {
                int rgb = 0x2a2440;
                for (int y = 150; y >= 0; y--) {
                    Mat m = s.at(x, y, z);
                    if (m == null) continue;
                    rgb = m == Mat.CLOUD ? 0x524a68 : shade(color(m), 0.5 + 0.5 * Math.min(1, Math.max(0, (y - 30) / 80.0)));
                    break;
                }
                top.setRGB(x - X_MIN, z - Z_MIN, rgb);
            }
        }
        s.clear();
        Graphics2D g = top.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setStroke(new BasicStroke(2f));
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 14));
        for (LabyrinthZone z : LabyrinthZone.values()) {
            g.setColor(new Color(z.fogRgb).brighter());
            g.drawRect(z.x0 - X_MIN, z.z0 - Z_MIN, z.x1 - z.x0, z.z1 - z.z0);
            g.drawString(z.name(), z.x0 - X_MIN + 6, z.z0 - Z_MIN + 18);
        }
        g.setColor(Color.WHITE);
        for (int[] p : new int[][]{LabyrinthLayout.LAVA_ENTRY, LabyrinthLayout.WATER_ENTRY, LabyrinthLayout.PRISMACORE, LabyrinthLayout.SKY_PLAZA}) {
            g.fillOval(p[0] - X_MIN - 5, p[2] - Z_MIN - 5, 10, 10);
        }
        g.drawString("1 Ember", LabyrinthLayout.LAVA_ENTRY[0] - X_MIN + 8, LabyrinthLayout.LAVA_ENTRY[2] - Z_MIN + 26);
        g.drawString("2 Starlight", LabyrinthLayout.WATER_ENTRY[0] - X_MIN + 8, LabyrinthLayout.WATER_ENTRY[2] - Z_MIN + 26);
        g.setColor(new Color(255, 220, 120));
        for (SpawnAnchor a : layout.spawnAnchors()) g.fillRect(a.x() - X_MIN - 1, a.z() - Z_MIN - 1, 3, 3);
        g.setColor(new Color(120, 255, 200));
        for (Mech m : layout.mechs()) if (m.kind() == MechKind.PLORT_DOOR || m.kind() == MechKind.SUNDIAL_DOOR) g.fillRect(m.x() - X_MIN - 2, m.z() - Z_MIN - 2, 5, 5);
        g.dispose();
        ImageIO.write(top, "png", new File(dir, "top.png"));
        // north-south section through the sky plaza and the core
        BufferedImage sec = new BufferedImage(Z_MAX - Z_MIN, 120, BufferedImage.TYPE_INT_RGB);
        for (int t = Z_MIN; t < Z_MAX; t++) for (int y = 20; y < 140; y++) {
            Mat m = s.at(0, y, t);
            sec.setRGB(t - Z_MIN, 139 - y, m == null ? 0x2a2440 : color(m));
        }
        ImageIO.write(sec, "png", new File(dir, "section_z.png"));
    }

    static int shade(int rgb, double f) {
        int r = (int) (((rgb >> 16) & 255) * f), g = (int) (((rgb >> 8) & 255) * f), b = (int) ((rgb & 255) * f);
        return (Math.min(255, r) << 16) | (Math.min(255, g) << 8) | Math.min(255, b);
    }

    static int color(Mat m) {
        String n = m.name();
        if (n.contains("STAIR") || n.contains("SLAB")) return n.startsWith("P") ? 0xa1a5b0 : 0x696f7a;
        return switch (m) {
            case BRICK -> 0x696f7a; case DARK -> 0x383c45; case PALE -> 0xa1a5b0; case GILDED -> 0xc8a848;
            case BRONZE -> 0x705144; case STEEL -> 0x556a71; case CLOUD -> 0xf2c4e0; case GLASS -> 0xbfe6ee;
            case LIGHT, LIGHT_WARM, LIGHT_GREEN, SEA_LANTERN -> 0xfff2b0; case WATER, FALL_WATER -> 0x3f76e4; case LAVA, FALL_LAVA -> 0xff6a00;
            case MOSS, MOSS_CARPET, LEAVES, FLOWER_LEAVES, SHORT_GRASS, FERN -> 0x5d8a3a; case RAINBOW_GRASS -> 0x319a94;
            case CHERRY, PETALS -> 0xf0a0c8; case AMETHYST, AMETHYST_CLUSTER -> 0x9a5cc6; case EMBER_DARK, EMBER_ROCK, BASALT -> 0x3a2a30;
            case LOG -> 0x6b5232; case NETHER_BRICK -> 0x4a2228; case MAGMA -> 0x9a3a10; case PURPUR -> 0xa97ca9; case CALCITE -> 0xdedbd5;
            case QUARTZ -> 0xece4d8; case MOSSY_BRICK -> 0x6e7a5c; case PRISMARINE -> 0x5fa390; case DARK_PRISMARINE -> 0x335b4c;
            default -> 0x888888;
        };
    }

    // ------------------------------------------------------------------ the Waterworks' decor (#121, #124, #126)

    static boolean fungusMat(Mat m) { return m != null && m.name().startsWith("SHELF_FUNGUS_"); }
    static boolean medallionMat(Mat m) { return m != null && m.name().startsWith("MEDALLION_"); }
    static boolean kelpMat(Mat m) { return m == Mat.KELP || m == Mat.KELP_TIP; }
    static boolean decorMat(Mat m) { return fungusMat(m) || medallionMat(m) || kelpMat(m); }

    /** Every decor cell in the Waterworks' modules: {x, y, z}, with the module it is in. */
    static java.util.Map<Long, LabyrinthLayout.Module> decorCells() {
        java.util.Map<Long, LabyrinthLayout.Module> out = new java.util.HashMap<>();
        for (LabyrinthLayout.Module m : layout.modules()) {
            if (m.zone() != LabyrinthZone.WATER) continue;
            for (int x = m.x0(); x <= m.x1(); x++) for (int z = m.z0(); z <= m.z1(); z++) for (int y = m.y0(); y <= m.y1(); y++)
                if (decorMat(s.at(x, y, z))) out.putIfAbsent(key(x, y, z), m);
        }
        return out;
    }

    static int[] unkey(long k) { return new int[]{(int) (k >> 40) - 4096, (int) (k & 0xffff), (int) ((k >> 16) & 0xffffff) - 4096}; }

    /**
     * The material session's three Waterworks pieces are in the generated Labyrinth (coordinator, SR2 RPOdy1XP2WI): shelf
     * fungus on the entry route's walls (7:40:06-7:40:07), hanging kelp under the ledges and arches (7:41:09, 7:48:13),
     * swirl medallions on the walls by the outlets (7:41:05, 7:41:09); each where it can stay (a wall-hung piece on a
     * full block, a strand under a full block or more of itself, 1-3 long, its lowest piece the tip), none in the Sky.
     */
    @Test
    void theWaterworksDecorIsPlacedWhereItCanHang() {
        var cells = decorCells();
        int fungus = 0, medallion = 0, kelpTips = 0;
        for (var e : cells.entrySet()) {
            int[] c = unkey(e.getKey());
            Mat m = s.at(c[0], c[1], c[2]);
            String at = m + " at " + c[0] + "," + c[1] + "," + c[2] + " (" + e.getValue().name() + ")";
            if (fungusMat(m) || medallionMat(m)) {
                LabyrinthLayout.Dir toWall = LabyrinthLayout.Dir.valueOf(switch (m.name().charAt(m.name().length() - 1)) {
                    case 'N' -> "NORTH"; case 'E' -> "EAST"; case 'S' -> "SOUTH"; default -> "WEST"; });
                Mat wall = s.at(c[0] + toWall.dx, c[1], c[2] + toWall.dz);
                assertTrue(wall != null && wall.stopsBeam(), "no wall behind " + at + ": " + wall);
                if (fungusMat(m)) {
                    fungus++;
                    assertTrue(LabyrinthLayout.FUNGUS_MODULES.contains(e.getValue().name()), "shelf fungus off the entry route: " + at);
                } else medallion++;
            } else {
                Mat up = s.at(c[0], c[1] + 1, c[2]);
                assertTrue(kelpMat(up) || up != null && up.stopsBeam(), "kelp with nothing to hang from: " + at + " under " + up);
                boolean lowest = !kelpMat(s.at(c[0], c[1] - 1, c[2]));
                assertEquals(lowest, m == Mat.KELP_TIP, "a strand's tip is its lowest piece: " + at);
                if (lowest) {
                    kelpTips++;
                    int len = 1;
                    while (kelpMat(s.at(c[0], c[1] + len, c[2]))) len++;
                    assertTrue(len <= 3, "a strand 1-3 long: " + at + " is " + len);
                }
            }
            assertFalse(decorMat(m) && m.stopsBeam(), "decor never stops a beam: " + at);
        }
        System.out.println("[decor] fungus " + fungus + ", kelp strands " + kelpTips + ", medallions " + medallion);
        assertTrue(fungus >= 8, "shelf fungus on the entry route: " + fungus);
        assertTrue(kelpTips >= 10, "kelp strands in the Waterworks: " + kelpTips);
        assertTrue(medallion >= 4, "medallions by the outlets: " + medallion);
    }

    /**
     * The decor stands in no one's way (coordinator: not on a walkway, door, beam or portal): kelp and medallions are
     * never where a walker stands or puts their head, the walk from the Waterworks arrival with every decor cell
     * walled off reaches all it did (but the fungus's own cells), and nothing sits within 4 of a mechanism (its door,
     * projector, receiver) or 7 of a warp pad.
     */
    @Test
    void theWaterworksDecorBlocksNoWay() {
        var cells = decorCells();
        Set<Long> closed = new HashSet<>(cells.keySet());
        Set<Long> walled = walk(LabyrinthLayout.WATER_ENTRY, closed);
        for (long k : reachWater) {
            int[] c = unkey(k);
            Mat here = s.at(c[0], c[1], c[2]), head = s.at(c[0], c[1] + 1, c[2]);
            assertFalse(kelpMat(here) || kelpMat(head) || medallionMat(here) || medallionMat(head),
                    "kelp or a medallion in the walk at " + c[0] + "," + c[1] + "," + c[2]);
            if (fungusMat(here) || fungusMat(head)) continue;
            assertTrue(walled.contains(k), "the decor cuts the walk off at " + c[0] + "," + c[1] + "," + c[2]);
        }
        for (long k : cells.keySet()) {
            int[] c = unkey(k);
            for (Mech m : layout.mechs())
                assertFalse(Math.max(Math.abs(m.x() - c[0]), Math.abs(m.z() - c[2])) <= 4, "decor by " + m.kind() + " at " + c[0] + "," + c[1] + "," + c[2]);
            for (var w : layout.warps())
                assertFalse(Math.max(Math.abs(w.x() - c[0]), Math.abs(w.z() - c[2])) <= 7, "decor by a warp at " + c[0] + "," + c[1] + "," + c[2]);
        }
    }

    /**
     * The sluices are great pipes (user: 「可以容下2*2的water的水管讓他外面可以直接包起水」; SR2 7:41:08-7:41:10): three,
     * each a 2 x 2 of water from its mouth back to a rock plug in the wall inside a 4 x 4 shell of the pipe metal's
     * half-pipes (the lower half upright, the upper upside down). Its water leaves only forward of the mouth, over the
     * trough into the sheet; the mouth's upper row is live so it really spills; no decor sits in or on it.
     */
    /**
     * The sluices' brass collars (user: 「環貼管的變體模型」「環要更貼管」; SR2 7:41:09): each sluice's 12 shell cells
     * at the slice just out of the wall are listed, every one a half-pipe piece the generator puts the collar on.
     */
    @Test
    void theSluicesWearBrassCollarsAtTheWall() {
        var c = layout.pipeCollars();
        long great = layout.pipes().stream().filter(LabyrinthLayout.PipeRun::core).count();
        assertEquals(12 * great, c.size(), "a collar round each sluice's 4 x 4 shell");
        Set<Long> seen = new HashSet<>();
        for (int[] q : c) {
            Mat m = s.at(q[0], q[1], q[2]);
            assertTrue(m != null && m.name().startsWith("TROUGH_"), "a collar cell is a shell piece: " + java.util.Arrays.toString(q) + " " + m);
            assertTrue(seen.add(key(q[0], q[1], q[2])), "a collar cell twice");
        }
    }

    /** The Sampler packs a Mat in one byte, 255 meaning empty (coordinator: no Mat may push it there). */
    @Test
    void matsFitTheSamplersByte() {
        assertTrue(Mat.values().length <= 254, "Mat count " + Mat.values().length);
    }

    @Test
    void theSluicesAreGreatPipesFullOfWater() {
        int great = 0, water = 0, shell = 0;
        Map<Long, Module> decor = decorCells();
        for (LabyrinthLayout.PipeRun r : layout.pipes()) {
            if (!r.core() || LabyrinthZone.at(r.x(), r.z()) == LabyrinthZone.LAVA) continue;   // the Lava Depths' great pipes: their own test
            great++;
            assertEquals(LabyrinthZone.WATER, LabyrinthZone.at(r.x(), r.z()), "a sluice in the Waterworks: " + r);
            assertTrue(r.mouth() == 0 || r.mouth() == r.len() - 1, "the mouth at an end: " + r);
            int in = r.mouth() == 0 ? 1 : -1, m0 = r.mouth();   // from the mouth toward the wall
            // slice -1: the covered cell ahead of the mouth (user: 「水管出水那上方也可以給他蓋起來嗎? 記得還是要維持2*2」)
            for (int k = -2; k <= 2; k++) for (int a = -1; a <= 2; a++) for (int b = -1; b <= 2; b++) {
                int[] q = r.at(m0 + k * in, a, b);
                Mat m = s.at(q[0], q[1], q[2]);
                boolean core = a >= 0 && a <= 1 && b >= 0 && b <= 1;
                assertFalse(decor.containsKey(key(q[0], q[1], q[2])), "decor on the sluice at " + q[0] + "," + q[1] + "," + q[2]);
                if (k < -1) continue;
                String at = r + " slice " + k + " (" + a + "," + b + ") " + m;
                if (k == 2) { assertEquals(Mat.CAVE_ROCK, m, "the end's rock plug: " + at); continue; }
                if (core) { assertEquals(Mat.WATER, m, "the 2 x 2 core is water: " + at); water++; continue; }
                assertTrue(m != null && m.name().startsWith("TROUGH_"), "the 4 x 4 shell is half-pipe: " + at);
                assertEquals(q[1] > r.y(), m.name().startsWith("TROUGH_U"), "the upper half upside down: " + at);
                shell++;
                // the water leaves only forward of the mouth
            }
            int[][] six = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
            for (int k = -1; k <= 1; k++) for (int a = 0; a <= 1; a++) for (int b = 0; b <= 1; b++) {
                int[] q = r.at(m0 + k * in, a, b);
                for (int[] d : six) {
                    Mat n = s.at(q[0] + d[0], q[1] + d[1], q[2] + d[2]);
                    if (n != null && n != Mat.AIR && n != Mat.FALL_WATER) continue;
                    int[] ahead = r.at(m0 - 2 * in, a, b);
                    boolean forward = k == -1 && q[0] + d[0] == ahead[0] && q[1] + d[1] == ahead[1] && q[2] + d[2] == ahead[2];
                    assertTrue(forward, "water at " + q[0] + "," + q[1] + "," + q[2] + " open to " + d[0] + "," + d[1] + "," + d[2] + " in " + r);
                }
            }
            // out of the covered cell: a 2 x 2 sheet (both rows), nothing over it; the mouth's upper row is live
            for (int a = 0; a <= 1; a++) for (int b = 0; b <= 1; b++) {
                int[] f = r.at(m0 - 2 * in, a, b), up = r.at(m0, a, b);
                assertEquals(Mat.FALL_WATER, s.at(f[0], f[1], f[2]), "the 2 x 2 sheet beyond the covered cell of " + r);
                if (f[1] == r.y() + 1) assertTrue(s.at(f[0], f[1] + 1, f[2]) != Mat.WATER, "no water over the sheet of " + r);
                if (up[1] != r.y() + 1) continue;
                boolean live = false;
                for (int[] c : layout.liveFluids()) live |= c[0] == up[0] && c[1] == up[2] && c[2] <= r.y() + 1 && c[3] >= r.y() + 1;
                assertTrue(live, "the mouth's upper row is ticked: " + r);
            }
        }
        // each shell its own: no two sluices' 4 x 4s overlap (user: 「中間得那個有縫」 when they were 3 apart)
        List<LabyrinthLayout.PipeRun> cored = layout.pipes().stream().filter(LabyrinthLayout.PipeRun::core).toList();
        for (int i = 0; i < cored.size(); i++) for (int j = i + 1; j < cored.size(); j++) {
            LabyrinthLayout.PipeRun p = cored.get(i), q = cored.get(j);
            boolean apart = Math.abs(p.x() - q.x()) >= 4 || Math.abs(p.z() - q.z()) >= 4 || Math.abs(p.y() - q.y()) >= 4;
            assertTrue(apart, "two sluices' shells overlap: " + p + " " + q);
        }
        System.out.println("[sluice] great pipes " + great + ", core water " + water + ", shell " + shell);
        assertEquals(3, great, "the three sluices are great pipes");
        assertEquals(3 * 3 * 4, water);   // 3 sluices, 3 slices (covered cell, mouth, run)
        assertEquals(3 * 3 * 12, shell);
    }
}
