package com.pryuan.mcslime.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/**
 * Cutout ornamental copper lattice grate for the Grey Labyrinth Impossible Sky's round windows
 * (replacing the borrowed vanilla {@code minecraft:exposed_copper_grate}).
 *
 * <p>Uses a full-cube collision shape (registered in {@code #minecraft:blocks_motion_no_leaves}
 * and {@code #mcslime:vacpack_unmineable}), {@link BlockBehaviour.Properties#noOcclusion()},
 * full skylight propagation, and culls shared faces between adjacent grates so a 5×5 round window
 * renders cleanly without internal double faces or z-fighting.
 */
public class LabyrinthCopperGrateBlock extends Block {
    public LabyrinthCopperGrateBlock(BlockBehaviour.Properties properties) {
        super(properties
                .mapColor(MapColor.TERRACOTTA_ORANGE)
                .strength(-1.0F, 3600000.0F)
                .sound(SoundType.COPPER)
                .noOcclusion()
                .noLootTable()
                .pushReaction(PushReaction.IMMOVEABLE)
                .isRedstoneConductor((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false)
                .isViewBlocking((s, l, p, box) -> false));
    }

    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacentBlockState, Direction side) {
        return adjacentBlockState.is(this) || super.skipRendering(state, adjacentBlockState, side);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return true;
    }

    @Override
    protected int getLightDampening(BlockState state) {
        return 0;
    }
}
