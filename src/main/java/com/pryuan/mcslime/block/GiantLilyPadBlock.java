package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One ninth of the Waterworks' 3×3 giant lily pad platform (spec 4.7, video 7:54), lying on the water like a lily pad
 * but solid to walk on. {@link #PART} is row × 3 + column, rows from north to south and columns from west to east;
 * {@link #place} lays a whole pad.
 */
public class GiantLilyPadBlock extends Block {
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 8);
    private static final VoxelShape SHAPE = Block.column(16.0, 0.0, 1.5);

    public GiantLilyPadBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PART, 4));
    }

    /** Lays the nine parts with the pad's north-west part at {@code northWest} (the air block over the water). */
    public static void place(LevelAccessor level, BlockPos northWest, Block pad, int flags) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 3; col++) {
                level.setBlock(northWest.offset(col, 0, row), pad.defaultBlockState().setValue(PART, row * 3 + col), flags);
            }
        }
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }
}
