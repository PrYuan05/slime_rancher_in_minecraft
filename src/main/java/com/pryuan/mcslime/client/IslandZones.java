package com.pryuan.mcslime.client;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

/**
 * Maps Rainbow Island biome ids to the zones the audio layers care about. Biomes are split into sub-biomes by the
 * terrain session (ember_valley_basin, starlight_strand_pink, labyrinth_waterworks, ...), so zones are matched by prefix.
 */
public final class IslandZones {
    public static final String RAINBOW_FIELDS = "rainbow_fields";
    public static final String EMBER_VALLEY = "ember_valley";
    public static final String STARLIGHT_STRAND = "starlight_strand";
    public static final String POWDERFALL_BLUFFS = "powderfall_bluffs";
    public static final String GREY_LABYRINTH = "grey_labyrinth";
    public static final String SLIME_SEA = "slime_sea";

    private IslandZones() {}

    /** The mcslime biome path at {@code pos}, or null for vanilla / other mods' biomes. */
    public static String biomePath(Minecraft mc, BlockPos pos) {
        if (mc.level == null) return null;
        return mc.level.getBiome(pos).unwrapKey()
                .map(k -> k.identifier())
                .filter(id -> McSlimeMod.MODID.equals(id.getNamespace()))
                .map(Identifier::getPath)
                .orElse(null);
    }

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

    /**
     * Music track key for an mcslime biome path (matches {@code music.mcslime.zone.<key>}), or null when the biome has no
     * zone music. Outdoor zones have a day and a night theme; Labyrinth sub-zones have one theme each, Hub as the fallback.
     */
    public static String musicTrack(String biomePath, boolean night) {
        String zone = zoneOf(biomePath);
        if (zone == null || SLIME_SEA.equals(zone)) return null;
        if (GREY_LABYRINTH.equals(zone)) {
            if (biomePath.contains("dream_land")) return "labyrinth_dream_land";
            if (biomePath.contains("lava_depths")) return "labyrinth_lava_depths";
            if (biomePath.contains("terrarium")) return "labyrinth_terrarium";
            if (biomePath.contains("waterworks")) return "labyrinth_waterworks";
            return "labyrinth_hub";
        }
        return zone + (night ? "_night" : "_day");
    }
}
