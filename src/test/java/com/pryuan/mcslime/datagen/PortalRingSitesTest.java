package com.pryuan.mcslime.datagen;

import static org.junit.jupiter.api.Assertions.*;

import com.pryuan.mcslime.block.PortalRingShape;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The overworld's zone portals lie in SR2's great ring: the ring is whole, on solid ground level with the pads, and open above. */
class PortalRingSitesTest {
    @ParameterizedTest
    @CsvSource({"rf_pink_geyser_ledge,22,5,49,false", "rf_cotton_cave,24,5,57,false", "ev_ember_arrival,12,2,12,false", "ss_starlight_arrival,12,2,12,false",
            "ev_tabby_plateau,15,24,15,false", "pb_saber_return,29,1,29,false", "pb_saber_return,29,1,62,true",
            "ss_ringtail_terrace,26,12,24,false"})
    void theRingIsWhole(String id, int cx, int y, int cz, boolean small) {
        StoryStructureBuilder.TemplateGrid g = StoryStructureBuilder.gridForTest(id, 0);
        int r = PortalRingShape.REACH;
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            String at = g.idAt(cx + dx, y + 1, cz + dz), under = g.idAt(cx + dx, y, cz + dz), where = id + " " + dx + "," + dz + ": ";
            if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                String pad = g.idAt(cx + dx, y, cz + dz), hidden = g.idAt(cx + dx, y - 1, cz + dz);
                assertTrue("mcslime:story_portal".equals(pad) || "mcslime:story_portal".equals(hidden), where + pad);
                assertTrue(at == null || at.endsWith("air"), where + at);
            } else if (PortalRingShape.used(small, dx, dz)) {
                assertEquals("mcslime:portal_ring[small=" + small + ",x=" + (dx + r) + ",z=" + (dz + r) + "]", at, where);
                assertTrue(under != null && !under.endsWith("air") && !under.contains("portal_ring"), where + "stands on " + under);
                for (int k = 2; k <= 3; k++) {
                    String over = g.idAt(cx + dx, y + k, cz + dz);
                    assertTrue(over == null || over.endsWith("air"), where + "under " + over);
                }
            }
        }
    }

    /** The Starlight switch in the Cotton Gordo's hollow stands free: a dais five blocks across fits under it, with room to walk round the front. */
    @Test
    void theCottonSwitchHasRoomForADais() {
        StoryStructureBuilder.TemplateGrid g = StoryStructureBuilder.gridForTest("rf_cotton_cave", 0);
        var switches = g.cellsOf("mcslime:portal_switch");
        assertEquals(1, switches.size());
        int[] at = switches.get(0);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (dx * dx + dz * dz > 6) continue;
            String floor = g.idAt(at[0] + dx, at[1] - 1, at[2] + dz), where = dx + "," + dz + ": ";
            assertTrue(floor != null && !floor.endsWith("air"), where + "floor " + floor);
            for (int k = dx == 0 && dz == 0 ? 2 : 0; k <= (dz >= 0 ? 2 : 1); k++) {   // the roof comes down to two blocks behind it
                String over = g.idAt(at[0] + dx, at[1] + k, at[2] + dz);
                assertTrue(over != null && over.endsWith("air"), where + "+" + k + " " + over);
            }
        }
    }
}
