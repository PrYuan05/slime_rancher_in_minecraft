package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The hub of a Grey Labyrinth windmill (SR2 labyWindmill02): hung on a tower face like a wall torch, FACING out of the
 * wall. The block itself is only the axle and its wall plate; {@code LabyrinthWindmillRenderer} draws the three gold
 * openwork blades turning in front of it (3-block tip radius, render-only, nothing collides with them).
 * <p>
 * {@link #SCALE} sizes the blades: 1 (placed by hand) is the part models as drawn, a 2.9-block tip radius; the Sky's
 * landmark towers (L6 routes A4, user: 「燈塔的尺寸要非常大 同時葉片也要轉」) set it higher so the blades span about
 * 3-4 times the tower's width, and Dreamland's huge windmill has the largest (10, a 29-block tip radius). Only the
 * renderer reads it; the block's own axle and wall plate stay one block.
 */
public class LabyrinthWindmillHubBlock extends LabyrinthWallMountBlock implements EntityBlock {
    public static final IntegerProperty SCALE = IntegerProperty.create("scale", 1, 10);

    public LabyrinthWindmillHubBlock(BlockBehaviour.Properties properties, VoxelShape northShape) {
        super(properties, northShape);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(SCALE);
    }

    /** By hand it is as big as the Impossible Sky's mills (user 2026-12-22); the map gives its own scale. */
    public static final int HAND_SCALE = 4;

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState state = super.getStateForPlacement(context);
        return state == null ? null : state.setValue(SCALE, HAND_SCALE);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LabyrinthWindmillHubBlockEntity(pos, state);
    }
}
