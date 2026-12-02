package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * SR2 fruit tree sapling that grows into a compact 4-5 block tall slender-trunk tree
 * matching Partner's TREE_SHAPES specification in docs/art_spec_v7/foods/paint_foods.py.
 */
public class FruitTreeSaplingBlock extends Block implements BonemealableBlock {
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 12.0, 14.0);

    public enum CanopyLayerKind { SQUARE, PLUS, CENTER }

    public record CanopyLayer(int y, CanopyLayerKind kind) {}

    public enum TreeShape {
        // Exact per-species 3x3 compact tree profiles from paint_foods.py TREE_SHAPES
        POGOFRUIT(3, List.of(
                new CanopyLayer(2, CanopyLayerKind.SQUARE),
                new CanopyLayer(3, CanopyLayerKind.PLUS),
                new CanopyLayer(4, CanopyLayerKind.CENTER))),
        MINT_MANGO(4, List.of(
                new CanopyLayer(3, CanopyLayerKind.SQUARE),
                new CanopyLayer(4, CanopyLayerKind.PLUS))),
        CUBERRY(2, List.of(
                new CanopyLayer(1, CanopyLayerKind.SQUARE),
                new CanopyLayer(2, CanopyLayerKind.SQUARE),
                new CanopyLayer(3, CanopyLayerKind.PLUS))),
        POMEGRANITE(5, List.of(
                new CanopyLayer(2, CanopyLayerKind.PLUS),
                new CanopyLayer(3, CanopyLayerKind.SQUARE),
                new CanopyLayer(5, CanopyLayerKind.PLUS))),
        PHASE_LEMON(3, List.of(
                new CanopyLayer(2, CanopyLayerKind.PLUS),
                new CanopyLayer(3, CanopyLayerKind.SQUARE),
                new CanopyLayer(4, CanopyLayerKind.PLUS))),
        PRICKLE_PEAR(3, List.of(
                new CanopyLayer(2, CanopyLayerKind.SQUARE),
                new CanopyLayer(3, CanopyLayerKind.SQUARE),
                new CanopyLayer(4, CanopyLayerKind.PLUS))),
        POLARICHERRY(2, List.of(
                new CanopyLayer(1, CanopyLayerKind.PLUS),
                new CanopyLayer(2, CanopyLayerKind.SQUARE),
                new CanopyLayer(3, CanopyLayerKind.PLUS))),
        // SR1 Ogden's Wilds low rounded Kookadoba Bush (1-block woody core wrapped in a lush bush mound)
        KOOKADOBA(1, List.of(
                new CanopyLayer(0, CanopyLayerKind.PLUS),
                new CanopyLayer(1, CanopyLayerKind.SQUARE),
                new CanopyLayer(2, CanopyLayerKind.CENTER)));

        public final int trunkHeight;
        public final List<CanopyLayer> layers;

        TreeShape(int trunkHeight, List<CanopyLayer> layers) {
            this.trunkHeight = trunkHeight;
            this.layers = layers;
        }
    }

    private final Supplier<? extends Block> logBlock;
    private final Supplier<FruitingLeavesBlock> leavesBlock;
    private final TreeShape shape;
    @Nullable
    private final Supplier<HangingFruitBlock> hangingFruit;

    public FruitTreeSaplingBlock(
            Supplier<? extends Block> logBlock,
            Supplier<FruitingLeavesBlock> leavesBlock,
            TreeShape shape,
            @Nullable Supplier<HangingFruitBlock> hangingFruit,
            Properties properties) {
        super(properties.noCollision().randomTicks().instabreak());
        this.logBlock = logBlock;
        this.leavesBlock = leavesBlock;
        this.shape = shape;
        this.hangingFruit = hangingFruit;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    public boolean isBush() {
        return this.shape == TreeShape.KOOKADOBA;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        if (below.getBlock() instanceof NutrientSoilBlock) {
            return isBush() || !hasAnotherFruitTreeInGarden(level, pos);
        }
        return below.is(BlockTags.DIRT) || below.is(Blocks.FARMLAND) || below.is(Blocks.SAND) || below.is(Blocks.RED_SAND);
    }

    /**
     * Each connected Nutrient Soil garden plot can hold at most ONE fruit tree (sapling or grown trunk).
     * Bushes (like Kookadoba) are exempt from the single-tree limit.
     */
    public static boolean hasAnotherFruitTreeInGarden(LevelReader level, BlockPos ignorePos) {
        BlockPos startSoil = ignorePos.below();
        if (!(level.getBlockState(startSoil).getBlock() instanceof NutrientSoilBlock)) {
            return false;
        }
        Set<BlockPos> visited = new HashSet<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        visited.add(startSoil);
        queue.add(startSoil);
        int limit = 100;
        while (!queue.isEmpty() && visited.size() <= limit) {
            BlockPos soil = queue.poll();
            BlockPos above = soil.above();
            if (!above.equals(ignorePos)) {
                Block aboveBlock = level.getBlockState(above).getBlock();
                if ((aboveBlock instanceof FruitTreeSaplingBlock sap && !sap.isBush())
                        || (aboveBlock instanceof FruitTreeLogBlock && aboveBlock != com.pryuan.mcslime.registry.McSlimeBlocks.KOOKADOBA_LOG.get())) {
                    return true;
                }
            }
            BlockPos[] neighbors = {soil.north(), soil.south(), soil.east(), soil.west()};
            for (BlockPos n : neighbors) {
                if (!visited.contains(n) && level.getBlockState(n).getBlock() instanceof NutrientSoilBlock) {
                    visited.add(n);
                    queue.add(n);
                }
            }
        }
        return false;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (random.nextInt(5) == 0) {
            growTree(level, pos, random);
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return random.nextFloat() < 0.7F;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        growTree(level, pos, random);
    }

    public void growTree(WorldGenLevel level, BlockPos origin, RandomSource random) {
        FruitingLeavesBlock leaves = leavesBlock.get();
        if (this.shape == TreeShape.KOOKADOBA) {
            // Pineapple-like tropical rosette plant growing straight from the ground
            int initialAge = 2 + random.nextInt(2);
            level.setBlock(origin, leaves.defaultBlockState().setValue(FruitingLeavesBlock.AGE, initialAge), 3);
            return;
        }
        BlockState trunkState = logBlock.get().defaultBlockState();

        // Collect trunk & leaf positions
        Set<BlockPos> trunkSet = new HashSet<>();
        for (int y = 0; y < shape.trunkHeight; y++) {
            BlockPos p = origin.above(y);
            trunkSet.add(p);
            level.setBlock(p, trunkState, 3);
        }

        Set<BlockPos> leafSet = new HashSet<>();
        List<BlockPos> leafList = new ArrayList<>();
        for (CanopyLayer layer : shape.layers) {
            switch (layer.kind()) {
                case SQUARE -> {
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            BlockPos p = origin.offset(dx, layer.y(), dz);
                            if (!trunkSet.contains(p) && leafSet.add(p)) {
                                leafList.add(p);
                            }
                        }
                    }
                }
                case PLUS -> {
                    for (int dx = -1; dx <= 1; dx++) {
                        for (int dz = -1; dz <= 1; dz++) {
                            if (Math.abs(dx) + Math.abs(dz) <= 1) {
                                BlockPos p = origin.offset(dx, layer.y(), dz);
                                if (!trunkSet.contains(p) && leafSet.add(p)) {
                                    leafList.add(p);
                                }
                            }
                        }
                    }
                }
                case CENTER -> {
                    BlockPos p = origin.above(layer.y());
                    if (!trunkSet.contains(p) && leafSet.add(p)) {
                        leafList.add(p);
                    }
                }
            }
        }

        // Place fruiting leaves: bottom-exposed canopy leaves preferentially carry blossoms/fruits
        for (BlockPos p : leafList) {
            if (level.isEmptyBlock(p) || level.getBlockState(p).canBeReplaced()) {
                boolean exposedBelow = !leafSet.contains(p.below());
                int initialAge;
                if (exposedBelow || random.nextFloat() < 0.4F) {
                    int roll = random.nextInt(4);
                    initialAge = (roll == 0) ? 1 : (roll == 1 ? 2 : 3);
                } else {
                    initialAge = 0;
                }
                level.setBlock(p, leaves.defaultBlockState().setValue(FruitingLeavesBlock.AGE, initialAge), 3);
            }
        }
    }
}
