package com.pryuan.mcslime.client.overworld;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

/**
 * Scheme B of the overworld sky: SR2's soft cloud band along the horizon (its skybox has a ring of horizon clouds
 * under the open sky), drawn by the {@code mcslime:overworld_sky_band} post effect over the sky pixels only, so land,
 * trees and vanilla's clouds stay in front of it. The shader rebuilds each pixel's view direction from the camera
 * basis sent here ({@link #basis}), so the band sits on the real horizon whatever the camera's pitch.
 *
 * <p>The band is white by day, peach at sunrise and sunset, deep blue at night, lit on the sun's side and greyed in
 * rain. The shape constants are mirrored in {@code overworld_sky_band.fsh} (checked by the test).
 */
public final class OverworldSkyBand {
    /**
     * On by default (the user chose scheme B); {@code MCSLIME_OW_SKY_BAND=0} leaves the colours alone (scheme A) and
     * gives vanilla's clouds back.
     */
    public static final boolean ENABLED = !"0".equals(System.getenv("MCSLIME_OW_SKY_BAND"));

    // mirrored in overworld_sky_band.fsh: the camera basis' range in the parameter texture, the band's shape
    static final float VEC_MIN = -2.0F, VEC_RANGE = 4.0F;
    static final float SKY_DEPTH = 0.0000001F;
    /** The cloud tops: {@code BASE + RISE * noise} in sin(elevation); soft over {@code EDGE}; under the horizon, gone by {@code SINK}. */
    static final float BASE = 0.04F, RISE = 0.17F, EDGE = 0.022F, SINK = -0.04F;

    static final int DAY_LIT = 0xFFFFFF, DAY_SHADE = 0xB4D2EC;
    static final int GOLD_LIT = 0xFFC8A8, GOLD_SHADE = 0xC0A0C8;
    static final int NIGHT_LIT = 0x6A7AC8, NIGHT_SHADE = 0x2C3680;
    /** How much band shows: by day and night, a little less in rain. */
    static final float AMOUNT = 0.85F, RAIN_AMOUNT = 0.35F;

    // the soft overhead clouds in place of vanilla's (mirrored in the shader: the noise scale, its looping period in
    // cells, and the noise range that becomes cloud)
    static final float CLOUD_SCALE = 0.35F, CLOUD_PERIOD = 16.0F, COVER_LO = 0.50F, COVER_HI = 0.74F;
    /** The cloud plane's height over the camera (blocks): how fast the clouds slide by as you move. */
    static final float CLOUD_HEIGHT = 180.0F;
    /** Wind on the cloud plane, blocks a tick (vanilla's clouds drift about this fast). */
    static final float WIND_X = 0.05F, WIND_Z = 0.012F;
    static final float CLOUDS = 0.92F;
    /** In rain the sky clouds over: this much is added to the noise before the cover threshold. */
    static final float RAIN_COVER = 0.22F;

    public static final int PIXELS = 9;

    private OverworldSkyBand() {}

    /**
     * The view direction of a screen point is {@code normalize(F + x * R + y * U)} for its ndc {@code (x, y)}: from the
     * inverse of the projection times the view rotation (the camera at the origin). Scaled so |F| = 1. {F, R, U}.
     */
    public static float[][] basis(Matrix4fc projection, Matrix4fc viewRotation) {
        Matrix4f inv = new Matrix4f(projection).mul(viewRotation).invert();
        Vector4f c = inv.transform(new Vector4f(0, 0, 0.5F, 1));
        Vector4f px = inv.transform(new Vector4f(1, 0, 0.5F, 1)).sub(c);
        Vector4f py = inv.transform(new Vector4f(0, 1, 0.5F, 1)).sub(c);
        float s = (c.w < 0 ? -1.0F : 1.0F) / (float) Math.sqrt(c.x * c.x + c.y * c.y + c.z * c.z);
        return new float[][]{{c.x * s, c.y * s, c.z * s}, {px.x * s, px.y * s, px.z * s}, {py.x * s, py.y * s, py.z * s}};
    }

    /** The view direction at ndc (x, y), as the shader computes it. */
    static float[] dir(float[][] b, float x, float y) {
        float[] d = new float[3];
        for (int k = 0; k < 3; k++) d[k] = b[0][k] + x * b[1][k] + y * b[2][k];
        float len = (float) Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
        for (int k = 0; k < 3; k++) d[k] /= len;
        return d;
    }

    /** The band's lit and shaded colours for the sun height and rain: {lit rgb, shade rgb}, 0..1. */
    public static float[][] colours(float sunY, float rain) {
        return colours(sunY, rain, 0.0F);
    }

    /** As {@link #colours(float, float)}, darkened in a thunderstorm the way vanilla darkens its clouds. */
    public static float[][] colours(float sunY, float rain, float thunder) {
        float gold = OverworldSoftLight.golden(sunY), night = OverworldSky.nightAmount(sunY);
        float[] lit = OverworldSky.rgb(DAY_LIT), shade = OverworldSky.rgb(DAY_SHADE);
        lit = OverworldSky.toward(lit, OverworldSky.rgb(GOLD_LIT), gold);
        shade = OverworldSky.toward(shade, OverworldSky.rgb(GOLD_SHADE), gold);
        lit = OverworldSky.toward(lit, OverworldSky.rained(NIGHT_LIT, 0), night);
        shade = OverworldSky.toward(shade, OverworldSky.rained(NIGHT_SHADE, 0), night);
        float r = Math.max(0.0F, Math.min(1.0F, rain));
        for (float[] c : new float[][]{lit, shade}) {
            float g = 0.2126F * c[0] + 0.7152F * c[1] + 0.0722F * c[2];
            for (int k = 0; k < 3; k++) c[k] = c[k] + (g * 0.62F - c[k]) * r;
            OverworldSky.stormed(c, thunder);
        }
        return new float[][]{lit, shade};
    }

    public static float amount(float rain) {
        if (!ENABLED) return 0.0F;
        return AMOUNT + (RAIN_AMOUNT - AMOUNT) * Math.max(0.0F, Math.min(1.0F, rain));
    }

    /**
     * The parameter texture: 0-4 the basis (nine 16-bit values, two a pixel: r hi, g lo, b hi, a lo; the tenth slot
     * unused), 5 lit rgb and the amount, 6 shade rgb and the sun's azimuth / 2 pi. ARGB ints.
     */
    public static int[] encode(float[][] basis, float[][] colours, float amount, float sunAzimuth) {
        return encode(basis, colours, amount, sunAzimuth, new float[]{0, 0}, 0.0F, 0.0F);
    }

    /**
     * As {@link #encode(float[][], float[][], float, float)}, plus 7 the overhead clouds' offset (u, v: 16 bits each, as a
     * fraction of the noise's loop) and 8 the overhead clouds' amount and the extra cover.
     */
    public static int[] encode(float[][] basis, float[][] colours, float amount, float sunAzimuth, float[] offset,
                               float clouds, float cover) {
        float[] v = {basis[0][0], basis[0][1], basis[0][2], basis[1][0], basis[1][1], basis[1][2], basis[2][0], basis[2][1], basis[2][2], 0};
        int[] out = new int[PIXELS];
        for (int i = 0; i < 5; i++) {
            int a = quant16(v[i * 2]), b = quant16(v[i * 2 + 1]);
            out[i] = argb(b & 255, a >> 8, a & 255, b >> 8);
        }
        float az = (float) ((sunAzimuth / (2 * Math.PI)) % 1.0);
        if (az < 0) az += 1.0F;
        out[5] = argb(byteOf(amount), byteOf(colours[0][0]), byteOf(colours[0][1]), byteOf(colours[0][2]));
        out[6] = argb(byteOf(az), byteOf(colours[1][0]), byteOf(colours[1][1]), byteOf(colours[1][2]));
        int u = Math.round(frac(offset[0]) * 65535.0F), w = Math.round(frac(offset[1]) * 65535.0F);
        out[7] = argb(w & 255, u >> 8, u & 255, w >> 8);
        out[8] = argb(255, byteOf(clouds), byteOf(cover), 0);
        return out;
    }

    /**
     * Where the clouds are: the noise offset for a camera at (x, z) at this game time (ticks), as a fraction of the
     * noise's loop. A point on the cloud plane seen along a view ray is {@code camera / HEIGHT + ray.xz / ray.y} in
     * units of the plane's height, so walking slides the clouds by gently and the wind carries them on.
     */
    public static float[] offset(double x, double z, double ticks) {
        double u = (x + ticks * WIND_X) / CLOUD_HEIGHT * CLOUD_SCALE / CLOUD_PERIOD;
        double w = (z + ticks * WIND_Z) / CLOUD_HEIGHT * CLOUD_SCALE / CLOUD_PERIOD;
        return new float[]{(float) (u - Math.floor(u)), (float) (w - Math.floor(w))};
    }

    /** The overhead clouds: none when the player turned clouds off, else {@link #CLOUDS}. */
    public static float clouds(boolean playerClouds) {
        return ENABLED && playerClouds ? CLOUDS : 0.0F;
    }

    public static float cover(float rain) {
        return RAIN_COVER * Math.max(0.0F, Math.min(1.0F, rain));
    }

    private static float frac(float v) {
        return v - (float) Math.floor(v);
    }

    /** The sun's azimuth as the shader measures it: {@code atan(z, x)} of its direction. */
    public static float sunAzimuth(float[] sunDir) {
        return (float) Math.atan2(sunDir[2], sunDir[0]);
    }

    static int quant16(float v) {
        float t = Math.max(0.0F, Math.min(1.0F, (v - VEC_MIN) / VEC_RANGE));
        return Math.round(t * 65535.0F);
    }

    static float decode16(int hi, int lo) {
        return (hi * 256 + lo) / 65535.0F * VEC_RANGE + VEC_MIN;
    }

    private static int byteOf(float v) {
        return Math.round(Math.max(0.0F, Math.min(1.0F, v)) * 255.0F);
    }

    private static int argb(int a, int r, int g, int b) {
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
