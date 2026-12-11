package com.pryuan.mcslime.vacpack;

import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Supplier;

/**
 * SR2 shot landings: whatever the Vacpack fires plays a hit sound matching what it is (plort, food, chicken, toy, other)
 * the first time it touches the ground, a wall or water.
 */
public final class ShotImpact {
    private static final int MAX_FLIGHT_TICKS = 100;

    private record Shot(Entity entity, Supplier<SoundEvent> sound, int[] age) {}

    private static final List<Shot> SHOTS = new ArrayList<>();

    public static void track(Entity entity, Supplier<SoundEvent> sound) {
        SHOTS.add(new Shot(entity, sound, new int[]{0}));
    }

    /** The landing sound for a shot item: plorts, slime food, anything else. */
    public static Supplier<SoundEvent> soundForItem(Item item) {
        Identifier key = BuiltInRegistries.ITEM.getKey(item);
        if ("mcslime".equals(key.getNamespace()) && key.getPath().endsWith("_plort")) return McSlimeSounds.VAC_HIT_PLORT::get;
        if (com.pryuan.mcslime.slime.SlimeFoodRegistry.getFoodCategory(key.getNamespace(), key.getPath()) != null) {
            return McSlimeSounds.VAC_HIT_FOOD::get;
        }
        return McSlimeSounds.VAC_HIT_SOFT::get;
    }

    /** Server tick (once per tick). */
    public static void tick() {
        Iterator<Shot> it = SHOTS.iterator();
        while (it.hasNext()) {
            Shot s = it.next();
            Entity e = s.entity();
            int a = ++s.age()[0];
            if (!e.isAlive() || a > MAX_FLIGHT_TICKS) { it.remove(); continue; }
            if (a < 2) continue;   // just left the nozzle
            if (e.level() instanceof net.minecraft.server.level.ServerLevel sl && bounceOffShadow(sl, e)) { it.remove(); continue; }
            if (e.onGround() || e.horizontalCollision || e.isInWater()) {
                float speed = (float) Math.min(1.0D, e.getDeltaMovement().length() * 1.6D + 0.45D);
                e.level().playSound(null, e.getX(), e.getY(), e.getZ(), s.sound().get(), SoundSource.NEUTRAL,
                        0.8F * speed, 0.95F + e.level().getRandom().nextFloat() * 0.1F);
                it.remove();
            }
        }
    }

    /**
     * SR2 Shadow: anything shot at it bounces straight back off it (it never eats it) and knocks a Shadow Plort loose.
     */
    static boolean bounceOffShadow(net.minecraft.server.level.ServerLevel level, Entity shot) {
        for (var s : level.getEntitiesOfClass(com.pryuan.mcslime.entity.slime.BaseSlimeEntity.class, shot.getBoundingBox().inflate(0.25D),
                b -> b.isAlive() && b.getSpecies() == com.pryuan.mcslime.slime.SlimeSpecies.SHADOW)) {
            var v = shot.getDeltaMovement();
            shot.setDeltaMovement(-v.x * 0.45D, Math.abs(v.y) * 0.3D + 0.2D, -v.z * 0.45D);
            com.pryuan.mcslime.mechanic.ShadowProjectileHandler.onHitShadowSlime(level, s, shot);
            return true;
        }
        return false;
    }

    private ShotImpact() {}
}
