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
 * What the wall round a round gem door is made of. The user (2026-12-24): the door's edge should simply copy the material next to it. So every
 * cell of the doorway looks like the stone that is seen beside it, on either side of the wall by itself, right up to the edge of the round hole
 * ({@code GemDoorWallModel} draws it).
 */
public final class GemDoorWall {
    private GemDoorWall() {}

    /**
     * @param cell a cell of a door {@code size} blocks wide, {@code i} beside its middle column and {@code j} up
     * @param face the side of the wall that is looked at
     */
    public static BlockState beside(BlockGetter level, BlockPos cell, Direction face, int size, int i, int j) {
        Direction along = face.getAxis() == Direction.Axis.Z ? Direction.EAST : Direction.SOUTH, out = i > 0 ? along : along.getOpposite();
        boolean side = Math.abs(i) == size / 2, top = j == size - 1;
        BlockPos beside = cell.relative(out), above = cell.above();
        BlockState a = side ? seen(level, beside, face) : null, b = top ? seen(level, above, face) : null;
        if (a != null && b != null && a != b && seen(level, beside.above(), face) == b) return b;     // a corner: like two of the three
        if (a != null || b != null) return a != null ? a : b;
        // grass, soil or nothing is seen there: the nearest stone, whether it is seen or lies behind that
        List<BlockPos> near = side ? List.of(beside.above(), beside.below(), above) : List.of(above.relative(along), above.relative(along.getOpposite()));
        for (BlockPos p : near) {
            BlockState s = side || top ? seen(level, p, face) : null;
            if (s != null) return s;
        }
        if (side && stone(level.getBlockState(beside))) return level.getBlockState(beside);
        if (top && stone(level.getBlockState(above))) return level.getBlockState(above);
        return most(level, cell.relative(along, -i).below(j), face, along, size);
    }

    /** The stone seen at {@code p} from the side {@code face}: a block before it hides it. Null where anything else is seen. */
    private static @Nullable BlockState seen(BlockGetter level, BlockPos p, Direction face) {
        BlockState before = level.getBlockState(p.relative(face)), s = before.isSolidRender() ? before : level.getBlockState(p);
        return stone(s) ? s : null;
    }

    private static boolean stone(BlockState s) {
        return s.isSolidRender() && s.getRenderShape() == RenderShape.MODEL && PlortDoorBlockEntity.isRock(s);
    }

    /** The stone that most of the doorway is seen in; a door that stands free is of pale labyrinth stone. */
    private static BlockState most(BlockGetter level, BlockPos foot, Direction face, Direction along, int size) {
        Map<BlockState, Integer> count = new HashMap<>();
        BlockState best = null;
        int half = size / 2;
        for (int a = -half - 1; a <= half + 1; a++) for (int up = 0; up <= size; up++) {
            if (Math.abs(a) <= half && up < size) continue;
            BlockState s = seen(level, foot.relative(along, a).above(up), face);
            if (s != null && count.merge(s, 1, Integer::sum) > (best == null ? 0 : count.get(best))) best = s;
        }
        return best != null ? best : McSlimeBlocks.LABYRINTH_SKY_SMOOTH.get().defaultBlockState();
    }
}
