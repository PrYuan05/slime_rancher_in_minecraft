package com.pryuan.mcslime.client.dimension;

import org.joml.Matrix4fc;
import org.joml.Vector4f;

/**
 * God rays over the Impossible Sky (L6): shafts of light from the sun's side of the sky through the gaps between the
 * cloud mounds, the arches and the towers. Three passes in {@code post_effect/labyrinth_soft_light.json}:
 * <ol>
 * <li>{@code labyrinth_rays_mask}: the open sky (depth cleared, nothing drawn in front) is the light source, brightest
 *     round the sun ({@link #GLOW_RADIUS}), with a faint {@link #GLOW_FLOOR} everywhere; everything solid blocks it;</li>
 * <li>{@code labyrinth_rays_blur}: a radial blur of that toward the sun's place on the screen ({@link #SAMPLES} taps,
 *     {@link #DENSITY}, {@link #DECAY}, {@link #WEIGHT}, {@link #EXPOSURE}), so each gap smears into a shaft;</li>
 * <li>{@code labyrinth_rays_composite}: screen-blended over the graded image, tinted and scaled by {@link #amount}.</li>
 * </ol>
 * The sun is {@link LabyrinthCloudLight#SUN_DIR}, the same light that silvers the cloud slices. Only in the Sky (times
 * {@link LabyrinthSkyLighting#skyShare}), by day and at dusk, gone at night (the midnight colours are untouched).
 * {@code MCSLIME_GOD_RAYS=0} turns them off (amount 0, the composite passes the image through).
 */
public final class LabyrinthGodRays {
    public static final boolean DISABLED = "0".equals(System.getenv("MCSLIME_GOD_RAYS"));

    // ---- mirrored in the shaders (checked by LabyrinthGodRaysTest)
    /** Reverse-Z: the depth buffer is cleared to 0, so the open sky reads (about) 0 and anything drawn more. */
    static final float SKY_DEPTH = 0.0000001F;
    /**
     * v2 (user: 加強光束): the source is a tight white sun (the open sky only, within {@link #GLOW_RADIUS} screen
     * heights of it; {@link #GLOW_FLOOR} elsewhere), not the whole pale sky, so the shafts are the gaps it shines through.
     */
    static final float GLOW_RADIUS = 0.13F, GLOW_FLOOR = 0.0F;
    static final int SAMPLES = 64;
    static final float DENSITY = 1.0F, DECAY = 0.976F, WEIGHT = 0.04F, EXPOSURE = 2.2F;
    /** The composite's contrast curve on the shafts ({@code pow(s, GAMMA) * GAIN}): the faint haze between them drops, the shafts stay. */
    static final float SHAFT_GAMMA = 1.3F, SHAFT_GAIN = 1.0F;
    /**
     * The shafts brighten the darker parts of the picture (walls, shade) and only {@link #BRIGHT_KEEP} of them goes on
     * the bright ones (the pale sky, the white cloud tops), between luma {@link #BRIGHT_LO} and {@link #BRIGHT_HI}: the
     * beams read, the cloud tones and the sky's colour stay.
     */
    static final float BRIGHT_LO = 0.55F, BRIGHT_HI = 0.9F, BRIGHT_KEEP = 0.3F;

    // ---- Java only: what goes into the parameter texture
    /** The rays' strength by day in the heart of the Sky. */
    static final float STRENGTH = 0.7F;
    /** Night factors over which the rays go (late dusk), so they are gone before the stars are full. */
    static final float NIGHT_FROM = 0.45F, NIGHT_GONE = 0.95F;
    /** Warm white by day, a peach-gold at dusk. */
    static final float[] DAY_TINT = {1.0F, 0.95F, 0.84F}, DUSK_TINT = {1.0F, 0.7F, 0.45F};
    /** How far (in screen widths) past the edge the sun can be and still cast rays, fading to none. */
    static final float EDGE_MARGIN = 0.55F;
    /** The sun's screen place is stored as 16 bits over {@code UV_MIN .. UV_MIN + UV_RANGE}. */
    static final float UV_MIN = -1.0F, UV_RANGE = 3.0F;
    public static final int PIXELS = 3;
    /** Review aid, {@code MCSLIME_RAYS_DEBUG=mask|shafts}: the composite shows that pass alone; the renderer logs the sun. */
    public static final String DEBUG = System.getenv("MCSLIME_RAYS_DEBUG");

    private LabyrinthGodRays() {}

    /** The sun's screen place (texCoord, y up) and whether it is in front of the camera: {u, v, front 0/1}. */
    public static float[] sunScreen(Matrix4fc projection, Matrix4fc viewRotation) {
        float[] s = LabyrinthCloudLight.SUN_DIR;
        float len = (float) Math.sqrt(s[0] * s[0] + s[1] * s[1] + s[2] * s[2]);
        Vector4f v = new Vector4f(s[0] / len, s[1] / len, s[2] / len, 0.0F);
        viewRotation.transform(v);
        projection.transform(v);
        if (v.w <= 1e-4F) return new float[]{0.5F, 0.5F, 0.0F};
        return new float[]{v.x / v.w * 0.5F + 0.5F, v.y / v.w * 0.5F + 0.5F, 1.0F};
    }

    /** 1 with the sun on screen, easing to 0 by {@link #EDGE_MARGIN} past the nearest edge. */
    public static float edgeFade(float u, float v) {
        float out = Math.max(Math.max(-u, u - 1.0F), Math.max(-v, v - 1.0F));
        return 1.0F - smoothstep(0.0F, EDGE_MARGIN, out);
    }

    /** How much of the day's rays are left at this night factor: all by day, none from {@link #NIGHT_GONE}. */
    public static float dayLeft(float night) {
        return 1.0F - smoothstep(NIGHT_FROM, NIGHT_GONE, night);
    }

    /** The composite's amount: day, the Sky's share at the camera, the sun in front and near the screen. */
    public static float amount(float skyShare, float night, float[] sun) {
        if (DISABLED || sun[2] <= 0.0F) return 0.0F;
        return STRENGTH * skyShare * dayLeft(night) * edgeFade(sun[0], sun[1]);
    }

    public static float[] tint(float night) {
        float t = smoothstep(0.0F, 0.6F, night);
        float[] c = new float[3];
        for (int k = 0; k < 3; k++) c[k] = DAY_TINT[k] + (DUSK_TINT[k] - DAY_TINT[k]) * t;
        return c;
    }

    /** The parameter texture: 0 the sun's u and v (16 bits each: hi, lo), 1 tint rgb and the amount, 2 the debug view. ARGB ints. */
    public static int[] encode(float[] sun, float amount, float[] tint) {
        int u = quant16(sun[0]), v = quant16(sun[1]);
        return new int[]{
                argb(v & 255, u >> 8, u & 255, v >> 8),
                argb(byteOf(amount), byteOf(tint[0]), byteOf(tint[1]), byteOf(tint[2])),
                argb(255, "mask".equals(DEBUG) ? 255 : 0, "shafts".equals(DEBUG) ? 255 : 0, 0)
        };
    }

    static int quant16(float uv) {
        float t = clamp((uv - UV_MIN) / UV_RANGE, 0.0F, 1.0F);
        return Math.round(t * 65535.0F);
    }

    /** As the shaders read it back: {@code (hi * 255 * 256 + lo * 255) / 65535}. */
    static float decode16(int hi, int lo) {
        return (hi * 256 + lo) / 65535.0F * UV_RANGE + UV_MIN;
    }

    /** The radial blur's sum for a run of equal source texels: what one long open gap gives at full length. */
    static float fullShaft() {
        float sum = 0.0F, illum = 1.0F;
        for (int i = 0; i < SAMPLES; i++) {
            sum += illum * WEIGHT;
            illum *= DECAY;
        }
        return sum * EXPOSURE;
    }

    /** The composite's curve on one channel of the shafts. */
    static float shaftCurve(float s) {
        return (float) Math.pow(Math.max(0.0F, s), SHAFT_GAMMA) * SHAFT_GAIN;
    }

    /** How much of the shafts a pixel of this luma takes: all on the dark ones, {@link #BRIGHT_KEEP} on the brightest. */
    static float onLuma(float luma) {
        return 1.0F - (1.0F - BRIGHT_KEEP) * smoothstep(BRIGHT_LO, BRIGHT_HI, luma);
    }

    /** The source's strength {@code d} screen heights from the sun (aspect-corrected distance). */
    static float glow(float d) {
        return GLOW_FLOOR + (1.0F - GLOW_FLOOR) * (float) Math.exp(-(d * d) / (GLOW_RADIUS * GLOW_RADIUS));
    }

    static float smoothstep(float a, float b, float x) {
        float t = clamp((x - a) / (b - a), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static int byteOf(float v) {
        return Math.round(clamp(v, 0.0F, 1.0F) * 255.0F);
    }

    private static int argb(int a, int r, int g, int b) {
        return (a & 255) << 24 | (r & 255) << 16 | (g & 255) << 8 | (b & 255);
    }
}
