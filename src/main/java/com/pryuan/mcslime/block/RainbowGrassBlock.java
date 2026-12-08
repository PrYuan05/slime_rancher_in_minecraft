package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.GrassBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Rainbow Fields grass block with 2D smooth rainbow tinting.
 * Bonemealing spawns Rainbow Short Grass and Rainbow Tall Grass patches.
 */
public class RainbowGrassBlock extends GrassBlock {
    public RainbowGrassBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        BlockPos start = pos.above();
        for (int i = 0; i < 48; i++) {
            BlockPos target = start;
            for (int step = 0; step < i / 12; step++) {
                target = target.offset(
                        random.nextInt(3) - 1,
                        (random.nextInt(3) - 1) * random.nextInt(3) / 2,
                        random.nextInt(3) - 1
                );
                if (!level.getBlockState(target.below()).is(this) || level.getBlockState(target).isCollisionShapeFullBlock(level, target)) {
                    target = null;
                    break;
                }
            }
            if (target == null || !level.getBlockState(target).isAir()) continue;
            if (random.nextInt(5) == 0 && level.getBlockState(target.above()).isAir()) {
                DoublePlantBlock.placeAt(level, McSlimeBlocks.RAINBOW_TALL_GRASS.get().defaultBlockState(), target, 3);
            } else {
                level.setBlock(target, McSlimeBlocks.RAINBOW_SHORT_GRASS.get().defaultBlockState(), 3);
            }
        }
    }
}
