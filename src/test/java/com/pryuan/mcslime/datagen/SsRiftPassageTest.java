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
 * The Starlight Strand rift's climbing passage (SR2 7:40, t=27605-27636): from the beam door a player walks, never
 * stepping up more than one block, through the dark blue cave to the gate's pads; the passage is lined in cave rock.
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

    /** Standing at (x, y, z): feet and head free (a thin pad underfoot counts as free), something solid under that. */
    private static boolean stand(StoryStructureBuilder.TemplateGrid g, int x, int y, int z) {
        String below = g.idAt(x, y - 1, z);
        return below != null && !passable(below) && passable(g.idAt(x, y, z)) && passable(g.idAt(x, y + 1, z));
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
                if (x <= door[0] && c[1] <= doorFoot + 3) continue;   // the passage side of the door only (it doubles back above the room)
                for (int dy = 1; dy >= -3; dy--) {   // a step up of one block at most; a drop of up to three
                    int y = c[1] + dy;
                    if (dy == 1 && !passable(g.idAt(c[0], c[1] + 2, c[2]))) continue;   // head room for the step up
                    if (!stand(g, x, y, z)) continue;
                    if (seen.add(key(x, y, z))) q.add(new int[]{x, y, z});
                    break;
                }
            }
        }
        boolean onPads = pads.stream().anyMatch(p -> seen.contains(key(p[0], p[1], p[2])));
        assertTrue(onPads, "the gate's pads cannot be walked to from the beam door in single steps (reached up to y " + maxY + ")");
        int[] mid = pads.get(4);
        assertTrue(mid[1] - start[1] >= 6, "the passage climbs at least 6 blocks to the gate: " + (mid[1] - start[1]));
        long rock = g.cellsOf("mcslime:ss_cave_rock").size();
        assertTrue(rock > 300, "the passage is lined with dark blue cave rock: " + rock);
    }
}
