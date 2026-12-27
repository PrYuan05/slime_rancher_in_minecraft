package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What one bumps into of the Prisma Core: an unseen cell of its body, filled up to the skin. Its heart, a {@link PrismaCoreBlock}, puts these cells down and takes
 * them away again, and draws the body. Some of them are also the hidden lights of the hall.
 */
public class PrismaCoreSkinBlock extends Block {
    /** The light it gives. */
    public static final IntegerProperty LEVEL = BlockStateProperties.LEVEL;
    /** How high the skin is in this cell, in eighths. */
    public static final IntegerProperty TOP = IntegerProperty.create("top", 1, 8);
    private static final VoxelShape[] SHAPES = Block.boxes(8, eighths -> Block.column(16, 0, 2 * eighths));

    public PrismaCoreSkinBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LEVEL, 0).setValue(TOP, 8));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL, TOP);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES[state.getValue(TOP)];
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }
}
