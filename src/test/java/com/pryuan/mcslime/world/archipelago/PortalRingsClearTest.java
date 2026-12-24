package com.pryuan.mcslime.world.archipelago;

import static org.junit.jupiter.api.Assertions.*;

import com.pryuan.mcslime.world.terrain.TreePlan;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The terrain knows where the great portal rings will lie, and keeps its trees off them. */
class PortalRingsClearTest {
    /** The seven rings as measured in the game on seed 777 (the overworld_portals photos). */
    @Test
    void theRingsAreWhereTheGameBuildsThem() {
        int[][] seen = {{-175, -214}, {167, 248}, {-844, -492}, {844, 788}, {-879, -1071}, {-12, -1755}, {-12, -1735}};
        int[][] said = ArchipelagoTerrain.portalRings(777);
        assertEquals(seen.length, said.length);
        for (int i = 0; i < seen.length; i++) assertArrayEquals(seen[i], said[i], "ring " + i);
    }

    @Test
    void noFruitTreeStandsWhereItsCrownCoversARing() {
        for (long seed : new long[]{777, 12345, -42}) {
            ArchipelagoTerrain.bind(seed);
            for (int[] r : ArchipelagoTerrain.portalRings(seed)) {
                List<TreePlan.Site> near = new ArrayList<>();
                for (int cx = (r[0] - 16) >> 4; cx <= (r[0] + 16) >> 4; cx++) {
                    for (int cz = (r[1] - 16) >> 4; cz <= (r[1] + 16) >> 4; cz++) ArchipelagoTerrain.fruitTrees(cx, cz, near::add);
                }
                for (TreePlan.Site t : near) {
                    assertTrue(Math.hypot(t.x() - r[0] - 0.5, t.z() - r[1] - 0.5) >= 13, seed + ": a " + t.fruit() + " tree at " + t.x() + " " + t.z());
                }
            }
        }
    }
}
