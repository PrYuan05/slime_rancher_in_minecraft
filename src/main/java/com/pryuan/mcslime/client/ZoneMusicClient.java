package com.pryuan.mcslime.client;

import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.client.event.SelectMusicEvent;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * SR2-style zone music: entering a zone starts that zone's theme from the top and keeps it playing back to back
 * (with a short breath between repeats), cross-fading when the zone or day/night changes. Vanilla situational music
 * is suppressed while a zone theme is active. Crossing the Slime Sea keeps the last zone's theme going.
 * While SR2 weather is active on the island its weather theme takes over from the zone theme, and the last battle's from both.
 * Plays on the Music volume slider; purely client-side.
 */
public final class ZoneMusicClient {
    private static final int FADE_IN_TICKS = 60;
    private static final int FADE_OUT_TICKS = 60;
    /** Silence between one play-through and the next (5 s). */
    private static final int REPEAT_GAP_TICKS = 100;
    /** The Prisma Core's last battle: SR2's opening and the long part after it. Its boss bar asks for music, which the game itself only heeds in the End. */
    private static final String BATTLE = "core_fight";
    /** Day/night must hold this long before the theme switches, so dusk flicker can't ping-pong tracks. */
    private static final int DAY_NIGHT_HOLD_TICKS = 200;

    private static Track current = null;
    private static final List<Track> FADING = new ArrayList<>();
    private static String desired = null;
    private static String stickyBiome = null;
    private static boolean night = false;
    private static int nightFlipTicks = 0;
    private static int gapTicks = 0;

    private ZoneMusicClient() {}

    /** Cancels vanilla background music while a zone theme owns the music channel. */
    public static void onSelectMusic(SelectMusicEvent event) {
        if (desired != null) {
            event.setMusic(null);
        }
    }

    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        desired = null;
        if (mc.player != null && mc.level != null) {
            boolean dark = mc.level.dimensionType().hasFixedTime() ? night : mc.level.isDarkOutside();   // fixed-time dims (Labyrinth) keep the last state
            nightFlipTicks = dark != night ? nightFlipTicks + 1 : 0;
            if (nightFlipTicks >= DAY_NIGHT_HOLD_TICKS) {
                night = dark;
                nightFlipTicks = 0;
            }
            String biome = IslandZones.biomePath(mc, BlockPos.containing(mc.player.getEyePosition()));
            String zone = IslandZones.zoneOf(biome);
            if (zone != null && !IslandZones.SLIME_SEA.equals(zone)) {
                stickyBiome = biome;
            } else if (zone == null) {
                stickyBiome = null;
            }
            desired = IslandZones.musicTrack(stickyBiome, night);
            String weatherTheme = WeatherAudioClient.musicKey();   // null off the Overworld
            if (desired != null && weatherTheme != null) desired = weatherTheme;
            if (mc.level.dimension() != net.minecraft.world.level.Level.END && mc.gui.hud.getBossOverlay().shouldPlayMusic()) desired = BATTLE;
        } else {
            stickyBiome = null;
        }

        if (current != null && !current.key.equals(desired)) {
            current.fadeOut();
            FADING.add(current);
            current = null;
            gapTicks = 0;
        }
        if (current != null && !mc.isPaused() && !mc.getSoundManager().isActive(current)) {
            current = null;   // played through to the end
            gapTicks = BATTLE.equals(desired) ? 0 : REPEAT_GAP_TICKS;
        }
        if (current == null && desired != null) {
            if (gapTicks > 0) {
                gapTicks--;
            } else {
                SoundEvent event = McSlimeSounds.zoneMusic(desired);
                if (event != null) {
                    current = new Track(desired, event);
                    mc.getSoundManager().play(current);
                }
            }
        }
        for (Iterator<Track> it = FADING.iterator(); it.hasNext(); ) {
            Track t = it.next();
            if (t.isStopped() || !mc.getSoundManager().isActive(t)) it.remove();
        }
    }

    /** One-line state for dev capture logs. */
    public static String debugState() {
        StringBuilder sb = new StringBuilder("music desired=").append(desired).append(" night=").append(night);
        if (current != null) sb.append(" current=").append(current.key).append('@').append(String.format("%.2f", current.vol()));
        for (Track t : FADING) sb.append(" fading=").append(t.key).append('@').append(String.format("%.2f", t.vol()));
        return sb.toString();
    }

    private static final class Track extends AbstractTickableSoundInstance {
        private final String key;
        private boolean fadingOut = false;

        private Track(String key, SoundEvent event) {
            super(event, SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.key = key;
            this.looping = false;
            this.delay = 0;
            this.volume = 0.0F;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.x = 0.0D;
            this.y = 0.0D;
            this.z = 0.0D;
        }

        private float vol() {
            return volume;
        }

        private void fadeOut() {
            fadingOut = true;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            if (fadingOut) {
                volume = Math.max(0.0F, volume - 1.0F / FADE_OUT_TICKS);
                if (volume <= 0.0F) stop();
            } else if (volume < 1.0F) {
                volume = Math.min(1.0F, volume + 1.0F / FADE_IN_TICKS);
            }
        }
    }
}
