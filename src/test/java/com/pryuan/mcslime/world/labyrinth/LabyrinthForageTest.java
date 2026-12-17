package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.world.labyrinth.LabyrinthForage.Kind;
import com.pryuan.mcslime.world.labyrinth.LabyrinthForage.Spot;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mat;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Mech;
import com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.Room;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The labyrinth's resource nodes, food and chickens (LabyrinthForage): each area has what the SR2 wiki puts there, and
 * every spot stands on a floor against a wall, out of the way, clear of doors, rooms, slime anchors and lava.
 */
class LabyrinthForageTest {
    static LabyrinthLayout layout;
    static LabyrinthLayout.Sampler s;
    static List<Spot> plan;

    @BeforeAll
    static void build() {
        LabyrinthLayoutTest.build();
        layout = LabyrinthLayoutTest.layout;
        s = LabyrinthLayoutTest.s;
        plan = LabyrinthForage.get();
    }

    private static long count(LabyrinthZone z, Kind k, String what) {
        return plan.stream().filter(p -> p.zone() == z && p.kind() == k && p.what().equals(what)).count();
    }

    @Test
    void eachAreaHasItsOwnResourcesAndFood() {
        Map<LabyrinthZone, Long> per = plan.stream().collect(Collectors.groupingBy(Spot::zone, Collectors.counting()));
        System.out.println("[LabyrinthForage] spots per area " + per + ", total " + plan.size());
        assertTrue(count(LabyrinthZone.LAVA, Kind.HIVE, "magma_comb") >= 4, "Lava Depths: too few Magma Comb hives");
        assertTrue(count(LabyrinthZone.WATER, Kind.GEYSER, "aqua_glass") >= 4, "Waterworks: too few Aqua Glass spouts");
        assertTrue(count(LabyrinthZone.DREAM, Kind.GEYSER, "dream_bubble") >= 4, "Dream Land: too few Dream Bubble spouts");
        assertTrue(count(LabyrinthZone.SKY, Kind.TREE, "polaricherry_sapling") >= 2, "Impossible Sky: too few Polaricherry trees");
        assertTrue(count(LabyrinthZone.TERRARIUM, Kind.CROP, "turbo_tater_crop") >= 2, "Terrarium: too few Turbo Tater patches");
        assertTrue(count(LabyrinthZone.WATER, Kind.CROP, "water_lettuce_crop") >= 1, "Waterworks: no Water Lettuce");
        assertTrue(count(LabyrinthZone.DREAM, Kind.CHICKENS, "candied") >= 1, "Dream Land: no Candied Hens");
        assertTrue(plan.stream().anyMatch(p -> p.zone() == LabyrinthZone.TERRARIUM && p.sap()), "Terrarium: no Sun Sap tree");
        // the areas' own resources stay home
        for (Spot p : plan) {
            if (p.what().equals("magma_comb")) assertTrue(p.zone() == LabyrinthZone.LAVA || p.zone() == LabyrinthZone.TERRARIUM, "Magma Comb out of place: " + p);
            if (p.what().equals("aqua_glass")) assertTrue(p.zone() == LabyrinthZone.WATER || p.zone() == LabyrinthZone.TERRARIUM, "Aqua Glass out of place: " + p);
            if (p.what().equals("dream_bubble")) assertTrue(p.zone() == LabyrinthZone.DREAM || p.zone() == LabyrinthZone.TERRARIUM, "Dream Bubble out of place: " + p);
            if (p.what().startsWith("turbo_tater")) assertEquals(LabyrinthZone.TERRARIUM, p.zone(), "Turbo Tater out of the Terrarium: " + p);
            if (p.what().startsWith("polaricherry")) assertTrue(p.zone() == LabyrinthZone.SKY || p.zone() == LabyrinthZone.TERRARIUM, "Polaricherry out of place: " + p);
            if (p.kind() == Kind.MOONDEW) assertEquals(LabyrinthZone.TERRARIUM, p.zone(), "Moondew outside the Terrarium (wiki): " + p);
        }
    }

    @Test
    void chickensOnlyWhereTheWikiPutsThem() {
        for (Spot p : plan) {
            if (p.kind() != Kind.CHICKENS) continue;
            assertFalse(p.zone() == LabyrinthZone.LAVA || p.zone() == LabyrinthZone.TERRARIUM || p.zone() == LabyrinthZone.CORE, "chickens with no source here: " + p);
            if (p.what().equals("candied")) {
                assertEquals(LabyrinthZone.DREAM, p.zone());
                assertTrue(LabyrinthZone.subzoneAt(p.x(), p.z()) != LabyrinthZone.Subzone.DREAM_CENTRAL, "Candied Hens in Dream Land's central area: " + p);
            }
        }
        assertTrue(plan.stream().noneMatch(p -> p.zone() == LabyrinthZone.CORE), "nothing goes in the Prisma Core");
    }

    @Test
    void everySpotStandsOnAFloorAgainstAWall() {
        for (Spot p : plan) {
            int r = p.kind().r;
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                Mat b = s.at(p.x() + dx, p.y() - 1, p.z() + dz);
                assertTrue(b != null && LabyrinthForage.floor(b), "no floor under " + p + " at " + dx + "," + dz + ": " + b);
                assertTrue(s.at(p.x() + dx, p.y(), p.z() + dz) == null && s.at(p.x() + dx, p.y() + 1, p.z() + dz) == null, "not open above its floor: " + p);
            }
            boolean wall = false;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}})
                for (int k = r + 1; k <= r + 2; k++)
                    wall |= LabyrinthForage.wall(s.at(p.x() + d[0] * k, p.y(), p.z() + d[1] * k));
            assertTrue(wall, "not against a wall: " + p);
        }
    }

    @Test
    void spotsKeepClearOfDoorsRoomsAnchorsAndLava() {
        for (Spot p : plan) {
            int r = p.kind().r;
            for (Mech m : layout.mechs())
                assertFalse(Math.abs(m.y() - p.y()) <= 8 && LabyrinthForage.near(m.x(), m.z(), p.x(), p.z(), LabyrinthForage.MECH_CLEAR), "by a " + m.kind() + " " + m.id() + ": " + p);
            for (Room rm : layout.rooms())
                assertFalse(Math.abs(rm.center()[1] - p.y()) <= 10 && LabyrinthForage.near(rm.center()[0], rm.center()[2], p.x(), p.z(), LabyrinthForage.ROOM_CLEAR), "in the " + rm.kind() + " room: " + p);
            // the slime spawn anchors: at least 2 blocks between the spot's footprint and an anchor
            for (SpawnAnchor a : layout.spawnAnchors())
                assertFalse(Math.abs(a.y() - p.y()) <= 3 && Math.abs(a.x() - p.x()) <= r + LabyrinthForage.ANCHOR_CLEAR && Math.abs(a.z() - p.z()) <= r + LabyrinthForage.ANCHOR_CLEAR,
                        "on a slime anchor of " + a.room() + " (" + a.x() + "," + a.y() + "," + a.z() + "): " + p);
            if (p.kind().burns) {
                int c = LabyrinthForage.LAVA_CLEAR + r;
                for (int dx = -c; dx <= c; dx++) for (int dz = -c; dz <= c; dz++) for (int dy = -4; dy <= 6; dy++) {
                    Mat m = s.at(p.x() + dx, p.y() + dy, p.z() + dz);
                    assertFalse(m == Mat.LAVA || m == Mat.FALL_LAVA, "burns within 4 of lava: " + p);
                }
            }
        }
        List<Spot> nodes = plan.stream().filter(p -> p.kind().node()).toList();
        for (int i = 0; i < nodes.size(); i++) for (int j = i + 1; j < nodes.size(); j++) {
            Spot a = nodes.get(i), b = nodes.get(j);
            assertFalse(Math.abs(a.y() - b.y()) <= 6 && LabyrinthForage.near(a.x(), a.z(), b.x(), b.z(), LabyrinthForage.NODE_SPACING), "nodes too close: " + a + " / " + b);
        }
    }

    @Test
    void theWaysStayOpenAndEverySpotCanBeReached() {
        Set<Long> filled = new HashSet<>();
        for (Spot p : plan) {
            int r = p.kind() == Kind.CHICKENS || p.kind() == Kind.MOONDEW ? -1 : p.kind().r;   // a chicken or a flower blocks nothing
            for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) for (int dy = 0; dy <= 1; dy++)
                filled.add(LabyrinthLayoutTest.key(p.x() + dx, p.y() + dy, p.z() + dz));
        }
        Set<Long> before = LabyrinthLayoutTest.walk(LabyrinthLayout.LAVA_ENTRY, false);
        Set<Long> after = LabyrinthLayoutTest.walk(LabyrinthLayout.LAVA_ENTRY, filled);
        assertTrue(LabyrinthLayoutTest.reached(after, LabyrinthLayout.PRISMACORE), "the forage cuts the way to the Prisma Core");
        assertTrue(LabyrinthLayoutTest.reached(after, LabyrinthLayout.WATER_ENTRY), "the forage cuts the two entries apart");
        assertTrue(LabyrinthLayoutTest.reached(after, LabyrinthLayout.SKY_PLAZA), "the forage cuts the way to the Sky plaza");
        for (Room rm : layout.rooms())
            if (LabyrinthLayoutTest.reached(before, rm.doorFront()))
                assertTrue(LabyrinthLayoutTest.reached(after, rm.doorFront()), "the forage cuts the way to the " + rm.kind() + " room of " + rm.zone());
        // nothing walled off: of the open cells the walk reached before, the forage shuts out only its own footprints
        long lost = before.stream().filter(k -> !after.contains(k) && !filled.contains(k)).count();
        assertTrue(lost <= before.size() / 500, "the forage shuts off " + lost + " walkable cells");
        // every spot the walk could get beside before the forage, it still can: no spot is walled in by another. (Some
        // spots stand where this walk never goes, on ledges a jump or the jetpack reaches; those are counted, not failed.)
        int cut = 0, offWalk = 0;
        for (Spot p : plan) {
            int r = Math.max(0, p.kind().r);
            boolean was = false, is = false;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                long k = LabyrinthLayoutTest.key(p.x() + d[0] * (r + 1), p.y(), p.z() + d[1] * (r + 1));
                was |= before.contains(k);
                is |= after.contains(k);
            }
            if (!was) offWalk++;
            else if (!is) {
                cut++;
                System.out.println("[LabyrinthForage] walled in: " + p);
            }
        }
        System.out.println("[LabyrinthForage] spots off the on-foot walk (jump / jetpack ledges): " + offWalk + " of " + plan.size());
        assertEquals(0, cut, cut + " spots are walled in by other forage");
    }
}
