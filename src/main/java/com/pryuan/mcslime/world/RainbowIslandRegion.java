package com.pryuan.mcslime.world;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.Climate;
import terrablender.api.ModifiedVanillaOverworldBuilder;
import terrablender.api.Region;
import terrablender.api.RegionType;

import java.util.Set;
import java.util.function.Consumer;

/**
 * TerraBlender Overworld Region for the 5 Slime Rancher 2 Rainbow Island biomes.
 *
 * <p>Biomes do not change terrain shape in modern Minecraft: the noise router decides the height and
 * TerraBlender only picks which biome goes where. Each Rainbow Island biome therefore claims only the
 * climate slots whose natural relief fits its SR2 look (erosion bands, 0 = jagged peaks .. 6 = flat):
 * <ul>
 *   <li>Rainbow Fields / Ember Valley / Powderfall Bluffs: bands 3-6, open land whose mountains are
 *       stacked landmarks (arches, mesa massifs, glacial massifs);</li>
 *   <li>Starlight Strand: bands 2-6, hills and valleys;</li>
 *   <li>Grey Labyrinth: bands 1-6, stone ridges over the underground labyrinth.</li>
 * </ul>
 * Band 0 (jagged peaks), coast, river, ocean, swamp and cave slots always stay vanilla. Extra relief
 * and decoration come from the signature landmarks, which raise their own knolls (see {@link McSlimeWorldgen}).
 */
public class RainbowIslandRegion extends Region {
    public static final int DEFAULT_WEIGHT = 8;

    /** Lower bounds of erosion bands 1, 2 and 3 (band 0, below -0.78, is jagged peaks). */
    private static final long EROSION_1 = Climate.quantizeCoord(-0.78F);
    private static final long EROSION_2 = Climate.quantizeCoord(-0.375F);
    private static final long EROSION_3 = Climate.quantizeCoord(-0.2225F);
    /** Inland starts above the coast band (-0.19..-0.11). */
    private static final long INLAND_MIN = Climate.quantizeCoord(-0.11F);

    /** Vanilla biomes whose slots are never taken over (water, shores, caves, swamps). */
    private static final Set<ResourceKey<Biome>> KEEP_VANILLA = Set.of(
            Biomes.RIVER, Biomes.FROZEN_RIVER, Biomes.BEACH, Biomes.SNOWY_BEACH, Biomes.STONY_SHORE,
            Biomes.MUSHROOM_FIELDS, Biomes.SWAMP, Biomes.MANGROVE_SWAMP,
            Biomes.DRIPSTONE_CAVES, Biomes.LUSH_CAVES, Biomes.DEEP_DARK,
            Biomes.OCEAN, Biomes.DEEP_OCEAN, Biomes.WARM_OCEAN, Biomes.LUKEWARM_OCEAN, Biomes.DEEP_LUKEWARM_OCEAN,
            Biomes.COLD_OCEAN, Biomes.DEEP_COLD_OCEAN, Biomes.FROZEN_OCEAN, Biomes.DEEP_FROZEN_OCEAN
    );

    public RainbowIslandRegion(Identifier name, int weight) {
        super(name, RegionType.OVERWORLD, weight);
    }

    @Override
    public void addBiomes(Registry<Biome> registry, Consumer<Pair<Climate.ParameterPoint, ResourceKey<Biome>>> mapper) {
        for (Pair<Climate.ParameterPoint, ResourceKey<Biome>> entry : new ModifiedVanillaOverworldBuilder().build()) {
            ResourceKey<Biome> flat = pickFlatBiome(entry.getFirst(), entry.getSecond());
            this.addBiome(mapper, entry.getFirst(), flat != null ? flat : entry.getSecond());
        }
    }

    /** Returns the Rainbow Island biome for a low-relief inland slot, or null to keep the vanilla biome. */
    static ResourceKey<Biome> pickFlatBiome(Climate.ParameterPoint point, ResourceKey<Biome> vanilla) {
        if (KEEP_VANILLA.contains(vanilla)) return null;
        if (point.continentalness().min() < INLAND_MIN) return null;
        ResourceKey<Biome> biome = biomeForClimate(mid(point.temperature()), mid(point.humidity()));
        return point.erosion().min() >= minErosion(biome) ? biome : null;
    }

    private static ResourceKey<Biome> biomeForClimate(float t, float h) {
        if (t < -0.30F) return RainbowIslandBiomes.POWDERFALL_BLUFFS;
        if (t < 0.2F) {
            if (h < 0.0F) return RainbowIslandBiomes.RAINBOW_FIELDS;
            return h < 0.35F ? RainbowIslandBiomes.STARLIGHT_STRAND_BLUE : RainbowIslandBiomes.STARLIGHT_STRAND_PINK;
        }
        if (t < 0.55F) {
            if (h < -0.1F) return RainbowIslandBiomes.EMBER_VALLEY_BASIN;
            if (h < 0.3F) return RainbowIslandBiomes.RAINBOW_FIELDS;
            return h < 0.55F ? RainbowIslandBiomes.STARLIGHT_STRAND_BLUE : RainbowIslandBiomes.STARLIGHT_STRAND_PINK;
        }
        return t > 0.72F ? RainbowIslandBiomes.EMBER_VALLEY_VOLCANO : RainbowIslandBiomes.EMBER_VALLEY_BASIN;
    }

    /** How rugged a slot each biome may take: lower erosion = steeper terrain. */
    private static long minErosion(ResourceKey<Biome> biome) {
        if (biome == RainbowIslandBiomes.STARLIGHT_STRAND_BLUE
                || biome == RainbowIslandBiomes.STARLIGHT_STRAND_PINK
                || biome == RainbowIslandBiomes.EMBER_VALLEY_VOLCANO) {
            return EROSION_2;
        }
        return EROSION_3;
    }

    private static float mid(Climate.Parameter p) {
        return (Climate.unquantizeCoord(p.min()) + Climate.unquantizeCoord(p.max())) * 0.5F;
    }
}
