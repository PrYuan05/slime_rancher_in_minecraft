package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Supplier;

/**
 * Vanilla-block fruit tree sapling that grows into an Oak/Birch/Cherry-styled fruit tree
 * with HangingFruitBlocks suspended underneath its canopy!
 */
public class FruitTreeSaplingBlock extends Block implements BonemealableBlock {
    private static final VoxelShape SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 12.0, 14.0);
    private final Supplier<Block> logBlock;
    private final Supplier<Block> leavesBlock;
    private final Supplier<HangingFruitBlock> hangingFruit;

    public FruitTreeSaplingBlock(
            Supplier<Block> logBlock,
            Supplier<Block> leavesBlock,
            Supplier<HangingFruitBlock> hangingFruit,
            Properties properties
    ) {
        super(properties.noCollision().randomTicks().instabreak());
        this.logBlock = logBlock;
        this.leavesBlock = leavesBlock;
        this.hangingFruit = hangingFruit;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.is(BlockTags.DIRT) || below.getBlock() instanceof NutrientSoilBlock || below.is(Blocks.FARMLAND);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getMaxLocalRawBrightness(pos.above()) >= 9 && random.nextInt(7) == 0) {
            growTree(level, pos, random);
        }
    }

    public void growTree(ServerLevel level, BlockPos pos, RandomSource random) {
        int height = 4 + random.nextInt(2);
        // Trunk
        for (int y = 0; y < height; y++) {
            level.setBlock(pos.above(y), logBlock.get().defaultBlockState(), 3);
        }
        // Canopy (vanilla leaves)
        BlockPos top = pos.above(height);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    if (dy == 1 && (Math.abs(dx) > 1 || Math.abs(dz) > 1)) continue;
                    if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                    BlockPos leafPos = top.offset(dx, dy, dz);
                    if (level.getBlockState(leafPos).isAir()) {
                        level.setBlock(leafPos, leavesBlock.get().defaultBlockState(), 3);
                    }
                }
            }
        }
        // Hang SR2 fruits right under outer canopy leaves!
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                if (dx == 0 && dz == 0) continue;
                if (Math.abs(dx) == 2 && Math.abs(dz) == 2) continue;
                BlockPos underLeaf = top.offset(dx, -2, dz);
                if (level.getBlockState(underLeaf).isAir()
                        && level.getBlockState(underLeaf.above()).is(BlockTags.LEAVES)
                        && random.nextInt(3) == 0) {
                    int initialAge = random.nextInt(HangingFruitBlock.MAX_AGE + 1);
                    level.setBlock(underLeaf, hangingFruit.get().defaultBlockState().setValue(HangingFruitBlock.AGE, initialAge), 3);
                }
            }
        }
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return random.nextFloat() < 0.65F;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        growTree(level, pos, random);
    }
}
