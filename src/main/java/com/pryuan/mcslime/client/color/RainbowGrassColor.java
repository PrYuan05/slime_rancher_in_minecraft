package com.pryuan.mcslime.client.color;

import java.util.Set;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Rainbow Fields grass tint (SR2 look, aligned with the official environment art): a smooth, wavy rainbow grass sea.
 * Broad bands cycle mint -> cream gold -> cherry pink and back, one full cycle every ~50 blocks along a gently warped
 * diagonal (each colour band 15-20 blocks across), and cover 65-75 % of the ground; the rest stays the meadow's
 * teal so the colour washes read as waves rather than paint. Every channel changes by at most ~10 per block.
 * Samples world (x, z) only, so neighbouring blocks, short grass and both halves of tall grass always match.
 */
public final class RainbowGrassColor {
    public static final int DEFAULT_RGB = 0x3AA898;
    public static final int DEFAULT_ARGB = 0xFF000000 | DEFAULT_RGB;

    /** Teal base drift, dark to light. */
    private static final int TEAL_DARK = 0x2E9A8E, TEAL_LIGHT = 0x4DB8A4;
    /** The rainbow cycle, in order: mint, cream gold, cherry pink (then back to mint). */
    private static final int[] WASHES = {
            0x86DDB8, // mint
            0xF1D48C, // cream gold
            0xF2A2C4  // cherry pink
    };
    /** At full strength a wash still keeps 15 % of the teal underneath. */
    private static final double WASH_STRENGTH = 0.85;
    /** Blocks per full mint -> gold -> pink cycle. */
    private static final double PERIOD = 50.0;

    private static final double PRIMARY_SCALE = 1.0 / 44.0;
    private static final double SECONDARY_SCALE = 1.0 / 24.0;

    private RainbowGrassColor() {}

    /**
     * In the Grey Labyrinth the rainbow grass is each zone's own lawn, not the Rainbow Fields' rainbow wash: it takes
     * the zone's biome grass colour (teal in the Impossible Sky), as do its GPU blades (GrassBladeRenderer).
     */
    static boolean inLabyrinth() {
        var level = net.minecraft.client.Minecraft.getInstance().level;
        return level != null && level.dimension() == com.pryuan.mcslime.dimension.LabyrinthDimension.LEVEL;
    }

    /**
     * Samples a smooth, deterministic, fully opaque ARGB color at world block (x, z).
     */
    public static int sampleColor(int x, int z) {
        double n1 = valueNoise2D(x * PRIMARY_SCALE, z * PRIMARY_SCALE, 1013904223L);
        double n2 = valueNoise2D(x * SECONDARY_SCALE + 17.3, z * SECONDARY_SCALE - 9.7, 1664525L);
        int teal = mix(TEAL_DARK, TEAL_LIGHT, Mth.clamp(n1 * 0.72 + n2 * 0.28, 0.0, 1.0));
        return 0xFF000000 | mix(teal, washColor(x, z), washWeight(x, z) * WASH_STRENGTH);
    }

    /** 0 = plain teal, 1 = full rainbow wash. Above 0.5 on 65-75 % of the ground. */
    public static double washWeight(int x, int z) {
        return smoothstep(0.17, 0.49, valueNoise2D(x / 150.0 + 5.1, z / 150.0 - 3.3, 40692L));
    }

    /** The rainbow colour at (x, z): mint -> cream gold -> cherry pink, blended smoothly across each band edge. */
    private static int washColor(int x, int z) {
        double p = wavePhase(x, z) * WASHES.length;
        int i = (int) Math.floor(p);
        double f = p - i;   // linear: the softest edge between two bands
        return mix(WASHES[Math.floorMod(i, WASHES.length)], WASHES[Math.floorMod(i + 1, WASHES.length)], f);
    }

    private static double wavePhase(int x, int z) {
        double warp = valueNoise2D(x / 110.0, z / 110.0, 22695477L) * 0.8 + valueNoise2D(x / 28.0, z / 28.0, 69069L) * 0.2;
        return (x * 0.6 + z * 0.8) / PERIOD + 0.6 * warp;
    }

    private static double smoothstep(double a, double b, double t) {
        double k = Mth.clamp((t - a) / (b - a), 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }

    private static int mix(int c0, int c1, double t) {
        int r = (int) Math.round(Mth.lerp(t, (c0 >> 16) & 0xFF, (c1 >> 16) & 0xFF));
        int g = (int) Math.round(Mth.lerp(t, (c0 >> 8) & 0xFF, (c1 >> 8) & 0xFF));
        int b = (int) Math.round(Mth.lerp(t, c0 & 0xFF, c1 & 0xFF));
        return ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
    }

    public static BlockTintSource grassBlockTintSource() {
        return new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return DEFAULT_ARGB;
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                if (inLabyrinth()) return 0xFF000000 | net.minecraft.client.renderer.BiomeColors.getAverageGrassColor(level, pos);
                return sampleColor(pos.getX(), pos.getZ());
            }

            @Override
            public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                return -1;
            }
        };
    }

    public static BlockTintSource shortGrassTintSource() {
        return new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return DEFAULT_ARGB;
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                if (inLabyrinth()) return 0xFF000000 | net.minecraft.client.renderer.BiomeColors.getAverageGrassColor(level, pos);
                return sampleColor(pos.getX(), pos.getZ());
            }

            @Override
            public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                return sampleColor(pos.getX(), pos.getZ());
            }
        };
    }

    public static BlockTintSource tallGrassTintSource() {
        return new BlockTintSource() {
            @Override
            public int color(BlockState state) {
                return DEFAULT_ARGB;
            }

            @Override
            public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                BlockPos samplePos = state.hasProperty(DoublePlantBlock.HALF)
                        && state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER
                        ? pos.below() : pos;
                if (inLabyrinth()) return 0xFF000000 | net.minecraft.client.renderer.BiomeColors.getAverageGrassColor(level, samplePos);
                return sampleColor(samplePos.getX(), samplePos.getZ());
            }

            @Override
            public int colorAsTerrainParticle(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                return colorInWorld(state, level, pos);
            }

            @Override
            public Set<Property<?>> relevantProperties() {
                return Set.of(DoublePlantBlock.HALF);
            }
        };
    }

    private static double valueNoise2D(double x, double z, long seed) {
        int xi = (int) Math.floor(x);
        int zi = (int) Math.floor(z);
        double xf = quintic(x - xi);
        double zf = quintic(z - zi);

        double v00 = hash01(xi, zi, seed);
        double v10 = hash01(xi + 1, zi, seed);
        double v01 = hash01(xi, zi + 1, seed);
        double v11 = hash01(xi + 1, zi + 1, seed);

        double x0 = Mth.lerp(xf, v00, v10);
        double x1 = Mth.lerp(xf, v01, v11);
        return Mth.lerp(zf, x0, x1);
    }

    private static double quintic(double t) {
        return t * t * t * (t * (t * 6.0 - 15.0) + 10.0);
    }

    private static double hash01(int x, int z, long seed) {
        long h = seed ^ (x * 0x9E3779B97F4A7C15L) ^ (z * 0xBF58476D1CE4E5B9L);
        h = (h ^ (h >>> 30)) * 0xBF58476D1CE4E5B9L;
        h = (h ^ (h >>> 27)) * 0x94D049BB133111EBL;
        h = h ^ (h >>> 31);
        return ((h >>> 11) & 0x1FFFFFL) / (double) 0x200000L;
    }
}
