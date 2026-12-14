package com.pryuan.mcslime.item;

import java.util.List;

import com.pryuan.mcslime.block.BrassFrameGeometry;
import com.pryuan.mcslime.block.LabyrinthBrassRingBlock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.player.Player;

/**
 * Places a whole brass ring at once. Clicking the side of a block mounts the ring on that wall, standing up, with its
 * bottom-middle cell on the clicked spot. Clicking a floor or ceiling stands the ring up facing the player; sneaking
 * lays it flat on that floor or ceiling instead. Nothing is placed unless every cell is free.
 */
public class LabyrinthBrassRingItem extends BlockItem {
    public LabyrinthBrassRingItem(LabyrinthBrassRingBlock block, Properties properties) {
        super(block, properties);
    }

    private LabyrinthBrassRingBlock ring() {
        return (LabyrinthBrassRingBlock) getBlock();
    }

    private static Direction facingFor(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        Player player = context.getPlayer();
        if (face.getAxis().isHorizontal() || (player != null && player.isSecondaryUseActive())) {
            return face;
        }
        return context.getHorizontalDirection().getOpposite();
    }

    @Override
    protected BlockState getPlacementState(BlockPlaceContext context) {
        LabyrinthBrassRingBlock ring = ring();
        Direction facing = facingFor(context);
        int d = ring.diameter();
        int middle = LabyrinthBrassRingBlock.cellIndex(d, (d - 1) / 2, 0);
        BlockState state = ring.defaultBlockState().setValue(LabyrinthBrassRingBlock.FACING, facing)
                .setValue(ring.cellProperty(), middle);
        return canPlace(context, state) ? state : null;
    }

    @Override
    protected boolean placeBlock(BlockPlaceContext context, BlockState state) {
        LabyrinthBrassRingBlock ring = ring();
        Direction facing = state.getValue(LabyrinthBrassRingBlock.FACING);
        Level level = context.getLevel();
        BlockPos origin = LabyrinthBrassRingBlock.bottomLeftFromBottomMiddle(context.getClickedPos(), facing, ring.diameter());
        List<int[]> cells = LabyrinthBrassRingBlock.cells(ring.diameter());
        for (int[] c : cells) {
            BlockPos p = BrassFrameGeometry.offset(origin, facing, c[0], c[1]);
            if (!p.equals(context.getClickedPos()) && !level.getBlockState(p).canBeReplaced()) {
                return false;
            }
            if (!level.isInWorldBounds(p)) {
                return false;
            }
        }
        LabyrinthBrassRingBlock.place(level, origin, facing, ring, Block.UPDATE_ALL_IMMEDIATE);
        return true;
    }
}
