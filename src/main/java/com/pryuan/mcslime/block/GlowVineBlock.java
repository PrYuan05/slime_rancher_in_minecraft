package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Rainbow Fields' glowing blossom vine: hangs in strands under the pink bonsai crowns on the high cliffs. A walk-through
 * cross plant with a fixed light level (set in its properties); worldgen places it, it needs no support check.
 * {@link #TOP} marks the first segment under the leaves, drawn with drooping leaf clusters so the strand grows out of
 * the crown instead of starting at its underside.
 */
public class GlowVineBlock extends Block {
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    private static final VoxelShape SHAPE = Block.box(2, 0, 2, 14, 16, 14);

    public GlowVineBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(TOP, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(TOP);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }
}
