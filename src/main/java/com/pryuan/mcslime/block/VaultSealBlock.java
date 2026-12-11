package com.pryuan.mcslime.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.PushReaction;

/**
 * A stone of the vault's floor seal: the round disc in the statue chamber's floor that sinks once the three statues are
 * fed ({@link VaultSealBlockEntity} moves it). {@link #RING} stones are the glowing ring round its rim.
 */
public class VaultSealBlock extends Block {
    public static final BooleanProperty RING = BooleanProperty.create("ring");

    public VaultSealBlock(BlockBehaviour.Properties properties) {
        super(properties
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.STONE)
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE)
                .lightLevel(s -> s.getValue(RING) ? 10 : 0));
        registerDefaultState(stateDefinition.any().setValue(RING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(RING);
    }
}
