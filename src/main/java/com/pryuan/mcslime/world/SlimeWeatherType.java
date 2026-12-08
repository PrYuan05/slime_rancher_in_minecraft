package com.pryuan.mcslime.world;

import java.util.Locale;

/**
 * SR2-inspired dynamic Rainbow Island weather events.
 */
public enum SlimeWeatherType {
    CLEAR("clear"),
    POLLEN_STORM("pollen"),
    THUNDER_CYCLONE("storm"),
    AURORA_BREEZE("aurora"),
    SLIMEFALL("slimefall");

    private final String id;

    SlimeWeatherType(String id) {
        this.id = id;
    }

    public String getId() {
        return id;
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
