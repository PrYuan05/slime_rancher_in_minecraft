package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Supplier;

/**
 * Multi-harvest SR2 vegetable crop (Ranch Carrot / Water Lettuce).
 * Grows on vanilla Farmland OR Nutrient Soil (Nutrient Soil speeds growth and grants +1 bonus drop!).
 */
public class SlimeCropBlock extends Block implements BonemealableBlock {
    public static final int MAX_AGE = 3;
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, MAX_AGE);
    private static final VoxelShape[] SHAPES = new VoxelShape[]{
            Block.box(0.0, 0.0, 0.0, 16.0, 4.0, 16.0),
            Block.box(0.0, 0.0, 0.0, 16.0, 7.0, 16.0),
            Block.box(0.0, 0.0, 0.0, 16.0, 11.0, 16.0),
            Block.box(0.0, 0.0, 0.0, 16.0, 14.0, 16.0)
    };

    private final Supplier<Item> harvestItem;

    public SlimeCropBlock(Supplier<Item> harvestItem, Properties properties) {
        super(properties.noCollision().randomTicks().instabreak());
        this.harvestItem = harvestItem;
        this.registerDefaultState(this.stateDefinition.any().setValue(AGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(AGE)];
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (!level.getFluidState(pos).isEmpty()) return false;
        BlockState below = level.getBlockState(pos.below());
        return below.is(Blocks.FARMLAND) || below.getBlock() instanceof NutrientSoilBlock
                || below.is(BlockTags.DIRT) || below.is(Blocks.SAND) || below.is(Blocks.RED_SAND);
    }

    public Item getHarvestItem() {
        return harvestItem.get();
    }

    public boolean isRipe(BlockState state) {
        return state.getValue(AGE) >= MAX_AGE;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        BlockState below = level.getBlockState(pos.below());
        boolean onNutrient = below.getBlock() instanceof NutrientSoilBlock;
        boolean onFarm = onNutrient || below.is(Blocks.FARMLAND);
        if (age >= MAX_AGE) {
            // Only cultivated crops (on Nutrient Soil / Farmland) auto-pop ripe veggies onto the ground;
            // wild crops stay planted in the ground until harvested!
            if (onFarm && random.nextInt(onNutrient ? 2 : 3) == 0) {
                var nearby = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                        new net.minecraft.world.phys.AABB(pos).inflate(3.0D));
                if (nearby.size() < 10) {
                    int drops = 1 + random.nextInt(2) + (onNutrient ? 1 : 0);
                    for (int i = 0; i < drops; i++) {
                        double ox = (random.nextDouble() - 0.5) * 0.45;
                        double oz = (random.nextDouble() - 0.5) * 0.45;
                        var drop = new net.minecraft.world.entity.item.ItemEntity(
                                level, pos.getX() + 0.5 + ox, pos.getY() + 0.35, pos.getZ() + 0.5 + oz,
                                com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.disrupted(level, pos, new ItemStack(harvestItem.get(), 1)));
                        drop.setDeltaMovement(ox * 0.25, 0.22, oz * 0.25);
                        level.addFreshEntity(drop);
                    }
                    level.setBlock(pos, state.setValue(AGE, 0), 3);
                    level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.CROP_PLUCK.get(), SoundSource.BLOCKS, 0.7F, 1.0F);
                }
            }
            return;
        }
        int chance = onNutrient ? 2 : 4;
        if (random.nextInt(chance) == 0) {
            level.setBlock(pos, state.setValue(AGE, age + 1), 2);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(AGE) >= MAX_AGE) {
            if (!level.isClientSide()) {
                boolean onNutrient = level.getBlockState(pos.below()).getBlock() instanceof NutrientSoilBlock;
                int drops = 2 + level.getRandom().nextInt(2) + (onNutrient ? 1 : 0);
                popResource(level, pos, com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.disrupted(level, pos, new ItemStack(harvestItem.get(), drops)));
                level.setBlock(pos, state.setValue(AGE, 0), 3);
                level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.CROP_PLUCK.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        return state.getValue(AGE) < MAX_AGE;
    }

    @Override
    public boolean isBonemealSuccess(Level level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        return true;
    }

    @Override
    public void performBonemeal(ServerLevel level, RandomSource random, BlockPos pos, BlockState state, BonemealSource source) {
        level.setBlock(pos, state.setValue(AGE, Math.min(MAX_AGE, state.getValue(AGE) + 1)), 2);
    }
}
