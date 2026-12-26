package com.pryuan.mcslime.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * Placing a block of several cells by hand (user 2026-12-22: 「擺下去不夠完整」): the whole thing goes down in one click, or
 * nothing does. Only {@code getStateForPlacement}, {@code setPlacedBy} and {@code playerWillDestroy} come here; world
 * generation writes its block states directly and never does.
 */
final class HandPlacement {
    private HandPlacement() {}

    /**
     * The low corner of an {@code n} x {@code n} section across the clicked face's axis. The clicked cell is its
     * bottom row's middle (left of middle for even {@code n}): on a wall the section goes up from there, on a floor or
     * a ceiling it goes away from the player, so it never sinks into the ground or closes round the player.
     */
    static BlockPos lowCorner(BlockPlaceContext ctx, int n) {
        Direction face = ctx.getClickedFace();
        Direction into = face.getAxis().isVertical() ? ctx.getHorizontalDirection() : face.getOpposite();
        Direction up = face.getAxis().isVertical() ? into : Direction.UP;
        BlockPos a = ctx.getClickedPos().relative(into.getClockWise(), -((n - 1) / 2));
        return BlockPos.min(a, a.relative(into.getClockWise(), n - 1).relative(up, n - 1));
    }

    /** The clicked cell's state if every cell is free (and no one stands in it), else null: nothing is placed. */
    static @Nullable BlockState stateIfFits(BlockPlaceContext ctx, Map<BlockPos, BlockState> cells) {
        for (Map.Entry<BlockPos, BlockState> e : cells.entrySet()) if (!free(ctx, e.getKey(), e.getValue())) return null;
        return LabyrinthPipeWaterBlock.placedIn(ctx.getLevel(), ctx.getClickedPos(), cells.get(ctx.getClickedPos()));
    }

    /** Whether {@code state} can go down at {@code p}: nothing stands there, and no one stands in it. */
    static boolean free(BlockPlaceContext ctx, BlockPos p, BlockState state) {
        Level level = ctx.getLevel();
        return p.getY() >= level.getMinY() && p.getY() <= level.getMaxY() && level.getWorldBorder().isWithinBounds(p) && level.getBlockState(p).canBeReplaced(ctx)
                && level.isUnobstructed(state, p, CollisionContext.placementContext(ctx.getPlayer()));
    }

    /** Puts down the cells other than the clicked one, which is there already. Never replaces a solid block. */
    static void placeRest(Level level, BlockPos clicked, Map<BlockPos, BlockState> cells) {
        if (level.isClientSide()) return;
        cells.forEach((p, state) -> {
            if (!p.equals(clicked) && level.getBlockState(p).canBeReplaced()) level.setBlock(p, LabyrinthPipeWaterBlock.placedIn(level, p, state), Block.UPDATE_ALL);
        });
    }

    /**
     * Takes away the other {@code cells} of what a player breaks at {@code broken}, without drops. Only for
     * {@code playerWillDestroy}: pistons, explosions, commands and structures never take a whole block of several cells.
     */
    static void breakRest(Level level, BlockPos broken, Iterable<BlockPos> cells) {
        if (level.isClientSide()) return;
        for (BlockPos p : cells) {
            if (p.equals(broken)) continue;
            BlockState there = level.getBlockState(p);   // a pipe leaves the water it stood in
            level.setBlock(p, there.getBlock() instanceof LabyrinthPipeWaterBlock ? there.getFluidState().createLegacyBlock() : Blocks.AIR.defaultBlockState(),
                    Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
    }
}
