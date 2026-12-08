package com.pryuan.mcslime.world;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/**
 * Persists the current SR2 dynamic weather event and remaining duration across saves.
 */
public class SlimeWeatherSavedData extends SavedData {
    public static final Codec<SlimeWeatherSavedData> CODEC = RecordCodecBuilder.create(inst -> inst.group(
            Codec.STRING.fieldOf("weather").forGetter(d -> d.currentWeather.getId()),
            Codec.INT.fieldOf("remaining_ticks").forGetter(d -> d.remainingTicks)
    ).apply(inst, (weatherId, rem) -> {
        SlimeWeatherSavedData d = new SlimeWeatherSavedData();
        d.currentWeather = SlimeWeatherType.byId(weatherId);
        d.remainingTicks = Math.max(0, rem);
        return d;
    }));

    public static final SavedDataType<SlimeWeatherSavedData> TYPE = new SavedDataType<>(
            McSlimeMod.id("slime_weather"),
            SlimeWeatherSavedData::new,
            CODEC
    );

    private SlimeWeatherType currentWeather = SlimeWeatherType.CLEAR;
    private int remainingTicks = 6000;
    private int totalDurationTicks = 6000;

    public static SlimeWeatherSavedData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public SlimeWeatherType getCurrentWeather() {
        return currentWeather;
    }

    public int getRemainingTicks() {
        return remainingTicks;
    }

    public int getTotalDurationTicks() {
        return Math.max(1, totalDurationTicks);
    }

    public void setWeather(SlimeWeatherType type, int durationTicks) {
        this.currentWeather = type == null ? SlimeWeatherType.CLEAR : type;
        this.remainingTicks = Math.max(200, durationTicks);
        this.totalDurationTicks = this.remainingTicks;
        setDirty();
    }

    /** Decrements timer by {@code step}; returns true when the current weather expires. */
    public boolean advance(int step) {
        remainingTicks -= step;
        if (remainingTicks <= 0) {
            remainingTicks = 0;
            setDirty();
            return true;
        }
        return false;
    }
}
