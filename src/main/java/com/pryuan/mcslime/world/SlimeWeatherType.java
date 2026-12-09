package com.pryuan.mcslime.world;

import java.util.Locale;

/**
 * SR2 dynamic weather patterns. Each Rainbow Island zone runs its own pattern at an intensity of 1-3
 * (SR2's blue / yellow / orange arrows); see {@link SlimeWeatherManager}.
 */
public enum SlimeWeatherType {
    CLEAR("clear"),
    RAIN("rain"),
    /** Thunderstorm: rain plus thunder; lightning strikes only at intensity 3. */
    THUNDER_CYCLONE("storm"),
    /** Wind; at intensity 3 it peaks into a Cyclone that brings Dervish Slimes. */
    WIND("wind"),
    /** Pollen; at intensity 3 it swells into a Vine Tangle that brings Tangle Slimes. */
    POLLEN_STORM("pollen"),
    SLIMEFALL("slimefall"),
    /** Powderfall Bluffs' snow. */
    SNOW("snow"),
    /** Powderfall Bluffs' shimmering aurora breeze. */
    AURORA_BREEZE("aurora");

    private final String id;

    SlimeWeatherType(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
    }

    /** Falls as rain (or snow where it's cold) on the client. */
    public boolean precipitates() {
        return this == RAIN || this == THUNDER_CYCLONE || this == SLIMEFALL || this == SNOW;
    }

    public static SlimeWeatherType byId(String id) {
        if (id == null) return CLEAR;
        String lower = id.toLowerCase(Locale.ROOT);
        for (SlimeWeatherType t : values()) {
            if (t.id.equals(lower) || t.name().toLowerCase(Locale.ROOT).equals(lower)) {
                return t;
            }
        }
        return CLEAR;
    }
}
