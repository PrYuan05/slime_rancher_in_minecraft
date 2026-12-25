package com.pryuan.mcslime.client;

import com.pryuan.mcslime.client.render.RainbowFlames;
import com.pryuan.mcslime.mechanic.disruption.FlameWall;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The sound of rainbow flames: SR2's three pieces, flaring up, burning and dying down. All the walls of an area burn at once, so there is
 * one voice for them, at the nearest one's nearest point.
 */
public final class FlameSoundClient {
    /** Blocks from which they are not heard. */
    static final double REACH = 24;

    private static final LabyrinthAmbienceMix MIX = new LabyrinthAmbienceMix(REACH);
    private static @Nullable Loop loop;
    private static @Nullable ClientLevel level;
    private static boolean burnt;
    /** Where they were last heard from. */
    private static Vec3 place = Vec3.ZERO;

    private FlameSoundClient() {}

    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level || mc.player == null) {
            if (loop != null) loop.end();
            loop = null;
            MIX.clear();
            burnt = false;
            level = mc.level;
        }
        if (mc.player == null || mc.level == null || mc.isPaused()) return;
        List<FlameWall> walls = RainbowFlames.burning();
        if (walls.isEmpty() && !burnt && loop == null) return;
        Vec3 ear = mc.player.getEyePosition();
        double far = Double.POSITIVE_INFINITY;
        for (FlameWall wall : walls) {
            Vec3 at = nearest(wall, ear);
            if (at.distanceTo(ear) >= far) continue;
            far = at.distanceTo(ear);
            place = at;
        }
        boolean burns = !walls.isEmpty();
        if (burns != burnt) {
            float loud = LabyrinthAmbienceMix.loudness(burns ? far : place.distanceTo(ear), REACH);
            if (loud > 0) once(mc, (burns ? McSlimeSounds.RAINBOW_FLAMES_START : McSlimeSounds.RAINBOW_FLAMES_END).get(), loud);
            burnt = burns;
        }
        MIX.tick(new double[]{far});
        if (MIX.gain(0) <= 0) {
            if (loop != null) loop.end();
            loop = null;
            return;
        }
        if (loop == null || loop.lost(mc)) {
            loop = new Loop();
            loop.follow(MIX.gain(0));
            mc.getSoundManager().play(loop);
        } else loop.follow(MIX.gain(0));
    }

    /** The point of a wall that is nearest to {@code ear}. */
    static Vec3 nearest(FlameWall wall, Vec3 ear) {
        Vec3 p = wall.from(ear);
        return wall.at(Mth.clamp(p.x, -wall.width() / 2, wall.width() / 2), 0, Mth.clamp(p.y, 0, wall.height()));
    }

    /** As loud as it is from here: the engine's own fading would end after 16 blocks. */
    private static void once(Minecraft mc, SoundEvent event, float loud) {
        mc.getSoundManager().play(new SimpleSoundInstance(event.location(), SoundSource.BLOCKS, loud, 1.0F, SoundInstance.createUnseededRandom(), false, 0,
                SoundInstance.Attenuation.NONE, place.x, place.y, place.z, false));
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        private int age;

        private Loop() {
            super(McSlimeSounds.RAINBOW_FLAMES_LOOP.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            looping = true;
            delay = 0;
            attenuation = Attenuation.NONE;
        }

        private void follow(float gain) {
            volume = gain;
            x = place.x;
            y = place.y;
            z = place.z;
        }

        private void end() { stop(); }

        /** Dropped by the sound engine (resource reload, no free channel): worth starting again. */
        private boolean lost(Minecraft mc) { return ++age > 20 && !mc.getSoundManager().isActive(this); }

        @Override
        public boolean canStartSilent() { return true; }

        @Override
        public void tick() { }
    }
}
