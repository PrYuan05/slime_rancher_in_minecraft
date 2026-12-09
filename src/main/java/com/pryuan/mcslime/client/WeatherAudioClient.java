package com.pryuan.mcslime.client;

import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * SR2 weather audio on the client, driven by the weather the server syncs for the HUD badge:
 * <ul>
 *   <li>looping wind / rain / slime-rain beds per weather, faded in and out over {@link #FADE_TICKS} and muffled
 *       indoors the same way the zone beds are (they duck while weather is loud),</li>
 *   <li>distant SR2 thunder rolls during a Thunder Cyclone, and SR2 thunder / lightning cracks in place of the vanilla
 *       ones when one of the storm's bolts lands,</li>
 *   <li>the SR2 weather theme for {@link ZoneMusicClient} while weather is active on the island.</li>
 * </ul>
 * Weather only exists on the Overworld; everywhere else this stays silent.
 */
public final class WeatherAudioClient {
    /** Weather beds fade in / out over 4 s. */
    private static final int FADE_TICKS = 80;
    private static final float UNDERWATER_FACTOR = 0.35F;
    /** Distant thunder roll every 12-30 s during a storm. */
    private static final int THUNDER_MIN_GAP = 240;
    private static final int THUNDER_GAP_SPREAD = 360;

    private record Layer(String key, Supplier<SoundEvent> sound, float volume) {}

    private static final Map<String, Layer[]> LAYERS = new HashMap<>();
    /** How far each weather pulls the zone wind bed down, so the two don't pile up. */
    private static final Map<String, Float> ZONE_DUCK = new HashMap<>();
    private static final Map<String, String> MUSIC = new HashMap<>();
    static {
        Layer windLight = new Layer("wind_light", McSlimeSounds.WEATHER_WIND_LIGHT::get, 0.30F);
        LAYERS.put("pollen", new Layer[]{windLight});
        LAYERS.put("storm", new Layer[]{
                new Layer("wind_heavy", McSlimeSounds.WEATHER_WIND_HEAVY::get, 0.35F),
                new Layer("rain_heavy", McSlimeSounds.WEATHER_RAIN_HEAVY::get, 0.35F)});
        LAYERS.put("aurora", new Layer[]{new Layer("wind_light", McSlimeSounds.WEATHER_WIND_LIGHT::get, 0.22F)});
        LAYERS.put("slimefall", new Layer[]{
                new Layer("rain_medium", McSlimeSounds.WEATHER_RAIN_MEDIUM::get, 0.30F),
                new Layer("slimerain", McSlimeSounds.WEATHER_SLIMERAIN::get, 0.55F)});
        ZONE_DUCK.put("pollen", 0.6F);
        ZONE_DUCK.put("storm", 0.25F);
        ZONE_DUCK.put("aurora", 0.7F);
        ZONE_DUCK.put("slimefall", 0.5F);
        MUSIC.put("pollen", "weather_pollen");
        MUSIC.put("storm", "weather_thunder");
        MUSIC.put("aurora", "weather_wind");
        MUSIC.put("slimefall", "weather_rain");
    }

    private static final Identifier VANILLA_THUNDER = Identifier.withDefaultNamespace("entity.lightning_bolt.thunder");
    private static final Identifier VANILLA_IMPACT = Identifier.withDefaultNamespace("entity.lightning_bolt.impact");

    private static final Map<String, Bed> BEDS = new LinkedHashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();
    private static String weather = "clear";
    private static float zoneFactor = 1.0F;
    private static int thunderTicks = THUNDER_MIN_GAP;

    private WeatherAudioClient() {}

    /** The synced weather id if the player is on the Overworld, otherwise "clear". */
    private static String activeWeather(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.level.dimension() != Level.OVERWORLD) return "clear";
        return McSlimeHudOverlay.weatherId();
    }

    public static void onClientTick() {
        Minecraft mc = Minecraft.getInstance();
        weather = activeWeather(mc);
        Map<String, Float> targets = new HashMap<>();
        Map<String, Supplier<SoundEvent>> sounds = new HashMap<>();
        float outdoor = ZoneAmbienceClient.outdoor();
        if (mc.player != null && mc.level != null) {
            float water = mc.player.isEyeInFluid(FluidTags.WATER) ? UNDERWATER_FACTOR : 1.0F;
            for (Layer l : LAYERS.getOrDefault(weather, new Layer[0])) {
                targets.put(l.key(), l.volume() * outdoor * water);
                sounds.put(l.key(), l.sound());
            }
        }

        float duck = ZONE_DUCK.getOrDefault(weather, 1.0F);
        zoneFactor += Math.clamp(duck - zoneFactor, -1.0F / FADE_TICKS, 1.0F / FADE_TICKS);

        for (Map.Entry<String, Float> t : targets.entrySet()) {
            if (t.getValue() <= 0.001F || BEDS.containsKey(t.getKey())) continue;
            Bed bed = new Bed(sounds.get(t.getKey()).get());
            BEDS.put(t.getKey(), bed);
            mc.getSoundManager().play(bed);
        }
        Iterator<Map.Entry<String, Bed>> it = BEDS.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Bed> e = it.next();
            Bed bed = e.getValue();
            if (bed.isStopped() || (!mc.isPaused() && !mc.getSoundManager().isActive(bed))) {
                it.remove();
                continue;
            }
            bed.target = targets.getOrDefault(e.getKey(), 0.0F);
        }

        if ("storm".equals(weather) && !mc.isPaused()) {
            if (--thunderTicks <= 0) {
                thunderTicks = THUNDER_MIN_GAP + RANDOM.nextInt(THUNDER_GAP_SPREAD);
                float vol = 0.35F + 0.35F * outdoor;
                mc.getSoundManager().play(nonPositional(McSlimeSounds.WEATHER_THUNDER_FAR.get(), vol, 0.9F + RANDOM.nextFloat() * 0.2F));
            }
        } else {
            thunderTicks = THUNDER_MIN_GAP;
        }
    }

    /** Swaps the vanilla bolt sounds for SR2's while our storm is running. */
    public static void onPlaySound(PlaySoundEvent event) {
        SoundInstance s = event.getSound();
        if (s == null || !"storm".equals(weather)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (VANILLA_THUNDER.equals(s.getIdentifier())) {
            double d = Math.sqrt(mc.player.distanceToSqr(s.getX(), s.getY(), s.getZ()));
            float vol = (float) Math.clamp(1.0D - d / 160.0D, 0.25D, 1.0D);
            event.setSound(nonPositional(McSlimeSounds.WEATHER_THUNDER_NEAR.get(), vol, 0.95F + RANDOM.nextFloat() * 0.1F));
            thunderTicks = Math.max(thunderTicks, THUNDER_MIN_GAP / 2);   // no distant roll right on top of a strike
        } else if (VANILLA_IMPACT.equals(s.getIdentifier())) {
            event.setSound(new SimpleSoundInstance(McSlimeSounds.WEATHER_LIGHTNING.get(), SoundSource.WEATHER, 2.0F,
                    0.95F + RANDOM.nextFloat() * 0.1F, RANDOM, s.getX(), s.getY(), s.getZ()));
        }
    }

    /** Multiplier for the zone wind bed while weather plays (eased). */
    public static float zoneBedFactor() {
        return zoneFactor;
    }

    /** The weather theme key that should replace the zone theme, or null. */
    public static String musicKey() {
        return MUSIC.get(weather);
    }

    public static String debugState() {
        StringBuilder sb = new StringBuilder("weather=").append(weather)
                .append(" zoneFactor=").append(String.format("%.2f", zoneFactor));
        for (Map.Entry<String, Bed> e : BEDS.entrySet()) {
            sb.append(' ').append(e.getKey()).append('=').append(String.format("%.3f", e.getValue().vol()))
                    .append("->").append(String.format("%.3f", e.getValue().target));
        }
        return sb.toString();
    }

    private static SoundInstance nonPositional(SoundEvent event, float volume, float pitch) {
        return new SimpleSoundInstance(event.location(), SoundSource.WEATHER, volume, pitch, RANDOM, false, 0,
                SoundInstance.Attenuation.NONE, 0.0D, 0.0D, 0.0D, true);
    }

    /** Non-positional looping weather bed easing toward {@link #target}; stops once faded out. */
    private static final class Bed extends AbstractTickableSoundInstance {
        private float target = 0.0F;

        private Bed(SoundEvent event) {
            super(event, SoundSource.WEATHER, SoundInstance.createUnseededRandom());
            this.looping = true;
            this.delay = 0;
            this.volume = 0.0F;
            this.relative = true;
            this.attenuation = SoundInstance.Attenuation.NONE;
        }

        private float vol() {
            return volume;
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }

        @Override
        public void tick() {
            float step = 0.55F / FADE_TICKS;
            if (volume < target) volume = Math.min(target, volume + step);
            else if (volume > target) volume = Math.max(target, volume - step);
            if (target <= 0.0F && volume <= 0.0F) stop();
        }
    }
}
