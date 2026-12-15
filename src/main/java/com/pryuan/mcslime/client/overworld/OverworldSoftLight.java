package com.pryuan.mcslime.client.overworld;

import com.pryuan.mcslime.client.dimension.LabyrinthSoftLight.Profile;
import java.util.Map;

/**
 * The Rainbow Island archipelago's soft light, after SR2's painted look: the same screen grading as the Grey
 * Labyrinth's ({@link com.pryuan.mcslime.client.dimension.LabyrinthSoftLight}: shadows lean cool, lit faces a touch
 * warm, a gentle contrast curve, a faint bloom on the brightest things and a light vignette), with one {@link Profile}
 * per island biome. The {@code mcslime:overworld_light} post effect reads it through the same 4 x 1 parameter
 * texture layout ({@link com.pryuan.mcslime.client.dimension.LabyrinthSoftLight#encode}).
 *
 * <p>The overworld has a real day: the profile moves toward {@link #GOLDEN} while the sun is low, toward {@link #NIGHT}
 * once it is down, and toward {@link #RAIN} (grey, flat) with the rain. Pure Java, so it is unit-tested.
 */
public final class OverworldSoftLight {

    // SR2's paint light, kept light-handed: highlight amount <= 0.10 and shadow amount <= 0.15 by day
    static final Map<String, Profile> PROFILES = Map.of(
            // Rainbow Fields: warm sun on the grass, clear blue-teal shade, saturated
            "mcslime:rainbow_fields", new Profile(0x5A86C8, 0.12F, 0xFFE2B0, 0.08F, 0.06F, 1.08F, 0.18F, 0.82F, 0.08F, 0.0F),
            // the Slime Sea: cool aqua shade, white-gold glints, a glow on the bright water
            "mcslime:slime_sea", new Profile(0x4C9CB8, 0.12F, 0xFFF0D0, 0.06F, 0.06F, 1.06F, 0.20F, 0.80F, 0.08F, 0.0F),
            // Ember Valley: orange light, purple shade (the dark red rock reads cool on its shadow side), more glow
            "mcslime:ember_valley_basin", new Profile(0x7060A8, 0.14F, 0xFFC27A, 0.10F, 0.08F, 1.04F, 0.24F, 0.76F, 0.10F, 0.15F),
            "mcslime:ember_valley_volcano", new Profile(0x7060A8, 0.14F, 0xFFC27A, 0.10F, 0.08F, 1.04F, 0.26F, 0.74F, 0.10F, 0.15F),
            // Powderfall Bluffs: lavender shade on the snow, pale gold light, the snow's glow kept soft
            "mcslime:powderfall_bluffs", new Profile(0x7480D0, 0.14F, 0xFFE6C8, 0.06F, 0.06F, 1.02F, 0.20F, 0.84F, 0.08F, 0.0F),
            // Starlight Strand: dreamy violet shade, a pink-warm light
            "mcslime:starlight_strand_blue", new Profile(0x6A60C8, 0.14F, 0xFFC8D8, 0.08F, 0.06F, 1.06F, 0.24F, 0.78F, 0.10F, 0.0F),
            "mcslime:starlight_strand_pink", new Profile(0x6A60C8, 0.14F, 0xFFC8D8, 0.08F, 0.06F, 1.06F, 0.24F, 0.78F, 0.10F, 0.0F));

    /** Any other overworld biome: the mildest grading. */
    static final Profile DEFAULT = new Profile(0x6680C0, 0.10F, 0xFFE8C8, 0.06F, 0.05F, 1.04F, 0.16F, 0.82F, 0.08F, 0.0F);
    /** Sunrise and sunset: gold-orange on the lit faces, a rosier violet shade. */
    static final Profile GOLDEN = new Profile(0x7A68B8, 0.14F, 0xFFB070, 0.14F, 0.08F, 1.06F, 0.24F, 0.76F, 0.12F, 0.0F);
    /** Night: indigo shade, warm lamp light on what it reaches, more glow round the lamps and glowing plants. */
    static final Profile NIGHT = new Profile(0x3C44B0, 0.15F, 0xFFC07A, 0.08F, 0.06F, 1.00F, 0.26F, 0.72F, 0.14F, 0.0F);
    /** Rain: grey-blue, flat, a little less colour and almost no warm light. */
    static final Profile RAIN = new Profile(0x707C98, 0.10F, 0xE8ECF0, 0.02F, 0.04F, 0.92F, 0.10F, 0.86F, 0.10F, 0.0F);

    /** How far toward {@link #GOLDEN} with the sun on the horizon. */
    static final float GOLDEN_MAX = 0.7F;

    private OverworldSoftLight() {}

    public static Profile profile(String biome) {
        return PROFILES.getOrDefault(biome, DEFAULT);
    }

    /** 0..1, how golden the light is: most with the sun just over the horizon, none at midday or by night. */
    public static float golden(float sunY) {
        float up = smoothstep(-0.12F, 0.04F, sunY);
        return up * (1.0F - smoothstep(0.08F, 0.45F, sunY));
    }

    /** 0..1, how far into the night: 0 while the sun is up, 1 once it is well under the horizon. */
    public static float night(float sunY) {
        return 1.0F - smoothstep(-0.30F, -0.02F, sunY);
    }

    /** The biome's profile at this sun height (the sun direction's y) and rain level (0..1). */
    public static Profile at(String biome, float sunY, float rain) {
        Profile p = profile(biome);
        p = mix(p, GOLDEN, golden(sunY) * GOLDEN_MAX);
        p = mix(p, NIGHT, night(sunY));
        return mix(p, RAIN, clamp(rain, 0.0F, 1.0F));
    }

    /** {@code a} moved toward {@code b} by {@code t}: every value, both tints and the shadow desaturation. */
    public static Profile mix(Profile a, Profile b, float t) {
        if (t <= 0.0F) return a;
        if (t >= 1.0F) return b;
        return new Profile(mixRgb(a.shadowTint(), b.shadowTint(), t), lerp(a.shadowAmount(), b.shadowAmount(), t),
                mixRgb(a.highlightTint(), b.highlightTint(), t), lerp(a.highlightAmount(), b.highlightAmount(), t),
                lerp(a.contrast(), b.contrast(), t), lerp(a.saturation(), b.saturation(), t),
                lerp(a.bloom(), b.bloom(), t), lerp(a.bloomThreshold(), b.bloomThreshold(), t),
                lerp(a.vignette(), b.vignette(), t), lerp(a.shadowDesaturate(), b.shadowDesaturate(), t));
    }

    /** How much of the way to the target this frame goes, easing over about {@code seconds}. */
    public static float ease(float dtSeconds, float seconds) {
        if (dtSeconds <= 0.0F) return 0.0F;
        return 1.0F - (float) Math.exp(-dtSeconds / seconds);
    }

    static int mixRgb(int a, int b, float t) {
        int r = Math.round(lerp((a >> 16) & 255, (b >> 16) & 255, t));
        int g = Math.round(lerp((a >> 8) & 255, (b >> 8) & 255, t));
        int bl = Math.round(lerp(a & 255, b & 255, t));
        return (r << 16) | (g << 8) | bl;
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    static float smoothstep(float e0, float e1, float x) {
        float t = clamp((x - e0) / (e1 - e0), 0.0F, 1.0F);
        return t * t * (3.0F - 2.0F * t);
    }

    private static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
