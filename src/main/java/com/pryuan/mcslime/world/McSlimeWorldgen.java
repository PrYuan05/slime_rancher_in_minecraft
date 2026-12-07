package com.pryuan.mcslime.world;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.FruitTreeSaplingBlock;
import com.pryuan.mcslime.block.SlimeCropBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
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
 * Natural world generation features for wild SR1/SR2 crops, slender fruit trees, resource nodes,
 * and multi-variant SR2 artwork-faithful signature landmarks across Rainbow Island (MC 26.3 Feature API).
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

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<RainbowGroveFeature>> RAINBOW_GROVE =
            FEATURE_TYPES.register("rainbow_grove", () -> RainbowGroveFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<StarlightCrystalSpireFeature>> STARLIGHT_CRYSTAL_SPIRE =
            FEATURE_TYPES.register("starlight_crystal_spire", () -> StarlightCrystalSpireFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<StarlightGreatTreeFeature>> STARLIGHT_GREAT_TREE =
            FEATURE_TYPES.register("starlight_great_tree", () -> StarlightGreatTreeFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<StarlightZoneTreeFeature>> STARLIGHT_ZONE_TREE =
            FEATURE_TYPES.register("starlight_zone_tree", () -> StarlightZoneTreeFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<GeothermalPoolFeature>> GEOTHERMAL_POOL =
            FEATURE_TYPES.register("geothermal_pool", () -> GeothermalPoolFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<EmberBoulderStackFeature>> EMBER_BOULDER_STACK =
            FEATURE_TYPES.register("ember_boulder_stack", () -> EmberBoulderStackFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<GlacialIceSpireFeature>> GLACIAL_ICE_SPIRE =
            FEATURE_TYPES.register("glacial_ice_spire", () -> GlacialIceSpireFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<FrozenCubeBoulderFeature>> FROZEN_CUBE_BOULDER =
            FEATURE_TYPES.register("frozen_cube_boulder", () -> FrozenCubeBoulderFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<LabyrinthMonolithFeature>> LABYRINTH_MONOLITH =
            FEATURE_TYPES.register("labyrinth_monolith", () -> LabyrinthMonolithFeature.CODEC);

    private static boolean isWildSoil(BlockState below) {
        return below.is(Blocks.GRASS_BLOCK) || below.is(Blocks.DIRT) || below.is(Blocks.PODZOL)
                || below.is(Blocks.COARSE_DIRT) || below.is(Blocks.ROOTED_DIRT) || below.is(Blocks.MOSS_BLOCK)
                || below.is(BlockTags.DIRT) || below.is(Blocks.SAND) || below.is(Blocks.RED_SAND)
                || below.is(McSlimeBlocks.STARLIGHT_PINK_GRASS.get())
                || below.is(McSlimeBlocks.STARLIGHT_BLUE_GRASS.get())
                || below.is(McSlimeBlocks.EMBER_GRASS.get())
                || below.is(McSlimeBlocks.FROZEN_STONE.get());
    }

    private static boolean isReplaceableAir(WorldGenLevel level, BlockPos pos) {
        BlockState st = level.getBlockState(pos);
        return st.getFluidState().isEmpty() && (st.isAir() || st.canBeReplaced());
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

    /** Places a small natural cluster (3-6 mature plants) of a SlimeCropBlock. */
    public record WildCropPatchFeature(Block block) implements Feature {
        public static final MapCodec<WildCropPatchFeature> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(WildCropPatchFeature::block)
        ).apply(inst, WildCropPatchFeature::new));

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!(block instanceof SlimeCropBlock)) return false;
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
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!(block instanceof FruitTreeSaplingBlock sapling)) return false;
            BlockPos spot = null;
            for (int dy = 2; dy >= -2; dy--) {
                BlockPos p = origin.above(dy);
                if (isReplaceableAir(level, p) && isWildSoil(level.getBlockState(p.below()))) {
                    spot = p;
                    break;
                }
            }
            if (spot == null) return false;
            for (int dy = 0; dy <= 5; dy++) {
                if (!isReplaceableAir(level, spot.above(dy))) return false;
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
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!(block instanceof com.pryuan.mcslime.block.ResourceNodeBlock)) return false;
            BlockState state = block.defaultBlockState().setValue(com.pryuan.mcslime.block.ResourceNodeBlock.CHARGED, true);
            int target = 1 + (random.nextInt(3) == 0 ? 1 : 0);
            int placed = 0;
            for (int i = 0; i < 10 && placed < target; i++) {
                BlockPos base = (i == 0) ? origin : origin.offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
                for (int dy = 2; dy >= -2; dy--) {
                    BlockPos pos = base.above(dy);
                    BlockState below = level.getBlockState(pos.below());
                    if (isReplaceableAir(level, pos) && below.getFluidState().isEmpty() && below.isSolidRender()) {
                        level.setBlock(pos, state, 2);
                        placed++;
                        break;
                    }
                }
            }
            return placed > 0;
        }
    }

    /**
     * 1A. Rainbow Fields: 3 distinct mountain-scale Smooth Quartz + Calcite arch variants:
     * - Variant 0: Grand Symmetric Sea-Arch (17-21 wide, 12-16 tall)
     * - Variant 1: Twin-Span Double Arch (center pier creating two parallel arches)
     * - Variant 2: Sweeping Asymmetric Cliff-Bridge (dramatic tilted coastal span)
     */
    public record RainbowCalciteArchFeature() implements Feature {
        public static final MapCodec<RainbowCalciteArchFeature> CODEC = MapCodec.unit(RainbowCalciteArchFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) return false;
            boolean xAxis = random.nextBoolean();
            int variant = random.nextInt(3);
            int halfSpan = (variant == 1) ? (10 + random.nextInt(2)) : (8 + random.nextInt(3));
            int archHeight = (variant == 2) ? (14 + random.nextInt(4)) : (11 + random.nextInt(5));
            BlockState smoothQuartz = Blocks.SMOOTH_QUARTZ.defaultBlockState();
            BlockState calcite = Blocks.CALCITE.defaultBlockState();
            BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
            Block[] flowers = {Blocks.PINK_TULIP, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.DANDELION, Blocks.ORANGE_TULIP};

            for (int t = -halfSpan; t <= halfSpan; t++) {
                double norm = (double) t / halfSpan;
                int outerTop;
                int innerTop;
                boolean isPier;
                if (variant == 1) {
                    // Twin-span double arch with central grounded pier
                    double subNorm = (Math.abs(t) - halfSpan * 0.5) / (halfSpan * 0.5);
                    outerTop = (int) Math.round(archHeight * (0.85 - 0.35 * subNorm * subNorm) - Math.abs(norm) * 2.0);
                    innerTop = (int) Math.round((archHeight * 0.62) * (1.0 - 1.35 * subNorm * subNorm));
                    isPier = Math.abs(t) >= halfSpan - 1 || Math.abs(t) <= 1;
                } else if (variant == 2) {
                    // Sweeping asymmetric cliff-bridge (high on -t side, gentle slope on +t side)
                    outerTop = (int) Math.round(archHeight * (1.0 - 0.65 * norm * norm) - norm * 3.5);
                    innerTop = (int) Math.round((archHeight - 4.0) * (1.0 - 1.2 * norm * norm) - norm * 2.0);
                    isPier = Math.abs(t) >= halfSpan - 2;
                } else {
                    // Classic grand symmetric sea-arch
                    outerTop = (int) Math.round(archHeight * (1.0 - 0.85 * norm * norm));
                    innerTop = (int) Math.round((archHeight - 3.5) * (1.0 - 1.25 * norm * norm));
                    isPier = Math.abs(t) >= halfSpan - 2;
                }

                outerTop = Math.max(2, outerTop);
                int halfWidth = isPier ? 3 : 2;
                for (int w = -halfWidth; w <= halfWidth; w++) {
                    if (Math.abs(w) == halfWidth && !isPier && random.nextInt(3) == 0) continue;
                    int dx = xAxis ? t : w;
                    int dz = xAxis ? w : t;
                    int startY = isPier ? 0 : Math.max(0, innerTop);
                    if (isPier) anchorColumn(level, origin.offset(dx, 0, dz), calcite, 6);
                    for (int y = startY; y <= outerTop; y++) {
                        boolean isInnerOrEdge = (y <= startY + 1) || (Math.abs(w) == halfWidth);
                        level.setBlock(origin.offset(dx, y, dz), isInnerOrEdge ? smoothQuartz : calcite, 2);
                    }
                    BlockPos crest = origin.offset(dx, outerTop + 1, dz);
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

    /** 1B. Rainbow Fields: 3 clustered grove styles (Birch copse, Sunny Oak+Birch, Flowering Azalea meadow). */
    public record RainbowGroveFeature() implements Feature {
        public static final MapCodec<RainbowGroveFeature> CODEC = MapCodec.unit(RainbowGroveFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) return false;
            int style = random.nextInt(3);
            int trees = 3 + random.nextInt(3);
            int placed = 0;
            Block[] flowers = {Blocks.PINK_TULIP, Blocks.DANDELION, Blocks.CORNFLOWER, Blocks.ALLIUM};

            for (int i = 0; i < trees; i++) {
                int ox = (i == 0) ? 0 : (random.nextInt(11) - 5);
                int oz = (i == 0) ? 0 : (random.nextInt(11) - 5);
                BlockPos base = origin.offset(ox, 0, oz);
                BlockPos spot = null;
                for (int dy = 3; dy >= -3; dy--) {
                    BlockPos p = base.above(dy);
                    if (isReplaceableAir(level, p) && level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) {
                        spot = p;
                        break;
                    }
                }
                if (spot == null) continue;
                BlockState log = (style == 0 || (style == 1 && i % 2 == 0))
                        ? Blocks.BIRCH_LOG.defaultBlockState()
                        : Blocks.OAK_LOG.defaultBlockState();
                BlockState leaves = (style == 2)
                        ? (random.nextBoolean() ? Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState() : Blocks.AZALEA_LEAVES.defaultBlockState())
                        : (style == 0 || (style == 1 && i % 2 == 0) ? Blocks.BIRCH_LEAVES.defaultBlockState() : Blocks.OAK_LEAVES.defaultBlockState());
                int h = (style == 2 ? 3 : 4) + random.nextInt(3);
                for (int y = 0; y < h; y++) level.setBlock(spot.above(y), log, 2);
                for (int dy = -1; dy <= 2; dy++) {
                    int r = (dy == 2) ? 1 : 2;
                    for (int dx = -r; dx <= r; dx++) {
                        for (int dz = -r; dz <= r; dz++) {
                            if (Math.abs(dx) + Math.abs(dz) <= r + 1) {
                                BlockPos lp = spot.offset(dx, h + dy - 1, dz);
                                if (isReplaceableAir(level, lp)) level.setBlock(lp, leaves, 2);
                            }
                        }
                    }
                }
                // Scatter a few flowers right around the grove base
                for (int f = 0; f < 3; f++) {
                    BlockPos fp = spot.offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
                    if (isReplaceableAir(level, fp) && level.getBlockState(fp.below()).is(Blocks.GRASS_BLOCK)) {
                        level.setBlock(fp, flowers[random.nextInt(flowers.length)].defaultBlockState(), 2);
                    }
                }
                placed++;
            }
            return placed > 0;
        }
    }

    /**
     * 2A. Starlight Strand (SR2 Artwork 5): 3 Giant Dual-Tone Dividing Tree variants (seamless branches!):
     * - Variant 0: Classic Twin-Forked Arching Great Tree (pink left, sky-blue right)
     * - Variant 1: Triple-Tier Spiral Canopy Giant (staggered pink/blue tiers + amethyst root accents)
     * - Variant 2: Wide Weeping Umbrella Great Tree (broad flat twin umbrellas with hanging foliage curtains)
     */
    public record StarlightGreatTreeFeature() implements Feature {
        public static final MapCodec<StarlightGreatTreeFeature> CODEC = MapCodec.unit(StarlightGreatTreeFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        private static void placeCanopyLobe(WorldGenLevel level, BlockPos center, int rx, int ry, int rz, BlockState leaves, RandomSource random, boolean weeping) {
            for (int dx = -rx; dx <= rx; dx++) {
                for (int dy = -ry; dy <= ry; dy++) {
                    for (int dz = -rz; dz <= rz; dz++) {
                        double d = (dx * dx) / (double) (rx * rx) + (dy * dy) / (double) (ry * ry) + (dz * dz) / (double) (rz * rz);
                        if (d <= 1.0 && (d < 0.78 || random.nextInt(3) != 0)) {
                            BlockPos p = center.offset(dx, dy, dz);
                            if (isReplaceableAir(level, p)) level.setBlock(p, leaves, 2);
                            if (weeping && dy == -ry && d > 0.55 && random.nextInt(3) == 0) {
                                int hang = 1 + random.nextInt(3);
                                for (int h = 1; h <= hang; h++) {
                                    if (isReplaceableAir(level, p.below(h))) level.setBlock(p.below(h), leaves, 2);
                                }
                            }
                        }
                    }
                }
            }
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) return false;
            int variant = random.nextInt(3);
            BlockState trunk = Blocks.STRIPPED_BIRCH_LOG.defaultBlockState();
            BlockState pinkLeaves = McSlimeBlocks.STARLIGHT_PINK_LEAVES.get().defaultBlockState();
            BlockState blueLeaves = McSlimeBlocks.STARLIGHT_BLUE_LEAVES.get().defaultBlockState();
            int trunkH = (variant == 2 ? 9 : 11) + random.nextInt(4);

            // Flared root base
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) <= 2) {
                        anchorColumn(level, origin.offset(dx, 0, dz), trunk, 4);
                        level.setBlock(origin.offset(dx, 0, dz), trunk, 2);
                    }
                }
            }
            if (variant == 1) {
                level.setBlock(origin.offset(2, 0, 1), Blocks.AMETHYST_BLOCK.defaultBlockState(), 2);
                level.setBlock(origin.offset(-2, 0, -1), Blocks.AMETHYST_BLOCK.defaultBlockState(), 2);
            }

            // Smooth twisting 2x2 trunk — track exact top X so branches connect seamlessly with zero gap!
            int topX = 0;
            for (int y = 0; y < trunkH; y++) {
                int twistX = (int) Math.round(Math.sin(y * 0.40) * (variant == 2 ? 0.8 : 1.3));
                topX = twistX;
                for (int dx = 0; dx <= 1; dx++) {
                    for (int dz = 0; dz <= 1; dz++) {
                        level.setBlock(origin.offset(twistX + dx, y, dz), trunk, 2);
                    }
                }
            }

            // Seamless forks from (topX, trunkH-1) outward to pink (-X) and blue (+X)
            int branchLen = (variant == 2) ? 6 : 5;
            for (int step = 0; step <= branchLen; step++) {
                int by = trunkH - 1 + (variant == 2 ? (step / 2) : step);
                level.setBlock(origin.offset(topX - step, by, 0), trunk, 2);
                level.setBlock(origin.offset(topX - step, by + 1, 0), trunk, 2);
                level.setBlock(origin.offset(topX + 1 + step, by, 0), trunk, 2);
                level.setBlock(origin.offset(topX + 1 + step, by + 1, 0), trunk, 2);
            }

            boolean weeping = (variant == 2);
            int endY = trunkH + (variant == 2 ? (branchLen / 2) : branchLen);
            placeCanopyLobe(level, origin.offset(topX - branchLen, endY, 0), variant == 2 ? 6 : 5, 3, 5, pinkLeaves, random, weeping);
            placeCanopyLobe(level, origin.offset(topX + 1 + branchLen, endY, 0), variant == 2 ? 6 : 5, 3, 5, blueLeaves, random, weeping);

            if (variant == 1) {
                // Extra elevated spiral crown tier
                placeCanopyLobe(level, origin.offset(topX - 2, endY + 3, 2), 4, 2, 4, pinkLeaves, random, false);
                placeCanopyLobe(level, origin.offset(topX + 3, endY + 3, -2), 4, 2, 4, blueLeaves, random, false);
            } else {
                placeCanopyLobe(level, origin.offset(topX - 3, endY + 2, 1), 4, 2, 4, pinkLeaves, random, false);
                placeCanopyLobe(level, origin.offset(topX + 4, endY + 2, -1), 4, 2, 4, blueLeaves, random, false);
            }
            return true;
        }
    }

    /** 2B. Starlight Strand: 3 zone-matched tree silhouettes (Umbrella, Tall Twin-Tier, Curved Coastal Bonsai). */
    public record StarlightZoneTreeFeature() implements Feature {
        public static final MapCodec<StarlightZoneTreeFeature> CODEC = MapCodec.unit(StarlightZoneTreeFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) return false;
            BlockState ground = level.getBlockState(origin.below());
            boolean isPink = ground.is(McSlimeBlocks.STARLIGHT_PINK_GRASS.get());
            boolean isBlue = ground.is(McSlimeBlocks.STARLIGHT_BLUE_GRASS.get());
            if (!isPink && !isBlue) return false;

            int style = random.nextInt(3);
            BlockState trunk = Blocks.STRIPPED_BIRCH_LOG.defaultBlockState();
            BlockState leaves = isPink
                    ? McSlimeBlocks.STARLIGHT_PINK_LEAVES.get().defaultBlockState()
                    : McSlimeBlocks.STARLIGHT_BLUE_LEAVES.get().defaultBlockState();
            int h = (style == 1 ? 8 : 5) + random.nextInt(3);
            int dir = isPink ? -1 : 1;
            int topX = 0;
            for (int y = 0; y < h; y++) {
                int ox = (style == 2 && y >= 2) ? dir * (y / 2) : (y > h / 2 ? dir : 0);
                topX = ox;
                level.setBlock(origin.offset(ox, y, 0), trunk, 2);
            }
            // Top canopy
            int rad = (style == 2) ? 2 : 3;
            for (int dx = -rad; dx <= rad; dx++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    for (int dy = 0; dy <= 2; dy++) {
                        double r = (dy == 2) ? (rad - 0.9) : (rad + 0.2);
                        if (Math.hypot(dx, dz) <= r) {
                            BlockPos lp = origin.offset(topX + dx, h + dy - 1, dz);
                            if (isReplaceableAir(level, lp)) level.setBlock(lp, leaves, 2);
                        }
                    }
                }
            }
            // Extra mid-tier canopy on style 1 (Tall Twin-Tier)
            if (style == 1) {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (Math.hypot(dx, dz) <= 2.2) {
                            BlockPos lp = origin.offset(dx, h - 3, dz);
                            if (isReplaceableAir(level, lp)) level.setBlock(lp, leaves, 2);
                        }
                    }
                }
            }
            return true;
        }
    }

    /** 2C. Starlight Strand: slanted amethyst crystal spires rising from a calcite plinth. */
    public record StarlightCrystalSpireFeature() implements Feature {
        public static final MapCodec<StarlightCrystalSpireFeature> CODEC = MapCodec.unit(StarlightCrystalSpireFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) return false;
            BlockState calcite = Blocks.CALCITE.defaultBlockState();
            BlockState amethyst = Blocks.AMETHYST_BLOCK.defaultBlockState();
            BlockState cluster = Blocks.AMETHYST_CLUSTER.defaultBlockState();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) <= 2) {
                        BlockPos base = origin.offset(dx, 0, dz);
                        level.setBlock(base, calcite, 2);
                        anchorColumn(level, base, calcite, 3);
                    }
                }
            }
            int count = 2 + random.nextInt(3);
            for (int s = 0; s < count; s++) {
                int height = (s == 0) ? (5 + random.nextInt(3)) : (3 + random.nextInt(3));
                int leanX = random.nextInt(3) - 1;
                int leanZ = random.nextInt(3) - 1;
                int sx = (s == 0) ? 0 : (random.nextInt(3) - 1);
                int sz = (s == 0) ? 0 : (random.nextInt(3) - 1);
                BlockPos top = origin;
                for (int y = 0; y < height; y++) {
                    BlockPos p = origin.offset(sx + (y * leanX) / 3, y, sz + (y * leanZ) / 3);
                    level.setBlock(p, (y == 0 ? calcite : amethyst), 2);
                    top = p;
                }
                if (isReplaceableAir(level, top.above())) level.setBlock(top.above(), cluster, 2);
            }
            return true;
        }
    }

    /**
     * 3A. Ember Valley (SR2 Artwork 1 & 2): 3 distinct stacked boulder & flame-cypress formations:
     * - Variant 0: Tall Stacked Stone Tower (3-4 tiers + perched flame cypress + red hanging vines)
     * - Variant 1: Twin Leaning Boulder Gate (two side-by-side rock stacks + staggered cypresses)
     * - Variant 2: Broad Stepped Mesa Terraces (wide layered ledges capped with orange grass + 3 cypresses)
     */
    public record EmberBoulderStackFeature() implements Feature {
        public static final MapCodec<EmberBoulderStackFeature> CODEC = MapCodec.unit(EmberBoulderStackFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        private static void placeFlameCypress(WorldGenLevel level, BlockPos base, RandomSource random) {
            BlockState wood = Blocks.ACACIA_LOG.defaultBlockState();
            BlockState leaves = McSlimeBlocks.EMBER_CYPRESS_LEAVES.get().defaultBlockState();
            int ch = 4 + random.nextInt(4);
            for (int y = 0; y < ch; y++) {
                level.setBlock(base.above(y), (y < 2 ? wood : leaves), 2);
                int r = (y >= 1 && y <= ch - 3) ? 1 : 0;
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.abs(dx) + Math.abs(dz) <= r && !(dx == 0 && dz == 0)) {
                            BlockPos lp = base.offset(dx, y, dz);
                            if (isReplaceableAir(level, lp)) level.setBlock(lp, leaves, 2);
                        }
                    }
                }
            }
        }

        private static void placeBoulderTier(WorldGenLevel level, BlockPos center, int rx, int rz, int h,
                                             BlockState rock, BlockState emberGrass, boolean anchor, RandomSource random) {
            for (int dx = -rx; dx <= rx; dx++) {
                for (int dz = -rz; dz <= rz; dz++) {
                    double edge = (dx * dx) / (double) (rx * rx) + (dz * dz) / (double) (rz * rz);
                    if (edge > 1.15) continue;
                    if (anchor) anchorColumn(level, center.offset(dx, 0, dz), rock, 5);
                    for (int dy = 0; dy < h; dy++) {
                        if (edge > 0.85 && (dy == 0 || dy == h - 1)) continue;
                        level.setBlock(center.offset(dx, dy, dz), rock, 2);
                    }
                    BlockPos top = center.offset(dx, h, dz);
                    if (edge <= 0.78 && isReplaceableAir(level, top)) {
                        level.setBlock(top, emberGrass, 2);
                    }
                    // Subtle crimson weeping vine drapes on boulder sides (Artwork 1 & 2)
                    if (edge > 0.75 && edge <= 1.0 && random.nextInt(9) == 0) {
                        BlockPos vp = center.offset(dx, h - 1, dz);
                        if (isReplaceableAir(level, vp.below())) {
                            level.setBlock(vp.below(), Blocks.WEEPING_VINES_PLANT.defaultBlockState(), 2);
                            if (isReplaceableAir(level, vp.below(2))) {
                                level.setBlock(vp.below(2), Blocks.WEEPING_VINES.defaultBlockState(), 2);
                            }
                        }
                    }
                }
            }
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) return false;
            int variant = random.nextInt(3);
            BlockState sandstone = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
            BlockState dripstone = Blocks.DRIPSTONE_BLOCK.defaultBlockState();
            BlockState andesite = Blocks.ANDESITE.defaultBlockState();
            BlockState emberGrass = McSlimeBlocks.EMBER_GRASS.get().defaultBlockState();

            if (variant == 1) {
                // Twin Leaning Boulder Gate
                placeBoulderTier(level, origin.offset(-3, 0, 0), 3, 3, 4, sandstone, emberGrass, true, random);
                placeBoulderTier(level, origin.offset(-2, 4, 0), 2, 2, 3, dripstone, emberGrass, false, random);
                placeFlameCypress(level, origin.offset(-2, 8, 0), random);

                placeBoulderTier(level, origin.offset(3, 0, 1), 3, 3, 5, andesite, emberGrass, true, random);
                placeBoulderTier(level, origin.offset(2, 5, 1), 2, 2, 4, sandstone, emberGrass, false, random);
                placeFlameCypress(level, origin.offset(2, 10, 1), random);
            } else if (variant == 2) {
                // Broad Stepped Mesa Terraces (3 wide offset ledges)
                placeBoulderTier(level, origin, 5, 4, 3, sandstone, emberGrass, true, random);
                placeBoulderTier(level, origin.offset(2, 3, -1), 4, 3, 3, dripstone, emberGrass, false, random);
                placeBoulderTier(level, origin.offset(-2, 6, 1), 2, 2, 3, andesite, emberGrass, false, random);
                placeFlameCypress(level, origin.offset(-2, 10, 1), random);
                placeFlameCypress(level, origin.offset(4, 7, -1), random);
                placeFlameCypress(level, origin.offset(-3, 4, -2), random);
            } else {
                // Tall Stacked Stone Tower (2-4 tiers)
                int tiers = 2 + random.nextInt(3);
                int curY = 0, ox = 0, oz = 0;
                for (int t = 0; t < tiers; t++) {
                    int rx = Math.max(2, 4 - t + random.nextInt(2));
                    int rz = Math.max(2, 4 - t + random.nextInt(2));
                    int h = 3 + random.nextInt(2);
                    BlockState rock = (t % 2 == 0) ? sandstone : (random.nextBoolean() ? dripstone : andesite);
                    placeBoulderTier(level, origin.offset(ox, curY, oz), rx, rz, h, rock, emberGrass, t == 0, random);
                    curY += h;
                    ox += random.nextInt(3) - 1;
                    oz += random.nextInt(3) - 1;
                }
                placeFlameCypress(level, origin.offset(ox, curY + 1, oz), random);
            }
            return true;
        }
    }

    /** 3B. Ember Valley: Terralith Yellowstone-style stepped geothermal hot-spring pool. */
    public record GeothermalPoolFeature() implements Feature {
        public static final MapCodec<GeothermalPoolFeature> CODEC = MapCodec.unit(GeothermalPoolFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || origin.getY() < 68) return false;
            for (int dx = -2; dx <= 2; dx += 2) {
                for (int dz = -2; dz <= 2; dz += 2) {
                    if (!level.getBlockState(origin.offset(dx, -1, dz)).isSolidRender()) return false;
                }
            }
            int radius = 3 + random.nextInt(2);
            BlockState calcite = Blocks.CALCITE.defaultBlockState();
            BlockState yellowTerra = Blocks.DYED_TERRACOTTA.yellow().defaultBlockState();
            BlockState water = Blocks.WATER.defaultBlockState();
            BlockState magma = Blocks.MAGMA_BLOCK.defaultBlockState();
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    double dist = Math.hypot(dx, dz);
                    if (dist > radius + 0.4) continue;
                    BlockPos rimPos = origin.offset(dx, 0, dz);
                    if (dist >= radius - 0.85) {
                        level.setBlock(rimPos, (random.nextInt(3) == 0 ? yellowTerra : calcite), 2);
                        anchorColumn(level, rimPos, calcite, 3);
                    } else {
                        level.setBlock(rimPos, water, 2);
                        level.setBlock(rimPos.below(), (dist < 1.2 ? magma : yellowTerra), 2);
                    }
                    if (isReplaceableAir(level, rimPos.above())) level.setBlock(rimPos.above(), Blocks.AIR.defaultBlockState(), 2);
                }
            }
            return true;
        }
    }

    /**
     * 4A. Powderfall Bluffs (SR2 Artwork 3): 3 towering hollow-bottom sculpted glacier mountain variants:
     * - Variant 0: Classic Sweeping Wave-Crest Hollow Arch + hanging icicles
     * - Variant 1: Twin-Peak Hollow Ice Cavern (two jagged peaks framing a tall open ice cave)
     * - Variant 2: Overhanging Frozen Wave Hook (one-sided dramatic curved glacier wave with open underside)
     */
    public record GlacialIceSpireFeature() implements Feature {
        public static final MapCodec<GlacialIceSpireFeature> CODEC = MapCodec.unit(GlacialIceSpireFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) return false;
            boolean xAxis = random.nextBoolean();
            int variant = random.nextInt(3);
            int halfSpan = (variant == 1) ? (8 + random.nextInt(2)) : (6 + random.nextInt(3));
            int height = 15 + random.nextInt(6);
            BlockState frozenStone = McSlimeBlocks.FROZEN_STONE.get().defaultBlockState();
            BlockState glacierStone = McSlimeBlocks.ICY_GLACIER_STONE.get().defaultBlockState();
            BlockState packedIce = Blocks.PACKED_ICE.defaultBlockState();
            BlockState blueIce = Blocks.BLUE_ICE.defaultBlockState();

            for (int t = -halfSpan; t <= halfSpan; t++) {
                double norm = (double) t / halfSpan;
                int crestY;
                int hollowCeiling;
                boolean isGroundedPier;
                if (variant == 1) {
                    // Twin-peak hollow ice cavern
                    double twinPeak = Math.exp(-Math.pow((Math.abs(norm) - 0.55) * 3.0, 2.0));
                    crestY = (int) Math.round(height * (0.55 + 0.50 * twinPeak) * (1.0 - 0.35 * norm * norm));
                    hollowCeiling = (int) Math.round((height * 0.58) * (1.0 - 1.35 * norm * norm));
                    isGroundedPier = Math.abs(t) >= halfSpan - 2;
                } else if (variant == 2) {
                    // Overhanging Frozen Wave Hook (anchored only on -t side, curving up & over +t with open underside!)
                    crestY = (int) Math.round(height * (0.85 - 0.45 * norm * norm) - norm * 2.5);
                    hollowCeiling = (t <= -halfSpan + 3) ? 0 : (int) Math.round(height * 0.55 - norm * 2.0);
                    isGroundedPier = (t <= -halfSpan + 3);
                } else {
                    // Classic sweeping wave-crest hollow arch
                    crestY = (int) Math.round(height * (1.0 - 0.72 * norm * norm) + (t * 0.25));
                    hollowCeiling = (int) Math.round((height * 0.52) * (1.0 - 1.45 * norm * norm));
                    isGroundedPier = Math.abs(t) >= halfSpan - 2;
                }

                int halfW = isGroundedPier ? 3 : 2;
                for (int w = -halfW; w <= halfW; w++) {
                    if (Math.abs(w) == halfW && random.nextInt(3) == 0) continue;
                    int dx = xAxis ? t : w;
                    int dz = xAxis ? w : t;
                    int startY = isGroundedPier ? 0 : Math.max(0, hollowCeiling);
                    if (isGroundedPier) anchorColumn(level, origin.offset(dx, 0, dz), frozenStone, 6);
                    for (int y = startY; y <= crestY; y++) {
                        BlockState mat;
                        if (y >= crestY - 2) mat = blueIce;
                        else if (y >= crestY - 5) mat = glacierStone;
                        else mat = (Math.abs(w) == halfW) ? packedIce : frozenStone;
                        level.setBlock(origin.offset(dx, y, dz), mat, 2);
                    }
                    if (!isGroundedPier && hollowCeiling > 4 && Math.abs(w) <= 1 && random.nextInt(4) == 0) {
                        int icicleLen = 2 + random.nextInt(4);
                        for (int ic = 1; ic <= icicleLen; ic++) {
                            if (hollowCeiling - ic <= 1) break;
                            level.setBlock(origin.offset(dx, hollowCeiling - ic, dz), packedIce, 2);
                        }
                    }
                }
            }
            return true;
        }
    }

    /**
     * 4B. Powderfall Bluffs (SR2 Artwork 4): 3 cubic frozen-stone boulder variants:
     * - Variant 0: Single Giant Monolith Cube (4x4x4..5x5x5)
     * - Variant 1: Twin Paired Cubes (large cube + smaller side cube)
     * - Variant 2: Two-Tier Offset Cube Stack (stacked blocky glacier stones)
     */
    public record FrozenCubeBoulderFeature() implements Feature {
        public static final MapCodec<FrozenCubeBoulderFeature> CODEC = MapCodec.unit(FrozenCubeBoulderFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        private static void placeCube(WorldGenLevel level, BlockPos center, int size, boolean anchor, RandomSource random) {
            int half = size / 2;
            BlockState frozenStone = McSlimeBlocks.FROZEN_STONE.get().defaultBlockState();
            BlockState glacierStone = McSlimeBlocks.ICY_GLACIER_STONE.get().defaultBlockState();
            BlockState snow = Blocks.SNOW.defaultBlockState();
            for (int dx = -half; dx <= half; dx++) {
                for (int dz = -half; dz <= half; dz++) {
                    if (anchor) anchorColumn(level, center.offset(dx, 0, dz), frozenStone, 4);
                    for (int dy = 0; dy < size; dy++) {
                        boolean corner = (Math.abs(dx) == half && Math.abs(dz) == half && dy == size - 1);
                        if (corner && random.nextBoolean()) continue;
                        BlockState mat = (dy == size - 1 || random.nextInt(4) == 0) ? glacierStone : frozenStone;
                        level.setBlock(center.offset(dx, dy, dz), mat, 2);
                    }
                    BlockPos top = center.offset(dx, size, dz);
                    if (isReplaceableAir(level, top)) level.setBlock(top, snow, 2);
                }
            }
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) return false;
            int variant = random.nextInt(3);
            if (variant == 1) {
                placeCube(level, origin, 4, true, random);
                placeCube(level, origin.offset(3, 0, random.nextInt(3) - 1), 3, true, random);
            } else if (variant == 2) {
                placeCube(level, origin, 4, true, random);
                placeCube(level, origin.offset(1, 4, -1), 3, false, random);
            } else {
                placeCube(level, origin, 4 + random.nextInt(2), true, random);
            }
            return true;
        }
    }

    /** Legacy registered feature kept for backward compatibility (Grey Labyrinth uses editable NBT Jigsaw structures). */
    public record LabyrinthMonolithFeature() implements Feature {
        public static final MapCodec<LabyrinthMonolithFeature> CODEC = MapCodec.unit(LabyrinthMonolithFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            return false;
        }
    }

    private McSlimeWorldgen() {}
}
