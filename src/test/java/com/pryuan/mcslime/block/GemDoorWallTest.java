package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertSame;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The stone round a doorway is that of the walls on its left and right, whatever lies over it. */
class GemDoorWallTest {
    private static final BlockPos FOOT = new BlockPos(100, 64, -200);
    private static final int[] SIZES = {3, 5};

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** A wall with a doorway in it, looked at from one side; places are counted along the wall, up from the hole's foot and out of the wall. */
    private record Wall(Direction face, int size, Map<BlockPos, BlockState> blocks) implements BlockGetter {
        Wall(Direction face, int size) { this(face, size, new HashMap<>()); }

        Direction along() { return face.getAxis() == Direction.Axis.Z ? Direction.EAST : Direction.SOUTH; }

        BlockPos at(int i, int j, int out) { return FOOT.relative(along(), i).above(j).relative(face, out); }

        Wall put(int from, int to, int low, int high, int out, Block stone) {
            for (int i = from; i <= to; i++) for (int j = low; j <= high; j++) blocks.put(at(i, j, out), stone.defaultBlockState());
            return this;
        }

        /** Beside the hole: one stone on the left (west or north), another on the right. */
        Wall sides(Block left, Block right) {
            int half = size / 2;
            return put(-half - 3, -half - 1, 0, size + 2, 0, left).put(half + 1, half + 3, 0, size + 2, 0, right);
        }

        /** Over the hole. */
        Wall over(int out, Block stone) { return put(-size / 2 - 3, size / 2 + 3, size, size + 2, out, stone); }

        void looks(int i, int j, int way, Block due, String what) {
            assertSame(due.defaultBlockState(), GemDoorWall.beside(this, at(i, j, 0), face, size, i, j, way), what + ", from the " + face + " side, " + size + " wide, at " + i + "," + j);
        }

        @Override
        public @Nullable BlockEntity getBlockEntity(BlockPos pos) { return null; }

        @Override
        public BlockState getBlockState(BlockPos pos) { return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }

        @Override
        public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }

        @Override
        public int getHeight() { return 384; }

        @Override
        public int getMinY() { return -64; }
    }

    private static void halves(Wall wall, Block left, Block right, String what) {
        int half = wall.size() / 2;
        for (int j = 0; j < wall.size(); j++) for (int i = -half; i <= half; i++) {
            if (i <= 0) wall.looks(i, j, -1, left, what + ": the left half");
            if (i >= 0) wall.looks(i, j, 1, right, what + ": the right half");
        }
    }

    @Test
    void eachHalfIsLikeTheWallOnItsSide() {
        for (Direction face : Direction.Plane.HORIZONTAL) for (int size : SIZES) {
            halves(new Wall(face, size).sides(Blocks.STONE_BRICKS, Blocks.DEEPSLATE_BRICKS), Blocks.STONE_BRICKS, Blocks.DEEPSLATE_BRICKS, "two walls of different stone");
            halves(new Wall(face, size).sides(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS), Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, "one stone on both sides");
        }
    }

    /** As in the switch room, where a course of other stone juts out right over the bronze door. */
    @Test
    void whatLiesOverTheHoleDoesNotCount() {
        for (Direction face : Direction.Plane.HORIZONTAL) for (int size : SIZES) for (int out = 0; out < 2; out++) {
            Wall same = new Wall(face, size).sides(Blocks.STONE_BRICKS, Blocks.STONE_BRICKS).over(0, Blocks.STONE_BRICKS).over(out, Blocks.POLISHED_BLACKSTONE_BRICKS);
            halves(same, Blocks.STONE_BRICKS, Blocks.STONE_BRICKS, "other stone over the hole, " + out + " before the wall");
            Wall two = new Wall(face, size).sides(Blocks.STONE_BRICKS, Blocks.DEEPSLATE_BRICKS).over(0, Blocks.TUFF_BRICKS).over(out, Blocks.POLISHED_BLACKSTONE_BRICKS);
            halves(two, Blocks.STONE_BRICKS, Blocks.DEEPSLATE_BRICKS, "three kinds of stone, the third " + out + " before the wall");
        }
    }

    @Test
    void rowByRowAndOnlyWhatIsSeenFromThisSide() {
        for (Direction face : Direction.Plane.HORIZONTAL) {
            Wall wall = new Wall(face, 5).sides(Blocks.STONE_BRICKS, Blocks.DEEPSLATE_BRICKS);
            wall.put(-3, -3, 3, 3, 0, Blocks.TUFF_BRICKS);                              // a band in one row runs on into the doorway's corner
            wall.looks(-2, 3, -1, Blocks.TUFF_BRICKS, "a band in the wall");
            wall.looks(-2, 2, -1, Blocks.STONE_BRICKS, "the row under it");
            wall.put(3, 3, 0, 4, 1, Blocks.POLISHED_ANDESITE).put(3, 3, 0, 4, -1, Blocks.POLISHED_BLACKSTONE_BRICKS);
            wall.looks(2, 4, 1, Blocks.POLISHED_ANDESITE, "a layer before the wall");    // what lies behind the wall is not seen
        }
    }

    @Test
    void whereNoStoneStandsBesideTheHole() {
        for (Direction face : Direction.Plane.HORIZONTAL) {
            Wall wall = new Wall(face, 5).sides(Blocks.STONE_BRICKS, Blocks.DEEPSLATE_BRICKS).over(0, Blocks.TUFF_BRICKS);
            wall.put(3, 3, 3, 3, 0, Blocks.DIRT);
            wall.looks(2, 3, 1, Blocks.DEEPSLATE_BRICKS, "beside dirt, the next row");
            wall.put(3, 3, 0, 4, 0, Blocks.DIRT);
            wall.looks(2, 3, 1, Blocks.STONE_BRICKS, "only dirt on this side: the wall across");
            wall.put(-3, -3, 0, 4, 0, Blocks.DIRT);
            wall.looks(2, 4, 1, Blocks.TUFF_BRICKS, "dirt on both sides: what lies over the hole");
            wall.put(3, 3, 0, 4, 0, Blocks.DEEPSLATE_BRICKS).put(3, 3, 0, 4, 1, Blocks.DIRT).put(-3, 3, 5, 5, 0, Blocks.DIRT);
            wall.looks(2, 4, 1, Blocks.DEEPSLATE_BRICKS, "stone behind dirt");
        }
    }
}
