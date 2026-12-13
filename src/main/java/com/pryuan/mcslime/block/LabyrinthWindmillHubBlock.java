package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The hub of a Grey Labyrinth windmill (SR2 labyWindmill02): hung on a tower face like a wall torch, FACING out of the
 * wall. The block itself is only the axle and its wall plate; {@code LabyrinthWindmillRenderer} draws the three gold
 * openwork blades turning in front of it (3-block tip radius, render-only, nothing collides with them).
 */
public class LabyrinthWindmillHubBlock extends LabyrinthWallMountBlock implements EntityBlock {
    public LabyrinthWindmillHubBlock(BlockBehaviour.Properties properties, VoxelShape northShape) {
        super(properties, northShape);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LabyrinthWindmillHubBlockEntity(pos, state);
    }
}
