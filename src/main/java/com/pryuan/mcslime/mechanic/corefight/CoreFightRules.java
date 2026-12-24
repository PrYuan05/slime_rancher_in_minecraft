package com.pryuan.mcslime.mechanic.corefight;

import com.pryuan.mcslime.slime.SlimeSpecies;

import java.util.List;

/**
 * Every number of the Prisma Core's last battle, in one place. The user agreed to them as a start (2026-12-24), to be tuned in the game; where
 * things stand is in {@code data/mcslime/labyrinth/core_fight.json}. What there are three of goes by how fierce the first part has become.
 */
public final class CoreFightRules {
    private CoreFightRules() {}

    // --- the first part: "Unstable Prisma Core"
    /** So many Tarr growths have to burst; each takes an equal piece off the bar (SR2's bar goes down in about 17). */
    public static final int GROWTHS_TO_CLEAR = 18;
    public static final int GROWTHS_AT_ONCE = 6;
    public static final int GROWTHS_AT_START = 4;
    public static final int SPRAYS_PER_GROWTH = 4;
    static final int[] GROWTH_EVERY = {60, 45, 30};
    /** How long a growth stays red after a spray. */
    static final int RED_TICKS = 8;
    /** From small to middling, and again to big. */
    static final int GROW_TICKS = 10;

    // --- the Tarr that bite, in both parts
    public static final int TARR_AT_ONCE = 4;
    static final int[] TARR_EVERY = {160, 120, 80};
    static final int TARR_EVERY_IN_SECOND_PART = 160;

    // --- the second part: "Giant Tarr Barrier"
    public static final int SLIMES_TO_OPEN = 6;
    public static final int SLIMES_AT_ONCE = 10;
    static final int SLIME_EVERY = 20;
    static final List<SlimeSpecies> SLIMES = List.of(SlimeSpecies.PINK, SlimeSpecies.TABBY, SlimeSpecies.ROCK, SlimeSpecies.PHOSPHOR, SlimeSpecies.COTTON);
    /** How long the sprinkler runs, and the barrier can be hurt. */
    public static final int OPEN_TICKS = 200;
    /** The smallest tank holds 32, so two or three rounds without a refill. */
    public static final int SPRAYS_PER_BARRIER = 72;
    /** A slime goes into an intake for so long after it was shot. */
    static final int SHOT_TICKS = 60;

    /** The battle is lost once nobody has stood in the hall for so long. */
    public static final int NOBODY_TICKS = 40;
}
