package com.pryuan.mcslime;

import com.pryuan.mcslime.client.AudioEnvelope;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies smooth fade-in, smooth fade-out (no abrupt cut-off), seamless mid-fade resumption,
 * and equal-power overlap ducking when multiple continuous sounds play simultaneously.
 */
class AudioEnvelopeAndOverlapTest {

    @Test
    void smoothFadeInAndFadeOutHaveNoAbruptJumps() {
        AudioEnvelope env = new AudioEnvelope(5, 6);
        float prev = 0.0F;
        for (int t = 1; t <= 5; t++) {
            float g = env.tick(true);
            assertTrue(g > prev, "Fade-in must rise monotonically at tick " + t);
            assertTrue(g - prev <= 0.45F, "Fade-in step too steep (would pop) at tick " + t);
            assertFalse(env.isFinished());
            prev = g;
        }
        assertEquals(1.0F, prev, 1e-5F, "Should reach full volume after fadeInTicks");

        // Sustain stays flat at 1.0
        assertEquals(1.0F, env.tick(true), 1e-5F);

        // Release: smooth fade-out over 6 ticks without hard cut-off
        for (int t = 1; t <= 6; t++) {
            float g = env.tick(false);
            assertTrue(g < prev, "Fade-out must fall monotonically at tick " + t);
            assertTrue(prev - g <= 0.40F, "Fade-out step too steep (would click) at tick " + t);
            prev = g;
        }
        assertEquals(0.0F, prev, 1e-5F, "Should reach silence after fadeOutTicks");
        assertTrue(env.isFinished(), "Envelope must mark finished once faded to 0");
    }

    @Test
    void retriggerDuringFadeOutResumesSeamlesslyWithoutCutOrReset() {
        AudioEnvelope env = new AudioEnvelope(5, 6);
        for (int i = 0; i < 5; i++) env.tick(true);
        assertEquals(1.0F, env.currentGain(), 1e-5F);

        // Fade out halfway (3 ticks)
        float midOut = 1.0F;
        for (int i = 0; i < 3; i++) midOut = env.tick(false);
        assertTrue(midOut > 0.2F && midOut < 0.8F, "Expected mid-fade gain, got " + midOut);
        assertFalse(env.isFinished());

        // Re-trigger immediately: must swell smoothly up from midOut (never snap to 0)
        float resumed = env.tick(true);
        assertTrue(resumed > midOut, "Resuming during fade-out should swell smoothly upward");
        assertFalse(env.isFinished());
    }

    @Test
    void overlappingSourcesKeepConstantPerceivedEnergyWithoutClipping() {
        assertEquals(1.0F, AudioEnvelope.overlapGain(1), 1e-5F);
        float prev = 1.0F;
        for (int n = 2; n <= 8; n++) {
            float g = AudioEnvelope.overlapGain(n);
            assertTrue(g < prev, "More overlapping sources must duck individual gain");
            // Equal-power law: n * g^2 == 1.0 (total RMS loudness never exceeds single-source peak)
            assertEquals(1.0F, n * g * g, 1e-4F, "Combined RMS energy must remain 1.0 for n=" + n);
            prev = g;
        }
    }
}
