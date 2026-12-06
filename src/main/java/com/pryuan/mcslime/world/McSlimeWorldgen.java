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

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<ResourceNodePatchFeature>> RESOURCE_NODE_PATCH =
            FEATURE_TYPES.register("resource_node_patch", () -> ResourceNodePatchFeature.CODEC);

    private static boolean isWildSoil(BlockState below) {
        return below.is(Blocks.GRASS_BLOCK) || below.is(Blocks.DIRT) || below.is(Blocks.PODZOL)
                || below.is(Blocks.COARSE_DIRT) || below.is(Blocks.ROOTED_DIRT) || below.is(Blocks.MOSS_BLOCK)
                || below.is(BlockTags.DIRT) || below.is(Blocks.SAND) || below.is(Blocks.RED_SAND);
    }

    private static boolean isReplaceableAir(WorldGenLevel level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        return st.getFluidState().isEmpty() && (st.isAir() || st.canBeReplaced());
    }

    /** Places a small natural cluster (3-6 mature plants) of a SlimeCropBlock. */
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
            for (int i = 0; i < 20 && placed < 8; i++) {
                BlockPos base = origin.offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
                for (int dy = 2; dy >= -2; dy--) {
                    BlockPos pos = base.above(dy);
                    if (isReplaceableAir(level, pos) && isWildSoil(level.getBlockState(pos.below()))) {
                        level.setBlock(pos, mature, 2);
                        placed++;
                        break;
                    }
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
            BlockPos spot = null;
            for (int dy = 2; dy >= -2; dy--) {
                BlockPos p = origin.above(dy);
                if (isReplaceableAir(level, p) && isWildSoil(level.getBlockState(p.below()))) {
                    spot = p;
                    break;
                }
            }
            if (spot == null) {
                return false;
            }
            for (int dy = 0; dy <= 5; dy++) {
                if (!isReplaceableAir(level, spot.above(dy))) {
                    return false;
                }
            }
            sapling.growTree(level, spot, random);
            return true;
        }
    }

    /** Places 1-2 natural charged SR2 ResourceNodeBlocks on solid non-fluid terrain. */
    public record ResourceNodePatchFeature(Block block) implements Feature {
        public static final MapCodec<ResourceNodePatchFeature> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(ResourceNodePatchFeature::block)
        ).apply(inst, ResourceNodePatchFeature::new));

        @Override
        public MapCodec<? extends Feature> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!(block instanceof com.pryuan.mcslime.block.ResourceNodeBlock)) {
                return false;
            }
            BlockState state = block.defaultBlockState().setValue(com.pryuan.mcslime.block.ResourceNodeBlock.CHARGED, true);
            int target = 1 + (random.nextInt(3) == 0 ? 1 : 0);
            int placed = 0;
            for (int i = 0; i < 10 && placed < target; i++) {
                BlockPos base = (i == 0) ? origin : origin.offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
                for (int dy = 2; dy >= -2; dy--) {
                    BlockPos pos = base.above(dy);
                    BlockState below = level.getBlockState(pos.below());
                    if (isReplaceableAir(level, pos)
                            && below.getFluidState().isEmpty()
                            && below.isSolidRender()) {
                        level.setBlock(pos, state, 2);
                        placed++;
                        break;
                    }
                }
            }
            return placed > 0;
        }
    }

    private McSlimeWorldgen() {}
}
