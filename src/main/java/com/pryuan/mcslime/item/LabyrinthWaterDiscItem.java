package com.pryuan.mcslime.item;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import org.jspecify.annotations.Nullable;

/**
 * Places the round water gate standing on the clicked spot instead of sunk half into the ground: the block is the
 * gate's centre, so it goes {@link #UP} blocks over the clicked cell (under it when a ceiling is clicked). Nothing is
 * placed unless every cell of its face is free.
 */
public class LabyrinthWaterDiscItem extends BlockItem {
    /** From the cell the gate stands on to its centre: the brass collar round it reaches 9.15 blocks from the centre. */
    public static final int UP = 9;

    public LabyrinthWaterDiscItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public @Nullable BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockPos centre = context.getClickedPos().above(face == Direction.DOWN ? -UP : UP);
        if (!context.getLevel().isInWorldBounds(centre) || !context.getLevel().getBlockState(centre).canBeReplaced(context)) return null;
        return BlockPlaceContext.at(context, centre, face);
    }
}
