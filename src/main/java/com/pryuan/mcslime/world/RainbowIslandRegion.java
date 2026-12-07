package com.pryuan.mcslime.world;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import terrablender.api.Region;
import terrablender.api.RegionType;

import java.util.function.Consumer;

/**
 * Biomes O' Plenty-style TerraBlender Overworld Region injecting all 5 Slime Rancher 2
 * Rainbow Island biomes cleanly into compatible Overworld climate bands without overriding vanilla presets.
 */
public class RainbowIslandRegion extends Region {
    public static final int DEFAULT_WEIGHT = 4;

    public RainbowIslandRegion(Identifier name, int weight) {
        super(name, RegionType.OVERWORLD, weight);
    }

    @Override
    public void addBiomes(Registry<Biome> registry, Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> mapper) {
        this.addModifiedVanillaOverworldBiomes(mapper, builder -> {
            // 1. Rainbow Fields (Terralith Blooming Plateau): open sunny rolling hills & meadows
            builder.replaceBiome(Biomes.PLAINS, RainbowIslandBiomes.RAINBOW_FIELDS);
            builder.replaceBiome(Biomes.MEADOW, RainbowIslandBiomes.RAINBOW_FIELDS);
            builder.replaceBiome(Biomes.SUNFLOWER_PLAINS, RainbowIslandBiomes.RAINBOW_FIELDS);

            // 2. Starlight Strand (Terralith Lavender Valley / Moonlight Grove): lush dawn/dusk valleys
            builder.replaceBiome(Biomes.CHERRY_GROVE, RainbowIslandBiomes.STARLIGHT_STRAND);
            builder.replaceBiome(Biomes.FLOWER_FOREST, RainbowIslandBiomes.STARLIGHT_STRAND);

            // 3. Ember Valley (Terralith Yellowstone / Volcanic Peaks): geothermal canyons & volcanic mesas
            builder.replaceBiome(Biomes.BADLANDS, RainbowIslandBiomes.EMBER_VALLEY);
            builder.replaceBiome(Biomes.ERODED_BADLANDS, RainbowIslandBiomes.EMBER_VALLEY);

            // 4. Powderfall Bluffs (Terralith Frozen Cliffs / Glacial Chasm): sheer glacial peaks & snowy slopes
            builder.replaceBiome(Biomes.SNOWY_SLOPES, RainbowIslandBiomes.POWDERFALL_BLUFFS);
            builder.replaceBiome(Biomes.FROZEN_PEAKS, RainbowIslandBiomes.POWDERFALL_BLUFFS);
            builder.replaceBiome(Biomes.JAGGED_PEAKS, RainbowIslandBiomes.POWDERFALL_BLUFFS);

            // 5. The Grey Labyrinth (Terralith Stony Spires): monumental stone ridges & windswept highlands
            builder.replaceBiome(Biomes.STONY_PEAKS, RainbowIslandBiomes.GREY_LABYRINTH);
            builder.replaceBiome(Biomes.WINDSWEPT_GRAVELLY_HILLS, RainbowIslandBiomes.GREY_LABYRINTH);
        });
    }
}
