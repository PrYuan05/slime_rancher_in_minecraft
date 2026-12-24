package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * 浮在半空、歪著的方石（SR2 {@code labyBlock_CurvedBlock}），比一格大一圈。{@link #TILT} 是同一塊石頭轉 22.5 度的四種樣子。
 * 模型由 {@code docs/art_spec_v7/ember_gate/build_gate_parts.py} 產生。
 */
public class LabyrinthFloatingStoneBlock extends Block {
    public static final IntegerProperty TILT = IntegerProperty.create("tilt", 0, 3);
    private static final VoxelShape SHAPE = Block.box(-2, -2, -2, 18, 18, 18);

    public LabyrinthFloatingStoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(TILT, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TILT);
    }

    /** 看玩家的方向決定歪向哪一邊。 */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(TILT, Math.floorMod(Math.round(-context.getRotation() / 22.5F), 4));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** 轉 90 度的樣子和這四種都不一樣，但石頭沒有正反面，照舊即可。 */
    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state;
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state;
    }
}
