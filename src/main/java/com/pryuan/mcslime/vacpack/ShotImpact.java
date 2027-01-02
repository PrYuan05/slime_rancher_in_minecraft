package com.pryuan.mcslime.vacpack;

import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;

import com.pryuan.mcslime.block.LabyrinthBells;
import com.pryuan.mcslime.block.LabyrinthBigBellBlock;
import com.pryuan.mcslime.block.LabyrinthJarBlock;
import com.pryuan.mcslime.mechanic.rising.RisingRoutes;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.function.Supplier;

/**
 * SR2 shot landings: whatever the Vacpack fires plays a hit sound matching what it is (plort, food, chicken, toy, other)
 * the first time it touches the ground, a wall or water. On its way it rings a great bell that it meets, once, presses the targets of the rising ways, and breaks jars.
 */
public final class ShotImpact {
    private static final int MAX_FLIGHT_TICKS = 100;

    private static final class Shot {
        final Entity entity;
        final @Nullable Supplier<SoundEvent> sound;
        final @Nullable ServerPlayer by;
        int age;
        /** Where it was a tick ago; null once it has rung a bell. */
        @Nullable AABB last;

        Shot(Entity entity, @Nullable Supplier<SoundEvent> sound, @Nullable ServerPlayer by) {
            this.entity = entity;
            this.sound = sound;
            this.by = by;
            last = entity.getBoundingBox();
        }
    }

    private static final List<Shot> SHOTS = new ArrayList<>();

    /** Follows what a player shot. With no {@code sound} it lands without one and a Shadow Slime does not throw it back. */
    public static void track(Entity entity, @Nullable Supplier<SoundEvent> sound, @Nullable Player by) {
        SHOTS.add(new Shot(entity, sound, by instanceof ServerPlayer sp ? sp : null));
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
            Entity e = s.entity;
            int a = ++s.age;
            if (!e.isAlive() || a > MAX_FLIGHT_TICKS) { it.remove(); continue; }
            if (s.last != null && e.level() instanceof ServerLevel sl) {
                AABB now = e.getBoundingBox();
                RisingRoutes.struck(sl, s.last, now);
                LabyrinthJarBlock.struck(sl, s.last, now, s.by);
                BlockPos bell = LabyrinthBells.struck(sl, s.last, now);
                if (bell != null) LabyrinthBigBellBlock.ring(sl, bell, Vec3.atCenterOf(bell).subtract(s.last.getCenter()), s.by);
                s.last = bell == null ? now : null;
            }
            if (a < 2) continue;   // just left the nozzle
            if (s.sound != null && e.level() instanceof ServerLevel sl && bounceOffShadow(sl, e)) { it.remove(); continue; }
            if (e.onGround() || e.horizontalCollision || e.isInWater()) {
                it.remove();
                if (s.sound == null) continue;
                float speed = (float) Math.min(1.0D, e.getDeltaMovement().length() * 1.6D + 0.45D);
                e.level().playSound(null, e.getX(), e.getY(), e.getZ(), s.sound.get(), SoundSource.NEUTRAL,
                        0.8F * speed, 0.95F + e.level().getRandom().nextFloat() * 0.1F);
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
