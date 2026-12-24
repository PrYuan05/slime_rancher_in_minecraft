package com.pryuan.mcslime.mechanic.corefight;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** How the last battle stands: the two bars, the plorts in the intake, the time the barrier is open. Knows no world, so it is quick to test. */
public final class CoreFightScore {
    public enum Part { GROWTHS, BARRIER, WON }

    /** What an intake made of what was shot into it: it is not taking any now, it wants another kind, the other intake is in use, it went in, it was the last one needed. */
    public enum Fed { SHUT, WRONG_KIND, OTHER_INTAKE, IN, OPENED }

    /** All of it, for the world's file. */
    public record State(Part part, int cleared, int sprays, int plorts, int open, int intake, Optional<SlimeSpecies> want, Optional<SlimeSpecies> last) {
        private static final Codec<Part> PART = Codec.STRING.comapFlatMap(s -> {
            for (Part p : Part.values()) if (p.name().equals(s)) return DataResult.success(p);
            return DataResult.error(() -> "no such part: " + s);
        }, Part::name);
        private static final Codec<SlimeSpecies> KIND = Codec.STRING.comapFlatMap(s -> {
            for (SlimeSpecies k : CoreFightRules.KINDS) if (k.getId().equals(s)) return DataResult.success(k);
            return DataResult.error(() -> "no such kind: " + s);
        }, SlimeSpecies::getId);

        static final Codec<State> CODEC = RecordCodecBuilder.create(i -> i.group(
                PART.fieldOf("part").forGetter(State::part),
                Codec.INT.fieldOf("cleared").forGetter(State::cleared),
                Codec.INT.fieldOf("sprays").forGetter(State::sprays),
                Codec.INT.fieldOf("plorts").forGetter(State::plorts),
                Codec.INT.fieldOf("open").forGetter(State::open),
                Codec.INT.fieldOf("intake").forGetter(State::intake),
                KIND.optionalFieldOf("want").forGetter(State::want),
                KIND.optionalFieldOf("last").forGetter(State::last)
        ).apply(i, State::new));

        /** Whether a battle can stand like this. */
        boolean fits(int intakes) {
            if (part == Part.GROWTHS) return cleared >= 0 && cleared < CoreFightRules.GROWTHS_TO_CLEAR && sprays == 0 && plorts == 0 && open == 0 && intake == -1 && want.isEmpty();
            if (part != Part.BARRIER || cleared != CoreFightRules.GROWTHS_TO_CLEAR || sprays < 0 || sprays >= CoreFightRules.SPRAYS_PER_BARRIER || intake < -1 || intake >= intakes) return false;
            if (open > 0) return open <= CoreFightRules.OPEN_TICKS && plorts == CoreFightRules.PLORTS_TO_OPEN && intake >= 0 && want.isEmpty();
            return open == 0 && want.isPresent() && plorts >= 0 && plorts < CoreFightRules.PLORTS_TO_OPEN && plorts > 0 == intake >= 0;
        }
    }

    private final RandomSource random;
    private Part part = Part.GROWTHS;
    private int cleared, sprays, plorts, open, intake = -1;
    private @Nullable SlimeSpecies want, last;

    public CoreFightScore(RandomSource random) { this.random = random; }

    CoreFightScore(RandomSource random, State s) {
        this(random);
        part = s.part();
        cleared = s.cleared();
        sprays = s.sprays();
        plorts = s.plorts();
        open = s.open();
        intake = s.intake();
        want = s.want().orElse(null);
        last = s.last().orElse(null);
    }

    public State state() { return new State(part, cleared, sprays, plorts, open, intake, Optional.ofNullable(want), Optional.ofNullable(last)); }

    public Part part() { return part; }
    public int cleared() { return cleared; }
    public int plorts() { return plorts; }
    /** The intake that was shot into first this round; -1 while both wait. */
    public int intake() { return intake; }
    /** Whose plorts the intakes ask for; null while they take none. */
    public @Nullable SlimeSpecies want() { return want; }
    public boolean isOpen() { return open > 0; }
    public int openTicks() { return open; }

    /** What is left of the bar shown now, 1 to 0. */
    public float bar() {
        return switch (part) {
            case GROWTHS -> 1.0F - cleared / (float) CoreFightRules.GROWTHS_TO_CLEAR;
            case BARRIER -> 1.0F - sprays / (float) CoreFightRules.SPRAYS_PER_BARRIER;
            case WON -> 0.0F;
        };
    }

    /** How fierce the first part is: 1 from two thirds of its bar on, 2 from one third on. */
    public int fierceness() {
        int left = CoreFightRules.GROWTHS_TO_CLEAR - cleared;
        return left * 3 <= CoreFightRules.GROWTHS_TO_CLEAR ? 2 : left * 3 <= CoreFightRules.GROWTHS_TO_CLEAR * 2 ? 1 : 0;
    }

    /** A growth has burst. */
    public void growthBurst() {
        if (part != Part.GROWTHS || ++cleared < CoreFightRules.GROWTHS_TO_CLEAR) return;
        part = Part.BARRIER;
        askAnew();
    }

    /** Something has been shot into this intake: a plort of this kind, or with null anything else. */
    public Fed feed(int into, @Nullable SlimeSpecies kind) {
        if (want == null) return Fed.SHUT;
        if (kind != want) return Fed.WRONG_KIND;
        if (intake >= 0 && intake != into) return Fed.OTHER_INTAKE;
        intake = into;
        if (++plorts < CoreFightRules.PLORTS_TO_OPEN) return Fed.IN;
        open = CoreFightRules.OPEN_TICKS;
        last = want;
        want = null;
        return Fed.OPENED;
    }

    /** Water has hit the barrier; true if that hurt it, which it only does while the sprinkler runs. */
    public boolean sprayBarrier() {
        if (part != Part.BARRIER || !isOpen()) return false;
        if (++sprays >= CoreFightRules.SPRAYS_PER_BARRIER) {
            part = Part.WON;
            shut();
        }
        return true;
    }

    /** A tick has gone by; true if the barrier has just shut and both intakes wait for plorts again. */
    public boolean tick() {
        if (open == 0 || --open > 0) return false;
        shut();
        askAnew();
        return true;
    }

    private void shut() {
        open = 0;
        plorts = 0;
        intake = -1;
    }

    /** Never the same kind twice in a row. */
    private void askAnew() {
        List<SlimeSpecies> kinds = new ArrayList<>(CoreFightRules.KINDS);
        kinds.remove(last);
        want = kinds.get(random.nextInt(kinds.size()));
    }
}
