package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Nutrient Soil block: permanently fertile, never trampled, boosts SR2 crops & fruit saplings above it!
 */
public class NutrientSoilBlock extends Block {
    public NutrientSoilBlock(Properties properties) {
        super(properties.randomTicks().strength(0.7F));
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        BlockPos abovePos = pos.above();
        BlockState above = level.getBlockState(abovePos);
        if (above.getBlock() instanceof SlimeCropBlock crop && above.getValue(SlimeCropBlock.AGE) < SlimeCropBlock.MAX_AGE) {
            if (random.nextInt(3) == 0) {
                level.setBlock(abovePos, above.setValue(SlimeCropBlock.AGE, above.getValue(SlimeCropBlock.AGE) + 1), 2);
            }
        } else if (above.getBlock() instanceof BonemealableBlock && random.nextInt(6) == 0) {
            above.randomTick(level, abovePos, random);
        }
    }
}
