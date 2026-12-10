package com.pryuan.mcslime.block;

import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One cell of a big {@link PlortDoorBlock} slab other than the controller: invisible (the controller's renderer draws
 * the whole slab), solid while the door is shut, walk-through once it opens. The controller places, opens and clears
 * these cells; on their own they do nothing and drop nothing.
 */
public class PlortDoorPartBlock extends Block {
    public static final BooleanProperty OPEN = PlortDoorBlock.OPEN;

    public PlortDoorPartBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.DEEPSLATE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.DEEPSLATE_BRICKS)
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE));
        registerDefaultState(stateDefinition.any().setValue(OPEN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(OPEN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return state.getValue(OPEN) ? Shapes.empty() : Shapes.block();
    }
}
