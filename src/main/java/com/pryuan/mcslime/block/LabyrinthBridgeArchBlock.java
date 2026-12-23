package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * 兩座天空橋的圓拱（SR2 {@code ruinDoorFrame01..03} 的石環門和 {@code labyArchwayPillar01} 的橋下拱）。
 * 使用者的規定：圓的部分用斜放元素做，不用階梯；拱不要太圓，用一段一段的直邊，每段轉 22.5 度（2026-12-24 看樣張選的）。
 *
 * <p>{@link #PART} 是這一格要畫的那一塊（0 不畫，由旁邊的格子畫），{@link #AXIS} 是拱跨的方向。模型和方塊狀態由
 * {@code scripts/sr2/bridge_arch_model.py} 產生，兩座橋的結構檔由 {@code sky_bridges_70.py} 一起寫出，編號會跟著重排，所以沒有物品，只出現在那兩個結構裡。
 * 碰撞箱是整格，和原本的石塊一樣。
 */
public class LabyrinthBridgeArchBlock extends Block {
    public static final int PARTS = 122;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, PARTS - 1);
    public static final EnumProperty<Direction.Axis> AXIS = BlockStateProperties.HORIZONTAL_AXIS;

    public LabyrinthBridgeArchBlock(Properties properties) {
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

    @Override
    protected ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state, boolean includeData) {
        return new ItemStack(McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get());
    }

    /** 模型只有「沿 x」和「沿 z（轉 90 度）」兩種，結構檔照原方向放，不支援轉 180 度的鏡射。 */
    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        boolean quarter = rotation == Rotation.CLOCKWISE_90 || rotation == Rotation.COUNTERCLOCKWISE_90;
        return quarter ? state.cycle(AXIS) : state;
    }
}
