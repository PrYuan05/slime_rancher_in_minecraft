package com.pryuan.mcslime.client;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Geyser sounds: a stopped jet's loop ends and sputters once, walking away only fades it, and few run at once. */
class GeyserMixTest {
    private static List<Long> run(GeyserMix mix, int ticks, double distance, boolean spouting) {
        List<Long> ends = new ArrayList<>();
        for (int i = 0; i < ticks; i++) {
            mix.report(1L, distance, spouting);
            ends.addAll(mix.tick());
        }
        return ends;
    }

    @Test
    void stoppedJetEndsItsLoopAndSputtersOnce() {
        GeyserMix mix = new GeyserMix();
        assertTrue(run(mix, 40, 4, true).isEmpty(), "sputters while it runs");
        assertEquals(1.0F, mix.gain(1L), 1e-4F);
        assertEquals(List.of(1L), run(mix, 1, 4, false));
        assertTrue(mix.playing(1L) && mix.gain(1L) > 0, "cut off instead of fading");
        for (int i = 0; i < GeyserMix.FADE_OUT; i++) {
            float before = mix.gain(1L);
            assertTrue(run(mix, 1, 4, false).isEmpty(), "sputters twice");
            assertTrue(mix.gain(1L) <= before);
        }
        assertFalse(mix.playing(1L), "the loop goes on after the jet stopped");
        assertTrue(run(mix, 100, 4, false).isEmpty());
        assertEquals(0.0F, mix.gain(1L));
    }

    @Test
    void everyBurstSputtersOnce() {
        GeyserMix mix = new GeyserMix();
        int ends = 0;
        for (int burst = 0; burst < 5; burst++) ends += run(mix, 70, 5, true).size() + run(mix, 170, 5, false).size();
        assertEquals(5, ends);
    }

    @Test
    void walkingAwayFadesWithoutASputter() {
        GeyserMix mix = new GeyserMix();
        run(mix, 20, 10, true);
        assertTrue(run(mix, GeyserMix.FADE_OUT + 1, GeyserMix.RANGE + 1, true).isEmpty());
        assertEquals(0.0F, mix.gain(1L));
        run(mix, 20, GeyserMix.RANGE + 1, false);
        assertFalse(mix.playing(1L));
    }

    @Test
    void onlyTheNearestFewAreHeardAndNoLouderThanOne() {
        GeyserMix mix = new GeyserMix();
        for (int t = 0; t < 60; t++) {
            for (long k = 1; k <= 8; k++) mix.report(k, 2 + k, true);
            assertTrue(mix.tick().isEmpty());
        }
        float power = 0;
        int heard = 0;
        for (long k = 1; k <= 8; k++) {
            float g = mix.gain(k);
            if (g > 0) { heard++; assertTrue(k <= GeyserMix.MAX, "geyser " + k + " heard before a nearer one"); }
            power += g * g;
        }
        assertEquals(GeyserMix.MAX, heard);
        assertEquals(1.0F, power, 1e-3F);
    }

    @Test
    void twoAtLikeDistancesDoNotSwap() {
        GeyserMix mix = new GeyserMix();
        for (int t = 0; t < 200; t++) {
            for (long k = 1; k < GeyserMix.MAX; k++) mix.report(k, 3, true);
            mix.report(4L, t % 2 == 0 ? 8 : 7.2, true);      // nearer than 5 every other tick
            mix.report(5L, 7.6, true);
            mix.tick();
            assertEquals(0.0F, mix.gain(4L), "took the place of one already heard at tick " + t);
            assertTrue(mix.gain(5L) > 0);
        }
    }
}
