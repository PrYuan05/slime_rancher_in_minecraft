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
 * and starts a 60-tick burrow countdown (without touching {@code BaseSlimeEntity.mobInteract}).
 */
public final class ShadowProjectileHandler {
    public static final int BURROW_TICKS = 60;
    private static final Map<UUID, Integer> FLEE_COUNTDOWN = new ConcurrentHashMap<>();

    private ShadowProjectileHandler() {}

    public static boolean onHitShadowSlime(ServerLevel level, BaseSlimeEntity slime, Entity source) {
        if (slime == null || !slime.isAlive() || slime.getSpecies() != SlimeSpecies.SHADOW) return false;

        // Pop 1 Shadow Plort
        ItemEntity plort = new ItemEntity(level, slime.getX(), slime.getY() + 0.5, slime.getZ(),
                new ItemStack(McSlimeItems.SHADOW_PLORT.get(), 1));
        plort.setDeltaMovement((level.getRandom().nextDouble() - 0.5) * 0.25, 0.34, (level.getRandom().nextDouble() - 0.5) * 0.25);
        level.addFreshEntity(plort);

        // High-speed flee hop away from impact source
        Vec3 away = source != null ? slime.position().subtract(source.position()) : new Vec3(1, 0, 0);
        Vec3 horiz = new Vec3(away.x, 0, away.z);
        if (horiz.lengthSqr() < 1e-4) horiz = new Vec3(1, 0, 0);
        horiz = horiz.normalize().scale(0.65D);
        slime.setDeltaMovement(horiz.x, 0.42D, horiz.z);

        level.playSound(null, slime.blockPosition(), com.pryuan.mcslime.registry.McSlimeSounds.SLIME_SHADOW_VANISH.get(), SoundSource.NEUTRAL, 0.8F, 1.0F);
        level.sendParticles(ParticleTypes.SMOKE, slime.getX(), slime.getY() + 0.4, slime.getZ(), 10, 0.25, 0.25, 0.25, 0.04);

        FLEE_COUNTDOWN.putIfAbsent(slime.getUUID(), BURROW_TICKS);
        return true;
    }

    public static boolean tickFleeingShadow(ServerLevel level, BaseSlimeEntity slime, int deltaTicks) {
        Integer rem = FLEE_COUNTDOWN.get(slime.getUUID());
        if (rem == null) return false;
        int next = rem - Math.max(1, deltaTicks);
        if (next <= 0) {
            FLEE_COUNTDOWN.remove(slime.getUUID());
            level.sendParticles(ParticleTypes.LARGE_SMOKE, slime.getX(), slime.getY() + 0.3, slime.getZ(), 12, 0.3, 0.2, 0.3, 0.03);
            slime.discard();
            return true;
        }
        FLEE_COUNTDOWN.put(slime.getUUID(), next);
        return false;
    }

    public static boolean isFleeing(UUID id) {
        return FLEE_COUNTDOWN.containsKey(id);
    }
}
