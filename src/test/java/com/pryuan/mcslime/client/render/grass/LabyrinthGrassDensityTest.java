package com.pryuan.mcslime.client.render.grass;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The Grey Labyrinth's lawns are a thick carpet (user: 在這個dimension GPU草要修顏色與茂密度): every grass top there
 * grows at least three quarters of the density, while the islands' meadows keep their clumps and bare spots.
 */
class LabyrinthGrassDensityTest {
    private static final int DENSITY = 32;

    @Test
    void labyrinthGroundIsNeverBareOrThin() {
        for (int x = -200; x < 200; x += 3) {
            for (int z = -200; z < 200; z += 3) {
                int n = GrassBladeRenderer.groundBladesAt(x, z, DENSITY, true);
                assertTrue(n >= Math.round(DENSITY * 0.75F), "thin Labyrinth grass at " + x + "," + z + ": " + n);
                assertTrue(n <= DENSITY);
            }
        }
    }

    @Test
    void labyrinthGroundIsDenserThanTheIslandsOnAverage() {
        long lab = 0, isle = 0;
        for (int x = -200; x < 200; x += 3) {
            for (int z = -200; z < 200; z += 3) {
                lab += GrassBladeRenderer.groundBladesAt(x, z, DENSITY, true);
                isle += GrassBladeRenderer.groundBladesAt(x, z, DENSITY, false);
                assertTrue(GrassBladeRenderer.groundBladesAt(x, z, DENSITY, true) >= GrassBladeRenderer.groundBladesAt(x, z, DENSITY, false));
            }
        }
        assertTrue(lab > isle, "Labyrinth " + lab + " vs islands " + isle);
    }
}
