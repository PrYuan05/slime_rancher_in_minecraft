package com.pryuan.mcslime.client.dimension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pryuan.mcslime.world.labyrinth.LabyrinthMapTest;
import com.pryuan.mcslime.world.labyrinth.LabyrinthZone;
import org.junit.jupiter.api.Test;

/** The Grey Labyrinth's soft light: zone profiles, border blending, the packed parameters and the grade itself. */
class LabyrinthSoftLightTest {

    @Test
    void everyZoneHasAGentleProfile() {
        for (LabyrinthZone zn : LabyrinthZone.values()) {
            LabyrinthSoftLight.Profile p = LabyrinthSoftLight.profile(zn);
            assertNotNull(p, zn.name());
            // SR2's paint light, "a touch": lit sides warm at most 0.10, shadows cool at most 0.15
            assertTrue(p.shadowAmount() > 0.1F && p.shadowAmount() <= 0.15F, zn.name());
            assertTrue(p.highlightAmount() > 0.0F && p.highlightAmount() <= 0.10F && p.contrast() <= 0.1F, zn.name());
            assertTrue(p.saturation() >= 0.95F && p.saturation() <= 1.05F, zn.name());
            assertTrue(p.bloom() <= 0.3F && p.bloomThreshold() >= 0.7F && p.vignette() <= 0.12F, zn.name());
            // shadows lean cool (blue over red), highlights lean warm (red over blue)
            int st = p.shadowTint(), ht = p.highlightTint();
            assertTrue((st & 255) > (st >> 16 & 255), zn + " shadow tint is cool");
            assertTrue((ht >> 16 & 255) > (ht & 255), zn + " highlight tint is warm");
        }
        LabyrinthSoftLight.Profile night = LabyrinthSoftLight.NIGHT;
        assertTrue(night.shadowAmount() <= 0.15F && night.highlightAmount() <= 0.10F);
        assertTrue(night.bloom() > LabyrinthSoftLight.profile(LabyrinthZone.DREAM).bloom(), "the lamps glow more at night");
        assertTrue(night.bloom() <= 0.3F && night.saturation() <= 1.04F, "but the night grade stays gentle");
    }

    @Test
    void lavaLightIsWarmButItsShadeStaysCool() {
        LabyrinthSoftLight.Profile lava = LabyrinthSoftLight.profile(LabyrinthZone.LAVA);
        assertEquals(1.0F, lava.saturation(), 1e-6F);   // SR2's warm bright orange-pink kept
        for (LabyrinthZone zn : LabyrinthZone.values()) assertEquals(0.0F, LabyrinthSoftLight.profile(zn).shadowDesaturate(), zn.name());
        // pale rock and pale stone in the zone's violet ambient light alone: they stay violet, about as bright as before
        float[][] shades = {{58 / 255F, 34 / 255F, 97 / 255F}, {76 / 255F, 43 / 255F, 117 / 255F}};
        for (float[] shade : shades) {
            float[] g = LabyrinthSoftLight.grade(shade, lava);
            assertTrue(g[2] > g[0] + 0.1F && g[0] > g[1] + 0.04F, "lava shade stays violet: " + java.util.Arrays.toString(g));
            assertEquals(lum(shade), lum(g), 0.04F);
        }
        // the same rock some way from the lava keeps the warmth that its light gives (SR2: about 126 / 63 / 90)
        float[] warm = {107 / 255F, 56 / 255F, 102 / 255F};
        float[] warmG = LabyrinthSoftLight.grade(warm, lava);
        assertTrue(warmG[0] - warmG[1] >= warm[0] - warm[1] - 0.05F, "far lava light stays warm: " + java.util.Arrays.toString(warmG));
        // lit rock and the mid-tones keep their warm pink: no desaturation above the shadows
        float[][] lits = {{178 / 255F, 77 / 255F, 71 / 255F}, {200 / 255F, 110 / 255F, 120 / 255F}, {220 / 255F, 140 / 255F, 160 / 255F}};
        for (float[] litPink : lits) {
            float[] g = LabyrinthSoftLight.grade(litPink, lava);
            float before = Math.max(litPink[0], Math.max(litPink[1], litPink[2])) - Math.min(litPink[0], Math.min(litPink[1], litPink[2]));
            float after = Math.max(g[0], Math.max(g[1], g[2])) - Math.min(g[0], Math.min(g[1], g[2]));
            assertTrue(after >= before - 0.02F, "lit pink keeps its saturation: " + java.util.Arrays.toString(g));
        }
        // the lava itself stays hot
        float[] lavaGlow = {1.0F, 140 / 255F, 20 / 255F};
        float[] lg = LabyrinthSoftLight.grade(lavaGlow, lava);
        assertTrue(lg[0] > 0.95F && lg[2] < 0.15F, "lava stays orange: " + java.util.Arrays.toString(lg));
        float[] lit = {0.84F, 0.62F, 0.50F};     // a lit sandstone face
        float[] litG = LabyrinthSoftLight.grade(lit, lava);
        assertTrue(litG[0] - litG[2] >= lit[0] - lit[2] - 0.01F, "lit faces keep their warmth");
        // night takes nothing out of the shade either
        assertEquals(lava.shadowDesaturate(), at(LabyrinthZone.LAVA, 1.0F).shadowDesaturate(), 1e-3F);
    }

    @Test
    void nightBlendsEveryZoneTowardTheNightProfile() {
        for (LabyrinthZone zn : LabyrinthZone.values()) {
            double[] p = LabyrinthMapTest.deepIn(zn);
            assertEquals(LabyrinthSoftLight.blendAt(p[0], p[1], p[2]), at(zn, 0.0F), zn.name());
            LabyrinthSoftLight.Profile day = LabyrinthSoftLight.profile(zn), midnight = at(zn, 1.0F);
            if (zn == LabyrinthZone.LAVA) {
                // lit by its own lava: only halfway to the night grade, so the hall does not brighten or wash out
                assertEquals((day.bloom() + LabyrinthSoftLight.NIGHT.bloom()) / 2.0F, midnight.bloom(), 1e-4F);
                assertTrue(midnight.saturation() <= 1.02F);
            } else {
                assertEquals(LabyrinthSoftLight.NIGHT, midnight, zn.name());
                LabyrinthSoftLight.Profile half = at(zn, 0.5F);
                assertEquals((day.bloom() + LabyrinthSoftLight.NIGHT.bloom()) / 2.0F, half.bloom(), 1e-4F, zn.name());
            }
        }
    }

    @Test
    void zoneCentresTakeTheirOwnProfileAndBordersBlend() {
        for (LabyrinthZone zn : LabyrinthZone.values()) {
            double[] p = LabyrinthMapTest.deepIn(zn);
            assertEquals(1.0F, LabyrinthSoftLight.zoneWeights(p[0], p[1], p[2])[zn.ordinal()], 1e-3F, zn.name());
            assertEquals(LabyrinthSoftLight.profile(zn), LabyrinthSoftLight.blendAt(p[0], p[1], p[2]), zn.name());
        }
        float[] open = LabyrinthSoftLight.zoneWeights(-900, 80, 900);   // open clouds past every zone: the Sky's
        assertEquals(1.0F, open[LabyrinthZone.SKY.ordinal()], 0.0F);
        // weights always sum to 1
        for (double x = -500; x <= 450; x += 37) for (double z = -350; z <= 400; z += 41) {
            float sum = 0;
            for (float v : LabyrinthSoftLight.zoneWeights(x, 110, z)) sum += v;
            assertEquals(1.0F, sum, 1e-4F, x + "," + z);
        }
    }

    private static LabyrinthSoftLight.Profile at(LabyrinthZone zone, float night) {
        double[] p = LabyrinthMapTest.deepIn(zone);
        return LabyrinthSoftLight.blendAt(p[0], p[1], p[2], night);
    }

    @Test
    void parametersPackIntoFourPixels() {
        LabyrinthSoftLight.Profile p = LabyrinthSoftLight.profile(LabyrinthZone.SKY);
        int[] px = LabyrinthSoftLight.encode(p, 1.0F);
        assertEquals(LabyrinthSoftLight.PIXELS, px.length);
        assertEquals(p.shadowTint(), px[0] & 0xFFFFFF);
        assertEquals(LabyrinthSoftLight.byteOf(p.shadowAmount()), px[0] >>> 24);
        assertEquals(p.highlightTint(), px[1] & 0xFFFFFF);
        assertEquals(LabyrinthSoftLight.byteOf(p.bloomThreshold()), px[2] >>> 24);
        assertEquals(LabyrinthSoftLight.byteOf(p.saturation() / 2.0F), (px[2] >> 8) & 255);
        assertEquals(255, (px[3] >> 8) & 255);                 // master amount 1
        assertEquals(0, (LabyrinthSoftLight.encode(p, 0.0F)[3] >> 8) & 255);
        assertEquals(0, LabyrinthSoftLight.encode(p, 1.0F)[3] & 255);        // the Sky keeps its shadows' colour
        LabyrinthSoftLight.Profile lava = LabyrinthSoftLight.profile(LabyrinthZone.LAVA);
        assertEquals(LabyrinthSoftLight.byteOf(lava.shadowDesaturate()), LabyrinthSoftLight.encode(lava, 1.0F)[3] & 255);
    }

    @Test
    void skyShadowsTurnBlueVioletLitBrickWarmsAndTheSkyKeepsItsColour() {
        LabyrinthSoftLight.Profile sky = LabyrinthSoftLight.profile(LabyrinthZone.SKY);
        float[] shadedBrick = {0.42F, 0.38F, 0.32F};   // a cream wall's shaded side
        float[] g = LabyrinthSoftLight.grade(shadedBrick, sky);
        assertTrue(g[2] - g[0] > shadedBrick[2] - shadedBrick[0] + 0.02F, "shade leans blue");
        assertTrue(g[2] - g[0] < shadedBrick[2] - shadedBrick[0] + 0.12F, "but only a little");
        assertEquals(lum(shadedBrick), lum(g), 0.05F);                  // about as bright as before
        float[] litBrick = {0.86F, 0.80F, 0.66F};
        float[] lg = LabyrinthSoftLight.grade(litBrick, sky);
        assertTrue(lg[0] - lg[2] >= litBrick[0] - litBrick[2], "lit brick stays warm");
        float[] skyBlue = {0.73F, 0.84F, 0.93F};
        float[] sg = LabyrinthSoftLight.grade(skyBlue, sky);
        for (int i = 0; i < 3; i++) assertEquals(skyBlue[i], sg[i], 0.04F, "the sky keeps its light blue");
        float[] black = {0.0F, 0.0F, 0.0F};
        float[] bg = LabyrinthSoftLight.grade(black, sky);
        for (float v : bg) assertTrue(v < 0.06F, "black stays black");
    }

    private static float lum(float[] c) {
        return LabyrinthSoftLight.dot(c, LabyrinthSoftLight.LUMA);
    }
}
