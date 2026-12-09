package com.pryuan.mcslime;

import com.mojang.serialization.JsonOps;
import com.pryuan.mcslime.world.IslandZone;
import com.pryuan.mcslime.world.SlimeWeatherManager;
import com.pryuan.mcslime.world.SlimeWeatherSavedData;
import com.pryuan.mcslime.world.SlimeWeatherType;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** SR2 per-zone weather: zone tables, intensity build-up, and saves from before zones existed. */
class ZoneWeatherTest {
    @Test
    void eachZoneRollsOnlyItsOwnPatterns() {
        RandomSource rng = RandomSource.create(7L);
        for (String zone : IslandZone.WEATHER_ZONES) {
            Set<SlimeWeatherType> seen = EnumSet.noneOf(SlimeWeatherType.class);
            for (int i = 0; i < 400; i++) seen.add(SlimeWeatherManager.pickNextWeather(zone, SlimeWeatherType.CLEAR, rng));
            assertEquals(Set.copyOf(SlimeWeatherManager.zonePatterns(zone)), seen, zone);
            assertEquals(SlimeWeatherType.CLEAR, SlimeWeatherManager.pickNextWeather(zone, SlimeWeatherType.RAIN, rng));
        }
        var ember = SlimeWeatherManager.zonePatterns(IslandZone.EMBER_VALLEY);
        assertFalse(ember.contains(SlimeWeatherType.RAIN), "Ember Valley stays dry");
        assertFalse(ember.contains(SlimeWeatherType.SNOW));
        assertTrue(SlimeWeatherManager.zonePatterns(IslandZone.POWDERFALL_BLUFFS).contains(SlimeWeatherType.SNOW));
        assertFalse(SlimeWeatherManager.zonePatterns(IslandZone.RAINBOW_FIELDS).contains(SlimeWeatherType.SNOW));
    }

    @Test
    void weatherBuildsToItsPeakAndEasesOff() {
        SlimeWeatherSavedData data = new SlimeWeatherSavedData();
        data.setZoneWeather(IslandZone.STARLIGHT_STRAND, SlimeWeatherType.THUNDER_CYCLONE, 3, 1000);
        var w = data.zone(IslandZone.STARLIGHT_STRAND);
        int[] seen = new int[1000 / 20];
        for (int i = 0; i < seen.length; i++) {
            seen[i] = SlimeWeatherManager.currentIntensity(w);
            data.advanceZone(IslandZone.STARLIGHT_STRAND, 20);
        }
        assertEquals(1, seen[0]);
        assertEquals(3, seen[seen.length / 2]);
        assertEquals(1, seen[seen.length - 1]);
        for (int i = 1; i < seen.length; i++) assertTrue(Math.abs(seen[i] - seen[i - 1]) <= 1, "no jumps");
        // zones run independently
        assertEquals(SlimeWeatherType.CLEAR, data.zone(IslandZone.RAINBOW_FIELDS).type);
        assertEquals(0, SlimeWeatherManager.currentIntensity(data.zone(IslandZone.RAINBOW_FIELDS)));
    }

    @Test
    void zonesWithoutWeatherStayClear() {
        assertNull(SlimeWeatherManager.weatherZoneFor(IslandZone.GREY_LABYRINTH));
        assertEquals(IslandZone.RAINBOW_FIELDS, SlimeWeatherManager.weatherZoneFor(IslandZone.SLIME_SEA));
        assertEquals(IslandZone.RAINBOW_FIELDS, SlimeWeatherManager.weatherZoneFor(null));
        assertEquals(IslandZone.EMBER_VALLEY, IslandZone.zoneOf("ember_valley_volcano"));
        SlimeWeatherSavedData data = new SlimeWeatherSavedData();
        data.setZoneWeather(IslandZone.GREY_LABYRINTH, SlimeWeatherType.RAIN, 3, 1000);
        assertEquals(SlimeWeatherType.CLEAR, data.zone(IslandZone.GREY_LABYRINTH).type);
    }

    @Test
    void savesRoundTripAndOldSavesBecomeRainbowFields() {
        SlimeWeatherSavedData data = new SlimeWeatherSavedData();
        data.setZoneWeather(IslandZone.POWDERFALL_BLUFFS, SlimeWeatherType.SNOW, 2, 3000);
        var json = SlimeWeatherSavedData.CODEC.encodeStart(JsonOps.INSTANCE, data).getOrThrow();
        var back = SlimeWeatherSavedData.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(SlimeWeatherType.SNOW, back.zone(IslandZone.POWDERFALL_BLUFFS).type);
        assertEquals(2, back.zone(IslandZone.POWDERFALL_BLUFFS).intensity);
        assertEquals(3000, back.zone(IslandZone.POWDERFALL_BLUFFS).remainingTicks);

        var old = com.google.gson.JsonParser.parseString("{\"weather\":\"storm\",\"remaining_ticks\":1234}");
        var migrated = SlimeWeatherSavedData.CODEC.parse(JsonOps.INSTANCE, old).getOrThrow();
        assertEquals(SlimeWeatherType.THUNDER_CYCLONE, migrated.getCurrentWeather());
        assertEquals(1234, migrated.getRemainingTicks());
        assertEquals(SlimeWeatherType.CLEAR, migrated.zone(IslandZone.EMBER_VALLEY).type);
    }
}
