package com.pryuan.mcslime.datagen;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Every story structure's plort doors and statues, in every layout (the user: doors stood edgewise in their passages
 * like a wall, and statues should face the way their door faces out).
 * <ul>
 *   <li>a door's {@code axis} runs across its passage: the way through it (along its normal) is open on both sides,
 *       and the wall carries on past both ends of the slab, so the slab sits in the wall and you go through it;</li>
 *   <li>a statue faces its door's outer side: the door's normal, toward the side the statue stands on; the vault's
 *       statues have no door and face their floor seal instead.</li>
 * </ul>
 * Fill blocks a structure's processor list skips (the kit's rock is there in the world) count as either.
 */
class StoryDoorsTest {
    /** Template fill the world never sees (processor list block_ignore): the terrain kit's own rock or cave is there. */
    private static final Set<String> KIT_FILL = Set.of("minecraft:dripstone_block", "minecraft:smooth_basalt",
            "minecraft:smooth_sandstone", "minecraft:calcite", "minecraft:water");

    @BeforeAll
    static void version() {
        net.minecraft.SharedConstants.tryDetectVersion();
    }

    private static boolean open(String id) {
        if (id == null) return true;   // outside the template: the world's own ground (checked by the route tests)
        String b = id.contains("[") ? id.substring(0, id.indexOf('[')) : id;
        return b.equals("minecraft:air") || b.equals("minecraft:cave_air") || b.equals("minecraft:light") || KIT_FILL.contains(b)
                || b.contains("grass") && !b.endsWith("_block") || b.contains("shroom") || b.contains("tuft") || b.contains("flower")
                || b.equals("mcslime:plort_door") || b.equals("mcslime:plort_door_part") || b.contains("moondew")
                || b.equals("mcslime:story_portal");   // a pad: walked over
    }

    private static boolean wall(String id) {
        if (id == null) return false;
        String b = id.contains("[") ? id.substring(0, id.indexOf('[')) : id;
        return KIT_FILL.contains(b) || !(b.equals("minecraft:air") || b.equals("minecraft:cave_air") || b.equals("minecraft:light"));
    }

    private static List<String> layoutsOf(String id) {
        return Arrays.asList(StoryStructureBuilder.STATUE_STORY_IDS).contains(id) ? List.of("", "_b", "_c") : List.of("");
    }

    @Test
    void everyDoorSpansItsPassageAndSitsInAWall() {
        int doors = 0;
        for (String id : StoryStructureBuilder.OVERWORLD_STORY_IDS) for (int v = 0; v < layoutsOf(id).size(); v++) {
            var g = StoryStructureBuilder.gridForTest(id, v);
            for (int[] d : g.cellsOf("mcslime:plort_door[")) {
                doors++;
                String at = id + layoutsOf(id).get(v) + " door at " + d[0] + "," + d[1] + "," + d[2];
                boolean alongX = g.idAt(d[0], d[1], d[2]).contains("axis=x");
                int nx = alongX ? 0 : 1, nz = alongX ? 1 : 0, ax = alongX ? 1 : 0, az = alongX ? 0 : 1;
                for (int side : new int[]{-1, 1}) for (int o = 1; o <= 2; o++) for (int h = 0; h <= 2; h++) {
                    String c = g.idAt(d[0] + side * o * nx, d[1] + h, d[2] + side * o * nz);
                    assertTrue(open(c), at + ": the way through is blocked " + (side * o) + " out, " + h + " up by " + c
                            + " (the slab spans the passage the wrong way?)");
                }
                for (int end : new int[]{-1, 1}) for (int h = 0; h <= 4; h++) {
                    String c = g.idAt(d[0] + end * 3 * ax, d[1] + h, d[2] + end * 3 * az);
                    assertTrue(wall(c), at + ": no wall past the slab's end " + (end * 3) + ", " + h + " up (" + c + ")");
                }
            }
        }
        assertTrue(doors >= 10, "only " + doors + " doors found");
    }

    @Test
    void everyStatueFacesItsDoorsOuterSide() {
        int statues = 0;
        for (String id : StoryStructureBuilder.STATUE_STORY_IDS) for (int v = 0; v < 3; v++) {
            var g = StoryStructureBuilder.gridForTest(id, v);
            List<int[]> doors = g.cellsOf("mcslime:plort_door[");
            List<int[]> seals = g.cellsOf("mcslime:vault_seal_core");
            for (int[] s : g.cellsOf("mcslime:plort_statue[")) {
                String gate = g.nbtAt(s[0], s[1], s[2]).getStringOr("GateId", "");
                int[] seal = seals.stream().filter(c -> gate.equals(g.nbtAt(c[0], c[1], c[2]).getStringOr("GateId", ""))).findFirst().orElse(null);
                if (seal != null) {   // the vault: no door, the statues stand round its floor seal and face it
                    double dx = seal[0] - s[0], dz = seal[2] - s[2];
                    String want = Math.abs(dx) >= Math.abs(dz) ? (dx > 0 ? "east" : "west") : (dz > 0 ? "south" : "north");
                    assertTrue(g.idAt(s[0], s[1], s[2]).contains("facing=" + want), id + " layout " + v + ": statue at " + Arrays.toString(s)
                            + " should face its seal (" + want + ")");
                    statues++;
                    continue;
                }
                int[] door = doors.stream().filter(d -> gate.equals(g.nbtAt(d[0], d[1], d[2]).getStringOr("GateId", ""))).findFirst().orElse(null);
                assertNotNull(door, id + " layout " + v + ": statue at " + Arrays.toString(s) + " has no door with gate " + gate);
                boolean alongX = g.idAt(door[0], door[1], door[2]).contains("axis=x");
                String want = StoryStructureBuilder.statueFacing(new int[]{s[0], s[2]}, door[0] + 0.5, door[2] + 0.5, alongX);
                String got = g.idAt(s[0], s[1], s[2]);
                assertTrue(got.contains("facing=" + want), id + " layout " + v + ": statue at " + Arrays.toString(s) + " is " + got
                        + ", its door faces " + want + " on its side");
                double lateral = alongX ? s[0] + 0.5 - (door[0] + 0.5) : s[2] + 0.5 - (door[2] + 0.5);
                if (s[1] >= door[1] + 6) {   // on a shelf over the door (the rock cavern's middle Boom): the way under it stays open, as high as the door
                    for (int across = -1; across <= 1; across++) for (int h = 0; h <= 4; h++) {
                        String c = g.idAt(alongX ? door[0] + across : s[0], door[1] + h, alongX ? s[2] : door[2] + across);
                        assertTrue(open(c), id + " layout " + v + ": " + c + " under the statue over the door at " + Arrays.toString(s) + " blocks the way, " + h + " up");
                    }
                } else assertTrue(Math.abs(lateral) > 2.5, id + " layout " + v + ": statue at " + Arrays.toString(s) + " stands in the way through its door");
                // and the facing is the door's normal (not along the wall)
                assertTrue(alongX ? want.equals("north") || want.equals("south") : want.equals("east") || want.equals("west"));
                statues++;
            }
        }
        assertTrue(statues >= 12, "only " + statues + " statues found");
    }
}
