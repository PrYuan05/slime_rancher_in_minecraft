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
 * Single non-overlapping 3D spatial looping aura sound for Gordo Slimes (since gordo_echo_aura_01.ogg is 14s long):
 * - At most ONE instance per Gordo (zero stacking/overlap).
 * - Smooth fade-in when the player approaches within 14 blocks, smooth fade-out and clean stop beyond 16 blocks or on burst.
 */
public final class GordoAuraSound extends AbstractTickableSoundInstance {
    private static final double START_DIST_SQ = 14.0D * 14.0D;
    private static final double STOP_DIST_SQ = 17.0D * 17.0D;
    private static final float MAX_VOLUME = 0.36F;

    private static final Map<GordoSlimeEntity, GordoAuraSound> ACTIVE = new WeakHashMap<>();

    private final GordoSlimeEntity gordo;
    private float currentVol = 0.01F;

    private GordoAuraSound(GordoSlimeEntity gordo) {
        super(McSlimeSounds.GORDO_ECHO_AURA.get(), SoundSource.NEUTRAL, SoundInstance.createUnseededRandom());
        this.gordo = gordo;
        this.looping = true;
        this.delay = 0;
        this.relative = false;
        this.attenuation = Attenuation.LINEAR;
        this.volume = 0.01F;
        this.pitch = 1.0F;
        this.x = gordo.getX();
        this.y = gordo.getY() + 1.0D;
        this.z = gordo.getZ();
    }

    public static void tickFor(GordoSlimeEntity gordo) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (player == null || !gordo.isAlive()) return;
        if (gordo.distanceToSqr(player) > START_DIST_SQ) return;

        GordoAuraSound existing = ACTIVE.get(gordo);
        if (existing == null || existing.isStopped()) {
            GordoAuraSound sound = new GordoAuraSound(gordo);
            ACTIVE.put(gordo, sound);
            mc.getSoundManager().play(sound);
        }
    }

    @Override
    public void tick() {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        if (!gordo.isAlive() || gordo.isRemoved() || player == null) {
            this.stop();
            return;
        }
        this.x = gordo.getX();
        this.y = gordo.getY() + 1.0D;
        this.z = gordo.getZ();

        double dSq = gordo.distanceToSqr(player);
        float targetVol;
        if (dSq >= STOP_DIST_SQ) {
            targetVol = 0.0F;
        } else {
            // Smooth proximity envelope so it gently swells as you walk closer
            float prox = 1.0F - (float) (Math.sqrt(dSq) / Math.sqrt(STOP_DIST_SQ));
            targetVol = MAX_VOLUME * Math.max(0.0F, Math.min(1.0F, prox * 1.25F));
        }

        // Smooth fade-in / fade-out (no abrupt pop)
        if (currentVol < targetVol) {
            currentVol = Math.min(targetVol, currentVol + 0.012F);
        } else {
            currentVol = Math.max(targetVol, currentVol - 0.018F);
        }
        this.volume = Math.max(0.005F, currentVol);

        if (targetVol <= 0.0F && currentVol <= 0.008F) {
            this.stop();
        }
    }
}
