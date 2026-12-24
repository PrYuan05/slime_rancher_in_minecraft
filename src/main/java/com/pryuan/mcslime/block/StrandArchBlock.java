package com.pryuan.mcslime.block;

import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * 星光海岸迷宮入口深淵上的大白拱（SR2 {@code labyBlock_Arch16m} 的 70%）的圓邊：內半徑 10.5 格的半圓，分成 29 段斜放的石條，跨在 z 方向。
 * {@link #PART} 是第幾段，各段站在哪一格見 {@link StrandGatePartsData#ARCH}；{@link #SIDE} 是拱身的前面（東）、中間、後面，拱有幾格厚就疊幾片。
 * 只有不會轉向的結構會放，沒有物品。模型由 {@code docs/art_spec_v7/strand_gate/build_gate_parts.py} 產生。
 */
public class StrandArchBlock extends Block {
    public enum Side implements StringRepresentable {
        FRONT("front"), MIDDLE("middle"), BACK("back");

        private final String name;

        Side(String name) {
            this.name = name;
        }

        @Override
        public String getSerializedName() {
            return name;
        }
    }

    public static final IntegerProperty PART = IntegerProperty.create("part", 0, StrandGatePartsData.ARCH.length - 1);
    public static final EnumProperty<Side> SIDE = EnumProperty.create("side", Side.class);

    public StrandArchBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 0).setValue(SIDE, Side.MIDDLE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART, SIDE);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected int getLightDampening(BlockState state) {
        return 0;
    }
}
