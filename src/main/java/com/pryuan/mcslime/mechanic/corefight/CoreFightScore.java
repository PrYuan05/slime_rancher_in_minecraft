package com.pryuan.mcslime.mechanic.corefight;

/** How the last battle stands: the two bars, the slimes in the intake, the time the barrier is open. Knows no world, so it is quick to test. */
public final class CoreFightScore {
    public enum Part { GROWTHS, BARRIER, WON }

    /** What an intake made of a slime: it is not taking any now, the other one is in use, it went in, it was the last one needed. */
    public enum Fed { SHUT, OTHER_INTAKE, IN, OPENED }

    private Part part = Part.GROWTHS;
    private int cleared, sprays, slimes, open, intake = -1;

    public Part part() { return part; }
    public int cleared() { return cleared; }
    public int slimes() { return slimes; }
    /** The intake that was shot into first this round; -1 while both wait. */
    public int intake() { return intake; }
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
        if (part == Part.GROWTHS && ++cleared >= CoreFightRules.GROWTHS_TO_CLEAR) part = Part.BARRIER;
    }

    /** A slime has been shot into this intake. */
    public Fed feed(int into) {
        if (part != Part.BARRIER || isOpen()) return Fed.SHUT;
        if (intake >= 0 && intake != into) return Fed.OTHER_INTAKE;
        intake = into;
        if (++slimes < CoreFightRules.SLIMES_TO_OPEN) return Fed.IN;
        open = CoreFightRules.OPEN_TICKS;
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

    /** A tick has gone by; true if the barrier has just shut and both intakes wait for slimes again. */
    public boolean tick() {
        if (open == 0 || --open > 0) return false;
        shut();
        return true;
    }

    private void shut() {
        open = 0;
        slimes = 0;
        intake = -1;
    }
}
