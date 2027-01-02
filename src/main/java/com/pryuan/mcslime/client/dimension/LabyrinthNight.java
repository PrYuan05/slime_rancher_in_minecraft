package com.pryuan.mcslime.client.dimension;

import com.pryuan.mcslime.world.labyrinth.LabyrinthZone;
import java.util.EnumMap;
import java.util.Map;

/**
 * Night in the Grey Labyrinth. The labyrinth's own time is fixed, so night follows the Rainbow Island (overworld)
 * clock, as the slime spawner's night-only slimes already do ({@code LabyrinthSlimeSpawner.isNight}).
 *
 * <p>At night the fog and the sky darken and cool to each zone's indigo (never a bright white mist at midnight), the
 * blocks' unlit ambient light turns a dim indigo while lamp light stays warm and bright, the Impossible Sky's dome and
 * cloud sea go deep blue-violet, and the Dream Land's fog thins so its glowing lamps and purple grass carry.
 * Pure Java apart from the per-frame {@link #current()} value, so the curve and the palette are unit-tested.
 */
public final class LabyrinthNight {
    /** Dusk: night rises from 0 at 11800 to 1 at 13600 (vanilla's sunset); dawn: falls from 22300 back to 0 at 24000. */
    static final int DUSK_START = 11800, DUSK_END = 13600, DAWN_START = 22300, DAWN_END = 24000;

    /** Each zone's fog / sky colour at midnight: dark, cool indigos, a little of the zone's own hue kept. */
    private static final Map<LabyrinthZone, Integer> NIGHT_FOG = new EnumMap<>(LabyrinthZone.class);
    static {
        NIGHT_FOG.put(LabyrinthZone.SKY, 0x262C58);         // deep blue-violet over the cloud sea
        NIGHT_FOG.put(LabyrinthZone.CORE, 0x22345A);        // indigo with the Core's teal
        NIGHT_FOG.put(LabyrinthZone.LAVA, 0x382444);        // wine-indigo: the lava glows against it, not a red haze
        NIGHT_FOG.put(LabyrinthZone.WATER, 0x1E2C4C);       // deep teal-indigo
        NIGHT_FOG.put(LabyrinthZone.DREAM, 0x2A2860);       // deep indigo, the lamps and the purple grass show
        NIGHT_FOG.put(LabyrinthZone.TERRARIUM, 0x22364E);   // night blue-teal
    }

    /** The dimension's daytime ambient light (dimension_type ambient_light_color) and its midnight colour. */
    static final int AMBIENT_DAY = 0xB4B8C8, AMBIENT_NIGHT = 0x7E84B4;
    /** The Sky's own haze at midnight (= its zone night fog). */
    static final int NIGHT_SKY_FOG = 0x262C58;

    /** The Impossible Sky at midnight: zenith, horizon band and the cloud sea's base (its haze is the zone's night fog). */
    static final int SKY_ZENITH_NIGHT = 0x1A1E4C, SKY_HORIZON_NIGHT = 0x363C74, CLOUD_BASE_NIGHT = 0x56608E;
    /** Full-bright cloud layers (white puffs) are multiplied by this at midnight: a dim blue-violet. */
    static final float[] CLOUD_TINT_NIGHT = {0.42F, 0.46F, 0.66F};
    /** How much farther the Dream Land's fog sits at midnight (light fog). */
    static final float DREAM_NIGHT_FOG_STRETCH = 0.6F;

    private static volatile float current;

    private LabyrinthNight() {}

    /** Tonight's amount for this frame (0 by day, 1 at midnight); set once a frame before the level renders. */
    public static float current() {
        return current;
    }

    public static void setCurrent(float night) {
        current = Math.min(1.0F, Math.max(0.0F, night));
    }

    /** 0 through the day, easing to 1 over dusk, 1 through the night, easing back to 0 over dawn. */
    public static float nightFactor(long overworldTime) {
        long t = Math.floorMod(overworldTime, 24000L);
        if (t < DUSK_START) return 0.0F;
        float dusk = smooth((t - DUSK_START) / (float) (DUSK_END - DUSK_START));
        float dawn = 1.0F - smooth((t - DAWN_START) / (float) (DAWN_END - DAWN_START));
        return dusk * dawn;
    }

    public static float[] nightFogRgb(LabyrinthZone zone) {
        return LabyrinthSkyLighting.rgb(NIGHT_FOG.get(zone));
    }

    /** The midnight fog colour at a place, blended across zone borders with the fog colours' own weights. */
    public static float[] nightFogRgbAt(double x, double y, double z) {
        float[] w = LabyrinthSoftLight.zoneWeights(x, y, z);
        float[] out = new float[3];
        for (LabyrinthZone zn : LabyrinthZone.values()) {
            if (w[zn.ordinal()] <= 0.0F) continue;
            float[] c = nightFogRgb(zn);
            for (int k = 0; k < 3; k++) out[k] += c[k] * w[zn.ordinal()];
        }
        return out;
    }

    /** {@code day} moved toward the midnight colour {@code nightHex} by {@code night}. */
    public static float[] toward(float[] day, int nightHex, float night) {
        if (night <= 0.0F) return day;
        return LabyrinthSkyLighting.mix(day, LabyrinthSkyLighting.rgb(nightHex), Math.min(1.0F, night));
    }

    /** The final fog colour at a place moved toward the zones' midnight indigo (and with it the zones' plain sky). */
    public static float[] fog(float[] day, double x, double y, double z, float night) {
        if (night <= 0.0F) return day;
        return LabyrinthSkyLighting.mix(day, nightFogRgbAt(x, y, z), Math.min(1.0F, night));
    }

    /**
     * The blocks' unlit ambient light at night: {@code day} (the zone biome's own ambient colour) scaled per channel by
     * {@link #AMBIENT_NIGHT} / {@link #AMBIENT_DAY} at midnight, so it only ever darkens and cools - the Lava Depths'
     * violet ambient (#5E3A80) must not be lifted toward a fixed indigo.
     */
    public static float[] ambient(float[] day, float night) {
        float n = Math.min(1.0F, Math.max(0.0F, night));
        if (n <= 0.0F) return day;
        float[] d = LabyrinthSkyLighting.rgb(AMBIENT_DAY), m = LabyrinthSkyLighting.rgb(AMBIENT_NIGHT);
        float[] out = new float[3];
        for (int k = 0; k < 3; k++) out[k] = day[k] * (1.0F + (m[k] / d[k] - 1.0F) * n);
        return out;
    }

    /** The full-bright cloud layers' tint multiplier: white by day, {@link #CLOUD_TINT_NIGHT} at midnight. */
    public static float[] cloudTint(float night) {
        float n = Math.min(1.0F, Math.max(0.0F, night));
        return new float[]{1.0F + (CLOUD_TINT_NIGHT[0] - 1.0F) * n, 1.0F + (CLOUD_TINT_NIGHT[1] - 1.0F) * n,
                1.0F + (CLOUD_TINT_NIGHT[2] - 1.0F) * n};
    }

    /** Fog planes multiplier: 1, or up to 1 + {@link #DREAM_NIGHT_FOG_STRETCH} deep in the Dream Land at midnight. */
    public static float fogStretch(double x, double y, double z, float night) {
        if (night <= 0.0F) return 1.0F;
        return 1.0F + DREAM_NIGHT_FOG_STRETCH * LabyrinthSoftLight.zoneWeights(x, y, z)[LabyrinthZone.DREAM.ordinal()] * Math.min(1.0F, night);
    }

    private static float smooth(float t) {
        t = Math.min(1.0F, Math.max(0.0F, t));
        return t * t * (3.0F - 2.0F * t);
    }
}
