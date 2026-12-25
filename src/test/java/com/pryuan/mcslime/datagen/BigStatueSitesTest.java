package com.pryuan.mcslime.datagen;

import static org.junit.jupiter.api.Assertions.*;

import com.pryuan.mcslime.block.PlortStatuePartBlock;
import java.util.Arrays;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The statues as big as SR2's: a whole body on a whole floor, open before its face, away from its door's way and from the Gordo. */
class BigStatueSitesTest {
    @BeforeAll
    static void version() {
        net.minecraft.SharedConstants.tryDetectVersion();
    }

    private static boolean open(String id) {
        return id == null || StoryStructureBuilder.isOpen(id) || id.startsWith("minecraft:light[");
    }

    @Test
    void everyBigStatueStandsWholeAndCanBeSeen() {
        int statues = 0;
        for (String id : new String[]{"rf_phosphor_rift", "ss_honey_cave", "ss_flutter_ledge",
                "ev_batty_door", "ev_angler_door", "ss_honey_door", "ss_pink_door", "ss_angler_door", "ss_flutter_wall",
                "ss_hunter_door", "ss_rock_door"}) for (int layout = 0; layout < 3; layout++) {
            var g = StoryStructureBuilder.gridForTest(id, layout);
            int parts = g.cellsOf("mcslime:plort_statue_part[").size(), here = 0;
            for (int[] s : g.cellsOf("mcslime:plort_statue[")) {
                String at = id + " layout " + layout + " statue at " + Arrays.toString(s) + ": ";
                assertEquals(PlortStatuePartBlock.SCALE, g.nbtAt(s[0], s[1], s[2]).getFloatOr("Scale", 1), at + "size");
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    String floor = g.idAt(s[0] + dx, s[1] - 1, s[2] + dz);
                    assertTrue(floor != null && !open(floor) && !floor.contains("shroom") && !floor.contains("flower"), at + "stands on " + floor);
                    for (int dy = 0; dy <= 2; dy++) if (dx != 0 || dy != 0 || dz != 0)
                        assertEquals("mcslime:plort_statue_part[x=" + (dx + 1) + ",y=" + dy + ",z=" + (dz + 1) + "]", g.idAt(s[0] + dx, s[1] + dy, s[2] + dz), at + "body");
                }
                String own = g.idAt(s[0], s[1], s[2]);
                int fx = own.contains("east") ? 1 : own.contains("west") ? -1 : 0, fz = own.contains("south") ? 1 : own.contains("north") ? -1 : 0;
                for (int out = 2; out <= 3; out++) for (int k = -1; k <= 1; k++) for (int dy = 0; dy <= 2; dy++) {
                    String c = g.idAt(s[0] + out * fx + k * fz, s[1] + dy, s[2] + out * fz + k * fx);
                    assertTrue(open(c), at + "looks into " + c);
                }
                here++;
            }
            assertEquals(26 * here, parts, id + " layout " + layout + ": body cells without a statue");
            for (int[] d : g.cellsOf("mcslime:plort_door[")) {     // a body never stands before its door's opening
                boolean x = g.idAt(d[0], d[1], d[2]).contains("axis=x");
                for (int a = -2; a <= 2; a++) for (int o = -4; o <= 4; o++) for (int h = 0; h <= 4; h++) {
                    String c = x ? g.idAt(d[0] + a, d[1] + h, d[2] + o) : g.idAt(d[0] + o, d[1] + h, d[2] + a);
                    assertFalse(c != null && c.contains("plort_statue"), id + " layout " + layout + ": a statue before the door at " + Arrays.toString(d));
                }
            }
            statues += here;
        }
        assertEquals(36, statues);
    }
}
