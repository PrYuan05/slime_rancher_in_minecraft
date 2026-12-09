package com.pryuan.mcslime.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Persists each Rainbow Island zone's SR2 weather: pattern, intensity (1-3) and time left.
 * The legacy single-weather accessors ({@link #getCurrentWeather()}, {@link #setWeather}, {@link #advance}) act on
 * Rainbow Fields.
 */
public class SlimeWeatherSavedData extends SavedData {
    /** One zone's weather. */
    public static final class ZoneWeather {
        public SlimeWeatherType type = SlimeWeatherType.CLEAR;
        public int intensity = 1;
        public int remainingTicks = 6000;
        public int totalTicks = 6000;

        static final Codec<ZoneWeather> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("weather").forGetter(z -> z.type.getId()),
                Codec.INT.optionalFieldOf("intensity", 1).forGetter(z -> z.intensity),
                Codec.INT.fieldOf("remaining_ticks").forGetter(z -> z.remainingTicks),
                Codec.INT.optionalFieldOf("total_ticks", 6000).forGetter(z -> z.totalTicks)
        ).apply(i, (w, in, rem, tot) -> {
            ZoneWeather z = new ZoneWeather();
            z.type = SlimeWeatherType.byId(w);
            z.intensity = Math.clamp(in, 1, 3);
            z.remainingTicks = Math.max(0, rem);
            z.totalTicks = Math.max(1, tot);
            return z;
        }));
    }

    private record Entry(String zone, ZoneWeather weather) {
        static final Codec<Entry> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("zone").forGetter(Entry::zone),
                ZoneWeather.CODEC.fieldOf("state").forGetter(Entry::weather)
        ).apply(i, Entry::new));
    }

    public static final Codec<SlimeWeatherSavedData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.STRING.optionalFieldOf("weather", "clear").forGetter(d -> d.zone(IslandZone.RAINBOW_FIELDS).type.getId()),
            Codec.INT.optionalFieldOf("remaining_ticks", 6000).forGetter(d -> d.zone(IslandZone.RAINBOW_FIELDS).remainingTicks),
            Entry.CODEC.listOf().optionalFieldOf("zones", List.of()).forGetter(d ->
                    d.zones.entrySet().stream().map(e -> new Entry(e.getKey(), e.getValue())).toList())
    ).apply(inst, (weatherId, rem, entries) -> {
        SlimeWeatherSavedData d = new SlimeWeatherSavedData();
        ZoneWeather rf = d.zone(IslandZone.RAINBOW_FIELDS);   // pre-zone saves: the old global weather becomes Rainbow Fields'
        rf.type = SlimeWeatherType.byId(weatherId);
        rf.remainingTicks = Math.max(0, rem);
        for (Entry e : entries) d.zones.put(e.zone(), e.weather());
        return d;
    }));

    public static final SavedDataType<SlimeWeatherSavedData> TYPE = new SavedDataType<>(
            McSlimeMod.id("slime_weather"),
            SlimeWeatherSavedData::new,
            CODEC
    );

    private final Map<String, ZoneWeather> zones = new LinkedHashMap<>();

    public SlimeWeatherSavedData() {
        int stagger = 0;
        for (String z : IslandZone.WEATHER_ZONES) {   // fresh worlds: zones start clear, out of step with each other
            ZoneWeather w = new ZoneWeather();
            w.remainingTicks = 6000 + stagger;
            w.totalTicks = w.remainingTicks;
            zones.put(z, w);
            stagger += 1700;
        }
    }

    public static SlimeWeatherSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    /** The weather of a zone (zones without weather get a shared, permanently clear state). */
    public ZoneWeather zone(String zone) {
        ZoneWeather w = zone == null ? null : zones.get(zone);
        if (w != null) return w;
        if (!IslandZone.hasWeather(zone)) return CLEAR;
        w = new ZoneWeather();
        zones.put(zone, w);
        return w;
    }

    private static final ZoneWeather CLEAR = new ZoneWeather();

    public void setZoneWeather(String zone, SlimeWeatherType type, int intensity, int durationTicks) {
        if (!IslandZone.hasWeather(zone)) return;
        ZoneWeather w = zone(zone);
        w.type = type == null ? SlimeWeatherType.CLEAR : type;
        w.intensity = Math.clamp(intensity, 1, 3);
        w.remainingTicks = Math.max(200, durationTicks);
        w.totalTicks = w.remainingTicks;
        setDirty();
    }

    /** Counts a zone's timer down by {@code step}; true when its weather has run out. */
    public boolean advanceZone(String zone, int step) {
        ZoneWeather w = zone(zone);
        w.remainingTicks -= step;
        if (w.remainingTicks <= 0) {
            w.remainingTicks = 0;
            setDirty();
            return true;
        }
        return false;
    }

    // --- legacy single-weather view (Rainbow Fields) ---

    public SlimeWeatherType getCurrentWeather() {
        return zone(IslandZone.RAINBOW_FIELDS).type;
    }

    public int getRemainingTicks() {
        return zone(IslandZone.RAINBOW_FIELDS).remainingTicks;
    }

    public int getTotalDurationTicks() {
        return Math.max(1, zone(IslandZone.RAINBOW_FIELDS).totalTicks);
    }

    public void setWeather(SlimeWeatherType type, int durationTicks) {
        setZoneWeather(IslandZone.RAINBOW_FIELDS, type, 2, durationTicks);
    }

    public boolean advance(int step) {
        return advanceZone(IslandZone.RAINBOW_FIELDS, step);
    }
}
