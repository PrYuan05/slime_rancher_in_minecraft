package com.pryuan.mcslime.client.dimension;

/**
 * Light for the Impossible Sky's cloud sea, the way shader packs make clouds read light and soft: over the sea's own
 * translucent cloud blocks (three tones at about 77%, #106: they stay what the eye sees) lies a stack of
 * {@link #SLICES} thin, faint sheets sharing one density field. Each sheet keeps only the density over its own threshold,
 * which rises with height, so the stack narrows into rounded puffs with gaps between them. The low sheets are a cool
 * shaded grey-blue (the clouds' undersides, seen in the gaps), the top ones warm white; every puff's thin rim catches
 * the light (silver lining), most when looking toward the sun. Pillars and walkways going down into the sea pass
 * through sheet after sheet, so they fade into it instead of stopping at a hard line. In the valleys there is no sheet
 * at all and even the crowns stay see-through, so the blocks' tones show everywhere; the sheets sit at .3 / .8 of a
 * block, never on a block face (no z-fighting), and under the cloud banks and their skirts (y 39 and up).
 *
 * <p>The per-pixel part runs in {@code assets/mcslime/shaders/core/labyrinth_cloud.fsh}; {@link #shade} is its Java
 * mirror, and the constants here must match the shader's (LabyrinthCloudLightTest reads the shader to check).
 */
public final class LabyrinthCloudLight {
    public static final int SLICES = 10;
    /**
     * Each sheet's height over {@link LabyrinthSkyLighting#CLOUD_SURFACE_Y}: half a block apart, a whole block apart
     * at the crowns; always .25 / .75 over the surface (.3 / .8 of a block), never on a block face. The tallest crowns
     * stand under 6 blocks over the sea, under the cloud banks and their skirts.
     */
    static final float[] OFFSETS = {0.25F, 0.75F, 1.25F, 1.75F, 2.25F, 2.75F, 3.25F, 3.75F, 4.75F, 5.75F};
    /** Blocks per texture repeat: wide puffs to go with their height. */
    public static final float TILE = 150.0F;

    /**
     * The bottom sheet keeps only the thicker half of the cloud, the top only the crowns: the valleys stay clear. The
     * thresholds step further apart from sheet to sheet than each edge is soft, so every sheet's rim is a step of its own.
     */
    static final float MASK_LO_BOTTOM = 0.6F, MASK_LO_TOP = 0.74F, MASK_SPAN = 0.012F;
    static final float[] SUN_DIR = {-0.86F, 0.42F, -0.29F};
    static final float HG_G = 0.45F, RIM_AMBIENT = 0.25F, NIGHT_LINING = 0.45F, LINING_AMOUNT = 1.0F, LINING_GAIN = 1.2F;
    static final float[] SUN_LINING = {1.06F, 1.0F, 0.9F}, MOON_LINING = {0.92F, 0.98F, 1.1F};
    static final float CORE_SHADE = 0.06F;
    /** The second density sample toward the sun (texture units, about 1.8 blocks) and how the slope lights. */
    static final float[] SUN_UV = {-0.0113F, -0.0038F};
    static final float SLOPE_GAIN = 6.0F, SLOPE_SHADE = 0.25F, SLOPE_LIGHT = 0.55F;
    /** The stacked look: the sheet one step up, seen toward the sun, shades this one (cool). */
    static final float STEP_H = 1.0F / (SLICES - 1), CAST_SHADE = 0.3F;
    static final float[] CAST_TINT = {0.84F, 0.88F, 1.0F};
    /** Soft only at the rim: {@link #CORE_DEPTH} of density deeper in, a sheet is {@link #CORE_BOOST} times as opaque. */
    static final float CORE_DEPTH = 0.06F, CORE_BOOST = 3.4F;

    /**
     * The undersides (low sheets): a dark cool blue-grey, about half the tops' value; the tones step evenly (linear in
     * height) up to a warm white at the top, so each sheet over a mound reads as its own step and the low mounds sit
     * darker than the high ones. The tops stay near the cloud blocks' white.
     */
    static final int UNDER = 0x6E7AA6, TOP = 0xFAF5EE;
    /** Each sheet's opacity, the low (dark) sheets more solid so the depth reads, the top ones lighter. */
    static final float ALPHA_BOTTOM = 0.22F, ALPHA_TOP = 0.14F;

    private LabyrinthCloudLight() {}

    /** Sheet {@code i}'s height in the stack: 0 the lowest, 1 the highest. */
    public static float sliceH(int i) {
        return i / (float) (SLICES - 1);
    }

    /** Sheet {@code i}'s height over the cloud surface, in blocks. */
    public static float sliceOffset(int i) {
        return OFFSETS[i];
    }

    /** A sheet's own colour by its height: cool undersides to warm white tops (times the day / night tint). */
    public static float[] sliceRgb(float h) {
        return LabyrinthSkyLighting.mix(LabyrinthSkyLighting.rgb(UNDER), LabyrinthSkyLighting.rgb(TOP), clamp01(h));
    }

    public static float sliceAlpha(float h) {
        return ALPHA_BOTTOM + (ALPHA_TOP - ALPHA_BOTTOM) * h;
    }

    /** How much of a texel of {@code density} a sheet at height {@code h} keeps: higher sheets keep only the cores. */
    public static float mask(float density, float h) {
        return smoothstep(lo(h), lo(h) + MASK_SPAN, density);
    }

    static float lo(float h) {
        return MASK_LO_BOTTOM + (MASK_LO_TOP - MASK_LO_BOTTOM) * h;
    }

    /** A sheet's opacity at {@code density}: its vertex alpha times the mask, near-opaque in a thick core. */
    public static float sheetAlpha(float density, float h) {
        float coreness = smoothstep(lo(h) + MASK_SPAN, lo(h) + MASK_SPAN + CORE_DEPTH, density);
        return sliceAlpha(h) * mask(density, h) * (1.0F + (CORE_BOOST - 1.0F) * coreness);
    }

    /** Forward scattering toward the sun: 1 looking straight at it, small looking away. {@code view} is normalised. */
    public static float forward(float[] view) {
        float len = (float) Math.sqrt(SUN_DIR[0] * SUN_DIR[0] + SUN_DIR[1] * SUN_DIR[1] + SUN_DIR[2] * SUN_DIR[2]);
        float c = (view[0] * SUN_DIR[0] + view[1] * SUN_DIR[1] + view[2] * SUN_DIR[2]) / len;
        float g2 = HG_G * HG_G;
        return (float) ((1.0F - g2) / Math.pow(1.0F + g2 - 2.0F * HG_G * c, 1.5F)) * (1.0F - HG_G) * (1.0F - HG_G) / (1.0F + HG_G);
    }

    /** As {@link #shade(float, float, float, float, float[], float, float[])} on flat cloud (no slope). */
    public static float[] shade(float density, float h, float day, float[] tint, float alpha, float[] view) {
        return shade(density, density, h, day, tint, alpha, view);
    }

    /**
     * The shader's colour for one texel: {@code towardSun} is the density {@link #SUN_UV} toward the sun, {@code tint}
     * and {@code alpha} the vertex colour, {@code view} the normalised direction from the eye. Returns rgba.
     */
    public static float[] shade(float density, float towardSun, float h, float day, float[] tint, float alpha, float[] view) {
        float m = mask(density, h);
        float slope = Math.max(-1.0F, Math.min(1.0F, (density - towardSun) * SLOPE_GAIN));
        float rim = 4.0F * m * (1.0F - m);
        float lining = clamp01((rim * (RIM_AMBIENT + (1.0F - RIM_AMBIENT) * forward(view)) * LINING_AMOUNT + SLOPE_LIGHT * Math.max(slope, 0.0F))
                * (NIGHT_LINING + (1.0F - NIGHT_LINING) * day));
        float core = (1.0F - CORE_SHADE * smoothstep(0.6F, 1.0F, m)) * (1.0F - SLOPE_SHADE * Math.max(-slope, 0.0F));
        float cast = castShade(density, towardSun, h);
        lining *= 1.0F - cast;
        float[] out = new float[4];
        for (int k = 0; k < 3; k++) {
            float body = tint[k] * core * (1.0F + (CAST_TINT[k] * (1.0F - CAST_SHADE) - 1.0F) * cast);
            float lit = Math.min(1.0F, tint[k] * LINING_GAIN * (MOON_LINING[k] + (SUN_LINING[k] - MOON_LINING[k]) * day));
            out[k] = body + (lit - body) * lining;
        }
        float coreness = smoothstep(lo(h) + MASK_SPAN, lo(h) + MASK_SPAN + CORE_DEPTH, density);
        out[3] = alpha * m * (1.0F + (CORE_BOOST - 1.0F) * coreness);
        return out;
    }

    /** How much the sheet one step up shades this texel: it covers the point toward the sun but not this one. */
    public static float castShade(float density, float towardSun, float h) {
        float up = h + STEP_H;
        if (up > 1.0F + 1e-4F) return 0.0F;
        return mask(towardSun, up) * (1.0F - mask(density, up));
    }

    private static float smoothstep(float e0, float e1, float x) {
        return smooth((x - e0) / (e1 - e0));
    }

    private static float smooth(float t) {
        t = clamp01(t);
        return t * t * (3.0F - 2.0F * t);
    }

    private static float clamp01(float t) {
        return Math.min(1.0F, Math.max(0.0F, t));
    }
}
