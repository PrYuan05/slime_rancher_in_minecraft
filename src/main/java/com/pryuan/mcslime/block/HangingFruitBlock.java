package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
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
 * SR2 Hanging Fruit block growing underneath fruit tree leaves (Pogofruit / Mint Mango).
 * Right-clicking (or vacuuming with Vacpack) harvests ripe fruit and resets to age 0 so it regrows!
 */
public class HangingFruitBlock extends Block implements BonemealableBlock {
    public static final int MAX_AGE = 2;
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, MAX_AGE);
    private static final VoxelShape SHAPE = Block.box(4.0, 4.0, 4.0, 12.0, 16.0, 12.0);

    private final Supplier<Item> fruitItem;

    public HangingFruitBlock(Supplier<Item> fruitItem, Properties properties) {
        super(properties.noCollision().randomTicks().instabreak());
        this.fruitItem = fruitItem;
        this.registerDefaultState(this.stateDefinition.any().setValue(AGE, 0));
    }

    public Item getFruitItem() {
        return fruitItem.get();
    }

    public boolean isRipe(BlockState state) {
        return state.getValue(AGE) >= MAX_AGE;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState above = level.getBlockState(pos.above());
        return above.is(BlockTags.LEAVES) || above.isSolid();
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (age < MAX_AGE) {
            if (random.nextInt(4) == 0) {
                level.setBlock(pos, state.setValue(AGE, age + 1), 2);
            }
            return;
        }
        // SR2 fruit tree behavior: ripe fruit naturally drops off the branch onto the ground!
        if (random.nextInt(2) == 0) {
            var nearby = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(4.0D, 6.0D, 4.0D));
            if (nearby.size() < 12) {
                var drop = new net.minecraft.world.entity.item.ItemEntity(
                        level, pos.getX() + 0.5, pos.getY() + 0.25, pos.getZ() + 0.5,
                        com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.disrupted(level, pos, new ItemStack(fruitItem.get(), 1)));
                drop.setDeltaMovement((random.nextDouble() - 0.5) * 0.08, -0.05, (random.nextDouble() - 0.5) * 0.08);
                level.addFreshEntity(drop);
                level.setBlock(pos, state.setValue(AGE, 0), 3);
                level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.FRUIT_TREE_RUSTLE.get(), SoundSource.BLOCKS, 0.55F, 1.2F);
            }
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (isRipe(state)) {
            if (!level.isClientSide()) {
                popResource(level, pos, com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.disrupted(level, pos, new ItemStack(fruitItem.get())));
                level.setBlock(pos, state.setValue(AGE, 0), 3);
                level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.FRUIT_TREE_RUSTLE.get(), SoundSource.BLOCKS, 0.9F, 1.2F);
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
        int next = Math.min(MAX_AGE, state.getValue(AGE) + 1);
        level.setBlock(pos, state.setValue(AGE, next), 2);
    }
}
