package com.pryuan.mcslime.client;

import com.pryuan.mcslime.entity.slime.BaseSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * 3D spatial, envelope-shaped cyclone sound for Dervish Slime's 40-tick tornado:
 * - Tracks the slime's live 3D position (with linear spatial attenuation & stereo panning).
 * - Smooth fade-in (ticks 0..8) with rising wind pitch as the funnel spins up.
 * - Sustained swirling wind peak (ticks 9..28) with subtle pitch modulation.
 * - Smooth fade-out (ticks 29..42) with falling wind pitch, stopping cleanly when the tornado ends.
 */
public final class DervishCycloneSound extends AbstractTickableSoundInstance {
    private static final int FADE_IN_TICKS = 10;
    private static final int PEAK_END_TICK = 28;
    private static final int TOTAL_TICKS = 44;
    private static final float PEAK_VOLUME = 0.72F;

    private static final Map<BaseSlimeEntity, DervishCycloneSound> ACTIVE = new WeakHashMap<>();

    private final BaseSlimeEntity slime;
    private int age = 0;

    private DervishCycloneSound(BaseSlimeEntity slime) {
        super(McSlimeSounds.SLIME_DERVISH_CYCLONE.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.slime = slime;
        this.looping = true;
        this.delay = 0;
        this.relative = false;
        this.attenuation = Attenuation.LINEAR;
        this.volume = 0.04F;
        this.pitch = 0.82F;
        updatePosition();
    }

    public static void playFor(BaseSlimeEntity slime) {
        Minecraft mc = Minecraft.getInstance();
        DervishCycloneSound existing = ACTIVE.get(slime);
        if (existing != null && !existing.isStopped()) {
            mc.getSoundManager().stop(existing);
        }
        DervishCycloneSound sound = new DervishCycloneSound(slime);
        ACTIVE.put(slime, sound);
        mc.getSoundManager().play(sound);
    }

    private void updatePosition() {
        this.x = slime.getX();
        this.y = slime.getY() + 1.2D;
        this.z = slime.getZ();
    }

    @Override
    public void tick() {
        if (!slime.isAlive() || slime.isRemoved() || age >= TOTAL_TICKS) {
            this.stop();
            return;
        }
        updatePosition();
        age++;

        if (age <= FADE_IN_TICKS) {
            float t = age / (float) FADE_IN_TICKS;
            float smooth = t * t * (3.0F - 2.0F * t);
            this.volume = Math.max(0.02F, PEAK_VOLUME * smooth);
            this.pitch = Mth.lerp(smooth, 0.94F, 1.02F);
        } else if (age <= PEAK_END_TICK) {
            this.volume = PEAK_VOLUME;
            this.pitch = 1.00F + Mth.sin(age * 0.30F) * 0.025F;
        } else {
            float t = (age - PEAK_END_TICK) / (float) (TOTAL_TICKS - PEAK_END_TICK);
            float inv = Math.max(0.0F, 1.0F - t);
            this.volume = Math.max(0.01F, PEAK_VOLUME * inv * inv);
            this.pitch = Mth.lerp(t, 1.00F, 0.92F);
        }
    }
}
