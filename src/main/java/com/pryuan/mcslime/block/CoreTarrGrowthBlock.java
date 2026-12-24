package com.pryuan.mcslime.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** A Tarr growth of the Prisma Core's last battle ({@code CoreFight}); red for a moment when water hits it. */
public class CoreTarrGrowthBlock extends Block {
    public static final BooleanProperty RED = BooleanProperty.create("red");

    public CoreTarrGrowthBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(RED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RED);
    }
}
