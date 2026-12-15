package com.pryuan.mcslime.client.overworld;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The overworld sky: SR2's blue night (not black), pink-peach sunsets, rain still grey; the band's mirror. */
class OverworldSkyTest {

    @Test
    void nightIsDeepBlueNotBlack() {
        assertEquals(0.0F, OverworldSky.nightAmount(0.5F), 1e-6F, "day: the biome's own sky");
        assertEquals(1.0F, OverworldSky.nightAmount(-0.5F), 1e-6F);
        float[] black = {0, 0, 0};
        for (var e : OverworldSky.NIGHTS.entrySet()) {
            float[] c = OverworldSky.toward(black, OverworldSky.rained(e.getValue().sky(), 0), 1.0F);
            assertTrue(c[2] > c[0] && c[2] > 0.25F, "blue night over " + e.getKey());
        }
    }

    @Test
    void rainStillGreysTheNight() {
        float[] clear = OverworldSky.rained(OverworldSky.DEFAULT.sky(), 0.0F), wet = OverworldSky.rained(OverworldSky.DEFAULT.sky(), 1.0F);
        float spreadClear = clear[2] - clear[0], spreadWet = wet[2] - wet[0];
        assertTrue(spreadWet < spreadClear * 0.3F, "less colour in rain");
        assertTrue(wet[2] < clear[2], "darker in rain");
        float[] vanilla = {1.0F, 0.5F, 0.2F};
        float[] rainyGlow = OverworldSky.glow(vanilla, 1.0F);
        assertEquals(vanilla[2], rainyGlow[2], 1e-6F, "rain keeps vanilla's glow");
        float[] glow = OverworldSky.glow(vanilla, 0.0F);
        assertTrue(glow[2] > 0.5F && glow[0] > 0.9F, "pink-peach sunset");
    }

    @Test
    void bandBasisRebuildsTheViewDirection() {
        Matrix4f proj = new Matrix4f().perspective((float) Math.toRadians(70), 16 / 9F, 0.05F, 1000);
        Matrix4f view = new Matrix4f().lookAlong(new Vector3f(-1, 0.2F, 0.3F), new Vector3f(0, 1, 0));
        float[][] b = OverworldSkyBand.basis(proj, view);
        float[] centre = OverworldSkyBand.dir(b, 0, 0);
        Vector3f look = new Vector3f(-1, 0.2F, 0.3F).normalize();
        assertEquals(look.x, centre[0], 1e-3F);
        assertEquals(look.y, centre[1], 1e-3F);
        assertEquals(look.z, centre[2], 1e-3F);
        assertTrue(OverworldSkyBand.dir(b, 0, 1)[1] > centre[1], "screen top looks higher");
        for (float[] v : b) for (float x : v) assertTrue(x > OverworldSkyBand.VEC_MIN && x < OverworldSkyBand.VEC_MIN + OverworldSkyBand.VEC_RANGE);
        int q = OverworldSkyBand.quant16(0.3F);
        assertEquals(0.3F, OverworldSkyBand.decode16(q >> 8, q & 255), 1e-4F);
    }

    @Test
    void bandColoursFollowTheDay() {
        float[][] noon = OverworldSkyBand.colours(1.0F, 0), dusk = OverworldSkyBand.colours(0.05F, 0), night = OverworldSkyBand.colours(-0.6F, 0);
        assertTrue(noon[0][2] > 0.95F, "white by day");
        assertTrue(dusk[0][0] > dusk[0][2] + 0.1F, "peach at sunset");
        assertTrue(night[0][2] > night[0][0] && night[0][2] < 0.8F, "deep blue at night");
    }

    @Test
    void softCloudsDriftAndRespectThePlayer() {
        float[] a = OverworldSkyBand.offset(0, 0, 0), b = OverworldSkyBand.offset(0, 0, 2400);
        assertTrue(b[0] != a[0], "the wind carries the clouds");
        float[] loop = OverworldSkyBand.offset(OverworldSkyBand.CLOUD_HEIGHT * OverworldSkyBand.CLOUD_PERIOD / OverworldSkyBand.CLOUD_SCALE, 0, 0);
        assertEquals(0.0F, Math.min(loop[0], 1.0F - loop[0]), 1e-3F, "one loop of the noise wraps back");
        assertEquals(0.0F, OverworldSkyBand.clouds(false), 0.0F, "clouds off in the options: none");
        assertTrue(OverworldSkyBand.clouds(true) > 0.5F);
        assertTrue(OverworldSkyBand.cover(1.0F) > OverworldSkyBand.cover(0.0F), "rain clouds the sky over");
        assertTrue(OverworldSkyBand.colours(0.8F, 1.0F, 1.0F)[0][1] < OverworldSkyBand.colours(0.8F, 1.0F, 0.0F)[0][1] * 0.6F, "darker in a storm");
        int[] px = OverworldSkyBand.encode(OverworldSkyBand.basis(new org.joml.Matrix4f().perspective(1.2F, 16F / 9F, 0.05F, 1000F), new org.joml.Matrix4f()),
                OverworldSkyBand.colours(0.8F, 0), 0.85F, 0, new float[]{0.25F, 0.5F}, 0.92F, 0);
        assertEquals(OverworldSkyBand.PIXELS, px.length);
        int u = ((px[7] >> 16) & 255) << 8 | ((px[7] >> 8) & 255), w = (px[7] & 255) << 8 | (px[7] >>> 24);
        assertEquals(0.25F, u / 65535.0F, 1e-4F);
        assertEquals(0.5F, w / 65535.0F, 1e-4F);
    }

    @Test
    void bandShaderMatchesTheMirror() throws IOException {
        String src;
        try (InputStream in = OverworldSkyTest.class.getResourceAsStream("/assets/mcslime/shaders/post/overworld_sky_band.fsh")) {
            assertNotNull(in);
            src = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertEquals(OverworldSkyBand.VEC_MIN, constant(src, "VEC_MIN"), 1e-6F);
        assertEquals(OverworldSkyBand.VEC_RANGE, constant(src, "VEC_RANGE"), 1e-6F);
        assertEquals(OverworldSkyBand.SKY_DEPTH, constant(src, "SKY_DEPTH"), 1e-12F);
        assertEquals(OverworldSkyBand.BASE, constant(src, "BASE"), 1e-6F);
        assertEquals(OverworldSkyBand.RISE, constant(src, "RISE"), 1e-6F);
        assertEquals(OverworldSkyBand.EDGE, constant(src, "EDGE"), 1e-6F);
        assertEquals(OverworldSkyBand.SINK, constant(src, "SINK"), 1e-6F);
        assertEquals(OverworldSkyBand.CLOUD_SCALE, constant(src, "CLOUD_SCALE"), 1e-6F);
        assertEquals(OverworldSkyBand.CLOUD_PERIOD, constant(src, "CLOUD_PERIOD"), 1e-6F);
        assertEquals(OverworldSkyBand.COVER_LO, constant(src, "COVER_LO"), 1e-6F);
        assertEquals(OverworldSkyBand.COVER_HI, constant(src, "COVER_HI"), 1e-6F);
    }

    private static float constant(String src, String name) {
        Matcher m = Pattern.compile("const float " + name + " = ([-0-9.eE]+);").matcher(src);
        assertTrue(m.find(), name);
        return Float.parseFloat(m.group(1));
    }
}
