package com.pryuan.mcslime.world.labyrinth;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.world.RainbowIslandBiomes;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeResolver;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

import java.util.stream.Stream;

/**
 * Deterministic 6-subzone {@link BiomeSource} for the standalone {@code mcslime:grey_labyrinth}
 * dimension matching Table B chunk bounds.
 */
public final class LabyrinthBiomeSource extends BiomeSource {
    public static final MapCodec<LabyrinthBiomeSource> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
            Biome.CODEC.fieldOf("impossible_sky").forGetter(s -> s.impossibleSky),
            Biome.CODEC.fieldOf("waterworks").forGetter(s -> s.waterworks),
            Biome.CODEC.fieldOf("lava_depths").forGetter(s -> s.lavaDepths),
            Biome.CODEC.fieldOf("dream_land").forGetter(s -> s.dreamLand),
            Biome.CODEC.fieldOf("terrarium").forGetter(s -> s.terrarium),
            Biome.CODEC.fieldOf("prismacore").forGetter(s -> s.prismacore)
    ).apply(inst, LabyrinthBiomeSource::new));

    private final Holder<Biome> impossibleSky;
    private final Holder<Biome> waterworks;
    private final Holder<Biome> lavaDepths;
    private final Holder<Biome> dreamLand;
    private final Holder<Biome> terrarium;
    private final Holder<Biome> prismacore;

    public LabyrinthBiomeSource(Holder<Biome> impossibleSky, Holder<Biome> waterworks, Holder<Biome> lavaDepths,
                                Holder<Biome> dreamLand, Holder<Biome> terrarium, Holder<Biome> prismacore) {
        this.impossibleSky = impossibleSky;
        this.waterworks = waterworks;
        this.lavaDepths = lavaDepths;
        this.dreamLand = dreamLand;
        this.terrarium = terrarium;
        this.prismacore = prismacore;
    }

    /**
     * Pure deterministic subzone resolver for chunk coordinates {@code (cx, cz)} and block {@code y}.
     * All 6 regions are mutually exclusive and cover the entire labyrinth footprint.
     */
    public static ResourceKey<Biome> subzoneAtChunk(int cx, int cz, int blockY) {
        if (cx >= -5 && cx <= 5 && cz >= -5 && cz <= 5 && blockY < 92) {
            return RainbowIslandBiomes.LABYRINTH_PRISMACORE;
        }
        if (cx >= -12 && cx <= 12 && cz >= -12 && cz <= 12) {
            return RainbowIslandBiomes.LABYRINTH_IMPOSSIBLE_SKY;
        }
        if (cx >= -10 && cx <= 10 && cz >= 13 && cz <= 32) {
            return RainbowIslandBiomes.LABYRINTH_WATERWORKS;
        }
        if (cx >= -32 && cx <= -13 && cz >= -10 && cz <= 10) {
            return RainbowIslandBiomes.LABYRINTH_LAVA_DEPTHS;
        }
        if (cx >= 13 && cx <= 32 && cz >= -10 && cz <= 10) {
            return RainbowIslandBiomes.LABYRINTH_DREAM_LAND;
        }
        if (cx >= -10 && cx <= 10 && cz >= -32 && cz <= -13) {
            return RainbowIslandBiomes.LABYRINTH_TERRARIUM;
        }
        return RainbowIslandBiomes.LABYRINTH_IMPOSSIBLE_SKY;
    }

    @Override
    protected MapCodec<? extends BiomeSource> codec() {
        return CODEC;
    }

    @Override
    protected Stream<Holder<Biome>> collectPossibleBiomes() {
        return Stream.of(impossibleSky, waterworks, lavaDepths, dreamLand, terrarium, prismacore);
    }

    @Override
    public BiomeResolver createResolver(Climate.Sampler sampler) {
        return (quartX, quartY, quartZ) -> {
            int cx = quartX >> 2;
            int cz = quartZ >> 2;
            int by = quartY << 2;
            ResourceKey<Biome> key = subzoneAtChunk(cx, cz, by);
            if (key.equals(RainbowIslandBiomes.LABYRINTH_PRISMACORE)) return prismacore;
            if (key.equals(RainbowIslandBiomes.LABYRINTH_WATERWORKS)) return waterworks;
            if (key.equals(RainbowIslandBiomes.LABYRINTH_LAVA_DEPTHS)) return lavaDepths;
            if (key.equals(RainbowIslandBiomes.LABYRINTH_DREAM_LAND)) return dreamLand;
            if (key.equals(RainbowIslandBiomes.LABYRINTH_TERRARIUM)) return terrarium;
            return impossibleSky;
        };
    }
}
