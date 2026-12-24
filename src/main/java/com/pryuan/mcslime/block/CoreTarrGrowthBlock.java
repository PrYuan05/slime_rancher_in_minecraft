package com.pryuan.mcslime.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * A Tarr growth of the Prisma Core's last battle ({@code CoreFight}); red for a moment when water hits it.
 * {@link #SIZE} is only how far it has grown to the eye: small or big, it is in the way and takes water the same.
 */
public class CoreTarrGrowthBlock extends Block {
    public static final BooleanProperty RED = BooleanProperty.create("red");
    public static final int GROWN = 2;
    public static final IntegerProperty SIZE = IntegerProperty.create("size", 0, GROWN);

    public CoreTarrGrowthBlock(BlockBehaviour.Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(RED, false).setValue(SIZE, GROWN));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RED, SIZE);
    }
}
