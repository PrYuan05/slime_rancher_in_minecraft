package com.pryuan.mcslime.world;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Rainbow Island zone ids shared by server and client. Biomes are split into sub-biomes by the terrain session
 * (ember_valley_basin, starlight_strand_pink, labyrinth_waterworks, ...), so zones are matched by prefix.
 */
public final class IslandZone {
    public static final String RAINBOW_FIELDS = "rainbow_fields";
    public static final String EMBER_VALLEY = "ember_valley";
    public static final String STARLIGHT_STRAND = "starlight_strand";
    public static final String POWDERFALL_BLUFFS = "powderfall_bluffs";
    public static final String GREY_LABYRINTH = "grey_labyrinth";
    public static final String SLIME_SEA = "slime_sea";
    /** The zones that have their own weather. */
    public static final String[] WEATHER_ZONES = {RAINBOW_FIELDS, EMBER_VALLEY, STARLIGHT_STRAND, POWDERFALL_BLUFFS};

    private IslandZone() {}

    /** Zone of an mcslime biome path: one of the zone constants, {@link #SLIME_SEA}, or null. */
    public static String zoneOf(String biomePath) {
        if (biomePath == null) return null;
        if (biomePath.startsWith(RAINBOW_FIELDS)) return RAINBOW_FIELDS;
        if (biomePath.startsWith(EMBER_VALLEY)) return EMBER_VALLEY;
        if (biomePath.startsWith(STARLIGHT_STRAND)) return STARLIGHT_STRAND;
        if (biomePath.startsWith(POWDERFALL_BLUFFS)) return POWDERFALL_BLUFFS;
        if (biomePath.startsWith("labyrinth") || biomePath.startsWith(GREY_LABYRINTH)) return GREY_LABYRINTH;
        if (biomePath.startsWith(SLIME_SEA)) return SLIME_SEA;
        return null;
    }

    /** The mcslime biome path at {@code pos}, or null for vanilla / other mods' biomes. */
    public static String biomePath(Level level, BlockPos pos) {
        return level.getBiome(pos).unwrapKey()
                .map(k -> k.identifier())
                .filter(id -> McSlimeMod.MODID.equals(id.getNamespace()))
                .map(id -> id.getPath())
                .orElse(null);
    }

    public static String zoneAt(Level level, BlockPos pos) {
        return zoneOf(biomePath(level, pos));
    }

    public static boolean hasWeather(String zone) {
        for (String z : WEATHER_ZONES) if (z.equals(zone)) return true;
        return false;
    }
}
