package com.pryuan.mcslime.mechanic.safety;

import com.pryuan.mcslime.entity.slime.TarrSlimeEntity;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Enforces SR2's local Tarr density cap (at most 6 Tarr within 64 blocks, preventing exponential
 * world flooding) and auto-despawns normal Tarr after 1800 ticks (90 seconds).
 */
public final class TarrCapManager {
    public static final int MAX_TARR_IN_RADIUS = 6;
    public static final double CAP_RADIUS = 64.0D;
    public static final int NORMAL_LIFETIME_TICKS = 1800;

    private static final Map<UUID, Integer> TARR_AGE = new ConcurrentHashMap<>();

    private TarrCapManager() {}

    /**
     * Returns {@code true} if the joining {@link TarrSlimeEntity} exceeds the local 64-block cap of 6
     * and should be cancelled.
     */
    public static boolean shouldCancelJoin(ServerLevel level, TarrSlimeEntity joining) {
        if (joining.entityTags().contains("purification_tarr")) return false;
        AABB box = joining.getBoundingBox().inflate(CAP_RADIUS);
        List<TarrSlimeEntity> existing = level.getEntitiesOfClass(TarrSlimeEntity.class, box,
                t -> t.isAlive() && t != joining);
        if (existing.size() >= MAX_TARR_IN_RADIUS) {
            return true;
        }
        TARR_AGE.putIfAbsent(joining.getUUID(), 0);
        return false;
    }

    /**
     * Advances a normal Tarr's lifetime counter; returns {@code true} if it reached 1800 ticks and despawned.
     */
    public static boolean tickTarrLifetime(ServerLevel level, TarrSlimeEntity tarr, int deltaTicks) {
        if (!tarr.isAlive() || tarr.entityTags().contains("purification_tarr")) return false;
        int age = TARR_AGE.merge(tarr.getUUID(), Math.max(1, deltaTicks), Integer::sum);
        if (age >= NORMAL_LIFETIME_TICKS) {
            TARR_AGE.remove(tarr.getUUID());
            level.sendParticles(ParticleTypes.SMOKE, tarr.getX(), tarr.getY() + 0.5, tarr.getZ(), 14, 0.35, 0.35, 0.35, 0.04);
            tarr.discard();
            return true;
        }
        return false;
    }

    public static void clear(UUID id) {
        TARR_AGE.remove(id);
    }
}
