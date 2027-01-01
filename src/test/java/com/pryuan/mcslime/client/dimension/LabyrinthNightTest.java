package com.pryuan.mcslime.client.dimension;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pryuan.mcslime.world.labyrinth.LabyrinthMapTest;
import com.pryuan.mcslime.world.labyrinth.LabyrinthZone;
import org.junit.jupiter.api.Test;

/** Night in the Grey Labyrinth: the Rainbow Island clock, darker cooler indigo fog and sky, dim ambient, Dream's thin fog. */
class LabyrinthNightTest {

    @Test
    void nightFollowsTheRainbowIslandClock() {
        assertEquals(0.0F, LabyrinthNight.nightFactor(1000), 0.0F);
        assertEquals(0.0F, LabyrinthNight.nightFactor(6000), 0.0F);
        assertEquals(0.0F, LabyrinthNight.nightFactor(11000), 0.0F);
        assertEquals(1.0F, LabyrinthNight.nightFactor(18000), 0.0F);
        assertEquals(1.0F, LabyrinthNight.nightFactor(24000L * 5 + 18000), 0.0F);   // any day
        float dusk = LabyrinthNight.nightFactor(12700);
        assertTrue(dusk > 0.2F && dusk < 0.8F, "dusk eases in: " + dusk);
        assertTrue(LabyrinthNight.nightFactor(23950) < 0.05F, "dawn eases out");
        float prev = 0;
        for (int t = 11800; t <= 13600; t += 100) {
            float n = LabyrinthNight.nightFactor(t);
            assertTrue(n >= prev, "no flicker at " + t);
            prev = n;
        }
    }

    @Test
    void everyZoneCoolsAndDarkensToIndigoAtMidnight() {
        for (LabyrinthZone zn : LabyrinthZone.values()) {
            float[] night = LabyrinthNight.nightFogRgb(zn), day = zn.fogRgbF();
            assertTrue(LabyrinthSkyLighting.luminance(night) < 0.22F, zn + " midnight fog is dark");
            assertTrue(LabyrinthSkyLighting.luminance(night) < LabyrinthSkyLighting.luminance(day), zn + " darker than by day");
            assertTrue(night[2] > night[0] && night[2] > night[1], zn + " midnight fog is a cool indigo");
        }
        float[] day = {0.8F, 0.75F, 0.7F};
        assertArrayEquals(day, LabyrinthNight.fog(day, 245, 130, -150, 0.0F));
        assertArrayEquals(LabyrinthNight.nightFogRgbAt(245, 130, -150), LabyrinthNight.fog(day, 245, 130, -150, 1.0F), 1e-5F);
    }

    @Test
    void noBrightWhiteMistAtMidnight() {
        // in the Sky's cloud-dive band by day the fog is all but white; at midnight it is the zone's dark indigo
        float[] base = LabyrinthSkyLighting.fogRgb(30, 1.0F);
        float[] dive = LabyrinthAtmosphereState.computeFogRgb(base[0], base[1], base[2], 30.0D, 0.0F, 0.0F, 1.0F);
        assertTrue(LabyrinthSkyLighting.luminance(LabyrinthAtmosphereState.computeFogRgb(0.6F, 0.6F, 0.7F, 30.0D, 0.0F, 0.0F, 1.0F)) > 0.8F);
        float[] midnight = LabyrinthNight.fog(dive, 10, 30, 15, 1.0F);
        assertTrue(LabyrinthSkyLighting.luminance(midnight) < 0.22F, "midnight cloud mist: " + LabyrinthSkyLighting.luminance(midnight));
        assertTrue(midnight[2] > midnight[0]);
    }

    @Test
    void theSkyDomeAndCloudSeaGoDeepBlueVioletButStillRead() {
        for (double y : new double[]{50, 90, 120}) {
            float zen = LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.zenithRgb(y, 1.0F));
            float hor = LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.horizonRgb(y, 1.0F));
            float fog = LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.fogRgb(y, 1.0F));
            float cloud = LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.cloudBaseRgb(y, 1.0F));
            assertTrue(zen < 0.15F && hor < 0.3F && zen < hor, "a deep zenith over a lighter indigo horizon band at y " + y);
            assertTrue(cloud > fog + 0.12F && cloud < 0.45F, "the cloud sea stays readable, not white, at y " + y + ": " + cloud);
            assertTrue(LabyrinthSkyLighting.luminance(LabyrinthSkyLighting.cloudBaseRgb(y, 0.0F)) > 0.85F, "white by day");
            float[] z = LabyrinthSkyLighting.zenithRgb(y, 1.0F);
            assertTrue(z[2] > z[0] && z[2] > z[1], "indigo zenith");
        }
        float[] tint = LabyrinthNight.cloudTint(1.0F);
        for (float v : tint) assertTrue(v < 0.7F, "full-bright cloud layers dim at night");
        assertArrayEquals(new float[]{1.0F, 1.0F, 1.0F}, LabyrinthNight.cloudTint(0.0F));
    }

    @Test
    void unlitBlocksDimToIndigoWhileTheDreamLandsFogThins() {
        float[] day = LabyrinthSkyLighting.rgb(LabyrinthNight.AMBIENT_DAY);
        float[] night = LabyrinthNight.ambient(day, 1.0F);
        float left = LabyrinthSkyLighting.luminance(night) / LabyrinthSkyLighting.luminance(day);
        assertTrue(left > 0.6F && left < 0.8F, "walls darken at night, but one still sees the way (user, 2026-12-30: too dark at 0.46): " + left);
        assertTrue(night[2] > night[0] + 0.1F, "a cool indigo ambient");
        assertArrayEquals(day, LabyrinthNight.ambient(day, 0.0F));
        assertArrayEquals(LabyrinthSkyLighting.rgb(LabyrinthNight.AMBIENT_NIGHT), night, 1e-5F);
        // each zone biome's own ambient (the Lava Depths' violet, a dark wine, the Core's violet, ...) only darkens and cools
        for (int hex : new int[]{0x5E3A80, 0x2C1634, 0x4E4478, 0x6C5AA8, 0x93A8B8, 0xC8A0D8, 0xF6EADC}) {
            float[] a = LabyrinthSkyLighting.rgb(hex), n = LabyrinthNight.ambient(a, 1.0F);
            for (int k = 0; k < 3; k++) assertTrue(n[k] <= a[k] + 1e-6F, Integer.toHexString(hex) + " channel " + k);
            assertTrue(n[2] / Math.max(1e-3F, n[0]) >= a[2] / Math.max(1e-3F, a[0]), Integer.toHexString(hex) + " leans bluer");
        }

        double[] dream = LabyrinthMapTest.deepIn(LabyrinthZone.DREAM), sky = LabyrinthMapTest.deepIn(LabyrinthZone.SKY);
        assertEquals(1.0F + LabyrinthNight.DREAM_NIGHT_FOG_STRETCH, LabyrinthNight.fogStretch(dream[0], dream[1], dream[2], 1.0F), 1e-3F);
        assertEquals(1.0F, LabyrinthNight.fogStretch(dream[0], dream[1], dream[2], 0.0F), 0.0F);
        assertEquals(1.0F, LabyrinthNight.fogStretch(sky[0], sky[1], sky[2], 1.0F), 1e-3F);   // the Sky's haze is not thinned
    }
}
