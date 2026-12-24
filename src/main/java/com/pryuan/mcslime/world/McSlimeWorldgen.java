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
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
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

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<ChickenNestFeature>> CHICKEN_NEST =
            FEATURE_TYPES.register("chicken_nest", () -> ChickenNestFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<WildFruitTreeFeature>> WILD_FRUIT_TREE =
            FEATURE_TYPES.register("wild_fruit_tree", () -> WildFruitTreeFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<PlannedFruitTreesFeature>> PLANNED_FRUIT_TREES =
            FEATURE_TYPES.register("planned_fruit_trees", () -> PlannedFruitTreesFeature.CODEC);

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

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<EmberCypressFeature>> EMBER_CYPRESS =
            FEATURE_TYPES.register("ember_cypress", () -> EmberCypressFeature.CODEC);

    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<LabyrinthMonolithFeature>> LABYRINTH_MONOLITH =
            FEATURE_TYPES.register("labyrinth_monolith", () -> LabyrinthMonolithFeature.CODEC);

    /** Arch-kit ancient ruins (docs/sr2_archkit): gates, colonnades, portal seats and the ravine bridge, clipped per chunk. */
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<com.pryuan.mcslime.world.archkit.ArchRuins.RuinFeature>> ARCH_RUINS =
            FEATURE_TYPES.register("arch_ruins", () -> com.pryuan.mcslime.world.archkit.ArchRuins.RuinFeature.CODEC);

    /** Powderfall's ice-spike isle: its three giant towers of flowing ice, far taller than the terrain kit, clipped per chunk. */
    public static final DeferredHolder<MapCodec<? extends Feature>, MapCodec<com.pryuan.mcslime.world.archipelago.GlacierSkyline>> GLACIER_SKYLINE =
            FEATURE_TYPES.register("glacier_skyline", () -> com.pryuan.mcslime.world.archipelago.GlacierSkyline.CODEC);

    /** Diagnostic counters (landmark census, run/mcslime_census.flag): why landmarks do or do not place. */
    public static final java.util.Map<String, java.util.concurrent.atomic.AtomicInteger> DIAG = new java.util.concurrent.ConcurrentHashMap<>();
    static void diag(String key) {
        DIAG.computeIfAbsent(key, k -> new java.util.concurrent.atomic.AtomicInteger()).incrementAndGet();
    }

    private static boolean isWildSoil(BlockState below) {
        return below.is(Blocks.GRASS_BLOCK) || below.is(Blocks.DIRT) || below.is(Blocks.PODZOL)
                || below.is(Blocks.COARSE_DIRT) || below.is(Blocks.ROOTED_DIRT) || below.is(Blocks.MOSS_BLOCK)
                || below.is(BlockTags.DIRT) || below.is(Blocks.SAND) || below.is(Blocks.RED_SAND)
                || below.is(McSlimeBlocks.STARLIGHT_PINK_GRASS.get())
                || below.is(McSlimeBlocks.STARLIGHT_BLUE_GRASS.get())
                || below.is(McSlimeBlocks.EMBER_GRASS.get())
                || below.is(McSlimeBlocks.EMBER_TEAL_GRASS.get())
                || below.is(McSlimeBlocks.RAINBOW_GRASS_BLOCK.get())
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

    /** Fills the gap under a landmark column down to the ground and roots it there (public for the GameTests). */
    public static void anchorColumn(WorldGenLevel level, BlockPos base, BlockState fill, int maxDepth) {
        for (int dy = 1; dy <= maxDepth; dy++) {
            BlockPos p = base.below(dy);
            BlockState st = level.getBlockState(p);
            if (st.isSolidRender() && st.getFluidState().isEmpty()) {
                sinkFooting(level, p, fill);
                break;
            }
            level.setBlock(p, fill, 2);
        }
    }

    /**
     * Roots a landmark column one or two blocks into the ground it met at {@code ground}, so its foot reads as
     * set into the land rather than placed on top of it. Stops at fluids and anything that is not solid ground.
     */
    private static void sinkFooting(WorldGenLevel level, BlockPos ground, BlockState fill) {
        int sink = 1 + (int) ((ground.getX() * 0x9E3779B1L ^ ground.getZ() * 0x85EBCA77L) >>> 7 & 1);   // 1 or 2 deep
        for (int dy = 0; dy < sink; dy++) {
            BlockPos p = ground.below(dy);
            BlockState st = level.getBlockState(p);
            if (!st.isSolidRender() || !st.getFluidState().isEmpty() || p.getY() <= level.getMinY()) return;
            level.setBlock(p, fill, 2);
        }
    }

    // ------------------------------------------------------------------------------------------
    // Landmark grounding: site survey, origin clamping and raised knolls.
    // Landmarks used to check only the single block under their origin and then build every column
    // at that one Y, so on slopes they cut into hills on one side and floated on the other.
    // ------------------------------------------------------------------------------------------

    /** Depth to which landmark piers and bases are filled down to meet the ground. */
    private static final int DEEP_ANCHOR = 16;
    private static final int WATER = Integer.MIN_VALUE;

    /**
     * Blocks a landmark cap soil sits on. Natural ground never puts grass directly on these
     * (steep surface rules expose them bare), so soil on top of them means "landmark roof".
     */
    private static boolean isLandmarkFoundation(BlockState st) {
        return st.is(Blocks.SMOOTH_QUARTZ) || st.is(Blocks.CALCITE) || st.is(Blocks.SMOOTH_SANDSTONE);
    }

    /** True when {@code pos} would sit on a landmark roof, so wild plants and nodes skip it. */
    private static boolean isOnLandmark(WorldGenLevel level, BlockPos pos) {
        return isLandmarkFoundation(level.getBlockState(pos.below(2)))
                || isLandmarkFoundation(level.getBlockState(pos.below()));
    }

    /**
     * Y of the top natural ground block at (x, z), skipping air, plants, logs and leaves.
     * Returns {@link #WATER} when the first non-plant block is a fluid.
     */
    private static int groundY(WorldGenLevel level, int x, int z, int refY) {
        int start = Math.max(level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z), refY + 24);
        int minY = level.getMinY();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, start, z);
        for (int i = 0; i < 160 && m.getY() > minY; i++) {
            BlockState st = level.getBlockState(m);
            if (!st.getFluidState().isEmpty()) return WATER;
            if (st.isAir() || st.canBeReplaced() || st.is(BlockTags.LEAVES) || st.is(BlockTags.LOGS)) {
                m.move(0, -1, 0);
                continue;
            }
            return m.getY();
        }
        return m.getY();
    }

    /**
     * Moves the origin so a footprint of half-size (rx, rz) stays inside the 3x3 chunk area a
     * feature may write to. Without this, big landmarks get sliced flat at chunk borders.
     */
    private static BlockPos clampToWritable(BlockPos origin, int rx, int rz) {
        int cx = (origin.getX() >> 4) << 4;
        int cz = (origin.getZ() >> 4) << 4;
        int x = Mth.clamp(origin.getX(), cx - 16 + rx + 1, cx + 31 - rx - 1);
        int z = Mth.clamp(origin.getZ(), cz - 16 + rz + 1, cz + 31 - rz - 1);
        return new BlockPos(x, origin.getY(), z);
    }

    /** Lowest and highest ground in a footprint; null when it touches water or is too steep. */
    private record Site(int minY, int maxY) {}

    private static Site survey(WorldGenLevel level, BlockPos c, int rx, int rz, int maxSpread, double angle) {
        int min = Integer.MAX_VALUE;
        int max = Integer.MIN_VALUE;
        double cos = Math.cos(angle), sin = Math.sin(angle);
        for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
                if (i * i + j * j > 5) continue; // ellipse-ish: drop the 4 far corners
                double lx = (rx * i) / 2.0, lz = (rz * j) / 2.0;   // local footprint point, rotated into the world
                int g = groundY(level, c.getX() + (int) Math.round(lx * cos - lz * sin),
                        c.getZ() + (int) Math.round(lx * sin + lz * cos), c.getY());
                if (g == WATER) { diag("survey: water"); return null; }
                min = Math.min(min, g);
                max = Math.max(max, g);
            }
        }
        if ((max - min) > maxSpread) { diag("survey: too steep"); return null; }
        return new Site(min, max);
    }

    /**
     * Raises the land into a smooth knoll around a landmark (never lowers it). Columns inside
     * {@code plateau} (fraction of the radius) are lifted to {@code topY}; further out they ease
     * back down to the original ground with a smoothstep and a little jitter so the rim looks natural.
     * The surface block (grass, ember grass, frozen stone...) is moved up to the new top and the
     * block that was under it fills the raised body, so the knoll matches the biome.
     */
    private static void raiseKnoll(WorldGenLevel level, RandomSource random, BlockPos c, int rx, int rz,
                                   double plateau, int topY, double angle) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        int reach = Math.max(rx, rz);
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                double lx = dx * cos + dz * sin, lz = -dx * sin + dz * cos;   // world offset -> knoll's local frame
                double d = Math.sqrt((lx * lx) / (rx * rx) + (lz * lz) / (rz * rz));
                if (d > plateau) d += (random.nextFloat() - 0.5F) * 0.12F;
                if (d > 1.0) continue;
                int x = c.getX() + dx;
                int z = c.getZ() + dz;
                int g = groundY(level, x, z, topY);
                if (g == WATER || g >= topY) continue;
                double s = d <= plateau ? 1.0 : smoothstep(1.0 - (d - plateau) / (1.0 - plateau));
                int target = (int) Math.round(g + (topY - g) * s);
                if (target <= g) continue;
                BlockPos ground = new BlockPos(x, g, z);
                BlockState top = level.getBlockState(ground);
                BlockState under = level.getBlockState(ground.below());
                if (!under.getFluidState().isEmpty() || under.isAir()) under = top;
                for (int y = g; y < target; y++) level.setBlock(new BlockPos(x, y, z), under, 2);
                level.setBlock(new BlockPos(x, target, z), top, 2);
                // clear anything left standing on the old surface inside the new body
                BlockPos above = new BlockPos(x, target + 1, z);
                if (!level.getBlockState(above).isAir() && level.getBlockState(above).canBeReplaced()) {
                    level.setBlock(above, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    /** A random landmark heading: one of 24 directions, 15 degrees apart (45-degree diagonals included). */
    private static double randomHeading(RandomSource random) {
        return random.nextInt(24) * Math.PI / 12.0;
    }

    /** Rotates a local offset by any angle (radians) around the origin block, rounding to the grid. */
    private static BlockPos rotA(BlockPos o, int dx, int dy, int dz, double angle) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        return o.offset((int) Math.round(dx * cos - dz * sin), dy, (int) Math.round(dx * sin + dz * cos));
    }

    /** {@link #rotA} for a fractional vector; returns {x, z}. */
    private static double[] rotVecA(double dx, double dz, double angle) {
        double cos = Math.cos(angle), sin = Math.sin(angle);
        return new double[]{dx * cos - dz * sin, dx * sin + dz * cos};
    }

    /**
     * Draws a landmark in its own local grid, then stamps it into the world turned by any angle.
     * Every world block looks back into the local grid (4 sub-samples), so diagonal trunks, branches and
     * walls stay connected with no holes. "Soft" blocks (leaves, plants, grass caps) only fill air;
     * anchored cells fill the ground gap under them so a turned landmark never floats.
     */
    private static final class Canvas {
        private final java.util.Map<Long, BlockState> hard = new java.util.HashMap<>();
        private final java.util.Map<Long, BlockState> soft = new java.util.HashMap<>();
        private final java.util.Set<Long> anchors = new java.util.HashSet<>();
        private int reach = 0, minY = Integer.MAX_VALUE, maxY = Integer.MIN_VALUE;

        private void grow(int x, int y, int z) {
            reach = Math.max(reach, Math.max(Math.abs(x), Math.abs(z)));
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
        }

        void set(int x, int y, int z, BlockState st) {
            long k = BlockPos.asLong(x, y, z);
            hard.put(k, st);
            soft.remove(k);
            grow(x, y, z);
        }

        void soft(int x, int y, int z, BlockState st) {
            long k = BlockPos.asLong(x, y, z);
            if (!hard.containsKey(k)) soft.putIfAbsent(k, st);
            grow(x, y, z);
        }

        /** Marks a hard cell whose world column should be filled down to the ground. */
        void anchor(int x, int y, int z, BlockState st) {
            set(x, y, z, st);
            anchors.add(BlockPos.asLong(x, y, z));
        }

        boolean has(int x, int y, int z) {
            return hard.containsKey(BlockPos.asLong(x, y, z));
        }

        void stamp(WorldGenLevel level, BlockPos o, double angle) {
            if (hard.isEmpty() && soft.isEmpty()) return;
            double cos = Math.cos(angle), sin = Math.sin(angle);
            int r = (int) Math.ceil(reach * 1.415) + 1;
            double[][] subs = {{-0.25, -0.25}, {0.25, -0.25}, {-0.25, 0.25}, {0.25, 0.25}};
            for (int wx = -r; wx <= r; wx++) {
                for (int wz = -r; wz <= r; wz++) {
                    long[] cell = new long[4];
                    for (int i = 0; i < 4; i++) {
                        double fx = wx + subs[i][0], fz = wz + subs[i][1];
                        int lx = (int) Math.round(fx * cos + fz * sin);
                        int lz = (int) Math.round(-fx * sin + fz * cos);
                        cell[i] = ((long) lx << 32) | (lz & 0xFFFFFFFFL);
                    }
                    boolean anchoredDone = false;
                    for (int y = minY; y <= maxY; y++) {
                        BlockState pick = null;
                        boolean isSoft = false;
                        long hit = 0;
                        for (long c : cell) {
                            long k = BlockPos.asLong((int) (c >> 32), y, (int) c);
                            BlockState h = hard.get(k);
                            if (h != null) { pick = h; isSoft = false; hit = k; break; }
                            if (pick == null) {
                                BlockState sf = soft.get(k);
                                if (sf != null) { pick = sf; isSoft = true; }
                            }
                        }
                        if (pick == null) continue;
                        BlockPos p = o.offset(wx, y, wz);
                        if (isSoft) {
                            if (isReplaceableAir(level, p)) level.setBlock(p, pick, 2);
                            continue;
                        }
                        level.setBlock(p, pick, 2);
                        if (!anchoredDone && anchors.contains(hit)) {
                            anchorColumn(level, p, pick, DEEP_ANCHOR);
                            anchoredDone = true;
                        }
                    }
                }
            }
        }
    }

    private static double smoothstep(double t) {
        t = Mth.clamp(t, 0.0, 1.0);
        return t * t * (3.0 - 2.0 * t);
    }

    /**
     * True when the whole knoll area (centre + a ring of 8 points at the knoll radius) lies in one
     * biome. Tiny biome patches and biome borders are too small for a landmark, so they get none.
     */
    private static boolean roomyBiome(WorldGenLevel level, BlockPos c, int rx, int rz, double angle) {
        var centre = level.getBiome(c).unwrapKey();
        if (centre.isEmpty()) return false;
        double cos = Math.cos(angle), sin = Math.sin(angle);
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4.0;
            double lx = rx * Math.cos(a), lz = rz * Math.sin(a);
            BlockPos p = new BlockPos(c.getX() + (int) Math.round(lx * cos - lz * sin), c.getY(),
                    c.getZ() + (int) Math.round(lx * sin + lz * cos));
            if (!level.getBiome(p).is(centre.get())) return false;
        }
        return true;
    }

    /**
     * Shared landmark preamble: clamps the origin, surveys the footprint and raises a knoll.
     * Returns the new build origin (one block above the knoll top) or null to skip this spot.
     */
    private static BlockPos groundLandmark(WorldGenLevel level, RandomSource random, BlockPos origin,
                                           int footX, int footZ, int maxSpread,
                                           int knollX, int knollZ, double plateau, int knollHeight) {
        return groundLandmark(level, random, origin, footX, footZ, maxSpread, knollX, knollZ, plateau, knollHeight, 0.0);
    }

    /** As above, with the footprint and knoll turned by {@code angle} radians (any direction, not just 90 degrees). */
    private static BlockPos groundLandmark(WorldGenLevel level, RandomSource random, BlockPos origin,
                                           int footX, int footZ, int maxSpread,
                                           int knollX, int knollZ, double plateau, int knollHeight, double angle) {
        boolean turned = Math.abs(Math.sin(angle * 2.0)) > 1e-6 || Math.abs(Math.cos(angle)) < 0.5;
        int reach = Math.max(Math.max(footX, footZ), Math.max(knollX, knollZ)) + 1;
        BlockPos c = turned ? clampToWritable(origin, reach, reach)
                : clampToWritable(origin, Math.max(footX, knollX) + 1, Math.max(footZ, knollZ) + 1);
        diag("ground: attempts");
        if (!roomyBiome(level, c, knollX, knollZ, angle)) { diag("ground: biome too small/mixed"); return null; }
        Site site = survey(level, c, footX, footZ, maxSpread, angle);
        if (site == null) return null;
        diag("ground: placed");
        int topY = site.maxY() + knollHeight;
        raiseKnoll(level, random, c, knollX, knollZ, plateau, topY, angle);
        return new BlockPos(c.getX(), topY + 1, c.getZ());
    }

    /**
     * Places a small natural cluster of a SlimeCropBlock. About half the patches are a tilled field instead (user
     * 2026-12-18: 「地面生成蔬果時某些部分也可以做耕地」): an irregular patch of {@code wild_tilled_soil} grown from a small
     * rectangle, ridges along one axis (SR2 patchCarrot01's raised rows), with ripe plants on most of it. Only on flat
     * ground: if any cell of the core rectangle
     * is not level natural soil with room above, the patch falls back to the loose cluster.
     */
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
            if (random.nextBoolean() && tilledField(level, random, origin, mature)) return true;
            int placed = 0;
            for (int i = 0; i < 20 && placed < 8; i++) {
                BlockPos base = origin.offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
                for (int dy = 2; dy >= -2; dy--) {
                    BlockPos pos = base.above(dy);
                    if (isReplaceableAir(level, pos) && isWildSoil(level.getBlockState(pos.below()))
                            && !isOnLandmark(level, pos)) {
                        level.setBlock(pos, mature, 2);
                        placed++;
                        break;
                    }
                }
            }
            return placed > 0;
        }
    }

    /** Flat natural soil (not sand or frozen stone) with two blocks of room above, off any landmark. */
    private static boolean tillable(WorldGenLevel level, BlockPos g) {
        BlockState st = level.getBlockState(g);
        if (!isWildSoil(st) || st.is(Blocks.SAND) || st.is(Blocks.RED_SAND) || st.is(McSlimeBlocks.FROZEN_STONE.get())) return false;
        return isReplaceableAir(level, g.above()) && isReplaceableAir(level, g.above(2)) && !isOnLandmark(level, g.above());
    }

    /**
     * A tilled field grown from a 3-5 x 3-4 core at {@code origin}'s ground level, with an irregular edge
     * ({@link FieldShape}) and ripe plants on it; false (nothing placed) if the core does not fit.
     */
    static boolean tilledField(WorldGenLevel level, RandomSource random, BlockPos origin, BlockState mature) {
        int gy = -1;
        for (int dy = 2; dy >= -2 && gy < 0; dy--) {
            BlockPos p = origin.above(dy);
            if (isReplaceableAir(level, p) && isWildSoil(level.getBlockState(p.below()))) gy = p.getY() - 1;
        }
        if (gy < 0) return false;
        int w = 3 + random.nextInt(3), d = 3 + random.nextInt(2);
        if (random.nextBoolean()) { int t = w; w = d; d = t; }
        int x0 = origin.getX() - w / 2, z0 = origin.getZ() - d / 2;
        final int y = gy;
        for (int i = 0; i < w; i++) for (int k = 0; k < d; k++)
            if (!tillable(level, new BlockPos(x0 + i, y, z0 + k))) return false;
        // the core rectangle fits: nibble its corners and grow the edge outward at random (no square fields)
        java.util.List<BlockPos> ground = new java.util.ArrayList<>();
        for (int[] c : FieldShape.grow(random, w, d, (i, k) -> tillable(level, new BlockPos(x0 + i, y, z0 + k))))
            ground.add(new BlockPos(x0 + c[0], gy, z0 + c[1]));
        // ridges run along the field's long side
        net.minecraft.core.Direction.Axis axis = w >= d ? net.minecraft.core.Direction.Axis.X : net.minecraft.core.Direction.Axis.Z;
        McSlimeBlocks.WILD_TILLED_SOIL.get().layField(level, ground, axis);
        for (BlockPos g : ground) {
            if (random.nextInt(5) == 0) {
                level.setBlock(g.above(), Blocks.AIR.defaultBlockState(), 2);   // a gap here and there
                continue;
            }
            level.setBlock(g.above(), mature, 2);
            if (level.getBlockState(g.above(2)).canBeReplaced() && !level.getBlockState(g.above(2)).isAir())
                level.setBlock(g.above(2), Blocks.AIR.defaultBlockState(), 2);    // the top of a tall-grass tuft we just cut
        }
        return true;
    }

    /**
     * A wild chicken flock's nest (user 2026-12-18: 「生成雞時要有雞窩」): a 2 x 2 {@code chicken_nest} of the biome's style on
     * flat ground, and the flock that lives at it (two or three hens of the biome's breed, sometimes a Roostro or a chick).
     */
    public record ChickenNestFeature(String hen, String rooster, String chick, String style) implements Feature {
        public static final MapCodec<ChickenNestFeature> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
                com.mojang.serialization.Codec.STRING.fieldOf("hen").forGetter(ChickenNestFeature::hen),
                com.mojang.serialization.Codec.STRING.fieldOf("rooster").forGetter(ChickenNestFeature::rooster),
                com.mojang.serialization.Codec.STRING.fieldOf("chick").forGetter(ChickenNestFeature::chick),
                com.mojang.serialization.Codec.STRING.fieldOf("style").forGetter(ChickenNestFeature::style)
        ).apply(inst, ChickenNestFeature::new));

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            com.pryuan.mcslime.block.ChickenNestBlock nest = McSlimeBlocks.CHICKEN_NEST.get();
            BlockPos nw = null;
            for (int t = 0; t < 6 && nw == null; t++) {
                BlockPos c = origin.offset(random.nextInt(5) - 2, 0, random.nextInt(5) - 2);
                for (int dy = 2; dy >= -2; dy--) {
                    BlockPos p = c.above(dy);
                    if (com.pryuan.mcslime.block.ChickenNestBlock.fits(level, p) && isWildSoil(level.getBlockState(p.below()))
                            && !isOnLandmark(level, p)) { nw = p; break; }
                }
            }
            if (nw == null) return false;
            com.pryuan.mcslime.block.ChickenNestBlock.Style st = com.pryuan.mcslime.block.ChickenNestBlock.Style.valueOf(style.toUpperCase(java.util.Locale.ROOT));
            for (int i = 0; i < 4; i++) {   // the tall grass the nest sat in goes too
                BlockPos up = nw.offset(i % 2, 1, i / 2);
                if (level.getBlockState(up).canBeReplaced() && !level.getBlockState(up).isAir()) level.setBlock(up, Blocks.AIR.defaultBlockState(), 2);
            }
            nest.placeNest(level, nw, st);
            spawnFlock(level, random, nw, hen, rooster, chick);
            return true;
        }
    }

    /** The flock at a nest whose north-west block is {@code nw}: 2-3 hens, a rooster one time in three, a chick one time in two. */
    public static void spawnFlock(WorldGenLevel level, RandomSource random, BlockPos nw, String hen, String rooster, String chick) {
        if (!(level instanceof net.minecraft.world.level.ServerLevelAccessor sla)) return;
        java.util.List<String> who = new java.util.ArrayList<>();
        int hens = 2 + random.nextInt(2);
        for (int i = 0; i < hens; i++) who.add(hen);
        if (!rooster.isEmpty() && random.nextInt(3) == 0) who.add(rooster);
        if (!chick.isEmpty() && random.nextInt(2) == 0) who.add(chick);
        for (String id : who) {
            var type = BuiltInRegistries.ENTITY_TYPE.getValue(net.minecraft.resources.Identifier.parse(id));
            var e = type.create(sla.getLevel(), net.minecraft.world.entity.EntitySpawnReason.CHUNK_GENERATION);
            if (!(e instanceof net.minecraft.world.entity.Mob mob)) continue;
            mob.setPersistenceRequired();
            mob.setPos(nw.getX() + 1.0 + (random.nextDouble() - 0.5) * 1.4, nw.getY() + 0.3, nw.getZ() + 1.0 + (random.nextDouble() - 0.5) * 1.4);
            mob.setYRot(random.nextFloat() * 360.0F);
            level.addFreshEntity(mob);
        }
    }

    /** Places a full-grown SR2 fruit tree (up to 7 blocks tall, 5-7 wide) or bush from its FruitTreeSaplingBlock. */
    public record WildFruitTreeFeature(Block block) implements Feature {
        public static final MapCodec<WildFruitTreeFeature> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(WildFruitTreeFeature::block)
        ).apply(inst, WildFruitTreeFeature::new));

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!(block instanceof FruitTreeSaplingBlock sapling)) return false;
            // the four zones' fruit trees stand in planned orchards (PlannedFruitTreesFeature)
            if (com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.kitZone(origin.getX(), origin.getZ()) != null) return false;
            BlockPos spot = null;
            for (int dy = 2; dy >= -2; dy--) {
                BlockPos p = origin.above(dy);
                if (isReplaceableAir(level, p) && isWildSoil(level.getBlockState(p.below()))
                        && !isOnLandmark(level, p)) {
                    spot = p;
                    break;
                }
            }
            if (spot == null) return false;
            // the SR2-shaped trees reach 6 above the sapling (FruitTreeSaplingBlock.TreeShape)
            for (int dy = 0; dy <= 6; dy++) {
                if (!isReplaceableAir(level, spot.above(dy))) return false;
            }
            sapling.growTree(level, spot, random, true);
            return true;
        }
    }

    /**
     * The four zones' wild fruit trees, chunk by chunk, where {@link com.pryuan.mcslime.world.terrain.TreePlan} puts them:
     * orchards of one fruit each, no crown in another's (user, 2026-12-23: 樹的生成會彼此卡到、種得很雜).
     */
    public record PlannedFruitTreesFeature() implements Feature {
        public static final MapCodec<PlannedFruitTreesFeature> CODEC = MapCodec.unit(PlannedFruitTreesFeature::new);
        /** Half the widest fruit tree crown and a block of air (blocks): nothing else's wood or leaves stand this close. */
        public static final int ROOM = 4;

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            boolean[] any = {false};
            com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.fruitTrees(origin.getX() >> 4, origin.getZ() >> 4, t -> {
                BlockPos spot = new BlockPos(t.x(), level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, t.x(), t.z()), t.z());
                if (!isWildSoil(level.getBlockState(spot.below())) || isOnLandmark(level, spot)) return;
                for (int dy = 0; dy <= 6; dy++) {
                    if (!isReplaceableAir(level, spot.above(dy))) return;
                }
                if (!roomForCrown(level, spot)) return;
                Block sapling = BuiltInRegistries.BLOCK.getValue(McSlimeMod.id(t.fruit() + "_sapling"));
                if (!(sapling instanceof FruitTreeSaplingBlock tree)) return;
                tree.growTree(level, spot, RandomSource.create(t.seed()), true);
                any[0] = true;
            });
            return any[0];
        }

        /** No other tree's wood or leaves where the crown will be. */
        public static boolean roomForCrown(WorldGenLevel level, BlockPos spot) {
            for (BlockPos p : BlockPos.betweenClosed(spot.offset(-ROOM, 1, -ROOM), spot.offset(ROOM, 6, ROOM))) {
                int dx = p.getX() - spot.getX(), dz = p.getZ() - spot.getZ();
                if (dx * dx + dz * dz > ROOM * ROOM + 2) continue;   // round, as the crown is: the next tree of the row is 8 away
                BlockState st = level.getBlockState(p);
                if (st.is(BlockTags.LEAVES) || st.is(BlockTags.LOGS)) return false;
            }
            return true;
        }
    }

    /**
     * Places one natural charged SR2 ResourceNodeBlock on solid non-fluid terrain, never within
     * {@link #NODE_SPACING} blocks of another node of any kind (the geyser, mineral and hive features used to land on
     * the same spot, and each placed a pair two blocks apart, so nodes stood in clumps of three or four). A hive hangs
     * from a tree's leaves where one stands close by (SR2's wild hives do), else it stands on the ground.
     */
    public record ResourceNodePatchFeature(Block block) implements Feature {
        /** No two wild nodes closer than this (blocks, horizontally). */
        public static final int NODE_SPACING = 6;
        public static final MapCodec<ResourceNodePatchFeature> CODEC = RecordCodecBuilder.mapCodec(inst -> inst.group(
                BuiltInRegistries.BLOCK.byNameCodec().fieldOf("block").forGetter(ResourceNodePatchFeature::block)
        ).apply(inst, ResourceNodePatchFeature::new));

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (!(block instanceof com.pryuan.mcslime.block.ResourceNodeBlock)) return false;
            BlockState state = block.defaultBlockState().setValue(com.pryuan.mcslime.block.ResourceNodeBlock.CHARGED, true);
            if (((com.pryuan.mcslime.block.ResourceNodeBlock) block).getKind() == com.pryuan.mcslime.block.ResourceNodeBlock.NodeKind.HIVE) {
                BlockPos hang = hangingSpot(level, random, origin);
                if (hang != null) {
                    if (nodeNearby(level, hang)) return false;
                    level.setBlock(hang, state.setValue(com.pryuan.mcslime.block.ResourceNodeBlock.HANGING, true), 2);
                    return true;
                }
            }
            for (int dy = 2; dy >= -2; dy--) {
                BlockPos pos = origin.above(dy);
                BlockState below = level.getBlockState(pos.below());
                if (isReplaceableAir(level, pos) && below.getFluidState().isEmpty() && below.isSolidRender()
                        && flatFooting(level, pos) && !isOnLandmark(level, pos)) {
                    if (nodeNearby(level, pos)) return false;
                    level.setBlock(pos, state, 2);
                    return true;
                }
            }
            return false;
        }

        /** How far round the spot a hive looks for a tree, and how high over the ground it may hang (still in reach of a jump and the Vacpack). */
        public static final int HANG_REACH = 6, HANG_HIGH = 10;

        /**
         * A random spot right under a tree's leaves near {@code origin} with room for the hive's two blocks and at least
         * two open ones under it, or null where no tree stands close by.
         */
        private static BlockPos hangingSpot(WorldGenLevel level, RandomSource random, BlockPos origin) {
            java.util.List<BlockPos> spots = new java.util.ArrayList<>();
            BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
            for (int dx = -HANG_REACH; dx <= HANG_REACH; dx++) {
                for (int dz = -HANG_REACH; dz <= HANG_REACH; dz++) {
                    int open = 0;
                    for (int dy = 0; dy <= HANG_HIGH + 1; dy++) {
                        q.set(origin.getX() + dx, origin.getY() + dy, origin.getZ() + dz);
                        if (isReplaceableAir(level, q)) {
                            open++;
                            continue;
                        }
                        if (open >= 4 && level.getBlockState(q).is(net.minecraft.tags.BlockTags.LEAVES)) {
                            BlockPos p = q.below();
                            if (com.pryuan.mcslime.block.ResourceNodeBlock.canHangAt(level, p) && !isOnLandmark(level, p)) spots.add(p);
                        }
                        open = 0;
                    }
                }
            }
            return spots.isEmpty() ? null : spots.get(random.nextInt(spots.size()));
        }

        /**
         * The node's model is wider than its block, so on a slope part of it hangs in the air (user: 資源點還會在斜的坡上
         * 生成導致他的模型懸空): all eight blocks round its footing must be solid at the same level, with open space
         * above them (no step up or down anywhere under the model).
         */
        private static boolean flatFooting(WorldGenLevel level, BlockPos pos) {
            BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    q.set(pos.getX() + dx, pos.getY() - 1, pos.getZ() + dz);
                    BlockState g = level.getBlockState(q);
                    if (!g.getFluidState().isEmpty() || !g.isSolidRender()) return false;
                    q.set(pos.getX() + dx, pos.getY(), pos.getZ() + dz);
                    if (!isReplaceableAir(level, q)) return false;
                }
            }
            return true;
        }

        /** True when another resource node stands within {@link #NODE_SPACING} blocks of {@code pos}, up to a hanging hive's height over or under it. */
        private static boolean nodeNearby(WorldGenLevel level, BlockPos pos) {
            BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
            for (int dx = -NODE_SPACING; dx <= NODE_SPACING; dx++) {
                for (int dz = -NODE_SPACING; dz <= NODE_SPACING; dz++) {
                    if (dx * dx + dz * dz > NODE_SPACING * NODE_SPACING) continue;
                    for (int dy = -HANG_HIGH - 4; dy <= HANG_HIGH + 4; dy++) {
                        q.set(pos.getX() + dx, pos.getY() + dy, pos.getZ() + dz);
                        if (level.getBlockState(q).getBlock() instanceof com.pryuan.mcslime.block.ResourceNodeBlock) return true;
                    }
                }
            }
            return false;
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
            diag("called: RainbowCalciteArchFeature");
            // route A: on the archipelago's Rainbow island the terrain kit draws the soft rock arches itself
            if (com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.rainbowKitPaints(origin.getX(), origin.getZ())) return false;
            double heading = randomHeading(random);   // span runs along any of 24 directions
            int variant = random.nextInt(3);
            int halfSpan = (variant == 1) ? (10 + random.nextInt(2)) : (8 + random.nextInt(3));
            int archHeight = (variant == 2) ? (14 + random.nextInt(4)) : (11 + random.nextInt(5));
            // Elongated knoll under the whole span: piers stand on raised shoulders of land
            int along = halfSpan + 4;
            BlockPos grounded = groundLandmark(level, random, origin, halfSpan, 4, 7, along, 7, 0.35,
                    2 + random.nextInt(2), heading);
            if (grounded == null) return false;
            origin = grounded;
            BlockState smoothQuartz = Blocks.SMOOTH_QUARTZ.defaultBlockState();
            BlockState calcite = Blocks.CALCITE.defaultBlockState();
            BlockState grass = Blocks.GRASS_BLOCK.defaultBlockState();
            Block[] flowers = {Blocks.PINK_TULIP, Blocks.CORNFLOWER, Blocks.OXEYE_DAISY, Blocks.DANDELION, Blocks.ORANGE_TULIP};
            double phase = random.nextDouble() * Math.PI * 2.0;
            int mirror = random.nextBoolean() ? -1 : 1;   // asymmetric spans can lean either way
            Canvas cv = new Canvas();                      // drawn with the span on local X, then turned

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
                // Rounded tube cross-section instead of a box: columns get lower towards the sides,
                // the underside curves up at the edges, the span sways gently and every edge is ragged.
                int halfWidth = isPier ? 3 : 2;
                int sway = (int) Math.round(Math.sin(t * 0.45 + phase) * 0.9);
                for (int w = -halfWidth - 1; w <= halfWidth + 1; w++) {
                    double f = (w * w) / ((halfWidth + 0.6) * (halfWidth + 0.6));
                    boolean flare = Math.abs(w) == halfWidth + 1;          // pier buttress, ground level only
                    if (flare && !isPier) continue;
                    int dx = t * mirror;
                    int dz = w + sway;
                    int top = flare ? 1 + random.nextInt(3)
                            : outerTop - (int) Math.round(2.6 * f) - (random.nextInt(4) == 0 ? 1 : 0);
                    int startY = (isPier || flare) ? 0 : Math.max(0, innerTop + (int) Math.round(1.8 * f));
                    if (top < startY) continue;
                    boolean rooted = isPier || flare || startY == 0;
                    for (int y = startY; y <= top; y++) {
                        boolean skin = y <= startY || y >= top - 1 || Math.abs(w) >= halfWidth;
                        BlockState mat = skin ? (random.nextInt(5) < 2 ? smoothQuartz : calcite)
                                : (random.nextInt(6) == 0 ? smoothQuartz : calcite);
                        if (y == startY && rooted) cv.anchor(dx, y, dz, mat);   // piers fill down to the ground
                        else cv.set(dx, y, dz, mat);
                    }
                    if (!flare && f < 0.65) {
                        cv.soft(dx, top + 1, dz, grass);
                        if (random.nextInt(3) == 0) cv.soft(dx, top + 2, dz, flowers[random.nextInt(flowers.length)].defaultBlockState());
                    }
                }
            }
            cv.stamp(level, origin, heading);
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
            diag("called: RainbowGroveFeature");
            // route A: the terrain kit plants Rainbow's fruit groves itself, away from the spawn plateau and the routes
            if (com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.rainbowKitPaints(origin.getX(), origin.getZ())) return false;
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin) || isOnLandmark(level, origin)) return false;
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
                    if (isReplaceableAir(level, p) && level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)
                            && !isOnLandmark(level, p)) {
                        spot = p;
                        break;
                    }
                }
                if (spot == null) continue;
                BlockState log = (style == 0 || (style == 1 && i % 2 == 0))
                        ? Blocks.BIRCH_LOG.defaultBlockState()
                        : Blocks.OAK_LOG.defaultBlockState();
                // Persistent: blocks placed with flag 2 never get their DISTANCE recomputed, so default
                // leaves (distance 7) would randomly decay into patchy canopies and stray leaf blocks.
                BlockState leaves = ((style == 2)
                        ? (random.nextBoolean() ? Blocks.FLOWERING_AZALEA_LEAVES.defaultBlockState() : Blocks.AZALEA_LEAVES.defaultBlockState())
                        : (style == 0 || (style == 1 && i % 2 == 0) ? Blocks.BIRCH_LEAVES.defaultBlockState() : Blocks.OAK_LEAVES.defaultBlockState()))
                        .setValue(LeavesBlock.PERSISTENT, true);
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

        private static void placeCanopyLobe(Canvas cv, int cx, int cy, int cz, int rx, int ry, int rz,
                                            BlockState leaves, RandomSource random, boolean weeping) {
            for (int dx = -rx; dx <= rx; dx++) {
                for (int dy = -ry; dy <= ry; dy++) {
                    for (int dz = -rz; dz <= rz; dz++) {
                        double d = (dx * dx) / (double) (rx * rx) + (dy * dy) / (double) (ry * ry) + (dz * dz) / (double) (rz * rz);
                        if (d <= 1.0 && (d < 0.78 || random.nextInt(3) != 0)) {
                            cv.soft(cx + dx, cy + dy, cz + dz, leaves);
                            if (weeping && dy == -ry && d > 0.55 && random.nextInt(3) == 0) {
                                int hang = 1 + random.nextInt(3);
                                for (int h = 1; h <= hang; h++) cv.soft(cx + dx, cy + dy - h, cz + dz, leaves);
                            }
                        }
                    }
                }
            }
        }

        /** Radius of ground each great tree recolours to match its two canopy halves. */
        private static final int PAINT_RADIUS = 20;
        private static final net.minecraft.core.Direction.Axis[] AXES = {
                net.minecraft.core.Direction.Axis.X, net.minecraft.core.Direction.Axis.Y, net.minecraft.core.Direction.Axis.Z};

        /**
         * Two buried blocks under every great trunk let later trees find earlier ones and read which way they
         * face (heading index 0-23, 15 degrees apart). Upper block (origin-2): sideways stripped-birch log/wood
         * on axis X or Z = index % 4. Lower block (origin-3): stripped-birch log/wood on axis X/Y/Z = index / 4.
         * Natural terrain never has stripped birch underground.
         */
        private static BlockState pillar(boolean wood, net.minecraft.core.Direction.Axis axis) {
            return (wood ? Blocks.STRIPPED_BIRCH_WOOD : Blocks.STRIPPED_BIRCH_LOG).defaultBlockState()
                    .setValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS, axis);
        }

        private static void writeMarker(WorldGenLevel level, BlockPos origin, int heading) {
            int a = heading % 4, b = heading / 4;
            level.setBlock(origin.below(2), pillar(a >= 2, (a & 1) == 0 ? AXES[0] : AXES[2]), 2);
            level.setBlock(origin.below(3), pillar(b >= 3, AXES[b % 3]), 2);
        }

        /** Heading index stored at a marker, or -1 when {@code upper} is not a great-tree marker. */
        private static int readMarker(BlockState upper, BlockState lower) {
            boolean log = upper.is(Blocks.STRIPPED_BIRCH_LOG), wood = upper.is(Blocks.STRIPPED_BIRCH_WOOD);
            if (!log && !wood) return -1;
            var axis = upper.getValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS);
            if (axis == net.minecraft.core.Direction.Axis.Y) return -1;
            int a = (axis == net.minecraft.core.Direction.Axis.Z ? 1 : 0) + (wood ? 2 : 0);
            boolean lLog = lower.is(Blocks.STRIPPED_BIRCH_LOG), lWood = lower.is(Blocks.STRIPPED_BIRCH_WOOD);
            if (!lLog && !lWood) return a * 6;          // older single-block marker: quarter turns
            var lAxis = lower.getValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS);
            int b = (lAxis == AXES[0] ? 0 : lAxis == AXES[1] ? 1 : 2) + (lWood ? 3 : 0);
            return b * 4 + a;
        }

        private static double headingAngle(int heading) {
            return heading * Math.PI / 12.0;
        }

        /** A great tree's trunk centre and the unit vector pointing to its pink side. */
        private record TreeAxis(double cx, double cz, double px, double pz) {
            static TreeAxis of(int x, int z, double angle) {
                double[] c = rotVecA(0.5, 0.5, angle);      // centre of the local 2x2 trunk (blocks 0..1)
                double[] p = rotVecA(-1.0, 0.0, angle);     // pink canopy is on local -X
                return new TreeAxis(x + 0.5 + c[0], z + 0.5 + c[1], p[0], p[1]);
            }
            double dist(int x, int z) { return Math.hypot(x + 0.5 - cx, z + 0.5 - cz); }
            double pinkness(int x, int z) { return (x + 0.5 - cx) * px + (z + 0.5 - cz) * pz; }
        }

        /** Great trees already generated within reach of this one. */
        private static java.util.List<TreeAxis> findOtherTrees(WorldGenLevel level, BlockPos origin) {
            java.util.List<TreeAxis> found = new java.util.ArrayList<>();
            int cx = (origin.getX() >> 4) << 4, cz = (origin.getZ() >> 4) << 4;
            BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
            for (int x = Math.max(origin.getX() - 22, cx - 16); x <= Math.min(origin.getX() + 22, cx + 31); x++) {
                for (int z = Math.max(origin.getZ() - 22, cz - 16); z <= Math.min(origin.getZ() + 22, cz + 31); z++) {
                    if (x == origin.getX() && z == origin.getZ()) continue;
                    for (int y = origin.getY() - 16; y <= origin.getY() + 12; y++) {
                        BlockState upper = level.getBlockState(m.set(x, y, z));
                        if (!upper.is(Blocks.STRIPPED_BIRCH_LOG) && !upper.is(Blocks.STRIPPED_BIRCH_WOOD)) continue;
                        int h = readMarker(upper, level.getBlockState(m.set(x, y - 1, z)));
                        if (h >= 0) {
                            found.add(TreeAxis.of(x, z, headingAngle(h)));
                            break;
                        }
                    }
                }
            }
            return found;
        }

        /**
         * Splits the Starlight ground by the trees' leaf colours: pink on each tree's pink-canopy side,
         * blue on its blue side, at whatever angle the tree stands. Where another great tree is close, each
         * column belongs to the nearer trunk and a dithered band around the midpoint blends the two; with no
         * neighbour the colouring fades out with distance so it melts into the surrounding grass.
         */
        private static void paintGround(WorldGenLevel level, BlockPos origin, double angle, RandomSource random) {
            BlockState pink = McSlimeBlocks.STARLIGHT_PINK_GRASS.get().defaultBlockState();
            BlockState blue = McSlimeBlocks.STARLIGHT_BLUE_GRASS.get().defaultBlockState();
            java.util.List<TreeAxis> others = findOtherTrees(level, origin);
            TreeAxis self = TreeAxis.of(origin.getX(), origin.getZ(), angle);
            for (int dx = -PAINT_RADIUS; dx <= PAINT_RADIUS; dx++) {
                for (int dz = -PAINT_RADIUS; dz <= PAINT_RADIUS; dz++) {
                    int x = origin.getX() + dx, z = origin.getZ() + dz;
                    double dSelf = self.dist(x, z);
                    if (dSelf > PAINT_RADIUS) continue;
                    TreeAxis owner = self;
                    TreeAxis nearest = null;
                    double dOther = Double.MAX_VALUE;
                    for (TreeAxis o : others) {
                        double d = o.dist(x, z);
                        if (d < dOther) { dOther = d; nearest = o; }
                    }
                    if (nearest != null) {
                        double gap = dSelf - dOther;                 // > 0: the other trunk is nearer
                        double pSelf = Mth.clamp(0.5 - gap / 5.0, 0.0, 1.0);   // ~5-block blend band at the midpoint
                        if (random.nextDouble() >= pSelf) owner = nearest;
                    } else if (dSelf > 10 && random.nextDouble() > 1.0 - (dSelf - 10) / (PAINT_RADIUS - 10.0)) {
                        continue;                                    // fade out into the natural colouring
                    }
                    int g = groundY(level, x, z, origin.getY());
                    if (g == WATER) continue;
                    BlockPos gp = new BlockPos(x, g, z);
                    BlockState st = level.getBlockState(gp);
                    if (!st.is(pink.getBlock()) && !st.is(blue.getBlock())) continue;
                    double side = owner.pinkness(x, z);
                    if (Math.abs(side) < 1.5) side += random.nextDouble() - 0.5;   // soft seam under the trunk
                    level.setBlock(gp, side > 0 ? pink : blue, 2);
                }
            }
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            diag("called: StarlightGreatTreeFeature");
            // route A M3: the Starlight kit grows its own trees (cherry wood, side-coloured leaves); these stripped-birch
            // trees floated their crowns over its cliffs and repainted its pink / blue ground
            if (com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.starlightKitPaints(origin.getX(), origin.getZ())) return false;
            // Great trees crown a gentle knoll; the canopy (~13) and ground paint (20) must stay writable
            origin = clampToWritable(origin, PAINT_RADIUS + 1, PAINT_RADIUS + 1);
            BlockPos grounded = groundLandmark(level, random, origin, 3, 3, 6, 8, 8, 0.35, 2 + random.nextInt(2));
            if (grounded == null) return false;
            origin = grounded;
            int heading = random.nextInt(24);               // any of 24 directions, 45-degree diagonals included
            double angle = headingAngle(heading);
            writeMarker(level, origin, heading);
            paintGround(level, origin, angle, random);
            int variant = random.nextInt(3);
            BlockState trunk = Blocks.STRIPPED_BIRCH_LOG.defaultBlockState();
            BlockState pinkLeaves = McSlimeBlocks.STARLIGHT_PINK_LEAVES.get().defaultBlockState();
            BlockState blueLeaves = McSlimeBlocks.STARLIGHT_BLUE_LEAVES.get().defaultBlockState();
            int trunkH = (variant == 2 ? 9 : 11) + random.nextInt(4);
            Canvas cv = new Canvas();

            // Flared root base, anchored down to the ground
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) <= 2) cv.anchor(dx, 0, dz, trunk);
                }
            }
            if (variant == 1) {
                cv.set(2, 0, 1, Blocks.AMETHYST_BLOCK.defaultBlockState());
                cv.set(-2, 0, -1, Blocks.AMETHYST_BLOCK.defaultBlockState());
            }

            // Smooth twisting 2x2 trunk — track exact top X so branches connect seamlessly with zero gap!
            int topX = 0;
            for (int y = 0; y < trunkH; y++) {
                int twistX = (int) Math.round(Math.sin(y * 0.40) * (variant == 2 ? 0.8 : 1.3));
                topX = twistX;
                for (int dx = 0; dx <= 1; dx++) {
                    for (int dz = 0; dz <= 1; dz++) cv.set(twistX + dx, y, dz, trunk);
                }
            }

            // Seamless forks from (topX, trunkH-1) outward to pink (local -X) and blue (local +X)
            int branchLen = (variant == 2) ? 6 : 5;
            for (int step = 0; step <= branchLen; step++) {
                int by = trunkH - 1 + (variant == 2 ? (step / 2) : step);
                cv.set(topX - step, by, 0, trunk);
                cv.set(topX - step, by + 1, 0, trunk);
                cv.set(topX + 1 + step, by, 0, trunk);
                cv.set(topX + 1 + step, by + 1, 0, trunk);
            }

            boolean weeping = (variant == 2);
            int endY = trunkH + (variant == 2 ? (branchLen / 2) : branchLen);
            int big = variant == 2 ? 6 : 5;
            placeCanopyLobe(cv, topX - branchLen, endY, 0, big, 3, 5, pinkLeaves, random, weeping);
            placeCanopyLobe(cv, topX + 1 + branchLen, endY, 0, big, 3, 5, blueLeaves, random, weeping);
            if (variant == 1) {
                // Extra elevated spiral crown tier
                placeCanopyLobe(cv, topX - 2, endY + 3, 2, 4, 2, 4, pinkLeaves, random, false);
                placeCanopyLobe(cv, topX + 3, endY + 3, -2, 4, 2, 4, blueLeaves, random, false);
            } else {
                placeCanopyLobe(cv, topX - 3, endY + 2, 1, 4, 2, 4, pinkLeaves, random, false);
                placeCanopyLobe(cv, topX + 4, endY + 2, -1, 4, 2, 4, blueLeaves, random, false);
            }
            cv.stamp(level, origin, angle);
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
            diag("called: StarlightZoneTreeFeature");
            if (com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.starlightKitPaints(origin.getX(), origin.getZ())) return false;
            if (!hasSolidGround(level, origin) || !isReplaceableAir(level, origin) || isOnLandmark(level, origin)) return false;
            BlockState ground = level.getBlockState(origin.below());
            boolean isPink = ground.is(McSlimeBlocks.STARLIGHT_PINK_GRASS.get());
            boolean isBlue = ground.is(McSlimeBlocks.STARLIGHT_BLUE_GRASS.get());
            if (!isPink && !isBlue) return false;

            int style = random.nextInt(3);
            double heading = randomHeading(random);    // trunks lean any of 24 ways, diagonals included
            Canvas cv = new Canvas();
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
                // the foot fills down to the ground: turned by the heading it can land a column over, above lower ground
                if (y == 0) cv.anchor(ox, y, 0, trunk);
                else cv.set(ox, y, 0, trunk);
            }
            // Top canopy
            int rad = (style == 2) ? 2 : 3;
            for (int dx = -rad; dx <= rad; dx++) {
                for (int dz = -rad; dz <= rad; dz++) {
                    for (int dy = 0; dy <= 2; dy++) {
                        double r = (dy == 2) ? (rad - 0.9) : (rad + 0.2);
                        if (Math.hypot(dx, dz) <= r) {
                            cv.soft(topX + dx, h + dy - 1, dz, leaves);
                        }
                    }
                }
            }
            // Extra mid-tier canopy on style 1 (Tall Twin-Tier)
            if (style == 1) {
                for (int dx = -2; dx <= 2; dx++) {
                    for (int dz = -2; dz <= 2; dz++) {
                        if (Math.hypot(dx, dz) <= 2.2) {
                            cv.soft(dx, h - 3, dz, leaves);
                        }
                    }
                }
            }
            cv.stamp(level, origin, heading);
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
            diag("called: StarlightCrystalSpireFeature");
            if (com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.starlightKitPaints(origin.getX(), origin.getZ())) return false;
            BlockPos grounded = groundLandmark(level, random, origin, 2, 2, 4, 5, 5, 0.4, 1 + random.nextInt(2));
            if (grounded == null) return false;
            origin = grounded;
            // Crystal spires grow straight out of the grass: an amethyst root cluster, no calcite plinth
            BlockState amethyst = Blocks.AMETHYST_BLOCK.defaultBlockState();
            BlockState budding = Blocks.BUDDING_AMETHYST.defaultBlockState();
            BlockState cluster = Blocks.AMETHYST_CLUSTER.defaultBlockState();
            BlockState calcite = amethyst;   // spire base block (kept name for the loop below)
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    BlockPos base = origin.offset(dx, -1, dz);       // sunk into the ground, flush with the grass
                    level.setBlock(base, (dx == 0 && dz == 0) ? budding : amethyst, 2);
                    anchorColumn(level, base, amethyst, DEEP_ANCHOR);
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
            BlockState smoothSandstone = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
            for (int dx = -rx; dx <= rx; dx++) {
                for (int dz = -rz; dz <= rz; dz++) {
                    double edge = (dx * dx) / (double) (rx * rx) + (dz * dz) / (double) (rz * rz);
                    if (edge > 1.15) continue;
                    // Every tier fills down to whatever is under it (ground or the tier below),
                    // so offset upper tiers never leave an overhanging, floating lip.
                    anchorColumn(level, center.offset(dx, 0, dz), rock, anchor ? DEEP_ANCHOR : 40);   // overhangs become cliff faces
                    for (int dy = 0; dy < h; dy++) {
                        if (edge > 0.85 && dy == h - 1) continue;
                        // smooth-sandstone liner under the cap marks it as a landmark roof
                        BlockState mat = (dy == h - 1 && edge <= 0.78) ? smoothSandstone : rock;
                        level.setBlock(center.offset(dx, dy, dz), mat, 2);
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

        /** Puts flame cypresses on random ember-grass ledges of a formation (never mid-air). */
        private static void dressLedges(WorldGenLevel level, BlockPos origin, int reach, int top, int count, RandomSource random) {
            BlockState emberGrass = McSlimeBlocks.EMBER_GRASS.get().defaultBlockState();
            for (int i = 0, placed = 0; i < count * 6 && placed < count; i++) {
                int x = origin.getX() + random.nextInt(reach * 2 + 1) - reach;
                int z = origin.getZ() + random.nextInt(reach * 2 + 1) - reach;
                for (int y = origin.getY() + top; y > origin.getY(); y--) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (level.getBlockState(p.below()).is(emberGrass.getBlock()) && isReplaceableAir(level, p)
                            && isReplaceableAir(level, p.above(2))) {
                        placeFlameCypress(level, p, random);
                        placed++;
                        break;
                    }
                    if (!level.getBlockState(p).isAir()) break;
                }
            }
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            diag("called: EmberBoulderStackFeature");
            // route A M2: towers, gates, terraces and ice spires are gone; the zone kit draws this land itself
            if (com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.m2KitPaints(origin.getX(), origin.getZ())) return false;
            // the charred volcanic highland is mostly bare: only one in four placements there builds a tower
            if (level.getBiome(origin).is(RainbowIslandBiomes.EMBER_VALLEY_VOLCANO) && random.nextInt(4) != 0) return false;
            // 0-2: tower / gate / mesa terraces; 3-4: mountain-building massif (SR2 Ember Valley ridges)
            int variant = random.nextInt(5);
            boolean massif = variant >= 3;
            double heading = randomHeading(random);    // faces any of 24 directions
            BlockPos grounded = massif
                    ? groundLandmark(level, random, origin, 10, 10, 9, 15, 15, 0.55, 2 + random.nextInt(3))
                    : groundLandmark(level, random, origin, 7, 7, 6, 11, 11, 0.45, 2 + random.nextInt(2));
            if (grounded == null) return false;
            origin = grounded;
            BlockState sandstone = Blocks.SMOOTH_SANDSTONE.defaultBlockState();
            BlockState dripstone = Blocks.DRIPSTONE_BLOCK.defaultBlockState();
            BlockState andesite = Blocks.ANDESITE.defaultBlockState();
            BlockState terracotta = Blocks.DYED_TERRACOTTA.orange().defaultBlockState();
            BlockState emberGrass = McSlimeBlocks.EMBER_GRASS.get().defaultBlockState();

            if (massif) {
                // Mountain-building massif: 5-7 shrinking, drifting tiers with lobed outlines, banded strata,
                // an off-centre summit and cypress-dotted ledges. Wide (up to ~25 blocks) and 20-30 tall.
                BlockState[] strata = {sandstone, terracotta, dripstone, sandstone, andesite, terracotta, sandstone};
                int tiers = 5 + random.nextInt(3);
                int rx = 9 + random.nextInt(3);
                int rz = 7 + random.nextInt(3);
                int curY = 0, ox = 0, oz = 0;
                int driftX = random.nextBoolean() ? 1 : -1;
                int driftZ = random.nextInt(3) - 1;
                for (int t = 0; t < tiers && rx >= 2 && rz >= 2; t++) {
                    int h = 3 + random.nextInt(3) + (t == 0 ? 1 : 0);
                    BlockState rock = strata[t % strata.length];
                    placeBoulderTier(level, rotA(origin, ox, curY, oz, heading), rx, rz, h, rock, emberGrass, t == 0, random);
                    // a side lobe breaks up the ellipse so each ridge reads as eroded rock, not a cake layer
                    int lx = (random.nextBoolean() ? 1 : -1) * Math.max(1, rx - 2);
                    int lz = random.nextInt(3) - 1;
                    placeBoulderTier(level, rotA(origin, ox + lx, curY, oz + lz, heading), Math.max(2, rx / 2), Math.max(2, rz / 2),
                            h - random.nextInt(2), rock, emberGrass, t == 0, random);
                    curY += h;
                    rx -= 1 + random.nextInt(2);
                    rz -= 1 + random.nextInt(2);
                    ox = Mth.clamp(ox + driftX * random.nextInt(2), -3, 3);   // summit drifts, but stays writable
                    oz = Mth.clamp(oz + driftZ * random.nextInt(2), -3, 3);
                }
                dressLedges(level, origin, 11, curY + 2, 4 + random.nextInt(3), random);
            } else if (variant == 1) {
                // Twin Leaning Boulder Gate
                placeBoulderTier(level, rotA(origin, -4, 0, 0, heading), 4, 4, 5, sandstone, emberGrass, true, random);
                placeBoulderTier(level, rotA(origin, -3, 5, 0, heading), 3, 3, 4, dripstone, emberGrass, false, random);
                placeBoulderTier(level, rotA(origin, -3, 9, 0, heading), 2, 2, 3, terracotta, emberGrass, false, random);
                placeFlameCypress(level, rotA(origin, -3, 13, 0, heading), random);

                placeBoulderTier(level, rotA(origin, 4, 0, 1, heading), 4, 4, 6, andesite, emberGrass, true, random);
                placeBoulderTier(level, rotA(origin, 3, 6, 1, heading), 3, 3, 5, sandstone, emberGrass, false, random);
                placeFlameCypress(level, rotA(origin, 3, 12, 1, heading), random);
            } else if (variant == 2) {
                // Broad Stepped Mesa Terraces (4 wide offset ledges)
                placeBoulderTier(level, origin, 7, 5, 4, sandstone, emberGrass, true, random);
                placeBoulderTier(level, rotA(origin, 2, 4, -1, heading), 5, 4, 4, terracotta, emberGrass, false, random);
                placeBoulderTier(level, rotA(origin, -1, 8, 1, heading), 4, 3, 3, dripstone, emberGrass, false, random);
                placeBoulderTier(level, rotA(origin, -2, 11, 1, heading), 2, 2, 3, andesite, emberGrass, false, random);
                dressLedges(level, origin, 7, 16, 3 + random.nextInt(2), random);
            } else {
                // Tall Stacked Stone Tower (3-5 tiers)
                int tiers = 3 + random.nextInt(3);
                int curY = 0, ox = 0, oz = 0;
                for (int t = 0; t < tiers; t++) {
                    int rx = Math.max(2, 5 - t + random.nextInt(2));
                    int rz = Math.max(2, 5 - t + random.nextInt(2));
                    int h = 3 + random.nextInt(3);
                    BlockState rock = (t % 2 == 0) ? sandstone : (random.nextBoolean() ? dripstone : terracotta);
                    placeBoulderTier(level, rotA(origin, ox, curY, oz, heading), rx, rz, h, rock, emberGrass, t == 0, random);
                    curY += h;
                    ox += random.nextInt(3) - 1;
                    oz += random.nextInt(3) - 1;
                }
                placeFlameCypress(level, rotA(origin, ox, curY + 1, oz, heading), random);
            }
            return true;
        }
    }

    /** 3C. Ember Valley: small clumps of 1-3 flame cypresses growing on the open ember grass. */
    public record EmberCypressFeature() implements Feature {
        public static final MapCodec<EmberCypressFeature> CODEC = MapCodec.unit(EmberCypressFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            diag("called: EmberCypressFeature");
            // route A M2: the Ember kit grows its own amber cypresses; this older one was a stick of leaves on acacia
            if (com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.m2KitPaints(origin.getX(), origin.getZ())) return false;
            Block emberGrass = McSlimeBlocks.EMBER_GRASS.get();
            int target = 1 + random.nextInt(3);
            int placed = 0;
            for (int i = 0; i < 8 && placed < target; i++) {
                BlockPos base = (i == 0) ? origin : origin.offset(random.nextInt(7) - 3, 0, random.nextInt(7) - 3);
                for (int dy = 2; dy >= -2; dy--) {
                    BlockPos p = base.above(dy);
                    if (isReplaceableAir(level, p) && level.getBlockState(p.below()).is(emberGrass)
                            && !isOnLandmark(level, p) && isReplaceableAir(level, p.above(3))) {
                        EmberBoulderStackFeature.placeFlameCypress(level, p, random);
                        placed++;
                        break;
                    }
                }
            }
            return placed > 0;
        }
    }

    /** 3B. Ember Valley: Terralith Yellowstone-style stepped geothermal hot-spring pool. */
    public record GeothermalPoolFeature() implements Feature {
        public static final MapCodec<GeothermalPoolFeature> CODEC = MapCodec.unit(GeothermalPoolFeature::new);

        @Override
        public MapCodec<? extends Feature> codec() { return CODEC; }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            if (origin.getY() < 68) return false;
            // route A M2: calcite-and-yellow-terracotta hot springs are not SR2's Ember Valley; its kit draws the land there
            if (com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.m2KitPaints(origin.getX(), origin.getZ())) return false;
            int radius = 3 + random.nextInt(2);
            // Pools need level ground: sit them on a low terrace so the rim and water never spill or hang
            BlockPos grounded = groundLandmark(level, random, origin, radius + 1, radius + 1, 2,
                    radius + 5, radius + 5, (radius + 1.0) / (radius + 5.0), 1);
            if (grounded == null) return false;
            origin = grounded;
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
                        anchorColumn(level, rimPos, calcite, DEEP_ANCHOR);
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

        /** One lobed, snow-capped tier of a glacial massif; every column fills down to what is below it. */
        private static void placeGlacierTier(WorldGenLevel level, BlockPos center, int rx, int rz, int h, RandomSource random) {
            BlockState frozenStone = McSlimeBlocks.FROZEN_STONE.get().defaultBlockState();
            BlockState glacierStone = McSlimeBlocks.ICY_GLACIER_STONE.get().defaultBlockState();
            BlockState packedIce = Blocks.PACKED_ICE.defaultBlockState();
            BlockState snowBlock = Blocks.SNOW_BLOCK.defaultBlockState();
            double lobeA = random.nextDouble() * Math.PI * 2.0;
            for (int dx = -rx - 2; dx <= rx + 2; dx++) {
                for (int dz = -rz - 2; dz <= rz + 2; dz++) {
                    double ang = Math.atan2(dz, dx);
                    double r = 1.0 + 0.18 * Math.sin(ang * 3.0 + lobeA) + 0.08 * Math.sin(ang * 5.0 - lobeA);  // eroded outline
                    double edge = ((dx * dx) / (double) (rx * rx) + (dz * dz) / (double) (rz * rz)) / (r * r);
                    if (edge > 1.0) continue;
                    BlockPos base = center.offset(dx, 0, dz);
                    anchorColumn(level, base, frozenStone, DEEP_ANCHOR);   // overhangs become ice cliffs; 16 deep (was 40) keeps chunk gen light
                    int top = h - (edge > 0.8 ? random.nextInt(2) : 0);
                    for (int dy = 0; dy < top; dy++) {
                        BlockState mat = (dy % 4 == 2) ? glacierStone : (edge > 0.85 && random.nextInt(5) == 0 ? packedIce : frozenStone);
                        level.setBlock(base.above(dy), mat, 2);
                    }
                    if (isReplaceableAir(level, base.above(top))) level.setBlock(base.above(top), snowBlock, 2);
                }
            }
        }

        /** Mountain-building glacial massif: stacked drifting tiers crowned with leaning blue-ice shards. */
        private static void placeGlacialMassif(WorldGenLevel level, BlockPos origin, RandomSource random) {
            int tiers = 5 + random.nextInt(3);
            int rx = 9 + random.nextInt(3);
            int rz = 7 + random.nextInt(3);
            int curY = 0, ox = 0, oz = 0;
            int driftX = random.nextBoolean() ? 1 : -1;
            int driftZ = random.nextInt(3) - 1;
            for (int t = 0; t < tiers && rx >= 2 && rz >= 2; t++) {
                int h = 3 + random.nextInt(3) + (t == 0 ? 1 : 0);
                placeGlacierTier(level, origin.offset(ox, curY, oz), rx, rz, h, random);
                curY += h;
                rx -= 1 + random.nextInt(2);
                rz -= 1 + random.nextInt(2);
                ox = Mth.clamp(ox + driftX * random.nextInt(2), -3, 3);
                oz = Mth.clamp(oz + driftZ * random.nextInt(2), -3, 3);
            }
            // crown: 2-4 leaning ice shards rising from the summit snowfield
            BlockState blueIce = Blocks.BLUE_ICE.defaultBlockState();
            BlockState packedIce = Blocks.PACKED_ICE.defaultBlockState();
            int shards = 2 + random.nextInt(3);
            for (int s = 0; s < shards; s++) {
                int sx = ox + random.nextInt(5) - 2, sz = oz + random.nextInt(5) - 2;
                int len = 5 + random.nextInt(6);
                int lx = random.nextInt(3) - 1, lz = random.nextInt(3) - 1;
                for (int y = 0; y < len; y++) {
                    BlockPos p = origin.offset(sx + (y * lx) / 3, curY + y, sz + (y * lz) / 3);
                    level.setBlock(p, y < len - 2 ? packedIce : blueIce, 2);
                    if (y < len / 2) level.setBlock(p.east(), blueIce, 2);
                }
            }
        }

        @Override
        public boolean place(WorldGenLevel level, ChunkGenerator generator, RandomSource random, BlockPos origin) {
            diag("called: GlacialIceSpireFeature");
            // route A M2: towers, gates, terraces and ice spires are gone; the zone kit draws this land itself
            if (com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.m2KitPaints(origin.getX(), origin.getZ())) return false;
            double heading = randomHeading(random);   // glacier arches face any of 24 directions
            int variant = random.nextInt(5);
            if (variant >= 3) {
                // Powderfall's mountains are stacked landmarks: a wide glacial massif on a snowy shoulder
                BlockPos grounded = groundLandmark(level, random, origin, 10, 10, 9, 15, 15, 0.55, 2 + random.nextInt(3));
                if (grounded == null) return false;
                placeGlacialMassif(level, grounded, random);
                return true;
            }
            int halfSpan = (variant == 1) ? (8 + random.nextInt(2)) : (6 + random.nextInt(3));
            int mirror = random.nextBoolean() ? -1 : 1;   // the wave hook can curl either way
            Canvas cv = new Canvas();
            int height = 15 + random.nextInt(6);
            // Glacier mountains rise out of a broad snowy shoulder of raised land
            int along = halfSpan + 5;
            BlockPos grounded = groundLandmark(level, random, origin, halfSpan, 3, 8, along, 7, 0.4,
                    3 + random.nextInt(2), heading);
            if (grounded == null) return false;
            origin = grounded;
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
                    int dx = t * mirror;
                    int dz = w;
                    int startY = isGroundedPier ? 0 : Math.max(0, hollowCeiling);
                    boolean rooted = isGroundedPier || startY == 0;
                    for (int y = startY; y <= crestY; y++) {
                        BlockState mat;
                        if (y >= crestY - 2) mat = blueIce;
                        else if (y >= crestY - 5) mat = glacierStone;
                        else mat = (Math.abs(w) == halfW) ? packedIce : frozenStone;
                        if (y == startY && rooted) cv.anchor(dx, y, dz, mat);
                        else cv.set(dx, y, dz, mat);
                    }
                    if (!isGroundedPier && hollowCeiling > 4 && Math.abs(w) <= 1 && random.nextInt(4) == 0) {
                        int icicleLen = 2 + random.nextInt(4);
                        for (int ic = 1; ic <= icicleLen; ic++) {
                            if (hollowCeiling - ic <= 1) break;
                            cv.set(dx, hollowCeiling - ic, dz, packedIce);
                        }
                    }
                }
            }
            cv.stamp(level, origin, heading);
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
                    anchorColumn(level, center.offset(dx, 0, dz), frozenStone, anchor ? DEEP_ANCHOR : 6);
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
            diag("called: FrozenCubeBoulderFeature");
            // route A M2: towers, gates, terraces and ice spires are gone; the zone kit draws this land itself
            if (com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.m2KitPaints(origin.getX(), origin.getZ())) return false;
            BlockPos grounded = groundLandmark(level, random, origin, 5, 5, 5, 8, 8, 0.5, 1 + random.nextInt(2));
            if (grounded == null) return false;
            origin = grounded;
            int variant = random.nextInt(4);
            double heading = randomHeading(random);    // faces any of 24 directions

            if (variant == 1) {
                placeCube(level, origin, 4, true, random);
                placeCube(level, rotA(origin, 3, 0, random.nextInt(3) - 1, heading), 3, true, random);
            } else if (variant == 2) {
                placeCube(level, origin, 4, true, random);
                placeCube(level, rotA(origin, 1, 4, -1, heading), 3, false, random);
            } else if (variant == 3) {
                // Stacked cube cairn: 3-4 shrinking blocks piled into a small bluff
                placeCube(level, origin, 6, true, random);
                placeCube(level, rotA(origin, 1, 6, 0, heading), 5, false, random);
                placeCube(level, rotA(origin, 0, 11, 1, heading), 3, false, random);
                if (random.nextBoolean()) placeCube(level, rotA(origin, -3, 0, 2, heading), 4, true, random);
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
