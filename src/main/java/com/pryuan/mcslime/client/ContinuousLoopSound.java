package com.pryuan.mcslime.client;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

import java.util.function.BooleanSupplier;

/**
 * Seamless looping client-side sound attached to the local player (used for Vacpack sustained suction
 * and Jetpack thrust). Loops continuously with zero overlap. When the keep-alive condition turns false it
 * either stops on that exact tick ({@code fadeOutTicks == 0}) or ramps its volume down over
 * {@code fadeOutTicks} ticks. Once released it never resumes, even if the condition turns true again
 * (a fresh instance is started for the next use).
 */
public final class ContinuousLoopSound extends AbstractTickableSoundInstance {
    private final Player player;
    private final BooleanSupplier keepAlive;
    private final float targetVolume;
    private final int fadeOutTicks;
    private boolean released = false;

    public ContinuousLoopSound(
            SoundEvent soundEvent,
            SoundSource source,
            Player player,
            float targetVolume,
            float pitch,
            BooleanSupplier keepAlive
    ) {
        this(soundEvent, source, player, targetVolume, pitch, 0, keepAlive);
    }

    public ContinuousLoopSound(
            SoundEvent soundEvent,
            SoundSource source,
            Player player,
            float targetVolume,
            float pitch,
            int fadeOutTicks,
            BooleanSupplier keepAlive
    ) {
        super(soundEvent, source, SoundInstance.createUnseededRandom());
        this.player = player;
        this.keepAlive = keepAlive;
        this.targetVolume = targetVolume;
        this.fadeOutTicks = Math.max(0, fadeOutTicks);
        this.looping = true;
        this.delay = 0;
        this.volume = Math.min(0.10F, targetVolume);
        this.pitch = pitch;
        this.x = player.getX();
        this.y = player.getEyeY();
        this.z = player.getZ();
    }

    @Override
    public void tick() {
        if (!player.isAlive() || player.isRemoved()) {
            this.stop();
            return;
        }
        if (!released && !keepAlive.getAsBoolean()) {
            released = true;
        }
        this.x = player.getX();
        this.y = player.getEyeY();
        this.z = player.getZ();
        if (released) {
            if (fadeOutTicks == 0) {
                this.stop();
                return;
            }
            this.volume -= targetVolume / fadeOutTicks;
            if (this.volume <= 0.0F) {
                this.volume = 0.0F;
                this.stop();
            }
            return;
        }
        if (this.volume < targetVolume) {
            this.volume = Math.min(targetVolume, this.volume + targetVolume * 0.45F);
        }
    }
}
