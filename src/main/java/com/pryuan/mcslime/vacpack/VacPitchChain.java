package com.pryuan.mcslime.vacpack;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;

/**
 * SR2-style rising pitch for the Vacpack: every pickup (an item, a slime, a crop sucked off its stem, a silo or
 * collector pull) and every shot climbs one semitone above the last one, as long as they keep coming within the
 * chain window; after a pause the chain starts again from the bottom. Pickups and shots climb separately.
 */
public final class VacPitchChain {
    public enum Kind {
        INTAKE(20), SHOOT(20);

        final int window;

        Kind(int window) { this.window = window; }
    }

    /** One octave: the chain holds at 2.0, Minecraft's highest pitch. */
    public static final int MAX_STEP = 12;

    private record State(long tick, int step, SoundEvent sound) {}

    private static final Map<Kind, Map<UUID, State>> STATES = new EnumMap<>(Kind.class);

    private VacPitchChain() {}

    /** The step after {@code lastStep}: one higher while within the window, back to 0 after a pause. */
    public static int nextStep(long lastTick, int lastStep, long now, int window) {
        if (lastTick < 0 || now - lastTick > window) return 0;
        if (now == lastTick) return lastStep;
        return Math.min(MAX_STEP, lastStep + 1);
    }

    public static float pitchFor(int step) {
        return (float) Math.pow(2.0D, step / 12.0D);
    }

    /**
     * Plays {@code sound} at the player's head, heard by the player too (unlike {@code Player.playSound} on the
     * server, which leaves the player out). Several pickups in the same tick share one note and the same sound plays once.
     */
    public static void play(ServerLevel level, Player player, Kind kind, SoundEvent sound, float volume) {
        Map<UUID, State> m = STATES.computeIfAbsent(kind, k -> new HashMap<>());
        long now = level.getGameTime();
        State s = m.get(player.getUUID());
        if (s != null && s.tick() == now && s.sound() == sound) return;
        int step = s == null ? 0 : nextStep(s.tick(), s.step(), now, kind.window);
        m.put(player.getUUID(), new State(now, step, sound));
        level.playSound(null, player.getX(), player.getEyeY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitchFor(step));
    }

    public static void forget(UUID player) {
        for (Map<UUID, State> m : STATES.values()) m.remove(player);
    }
}
