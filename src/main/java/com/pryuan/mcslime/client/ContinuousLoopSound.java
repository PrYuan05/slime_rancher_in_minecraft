package com.pryuan.mcslime.client;

import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

import java.util.function.BooleanSupplier;

/**
 * Seamless looping client-side sound attached to the local player (used for Vacpack sustained suction
 * and Jetpack thrust). Loops continuously with zero overlap and stops immediately on the exact tick
 * the condition turns false.
 */
public final class ContinuousLoopSound extends AbstractTickableSoundInstance {
    private final Player player;
    private final BooleanSupplier keepAlive;
    private final float targetVolume;

    public ContinuousLoopSound(
            SoundEvent soundEvent,
            SoundSource source,
            Player player,
            float targetVolume,
            float pitch,
            BooleanSupplier keepAlive
    ) {
        super(soundEvent, source, SoundInstance.createUnseededRandom());
        this.player = player;
        this.keepAlive = keepAlive;
        this.targetVolume = targetVolume;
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
        if (!player.isAlive() || player.isRemoved() || !keepAlive.getAsBoolean()) {
            this.stop();
            return;
        }
        this.x = player.getX();
        this.y = player.getEyeY();
        this.z = player.getZ();
        if (this.volume < targetVolume) {
            this.volume = Math.min(targetVolume, this.volume + targetVolume * 0.45F);
        }
    }
}
