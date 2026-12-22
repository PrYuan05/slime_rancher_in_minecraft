package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The sky buildings' small clay pots (SR2 mesh_labyPottery01, 03 and 04): low, round and tall, all under a block wide, with the
 * plant growing in the pot. Models: {@code scripts/sr2/labyrinth_pots_model.py}.
 */
public class LabyrinthPotBlock extends Block {
    private final VoxelShape shape;

    public LabyrinthPotBlock(Properties properties, int height) {
        super(properties);
        this.shape = Block.box(1, 0, 1, 15, height, 15);
        registerDefaultState(stateDefinition.any().setValue(LabyrinthPlantable.PLANT, LabyrinthPlantable.Plant.NONE));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LabyrinthPlantable.PLANT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return shape;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return LabyrinthPlantable.plant(stack, state, level, pos, player);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return LabyrinthPlantable.take(state, level, pos, player);
    }
}
