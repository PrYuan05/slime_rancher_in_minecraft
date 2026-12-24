package com.pryuan.mcslime.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * 餘燼山谷迷宮入口隧道裡的大圓拱（SR2 {@code labyBlock_Arch_C} 的 70%）：內寬 9 格、外寬 13 格、厚 2 格的半圓，分成 9 段斜放的石條。
 * {@link #PART} 是第幾段，各段站在哪一格見 {@link EmberGatePartsData#ARCH}；每段都比一格大，伸進旁邊的格子。
 * 拱腳以下用一般石磚接到地。只有結構會放，沒有物品。模型由 {@code docs/art_spec_v7/ember_gate/build_gate_parts.py} 產生。
 */
public class LabyrinthLilacArchBlock extends Block {
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 8);
    /** 拱跨的方向。 */
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    public LabyrinthLilacArchBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(AXIS, Direction.Axis.X));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, AXIS);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected int getLightDampening(BlockState state) {
        return 0;
    }

    /** 模型只有「沿 x」和「轉 90 度」兩種；結構照原方向放（mcslime:fixed_template），不支援轉 180 度。 */
    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        boolean quarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        return quarter ? state.cycle(AXIS) : state;
    }
}
