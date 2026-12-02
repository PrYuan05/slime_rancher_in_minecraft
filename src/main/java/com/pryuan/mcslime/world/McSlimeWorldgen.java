package com.pryuan.mcslime.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.FruitTreeSaplingBlock;
import com.pryuan.mcslime.block.SlimeCropBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Natural world generation features for wild SR1/SR2 crops and slender 4-5 block fruit trees (MC 26.3 Feature API).
 */
public final class McSlimeWorldgen {
    public static final DeferredRegister<MapCodec<? extends Feature>> FEATURE_TYPES =
            DeferredRegister.create(Registries.FEATURE_TYPE, McSlimeMod.MODID);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<WildCropPatchFeature>> WILD_CROP_PATCH =
            FEATURE_TYPES.register("wild_crop_patch", () -> WildCropPatchFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<WildFruitTreeFeature>> WILD_FRUIT_TREE =
            FEATURE_TYPES.register("wild_fruit_tree", () -> WildFruitTreeFeature.CODEC);

    private static boolean isWildSoil(BlockState below) {
        return below.is(BlockTags.DIRT) || below.is(Blocks.SAND) || below.is(Blocks.RED_SAND);
    }

    /** Places a small natural cluster (2-5 mature plants) of a SlimeCropBlock. */
    public record WildCropPatchFeature(Block block) implements Feature {
        public static final MapCodec<WildCropPatchFeature> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(WildCropPatchFeature::block)
        ).apply(inst, WildCropPatchFeature::new));

        @Override
        public MapCodec<? extends Feature> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!(block instanceof SlimeCropBlock)) {
                return false;
            }
            BlockState mature = block.defaultBlockState().setValue(SlimeCropBlock.AGE, SlimeCropBlock.MAX_AGE);

            int placed = 0;
            for (int i = 0; i < 8 && placed < 5; i++) {
                BlockPos pos = origin.offset(
                        random.nextInt(5) - 2,
                        random.nextInt(3) - 1,
                        random.nextInt(5) - 2);
                if (level.isEmptyBlock(pos) && isWildSoil(level.getBlockState(pos.below()))) {
                    level.setBlock(pos, mature, 2);
                    placed++;
                }
            }
            return placed > 0;
        }
    }

    /** Places a full-grown slender 4-5 block SR fruit tree or bush from its FruitTreeSaplingBlock. */
    public record WildFruitTreeFeature(Block block) implements Feature {
        public static final MapCodec<WildFruitTreeFeature> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(WildFruitTreeFeature::block)
        ).apply(inst, WildFruitTreeFeature::new));

        @Override
        public MapCodec<? extends Feature> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!(block instanceof FruitTreeSaplingBlock sapling)) {
                return false;
            }
            if (!isWildSoil(level.getBlockState(origin.below()))) {
                return false;
            }
            for (int dy = 0; dy <= 5; dy++) {
                if (!level.isEmptyBlock(origin.above(dy))) {
                    return false;
                }
            }
            sapling.growTree(level, origin, random);
            return true;
        }
    }

    private McSlimeWorldgen() {}
}
