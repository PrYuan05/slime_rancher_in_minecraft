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
        assertEquals(1.0F, LabyrinthCloudLight.mask(0.7F, 0.0F), 1e-6F);   // the bottom sheet is solid in the body
        assertEquals(0.0F, LabyrinthCloudLight.mask(0.7F, 1.0F), 1e-6F);   // the top one only where the puff is thickest
        assertEquals(1.0F, LabyrinthCloudLight.mask(1.0F, 1.0F), 1e-6F);
        assertTrue(LabyrinthCloudLight.sliceOffset(0) > 0.0F && LabyrinthCloudLight.sliceOffset(LabyrinthCloudLight.SLICES - 1) < 5.0F);
    }

    private static float stackOpacity(float density) {
        float clear = 1.0F;
        for (int i = 0; i < LabyrinthCloudLight.SLICES; i++) {
            float h = LabyrinthCloudLight.sliceH(i);
            clear *= 1.0F - LabyrinthCloudLight.sliceAlpha(h) * LabyrinthCloudLight.mask(density, h);
        }
        return 1.0F - clear;
    }

    @Test
    void puffCoresAreNearlySolidAndTheGapsBetweenThemThin() {
        assertTrue(stackOpacity(1.0F) > 0.88F, "a puff's core: " + stackOpacity(1.0F));
        assertTrue(stackOpacity(0.6F) > 0.15F && stackOpacity(0.6F) < 0.75F, "its flank: " + stackOpacity(0.6F));
        assertTrue(stackOpacity(0.45F) < 0.05F, "the gaps: " + stackOpacity(0.45F));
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
        assertTrue(b > 0.5F && b < 0.97F, "the bottom sheet covers most of the sea, with gaps: " + b);
        assertTrue(t > 0.04F && t < 0.4F, "the top sheet only the puffs' crowns: " + t);
    }

    @Test
    void undersidesAreCoolShadeAndTopsWarmWhite() {
        float[] under = LabyrinthCloudLight.sliceRgb(0.0F), top = LabyrinthCloudLight.sliceRgb(1.0F);
        assertTrue(lum(under) < lum(top) - 0.08F);
        assertTrue(under[2] - under[0] > 0.08F, "undersides cool");
        assertTrue(top[0] >= top[2], "tops warm");
        assertTrue(lum(top) > 0.93F && lum(under) > 0.78F, "still a light sea");
    }

    @Test
    void puffRimsCatchTheLightMostTowardTheSun() {
        float[] toward = norm(LabyrinthCloudLight.SUN_DIR[0], -0.15F, LabyrinthCloudLight.SUN_DIR[2]);
        float[] away = norm(-LabyrinthCloudLight.SUN_DIR[0], -0.15F, -LabyrinthCloudLight.SUN_DIR[2]);
        float[] tint = LabyrinthCloudLight.sliceRgb(0.4F);
        float rimD = 0.66F;   // m about 0.5 at h 0.4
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
    void theShadeKeepsTheVertexOpacityTimesTheMask() {
        float[] v = norm(0.0F, -1.0F, 0.0F);
        assertEquals(0.3F, LabyrinthCloudLight.shade(1.0F, 0.0F, 1.0F, WHITE, 0.3F, v)[3], 1e-6F);
        assertEquals(0.0F, LabyrinthCloudLight.shade(0.3F, 0.0F, 1.0F, WHITE, 0.3F, v)[3], 1e-6F);
    }
}
