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
    private final AudioEnvelope envelope = new AudioEnvelope(8, 8);
    private int age = 0;

    private DervishCycloneSound(BaseSlimeEntity slime) {
        super(McSlimeSounds.SLIME_DERVISH_CYCLONE.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.slime = slime;
        this.looping = true;
        this.delay = 0;
        this.relative = false;
        this.attenuation = Attenuation.LINEAR;
        this.volume = 0.005F;
        this.pitch = 0.88F;
        updatePosition();
    }

    private static final double MAX_HEAR_DIST = 18.0D;
    private static final double STOP_DIST_SQ = 22.0D * 22.0D;

    public static void playFor(BaseSlimeEntity slime) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || slime.distanceToSqr(player) > MAX_HEAR_DIST * MAX_HEAR_DIST) {
            return;
        }
        DervishCycloneSound existing = ACTIVE.get(slime);
        if (existing != null && !existing.isStopped()) {
            // Smoothly extend existing cyclone instead of hard-cutting or stacking a second instance
            existing.age = Math.min(existing.age, FADE_IN_TICKS);
            return;
        }
        DervishCycloneSound sound = new DervishCycloneSound(slime);
        ACTIVE.put(slime, sound);
        mc.getSoundManager().play(sound);
    }

    private static int countActiveSources() {
        int count = 0;
        for (DervishCycloneSound s : ACTIVE.values()) {
            if (s != null && !s.isStopped()) count++;
        }
        return Math.max(1, count);
    }

    private void updatePosition() {
        this.x = slime.getX();
        this.y = slime.getY() + 1.2D;
        this.z = slime.getZ();
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null) {
            this.stop();
            return;
        }
        if (slime.isAlive() && !slime.isRemoved()) {
            updatePosition();
        }
        double distSq = player.distanceToSqr(this.x, this.y, this.z);
        boolean shouldSustain = slime.isAlive() && !slime.isRemoved()
                && age < PEAK_END_TICK && distSq <= STOP_DIST_SQ;
        age++;

        float envGain = envelope.tick(shouldSustain);
        float dist = (float) Math.sqrt(distSq);
        float distAtten = Mth.clamp(1.0F - dist / (float) MAX_HEAR_DIST, 0.0F, 1.0F);
        float spatialScale = distAtten * distAtten;
        float overlapScale = AudioEnvelope.overlapGain(countActiveSources());

        this.pitch = shouldSustain
                ? (1.00F + Mth.sin(age * 0.30F) * 0.025F)
                : Mth.lerp(1.0F - envGain, 1.00F, 0.90F);
        this.volume = Math.max(0.005F, PEAK_VOLUME * envGain * spatialScale * overlapScale);

        if (envelope.isFinished()) {
            this.stop();
        }
    }
}
