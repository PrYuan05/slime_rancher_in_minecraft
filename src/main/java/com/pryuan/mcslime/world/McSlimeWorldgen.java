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

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<RainbowCalciteArchFeature>> RAINBOW_CALCITE_ARCH =
            FEATURE_TYPES.register("rainbow_calcite_arch", () -> RainbowCalciteArchFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<StarlightCrystalSpireFeature>> STARLIGHT_CRYSTAL_SPIRE =
            FEATURE_TYPES.register("starlight_crystal_spire", () -> StarlightCrystalSpireFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<GeothermalPoolFeature>> GEOTHERMAL_POOL =
            FEATURE_TYPES.register("geothermal_pool", () -> GeothermalPoolFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<GlacialIceSpireFeature>> GLACIAL_ICE_SPIRE =
            FEATURE_TYPES.register("glacial_ice_spire", () -> GlacialIceSpireFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<LabyrinthMonolithFeature>> LABYRINTH_MONOLITH =
            FEATURE_TYPES.register("labyrinth_monolith", () -> LabyrinthMonolithFeature.CODEC);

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

    private static boolean hasSolidGround(WorldGenLevel level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.getFluidState().isEmpty() && below.isSolidRender();
    }

    private static void anchorColumn(WorldGenLevel level, BlockPos base, BlockState fill, int maxDepth) {
        for (int dy = 1; dy <= maxDepth; dy++) {
            BlockPos p = base.below(dy);
            BlockState st = level.getBlockState(p);
            if (st.isSolidRender() && st.getFluidState().isEmpty()) {
                break;
            }
            level.setBlock(p, fill, 2);
        }
    }

    /** 1. Rainbow Fields: coastal white calcite sea-arch topped with meadow grass & pastel flowers. */
    public record RainbowCalciteArchFeature() implements Feature {
        public static final MapCodec<RainbowCalciteArchFeature> CODEC = MapCodec.unit(RainbowCalciteArchFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) {
                return false;
            }
            boolean xAxis = random.nextBoolean();
            int halfSpan = 3 + random.nextInt(2); // 7..9 blocks wide
            int archHeight = 4 + random.nextInt(2); // 4..5 blocks tall
            BlockState calcite = Blocks.CALCITE.defaultBlockState();
            BlockState diorite = Blocks.DIORITE.defaultBlockState();
            BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
            Block[] flowers = {Blocks.PINK_TULIP, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.DANDELION};

            for (int t = -halfSpan; t <= halfSpan; t++) {
                double norm = (double) t / halfSpan;
                int yArc = (int) Math.round(archHeight * (1.0 - norm * norm));
                int thickness = Math.abs(t) >= halfSpan - 1 ? 2 : 1;
                for (int w = -1; w <= 1; w++) {
                    if (Math.abs(w) == 1 && Math.abs(t) < halfSpan - 1 && random.nextInt(3) != 0) {
                        continue;
                    }
                    int dx = xAxis ? t : w;
                    int dz = xAxis ? w : t;
                    if (Math.abs(t) >= halfSpan - 1) {
                        for (int y = 0; y <= yArc; y++) {
                            BlockPos p = origin.offset(dx, y, dz);
                            level.setBlock(p, (y == 0 ? diorite : calcite), 2);
                        }
                        anchorColumn(level, origin.offset(dx, 0, dz), diorite, 4);
                    } else {
                        for (int y = Math.max(1, yArc - thickness + 1); y <= yArc; y++) {
                            level.setBlock(origin.offset(dx, y, dz), calcite, 2);
                        }
                    }
                    BlockPos crest = origin.offset(dx, yArc + 1, dz);
                    if (isReplaceableAir(level, crest)) {
                        level.setBlock(crest, grass, 2);
                        if (random.nextInt(3) == 0 && isReplaceableAir(level, crest.above())) {
                            level.setBlock(crest.above(), flowers[random.nextInt(flowers.length)].defaultBlockState(), 2);
                        }
                    }
                }
            }
            return true;
        }
    }

    /** 2. Starlight Strand: slanted amethyst crystal spires rising from a calcite/moss plinth. */
    public record StarlightCrystalSpireFeature() implements Feature {
        public static final MapCodec<StarlightCrystalSpireFeature> CODEC = MapCodec.unit(StarlightCrystalSpireFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) {
                return false;
            }
            BlockState calcite = Blocks.CALCITE.defaultBlockState();
            BlockState amethyst = Blocks.AMETHYST_BLOCK.defaultBlockState();
            BlockState cluster = Blocks.AMETHYST_CLUSTER.defaultBlockState();

            // Small organic calcite plinth
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) <= 2) {
                        BlockPos base = origin.offset(dx, 0, dz);
                        level.setBlock(base, calcite, 2);
                        anchorColumn(level, base, calcite, 3);
                    }
                }
            }
            // 2-3 slanted spires
            int count = 2 + random.nextInt(2);
            for (int s = 0; s < count; s++) {
                int height = (s == 0) ? (5 + random.nextInt(3)) : (3 + random.nextInt(2));
                int leanX = random.nextInt(3) - 1;
                int leanZ = random.nextInt(3) - 1;
                int sx = (s == 0) ? 0 : (random.nextInt(3) - 1);
                int sz = (s == 0) ? 0 : (random.nextInt(3) - 1);
                BlockPos top = origin;
                for (int y = 0; y < height; y++) {
                    int ox = sx + (y * leanX) / 3;
                    int oz = sz + (y * leanZ) / 3;
                    BlockPos p = origin.offset(ox, y, oz);
                    level.setBlock(p, (y == 0 ? calcite : amethyst), 2);
                    top = p;
                }
                if (isReplaceableAir(level, top.above())) {
                    level.setBlock(top.above(), cluster, 2);
                }
            }
            return true;
        }
    }

    /** 3. Ember Valley: Terralith Yellowstone-style stepped geothermal hot-spring pool with calcite/yellow terracotta rim. */
    public record GeothermalPoolFeature() implements Feature {
        public static final MapCodec<GeothermalPoolFeature> CODEC = MapCodec.unit(GeothermalPoolFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || origin.getY() < 68) {
                return false;
            }
            // Verify reasonably flat ground so pools don't float awkwardly off sheer cliffs
            for (int dx = -2; dx <= 2; dx += 2) {
                for (int dz = -2; dz <= 2; dz += 2) {
                    if (!level.getBlockState(origin.offset(dx, -1, dz)).isSolidRender()) {
                        return false;
                    }
                }
            }
            int radius = 3;
            BlockState calcite = Blocks.CALCITE.defaultBlockState();
            BlockState yellowTerra = Blocks.DYED_TERRACOTTA.yellow().defaultBlockState();
            BlockState water = Blocks.WATER.defaultBlockState();
            BlockState magma = Blocks.MAGMA_BLOCK.defaultBlockState();

            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double dist = Math.hypot(dx, dz);
                    if (dist > radius + 0.4) {
                        continue;
                    }
                    BlockPos rimPos = origin.offset(dx, 0, dz);
                    if (dist >= radius - 0.85) {
                        BlockState rim = (random.nextInt(3) == 0) ? yellowTerra : calcite;
                        level.setBlock(rimPos, rim, 2);
                        anchorColumn(level, rimPos, calcite, 3);
                        if (isReplaceableAir(level, rimPos.above())) {
                            level.setBlock(rimPos.above(), Blocks.AIR.defaultBlockState(), 2);
                        }
                    } else {
                        level.setBlock(rimPos, water, 2);
                        level.setBlock(rimPos.below(), (dist < 1.1 ? magma : yellowTerra), 2);
                        if (isReplaceableAir(level, rimPos.above())) {
                            level.setBlock(rimPos.above(), Blocks.AIR.defaultBlockState(), 2);
                        }
                    }
                }
            }
            return true;
        }
    }

    /** 4. Powderfall Bluffs: Terralith Frozen Cliffs-style slanted blue/packed ice glacier spike. */
    public record GlacialIceSpireFeature() implements Feature {
        public static final MapCodec<GlacialIceSpireFeature> CODEC = MapCodec.unit(GlacialIceSpireFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) {
                return false;
            }
            int height = 6 + random.nextInt(5); // 6..10 blocks tall
            int leanX = random.nextBoolean() ? 1 : -1;
            int leanZ = random.nextInt(3) - 1;
            BlockState packedIce = Blocks.PACKED_ICE.defaultBlockState();
            BlockState blueIce = Blocks.BLUE_ICE.defaultBlockState();

            for (int y = 0; y < height; y++) {
                int ox = (y * leanX) / 3;
                int oz = (y * leanZ) / 3;
                int radius = (y < height / 3) ? 1 : 0;
                BlockState ice = (y >= height * 2 / 3) ? blueIce : packedIce;
                for (int dx = -radius; dx <= radius; dx++) {
                    for (int dz = -radius; dz <= radius; dz++) {
                        if (Math.abs(dx) + Math.abs(dz) <= 1) {
                            BlockPos p = origin.offset(ox + dx, y, oz + dz);
                            level.setBlock(p, ice, 2);
                            if (y == 0) {
                                anchorColumn(level, p, packedIce, 4);
                            }
                        }
                    }
                }
            }
            return true;
        }
    }

    /** 5. The Grey Labyrinth: monumental ancient tuff-brick broken colonnade / obelisk ruin. */
    public record LabyrinthMonolithFeature() implements Feature {
        public static final MapCodec<LabyrinthMonolithFeature> CODEC = MapCodec.unit(LabyrinthMonolithFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() {
            return CODEC;
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) {
                return false;
            }
            boolean xAxis = random.nextBoolean();
            int h1 = 6 + random.nextInt(4);
            int h2 = 4 + random.nextInt(4);
            BlockState bricks = Blocks.TUFF_BRICKS.defaultBlockState();
            BlockState polished = Blocks.POLISHED_TUFF.defaultBlockState();
            BlockState chiseled = Blocks.CHISELED_TUFF.defaultBlockState();
            BlockState prismAccent = Blocks.GILDED_BLACKSTONE.defaultBlockState();

            // Two monumental pillars separated by 4 blocks
            for (int side : new int[]{-2, 2}) {
                int h = (side < 0) ? h1 : h2;
                int px = xAxis ? side : 0;
                int pz = xAxis ? 0 : side;
                BlockPos base = origin.offset(px, 0, pz);
                anchorColumn(level, base, bricks, 4);
                for (int y = 0; y < h; y++) {
                    BlockState st = (y == 0) ? polished : (y == h - 1 ? chiseled : bricks);
                    level.setBlock(base.above(y), st, 2);
                }
                if (side < 0) {
                    level.setBlock(base.above(h), prismAccent, 2);
                }
            }
            // Broken lintel bridge if both pillars are tall enough
            if (Math.min(h1, h2) >= 5 && random.nextBoolean()) {
                int lintelY = Math.min(h1, h2) - 1;
                for (int step = -1; step <= 1; step++) {
                    int lx = xAxis ? step : 0;
                    int lz = xAxis ? 0 : step;
                    BlockState st = (step == 0) ? Blocks.SEA_LANTERN.defaultBlockState() : polished;
                    level.setBlock(origin.offset(lx, lintelY, lz), st, 2);
                }
            }
            return true;
        }
    }

    private McSlimeWorldgen() {}
}
