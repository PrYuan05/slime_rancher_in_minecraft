package com.pryuan.mcslime;

import com.pryuan.mcslime.world.terrain.Mat;
import com.pryuan.mcslime.world.terrain.Sculpt;
import com.pryuan.mcslime.world.terrain.TerrainKits;
import com.pryuan.mcslime.world.terrain.TerrainKits.Zone;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Terrain kits: seeded, varying by seed, continuous across windows, and showing each zone's
 * signature landforms around its focus point.
 */
class TerrainKitsTest {
    private static final int R = 64;
    private static final long SEED = 20261208L;

    private static final Map<Zone, Set<Mat>> SIGNATURE = new EnumMap<>(Map.of(
            Zone.RAINBOW_FIELDS, Set.of(Mat.GRASS, Mat.RF_ROCK, Mat.RF_ROCK_BAND, Mat.WATER, Mat.RF_SAND, Mat.CUBERRY_LEAVES),
            Zone.EMBER_VALLEY, Set.of(Mat.EMBER_GRASS, Mat.MAGMA, Mat.LAVA, Mat.EMBER_CYPRESS_LEAVES, Mat.PRICKLE_LEAVES),
            Zone.STARLIGHT_STRAND, Set.of(Mat.SS_PINK_GRASS, Mat.SS_BLUE_GRASS, Mat.WATER, Mat.CHERRY_WOOD,
                    Mat.SS_PINK_LEAVES, Mat.SS_BLUE_LEAVES, Mat.SS_PINK_ROCK, Mat.SS_BLUE_ROCK),
            Zone.POWDERFALL_BLUFFS, Set.of(Mat.SNOW_BLOCK, Mat.BLUE_ICE, Mat.PACKED_ICE, Mat.PB_FROST_SHRUB, Mat.PB_CAVE_ICE),
            Zone.GREY_LABYRINTH, Set.of(Mat.CLOUD_PINK, Mat.CLOUD_WHITE, Mat.GL_STONE, Mat.GL_TRIM, Mat.GRASS, Mat.POLARI_LEAVES)));

    private static Sculpt aroundFocus(Zone z, long seed, int r) {
        int[] f = z.focus(seed);
        return z.generate(seed, f[0] - r, f[1] - r, f[0] + r, f[1] + r, null);
    }

    @Test
    void everyZoneShowsItsSignatureAroundItsFocus() {
        for (Zone z : Zone.values()) {
            int[] h = aroundFocus(z, SEED, R).histogram();
            for (Mat m : SIGNATURE.get(z)) {
                assertTrue(h[m.ordinal()] > 0, z.id() + " is missing " + m);
            }
        }
    }

    @Test
    void sameSeedSameTerrainDifferentSeedDifferentTerrain() {
        for (Zone z : Zone.values()) {
            int[] a = z.generate(42L, 40).histogram();
            int[] b = z.generate(42L, 40).histogram();
            int[] c = z.generate(43L, 40).histogram();
            assertArrayEquals(a, b, z.id() + " is not deterministic");
            assertFalse(Arrays.equals(a, c), z.id() + " does not change with the seed");
        }
    }

    @Test
    void overlappingWindowsAgreeBlockForBlock() {
        for (Zone z : Zone.values()) {
            int[] f = z.focus(SEED);
            Sculpt a = z.generate(SEED, f[0] - 50, f[1] - 30, f[0] + 30, f[1] + 30, null);
            Sculpt b = z.generate(SEED, f[0] - 10, f[1] - 30, f[0] + 70, f[1] + 30, null);
            for (int x = f[0] - 10; x <= f[0] + 30; x++) {
                for (int zz = f[1] - 30; zz <= f[1] + 30; zz++) {
                    for (int y = 0; y < TerrainKits.HEIGHT; y++) {
                        Mat ma = a.get(x, y, zz), mb = b.get(x, y, zz);
                        if (ma != mb) {
                            fail(z.id() + " differs between windows at " + x + "," + y + "," + zz + ": " + ma + " vs " + mb);
                        }
                    }
                }
            }
        }
    }

    @Test
    void zonesStayInsideTheSampleBox() {
        for (Zone z : Zone.values()) {
            Sculpt s = aroundFocus(z, 7L, 40);
            for (int x = s.x0; x <= s.x1; x++) {
                for (int zz = s.z0; zz <= s.z1; zz++) {
                    assertEquals(Mat.AIR, s.get(x, TerrainKits.HEIGHT - 1, zz), z.id() + " reaches the top of the sample box");
                }
            }
        }
    }

    @Test
    void starlightStrandShowsBothHalvesAroundTheLine() {
        int[] h = aroundFocus(Zone.STARLIGHT_STRAND, SEED, R).histogram();
        int pink = h[Mat.SS_PINK_GRASS.ordinal()], blue = h[Mat.SS_BLUE_GRASS.ordinal()];
        assertTrue(pink > 0.2 * (pink + blue) && blue > 0.2 * (pink + blue),
                "dividing line should split the view: pink=" + pink + " blue=" + blue);
        int land = pink + blue, water = h[Mat.WATER.ordinal()];
        assertTrue(land > 0, "no grass at all");
        assertTrue(h[Mat.RED_SAND.ordinal()] > 0 && h[Mat.CLAY.ordinal()] > 0, "each half has its own shore");
    }

    @Test
    void greyLabyrinthHasNoSea() {
        assertEquals(0, aroundFocus(Zone.GREY_LABYRINTH, 5L, 40).histogram()[Mat.WATER.ordinal()]);
    }
}
