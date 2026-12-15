package com.pryuan.mcslime.client.overworld;

import com.pryuan.mcslime.client.dimension.LabyrinthGodRays;
import org.joml.Matrix4fc;
import org.joml.Vector4f;

/**
 * God rays over the Rainbow Island archipelago: the light of vanilla's moving sun through the trees, rock spires and
 * ruins. The same three screen passes as the labyrinth's ({@link LabyrinthGodRays}: a sky-only light source round the
 * sun at a low resolution, a radial blur toward it, a screen blend), copied as {@code shaders/post/overworld_rays_*}
 * so the labyrinth's stay as they are. The constants below are mirrored in those shaders (checked by the test).
 *
 * <p>The sun is where {@code SkyRenderer} draws it, from the frame's sun angle; the rays are full by day, gold at
 * sunrise and sunset, gone once the sun is down, in rain, under water and with {@code MCSLIME_OW_GOD_RAYS=0}.
 */
public final class OverworldGodRays {
    public static final boolean DISABLED = "0".equals(System.getenv("MCSLIME_OW_GOD_RAYS"));

    // mirrored in overworld_rays_mask.fsh: sky depth (reverse-Z, cleared to 0) and the source round the sun
    static final float SKY_DEPTH = 0.0000001F;
    static final float GLOW_RADIUS = 0.10F, GLOW_FLOOR = 0.0F;
    // mirrored in overworld_rays_blur.fsh
    static final int SAMPLES = 64;
    static final float DENSITY = 1.0F, DECAY = 0.976F, WEIGHT = 0.04F, EXPOSURE = 2.2F;
    // mirrored in overworld_rays_composite.fsh: the shafts' curve, and how much of them the brightest pixels take
    static final float SHAFT_GAMMA = 1.3F, SHAFT_GAIN = 1.0F;
    static final float BRIGHT_LO = 0.55F, BRIGHT_HI = 0.9F, BRIGHT_KEEP = 0.3F;
    // mirrored in the mask and blur: the sun's uv range in the parameter texture
    static final float UV_MIN = -1.0F, UV_RANGE = 3.0F;

    /** The composite's amount with the sun up, in view, in clear weather. */
    static final float STRENGTH = 0.7F;
    static final float[] DAY_TINT = {1.0F, 0.96F, 0.86F}, GOLD_TINT = {1.0F, 0.72F, 0.42F};
    /** Same layout as the labyrinth's parameter texture ({@link LabyrinthGodRays#encode}). */
    public static final int PIXELS = LabyrinthGodRays.PIXELS;

    private OverworldGodRays() {}

    /**
     * The sun's direction for the frame's sun angle (radians), as {@code SkyRenderer} places it: rotate Y by -90
     * degrees, then X by the angle, then up. That is {@code (-sin a, cos a, 0)}: overhead at noon, west at sunset.
     */
    public static float[] sunDir(float angle) {
        return new float[]{(float) -Math.sin(angle), (float) Math.cos(angle), 0.0F};
    }

    /** The sun's screen place (texCoord, y up) and whether it is in front of the camera: {u, v, front 0/1}. */
    public static float[] sunScreen(Matrix4fc projection, Matrix4fc viewRotation, float[] dir) {
        Vector4f v = new Vector4f(dir[0], dir[1], dir[2], 0.0F);
        viewRotation.transform(v);
        projection.transform(v);
        if (v.w <= 1e-4F) return new float[]{0.5F, 0.5F, 0.0F};
        return new float[]{v.x / v.w * 0.5F + 0.5F, v.y / v.w * 0.5F + 0.5F, 1.0F};
    }

    /** 0..1, how much of the day's rays the sun height gives: all once it is clear of the horizon, none below it. */
    public static float sunUp(float sunY) {
        return OverworldSoftLight.smoothstep(-0.02F, 0.10F, sunY);
    }

    /** 0..1, what the rain leaves: all when clear, none from mid rain on. */
    public static float clearSky(float rain) {
        return 1.0F - OverworldSoftLight.smoothstep(0.05F, 0.5F, rain);
    }

    /** The composite's amount: the sun up and near the screen, clear weather, the camera not in a fluid. */
    public static float amount(float sunY, float rain, boolean submerged, float[] sun) {
        if (DISABLED || submerged || sun[2] <= 0.0F) return 0.0F;
        return STRENGTH * sunUp(sunY) * clearSky(rain) * LabyrinthGodRays.edgeFade(sun[0], sun[1]);
    }

    /** Warm white by day, gold with the sun low ({@link OverworldSoftLight#golden}). */
    public static float[] tint(float sunY) {
        float t = OverworldSoftLight.golden(sunY);
        float[] c = new float[3];
        for (int k = 0; k < 3; k++) c[k] = DAY_TINT[k] + (GOLD_TINT[k] - DAY_TINT[k]) * t;
        return c;
    }

    public static int[] encode(float[] sun, float amount, float[] tint) {
        return LabyrinthGodRays.encode(sun, amount, tint);
    }
}
