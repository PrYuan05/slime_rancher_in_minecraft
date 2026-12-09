package com.pryuan.mcslime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pryuan.mcslime.vacpack.VacPitchChain;
import org.junit.jupiter.api.Test;

class VacPitchChainTest {
    @Test
    void consecutivePickupsClimbOneSemitoneEach() {
        int step = VacPitchChain.nextStep(-1, 0, 100, 20);
        assertEquals(0, step);
        float last = VacPitchChain.pitchFor(step);
        long t = 100;
        for (int i = 1; i <= VacPitchChain.MAX_STEP; i++) {
            t += 4;   // one full suction pulse
            step = VacPitchChain.nextStep(t - 4, step, t, 20);
            float p = VacPitchChain.pitchFor(step);
            assertTrue(p > last, "pitch must keep rising at step " + i);
            last = p;
        }
        assertEquals(2.0F, last, 1e-4F);
        assertEquals(VacPitchChain.MAX_STEP, VacPitchChain.nextStep(t, step, t + 4, 20), "holds at the top");
    }

    @Test
    void sameTickSharesNoteAndPauseResets() {
        assertEquals(5, VacPitchChain.nextStep(200, 5, 200, 20));
        assertEquals(6, VacPitchChain.nextStep(200, 5, 220, 20));
        assertEquals(0, VacPitchChain.nextStep(200, 5, 221, 20));
    }
}
