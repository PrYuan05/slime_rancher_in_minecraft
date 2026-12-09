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
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * SR2 weather audio on the client, driven by the zone weather (pattern + intensity) the server syncs for the HUD badge:
 * <ul>
 *   <li>looping wind / rain / slime-rain beds per weather, faded in and out over {@link #FADE_TICKS} and muffled
 *       indoors the same way the zone beds are (they duck while weather is loud),</li>
 *   <li>distant SR2 thunder rolls during a Thunder Cyclone, and SR2 thunder / lightning cracks in place of the vanilla
 *       ones when one of the storm's bolts lands,</li>
 *   <li>the SR2 weather theme for {@link ZoneMusicClient} once the zone's weather turns severe (intensity 2+).</li>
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

    private static Layer windLight(float v) { return new Layer("wind_light", McSlimeSounds.WEATHER_WIND_LIGHT::get, v); }
    private static Layer windHeavy(float v) { return new Layer("wind_heavy", McSlimeSounds.WEATHER_WIND_HEAVY::get, v); }
    private static Layer rainMedium(float v) { return new Layer("rain_medium", McSlimeSounds.WEATHER_RAIN_MEDIUM::get, v); }
    private static Layer rainHeavy(float v) { return new Layer("rain_heavy", McSlimeSounds.WEATHER_RAIN_HEAVY::get, v); }

    /** The beds a pattern plays at an intensity (1-3); stronger weather swaps light beds for heavy ones. */
    static List<Layer> layers(String weather, int lvl) {
        if (lvl <= 0) return List.of();
        return switch (weather) {
            case "rain" -> lvl >= 3 ? List.of(rainHeavy(0.35F), rainMedium(0.12F)) : List.of(rainMedium(0.18F + 0.08F * lvl));
            case "storm" -> List.of(rainHeavy(0.22F + 0.05F * lvl),
                    lvl >= 2 ? windHeavy(0.12F + 0.08F * lvl) : windLight(0.22F));
            case "wind" -> switch (lvl) {
                case 1 -> List.of(windLight(0.25F));
                case 2 -> List.of(windLight(0.28F), windHeavy(0.16F));
                default -> List.of(windHeavy(0.40F));
            };
            case "pollen" -> List.of(windLight(0.18F + 0.05F * lvl));
            case "aurora" -> List.of(windLight(0.22F));
            case "slimefall" -> List.of(rainMedium(0.18F + 0.05F * lvl),
                    new Layer("slimerain", McSlimeSounds.WEATHER_SLIMERAIN::get, 0.35F + 0.1F * lvl));
            case "snow" -> lvl >= 3 ? List.of(windLight(0.22F), windHeavy(0.18F)) : List.of(windLight(0.16F + 0.06F * lvl));
            default -> List.of();
        };
    }

    /** How far a pattern pulls the zone wind bed down, so the two don't pile up. */
    static float zoneDuck(String weather, int lvl) {
        if (lvl <= 0) return 1.0F;
        return switch (weather) {
            case "storm" -> 0.25F;
            case "wind", "snow" -> 1.0F - 0.22F * lvl;
            case "rain", "slimefall" -> 1.0F - 0.17F * lvl;
            case "pollen" -> 0.6F;
            case "aurora" -> 0.7F;
            default -> 1.0F;
        };
    }

    /** SR2 gives severe weather its own melody: the theme takes over from intensity 2. */
    static String musicFor(String weather, int lvl) {
        if (lvl < 2) return null;
        return switch (weather) {
            case "rain", "slimefall" -> "weather_rain";
            case "storm" -> "weather_thunder";
            case "wind", "snow", "aurora" -> "weather_wind";
            case "pollen" -> "weather_pollen";
            default -> null;
        };
    }

    private static final Identifier VANILLA_THUNDER = Identifier.withDefaultNamespace("entity.lightning_bolt.thunder");
    private static final Identifier VANILLA_IMPACT = Identifier.withDefaultNamespace("entity.lightning_bolt.impact");
    private static final Identifier VANILLA_RAIN = Identifier.withDefaultNamespace("weather.rain");
    private static final Identifier VANILLA_RAIN_ABOVE = Identifier.withDefaultNamespace("weather.rain.above");

    private static final Map<String, Bed> BEDS = new LinkedHashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();
    private static String weather = "clear";
    private static int intensity = 0;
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
        intensity = "clear".equals(weather) ? 0 : McSlimeHudOverlay.weatherIntensity();
        Map<String, Float> targets = new HashMap<>();
        Map<String, Supplier<SoundEvent>> sounds = new HashMap<>();
        float outdoor = ZoneAmbienceClient.outdoor();
        if (mc.player != null && mc.level != null) {
            float water = mc.player.isEyeInFluid(FluidTags.WATER) ? UNDERWATER_FACTOR : 1.0F;
            for (Layer l : layers(weather, intensity)) {
                targets.put(l.key(), l.volume() * outdoor * water);
                sounds.put(l.key(), l.sound());
            }
        }

        float duck = zoneDuck(weather, intensity);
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
                thunderTicks = (THUNDER_MIN_GAP + RANDOM.nextInt(THUNDER_GAP_SPREAD)) * 4 / (2 + Math.max(1, intensity));
                float vol = 0.35F + 0.35F * outdoor;
                mc.getSoundManager().play(nonPositional(McSlimeSounds.WEATHER_THUNDER_FAR.get(), vol, 0.9F + RANDOM.nextFloat() * 0.2F));
            }
        } else {
            thunderTicks = THUNDER_MIN_GAP;
        }
    }

    /**
     * Swaps the vanilla bolt sounds for SR2's while our storm is running, and mutes vanilla's rain patter while the
     * rain on screen is ours (the SR2 rain beds carry it).
     */
    public static void onPlaySound(PlaySoundEvent event) {
        SoundInstance s = event.getSound();
        if (s == null) return;
        if (WeatherSkyClient.ownsRain() && (VANILLA_RAIN.equals(s.getIdentifier()) || VANILLA_RAIN_ABOVE.equals(s.getIdentifier()))) {
            event.setSound(null);
            return;
        }
        if (!"storm".equals(weather)) return;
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
        return musicFor(weather, intensity);
    }

    public static String debugState() {
        StringBuilder sb = new StringBuilder("weather=").append(weather).append(" lv").append(intensity)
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
