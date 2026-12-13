package com.pryuan.mcslime.client.dimension;

/**
 * The Impossible Sky's night stars: procedural, drawn on a dome by {@code assets/mcslime/shaders/core/labyrinth_stars.fsh}
 * (no texture). Many fine white / pale lavender stars and a few bright cyan, pink and violet ones (about 4% of all) that
 * twinkle slowly, over a faint lavender-blue nebula band. Only in the Impossible Sky (the sky dome's own share), only at
 * night: they fade in over the end of dusk and out over dawn, and thin out toward the horizon.
 *
 * <p>This class mirrors the shader's constants (LabyrinthStarsTest keeps them in step) and holds the parts the CPU
 * decides: tonight's star amount.
 */
public final class LabyrinthStars {
    static final float FINE_SCALE = 120.0F, FINE_CHANCE = 0.06F, FINE_SIZE = 0.09F;
    static final float BRIGHT_SCALE = 40.0F, BRIGHT_CHANCE = 0.025F, BRIGHT_SIZE = 0.05F;
    static final float HORIZON_LOW = 0.04F, HORIZON_HIGH = 0.3F;
    static final float TWINKLE_SPEED = 0.8F, TWINKLE_DEPTH = 0.35F;
    static final float NEBULA_ALPHA = 0.1F;
    /** The stars come out over this stretch of {@link LabyrinthNight#nightFactor} (late dusk; early dawn going back). */
    static final float NIGHT_FROM = 0.45F, NIGHT_FULL = 0.85F;

    private LabyrinthStars() {}

    /** How strongly the stars show for tonight's night factor: 0 by day and early dusk, 1 deep in the night. */
    public static float amount(float night) {
        return smoothstep(NIGHT_FROM, NIGHT_FULL, night);
    }

    /** Thinning toward the horizon, by the view direction's height (y of the unit vector). */
    public static float horizon(float dirY) {
        return smoothstep(HORIZON_LOW, HORIZON_HIGH, dirY);
    }

    /** The bright stars' share of all stars (cells on the sphere grow with the square of a layer's scale). */
    public static float brightShare() {
        float fine = FINE_CHANCE * FINE_SCALE * FINE_SCALE, bright = BRIGHT_CHANCE * BRIGHT_SCALE * BRIGHT_SCALE;
        return bright / (fine + bright);
    }

    private static float smoothstep(float e0, float e1, float x) {
        float t = Math.min(1.0F, Math.max(0.0F, (x - e0) / (e1 - e0)));
        return t * t * (3.0F - 2.0F * t);
    }
}
