package com.pryuan.mcslime.client.dimension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.io.InputStream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class LabyrinthCloudLightTest {
    private static final String SHADER = "/assets/mcslime/shaders/core/labyrinth_cloud.fsh";
    private static final String TEXTURE = "/assets/mcslime/textures/environment/labyrinth_cloud_sea.png";
    private static final float[] WHITE = {1.0F, 1.0F, 1.0F};

    private static float lum(float[] c) {
        return 0.2126F * c[0] + 0.7152F * c[1] + 0.0722F * c[2];
    }

    private static float[] norm(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[]{x / l, y / l, z / l};
    }

    private static float constant(String src, String name) {
        Matcher m = Pattern.compile("const float " + name + " = ([0-9.]+);").matcher(src);
        assertTrue(m.find(), name + " in the shader");
        return Float.parseFloat(m.group(1));
    }

    private static float[] vec3(String src, String name) {
        Matcher m = Pattern.compile("const vec3 " + name + " = vec3\\(([-0-9.]+), ([-0-9.]+), ([-0-9.]+)\\);").matcher(src);
        assertTrue(m.find(), name + " in the shader");
        return new float[]{Float.parseFloat(m.group(1)), Float.parseFloat(m.group(2)), Float.parseFloat(m.group(3))};
    }

    @Test
    void shaderConstantsMatchTheJavaMirror() throws IOException {
        String src;
        try (InputStream in = LabyrinthCloudLightTest.class.getResourceAsStream(SHADER)) {
            src = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertEquals(LabyrinthCloudLight.MASK_LO_BOTTOM, constant(src, "MASK_LO_BOTTOM"), 1e-6F);
        assertEquals(LabyrinthCloudLight.MASK_LO_TOP, constant(src, "MASK_LO_TOP"), 1e-6F);
        assertEquals(LabyrinthCloudLight.MASK_SPAN, constant(src, "MASK_SPAN"), 1e-6F);
        assertEquals(LabyrinthCloudLight.HG_G, constant(src, "HG_G"), 1e-6F);
        assertEquals(LabyrinthCloudLight.RIM_AMBIENT, constant(src, "RIM_AMBIENT"), 1e-6F);
        assertEquals(LabyrinthCloudLight.NIGHT_LINING, constant(src, "NIGHT_LINING"), 1e-6F);
        assertEquals(LabyrinthCloudLight.LINING_AMOUNT, constant(src, "LINING_AMOUNT"), 1e-6F);
        assertEquals(LabyrinthCloudLight.LINING_GAIN, constant(src, "LINING_GAIN"), 1e-6F);
        assertEquals(LabyrinthCloudLight.CORE_SHADE, constant(src, "CORE_SHADE"), 1e-6F);
        assertEquals(LabyrinthCloudLight.SLOPE_GAIN, constant(src, "SLOPE_GAIN"), 1e-6F);
        assertEquals(LabyrinthCloudLight.SLOPE_SHADE, constant(src, "SLOPE_SHADE"), 1e-6F);
        assertEquals(LabyrinthCloudLight.SLOPE_LIGHT, constant(src, "SLOPE_LIGHT"), 1e-6F);
        assertEquals(LabyrinthCloudLight.STEP_H, constant(src, "STEP_H"), 1e-6F);
        assertEquals(LabyrinthCloudLight.CAST_SHADE, constant(src, "CAST_SHADE"), 1e-6F);
        assertEquals(LabyrinthCloudLight.CORE_DEPTH, constant(src, "CORE_DEPTH"), 1e-6F);
        assertEquals(LabyrinthCloudLight.CORE_BOOST, constant(src, "CORE_BOOST"), 1e-6F);
        float[] cast = vec3(src, "CAST_TINT");
        for (int k = 0; k < 3; k++) assertEquals(LabyrinthCloudLight.CAST_TINT[k], cast[k], 1e-6F);
        Matcher uv = Pattern.compile("const vec2 SUN_UV = vec2\\(([-0-9.]+), ([-0-9.]+)\\);").matcher(src);
        assertTrue(uv.find());
        assertEquals(LabyrinthCloudLight.SUN_UV[0], Float.parseFloat(uv.group(1)), 1e-6F);
        assertEquals(LabyrinthCloudLight.SUN_UV[1], Float.parseFloat(uv.group(2)), 1e-6F);
        // the slope sample points along the sun's own heading over the sea
        float sx = LabyrinthCloudLight.SUN_DIR[0], sz = LabyrinthCloudLight.SUN_DIR[2];
        float cos = (sx * LabyrinthCloudLight.SUN_UV[0] + sz * LabyrinthCloudLight.SUN_UV[1])
                / (float) (Math.hypot(sx, sz) * Math.hypot(LabyrinthCloudLight.SUN_UV[0], LabyrinthCloudLight.SUN_UV[1]));
        assertTrue(cos > 0.999F);
        float[][] pairs = {vec3(src, "SUN_DIR"), LabyrinthCloudLight.SUN_DIR, vec3(src, "SUN_LINING"), LabyrinthCloudLight.SUN_LINING,
                vec3(src, "MOON_LINING"), LabyrinthCloudLight.MOON_LINING};
        for (int p = 0; p < pairs.length; p += 2) {
            for (int k = 0; k < 3; k++) assertEquals(pairs[p + 1][k], pairs[p][k], 1e-6F);
        }
    }

    @Test
    void higherSheetsKeepOnlyTheCoresSoTheStackRoundsIntoPuffs() {
        for (float d = 0.0F; d <= 1.0F; d += 0.02F) {
            for (int i = 1; i < LabyrinthCloudLight.SLICES; i++) {
                float hi = LabyrinthCloudLight.sliceH(i), lo = LabyrinthCloudLight.sliceH(i - 1);
                assertTrue(LabyrinthCloudLight.mask(d, hi) <= LabyrinthCloudLight.mask(d, lo) + 1e-6F);
            }
        }
        assertEquals(0.0F, LabyrinthCloudLight.mask(0.6F, 0.0F), 1e-6F);   // the thinnest cloud has no sheet at all
        assertEquals(0.0F, LabyrinthCloudLight.mask(0.74F, 1.0F), 1e-6F);  // the top one only where the puff is thickest
        assertEquals(1.0F, LabyrinthCloudLight.mask(1.0F, 1.0F), 1e-6F);
        // tall crowns, still under the eye of SR2 105's look across the sea (y 37.5)
        float top = LabyrinthSkyLighting.CLOUD_SURFACE_Y + LabyrinthCloudLight.sliceOffset(LabyrinthCloudLight.SLICES - 1);
        assertTrue(LabyrinthCloudLight.sliceOffset(LabyrinthCloudLight.SLICES - 1) >= 5.5F && top < 37.0F, "crowns at " + top);
    }

    private static float stackOpacity(float density) {
        float clear = 1.0F;
        for (int i = 0; i < LabyrinthCloudLight.SLICES; i++) {
            float h = LabyrinthCloudLight.sliceH(i);
            clear *= 1.0F - LabyrinthCloudLight.sheetAlpha(density, h);
        }
        return 1.0F - clear;
    }

    @Test
    void theBlocksStayVisibleUnderTheSheets() {
        // the valleys get no sheets at all (LabyrinthCloudTops); on a mound #106's translucent three-tone blocks still
        // show through the gaps and faintly where the cloud is thin; a crown is a solid lit mound
        assertEquals(0.0F, stackOpacity(0.6F), 1e-6F);
        assertTrue(stackOpacity(0.62F) < 0.5F, "thin cloud: " + stackOpacity(0.62F));
        assertTrue(stackOpacity(1.0F) > 0.95F, "a crown: " + stackOpacity(1.0F));
        for (int i = 0; i < LabyrinthCloudLight.SLICES; i++) {
            float h = LabyrinthCloudLight.sliceH(i);
            assertTrue(LabyrinthCloudLight.sliceAlpha(h) <= 0.25F, "soft at the rim");
            float core = LabyrinthCloudLight.sheetAlpha(1.0F, h);
            assertTrue(core >= 0.45F && core <= 0.8F, "a sheet's core: " + core);
        }
        // more room between the sheets at the crowns
        int n = LabyrinthCloudLight.SLICES;
        assertTrue(LabyrinthCloudLight.sliceOffset(n - 1) - LabyrinthCloudLight.sliceOffset(n - 2)
                > LabyrinthCloudLight.sliceOffset(1) - LabyrinthCloudLight.sliceOffset(0));
        // how high the cloud stands: the highest sheet that still keeps half of a texel
        assertTrue(standsTo(0.65F) < 0.4F, "the thinner cloud stays low: " + standsTo(0.65F));
        assertTrue(standsTo(0.99F) > 0.9F, "crowns reach the top: " + standsTo(0.99F));
    }

    @Test
    void sheetsNeverSitOnABlockFaceNorReachTheCloudBanks() {
        for (int i = 0; i < LabyrinthCloudLight.SLICES; i++) {
            float y = LabyrinthSkyLighting.CLOUD_SURFACE_Y + LabyrinthCloudLight.sliceOffset(i);
            float frac = y - (float) Math.floor(y);
            assertTrue(frac > 0.15F && frac < 0.85F, "sheet " + i + " at y " + y + " would z-fight a block face");
            assertTrue(y < 39.0F, "under the cloud banks and their skirts (y 39+)");
        }
    }

    private static float standsTo(float density) {
        float h = 0.0F;
        for (int i = 0; i < LabyrinthCloudLight.SLICES; i++) {
            if (LabyrinthCloudLight.mask(density, LabyrinthCloudLight.sliceH(i)) >= 0.5F) h = LabyrinthCloudLight.sliceH(i);
        }
        return h;
    }

    @Test
    void theCloudTextureGivesPuffsWithGaps() throws IOException {
        BufferedImage img;
        try (InputStream in = LabyrinthCloudLightTest.class.getResourceAsStream(TEXTURE)) {
            img = ImageIO.read(in);
        }
        int n = 0, bottom = 0, top = 0;
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                float d = (img.getRGB(x, y) >>> 24) / 255.0F;
                n++;
                if (LabyrinthCloudLight.mask(d, 0.0F) > 0.5F) bottom++;
                if (LabyrinthCloudLight.mask(d, 1.0F) > 0.5F) top++;
            }
        }
        float b = bottom / (float) n, t = top / (float) n;
        // over a mound (the only place a sheet draws) the low sheets cover most of it with gaps, the high ones its crowns
        assertTrue(b > 0.6F && b < 0.95F, "the bottom sheet covers most of a mound, with gaps: " + b);
        assertTrue(t > 0.2F && t < 0.6F, "the top sheet only the puffs' crowns: " + t);
    }

    @Test
    void undersidesAreCoolShadeAndTopsWarmWhite() {
        float[] under = LabyrinthCloudLight.sliceRgb(0.0F), top = LabyrinthCloudLight.sliceRgb(1.0F);
        assertTrue(lum(under) > 0.45F * lum(top) && lum(under) < 0.55F * lum(top), "undersides about half the tops");
        // even steps: each sheet a clearly different tone from the next
        for (int i = 1; i < LabyrinthCloudLight.SLICES; i++)
            assertTrue(lum(LabyrinthCloudLight.sliceRgb(LabyrinthCloudLight.sliceH(i))) - lum(LabyrinthCloudLight.sliceRgb(LabyrinthCloudLight.sliceH(i - 1))) > 0.04F);
        assertTrue(under[2] - under[0] > 0.08F, "undersides cool");
        assertTrue(top[0] >= top[2], "tops warm");
        assertTrue(lum(top) > 0.93F, "bright tops");
    }

    @Test
    void puffRimsCatchTheLightMostTowardTheSun() {
        float[] toward = norm(LabyrinthCloudLight.SUN_DIR[0], -0.15F, LabyrinthCloudLight.SUN_DIR[2]);
        float[] away = norm(-LabyrinthCloudLight.SUN_DIR[0], -0.15F, -LabyrinthCloudLight.SUN_DIR[2]);
        float[] tint = LabyrinthCloudLight.sliceRgb(0.4F);
        float rimD = LabyrinthCloudLight.MASK_LO_BOTTOM + (LabyrinthCloudLight.MASK_LO_TOP - LabyrinthCloudLight.MASK_LO_BOTTOM) * 0.4F
                + LabyrinthCloudLight.MASK_SPAN * 0.5F;   // m 0.5 at h 0.4: the rim
        float[] rimSun = LabyrinthCloudLight.shade(rimD, 0.4F, 1.0F, tint, 1.0F, toward);
        float[] rimAway = LabyrinthCloudLight.shade(rimD, 0.4F, 1.0F, tint, 1.0F, away);
        float[] core = LabyrinthCloudLight.shade(1.0F, 0.4F, 1.0F, tint, 1.0F, toward);
        assertTrue(lum(rimSun) > lum(rimAway) + 0.04F, "silver lining toward the sun");
        assertTrue(lum(rimAway) > lum(tint), "a little rim light from every side");
        assertTrue(lum(rimSun) > lum(core) + 0.06F, "the thin rim brighter than the thick core");
        assertTrue(lum(core) < lum(tint), "the core sits a touch in its own shade");
        assertTrue(LabyrinthCloudLight.forward(toward) > 0.45F && LabyrinthCloudLight.forward(away) < 0.08F);
        for (float v : rimSun) assertTrue(v <= 1.0F);
        // by day the lining is warm, at midnight a dimmer cool silver
        float[] nightTint = LabyrinthNight.cloudTint(1.0F);
        float[] t2 = {tint[0] * nightTint[0], tint[1] * nightTint[1], tint[2] * nightTint[2]};
        float[] rimNight = LabyrinthCloudLight.shade(rimD, 0.4F, 0.0F, t2, 1.0F, toward);
        float[] coreNight = LabyrinthCloudLight.shade(1.0F, 0.4F, 0.0F, t2, 1.0F, toward);
        assertTrue((rimSun[0] - rimSun[2]) > (tint[0] - tint[2]), "day lining warms");
        assertTrue((rimNight[2] - rimNight[0]) > (t2[2] - t2[0]), "night lining cools");
        assertTrue(lum(rimNight) - lum(coreNight) < lum(rimSun) - lum(core), "and is fainter");
        assertTrue(lum(rimNight) < 0.6F, "no bright clouds at midnight");
    }

    @Test
    void moundsAreLitOnTheirSunSideAndShadedOnTheFarSide() {
        float[] down = norm(0.0F, -1.0F, 0.0F);
        float[] tint = LabyrinthCloudLight.sliceRgb(0.6F);
        float[] flat = LabyrinthCloudLight.shade(0.94F, 0.94F, 0.6F, 1.0F, tint, 1.0F, down);
        float[] sunSide = LabyrinthCloudLight.shade(0.94F, 0.84F, 0.6F, 1.0F, tint, 1.0F, down);   // thinning toward the sun
        float[] farSide = LabyrinthCloudLight.shade(0.94F, 1.0F, 0.6F, 1.0F, tint, 1.0F, down);    // thickening toward it
        assertTrue(lum(sunSide) > lum(flat) + 0.03F, "sun side lit");
        assertTrue(lum(farSide) < lum(flat) - 0.03F, "far side shaded");
        assertTrue(lum(sunSide) - lum(farSide) > 0.1F, "clear relief: " + (lum(sunSide) - lum(farSide)));
    }

    @Test
    void eachSheetCastsACoolShadeOnTheOneBelowSoTheStepsRead() {
        float h = LabyrinthCloudLight.sliceH(3), up = LabyrinthCloudLight.sliceH(4);
        float loUp = LabyrinthCloudLight.MASK_LO_BOTTOM + (LabyrinthCloudLight.MASK_LO_TOP - LabyrinthCloudLight.MASK_LO_BOTTOM) * up;
        float lo = LabyrinthCloudLight.MASK_LO_BOTTOM + (LabyrinthCloudLight.MASK_LO_TOP - LabyrinthCloudLight.MASK_LO_BOTTOM) * h;
        // the thresholds step further apart than an edge is soft: a texel can be fully on this sheet and off the next
        assertTrue(loUp - lo > LabyrinthCloudLight.MASK_SPAN);
        float here = lo + LabyrinthCloudLight.MASK_SPAN + 0.0005F, sunward = loUp + LabyrinthCloudLight.MASK_SPAN + 0.02F;
        assertEquals(1.0F, LabyrinthCloudLight.mask(here, h), 1e-6F);                          // this sheet is here
        assertTrue(LabyrinthCloudLight.castShade(here, sunward, h) > 0.95F);
        assertEquals(0.0F, LabyrinthCloudLight.castShade(here, here, h), 1e-6F);               // open sky toward the sun
        assertEquals(0.0F, LabyrinthCloudLight.castShade(sunward, sunward, h), 1e-6F);        // under the sheet itself
        float[] tint = LabyrinthCloudLight.sliceRgb(h), down = norm(0.0F, -1.0F, 0.0F);
        float[] shaded = LabyrinthCloudLight.shade(here, sunward, h, 1.0F, tint, 1.0F, down);
        float[] open = LabyrinthCloudLight.shade(here, here, h, 1.0F, tint, 1.0F, down);
        assertTrue(lum(open) - lum(shaded) > 0.15F, "a clear step: " + (lum(open) - lum(shaded)));
        assertTrue(shaded[2] - shaded[0] > open[2] - open[0], "the shade is cool");
        assertEquals(0.0F, LabyrinthCloudLight.castShade(0.99F, 0.5F, 1.0F), 1e-6F);            // nothing over the top sheet
    }

    @Test
    void theShadeKeepsTheVertexOpacityTimesTheMask() {
        float[] v = norm(0.0F, -1.0F, 0.0F);
        assertEquals(0.3F * LabyrinthCloudLight.CORE_BOOST, LabyrinthCloudLight.shade(1.0F, 0.0F, 1.0F, WHITE, 0.3F, v)[3], 1e-5F);   // a thick core
        assertEquals(0.0F, LabyrinthCloudLight.shade(0.3F, 1.0F, 1.0F, WHITE, 0.3F, v)[3], 1e-6F);
    }

    /** The two plain cloud layers never share an order, and the farther one is drawn first: else one cuts a grid of lines out of the other (2027-01-02). */
    @Test
    void theFartherCloudLayerIsDrawnFirst() {
        float low = LabyrinthSkyAndFogRenderer.LOW_CLOUDS, high = LabyrinthSkyAndFogRenderer.HIGH_CLOUDS;
        for (double eye : new double[]{20, 27, 33, 64, 96, 250}) {
            int a = LabyrinthSkyAndFogRenderer.plainCloudOrder(low, eye), b = LabyrinthSkyAndFogRenderer.plainCloudOrder(high, eye);
            org.junit.jupiter.api.Assertions.assertTrue(eye > high ? a < b : b < a, "eye at " + eye);
            org.junit.jupiter.api.Assertions.assertTrue(LabyrinthSkyAndFogRenderer.SKY_BAND < Math.min(a, b) && Math.max(a, b) < LabyrinthSkyAndFogRenderer.FLOOR, "between the sky band and the cloud floor");
        }
    }
}
