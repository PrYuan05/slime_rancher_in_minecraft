package com.pryuan.mcslime.client;

/**
 * Smooth S-curve fade-in / fade-out envelope and equal-power overlap ducking math for
 * continuous/looping client sounds (Vacpack suction, Jetpack, Dervish Cyclone, Gordo Aura).
 *
 * <p>Kept pure-Java (no Minecraft client runtime dependencies) so fade curves, rapid re-trigger
 * resumption, and multi-source overlap loudness can be verified deterministically by unit tests.
 */
public final class AudioEnvelope {
    private final int fadeInTicks;
    private final int fadeOutTicks;
    private float level; // linear progress 0..1
    private boolean finished;

    public AudioEnvelope(int fadeInTicks, int fadeOutTicks) {
        this.fadeInTicks = Math.max(1, fadeInTicks);
        this.fadeOutTicks = Math.max(1, fadeOutTicks);
        this.level = 0.0F;
        this.finished = false;
    }

    /**
     * Advances the envelope by 1 tick.
     * - While {@code active} is true, rises smoothly toward 1.0 (resuming seamlessly if previously fading out).
     * - While {@code active} is false, falls smoothly toward 0.0 and marks {@link #isFinished()} once silent.
     *
     * @return smoothstepped gain in [0.0, 1.0]
     */
    public float tick(boolean active) {
        if (active) {
            finished = false;
            level = Math.min(1.0F, level + (1.0F / fadeInTicks));
        } else {
            level = Math.max(0.0F, level - (1.0F / fadeOutTicks));
            if (level <= 0.0F) {
                finished = true;
            }
        }
        return smoothStep(level);
    }

    public float currentGain() {
        return smoothStep(level);
    }

    public boolean isFinished() {
        return finished;
    }

    /** Cubic Hermite smoothstep (3t^2 - 2t^3): zero derivative at endpoints to prevent clicks/pops. */
    public static float smoothStep(float t) {
        float c = Math.max(0.0F, Math.min(1.0F, t));
        return c * c * (3.0F - 2.0F * c);
    }

    /**
     * Equal-power overlap ducking factor {@code 1 / sqrt(activeSources)} so N simultaneous overlapping
     * sounds keep constant perceived energy without clipping or distorting.
     */
    public static float overlapGain(int activeSources) {
        return 1.0F / (float) Math.sqrt(Math.max(1, activeSources));
    }
}
