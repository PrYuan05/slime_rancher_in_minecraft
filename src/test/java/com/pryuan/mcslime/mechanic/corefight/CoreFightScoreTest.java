package com.pryuan.mcslime.mechanic.corefight;

import com.pryuan.mcslime.mechanic.corefight.CoreFightScore.Fed;
import com.pryuan.mcslime.mechanic.corefight.CoreFightScore.Part;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static com.pryuan.mcslime.mechanic.corefight.CoreFightRules.*;
import static org.junit.jupiter.api.Assertions.*;

/** The bars and turns of the last battle, without a world. */
class CoreFightScoreTest {
    private static CoreFightScore fresh() { return new CoreFightScore(RandomSource.create(5)); }

    private static CoreFightScore atBarrier() {
        CoreFightScore s = fresh();
        for (int i = 0; i < GROWTHS_TO_CLEAR; i++) s.growthBurst();
        return s;
    }

    private static void open(CoreFightScore s, int intake) {
        for (int i = 1; i < PLORTS_TO_OPEN; i++) assertEquals(Fed.IN, s.feed(intake, s.want()));
        assertEquals(Fed.OPENED, s.feed(intake, s.want()));
    }

    @Test
    void eachGrowthTakesAnEqualPiece() {
        CoreFightScore s = fresh();
        for (int i = 0; i < GROWTHS_TO_CLEAR; i++) {
            assertEquals(Part.GROWTHS, s.part());
            assertEquals(1 - i / 18.0F, s.bar(), 1e-6);
            assertEquals(i < 6 ? 0 : i < 12 ? 1 : 2, s.fierceness(), "after " + i + " growths");
            assertFalse(s.sprayBarrier(), "there is no barrier yet");
            assertNull(s.want());
            assertEquals(Fed.SHUT, s.feed(0, SlimeSpecies.PINK), "no plorts in the first part");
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
        SlimeSpecies want = s.want();
        for (SlimeSpecies k : KINDS) if (k != want) assertEquals(Fed.WRONG_KIND, s.feed(1, k));
        assertEquals(Fed.WRONG_KIND, s.feed(1, null), "something that is no plort");
        assertEquals(-1, s.intake(), "a wrong one does not choose the intake");
        assertEquals(Fed.IN, s.feed(1, want));
        assertEquals(Fed.OTHER_INTAKE, s.feed(0, want));
        assertEquals(1, s.plorts(), "the other intake took it");
        for (int i = 2; i < PLORTS_TO_OPEN; i++) s.feed(1, want);
        assertFalse(s.isOpen());
        assertEquals(Fed.OPENED, s.feed(1, want));
        assertEquals(Fed.SHUT, s.feed(1, want), "no more plorts while the sprinkler runs");
        for (int i = 0; i < OPEN_TICKS; i++) s.tick();
        assertEquals(-1, s.intake(), "both wait again");
        assertEquals(Fed.IN, s.feed(0, s.want()));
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
        assertEquals(Fed.SHUT, s.feed(0, SlimeSpecies.PINK));
    }

    @Test
    void neverTheSameKindTwiceInARow() {
        CoreFightScore s = atBarrier();
        Set<SlimeSpecies> asked = new HashSet<>();
        for (int round = 0; round < 60; round++) {
            SlimeSpecies want = s.want();
            assertTrue(KINDS.contains(want));
            asked.add(want);
            open(s, 0);
            assertNull(s.want(), "it asks for nothing while it runs");
            for (int i = 0; i < OPEN_TICKS; i++) s.tick();
            assertNotEquals(want, s.want());
        }
        assertEquals(KINDS.size(), asked.size(), "every kind has its turn");
    }

    /** What is saved is what is there, at every point of a battle; what cannot be is not taken up. */
    @Test
    void goesOnFromWhatWasSaved() {
        CoreFightScore s = fresh();
        for (int i = 0; i < 700 && s.part() != Part.WON; i++) {
            CoreFightScore.State st = s.state();
            assertTrue(st.fits(2), st.toString());
            s = new CoreFightScore(RandomSource.create(i), st);
            assertEquals(st, s.state());
            if (s.part() == Part.GROWTHS) s.growthBurst();
            else if (!s.isOpen()) s.feed(1, s.want());
            else if (i % 3 == 0) s.sprayBarrier();
            else s.tick();
        }
        assertEquals(CoreFightScore.Part.BARRIER, atBarrier().part());
        CoreFightScore.State ok = atBarrier().state();
        assertFalse(new CoreFightScore.State(Part.WON, 18, 0, 0, 0, -1, Optional.empty(), Optional.empty()).fits(2));
        assertFalse(new CoreFightScore.State(ok.part(), ok.cleared(), 0, 0, 0, -1, Optional.empty(), Optional.empty()).fits(2), "it must ask for something");
        assertFalse(new CoreFightScore.State(ok.part(), ok.cleared(), 0, 3, 0, 5, ok.want(), Optional.empty()).fits(2), "there is no sixth intake");
        assertFalse(new CoreFightScore.State(ok.part(), 3, 0, 0, 0, -1, ok.want(), Optional.empty()).fits(2), "the first part is not over");
    }
}
