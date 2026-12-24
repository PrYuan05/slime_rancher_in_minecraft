package com.pryuan.mcslime.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * 餘燼山谷迷宮入口外牆圓龕的酒紅圓框，朝北（牆的正面）：{@link #SIZE} 是四種大小（三層圓龕、小門洞），{@link #PART} 是半圓上的第幾段，
 * 各段站在哪一格見 {@link EmberGatePartsData#RINGS}；小的圓框段數較少，多出來的編號用最後一段的模型。
 * 只有不會轉向的結構會放，沒有物品。模型由 {@code docs/art_spec_v7/ember_gate/build_gate_parts.py} 產生。
 */
public class LabyrinthWineRingBlock extends Block {
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 0, 3), PART = IntegerProperty.create("part", 0, 20);

    public LabyrinthWineRingBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(SIZE, 0).setValue(PART, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SIZE, PART);
    }
}
