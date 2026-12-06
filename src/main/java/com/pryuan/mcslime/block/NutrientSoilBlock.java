package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * Nutrient Soil block: permanently fertile, never trampled.
 * Default soil_level = 0 (no soil upgrade); Lv.1 (Fertile) & Lv.2 (Miracle) boost crop/tree growth.
 */
public class NutrientSoilBlock extends Block {
    public static final int MAX_SOIL_LEVEL = 2;
    public static final IntegerProperty SOIL_LEVEL = IntegerProperty.create("soil_level", 0, MAX_SOIL_LEVEL);

    public NutrientSoilBlock(Properties properties) {
        super(properties.randomTicks().strength(0.7F));
        this.registerDefaultState(this.stateDefinition.any().setValue(SOIL_LEVEL, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SOIL_LEVEL);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int soilLv = state.getValue(SOIL_LEVEL);
        if (soilLv <= 0) {
            return; // Default: no soil upgrade
        }
        int cropChance = soilLv >= 2 ? 2 : 3;
        int saplingChance = soilLv >= 2 ? 3 : 6;

        BlockPos abovePos = pos.above();
        BlockState above = level.getBlockState(abovePos);
        if (above.getBlock() instanceof SlimeCropBlock && above.getValue(SlimeCropBlock.AGE) < SlimeCropBlock.MAX_AGE) {
            if (random.nextInt(cropChance) == 0) {
                level.setBlock(abovePos, above.setValue(SlimeCropBlock.AGE, above.getValue(SlimeCropBlock.AGE) + 1), 2);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER, abovePos.getX() + 0.5, abovePos.getY() + 0.4, abovePos.getZ() + 0.5, 2, 0.2, 0.15, 0.2, 0.01);
            }
        } else if (above.getBlock() instanceof BonemealableBlock && random.nextInt(saplingChance) == 0) {
            above.randomTick(level, abovePos, random);
        }
    }
}
