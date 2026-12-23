package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** 餘燼洞穴鐘乳石的尖端（SR2 {@code CaveStal01}、{@code 02}），從這一格往下伸到下一格的底；上面粗的部分是岩石方塊。 */
public class EmberStalactiteBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 9, 1, 15, 16, 15), Block.box(3, 2, 3, 14, 9, 14), Block.box(4, -4, 4, 12, 2, 12), Block.box(6, -14, 6, 11, -4, 11));

    public EmberStalactiteBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
