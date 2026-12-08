package com.pryuan.mcslime.world;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

import java.util.List;

/**
 * Canonical ResourceKeys for the 13 Slime Rancher 2 biomes:
 * 7 Overworld Rainbow Archipelago biomes + 6 Grey Labyrinth sub-biomes.
 */
public final class RainbowIslandBiomes {
    public static final ResourceKey<Biome> RAINBOW_FIELDS = key("rainbow_fields");
    public static final ResourceKey<Biome> SLIME_SEA = key("slime_sea");
    public static final ResourceKey<Biome> EMBER_VALLEY_BASIN = key("ember_valley_basin");
    public static final ResourceKey<Biome> EMBER_VALLEY_VOLCANO = key("ember_valley_volcano");
    public static final ResourceKey<Biome> STARLIGHT_STRAND_BLUE = key("starlight_strand_blue");
    public static final ResourceKey<Biome> STARLIGHT_STRAND_PINK = key("starlight_strand_pink");
    public static final ResourceKey<Biome> POWDERFALL_BLUFFS = key("powderfall_bluffs");

    public static final ResourceKey<Biome> LABYRINTH_IMPOSSIBLE_SKY = key("labyrinth_impossible_sky");
    public static final ResourceKey<Biome> LABYRINTH_WATERWORKS = key("labyrinth_waterworks");
    public static final ResourceKey<Biome> LABYRINTH_LAVA_DEPTHS = key("labyrinth_lava_depths");
    public static final ResourceKey<Biome> LABYRINTH_DREAM_LAND = key("labyrinth_dream_land");
    public static final ResourceKey<Biome> LABYRINTH_TERRARIUM = key("labyrinth_terrarium");
    public static final ResourceKey<Biome> LABYRINTH_PRISMACORE = key("labyrinth_prismacore");

    public static final List<ResourceKey<Biome>> OVERWORLD_ARCHIPELAGO = List.of(
            RAINBOW_FIELDS,
            SLIME_SEA,
            EMBER_VALLEY_BASIN,
            EMBER_VALLEY_VOLCANO,
            STARLIGHT_STRAND_BLUE,
            STARLIGHT_STRAND_PINK,
            POWDERFALL_BLUFFS
    );

    public static final List<ResourceKey<Biome>> LABYRINTH_SUBZONES = List.of(
            LABYRINTH_IMPOSSIBLE_SKY,
            LABYRINTH_WATERWORKS,
            LABYRINTH_LAVA_DEPTHS,
            LABYRINTH_DREAM_LAND,
            LABYRINTH_TERRARIUM,
            LABYRINTH_PRISMACORE
    );

    public static final List<ResourceKey<Biome>> ALL_13 = List.of(
            RAINBOW_FIELDS,
            SLIME_SEA,
            EMBER_VALLEY_BASIN,
            EMBER_VALLEY_VOLCANO,
            STARLIGHT_STRAND_BLUE,
            STARLIGHT_STRAND_PINK,
            POWDERFALL_BLUFFS,
            LABYRINTH_IMPOSSIBLE_SKY,
            LABYRINTH_WATERWORKS,
            LABYRINTH_LAVA_DEPTHS,
            LABYRINTH_DREAM_LAND,
            LABYRINTH_TERRARIUM,
            LABYRINTH_PRISMACORE
    );

    public static final List<ResourceKey<Biome>> ALL = ALL_13;

    private RainbowIslandBiomes() {}

    private static ResourceKey<Biome> key(String path) {
        return ResourceKey.create(Registries.BIOME, McSlimeMod.id(path));
    }
}
