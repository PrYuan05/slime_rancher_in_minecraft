package com.pryuan.mcslime.world.terrain;

import com.pryuan.mcslime.block.GordoGeyserBlock;
import com.pryuan.mcslime.world.terrain.TerrainKits.RainbowFields;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Route A Rainbow Fields (M1): the walkable routes from the spawn plateau, the flat empty plateau itself, the grass
 * sea's cover, the three Gordo geyser grottos and the geyser's launch height. Uses the same layout the archipelago
 * binds (layout on, plateau at the world centre with its top block at local y 42).
 */
class RainbowRouteATest {
    private static final long SEED = 20261208L;
    /** Local ground height of the plateau (top block + 1): Conservatory plateau Y72 minus BASE_Y 30, plus 1. */
    private static final double PLATEAU_TOP = 43;
    private static RainbowFields field;
    private static Sculpt world;

    @BeforeAll
    static void build() {
        field = new RainbowFields(SEED).withLayout().withSpawnPlateau(0, 0, PLATEAU_TOP);
        world = field.sculpt(-262, -214, 254, 280, null);
    }

    /** Highest ground voxel: the top solid block, looking through plants. */
    private static int ground(int x, int z) {
        return world.top(x, z);
    }

    @Test
    void everyRouteIsWalkableWithoutJumpingMoreThanOneBlock() {
        for (double[][] route : RainbowFields.ROUTES) {
            int lastY = Integer.MIN_VALUE, lastX = 0, lastZ = 0;
            for (int i = 0; i + 1 < route.length; i++) {
                double ax = route[i][0], az = route[i][1], bx = route[i + 1][0], bz = route[i + 1][1];
                int steps = (int) Math.ceil(Math.hypot(bx - ax, bz - az));
                for (int k = 0; k <= steps; k++) {
                    int x = (int) Math.round(ax + (bx - ax) * k / steps), z = (int) Math.round(az + (bz - az) * k / steps);
                    if (x == lastX && z == lastZ && lastY != Integer.MIN_VALUE) continue;
                    int y = ground(x, z);
                    assertTrue(y >= world.sea - 1, "route dips into the sea at " + x + "," + z + " (y " + y + ")");
                    if (lastY != Integer.MIN_VALUE) {
                        assertTrue(Math.abs(y - lastY) <= 1, "route step of " + (y - lastY) + " blocks from "
                                + lastX + "," + lastZ + " to " + x + "," + z);
                    }
                    lastY = y;
                    lastX = x;
                    lastZ = z;
                }
            }
        }
    }

    @Test
    void spawnPlateauIsFlatOpenGround() {
        int top = (int) PLATEAU_TOP - 1, off = 0, n = 0;
        for (int x = -30; x <= 30; x++) {
            for (int z = -30; z <= 30; z++) {
                if (x * x + z * z > 30 * 30) continue;
                n++;
                int y = ground(x, z);
                if (y != top) off++;
                assertTrue(Math.abs(y - top) <= 1, "plateau bump at " + x + "," + z + ": y " + y + " vs " + top);
                // open: nothing taller than tall grass stands on it
                assertFalse(world.get(x, top + 3, z).solid(), "something solid stands on the plateau at " + x + "," + z);
            }
        }
        assertTrue(off < n * 0.03, off + " of " + n + " plateau columns are off the flat height");
    }

    @Test
    void grassSeaCoversMostOfTheOpenMeadow() {
        int grass = 0, covered = 0;
        for (int x = world.x0; x <= world.x1; x++) {
            for (int z = world.z0; z <= world.z1; z++) {
                if (x * x + z * z < RainbowFields.PLATEAU_BLEND * RainbowFields.PLATEAU_BLEND) continue;
                int y = ground(x, z);
                if (y < 0 || y + 1 >= world.height || world.get(x, y, z) != Mat.GRASS) continue;
                grass++;
                Mat above = world.get(x, y + 1, z);
                if (above == Mat.SHORT_GRASS || above == Mat.RF_TALL_GRASS_LOWER) covered++;
            }
        }
        double cover = covered / (double) grass;
        assertTrue(grass > 20_000, "too little open grass: " + grass);
        assertTrue(cover >= 0.60 && cover <= 0.80, "grass cover " + cover + " is outside 60-80 %");
    }

    @Test
    void everyGrottoHasAGordoGeyserOnItsFloor() {
        for (int[] g : RainbowFields.GROTTOS) {
            boolean found = false;
            for (int x = g[0] - 4; x <= g[0] + 4 && !found; x++) {
                for (int z = g[1] - 4; z <= g[1] + 4 && !found; z++) {
                    for (int y = 0; y < world.height && !found; y++) {
                        if (world.get(x, y, z) == Mat.GORDO_GEYSER) {
                            found = true;
                            assertTrue(world.get(x, y + 1, z) == Mat.AIR && world.get(x, y + 2, z) == Mat.AIR,
                                    "geyser at " + x + "," + y + "," + z + " is buried");
                        }
                    }
                }
            }
            assertTrue(found, "grotto at " + g[0] + "," + g[1] + " has no Gordo geyser");
        }
    }

    @Test
    void theRouteCrossesTheRavineOnAHollowLandBridge() {
        double[] c = field.ravineCrossing();
        assertNotNull(c, "the north-west route never meets the western ravine");
        int x = (int) Math.round(c[0]), z = (int) Math.round(c[1]), top = ground(x, z);
        int hollow = 0;
        for (int y = world.sea - 3; y < top - 2; y++) {
            if (!world.get(x, y, z).solid()) hollow++;
        }
        assertTrue(hollow >= 3, "no tunnel under the land bridge at " + x + "," + z + " (deck y " + top + ")");
    }

    @Test
    void gordoGeyserLaunchesAboutTwentyBlocks() {
        double apex = GordoGeyserBlock.apex(GordoGeyserBlock.LAUNCH_VELOCITY_Y);
        assertTrue(apex >= 18 && apex <= 26, "geyser apex " + apex);
    }
}
