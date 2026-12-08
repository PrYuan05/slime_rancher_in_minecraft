package com.pryuan.mcslime.client;

import com.pryuan.mcslime.entity.slime.GordoSlimeEntity;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;

import java.util.Map;
import java.util.WeakHashMap;

/**
 * Intermittent 3D spatial humming/singing sound for Gordo Slimes:
 * - NOT constantly looping: each Gordo hums one phrase (~12s with smooth fade-in & fade-out),
 *   then rests quietly for 18–32 seconds before occasionally singing again.
 * - At most ONE active instance per Gordo (zero stacking/overlap) and equal-power ducking
 *   if multiple Gordos happen to sing at once.
 */
public final class GordoAuraSound extends AbstractTickableSoundInstance {
    private static final double START_DIST_SQ = 14.0D * 14.0D;
    private static final double STOP_DIST_SQ = 17.0D * 17.0D;
    private static final float MAX_VOLUME = 0.34F;
    private static final int PHRASE_SUSTAIN_TICKS = 220; // ~11s phrase before smooth fade-out (clip is ~14s)
    private static final int MIN_REST_TICKS = 360;       // 18s minimum quiet pause
    private static final int EXTRA_REST_TICKS = 280;     // +0..14s random pause (total 18..32s)

    private static final Map<GordoSlimeEntity, GordoAuraSound> ACTIVE = new WeakHashMap<>();
    private static final Map<GordoSlimeEntity, Long> NEXT_HUM_TICK = new WeakHashMap<>();

    private final GordoSlimeEntity gordo;
    private final AudioEnvelope envelope = new AudioEnvelope(16, 20);
    private int age = 0;

    private GordoAuraSound(GordoSlimeEntity gordo) {
        super(McSlimeSounds.GORDO_ECHO_AURA.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.gordo = gordo;
        this.looping = false;
        this.delay = 0;
        this.relative = false;
        this.attenuation = Attenuation.LINEAR;
        this.volume = 0.005F;
        this.pitch = 1.0F;
        this.x = gordo.getX();
        this.y = gordo.getY() + 1.0D;
        this.z = gordo.getZ();
    }

    public static void tickFor(GordoSlimeEntity gordo) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || mc.level == null || !gordo.isAlive()) return;
        if (gordo.distanceToSqr(player) > START_DIST_SQ) return;

        GordoAuraSound existing = ACTIVE.get(gordo);
        if (existing != null && !existing.isStopped()) return;

        long now = mc.level.getGameTime();
        Long nextTick = NEXT_HUM_TICK.get(gordo);
        if (nextTick == null) {
            // Brief natural delay on first approach (3..10s) so Gordos don't immediately drone
            NEXT_HUM_TICK.put(gordo, now + 60L + mc.level.getRandom().nextInt(140));
            return;
        }
        if (now < nextTick) return;

        GordoAuraSound sound = new GordoAuraSound(gordo);
        ACTIVE.put(gordo, sound);
        NEXT_HUM_TICK.put(gordo, now + PHRASE_SUSTAIN_TICKS + MIN_REST_TICKS
                + mc.level.getRandom().nextInt(EXTRA_REST_TICKS));
        mc.getSoundManager().play(sound);
    }

    private static int countActiveSources() {
        int count = 0;
        for (GordoAuraSound s : ACTIVE.values()) {
            if (s != null && !s.isStopped()) count++;
        }
        return Math.max(1, count);
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null) {
            this.stop();
            return;
        }
        boolean alive = gordo.isAlive() && !gordo.isRemoved();
        if (alive) {
            this.x = gordo.getX();
            this.y = gordo.getY() + 1.0D;
            this.z = gordo.getZ();
        }

        double dSq = player.distanceToSqr(this.x, this.y, this.z);
        boolean shouldSing = alive && dSq < STOP_DIST_SQ && age < PHRASE_SUSTAIN_TICKS;
        age++;

        float envGain = envelope.tick(shouldSing);
        float prox = dSq >= STOP_DIST_SQ
                ? 0.0F
                : Math.max(0.0F, Math.min(1.0F, (1.0F - (float) (Math.sqrt(dSq) / Math.sqrt(STOP_DIST_SQ))) * 1.25F));
        float overlapScale = AudioEnvelope.overlapGain(countActiveSources());
        this.volume = Math.max(0.005F, MAX_VOLUME * prox * envGain * overlapScale);

        if (envelope.isFinished()) {
            this.stop();
        }
    }
}
