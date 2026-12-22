package com.pryuan.mcslime.client;

import com.pryuan.mcslime.block.GeyserSounds;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * Plays what {@link GeyserMix} decides for the geysers that told {@link GeyserSounds} they are near: one SR2 rumble
 * loop per heard jet, at the geyser's middle, and SR2's sputter when a heard jet stops.
 */
public final class GeyserSoundClient {
    /** A geyser this far away is forgotten until it calls again. */
    private static final double FORGET = 32.0;
    private static final float LOOP_VOLUME = 0.8F, END_VOLUME = 0.9F;

    private static final Map<BlockPos, GeyserSounds.Source> SOURCES = new HashMap<>();
    private static final Map<BlockPos, Loop> LOOPS = new HashMap<>();
    private static final GeyserMix MIX = new GeyserMix();
    private static ClientLevel level;

    private GeyserSoundClient() {}

    public static void install() {
        GeyserSounds.listener = (middle, source) -> SOURCES.put(middle.immutable(), source);
    }

    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level || mc.player == null) {
            LOOPS.values().forEach(Loop::end);
            LOOPS.clear();
            SOURCES.clear();
            MIX.clear();
            level = mc.level;
        }
        if (mc.player == null || mc.level == null || mc.isPaused()) return;
        if (SOURCES.isEmpty() && LOOPS.isEmpty()) return;
        for (Iterator<Map.Entry<BlockPos, GeyserSounds.Source>> it = SOURCES.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, GeyserSounds.Source> e = it.next();
            BlockPos p = e.getKey();
            double d = Math.sqrt(p.distToCenterSqr(mc.player.getX(), mc.player.getEyeY(), mc.player.getZ()));
            boolean up = d < FORGET && e.getValue().spouting();
            MIX.report(p.asLong(), d, up);
            if (d >= FORGET) it.remove();
        }
        for (long key : MIX.tick()) {
            BlockPos p = BlockPos.of(key);
            mc.getSoundManager().play(new SimpleSoundInstance(McSlimeSounds.GEYSER_SPOUT_END.get(), SoundSource.BLOCKS, END_VOLUME, 1.0F,
                    SoundInstance.createUnseededRandom(), p.getX() + 0.5, p.getY() + 1.0, p.getZ() + 0.5));
        }
        for (BlockPos p : SOURCES.keySet()) {
            if (!MIX.playing(p.asLong()) || MIX.gain(p.asLong()) <= 0.0F) continue;
            Loop loop = LOOPS.get(p);
            if (loop != null && !loop.lost(mc)) continue;
            loop = new Loop(p);
            LOOPS.put(p, loop);
            mc.getSoundManager().play(loop);
        }
        LOOPS.entrySet().removeIf(e -> {
            boolean over = !MIX.playing(e.getKey().asLong());
            if (over) e.getValue().end();
            else e.getValue().loudness(MIX.gain(e.getKey().asLong()) * LOOP_VOLUME);
            return over;
        });
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        private int age;

        private Loop(BlockPos p) {
            super(McSlimeSounds.GEYSER_SPOUT.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0F;
            this.pitch = 0.96F + 0.08F * (Math.floorMod(p.asLong() * 31L, 101L) / 100.0F);   // two side by side don't beat as one
            this.x = p.getX() + 0.5;
            this.y = p.getY() + 1.0;
            this.z = p.getZ() + 0.5;
        }

        private void loudness(float v) { this.volume = v; }

        private void end() { stop(); }

        /** Dropped by the sound engine (resource reload, no free channel): worth starting again. */
        private boolean lost(Minecraft mc) {
            return ++age > 20 && !mc.getSoundManager().isActive(this);
        }

        @Override
        public boolean canStartSilent() { return true; }

        @Override
        public void tick() { }
    }
}
