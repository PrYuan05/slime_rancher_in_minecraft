package com.pryuan.mcslime.mechanic.corefight;

import com.pryuan.mcslime.mechanic.corefight.CoreFightScore.Fed;
import com.pryuan.mcslime.mechanic.corefight.CoreFightScore.Part;
import org.junit.jupiter.api.Test;

import static com.pryuan.mcslime.mechanic.corefight.CoreFightRules.*;
import static org.junit.jupiter.api.Assertions.*;

/** The bars and turns of the last battle, without a world. */
class CoreFightScoreTest {
    private static CoreFightScore atBarrier() {
        CoreFightScore s = new CoreFightScore();
        for (int i = 0; i < GROWTHS_TO_CLEAR; i++) s.growthBurst();
        return s;
    }

    private static void open(CoreFightScore s, int intake) {
        for (int i = 1; i < SLIMES_TO_OPEN; i++) assertEquals(Fed.IN, s.feed(intake));
        assertEquals(Fed.OPENED, s.feed(intake));
    }

    @Test
    void eachGrowthTakesAnEqualPiece() {
        CoreFightScore s = new CoreFightScore();
        for (int i = 0; i < GROWTHS_TO_CLEAR; i++) {
            assertEquals(Part.GROWTHS, s.part());
            assertEquals(1 - i / 18.0F, s.bar(), 1e-6);
            assertEquals(i < 6 ? 0 : i < 12 ? 1 : 2, s.fierceness(), "after " + i + " growths");
            assertFalse(s.sprayBarrier(), "there is no barrier yet");
            assertEquals(Fed.SHUT, s.feed(0), "no slimes in the first part");
            s.growthBurst();
        }
        assertEquals(Part.BARRIER, s.part());
        assertEquals(1.0F, s.bar(), "the second part has a full bar of its own");
        s.growthBurst();
        assertEquals(1.0F, s.bar());
    }

    @Test
    void firstIntakeShotIntoIsTheOneOfTheRound() {
        CoreFightScore s = atBarrier();
        assertEquals(-1, s.intake());
        assertEquals(Fed.IN, s.feed(1));
        assertEquals(Fed.OTHER_INTAKE, s.feed(0));
        assertEquals(1, s.slimes(), "the other intake took it");
        for (int i = 2; i < SLIMES_TO_OPEN; i++) s.feed(1);
        assertFalse(s.isOpen());
        assertEquals(Fed.OPENED, s.feed(1));
        assertEquals(Fed.SHUT, s.feed(1), "no more slimes while the sprinkler runs");
        for (int i = 0; i < OPEN_TICKS; i++) s.tick();
        assertEquals(-1, s.intake(), "both wait again");
        assertEquals(Fed.IN, s.feed(0));
    }

    @Test
    void barrierIsHurtOnlyWhileItIsOpen() {
        CoreFightScore s = atBarrier();
        assertFalse(s.sprayBarrier());
        assertEquals(1.0F, s.bar());
        open(s, 0);
        for (int i = 1; i < OPEN_TICKS; i++) assertFalse(s.tick(), "shut after " + i + " ticks");
        assertTrue(s.sprayBarrier(), "the last tick still counts");
        assertTrue(s.tick());
        assertFalse(s.tick(), "it shuts once");
        float left = s.bar();
        assertTrue(left < 1.0F);
        assertFalse(s.sprayBarrier());
        assertEquals(left, s.bar(), "a shut barrier keeps what it has lost and loses no more");
    }

    @Test
    void wonInTwoOrThreeRoundsWithTheSmallestTank() {
        CoreFightScore s = atBarrier();
        int rounds = 0;
        while (s.part() == Part.BARRIER) {
            rounds++;
            open(s, rounds % 2);
            for (int i = 0; i < 32; i++) s.sprayBarrier();
            for (int i = 0; i < OPEN_TICKS; i++) s.tick();
        }
        assertTrue(rounds == 2 || rounds == 3, rounds + " rounds");
        assertEquals(Part.WON, s.part());
        assertEquals(0.0F, s.bar());
        assertFalse(s.isOpen());
        assertFalse(s.sprayBarrier());
        assertEquals(Fed.SHUT, s.feed(0));
    }
}
