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
 * and SR2 artwork-faithful signature landmarks across Rainbow Island (MC 26.3 Feature API).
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
     * 1A. Rainbow Fields: Mountain-scale Smooth Quartz + Calcite Grand Arch (17-21 wide, 12-16 tall)
     * with thick sculpted piers, smooth quartz inner vault, calcite outer shell, and flower-meadow crest.
     */
    public record RainbowCalciteArchFeature() implements Feature {
        public static final MapCodec<RainbowCalciteArchFeature> CODEC = MapCodec.unit(RainbowCalciteArchFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) return false;
            boolean xAxis = random.nextBoolean();
            int halfSpan = 8 + random.nextInt(3);   // 17..21 blocks wide
            int archHeight = 12 + random.nextInt(5); // 12..16 blocks tall
            BlockState smoothQuartz = Blocks.SMOOTH_QUARTZ.defaultBlockState();
            BlockState calcite = Blocks.CALCITE.defaultBlockState();
            BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
            Block[] flowers = {Blocks.PINK_TULIP, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.DANDELION, Blocks.ORANGE_TULIP};

            for (int t = -halfSpan; t <= halfSpan; t++) {
                double norm = (double) t / halfSpan;
                int outerTop = (int) Math.round(archHeight * (1.0 - 0.85 * norm * norm));
                int innerTop = (int) Math.round((archHeight - 3.5) * (1.0 - 1.25 * norm * norm));
                int halfWidth = Math.abs(t) >= halfSpan - 2 ? 3 : 2;

                for (int w = -halfWidth; w <= halfWidth; w++) {
                    if (Math.abs(w) == halfWidth && Math.abs(t) < halfSpan - 1 && random.nextInt(3) == 0) continue;
                    int dx = xAxis ? t : w;
                    int dz = xAxis ? w : t;
                    int startY = Math.max(0, innerTop);
                    if (Math.abs(t) >= halfSpan - 2) {
                        startY = 0;
                        anchorColumn(level, origin.offset(dx, 0, dz), calcite, 6);
                    }
                    for (int y = startY; y <= outerTop; y++) {
                        boolean isInnerOrEdge = (y <= startY + 1) || (Math.abs(w) == halfWidth);
                        BlockState mat = isInnerOrEdge ? smoothQuartz : calcite;
                        level.setBlock(origin.offset(dx, y, dz), mat, 2);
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

    /** 1B. Rainbow Fields: Sparse clustered tree grove (3-4 trees together, leaving open rolling meadows around). */
    public record RainbowGroveFeature() implements Feature {
        public static final MapCodec<RainbowGroveFeature> CODEC = MapCodec.unit(RainbowGroveFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) return false;
            int trees = 3 + random.nextInt(2);
            int placed = 0;
            BlockState log = Blocks.BIRCH_LOG.defaultBlockState();
            BlockState leaves = Blocks.BIRCH_LEAVES.defaultBlockState();
            for (int i = 0; i < trees; i++) {
                int ox = (i == 0) ? 0 : (random.nextInt(9) - 4);
                int oz = (i == 0) ? 0 : (random.nextInt(9) - 4);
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
                int h = 4 + random.nextInt(3);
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
                placed++;
            }
            return placed > 0;
        }
    }

    /**
     * 2A. Starlight Strand (SR2 Artwork 5): Giant Dual-Tone Great Tree (15-19 blocks tall)
     * with twisting pale trunk splitting into a peach-pink left canopy and sky-blue right canopy.
     */
    public record StarlightGreatTreeFeature() implements Feature {
        public static final MapCodec<StarlightGreatTreeFeature> CODEC = MapCodec.unit(StarlightGreatTreeFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        private static void placeCanopyLobe(WorldGenLevel level, BlockPos center, int rx, int ry, int rz, BlockState leaves, RandomSource random) {
            for (int dx = -rx; dx <= rx; dx++) {
                for (int dy = -ry; dy <= ry; dy++) {
                    for (int dz = -rz; dz <= rz; dz++) {
                        double d = (dx * dx) / (double) (rx * rx) + (dy * dy) / (double) (ry * ry) + (dz * dz) / (double) (rz * rz);
                        if (d <= 1.0 && (d < 0.78 || random.nextInt(3) != 0)) {
                            BlockPos p = center.offset(dx, dy, dz);
                            if (isReplaceableAir(level, p)) level.setBlock(p, leaves, 2);
                        }
                    }
                }
            }
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) return false;
            BlockState trunk = Blocks.STRIPPED_BIRCH_LOG.defaultBlockState();
            BlockState pinkLeaves = McSlimeBlocks.STARLIGHT_PINK_LEAVES.get().defaultBlockState();
            BlockState blueLeaves = McSlimeBlocks.STARLIGHT_BLUE_LEAVES.get().defaultBlockState();
            int trunkH = 11 + random.nextInt(4);

            // Sculpted flared root base & twisting 2x2 trunk
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) <= 2) {
                        anchorColumn(level, origin.offset(dx, 0, dz), trunk, 4);
                        level.setBlock(origin.offset(dx, 0, dz), trunk, 2);
                    }
                }
            }
            for (int y = 0; y < trunkH; y++) {
                int twistX = (int) Math.round(Math.sin(y * 0.45) * 1.3);
                for (int dx = 0; dx <= 1; dx++) {
                    for (int dz = 0; dz <= 1; dz++) {
                        level.setBlock(origin.offset(twistX + dx, y, dz), trunk, 2);
                    }
                }
            }

            // Fork into Peach-Pink branch (-X) and Sky-Blue branch (+X)
            for (int step = 1; step <= 5; step++) {
                level.setBlock(origin.offset(-step, trunkH - 1 + step, 0), trunk, 2);
                level.setBlock(origin.offset(-step, trunkH + step, 0), trunk, 2);
                level.setBlock(origin.offset(step + 1, trunkH - 1 + step, 0), trunk, 2);
                level.setBlock(origin.offset(step + 1, trunkH + step, 0), trunk, 2);
            }
            placeCanopyLobe(level, origin.offset(-5, trunkH + 5, 0), 5, 3, 5, pinkLeaves, random);
            placeCanopyLobe(level, origin.offset(-3, trunkH + 7, 1), 4, 2, 4, pinkLeaves, random);
            placeCanopyLobe(level, origin.offset(6, trunkH + 5, 0), 5, 3, 5, blueLeaves, random);
            placeCanopyLobe(level, origin.offset(4, trunkH + 7, -1), 4, 2, 4, blueLeaves, random);
            return true;
        }
    }

    /** 2B. Starlight Strand: Zone-matched umbrella tree (pink canopy on pink grass, sky-blue canopy on blue grass). */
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

            BlockState trunk = Blocks.STRIPPED_BIRCH_LOG.defaultBlockState();
            BlockState leaves = isPink
                    ? McSlimeBlocks.STARLIGHT_PINK_LEAVES.get().defaultBlockState()
                    : McSlimeBlocks.STARLIGHT_BLUE_LEAVES.get().defaultBlockState();
            int h = 6 + random.nextInt(4);
            for (int y = 0; y < h; y++) {
                int ox = (y > h / 2) ? (isPink ? -1 : 1) : 0;
                level.setBlock(origin.offset(ox, y, 0), trunk, 2);
            }
            int cx = isPink ? -1 : 1;
            for (int dx = -3; dx <= 3; dx++) {
                for (int dz = -3; dz <= 3; dz++) {
                    for (int dy = 0; dy <= 2; dy++) {
                        double r = (dy == 2) ? 2.1 : 3.2;
                        if (Math.hypot(dx, dz) <= r) {
                            BlockPos lp = origin.offset(cx + dx, h + dy - 1, dz);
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
            int count = 2 + random.nextInt(2);
            for (int s = 0; s < count; s++) {
                int height = (s == 0) ? (5 + random.nextInt(3)) : (3 + random.nextInt(2));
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
     * 3A. Ember Valley (SR2 Artwork 1 & 2): Massive stacked pale-tan/warm-grey boulder piles
     * capped with earthy-orange Ember Grass, crimson vine accents, and slender flame-shaped golden cypress trees.
     */
    public record EmberBoulderStackFeature() implements Feature {
        public static final MapCodec<EmberBoulderStackFeature> CODEC = MapCodec.unit(EmberBoulderStackFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) return false;
            BlockState sandstone = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
            BlockState dripstone = Blocks.DRIPSTONE_BLOCK.defaultBlockState();
            BlockState andesite = Blocks.ANDESITE.defaultBlockState();
            BlockState emberGrass = McSlimeBlocks.EMBER_GRASS.get().defaultBlockState();
            BlockState cypressLeaves = McSlimeBlocks.EMBER_CYPRESS_LEAVES.get().defaultBlockState();
            BlockState wood = Blocks.ACACIA_LOG.defaultBlockState();

            int tiers = 2 + random.nextInt(3); // 2..4 stacked boulder tiers
            int curY = 0;
            int ox = 0, oz = 0;
            for (int t = 0; t < tiers; t++) {
                int rx = Math.max(2, 4 - t + random.nextInt(2));
                int rz = Math.max(2, 4 - t + random.nextInt(2));
                int h = 3 + random.nextInt(2);
                BlockState rock = (t % 2 == 0) ? sandstone : (random.nextBoolean() ? dripstone : andesite);
                for (int dx = -rx; dx <= rx; dx++) {
                    for (int dz = -rz; dz <= rz; dz++) {
                        double edge = (dx * dx) / (double) (rx * rx) + (dz * dz) / (double) (rz * rz);
                        if (edge > 1.15) continue;
                        if (t == 0) anchorColumn(level, origin.offset(ox + dx, 0, oz + dz), dripstone, 5);
                        for (int dy = 0; dy < h; dy++) {
                            if (edge > 0.85 && (dy == 0 || dy == h - 1)) continue;
                            level.setBlock(origin.offset(ox + dx, curY + dy, oz + dz), rock, 2);
                        }
                        BlockPos top = origin.offset(ox + dx, curY + h, oz + dz);
                        if (edge <= 0.78 && isReplaceableAir(level, top)) {
                            level.setBlock(top, emberGrass, 2);
                        }
                    }
                }
                curY += h;
                ox += random.nextInt(3) - 1;
                oz += random.nextInt(3) - 1;
            }

            // Perched slender flame-shaped golden-orange cypress tree on top of the boulder stack
            BlockPos treeBase = origin.offset(ox, curY + 1, oz);
            int ch = 5 + random.nextInt(3);
            for (int y = 0; y < ch; y++) {
                level.setBlock(treeBase.above(y), (y < 2 ? wood : cypressLeaves), 2);
                int r = (y >= 1 && y <= ch - 3) ? 1 : 0;
                for (int dx = -r; dx <= r; dx++) {
                    for (int dz = -r; dz <= r; dz++) {
                        if (Math.abs(dx) + Math.abs(dz) <= r && !(dx == 0 && dz == 0)) {
                            BlockPos lp = treeBase.offset(dx, y, dz);
                            if (isReplaceableAir(level, lp)) level.setBlock(lp, cypressLeaves, 2);
                        }
                    }
                }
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
            int radius = 3;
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
                        level.setBlock(rimPos.below(), (dist < 1.1 ? magma : yellowTerra), 2);
                    }
                    if (isReplaceableAir(level, rimPos.above())) level.setBlock(rimPos.above(), Blocks.AIR.defaultBlockState(), 2);
                }
            }
            return true;
        }
    }

    /**
     * 4A. Powderfall Bluffs (SR2 Artwork 3): Towering sculpted frozen-stone glacier mountain
     * with a dramatic hollow arch carved through the lower half and hanging icicles.
     */
    public record GlacialIceSpireFeature() implements Feature {
        public static final MapCodec<GlacialIceSpireFeature> CODEC = MapCodec.unit(GlacialIceSpireFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) return false;
            boolean xAxis = random.nextBoolean();
            int halfSpan = 6 + random.nextInt(3);    // 13..17 blocks wide
            int height = 15 + random.nextInt(6);     // 15..20 blocks towering
            BlockState frozenStone = McSlimeBlocks.FROZEN_STONE.get().defaultBlockState();
            BlockState glacierStone = McSlimeBlocks.ICY_GLACIER_STONE.get().defaultBlockState();
            BlockState packedIce = Blocks.PACKED_ICE.defaultBlockState();
            BlockState blueIce = Blocks.BLUE_ICE.defaultBlockState();

            for (int t = -halfSpan; t <= halfSpan; t++) {
                double norm = (double) t / halfSpan;
                // Asymmetric sweeping wave crest like SR2 Artwork 3
                int crestY = (int) Math.round(height * (1.0 - 0.72 * norm * norm) + (t * 0.25));
                int hollowCeiling = (int) Math.round((height * 0.52) * (1.0 - 1.45 * norm * norm));
                int halfW = Math.abs(t) >= halfSpan - 2 ? 3 : 2;

                for (int w = -halfW; w <= halfW; w++) {
                    if (Math.abs(w) == halfW && random.nextInt(3) == 0) continue;
                    int dx = xAxis ? t : w;
                    int dz = xAxis ? w : t;
                    int startY = Math.max(0, hollowCeiling);
                    if (Math.abs(t) >= halfSpan - 2) {
                        startY = 0;
                        anchorColumn(level, origin.offset(dx, 0, dz), frozenStone, 6);
                    }
                    for (int y = startY; y <= crestY; y++) {
                        BlockState mat;
                        if (y >= crestY - 2) mat = blueIce;
                        else if (y >= crestY - 5) mat = glacierStone;
                        else mat = (Math.abs(w) == halfW) ? packedIce : frozenStone;
                        level.setBlock(origin.offset(dx, y, dz), mat, 2);
                    }
                    // Hanging icicles dripping down into the hollow lower cavern
                    if (hollowCeiling > 4 && Math.abs(w) <= 1 && random.nextInt(4) == 0) {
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
     * 4B. Powderfall Bluffs (SR2 Artwork 4): Large blocky cubic frozen-stone boulders (3x3x3 to 5x5x5)
     * resting on the frozen stone ground with thin snow layers on top.
     */
    public record FrozenCubeBoulderFeature() implements Feature {
        public static final MapCodec<FrozenCubeBoulderFeature> CODEC = MapCodec.unit(FrozenCubeBoulderFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin)) return false;
            int size = 3 + random.nextInt(3); // 3..5 cube
            int half = size / 2;
            BlockState frozenStone = McSlimeBlocks.FROZEN_STONE.get().defaultBlockState();
            BlockState glacierStone = McSlimeBlocks.ICY_GLACIER_STONE.get().defaultBlockState();
            BlockState snow = Blocks.SNOW.defaultBlockState();

            for (int dx = -half; dx <= half; dx++) {
                for (int dz = -half; dz <= half; dz++) {
                    anchorColumn(level, origin.offset(dx, 0, dz), frozenStone, 4);
                    for (int dy = 0; dy < size; dy++) {
                        boolean corner = (Math.abs(dx) == half && Math.abs(dz) == half && dy == size - 1);
                        if (corner && random.nextBoolean()) continue;
                        BlockState mat = (dy == size - 1 || random.nextInt(4) == 0) ? glacierStone : frozenStone;
                        level.setBlock(origin.offset(dx, dy, dz), mat, 2);
                    }
                    BlockPos top = origin.offset(dx, size, dz);
                    if (isReplaceableAir(level, top)) {
                        level.setBlock(top, snow, 2);
                    }
                }
            }
            return true;
        }
    }

    /** Legacy registered feature kept for backward compatibility (Grey Labyrinth now uses editable NBT Jigsaw structures). */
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
