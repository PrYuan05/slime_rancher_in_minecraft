package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * What the wall round a doorway is made of, round the gem doors' round hole and over the bronze door's arch ({@code GemDoorWallModel} draws it),
 * and in the arch over the copper gate and the vault doors ({@link DoorArch}).
 * The user (2026-12-24): the door's edge should simply copy the material next to it; and (2026-12-25, of the bronze door, over which a course of
 * other stone juts out): what it has to take are the blocks to its left and right. So every cell looks like the wall beside the hole in its own
 * row, on either side of the wall by itself: the left half of the doorway like the wall on the left, the right half like the one on the right.
 * What lies over the hole counts only where no stone stands beside it.
 */
public final class GemDoorWall {
    private GemDoorWall() {}

    /** {@link #beside(BlockGetter, BlockPos, Direction, int, int, int, int)} on the cell's own side; of the middle column its western or northern half. */
    public static BlockState beside(BlockGetter level, BlockPos cell, Direction face, int size, int i, int j) {
        return beside(level, cell, face, size, i, j, i > 0 ? 1 : -1);
    }

    /**
     * @param cell a cell of a door {@code size} blocks wide, {@code i} beside its middle column (east or south of it) and {@code j} up
     * @param face the side of the wall that is looked at
     * @param way  1 for the wall east or south of the doorway, -1 for the other
     */
    public static BlockState beside(BlockGetter level, BlockPos cell, Direction face, int size, int i, int j, int way) {
        return beside(level, cell, face, size / 2 + i, size / 2 - i, j, size, way);
    }

    /**
     * The same for a doorway of any width.
     *
     * @param before how many of the doorway's cells lie west or north of this one in its row
     * @param after  how many on the other side
     * @param j      how many under it
     * @param rows   how high the doorway is
     */
    public static BlockState beside(BlockGetter level, BlockPos cell, Direction face, int before, int after, int j, int rows, int way) {
        Direction along = face.getAxis() == Direction.Axis.Z ? Direction.EAST : Direction.SOUTH;
        BlockPos west = cell.relative(along, -before - 1), east = cell.relative(along, after + 1), own = way > 0 ? east : west, other = way > 0 ? west : east;
        BlockPos over = cell.above(rows - j);
        // where grass, soil or nothing is seen beside the hole: the rows next to it, the wall across, what lies over the hole
        for (BlockPos p : List.of(own, j > 0 ? own.below() : own, j < rows - 1 ? own.above() : own, other, over)) {
            BlockState s = seen(level, p, face);
            if (s != null) return s;
        }
        // stone that lies behind grass or soil
        for (BlockPos p : List.of(own, other, over)) if (stone(level.getBlockState(p))) return level.getBlockState(p);
        return most(level, west.below(j), face, along, before + after + 2, rows);
    }

    /** The stone seen at {@code p} from the side {@code face}: a block before it hides it. Null where anything else is seen. */
    private static @Nullable BlockState seen(BlockGetter level, BlockPos p, Direction face) {
        BlockState before = level.getBlockState(p.relative(face)), s = before.isSolidRender() ? before : level.getBlockState(p);
        return stone(s) ? s : null;
    }

    private static boolean stone(BlockState s) {
        return s.isSolidRender() && s.getRenderShape() == RenderShape.MODEL && PlortDoorBlockEntity.isRock(s);
    }

    /**
     * The stone that most of the doorway is seen in; a door that stands free is of pale labyrinth stone.
     *
     * @param side the cell beside the doorway's lowest row, to the west or north, and {@code width} from there to the one on the other side
     */
    private static BlockState most(BlockGetter level, BlockPos side, Direction face, Direction along, int width, int rows) {
        Map<BlockState, Integer> count = new HashMap<>();
        BlockState best = null;
        for (int a = 0; a <= width; a++) for (int up = 0; up <= rows; up++) {
            if (a > 0 && a < width && up < rows) continue;
            BlockState s = seen(level, side.relative(along, a).above(up), face);
            if (s != null && count.merge(s, 1, Integer::sum) > (best == null ? 0 : count.get(best))) best = s;
        }
        return best != null ? best : McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get().defaultBlockState();
    }
}
