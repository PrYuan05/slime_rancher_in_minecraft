package com.pryuan.mcslime.vacpack;

/**
 * Where the jetpack counts its climb from. Usually that is the ground its player left; whoever a geyser (or a bounce bloom) throws up has the whole
 * climb again from the top of that throw. Without this the throw used up the jetpack's 12 or 24 blocks and it would not start at the top.
 */
public final class JetpackClimb {
    /** The most the jetpack itself gives, blocks a tick: as fast as a jump. */
    public static final double MAX_THRUST = 0.42D;
    /** Rising faster than this is a throw and neither a jump nor the jetpack. The weakest thrower, the bounce bloom, gives 1.2. */
    static final double THROWN = 0.6D;

    private double takeoffY = Double.NaN;
    private boolean thrown;

    /** Once a tick, before the jetpack pushes. {@code resting}: on the ground or in water. */
    public void tick(double y, double speedY, boolean resting) {
        if (resting || Double.isNaN(takeoffY)) {
            takeoffY = y;
            thrown = false;
            return;
        }
        if (speedY > THROWN) thrown = true;
        if (!thrown) return;
        takeoffY = Math.max(takeoffY, y);
        if (speedY <= 0) thrown = false;
    }

    /** Whether something else still carries the player up faster than the jetpack could: it would only brake. */
    public boolean carried(double speedY) {
        return thrown && speedY > MAX_THRUST;
    }

    /** The jetpack pushes: from here on it is the jetpack's own climb. */
    public void push() {
        thrown = false;
    }

    /** Blocks climbed since the takeoff, never below 0. */
    public double climbed(double y) {
        return Double.isNaN(takeoffY) ? 0 : Math.max(0, y - takeoffY);
    }

    /** The upward speed after one push. */
    public static double pushed(double speedY) {
        return Math.min(MAX_THRUST, Math.max(0.16D, speedY + 0.12D));
    }
}
