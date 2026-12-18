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
 * upside down, at least), our round gate on a wall of the hub hall (or the arrival hall when the hub hall has no room
 * left); each face open, a passage (rectangular) or a wall (round) behind it, none in the story's way and the landing's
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
        // our round one only where a wall has room for it clear of the story, the great pipes and the ways through (the
        // Waterworks has none at present: it is not placed)
        assertTrue(gates.stream().filter(LabyrinthWaterGatePlacer.Gate::disc).count() <= 1, "round gates: " + gates);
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
}
