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
 * dimension, one biome per {@link LabyrinthZone}.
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

    /** The biome in the middle of chunk {@code (cx, cz)} at this height: the zones lie over one another ({@link LabyrinthZones}). */
    public static ResourceKey<Biome> subzoneAtChunk(int cx, int cz, int blockY) {
        return biomeKey(LabyrinthZones.at(cx * 16 + 8, blockY, cz * 16 + 8));
    }

    public static ResourceKey<Biome> biomeKey(LabyrinthZone zone) {
        return switch (zone) {
            case SKY -> RainbowIslandBiomes.LABYRINTH_IMPOSSIBLE_SKY;
            case CORE -> RainbowIslandBiomes.LABYRINTH_PRISMACORE;
            case LAVA -> RainbowIslandBiomes.LABYRINTH_LAVA_DEPTHS;
            case WATER -> RainbowIslandBiomes.LABYRINTH_WATERWORKS;
            case DREAM -> RainbowIslandBiomes.LABYRINTH_DREAM_LAND;
            case TERRARIUM -> RainbowIslandBiomes.LABYRINTH_TERRARIUM;
        };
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
        return (quartX, quartY, quartZ) -> switch (LabyrinthZones.atQuart(quartX, quartY, quartZ)) {
            case SKY -> impossibleSky;
            case CORE -> prismacore;
            case LAVA -> lavaDepths;
            case WATER -> waterworks;
            case DREAM -> dreamLand;
            case TERRARIUM -> terrarium;
        };
    }
}
