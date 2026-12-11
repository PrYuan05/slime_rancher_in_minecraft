package com.pryuan.mcslime.world.labyrinth.spawn;

/**
 * Pure placement rules of {@link LabyrinthSlimeSpawner} (GREY_LABYRINTH_SPEC 5.2), kept free of world access so they
 * can be unit tested.
 */
public final class LabyrinthSpawnRules {
    /** Run every 15 s. */
    public static final int INTERVAL_TICKS = 300;
    /** Top up while fewer than this many slimes are within {@link #COUNT_RADIUS} of the player. */
    public static final int WANTED_NEAR_PLAYER = 8;
    public static final double COUNT_RADIUS = 48.0D;
    /** Spawn points lie this far from the player (horizontal distance). */
    public static final double MIN_DIST = 16.0D, MAX_DIST = 48.0D;
    /** Half-angle of the "right in front of the player" cone that spawns avoid. */
    public static final double FRONT_HALF_ANGLE_DEG = 40.0D;
    /** At most this many slimes around one spawn point (within {@link #POINT_RADIUS}). */
    public static final int PER_POINT_CAP = 4;
    public static final double POINT_RADIUS = 8.0D;
    /** Chance during a Prisma Disruption in the point's zone that the group is spawned unstable. */
    public static final float UNSTABLE_CHANCE = 0.20F;

    /** Horizontal distance check: between {@link #MIN_DIST} and {@link #MAX_DIST}. */
    public static boolean inSpawnRing(double px, double pz, double tx, double tz) {
        double dx = tx - px, dz = tz - pz, d2 = dx * dx + dz * dz;
        return d2 >= MIN_DIST * MIN_DIST && d2 <= MAX_DIST * MAX_DIST;
    }

    /**
     * True if the target lies inside the player's forward view cone (horizontal look vector {@code lookX, lookZ}),
     * i.e. the slimes would pop into existence right where the player is looking.
     */
    public static boolean inFrontView(double px, double pz, double lookX, double lookZ, double tx, double tz) {
        double dx = tx - px, dz = tz - pz;
        double dl = Math.sqrt(dx * dx + dz * dz), ll = Math.sqrt(lookX * lookX + lookZ * lookZ);
        if (dl < 1.0E-6 || ll < 1.0E-6) return false;
        double cos = (dx * lookX + dz * lookZ) / (dl * ll);
        return cos > Math.cos(Math.toRadians(FRONT_HALF_ANGLE_DEG));
    }

    /** A floor that can be stood on with two free blocks of headroom. */
    public static boolean standable(boolean floorSturdy, boolean feetFree, boolean headFree) {
        return floorSturdy && feetFree && headFree;
    }

    /** How many of a wanted group still fit at a point that already has {@code nearPoint} slimes around it. */
    public static int groupRoom(int wanted, int nearPoint) {
        return Math.max(0, Math.min(wanted, PER_POINT_CAP - nearPoint));
    }

    /** Whether the player's surroundings need a top-up. */
    public static boolean needsTopUp(int slimesNearPlayer) {
        return slimesNearPlayer < WANTED_NEAR_PLAYER;
    }

    private LabyrinthSpawnRules() {}
}
