package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.LightLayer;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Client-side zone ambience: a non-spatial looping wind / cave bed per Rainbow Island zone, picked from the biome at the
 * player's eyes. Beds cross-fade over {@link #FADE_TICKS} when the player crosses a zone border, and an "underground" bed
 * takes over as the player goes somewhere the sky can't reach (caves, Labyrinth halls, dense cover).
 * Plays on the Ambient/Environment volume slider. Purely client-side: no terrain or biome data is changed.
 */
public final class ZoneAmbienceClient {
    /** Cross-fade length (2 s). */
    private static final int FADE_TICKS = 40;
    /** Base bed volumes; the source files are all level-matched to about -23 dB mean. */
    private static final float ZONE_VOLUME = 0.20F;
    private static final float UNDERGROUND_VOLUME = 0.25F;
    /** Sky light at the eyes at or below this is fully "inside", at or above OUTSIDE_SKY fully outside. */
    private static final int INSIDE_SKY = 4;
    private static final int OUTSIDE_SKY = 12;
    private static final float UNDERWATER_FACTOR = 0.35F;

    /** Biome path (namespace mcslime) -> zone bed. */
    private static final Map<String, Supplier<SoundEvent>> ZONE_BEDS = new HashMap<>();
    static {
        ZONE_BEDS.put("rainbow_fields", McSlimeSounds.AMBIENT_ZONE_RAINBOW_FIELDS::get);
        ZONE_BEDS.put("ember_valley", McSlimeSounds.AMBIENT_ZONE_EMBER_VALLEY::get);
        ZONE_BEDS.put("starlight_strand", McSlimeSounds.AMBIENT_ZONE_STARLIGHT_STRAND::get);
        ZONE_BEDS.put("powderfall_bluffs", McSlimeSounds.AMBIENT_ZONE_POWDERFALL_BLUFFS::get);
        ZONE_BEDS.put("grey_labyrinth", McSlimeSounds.AMBIENT_ZONE_GREY_LABYRINTH::get);
    }
    private static final String UNDERGROUND_KEY = "underground";

    /** Active beds by key (zone path or {@link #UNDERGROUND_KEY}); each fades toward its own target. */
    private static final Map<String, Bed> BEDS = new LinkedHashMap<>();
    private static String currentZone = null;
    private static float outdoor = 1.0F;

    private ZoneAmbienceClient() {}

    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        Map<String, Float> targets = new HashMap<>();

        if (mc.player != null && mc.level != null) {
            BlockPos eye = BlockPos.containing(mc.player.getEyePosition());
            currentZone = IslandZones.zoneOf(IslandZones.biomePath(mc, eye));
            if (!ZONE_BEDS.containsKey(currentZone)) currentZone = null;
            int sky = mc.level.getBrightness(LightLayer.SKY, eye);
            outdoor = Math.clamp((sky - INSIDE_SKY) / (float) (OUTSIDE_SKY - INSIDE_SKY), 0.0F, 1.0F);
            float water = mc.player.isEyeInFluid(FluidTags.WATER) ? UNDERWATER_FACTOR : 1.0F;

            if (currentZone != null) {
                targets.put(currentZone, ZONE_VOLUME * outdoor * water * WeatherAudioClient.zoneBedFactor());
                targets.put(UNDERGROUND_KEY, UNDERGROUND_VOLUME * (1.0F - outdoor) * water);
            }
        } else {
            currentZone = null;
        }

        for (Map.Entry<String, Float> t : targets.entrySet()) {
            if (t.getValue() <= 0.001F || BEDS.containsKey(t.getKey())) continue;
            SoundEvent event = UNDERGROUND_KEY.equals(t.getKey())
                    ? McSlimeSounds.AMBIENT_UNDERGROUND.get()
                    : ZONE_BEDS.get(t.getKey()).get();
            Bed bed = new Bed(event);
            BEDS.put(t.getKey(), bed);
            mc.getSoundManager().play(bed);
        }

        Iterator<Map.Entry<String, Bed>> it = BEDS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Bed> e = it.next();
            Bed bed = e.getValue();
            if (bed.isStopped() || (!mc.isPaused() && !mc.getSoundManager().isActive(bed))) {   // also dropped by the engine, e.g. on dimension change
                it.remove();
                continue;
            }
            bed.target = targets.getOrDefault(e.getKey(), 0.0F);
        }
    }

    /** 0 = fully indoors / underground, 1 = under open sky (at the player's eyes, last tick). */
    public static float outdoor() {
        return outdoor;
    }

    /** One-line state for dev capture logs. */
    public static String debugState() {
        StringBuilder sb = new StringBuilder("zone=").append(currentZone)
                .append(" outdoor=").append(String.format("%.2f", outdoor));
        for (Map.Entry<String, Bed> e : BEDS.entrySet()) {
            sb.append(' ').append(e.getKey()).append('=').append(String.format("%.3f", e.getValue().currentVolume()))
                    .append("->").append(String.format("%.3f", e.getValue().target));
        }
        return sb.toString();
    }

    /** Non-positional looping bed whose volume eases toward {@link #target}; stops itself once faded to silence. */
    private static final class Bed extends AbstractTickableSoundInstance {
        private float target = 0.0F;

        private Bed(SoundEvent event) {
            super(event, SoundSource.AMBIENT, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0F;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
            this.x = 0.0D;
            this.y = 0.0D;
            this.z = 0.0D;
        }

        private float currentVolume() {
            return volume;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            float step = Math.max(ZONE_VOLUME, UNDERGROUND_VOLUME) / FADE_TICKS;
            if (volume < target) {
                volume = Math.min(target, volume + step);
            } else if (volume > target) {
                volume = Math.max(target, volume - step);
            }
            if (target <= 0.0F && volume <= 0.0F) {
                stop();
            }
        }
    }
}
