package com.pryuan.mcslime.client.dimension;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pryuan.mcslime.world.labyrinth.LabyrinthZone;
import org.junit.jupiter.api.Test;

/** The Impossible Sky's light (night plan C1-C3): darker distant haze, height tint, and no change to other zones. */
class LabyrinthSkyLightingTest {

    @Test
    void skyShareIsFullInTheSkyAndZeroInEveryOtherZone() {
        LabyrinthZone sky = LabyrinthZone.SKY;
        assertEquals(1.0F, LabyrinthSkyLighting.skyShare(sky.centreX(), sky.centreZ()), 1e-6F);
        assertEquals(1.0F, LabyrinthSkyLighting.skyShare(0, 20), 1e-6F);            // the plaza island
        assertEquals(1.0F, LabyrinthSkyLighting.skyShare(-900, 900), 1e-6F);        // open clouds past every zone
        for (LabyrinthZone zn : LabyrinthZone.values()) {
            if (zn == LabyrinthZone.SKY) continue;
            assertEquals(0.0F, LabyrinthSkyLighting.skyShare(zn.centreX(), zn.centreZ()), 0.0F, zn.name());
        }
    }

    @Test
    void otherZonesKeepTheirFogColourAndPlanesExactly() {
        float[] base = {0.31F, 0.22F, 0.47F};
        assertArrayEquals(base, LabyrinthSkyLighting.blendFog(base, 80, 0.0F), 0.0F);
        for (double y : new double[]{30, 55, 80, 120}) {
            float[] before = LabyrinthAtmosphereState.computeFogDistances(192.0F, y, 0.0F);
            float[] after = LabyrinthAtmosphereState.computeFogDistances(192.0F, y, 0.0F, 0.0F);
            assertArrayEquals(before, after, 0.0F);
        }
    }

    @Test
    void distantWallsFadeIntoADarkerHazeThanTheSky() {
        float[] d = LabyrinthAtmosphereState.computeFogDistances(192.0F, 90.0D, 0.0F, 1.0F);
        assertEquals(LabyrinthSkyLighting.FOG_NEAR, d[0], 1e-4F);
        assertEquals(LabyrinthSkyLighting.FOG_FAR, d[1], 1e-4F);
        float near16 = LabyrinthSkyLighting.fogAmount(16, d[0], d[1]);
        float far96 = LabyrinthSkyLighting.fogAmount(96, d[0], d[1]);
        assertTrue(near16 < 0.1F, "16 blocks out stays clear: " + near16);
        assertTrue(far96 > 0.6F, "96 blocks out is mostly haze: " + far96);

        // a cream wall (~0.8 luminance) 96 blocks out comes out at least 25 % darker than one 16 blocks out
        for (double y : new double[]{50, 80, 120}) {
            float haze = LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.fogRgb(y));
            float wall = 0.8F;
            float nearL = wall + (haze - wall) * near16, farL = wall + (haze - wall) * far96;
            assertTrue(farL <= nearL * 0.75F, "y " + y + ": " + farL + " vs " + nearL);
            // the haze is deeper than the sky it sits under
            assertTrue(haze < LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.horizonRgb(y)) - 0.15F);
            assertTrue(haze < LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.zenithRgb(y)) - 0.2F);
        }
    }

    @Test
    void lavenderUpHighBluePurpleLowAndTheSkyStaysLightBlue() {
        float[] lowFog = LabyrinthSkyLighting.fogRgb(50), highFog = LabyrinthSkyLighting.fogRgb(120);
        float[] lowHor = LabyrinthSkyLighting.horizonRgb(50), highHor = LabyrinthSkyLighting.horizonRgb(120);
        // blue-violet: blue leads; lavender: red pulls up past green
        assertTrue(lowFog[2] > lowFog[0] && lowFog[2] > lowFog[1] && lowFog[1] > lowFog[0]);
        assertTrue(highFog[0] > highFog[1] && highFog[2] > highFog[0]);
        assertTrue(lowHor[2] > lowHor[0] && lowHor[1] > lowHor[0]);
        assertTrue(highHor[0] > highHor[1] && highHor[2] > highHor[0]);
        for (double y : new double[]{40, 80, 130}) {
            float[] z = LabyrinthSkyLighting.zenithRgb(y);
            assertTrue(z[2] > z[1] && z[2] > z[0] + 0.1F, "zenith stays a light blue at y " + y);
            assertTrue(LabyrinthSkyLighting.luminance(z) > 0.7F);
        }
        assertEquals(0.0F, LabyrinthSkyLighting.heightT(55), 0.0F);
        assertEquals(1.0F, LabyrinthSkyLighting.heightT(105), 0.0F);
    }

    @Test
    void domeLayersRiseFromTheHorizonToTheZenith() {
        assertEquals(0.0F, LabyrinthSkyLighting.horizonAlpha(-20), 0.0F);
        assertEquals(1.0F, LabyrinthSkyLighting.horizonAlpha(0), 1e-6F);
        assertEquals(0.0F, LabyrinthSkyLighting.zenithAlpha(2), 0.0F);
        assertEquals(1.0F, LabyrinthSkyLighting.zenithAlpha(60), 1e-6F);
        assertTrue(LabyrinthSkyLighting.zenithAlpha(10) < 0.3F && LabyrinthSkyLighting.zenithAlpha(30) == 1.0F);
        // under the horizon the cloud sea's colours: haze toward the horizon, white-blue straight down
        assertEquals(1.0F, LabyrinthSkyLighting.floorAlpha(-8), 0.0F);
        assertEquals(0.0F, LabyrinthSkyLighting.floorAlpha(0), 0.0F);
        assertEquals(1.0F, LabyrinthSkyLighting.nadirAlpha(-60), 0.0F);
        assertEquals(0.0F, LabyrinthSkyLighting.nadirAlpha(-8), 0.0F);
        for (double y : new double[]{50, 120}) {
            float base = LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.cloudBaseRgb(y));
            assertTrue(base > 0.85F, "cloud base stays white-blue: " + base);
            assertTrue(base > LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.fogRgb(y)) + 0.35F);
        }
    }
}
