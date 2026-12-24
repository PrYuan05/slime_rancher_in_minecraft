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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.function.Supplier;

/**
 * SR2 Fruiting Tree Leaves block with 4 growth stages (age 0 = leaves, 1 = blossom, 2 = growing, 3 = ripe fruit).
 * Right-click when ripe (age == 3) to harvest 1–2 fruits and reset to age 0. Supports Bonemeal and random-tick growth!
 */
public class FruitingLeavesBlock extends Block implements BonemealableBlock {
    public static final int MAX_AGE = 3;
    public static final IntegerProperty AGE = IntegerProperty.create("age", 0, MAX_AGE);

    private final Supplier<Item> fruitItem;
    private final boolean bushMode;

    public FruitingLeavesBlock(Supplier<Item> fruitItem, Properties properties) {
        this(fruitItem, false, properties);
    }

    private static final VoxelShape ROSETTE_SHAPE = Block.box(2.0, 0.0, 2.0, 14.0, 13.0, 14.0);

    public FruitingLeavesBlock(Supplier<Item> fruitItem, boolean bushMode, Properties properties) {
        super(bushMode
                ? properties.strength(0.2F).randomTicks().sound(SoundType.GRASS).noOcclusion().noCollision()
                : properties.strength(0.2F).randomTicks().sound(SoundType.GRASS).noOcclusion());
        this.fruitItem = fruitItem;
        this.bushMode = bushMode;
        this.registerDefaultState(this.stateDefinition.any().setValue(AGE, 0).setValue(LeafFall.FALLS, false));
    }

    public boolean isBush() {
        return bushMode;
    }

    /**
     * SR2 hangs its fruit on the outside of the crown: a tree's leaf carries blossom and fruit only where the block below
     * it or beside it is open (nothing solid there). Leaves buried in the crown, or only open to the sky, stay plain.
     * A bush (the Kookadoba rosette) always carries.
     */
    public boolean canCarryFruit(BlockGetter level, BlockPos pos) {
        if (bushMode || open(level, pos.below())) return true;
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            if (open(level, pos.relative(side))) return true;
        }
        return false;
    }

    private static boolean open(BlockGetter level, BlockPos pos) {
        return level.getBlockState(pos).getCollisionShape(level, pos).isEmpty();
    }

    public Item getFruitItem() {
        return fruitItem.get();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return bushMode ? ROSETTE_SHAPE : super.getShape(state, level, pos, context);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(AGE, LeafFall.FALLS);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        LeafFall.tick(state, level, pos);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int age = state.getValue(AGE);
        if (!canCarryFruit(level, pos)) {
            if (age > 0 && (age < MAX_AGE || dropThrough(level, pos))) level.setBlock(pos, state.setValue(AGE, 0), 2);   // a tree from before this rule, or built over
            return;
        }
        if (age < MAX_AGE) {
            if (random.nextInt(4) == 0) {
                level.setBlock(pos, state.setValue(AGE, age + 1), 2);
            }
            return;
        }
        // Ripe canopy fruits naturally fall to the ground (or pop out of a bush) so players can vac them or slimes can eat them
        if (random.nextInt(3) == 0 && (bushMode || level.getBlockState(pos.below()).isAir())) {
            var nearby = level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(4.0D, 6.0D, 4.0D));
            if (nearby.size() < 12) {
                double dropY = bushMode ? pos.getY() + 0.45 : pos.getY() - 0.25;
                var drop = new net.minecraft.world.entity.item.ItemEntity(
                        level, pos.getX() + 0.5, dropY, pos.getZ() + 0.5,
                        com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.disrupted(level, pos, new ItemStack(fruitItem.get(), 1)));
                drop.setDeltaMovement((random.nextDouble() - 0.5) * 0.14, bushMode ? 0.14 : -0.05, (random.nextDouble() - 0.5) * 0.14);
                level.addFreshEntity(drop);
                level.setBlock(pos, state.setValue(AGE, bushMode ? 1 : 0), 3);
                level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.FRUIT_TREE_RUSTLE.get(), SoundSource.BLOCKS, 0.5F, 1.15F);
            }
        }
    }

    /** A ripe fruit from inside the crown falls out into the first open block under it; it waits while the ground is full of fruit. */
    private boolean dropThrough(ServerLevel level, BlockPos pos) {
        if (level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(pos).inflate(4.0D, 6.0D, 4.0D)).size() >= 12) return false;
        BlockPos.MutableBlockPos at = pos.mutable();
        for (int i = 0; i < 8 && !open(level, at); i++) at.move(net.minecraft.core.Direction.DOWN);
        if (!open(level, at)) at.set(pos);
        popResource(level, at, com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.disrupted(level, pos, new ItemStack(fruitItem.get())));
        return true;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(AGE) >= MAX_AGE) {
            if (!level.isClientSide()) {
                int count = 1 + level.getRandom().nextInt(2);
                popResource(level, pos, com.pryuan.mcslime.mechanic.disruption.PrismaDisruptionManager.disrupted(level, pos, new ItemStack(fruitItem.get(), count)));
                level.playSound(null, pos, com.pryuan.mcslime.registry.McSlimeSounds.FRUIT_TREE_RUSTLE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                level.setBlock(pos, state.setValue(AGE, bushMode ? 1 : 0), 2);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    @Override
    public boolean isValidBonemealTarget(LevelReader level, BlockPos pos, BlockState state, BonemealSource source) {
        return state.getValue(AGE) < MAX_AGE && canCarryFruit(level, pos);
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
