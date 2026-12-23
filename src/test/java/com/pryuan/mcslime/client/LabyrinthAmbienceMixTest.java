package com.pryuan.mcslime.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The Labyrinth's running sounds: three kinds at most, quieter with distance, never a jump in loudness. */
class LabyrinthAmbienceMixTest {
    private static final double NONE = Double.POSITIVE_INFINITY;

    private static LabyrinthAmbienceMix settled(double... distances) {
        LabyrinthAmbienceMix mix = new LabyrinthAmbienceMix(12, 12, 12, 12, 12);
        for (int t = 0; t < 60; t++) mix.tick(distances);
        return mix;
    }

    private static int heard(LabyrinthAmbienceMix mix) {
        int n = 0;
        for (int k = 0; k < 5; k++) if (mix.gain(k) > 0.0F) n++;
        return n;
    }

    @Test
    void onlyTheNearestThreeKindsAreHeard() {
        LabyrinthAmbienceMix mix = settled(8, 3, 6, 5, 7);
        assertEquals(LabyrinthAmbienceMix.MAX, heard(mix));
        assertEquals(0.0F, mix.gain(0));
        assertEquals(0.0F, mix.gain(4));
    }

    @Test
    void quieterWithDistanceAndSilentAtItsRange() {
        float last = 2.0F;
        for (double d = 2; d <= 12; d++) {
            float g = settled(d, NONE, NONE, NONE, NONE).gain(0);
            assertTrue(g < last, "no quieter at " + d);
            last = g;
        }
        assertEquals(0.0F, last);
    }

    @Test
    void severalAtOnceAreEachTurnedDown() {
        assertTrue(settled(2, 2, 2, NONE, NONE).gain(0) < settled(2, NONE, NONE, NONE, NONE).gain(0));
    }

    @Test
    void neverJumpsAndEndsSilentWhenTheSourceGoes() {
        LabyrinthAmbienceMix mix = new LabyrinthAmbienceMix(12, 12, 12, 12, 12);
        double[][] scenes = {{1, 1, 1, 1, 1}, {NONE, 1, 11, 1, 1}, {1, NONE, NONE, NONE, NONE}, {NONE, NONE, NONE, NONE, NONE}};
        for (double[] scene : scenes) {
            for (int t = 0; t < 30; t++) {
                float[] before = new float[5];
                for (int k = 0; k < 5; k++) before[k] = mix.gain(k);
                mix.tick(scene);
                for (int k = 0; k < 5; k++) assertEquals(before[k], mix.gain(k), LabyrinthAmbienceMix.STEP + 1e-6F);
            }
        }
        assertEquals(0, heard(mix));
    }

    @Test
    void stopsWhenOutOfRangeAndStartsAgainOnComingBack() {
        LabyrinthAmbienceMix mix = settled(4, NONE, NONE, NONE, NONE);
        float near = mix.gain(0);
        for (int t = 0; t < 20; t++) mix.tick(new double[]{12.5, NONE, NONE, NONE, NONE});
        assertEquals(0.0F, mix.gain(0), "still heard a second after walking away");
        mix.tick(new double[]{4, NONE, NONE, NONE, NONE});
        assertTrue(mix.gain(0) > 0.0F && mix.gain(0) < near, "does not fade in again");
        for (int t = 0; t < 20; t++) mix.tick(new double[]{4, NONE, NONE, NONE, NONE});
        assertEquals(near, mix.gain(0), 1e-6F);
    }

    @Test
    void twoAlikeDoNotSwapPlaces() {
        LabyrinthAmbienceMix mix = settled(3, 4, 6, NONE, NONE);
        for (int t = 0; t < 100; t++) {
            mix.tick(new double[]{3, 4, 6, t % 2 == 0 ? 5.5 : 6.5, NONE});
            assertEquals(0.0F, mix.gain(3), "took the place of one as near");
        }
    }
}
