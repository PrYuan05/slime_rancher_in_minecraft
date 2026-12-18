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
 * The water gates (LabyrinthWaterGatePlacer): two SR2 gates side by side on the Waterworks arrival hall's end wall, one
 * in the hub hall and an upside-down one beside it for Main_B, our round gate in the hub hall; each face open (the arrival hall's
 * run into the rock under its ceiling a little), a wall behind it,
 * and no two overlapping.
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
        assertEquals(2, gates.stream().filter(g -> !g.disc() && in("water_entry_cave", g)).count(), "arrival hall: " + gates);
        assertEquals(1, gates.stream().filter(g -> g.disc() && in("water_hub", g)).count(), "round gate: " + gates);
        assertTrue(gates.stream().filter(g -> !g.disc() && !g.flip() && in("water_hub", g)).count() >= 1, "hub: " + gates);
        assertEquals(1, gates.stream().filter(Gate::flip).count(), "Main_B's upside-down gate: " + gates);
        assertEquals(5, gates.size(), gates.toString());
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
            assertTrue(LabyrinthWaterGatePlacer.setting(s, g).values().stream().filter(e -> e == LabyrinthWaterGatePlacer.Edit.AIR).count() > 100,
                    "no passage behind " + g);
    }

    @Test
    void eachOpenWithAWallBehindAndNoneOverlapping() {
        Set<Long> seen = new HashSet<>();
        for (Gate g : gates) {
            assertTrue(LabyrinthWaterGatePlacer.backing(s, g) >= 0.8, "no wall behind " + g);
            int blocked = 0;
            for (int[] c : LabyrinthWaterGatePlacer.face(g)) {
                if (s.at(c[0], c[1], c[2]) != null) blocked++;
                assertTrue(seen.add(net.minecraft.core.BlockPos.asLong(c[0], c[1], c[2])), "two gates overlap at " + c[0] + "," + c[1] + "," + c[2]);
            }
            assertTrue(blocked <= LabyrinthWaterGatePlacer.face(g).size() * 0.2, "rock through " + g + ": " + blocked);
        }
    }
}
