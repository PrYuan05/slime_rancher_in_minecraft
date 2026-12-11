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

    /**
     * Pure deterministic subzone resolver for chunk coordinates {@code (cx, cz)}: the {@link LabyrinthZone} owning the
     * chunk's centre column (spec section 2 layout: Impossible Sky in the middle, Prisma Core north, Lava Depths east,
     * Waterworks south and south-west, Dream Land west and north-west, Terrarium north-east). {@code blockY} is kept
     * for older callers; the zones are columns.
     */
    public static ResourceKey<Biome> subzoneAtChunk(int cx, int cz, int blockY) {
        return biomeKey(LabyrinthZone.at(cx * 16 + 8, cz * 16 + 8));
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
