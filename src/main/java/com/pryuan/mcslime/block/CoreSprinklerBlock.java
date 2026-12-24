package com.pryuan.mcslime.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** The sprinkler under the dome of the Prisma Core hall; its nozzle hangs {@link #NOZZLE} blocks below this block. {@link #ON}: it runs. */
public class CoreSprinklerBlock extends Block {
    public static final int NOZZLE = 4;
    public static final BooleanProperty ON = BlockStateProperties.POWERED;

    public CoreSprinklerBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ON, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ON);
    }
}
