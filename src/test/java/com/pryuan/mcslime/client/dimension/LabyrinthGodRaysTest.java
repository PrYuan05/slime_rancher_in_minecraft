package com.pryuan.mcslime.client.dimension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.joml.Matrix4f;
import org.junit.jupiter.api.Test;

/** God rays over the Impossible Sky: only in the Sky, by day and dusk, none at night; the shaders match the mirror. */
class LabyrinthGodRaysTest {
    private static final float[] ON_SCREEN = {0.5F, 0.6F, 1.0F};

    @Test
    void byDayAndDuskNotAtNight() {
        float noon = LabyrinthGodRays.dayLeft(LabyrinthNight.nightFactor(6000));
        float dusk = LabyrinthGodRays.dayLeft(LabyrinthNight.nightFactor(12800));
        assertEquals(1.0F, noon, 1e-6F, "full by day");
        assertTrue(dusk > 0.3F && dusk < 0.9F, "weaker at dusk, still there: " + dusk);
        assertEquals(0.0F, LabyrinthGodRays.dayLeft(LabyrinthNight.nightFactor(13600)), 1e-6F, "gone at nightfall");
        assertEquals(0.0F, LabyrinthGodRays.dayLeft(LabyrinthNight.nightFactor(18000)), 1e-6F, "midnight untouched");
    }

    @Test
    void onlyInTheSky() {
        assertEquals(0.0F, LabyrinthGodRays.amount(0.0F, 0.0F, ON_SCREEN), 1e-6F, "other zones: none");
        assertEquals(LabyrinthGodRays.STRENGTH, LabyrinthGodRays.amount(1.0F, 0.0F, ON_SCREEN), 1e-6F);
        assertTrue(LabyrinthGodRays.STRENGTH <= 0.7F, "kept soft so the cloud tones still read");
    }

    @Test
    void sunBehindOrFarOffScreenGivesNone() {
        assertEquals(0.0F, LabyrinthGodRays.amount(1.0F, 0.0F, new float[]{0.5F, 0.5F, 0.0F}), 1e-6F, "behind");
        assertEquals(1.0F, LabyrinthGodRays.edgeFade(0.9F, 0.2F), 1e-6F, "on screen");
        float near = LabyrinthGodRays.edgeFade(1.2F, 0.5F);
        assertTrue(near > 0.3F && near < 1.0F, "just off the edge: " + near);
        assertEquals(0.0F, LabyrinthGodRays.edgeFade(-0.7F, 0.5F), 1e-6F, "far off");
    }

    @Test
    void sunProjectsTowardItsDirection() {
        // a camera looking straight along the sun: the sun at the screen's middle, in front
        float[] s = LabyrinthCloudLight.SUN_DIR;
        Matrix4f view = new Matrix4f().lookAlong(s[0], s[1], s[2], 0.0F, 1.0F, 0.0F);
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(70), 16 / 9F, 0.05F, 1000F);
        float[] sun = LabyrinthGodRays.sunScreen(proj, view);
        assertEquals(1.0F, sun[2], 1e-6F);
        assertEquals(0.5F, sun[0], 1e-4F);
        assertEquals(0.5F, sun[1], 1e-4F);
        // and looking away: behind
        Matrix4f back = new Matrix4f().lookAlong(-s[0], -s[1], -s[2], 0.0F, 1.0F, 0.0F);
        assertEquals(0.0F, LabyrinthGodRays.sunScreen(proj, back)[2], 1e-6F);
    }

    @Test
    void sunPlaceSurvivesTheTexture() {
        for (float uv : new float[]{-0.8F, 0.0F, 0.37F, 1.0F, 1.9F}) {
            int q = LabyrinthGodRays.quant16(uv);
            assertEquals(uv, LabyrinthGodRays.decode16(q >> 8, q & 255), 1e-4F);
        }
        int[] px = LabyrinthGodRays.encode(new float[]{0.25F, 0.75F, 1.0F}, 0.3F, LabyrinthGodRays.tint(0.0F));
        int u = (px[0] >> 16 & 255) << 8 | (px[0] >> 8 & 255), v = (px[0] & 255) << 8 | (px[0] >>> 24);
        assertEquals(0.25F, LabyrinthGodRays.decode16(u >> 8, u & 255), 1e-4F);
        assertEquals(0.75F, LabyrinthGodRays.decode16(v >> 8, v & 255), 1e-4F);
        assertEquals(Math.round(0.3F * 255), px[1] >>> 24, "amount in pixel 1's alpha");
    }

    @Test
    void warmByDayGoldenAtDusk() {
        float[] day = LabyrinthGodRays.tint(0.0F), dusk = LabyrinthGodRays.tint(0.58F);
        assertTrue(day[0] >= day[1] && day[1] >= day[2], "warm white");
        assertTrue(dusk[2] < day[2] && dusk[1] < day[1], "more golden at dusk");
    }

    @Test
    void aShaftStaysInRange() {
        float full = LabyrinthGodRays.fullShaft();
        assertTrue(full > 0.8F && full < 3.5F, "one long gap's sum: " + full);
        assertEquals(1.0F, LabyrinthGodRays.glow(0.0F), 1e-6F);
        assertTrue(LabyrinthGodRays.shaftCurve(0.2F) < 0.2F * 0.7F, "faint haze drops");
        assertTrue(LabyrinthGodRays.shaftCurve(0.9F) > 0.9F * 0.85F, "bright shafts stay");
        assertEquals(1.0F, LabyrinthGodRays.onLuma(0.3F), 1e-6F, "all of it on the walls and shade");
        assertEquals(LabyrinthGodRays.BRIGHT_KEEP, LabyrinthGodRays.onLuma(0.95F), 1e-6F, "a little on the pale sky and cloud tops");
        assertTrue(LabyrinthGodRays.glow(1.0F) < LabyrinthGodRays.GLOW_FLOOR + 0.01F, "faint far from the sun");
    }

    @Test
    void shaderConstantsMatchTheJavaMirror() throws IOException {
        String mask = read("labyrinth_rays_mask.fsh"), blur = read("labyrinth_rays_blur.fsh");
        assertEquals(LabyrinthGodRays.SKY_DEPTH, constant(mask, "SKY_DEPTH"), 1e-12F);
        assertEquals(LabyrinthGodRays.GLOW_RADIUS, constant(mask, "GLOW_RADIUS"), 1e-6F);
        assertEquals(LabyrinthGodRays.GLOW_FLOOR, constant(mask, "GLOW_FLOOR"), 1e-6F);
        assertEquals(LabyrinthGodRays.DENSITY, constant(blur, "DENSITY"), 1e-6F);
        assertEquals(LabyrinthGodRays.DECAY, constant(blur, "DECAY"), 1e-6F);
        assertEquals(LabyrinthGodRays.WEIGHT, constant(blur, "WEIGHT"), 1e-6F);
        assertEquals(LabyrinthGodRays.EXPOSURE, constant(blur, "EXPOSURE"), 1e-6F);
        String comp = read("labyrinth_rays_composite.fsh");
        assertEquals(LabyrinthGodRays.SHAFT_GAMMA, constant(comp, "SHAFT_GAMMA"), 1e-6F);
        assertEquals(LabyrinthGodRays.SHAFT_GAIN, constant(comp, "SHAFT_GAIN"), 1e-6F);
        assertEquals(LabyrinthGodRays.BRIGHT_LO, constant(comp, "BRIGHT_LO"), 1e-6F);
        assertEquals(LabyrinthGodRays.BRIGHT_HI, constant(comp, "BRIGHT_HI"), 1e-6F);
        assertEquals(LabyrinthGodRays.BRIGHT_KEEP, constant(comp, "BRIGHT_KEEP"), 1e-6F);
        Matcher n = Pattern.compile("const int SAMPLES = (\\d+);").matcher(blur);
        assertTrue(n.find());
        assertEquals(LabyrinthGodRays.SAMPLES, Integer.parseInt(n.group(1)));
        for (String src : new String[]{mask, blur}) {
            assertEquals(LabyrinthGodRays.UV_MIN, constant(src, "UV_MIN"), 1e-6F);
            assertEquals(LabyrinthGodRays.UV_RANGE, constant(src, "UV_RANGE"), 1e-6F);
        }
    }

    private static String read(String name) throws IOException {
        try (InputStream in = LabyrinthGodRaysTest.class.getResourceAsStream("/assets/mcslime/shaders/post/" + name)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static float constant(String src, String name) {
        Matcher m = Pattern.compile("const float " + name + " = ([-0-9.]+);").matcher(src);
        assertTrue(m.find(), name + " in the shader");
        return Float.parseFloat(m.group(1));
    }
}
