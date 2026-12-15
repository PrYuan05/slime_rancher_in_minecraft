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
 * The Starlight Strand rift's way to the gate (SR2 7:40, t=27605-27636; user: underground, a big cave): from the beam
 * door a player walks, never stepping up more than one block, down through the dark cave and up its terraces to the
 * gate's pads (and so back again); the way is lined in cave rock.
 */
class SsRiftPassageTest {
    @BeforeAll
    static void version() {
        net.minecraft.SharedConstants.tryDetectVersion();
    }

    private static boolean passable(String id) {
        return id == null || id.equals("minecraft:air") || id.equals("minecraft:cave_air") || id.startsWith("mcslime:labyrinth_prism_curtain")
                || id.contains("lantern") || id.contains("glow_lichen") || id.startsWith("mcslime:story_portal") || id.contains("shroom")
                || id.contains("iron_chain") || id.contains("amethyst_bud") || id.contains("amethyst_cluster") || id.startsWith("minecraft:light");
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

    @Test
    void thePassageClimbsToTheGateInSingleSteps() {
        var g = StoryStructureBuilder.gridForTest("ss_labyrinth_rift", 0);
        int[] door = g.cellsOf("mcslime:plort_door[").stream()
                .filter(c -> PortalNetwork.BEAM_STARLIGHT_LABYRINTH.equals(g.nbtAt(c[0], c[1], c[2]).getStringOr("GateId", ""))).findFirst().orElse(null);
        assertNotNull(door, "no beam door");
        List<int[]> pads = g.cellsOf("mcslime:story_portal");
        assertEquals(9, pads.size(), "one 3 x 3 portal");
        int doorFoot = g.cellsOf("mcslime:plort_door[").stream().mapToInt(c -> c[1]).min().orElseThrow();
        int[] start = {door[0] + 1, doorFoot, door[2]};
        assertTrue(stand(g, start[0], start[1], start[2]), "no standing room just past the beam door at " + start[0] + "," + start[1] + "," + start[2]);

        Set<Long> seen = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(start);
        seen.add(key(start[0], start[1], start[2]));
        int maxY = start[1];
        while (!q.isEmpty()) {
            int[] c = q.poll();
            maxY = Math.max(maxY, c[1]);
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c[0] + d[0], z = c[2] + d[1];
                if (x < 0 || z < 0 || x >= g.sx() || z >= g.sz()) continue;
                if (x <= door[0] && c[1] >= doorFoot - 2) continue;   // the passage side of the door only (the cave runs on under the room)
                for (int dy = 1; dy >= -3; dy--) {   // a step up of one block at most; a drop of up to three
                    int y = c[1] + dy;
                    if (dy == 1 && !passable(g.idAt(c[0], c[1] + 2, c[2]))) continue;   // head room for the step up
                    if (!stand(g, x, y, z)) continue;
                    if (seen.add(key(x, y, z))) q.add(new int[]{x, y, z});
                    break;
                }
            }
        }
        boolean onPads = pads.stream().anyMatch(p -> seen.contains(key(p[0], p[1] + 1, p[2])));
        assertTrue(onPads, "the gate's pads cannot be walked to from the beam door in single steps (reached up to y " + maxY + ")");
        int[] mid = pads.get(4);
        assertTrue(start[1] - mid[1] >= 15, "the way goes well underground to the gate: " + (start[1] - mid[1]));
        assertTrue(mid[1] - StoryStructureBuilder.SS_CAVE_FLOOR >= 4, "the cave floor climbs in terraces to the gate");
        assertTrue(mid[1] < StoryStructureBuilder.SS_RIFT_DEPTH - 6, "the gate stands underground, under the garden");
        long rock = g.cellsOf("mcslime:ss_cave_rock").size();
        assertTrue(rock > 600, "the passage is lined with dark blue cave rock: " + rock);
    }
}
