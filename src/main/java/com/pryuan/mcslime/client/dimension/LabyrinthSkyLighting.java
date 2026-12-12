package com.pryuan.mcslime.client.dimension;

import com.pryuan.mcslime.world.labyrinth.LabyrinthZone;

/**
 * The Impossible Sky's (L6) own light, after SR2's cloud-sea frames: a light blue sky over a deeper blue-violet haze,
 * so far walls and towers fall back into it while lamps and glow blocks near the player stay bright. The haze takes a
 * soft sunset lavender up high (y 100 and over) and a light blue-purple down by the cloud sea (y 30-60).
 *
 * <p>Everything is weighted by {@link #skyShare}: the Sky's share of the zone blend at the camera column. It is 0 in
 * every other zone, so their sky and fog are untouched, and it eases in over the same 48-block border blend as the
 * zone colours in {@link LabyrinthZone#fogRgbAt}. Pure Java, so the palette and the distances are unit-tested.
 */
public final class LabyrinthSkyLighting {
    /** Height band of the tint: below LOW_Y the low palette, above HIGH_Y the high one, smoothstep between. */
    public static final double LOW_Y = 60.0D, HIGH_Y = 100.0D;

    // haze that distant geometry fades into (and the clear colour under the horizon)
    static final int FOG_LOW = 0x5A64A4;       // blue-violet over the cloud sea
    static final int FOG_HIGH = 0x6A5A9C;      // lavender-violet up high
    // the sky's band just above the horizon
    static final int HORIZON_LOW = 0xA8B6E8;   // light blue-purple
    static final int HORIZON_HIGH = 0xCFB8E4;  // soft sunset lavender
    /** Up high the zenith leans this far toward lavender; it stays a light blue. */
    static final int ZENITH_HIGH_TINT = 0xC6C4EC;
    static final float ZENITH_HIGH_MIX = 0.08F;
    /** The cloud sea's base colour under the puffs. */
    static final int CLOUD_BASE = 0xE2E9F8;

    /** Fog distances in the Sky: fog starts close and is full by FAR, so a wall ~96 blocks out is mostly haze. */
    public static final float FOG_NEAR = 8.0F, FOG_FAR = 136.0F;

    private LabyrinthSkyLighting() {}

    /**
     * The Sky's share of the zone blend at (x, z), with the weights of {@link LabyrinthZone#fogRgbAt}: 1 deep in the
     * Sky (and over the open clouds beyond every zone), 0 inside any other zone, eased across the 48-block border.
     */
    public static float skyShare(double x, double z) {
        int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
        double sky = 0, total = 0;
        for (LabyrinthZone zn : LabyrinthZone.values()) {
            double w = Math.max(0, 1 - zn.distance(bx, bz) / 48.0);
            if (w <= 0) continue;
            w = w * w * w;
            total += w;
            if (zn == LabyrinthZone.SKY) sky += w;
        }
        if (total <= 0) return 1.0F;
        return (float) (sky / total);
    }

    /** 0 at or below {@link #LOW_Y}, 1 at or above {@link #HIGH_Y}, smoothstep between. */
    public static float heightT(double camY) {
        double t = Math.min(1.0D, Math.max(0.0D, (camY - LOW_Y) / (HIGH_Y - LOW_Y)));
        return (float) (t * t * (3.0D - 2.0D * t));
    }

    public static float[] fogRgb(double camY) {
        return mix(rgb(FOG_LOW), rgb(FOG_HIGH), heightT(camY));
    }

    public static float[] horizonRgb(double camY) {
        return mix(rgb(HORIZON_LOW), rgb(HORIZON_HIGH), heightT(camY));
    }

    /** The zone's own sky colour ({@link LabyrinthZone#SKY}), leaning a little toward lavender up high. */
    public static float[] zenithRgb(double camY) {
        return mix(LabyrinthZone.SKY.fogRgbF(), rgb(ZENITH_HIGH_TINT), heightT(camY) * ZENITH_HIGH_MIX);
    }

    /** Sky dome, horizon layer opacity: none well below the horizon, full from just under it up. */
    public static float horizonAlpha(float elevDeg) {
        return smooth((elevDeg + 14.0F) / 12.0F);
    }

    /** Sky dome, zenith layer opacity over the horizon layer: none at the horizon, full from about 26 degrees up. */
    public static float zenithAlpha(float elevDeg) {
        return smooth((elevDeg - 2.0F) / 24.0F);
    }

    /** Sky dome, cloud floor (far cloud sea colour) opacity: full from 6 degrees under the horizon down. */
    public static float floorAlpha(float elevDeg) {
        return 1.0F - smooth((elevDeg + 6.0F) / 5.0F);
    }

    /** Sky dome, the white-blue cloud base under the player: full from 40 degrees down, gone by 10 under the horizon. */
    public static float nadirAlpha(float elevDeg) {
        return 1.0F - smooth((elevDeg + 40.0F) / 30.0F);
    }

    /** The cloud sea's own colour straight below: a light blue-white (the layers' puffs are white on it). */
    public static float[] cloudBaseRgb(double camY) {
        return mix(rgb(CLOUD_BASE), cloudHazeRgb(camY), 0.15F);
    }

    private static float smooth(float t) {
        t = Math.min(1.0F, Math.max(0.0F, t));
        return t * t * (3.0F - 2.0F * t);
    }

    /** Where the cloud sea's own fade toward {@link #cloudHazeRgb} starts and ends (blocks from the eye). */
    public static final float CLOUD_HAZE_NEAR = 24.0F, CLOUD_HAZE_FAR = 230.0F;

    /** The far cloud sea's colour: the horizon's light blue-purple / lavender, a third of the way to the haze. */
    public static float[] cloudHazeRgb(double camY) {
        return mix(horizonRgb(camY), fogRgb(camY), 0.35F);
    }

    /** How far a cloud vertex {@code dist} blocks away has faded toward {@link #cloudHazeRgb}: 0 near, 0.85 at the rim. */
    public static float cloudHazeAmount(float dist) {
        return 0.85F * smooth((dist - CLOUD_HAZE_NEAR) / (CLOUD_HAZE_FAR - CLOUD_HAZE_NEAR));
    }

    /** {@code base} moved toward the Sky's haze by {@code share}; {@code base} itself when the share is 0. */
    public static float[] blendFog(float[] base, double camY, float share) {
        if (share <= 0.0F) return base;
        return mix(base, fogRgb(camY), Math.min(1.0F, share));
    }

    /** Fog {near, far} moved toward the Sky's by {@code share}; the input unchanged when the share is 0. */
    public static float[] blendDistances(float near, float far, float share) {
        if (share <= 0.0F) return new float[]{near, far};
        float s = Math.min(1.0F, share);
        float skyFar = Math.min(far, FOG_FAR);
        float skyNear = Math.min(FOG_NEAR, skyFar * 0.5F);
        return new float[]{near + (skyNear - near) * s, far + (skyFar - far) * s};
    }

    /** How much fog a point {@code dist} blocks away gets with fog planes {near, far} (vanilla's linear fog). */
    public static float fogAmount(float dist, float near, float far) {
        if (dist <= near) return 0.0F;
        if (dist >= far) return 1.0F;
        return (dist - near) / (far - near);
    }

    /** Relative luminance (Rec. 709) of linear-ish 0..1 sRGB components, enough to rank colours. */
    public static float luminance(float[] c) {
        return 0.2126F * c[0] + 0.7152F * c[1] + 0.0722F * c[2];
    }

    static float[] rgb(int hex) {
        return new float[]{((hex >> 16) & 255) / 255F, ((hex >> 8) & 255) / 255F, (hex & 255) / 255F};
    }

    static float[] mix(float[] a, float[] b, float t) {
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }
}
