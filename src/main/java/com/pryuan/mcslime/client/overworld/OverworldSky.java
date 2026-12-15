package com.pryuan.mcslime.client.overworld;

import java.util.Map;

/**
 * The Rainbow Island archipelago's sky after SR2's: where vanilla's day timeline multiplies the night sky to black,
 * SR2's night is a deep, saturated blue (violet over Starlight Strand, plum over Ember Valley, brighter over Powderfall
 * Bluffs); its sunrise and sunset glow is pink-peach rather than orange; its night clouds stay blue; its stars are
 * brighter. The day sky colours stay the biomes' own ({@code minecraft:visual/sky_color}).
 *
 * <p>Applied on the client, over what vanilla computed for the frame ({@link OverworldSkyRenderer}), so the biome JSON
 * and the weather ({@code WeatherSkyClient}) stay as they are: in rain the night targets are greyed and darkened in
 * turn, so the storm still reads grey. Pure Java, unit-tested.
 */
public final class OverworldSky {

    /** One island's night: the sky, the fog the horizon fades into, the clouds. RGB ints. */
    public record Night(int sky, int fog, int clouds) {}

    // SR2 references: docs/art_spec_v7/references/worldgen_walkthrough/02 (0:36:40, 0:46:40), 03 (1:03:20, 4:42:05)
    static final Night DEFAULT = new Night(0x1C2E86, 0x2A3C8E, 0x34449A);
    static final Map<String, Night> NIGHTS = Map.of(
            "mcslime:rainbow_fields", DEFAULT,
            "mcslime:slime_sea", new Night(0x1A3088, 0x28428E, 0x32489C),
            "mcslime:ember_valley_basin", new Night(0x2A1E5A, 0x3A2450, 0x44305E),
            "mcslime:ember_valley_volcano", new Night(0x2A1A4A, 0x3A2040, 0x402A50),
            "mcslime:powderfall_bluffs", new Night(0x1E3A9A, 0x2E4AA0, 0x3A54A8),
            "mcslime:starlight_strand_blue", new Night(0x2A1C7A, 0x3A2A88, 0x40338E),
            "mcslime:starlight_strand_pink", new Night(0x341A74, 0x46287E, 0x4A3088));

    /** SR2's sunrise and sunset glow: pink-peach (vanilla's alpha, how strong, is kept). */
    static final int GLOW = 0xFF9A8C;
    /** Stars: vanilla's brightness times this, at most 1. */
    static final float STAR_GAIN = 1.6F;
    /** In full rain the night targets keep this much of their colour (the rest goes grey) and this much light. */
    static final float RAIN_COLOUR = 0.25F, RAIN_LIGHT = 0.55F;

    private OverworldSky() {}

    public static Night night(String biome) {
        return NIGHTS.getOrDefault(biome, DEFAULT);
    }

    /** 0..1, how much of the night colours: none with the sun up, all once it is under the horizon, blue twilight between. */
    public static float nightAmount(float sunY) {
        return 1.0F - OverworldSoftLight.smoothstep(-0.22F, 0.06F, sunY);
    }

    /** A night colour with the rain's greying: toward its own grey and darker. */
    public static float[] rained(int rgb, float rain) {
        float[] c = rgb(rgb);
        float r = clamp(rain);
        float grey = 0.2126F * c[0] + 0.7152F * c[1] + 0.0722F * c[2];
        float keep = 1.0F - (1.0F - RAIN_COLOUR) * r, light = 1.0F - (1.0F - RAIN_LIGHT) * r;
        for (int k = 0; k < 3; k++) c[k] = (grey + (c[k] - grey) * keep) * light;
        return c;
    }

    /** {@code in} (vanilla's colour, 0..1) moved toward the night target (already rained) by the night amount. */
    public static float[] toward(float[] in, float[] target, float amount) {
        float t = clamp(amount);
        return new float[]{in[0] + (target[0] - in[0]) * t, in[1] + (target[1] - in[1]) * t, in[2] + (target[2] - in[2]) * t};
    }

    /** The sunrise / sunset glow's colour, as SR2's pink-peach; the rain takes it back toward vanilla's. */
    public static float[] glow(float[] in, float rain) {
        return toward(in, rgb(GLOW), 1.0F - clamp(rain));
    }

    public static float stars(float in) {
        return Math.min(1.0F, in * STAR_GAIN);
    }

    /** Thunderstorm: down toward this share of the colour (vanilla's clouds and sky darken in a storm too). */
    static final float STORM_LIGHT = 0.45F;

    /** Darkens {@code c} in place for the thunder level (0..1); returns it. */
    public static float[] stormed(float[] c, float thunder) {
        float k = 1.0F + (STORM_LIGHT - 1.0F) * Math.max(0.0F, Math.min(1.0F, thunder));
        for (int i = 0; i < 3; i++) c[i] *= k;
        return c;
    }

    static float[] rgb(int hex) {
        return new float[]{((hex >> 16) & 255) / 255.0F, ((hex >> 8) & 255) / 255.0F, (hex & 255) / 255.0F};
    }

    static Night mix(Night a, Night b, float t) {
        if (t <= 0.0F) return a;
        if (t >= 1.0F) return b;
        return new Night(OverworldSoftLight.mixRgb(a.sky(), b.sky(), t), OverworldSoftLight.mixRgb(a.fog(), b.fog(), t),
                OverworldSoftLight.mixRgb(a.clouds(), b.clouds(), t));
    }

    private static float clamp(float v) {
        return Math.max(0.0F, Math.min(1.0F, v));
    }
}
