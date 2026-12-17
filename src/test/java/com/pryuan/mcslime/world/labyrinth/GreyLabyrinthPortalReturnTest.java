package com.pryuan.mcslime.world.labyrinth;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 光影 session: the Grey Labyrinth Portal is one-way (SR2), and #171's "right-click inside to go home" is gone. So a
 * player who has burst no Gordo must still have a way out: the return gates in the Lava Depths and Waterworks arrival
 * caves stand with no flag behind them, and the portal's landing in the Sky walks to a way out with every mechanism
 * (puzzle doors, Shadow doors, Gordo pads) still shut.
 */
class GreyLabyrinthPortalReturnTest {
    @BeforeAll
    static void build() {
        LabyrinthLayoutTest.build();
    }

    @Test
    void theArrivalCaveReturnGatesNeedNoGordo() {
        long lava = LabyrinthLayoutTest.layout.warps().stream().filter(w -> LabyrinthLayout.Warp.EXIT_ENTRY_LAVA.equals(w.exit())).count();
        long water = LabyrinthLayoutTest.layout.warps().stream().filter(w -> LabyrinthLayout.Warp.EXIT_ENTRY_WATER.equals(w.exit())).count();
        assertEquals(1, lava, "the Lava Depths return gate");
        assertEquals(1, water, "the Waterworks return gate");
        // a gate is a mechanism only if the layout lists one on its pad: these are plain stone and light, always open
        for (LabyrinthLayout.Warp w : LabyrinthLayoutTest.layout.warps()) {
            if (!w.exits()) continue;
            for (LabyrinthLayout.Mech m : LabyrinthLayoutTest.layout.mechs()) {
                assertTrue(Math.abs(m.x() - w.x()) > 1 || Math.abs(m.z() - w.z()) > 1 || Math.abs(m.y() - w.y()) > 12,
                        w.name() + " has a mechanism on it: " + m);
            }
        }
        // the gates' own walk-through (LabyrinthLayoutTest) runs from each arrival point with every mechanism shut
        for (int[] entry : new int[][]{LabyrinthLayout.LAVA_ENTRY, LabyrinthLayout.WATER_ENTRY}) {
            Set<Long> r = LabyrinthLayoutTest.walk(entry, LabyrinthLayoutTest.mechCells);
            LabyrinthLayout.Warp gate = LabyrinthLayoutTest.layout.warps().stream()
                    .filter(w -> Math.abs(w.x() - entry[0]) + Math.abs(w.z() - entry[2]) < 20).findFirst().orElseThrow();
            assertTrue(r.contains(LabyrinthLayoutTest.key(gate.x(), gate.y() + 1, gate.z() - 1))
                    || r.contains(LabyrinthLayoutTest.key(gate.x(), gate.y() + 1, gate.z() + 1)), "cannot walk to " + gate.name());
        }
    }

    @Test
    void thePortalLandingWalksToAWayOutWithEveryMechanismShut() {
        int[] l = LabyrinthLayout.PORTAL_LANDING;
        int[] start = {l[0], l[1] + 1, l[2]};
        assertTrue(LabyrinthLayoutTest.standable(start[0], start[1], start[2], LabyrinthLayoutTest.mechCells), "the landing is not standable");
        Set<Long> r = LabyrinthLayoutTest.walk(start, LabyrinthLayoutTest.mechCells);
        StringBuilder reached = new StringBuilder();
        for (LabyrinthLayout.Warp w : LabyrinthLayoutTest.layout.warps()) {
            if (!w.exits()) continue;
            int fx = w.opensNorthSouth() ? 0 : 1, fz = w.opensNorthSouth() ? 1 : 0;
            for (int f : new int[]{-1, 1, -2, 2}) {
                if (r.contains(LabyrinthLayoutTest.key(w.x() + fx * f, w.y() + 1, w.z() + fz * f))) {
                    reached.append(w.name()).append(' ');
                    break;
                }
            }
        }
        System.out.println("[GreyLabyrinthPortalReturnTest] from the portal landing, with every mechanism shut, a player walks to: " + reached);
        assertTrue(reached.length() > 0, "from the portal landing no way out can be walked to with every mechanism shut");
    }
}
