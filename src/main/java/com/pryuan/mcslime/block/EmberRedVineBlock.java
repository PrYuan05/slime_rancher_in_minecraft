package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 餘燼山谷迷宮入口大廳裡的粗紅藤（SR2 {@code decoFieldsVines07_Red}）。五條藤各沿一條平滑的曲線，從洞頂彎到坑裡，節和節不照格子折：
 * {@link #VINE} 是哪一條，{@link #PART} 是它經過的第幾格，各格在哪裡見 {@link EmberGatePartsData#VINES}；較短的藤多出來的編號用最後一格的模型。
 * 只有不會轉向的結構會放，沒有物品。模型由 {@code docs/art_spec_v7/ember_gate/build_gate_parts.py} 產生。
 */
public class EmberRedVineBlock extends Block {
    public static final IntegerProperty VINE = IntegerProperty.create("vine", 0, EmberGatePartsData.VINES.length - 1);
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, most() - 1);
    private static final VoxelShape SHAPE = Block.box(4, 4, 4, 12, 12, 12);

    public EmberRedVineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(VINE, 0).setValue(PART, 0));
    }

    private static int most() {
        int most = 0;
        for (int[][] v : EmberGatePartsData.VINES) most = Math.max(most, v.length);
        return most;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(VINE, PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
