package com.pryuan.mcslime.mechanic;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles SR2 Shadow Slime projectile / vacshot reactions:
 * hitting a Shadow Slime with a projectile pops a Shadow Plort, launches an agile flee hop,
 * and starts a 60-tick burrow countdown (without touching {@code BaseSlimeEntity.mobInteract}). Players coming close,
 * Vacpack suction and shot items disturb it the same way, minus the plort for suction.
 */
public final class ShadowProjectileHandler {
    public static final int BURROW_TICKS = 60;
    private static final Map<UUID, Integer> FLEE_COUNTDOWN = new ConcurrentHashMap<>();

    private ShadowProjectileHandler() {}

    public static boolean onHitShadowSlime(ServerLevel level, BaseSlimeEntity slime, Entity source) {
        if (slime == null || !slime.isAlive() || slime.getSpecies() != SlimeSpecies.SHADOW) return false;
        // a hit always knocks a plort loose, even if it is already laughing and about to vanish
        // (SR2's Shadow Sureshot upgrade would make this 3; that upgrade doesn't exist in the mod yet)
        dropPlorts(level, slime, PLORTS_PER_HIT);
        disturb(level, slime, source);
        return true;
    }

    public static final int PLORTS_PER_HIT = 1;
    /** A Shadow left alone this long fades away on its own (SR2: about 3 minutes). */
    public static final int CALM_LIFETIME_TICKS = 3600;
    /** Coming closer than this disturbs it. */
    public static final double DISTURB_RADIUS = 5.0D;

    public static void dropPlorts(ServerLevel level, BaseSlimeEntity slime, int count) {
        for (int i = 0; i < count; i++) {
            ItemEntity plort = new ItemEntity(level, slime.getX(), slime.getY() + 0.5, slime.getZ(),
                    new ItemStack(McSlimeItems.SHADOW_PLORT.get(), 1));
            plort.setDeltaMovement((level.getRandom().nextDouble() - 0.5) * 0.25, 0.34, (level.getRandom().nextDouble() - 0.5) * 0.25);
            level.addFreshEntity(plort);
        }
    }

    /**
     * Something disturbed it (a player came close, a shot hit it, an item was pushed at it): it laughs, hops about
     * for a few seconds, then vanishes. Starting twice doesn't extend the countdown.
     */
    public static void disturb(ServerLevel level, BaseSlimeEntity slime, Entity source) {
        if (slime == null || !slime.isAlive() || slime.getSpecies() != SlimeSpecies.SHADOW) return;
        Vec3 away = source != null ? slime.position().subtract(source.position()) : new Vec3(1, 0, 0);
        Vec3 horiz = new Vec3(away.x, 0, away.z);
        if (horiz.lengthSqr() < 1e-4) horiz = new Vec3(1, 0, 0);
        horiz = horiz.normalize().scale(0.65D);
        slime.setDeltaMovement(horiz.x, 0.42D, horiz.z);
        slime.needsSync = true;
        slime.setExpression(com.pryuan.mcslime.slime.SlimeExpression.EXCITED);
        if (!FLEE_COUNTDOWN.containsKey(slime.getUUID())) {
            level.playSound(null, slime.blockPosition(), com.pryuan.mcslime.registry.McSlimeSounds.SLIME_SHADOW_HAPPY.get(), SoundSource.NEUTRAL, 0.8F, 1.1F);
        }
        level.sendParticles(ParticleTypes.SMOKE, slime.getX(), slime.getY() + 0.4, slime.getZ(), 10, 0.25, 0.25, 0.25, 0.04);
        FLEE_COUNTDOWN.putIfAbsent(slime.getUUID(), BURROW_TICKS);
    }

    public static boolean tickFleeingShadow(ServerLevel level, BaseSlimeEntity slime, int deltaTicks) {
        Integer rem = FLEE_COUNTDOWN.get(slime.getUUID());
        if (rem == null) return false;
        int next = rem - Math.max(1, deltaTicks);
        if (next <= 0) {
            FLEE_COUNTDOWN.remove(slime.getUUID());
            level.playSound(null, slime.blockPosition(), com.pryuan.mcslime.registry.McSlimeSounds.SLIME_SHADOW_VANISH.get(), SoundSource.NEUTRAL, 0.8F, 1.0F);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, slime.getX(), slime.getY() + 0.3, slime.getZ(), 12, 0.3, 0.2, 0.3, 0.03);
            slime.discard();
            return true;
        }
        // giggling hops in random directions until it vanishes
        if (next % 12 == 0 && slime.onGround()) {
            double a = level.getRandom().nextDouble() * Math.PI * 2.0D;
            slime.setDeltaMovement(Math.cos(a) * 0.3D, 0.38D, Math.sin(a) * 0.3D);
            slime.needsSync = true;
            slime.setExpression(com.pryuan.mcslime.slime.SlimeExpression.EXCITED);
        }
        FLEE_COUNTDOWN.put(slime.getUUID(), next);
        return false;
    }

    /** Undisturbed Shadows fade after {@link #CALM_LIFETIME_TICKS}; named ones stay. */
    public static boolean tickCalmLifetime(ServerLevel level, BaseSlimeEntity slime) {
        // age by saved game time, so a reload (which resets tickCount) doesn't restart the 3 minutes
        long age = com.pryuan.mcslime.world.labyrinth.spawn.LabyrinthSlimeSpawner.ageTicks(level, slime);
        if (age < CALM_LIFETIME_TICKS || slime.hasCustomName()) return false;   // every mod slime is persistent, so only a name keeps it
        if (isFleeing(slime.getUUID())) return false;
        level.sendParticles(ParticleTypes.LARGE_SMOKE, slime.getX(), slime.getY() + 0.3, slime.getZ(), 8, 0.3, 0.2, 0.3, 0.02);
        slime.discard();
        return true;
    }

    public static boolean isFleeing(UUID id) {
        return FLEE_COUNTDOWN.containsKey(id);
    }
}
