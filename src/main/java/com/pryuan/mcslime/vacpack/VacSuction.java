package com.pryuan.mcslime.vacpack;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Shared math for the "being vacuumed" look (SR2): the closer a pulled slime / chicken gets to the
 * Vacpack nozzle the smaller it gets, stretched along its height and spinning, until it is stored
 * at {@link #STORE_DIST} blocks from the player's eye.
 * Server side marks the entity with the puller's id (synced int); the client computes the look.
 */
public final class VacSuction {
    /** Distance (eye to entity centre) at which the Vacpack stores the entity. */
    public static final double STORE_DIST = 2.4D;
    /** Ticks the pulled state survives after the last suction pulse. */
    public static final int PULL_TICKS = 8;

    /** Result for rendering: uniform shrink, extra vertical stretch, spin (degrees). */
    public record Look(float shrink, float stretch, float spinDeg) {
        public static final Look NONE = new Look(1.0F, 1.0F, 0.0F);
        public boolean active() { return shrink < 0.999F; }
    }

    public static Vec3 nozzle(Player p, float partialTick) {
        return p.getEyePosition(partialTick).add(p.getViewVector(partialTick).scale(0.7D)).add(0.0D, -0.25D, 0.0D);
    }

    public static Look look(Level level, int pullerId, Entity e, float partialTick, float ageTicks) {
        if (pullerId < 0) return Look.NONE;
        if (!(level.getEntity(pullerId) instanceof Player p)) return Look.NONE;
        Vec3 c = e.getPosition(partialTick).add(0.0D, e.getBbHeight() * 0.5D, 0.0D);
        double d = c.distanceTo(p.getEyePosition(partialTick));
        // 1.0 at 6 blocks, ~0.35 at the store distance
        float t = (float) Math.max(0.0D, Math.min(1.0D, (d - STORE_DIST) / 3.6D));
        float shrink = 0.35F + 0.65F * t;
        float pull = 1.0F - t;
        float wobble = (float) Math.sin(ageTicks * 1.7F) * 0.08F * pull;
        float stretch = 1.0F + 0.45F * pull + wobble;
        float spin = ageTicks * 22.0F * pull;
        return new Look(shrink, stretch, spin);
    }

    private VacSuction() {}
}
