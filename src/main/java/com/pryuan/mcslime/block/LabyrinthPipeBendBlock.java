package com.pryuan.mcslime.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * One eighth of the labyrinth pipe's bend: a round-cornered 2×2×2 joint box the big pipes run into from any side, so it
 * makes elbows, T joints and crossings alike. {@link #OCTANT} bit 0, 1, 2 set means the joint's centre is on this
 * block's + side along x, y, z; {@link #state} works it out from a block's place in the 2×2×2.
 */
public class LabyrinthPipeBendBlock extends Block {
    public static final IntegerProperty OCTANT = IntegerProperty.create("octant", 0, 7);

    public LabyrinthPipeBendBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(OCTANT, 7));
    }

    /** The state for the block at offset ({@code dx}, {@code dy}, {@code dz}), each 0 or 1, from the joint's low corner. */
    public static BlockState state(Block bend, int dx, int dy, int dz) {
        int o = (dx == 0 ? 1 : 0) | (dy == 0 ? 2 : 0) | (dz == 0 ? 4 : 0);
        return bend.defaultBlockState().setValue(OCTANT, o);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OCTANT);
    }
}
