package com.pryuan.mcslime.world;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

import java.util.List;

/**
 * Canonical ResourceKeys for the 5 Rainbow Island biomes injected into the Overworld via TerraBlender.
 */
public final class RainbowIslandBiomes {
    public static final ResourceKey<Biome> RAINBOW_FIELDS = key("rainbow_fields");
    public static final ResourceKey<Biome> STARLIGHT_STRAND = key("starlight_strand");
    public static final ResourceKey<Biome> EMBER_VALLEY = key("ember_valley");
    public static final ResourceKey<Biome> POWDERFALL_BLUFFS = key("powderfall_bluffs");
    public static final ResourceKey<Biome> GREY_LABYRINTH = key("grey_labyrinth");

    public static final List<ResourceKey<Biome>> ALL = List.of(
            RAINBOW_FIELDS, STARLIGHT_STRAND, EMBER_VALLEY, POWDERFALL_BLUFFS, GREY_LABYRINTH
    );

    private RainbowIslandBiomes() {}

    private static ResourceKey<Biome> key(String path) {
        return ResourceKey.create(Registries.BIOME, McSlimeMod.id(path));
    }
}
