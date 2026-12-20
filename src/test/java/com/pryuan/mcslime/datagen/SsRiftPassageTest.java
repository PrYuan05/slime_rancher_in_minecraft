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
 * The Starlight Strand rift's way to the gate, SR2's scene files scaled down (user 2026-12-20 "Compact"): the Gordo sits on seal stones over a
 * shaft that drops into a pool; from the pool a player walks, never stepping up more than one block, up to the beam
 * door's hall side (and never round the door); from the door's far side over the fallen slabs to the gate's pads.
 */
class SsRiftPassageTest {
    @BeforeAll
    static void version() {
        net.minecraft.SharedConstants.tryDetectVersion();
    }

    private static boolean passable(String id) {
        return id == null || id.equals("minecraft:air") || id.equals("minecraft:cave_air") || id.startsWith("mcslime:labyrinth_prism_curtain")
                || id.contains("lantern") || id.contains("glow_lichen") || id.startsWith("mcslime:story_portal") || id.contains("shroom")
                || id.contains("iron_chain") || id.contains("amethyst_bud") || id.contains("amethyst_cluster") || id.startsWith("minecraft:light")
                || id.startsWith("minecraft:water") || id.startsWith("minecraft:candle");
    }

    /** Standing at (x, y, z): feet and head free, something solid underfoot (the pads are full blocks: you stand on them). */
    private static boolean stand(StoryStructureBuilder.TemplateGrid g, int x, int y, int z) {
        String below = g.idAt(x, y - 1, z), feet = g.idAt(x, y, z);
        boolean floor = below != null && (!passable(below) || below.startsWith("mcslime:story_portal"));
        return floor && passable(feet) && !String.valueOf(feet).startsWith("mcslime:story_portal") && passable(g.idAt(x, y + 1, z));
    }

    private static long key(int x, int y, int z) {
        return ((long) (x + 64) << 40) | ((long) (y + 64) << 20) | (z + 64);
    }

    /** Every place walkable from {@code start} in single steps up (drops of up to three). */
    private static Set<Long> walk(StoryStructureBuilder.TemplateGrid g, int[] start) {
        return walk(g, start, Set.of());
    }

    /** As above, never into the {@code shut} cells (a closed door's opening). */
    private static Set<Long> walk(StoryStructureBuilder.TemplateGrid g, int[] start, Set<Long> shut) {
        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(start);
        seen.add(key(start[0], start[1], start[2]));
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c[0] + d[0], z = c[2] + d[1];
                if (x < 0 || z < 0 || x >= g.sx() || z >= g.sz()) continue;
                for (int dy = 1; dy >= -3; dy--) {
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

    @Test
    void theShaftDropsIntoAPoolAndTheWayClimbsToTheGateInSingleSteps() {
        var g = StoryStructureBuilder.gridForTest("ss_labyrinth_rift", 0);
        final int D = StoryStructureBuilder.SS_RIFT_DEPTH;
        // the seal under the Gordo: within RiftWallBurst's reach (4 down from the Gordo's feet), round the hole
        List<int[]> seal = g.cellsOf("mcslime:ss_rift_seal");
        assertTrue(!seal.isEmpty(), "no seal under the Gordo");
        // the rest is the white crack in the wall behind (user 2026-12-20: kept, no use): at or above the Gordo's feet,
        // out of the burst's reach, and walled in behind its one-deep open lip
        int feet = (int) Math.floor(StoryStructureBuilder.RIFT_GORDO_Y) + D, wz = StoryStructureBuilder.RIFT_WALL_Z;
        for (int[] c : seal) {
            boolean underGordo = c[1] >= D + 2 && c[1] < feet && Math.hypot(c[0] + 0.5 - 16, c[2] + 0.5 - 20.5) < 2;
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
        for (int y = D + 1; y >= StoryStructureBuilder.SS_PIT_FLOOR; y--)
            assertTrue(passable(g.idAt(16, y, 20)) && !String.valueOf(g.idAt(16, y, 20)).startsWith("minecraft:water"), "the shaft is blocked at y " + y);
        assertTrue(String.valueOf(g.idAt(16, StoryStructureBuilder.SS_PIT_FLOOR - 1, 20)).startsWith("minecraft:water"), "no pool under the shaft");

        int[] door = g.cellsOf("mcslime:plort_door[").stream()
                .filter(c -> PortalNetwork.BEAM_STARLIGHT_LABYRINTH.equals(g.nbtAt(c[0], c[1], c[2]).getStringOr("GateId", ""))).findFirst().orElse(null);
        assertNotNull(door, "no beam door");
        // the door shut: its whole 3 x 3 opening (the controller stands at its foot centre, across its axis)
        boolean acrossX = g.idAt(door[0], door[1], door[2]).contains("axis=x");
        Set<Long> shut = new HashSet<>();
        for (int a = -1; a <= 1; a++) for (int h = 0; h <= 2; h++)
            shut.add(acrossX ? key(door[0] + a, door[1] + h, door[2]) : key(door[0], door[1] + h, door[2] + a));
        Set<Long> fromPool = walk(g, new int[]{16, StoryStructureBuilder.SS_PIT_FLOOR - 1, 20}, shut);
        assertTrue(fromPool.contains(key(door[0] - 1, door[1], door[2])), "the beam door's hall side cannot be walked to from the pool");
        assertTrue(!fromPool.contains(key(door[0] + 1, door[1], door[2])), "the way round the beam door is open");

        List<int[]> pads = g.cellsOf("mcslime:story_portal");
        assertEquals(9, pads.size(), "one 3 x 3 portal");
        Set<Long> past = walk(g, new int[]{door[0] + 1, door[1], door[2]});
        assertTrue(pads.stream().anyMatch(p -> past.contains(key(p[0], p[1] + 1, p[2]))), "the gate's pads cannot be walked to from the beam door");
        assertTrue(pads.get(4)[1] < D - 10, "the gate stands well under the garden");
    }
}
