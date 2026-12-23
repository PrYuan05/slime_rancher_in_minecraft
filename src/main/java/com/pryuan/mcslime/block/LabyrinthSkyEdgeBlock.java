package com.pryuan.mcslime.block;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Half;

/**
 * The sky buildings' smooth stone where an edge of it is worn light (SR2's EdgeDecal strips): along its top, or along its foot over an
 * opening. Its joints run on into the smooth stone beside it. docs/art_spec_v7/labyrinth/build_sky_edge.py makes the textures.
 */
public class LabyrinthSkyEdgeBlock extends Block {
    public static final EnumProperty<Half> HALF = BlockStateProperties.HALF;

    public LabyrinthSkyEdgeBlock(Properties properties) {
        super(properties);
        registerDefaultState(this.stateDefinition.any().setValue(HALF, Half.TOP));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HALF);
    }

    /** On a floor the light edge is its top, under a ceiling its foot, at a wall whichever half was clicked. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        boolean top = face == Direction.UP || face != Direction.DOWN && context.getClickLocation().y - context.getClickedPos().getY() > 0.5;
        return defaultBlockState().setValue(HALF, top ? Half.TOP : Half.BOTTOM);
    }
}
