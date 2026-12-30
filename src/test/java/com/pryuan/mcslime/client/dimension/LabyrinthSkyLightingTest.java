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
            assertEquals(LabyrinthAtmosphereState.cloudCoverWeight(y), LabyrinthAtmosphereState.cloudCoverWeight(y, 0.0F), 0.0F);
            assertArrayEquals(LabyrinthAtmosphereState.computeFogRgb(0.4F, 0.5F, 0.6F, y, 0.3F, 0.2F),
                    LabyrinthAtmosphereState.computeFogRgb(0.4F, 0.5F, 0.6F, y, 0.3F, 0.2F, 0.0F), 0.0F);
        }
    }

    @Test
    void theOtherZonesAreHiddenFromTheWaterworksLavaAndTerrariumOnly() {
        for (LabyrinthZone zone : LabyrinthZone.values()) {
            float[] all = new float[LabyrinthZone.values().length];
            all[zone.ordinal()] = 1.0F;
            boolean hides = zone == LabyrinthZone.WATER || zone == LabyrinthZone.LAVA || zone == LabyrinthZone.TERRARIUM;
            assertEquals(hides ? LabyrinthAtmosphereState.OTHER_ZONES : 243.0F, LabyrinthAtmosphereState.hideOtherZones(243.0F, all), 1e-3F, zone.name());
            assertEquals(120.0F, LabyrinthAtmosphereState.hideOtherZones(120.0F, all), 1e-3F, "a short view stays: " + zone);
        }
    }

    @Test
    void distantWallsFadeIntoADarkerHazeThanTheSky() {
        float[] d = LabyrinthAtmosphereState.computeFogDistances(256.0F, 90.0D, 0.0F, 1.0F);   // 16 chunks
        assertEquals(LabyrinthSkyLighting.FOG_NEAR, d[0], 1e-4F);
        assertEquals(LabyrinthSkyLighting.FOG_FAR, d[1], 1e-4F);
        float cap = LabyrinthSkyLighting.fogAlpha(1.0F);
        assertEquals(LabyrinthSkyLighting.FOG_MAX_AMOUNT, cap, 1e-6F);
        assertEquals(1.0F, LabyrinthSkyLighting.fogAlpha(0.0F), 0.0F);   // other zones: vanilla's full fog
        float near16 = LabyrinthSkyLighting.fogAmount(16, d[0], d[1]);
        float far96 = LabyrinthSkyLighting.fogAmount(96, d[0], d[1]);
        assertEquals(0.0F, near16, 0.0F, "16 blocks out stays clear");
        // a light, soft fade (the user: "too purple, lighter"): within the Sky; the other zones' buildings sink into it (user, 2026-12-30)
        float far60 = LabyrinthSkyLighting.fogAmount(60, d[0], d[1]) * cap, far190 = LabyrinthSkyLighting.fogAmount(190, d[0], d[1]) * cap;
        assertTrue(far60 < 0.12F, "60 blocks out: " + far60);
        assertTrue(far96 * cap > 0.1F && far96 * cap < 0.25F, "96 blocks out: " + far96 * cap);
        assertTrue(far190 > 0.85F, "another zone 190 blocks out is all but gone: " + far190);

        // a cream wall (~0.8 luminance) 96 blocks out fades a little toward the haze, no more
        for (double y : new double[]{50, 80, 120}) {
            float haze = LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.fogRgb(y));
            float wall = 0.8F;
            float nearL = wall + (haze - wall) * near16 * cap, farL = wall + (haze - wall) * far96 * cap;
            assertTrue(farL < nearL && farL > nearL * 0.9F, "y " + y + ": " + farL + " vs " + nearL);
            // the haze still sits under the sky
            assertTrue(haze < LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.horizonRgb(y)) - 0.15F);
            assertTrue(haze < LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.zenithRgb(y)) - 0.15F);
            // a soft grey-blue, only a little violet: light, and blue leads red by just a little
            float[] f = LabyrinthSkyLighting.fogRgb(y);
            assertTrue(haze > 0.55F && haze < 0.68F, "haze lightness at y " + y + ": " + haze);
            float lead = (f[2] - f[0]) * 255;
            assertTrue(lead >= 20 && lead <= 55, "haze at y " + y + ": blue leads red by " + lead);
        }
    }

    @Test
    void theCloudSeaStaysABrightWhiteBlueFloor() {
        for (double y : new double[]{40, 50, 85, 120}) {
            float haze = LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.fogRgb(y));
            for (float dist : new float[]{10, 60, 120, 200}) {
                float[] c = LabyrinthSkyLighting.cloudFloorRgb(y, dist);
                float l = LabyrinthSkyLighting.luminance(c);
                assertTrue(l > 0.75F && l > haze + 0.12F, "cloud floor at y " + y + ", " + dist + " out: " + l);
                assertTrue(c[2] >= c[0] && c[2] >= c[1], "white-blue / lavender, blue leading");
            }
            assertTrue(LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.cloudFloorRgb(y, 10)) > 0.85F);
        }
        // thin over the cloud blocks close by, nearly solid where the haze would reach them
        assertTrue(LabyrinthSkyLighting.cloudFloorAlpha(10) < 0.2F);
        assertTrue(LabyrinthSkyLighting.cloudFloorAlpha(60) > 0.4F && LabyrinthSkyLighting.cloudFloorAlpha(60) < 0.7F);
        assertEquals(0.95F, LabyrinthSkyLighting.cloudFloorAlpha(150), 1e-6F);
        // the floor's rim meets the dome's floor colour
        assertArrayEquals(LabyrinthSkyLighting.cloudHazeRgb(80), LabyrinthSkyLighting.cloudFloorRgb(80, 400), 1e-6F);
        assertTrue(LabyrinthSkyLighting.CLOUD_SURFACE_Y > com.pryuan.mcslime.world.labyrinth.LabyrinthLayout.CLOUD_MAX + 1);
        // the cloud-dive mist starts just over the Sky's clouds, not at y 50
        assertEquals(0.0F, LabyrinthAtmosphereState.cloudCoverWeight(40, 1.0F), 0.0F);
        assertTrue(LabyrinthAtmosphereState.cloudCoverWeight(40, 0.0F) > 0.2F);
        assertEquals(0.92F, LabyrinthAtmosphereState.cloudCoverWeight(28, 1.0F), 1e-4F);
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
            assertTrue(base > LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.fogRgb(y)) + 0.2F);
        }
    }
}
