package com.pryuan.mcslime.world.labyrinth;

import com.pryuan.mcslime.world.labyrinth.LabyrinthWaterGatePlacer.Gate;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The water gates (LabyrinthWaterGatePlacer): SR2's rectangular ones each in a passage (the Main_B pair, upright and
 * upside down, at least), our round gate not placed for now; each face open, a passage (rectangular) or a wall (round) behind it, none in the story's way and the landing's
 * doorway open, and no two overlapping.
 */
class LabyrinthWaterGatePlacerTest {
    static LabyrinthLayout layout;
    static LabyrinthLayout.Sampler s;
    static List<Gate> gates;

    @BeforeAll
    static void build() {
        LabyrinthLayoutTest.build();
        layout = LabyrinthLayoutTest.layout;
        s = LabyrinthLayoutTest.s;
        gates = LabyrinthWaterGatePlacer.gates();
        for (Gate g : gates) System.out.println("GATE " + g + " backing " + LabyrinthWaterGatePlacer.backing(s, g));
    }

    private static boolean in(String module, Gate g) {
        return layout.modules().stream().anyMatch(m -> m.name().equals(module)
                && g.x() >= m.x0() && g.x() <= m.x1() && g.z() >= m.z0() && g.z() <= m.z1() && g.y() >= m.y0() && g.y() <= m.y1());
    }

    @Test
    void whereSr2HasThemAndOurRoundOne() {
        // the rectangular ones in passages (see eachOpenWithAWallOrAPassageBehindAndNoneOverlapping): at least the
        // Main_B pair, upright and upside down, in the gatehouse (or the hub hall)
        assertTrue(gates.stream().filter(g -> !g.disc() && !g.flip()).count() >= 1, "upright: " + gates);
        assertEquals(1, gates.stream().filter(g -> g.flip() && (in("water_gatehouse", g) || in("water_junction", g) || in("water_hub", g))).count(),
                "Main_B's upside-down gate: " + gates);
        // our round one: not placed for now (the user: 「圓形水閘先不放」), else one at most
        assertTrue(gates.stream().filter(LabyrinthWaterGatePlacer.Gate::disc).count() <= (LabyrinthWaterGatePlacer.PLACE_ROUND ? 1 : 0),
                "round gates: " + gates);
    }

    @Test
    void eachLeavesTheStoryAndTheWayThroughAlone() {
        var story = LabyrinthWaterGatePlacer.story(layout);
        for (Gate g : gates) assertTrue(LabyrinthWaterGatePlacer.clear(s, story, g), "in the story's way: " + g);
        // the arrival hall's round-headed doorway, the only way from the landing and the return gate into the hall,
        // stays open: no gate's doorway or lining in it (frame u 4..5 = z 446..445, |v| <= 4, 1..5 over the floor)
        int[] e = LabyrinthLayout.WATER_ENTRY;
        for (Gate g : gates) {
            var set = LabyrinthWaterGatePlacer.setting(s, g);
            for (int x = e[0] - 4; x <= e[0] + 4; x++)
                for (int z = e[2] - 5; z <= e[2] - 4; z++)
                    for (int y = e[1]; y <= e[1] + 4; y++)
                        assertTrue(!set.containsKey(net.minecraft.core.BlockPos.asLong(x, y, z)), g + " shuts the landing's doorway at " + x + "," + y + "," + z);
            for (int[] c : LabyrinthWaterGatePlacer.face(g))
                assertTrue(!(c[0] >= e[0] - 4 && c[0] <= e[0] + 4 && c[2] >= e[2] - 8 && c[2] <= e[2] - 4 && c[1] <= e[1] + 5),
                        g + " stands in front of the landing's doorway");
        }
    }

    @Test
    void eachSitsInADoorwayWithItsPassageBehind() {
        for (Gate g : gates) {
            var set = LabyrinthWaterGatePlacer.setting(s, g);
            long air = set.values().stream().filter(e -> e == LabyrinthWaterGatePlacer.Edit.AIR).count();
            long frame = set.values().stream().filter(e -> e == LabyrinthWaterGatePlacer.Edit.FRAME).count();
            System.out.println("SETTING " + g + " air " + air + " frame " + frame);
            assertTrue(g.disc() || frame > 0, "no frame round " + g);   // the round one's frame is the renderer's brass collar
            assertTrue(!set.containsKey(net.minecraft.core.BlockPos.asLong(g.x(), g.y(), g.z())), "the setting overwrites the anchor of " + g);
        }
        for (Gate g : gates)
            if (g.disc())
                assertTrue(LabyrinthWaterGatePlacer.setting(s, g).values().stream().filter(e -> e == LabyrinthWaterGatePlacer.Edit.AIR).count() > 100,
                        "no recess behind " + g);
            else assertTrue(LabyrinthWaterGatePlacer.passage(s, g) > 0, "no passage behind " + g);
    }

    @Test
    void eachOpenWithAWallOrAPassageBehindAndNoneOverlapping() {
        Set<Long> seen = new HashSet<>();
        for (Gate g : gates) {
            assertTrue(g.disc() ? LabyrinthWaterGatePlacer.backing(s, g) >= 0.8 : LabyrinthWaterGatePlacer.passage(s, g) > 0, "no wall or passage behind " + g);
            int blocked = 0;
            for (int[] c : LabyrinthWaterGatePlacer.face(g)) {
                if (s.at(c[0], c[1], c[2]) != null) blocked++;
                assertTrue(seen.add(net.minecraft.core.BlockPos.asLong(c[0], c[1], c[2])), "two gates overlap at " + c[0] + "," + c[1] + "," + c[2]);
            }
            assertTrue(blocked <= LabyrinthWaterGatePlacer.face(g).size() * 0.2, "rock through " + g + ": " + blocked);
        }
    }

    /**
     * No way round a shut rectangular gate (the user: 「門左右側不要漏洞」): with every gate's setting applied and the gate's
     * face shut, nothing open in front of it (the room before it, two rows up from its foot) reaches the passage behind
     * it, beside it, over it or under it, within a box round the gate (the passage may meet the room again far off).
     */
    @Test
    void noWayRoundAShutGate() {
        java.util.Map<Long, LabyrinthWaterGatePlacer.Edit> all = new java.util.HashMap<>();
        for (var m : LabyrinthWaterGatePlacer.settings().values()) all.putAll(m);
        int half = LabyrinthWaterGatePlacer.GATE_HALF, top = LabyrinthWaterGatePlacer.GATE_H - 1, P = LabyrinthWaterGatePlacer.PASSAGE;
        int travel = (int) com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity.TRAVEL;
        for (Gate g : gates) {
            if (g.disc()) continue;
            java.util.function.Predicate<int[]> pass = abk -> {
                if (Math.abs(abk[0]) <= half && abk[1] >= 0 && abk[1] <= top && abk[2] == 0) return false;   // the shut face
                int[] c = LabyrinthWaterGatePlacer.cell(g, abk[0], abk[1], abk[2]);
                var e = all.get(net.minecraft.core.BlockPos.asLong(c[0], c[1], c[2]));
                if (e != null) return e == LabyrinthWaterGatePlacer.Edit.AIR;
                return LabyrinthWaterGatePlacer.open(s, c[0], c[1], c[2]);
            };
            java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
            Set<String> seen = new HashSet<>();
            for (int a = -half; a <= half; a++) for (int b = 0; b <= 1; b++) {
                int[] c = {a, b, -1};
                if (pass.test(c) && seen.add(a + "," + b + ",-1")) q.add(c);
            }
            List<String> leaks = new java.util.ArrayList<>();
            int[][] D = {{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}};
            while (!q.isEmpty()) {
                int[] c = q.poll();
                if (c[2] >= 1 && Math.abs(c[0]) <= half && c[1] >= 0 && c[1] <= top) leaks.add(c[0] + "," + c[1] + "," + c[2]);
                for (int[] d : D) {
                    int[] n = {c[0] + d[0], c[1] + d[1], c[2] + d[2]};
                    if (Math.abs(n[0]) > half + 8 || n[1] < -travel - 2 || n[1] > top + travel + 5 || n[2] < -4 || n[2] > P + 3) continue;
                    if (seen.add(n[0] + "," + n[1] + "," + n[2]) && pass.test(n)) q.add(n);
                }
            }
            System.out.println("LEAK " + g + " " + leaks.size() + " " + leaks.stream().limit(12).toList());
            assertTrue(leaks.isEmpty(), "a way round the shut " + g + ": " + leaks.stream().limit(12).toList());
        }
    }
}
