package com.pryuan.mcslime.client.dimension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
    }

    @Test
    void lavaLightIsWarmButItsShadeStaysCool() {
        LabyrinthSoftLight.Profile lava = LabyrinthSoftLight.profile(LabyrinthZone.LAVA);
        float[] shade = {0.36F, 0.20F, 0.22F};   // a dark red-brown wall in shadow
        float[] g = LabyrinthSoftLight.grade(shade, lava);
        assertTrue(g[2] - g[0] > shade[2] - shade[0], "lava shade leans grey-violet, not redder");
        float[] lit = {0.84F, 0.62F, 0.50F};     // a lit sandstone face
        float[] lg = LabyrinthSoftLight.grade(lit, lava);
        assertTrue(lg[0] - lg[2] >= lit[0] - lit[2] - 0.01F, "lit faces keep their warmth");
    }

    @Test
    void nightBlendsEveryZoneTowardTheNightProfile() {
        for (LabyrinthZone zn : LabyrinthZone.values()) {
            int cx = zn == LabyrinthZone.SKY ? 10 : zn.centreX(), cz = zn == LabyrinthZone.SKY ? 15 : zn.centreZ();
            assertEquals(LabyrinthSoftLight.blendAt(cx, cz), LabyrinthSoftLight.blendAt(cx, cz, 0.0F), zn.name());
            assertEquals(LabyrinthSoftLight.NIGHT, LabyrinthSoftLight.blendAt(cx, cz, 1.0F), zn.name());
            LabyrinthSoftLight.Profile half = LabyrinthSoftLight.blendAt(cx, cz, 0.5F), day = LabyrinthSoftLight.profile(zn);
            assertEquals((day.bloom() + LabyrinthSoftLight.NIGHT.bloom()) / 2.0F, half.bloom(), 1e-4F, zn.name());
        }
    }

    @Test
    void zoneCentresTakeTheirOwnProfileAndBordersBlend() {
        for (LabyrinthZone zn : LabyrinthZone.values()) {
            float[] w = LabyrinthSoftLight.zoneWeights(zn.centreX(), zn.centreZ());
            assertEquals(1.0F, w[zn.ordinal()], 1e-6F, zn.name());
            assertEquals(LabyrinthSoftLight.profile(zn), LabyrinthSoftLight.blendAt(zn.centreX(), zn.centreZ()), zn.name());
        }
        float[] open = LabyrinthSoftLight.zoneWeights(-900, 900);   // open clouds past every zone: the Sky's
        assertEquals(1.0F, open[LabyrinthZone.SKY.ordinal()], 0.0F);
        // weights always sum to 1
        for (double x = -500; x <= 450; x += 37) for (double z = -350; z <= 400; z += 41) {
            float sum = 0;
            for (float v : LabyrinthSoftLight.zoneWeights(x, z)) sum += v;
            assertEquals(1.0F, sum, 1e-4F, x + "," + z);
        }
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
