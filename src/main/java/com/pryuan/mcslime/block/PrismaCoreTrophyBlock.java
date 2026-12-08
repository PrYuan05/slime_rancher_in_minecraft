package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Commemorative luminous trophy block awarded upon purifying the Grey Labyrinth Prisma Core.
 * 金色底座是方塊模型；上方的稜鏡鑽石由 {@code PrismaCoreTrophyRenderer} 畫（旋轉＋上下浮）。
 */
public class PrismaCoreTrophyBlock extends Block implements EntityBlock {
    public PrismaCoreTrophyBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.GOLD)
                .strength(2.0F, 6.0F)
                .sound(SoundType.AMETHYST)
                .noOcclusion()
                .lightLevel(s -> 15));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return PrismaShapes.TROPHY;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PrismaCoreTrophyBlockEntity(pos, state);
    }
}
