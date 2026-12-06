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
            // 1. Rainbow Fields: sunny temperate rolling hills & flower meadows
            builder.replaceBiome(Biomes.PLAINS, RainbowIslandBiomes.RAINBOW_FIELDS);
            builder.replaceBiome(Biomes.MEADOW, RainbowIslandBiomes.RAINBOW_FIELDS);
            builder.replaceBiome(Biomes.FLOWER_FOREST, RainbowIslandBiomes.RAINBOW_FIELDS);

            // 2. Starlight Strand: lush dual-toned dusk/dawn groves & marshes
            builder.replaceBiome(Biomes.CHERRY_GROVE, RainbowIslandBiomes.STARLIGHT_STRAND);
            builder.replaceBiome(Biomes.BIRCH_FOREST, RainbowIslandBiomes.STARLIGHT_STRAND);
            builder.replaceBiome(Biomes.SWAMP, RainbowIslandBiomes.STARLIGHT_STRAND);

            // 3. Ember Valley: volcanic geothermal canyons & hot badlands
            builder.replaceBiome(Biomes.BADLANDS, RainbowIslandBiomes.EMBER_VALLEY);
            builder.replaceBiome(Biomes.ERODED_BADLANDS, RainbowIslandBiomes.EMBER_VALLEY);
            builder.replaceBiome(Biomes.SAVANNA_PLATEAU, RainbowIslandBiomes.EMBER_VALLEY);

            // 4. Powderfall Bluffs: prehistoric snowy slopes & glacier peaks
            builder.replaceBiome(Biomes.SNOWY_SLOPES, RainbowIslandBiomes.POWDERFALL_BLUFFS);
            builder.replaceBiome(Biomes.FROZEN_PEAKS, RainbowIslandBiomes.POWDERFALL_BLUFFS);
            builder.replaceBiome(Biomes.GROVE, RainbowIslandBiomes.POWDERFALL_BLUFFS);

            // 5. The Grey Labyrinth: ancient stone megastructure peaks & windswept highlands
            builder.replaceBiome(Biomes.WINDSWEPT_GRAVELLY_HILLS, RainbowIslandBiomes.GREY_LABYRINTH);
            builder.replaceBiome(Biomes.STONY_PEAKS, RainbowIslandBiomes.GREY_LABYRINTH);
        });
    }
}
