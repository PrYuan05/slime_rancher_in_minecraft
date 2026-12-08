package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * 兩格高 Prisma 機關的上半格：隱形（模型由下格畫），碰撞和選取框照下格給的形狀，
 * 點擊、挖掘速度、拆除、中鍵選取都轉給下格。下格不見了就自己消失；本身不掉落東西。
 */
public class PrismaUpperBlock extends Block {
    public PrismaUpperBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.COLOR_PURPLE)
                .strength(-1.0F, 3600000.0F)          // 實際挖掘速度看下格（getDestroyProgress）
                .sound(SoundType.METAL)
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE));
    }

    private static @Nullable BlockState lower(BlockGetter level, BlockPos pos) {
        BlockState below = level.getBlockState(pos.below());
        return below.getBlock() instanceof TallPrismaDevice ? below : null;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        BlockState lower = lower(level, pos);
        return lower != null ? ((TallPrismaDevice) lower.getBlock()).upperShape(lower) : Shapes.empty();
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos,
                                     Direction dir, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (dir == Direction.DOWN && !(neighbourState.getBlock() instanceof TallPrismaDevice)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, dir, neighbourPos, neighbourState, random);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        BlockState lower = lower(level, pos);
        return lower != null ? lower.getDestroyProgress(player, level, pos.below()) : 1.0F;
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        // 打上格等於打整個機關：下格照它自己的掉落規則一起拆掉
        BlockPos below = pos.below();
        BlockState lower = level.getBlockState(below);
        if (!level.isClientSide() && lower.getBlock() instanceof TallPrismaDevice) {
            if (player.preventsBlockDrops()) {
                level.setBlock(below, Blocks.AIR.defaultBlockState(), 35);
            } else {
                level.destroyBlock(below, true, player);
            }
            level.levelEvent(player, 2001, below, Block.getId(lower));
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        BlockState lower = lower(level, pos);
        return lower != null ? lower.useWithoutItem(level, player, hit.withPosition(pos.below())) : InteractionResult.PASS;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        BlockState lower = lower(level, pos);
        return lower != null ? lower.useItemOn(stack, level, player, hand, hit.withPosition(pos.below()))
                : InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        BlockState lower = lower(level, pos);
        return lower != null ? lower.getCloneItemStack(level, pos.below(), includeData) : ItemStack.EMPTY;
    }
}
