package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.world.archipelago.PortalNetwork;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The Starlight Strand rift's way to the gate ({@link StrandGate}, SR2's own at 70 %): the Gordo sits on seal stones over a
 * shaft that drops into a pool; from the pool a player walks, never stepping up more than one block, up to the beam
 * door's hall side (and never round the door); from the door's far side over the slabs afloat to the gate's pads, and back up
 * from wherever one may fall into the void under them.
 */
class SsRiftPassageTest {
    @BeforeAll
    static void version() {
        net.minecraft.SharedConstants.tryDetectVersion();
    }

    /** Only the two feet of the Strand door's arch stop anyone, not its ring, its seal or its sill (StrandBeamDoorBlock.getCollisionShape). */
    private static boolean leg(String id) {
        int[] c = com.pryuan.mcslime.block.StrandBeamDoorData.CELLS[Integer.parseInt(id.replaceAll(".*part=(\\d+).*", "$1"))];
        return Math.abs(c[0]) == 3 && c[1] < 4;
    }

    private static boolean passable(String id) {
        return id == null || id.startsWith("mcslime:strand_beam_door") && !leg(id) || id.equals("minecraft:air") || id.equals("minecraft:cave_air") || id.startsWith("mcslime:labyrinth_prism_curtain")
                || id.startsWith("mcslime:story_portal") || id.startsWith("minecraft:light[") || id.startsWith("minecraft:water") || soft(id);
    }

    /** What grows there and stops nobody. */
    static boolean soft(String id) {
        return id.startsWith("mcslime:labyrinth_blue_ivy") || id.startsWith("mcslime:dream_wisteria") || id.endsWith("_tuft") || id.startsWith("mcslime:labyrinth_lamp_bloom")
                || id.startsWith("mcslime:labyrinth_shelf_fungus") || id.startsWith("mcslime:ss_spiral_shroom") || id.startsWith("mcslime:starlight_glow_shroom") || id.startsWith("mcslime:strand_roots");
    }

    /** Standing at (x, y, z): feet and head free, something solid underfoot (the pads are full blocks: you stand on them). */
    private static boolean stand(StoryStructureBuilder.TemplateGrid g, int x, int y, int z) {
        String below = g.idAt(x, y - 1, z), feet = g.idAt(x, y, z);
        boolean floor = below != null && (!passable(below) || below.startsWith("mcslime:story_portal") || below.startsWith("minecraft:water"));   // (one swims)
        return floor && passable(feet) && !String.valueOf(feet).startsWith("mcslime:story_portal") && passable(g.idAt(x, y + 1, z));
    }

    private static long key(int x, int y, int z) {
        return ((long) (x + 64) << 40) | ((long) (y + 64) << 20) | (z + 64);
    }

    /** Every place walkable from {@code start} in single steps up (drops of up to three). */
    private static Set<Long> walk(StoryStructureBuilder.TemplateGrid g, int[] start) {
        return walk(g, start, Set.of(), 3);
    }

    /** As above with drops of up to {@code drop}, never into the {@code shut} cells (a closed door's opening). */
    private static Set<Long> walk(StoryStructureBuilder.TemplateGrid g, int[] start, Set<Long> shut, int drop) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(start);
        seen.add(key(start[0], start[1], start[2]));
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c[0] + d[0], z = c[2] + d[1];
                if (x < 0 || z < 0 || x >= g.sx() || z >= g.sz()) continue;
                for (int dy = 1; dy >= -drop; dy--) {
                    if (dy < 0 && !passable(g.idAt(x, c[1] + dy + 1, z))) break;
                    int y = c[1] + dy;
                    if (dy == 1 && !passable(g.idAt(c[0], c[1] + 2, c[2]))) continue;   // head room for the step up
                    if (!stand(g, x, y, z) || shut.contains(key(x, y, z)) || shut.contains(key(x, y + 1, z))) continue;
                    if (seen.add(key(x, y, z))) q.add(new int[]{x, y, z});
                    break;
                }
            }
        }
        return seen;
    }

    /** Can a body three wide and three high get from the place to the pads, a step up at a time? Its middle walks, the cells round it may be a step higher. */
    private static boolean broad(StoryStructureBuilder.TemplateGrid g, int x0, int y0, int z0, List<int[]> pads) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>(List.of(new int[]{x0, y0, z0}));
        while (!q.isEmpty()) {
            int[] c = q.poll();
            if (pads.stream().anyMatch(p -> Math.abs(p[0] - c[0]) <= 1 && p[1] + 1 == c[1] && p[2] == c[2])) return true;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) for (int dy = 1; dy >= -1; dy--) {
                int x = c[0] + d[0], y = c[1] + dy, z = c[2] + d[1];
                boolean fits = stand(g, x, y, z);
                for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) for (int h = 1; h <= 3; h++) fits &= h == 3 && (a != 0 || b != 0) || passable(g.idAt(x + a, y + h, z + b));
                if (fits && seen.add(key(x, y, z))) q.add(new int[]{x, y, z});
            }
        }
        return false;
    }

    @Test
    void theShaftDropsIntoAPoolAndTheWayClimbsToTheGateInSingleSteps() {
        var g = StoryStructureBuilder.gridForTest("ss_labyrinth_rift_v2", 0);
        final int D = StrandGate.D, OX = StrandGate.OX;
        // the seal under the Gordo: within RiftWallBurst's reach (4 down from the Gordo's feet), round the hole
        List<int[]> seal = g.cellsOf("mcslime:ss_rift_seal");
        assertTrue(!seal.isEmpty(), "no seal under the Gordo");
        // the rest is the white crack in the wall behind (user 2026-12-20: kept, no use): at or above the Gordo's feet,
        // out of the burst's reach, and walled in behind its one-deep open lip
        int feet = (int) Math.floor(StoryStructureBuilder.RIFT_GORDO_Y) + D, wz = StoryStructureBuilder.RIFT_WALL_Z;
        for (int[] c : seal) {
            boolean underGordo = c[1] >= D + 2 && c[1] < feet && Math.hypot(c[0] + 0.5 - OX - 16, c[2] + 0.5 - 20.5) < 2;
            boolean inCrack = c[1] >= feet && c[2] > wz && c[2] <= wz + 3;
            assertTrue(underGordo || inCrack, "seal out of place at " + c[0] + "," + c[1] + "," + c[2]);
        }
        assertTrue(seal.stream().anyMatch(c -> c[1] >= feet), "the white crack is gone from the wall");
        // the burst reaches only below the Gordo's feet: the crack's stones never blow
        assertTrue(com.pryuan.mcslime.world.RiftWallBurst.REACH_UP < 0, "the Gordo's burst reaches up into the white crack");
        assertTrue(seal.stream().anyMatch(c -> c[1] < feet && c[1] >= feet - com.pryuan.mcslime.world.RiftWallBurst.REACH_DOWN), "the seal under the Gordo is out of the burst's reach");
        for (int x = 0; x < g.sx(); x++) for (int y = feet; y < g.sy(); y++)   // nothing open behind the crack
            assertTrue(!passable(g.idAt(x, y, wz + 4)) || g.idAt(x, y, wz + 4) == null, "the crack opens on something at " + x + "," + y);
        // under it, the shaft is open straight down into the pool
        for (int y = D + 1; y > StrandGate.PIT; y--)
            assertTrue(passable(g.idAt(OX + 16, y, 20)) && !String.valueOf(g.idAt(OX + 16, y, 20)).startsWith("minecraft:water"), "the shaft is blocked at y " + y);
        assertTrue(String.valueOf(g.idAt(OX + 16, StrandGate.PIT, 20)).startsWith("minecraft:water"), "no pool under the shaft");

        int[] door = g.cellsOf("mcslime:plort_door[").stream()
                .filter(c -> PortalNetwork.BEAM_STARLIGHT_LABYRINTH.equals(g.nbtAt(c[0], c[1], c[2]).getStringOr("GateId", ""))).findFirst().orElse(null);
        assertNotNull(door, "no beam door");
        // the door shut: its whole opening (the controller stands at its foot centre, across its axis)
        boolean acrossX = g.idAt(door[0], door[1], door[2]).contains("axis=x");
        Set<Long> shut = new HashSet<>();
        for (int a = -StrandGate.DOOR / 2; a <= StrandGate.DOOR / 2; a++) for (int h = 0; h <= StrandGate.DOOR; h++)
            shut.add(acrossX ? key(door[0] + a, door[1] + h, door[2]) : key(door[0], door[1] + h, door[2] + a));
        Set<Long> fromPool = walk(g, new int[]{OX + 16, StrandGate.PIT + 1, 20}, shut, 3);
        assertTrue(fromPool.contains(key(door[0] + 1, door[1], door[2])), "the beam door's hall side cannot be walked to from the pool");
        assertTrue(!fromPool.contains(key(door[0] - 1, door[1], door[2])), "the way round the beam door is open");

        List<int[]> pads = g.cellsOf("mcslime:story_portal");
        assertEquals(9, pads.size(), "one 3 x 3 portal");
        Set<Long> past = walk(g, new int[]{door[0] - 1, door[1], door[2]});
        assertTrue(pads.stream().anyMatch(p -> past.contains(key(p[0], p[1] + 1, p[2]))), "the gate's pads cannot be walked to from the beam door");
        assertTrue(pads.get(4)[1] < D - 10, "the gate stands well under the garden");
        // a Largo's width, three high, all the way from the foot of the climb to the pads
        assertTrue(broad(g, StrandGate.x(16), StrandGate.floorAt(16) + 1, (int) Math.floor(StrandGate.middle(16)), pads), "the way is too narrow for a Largo");

        // whoever falls between the slabs can climb out again
        Set<Long> out = new HashSet<>(past);
        Set<Long> fallen = walk(g, new int[]{door[0] - 1, door[1], door[2]}, Set.of(), 16);
        assertTrue(fallen.stream().filter(k -> (k >> 20 & 0xFFFFF) - 64 <= StrandGate.VOID + 2).count() > 100, "the void's floor is not reached");
        for (long k : fallen) {
            int[] at = {(int) (k >> 40) - 64, (int) (k >> 20 & 0xFFFFF) - 64, (int) (k & 0xFFFFF) - 64};
            if (out.contains(k)) continue;
            Set<Long> from = walk(g, at, Set.of(), 16);
            assertTrue(pads.stream().anyMatch(p -> from.contains(key(p[0], p[1] + 1, p[2]))), "no way up out of the void at u " + (StrandGate.UX - at[0]) + ", y " + at[1] + ", z " + at[2]);
            out.addAll(from);
        }
    }
}
