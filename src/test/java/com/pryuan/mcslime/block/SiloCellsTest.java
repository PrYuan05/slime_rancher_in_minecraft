package com.pryuan.mcslime.block;

import com.pryuan.mcslime.block.SiloBlock.Part;
import com.pryuan.mcslime.block.SiloBlock.Spot;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** The cells of a full-size silo: how many, that they fit together, that each finds its core, and what a look at one of them means. */
class SiloCellsTest {
    private static final BlockPos CORE = new BlockPos(40, 70, -30);

    /** A few blocks in empty air. */
    private record World(Map<BlockPos, BlockState> blocks) implements BlockGetter {
        World() {
            this(new HashMap<>());
        }

        void silo(BlockPos core, Direction facing, int ports) {
            for (BlockPos cell : SiloCells.of(ports, facing)) assertNull(blocks.put(core.offset(cell), SiloCells.state(cell, facing, ports)), "two blocks in one cell");
        }

        void small(BlockPos core, Direction facing, int ports) {
            BlockState low = McSlimeBlocks.SILO.get().defaultBlockState().setValue(SiloBlock.FACING, facing).setValue(SiloBlock.PORTS, ports);
            blocks.put(core, low);
            blocks.put(core.above(), low.setValue(SiloBlock.CELL, SiloBlock.Cell.UPPER));
        }

        @Override public BlockState getBlockState(BlockPos pos) { return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
        @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        @Override public int getHeight() { return 384; }
        @Override public int getMinY() { return -64; }

        /** What somebody sees who looks from one place to another. */
        Spot look(Vec3 from, Vec3 to) {
            BlockHitResult first = null;
            for (var e : blocks.entrySet()) {
                BlockHitResult r = e.getValue().getShape(this, e.getKey()).clip(from, to, e.getKey());
                if (r != null && (first == null || r.getLocation().distanceToSqr(from) < first.getLocation().distanceToSqr(from))) first = r;
            }
            assertNotNull(first, "nothing there between " + from + " and " + to);
            return SiloBlock.spotAt(this, first, from);
        }
    }

    /** A place before a side: px from its middle to the right, px up from the floor, px out from the axis. */
    private static Vec3 place(Direction side, double right, double up, double out) {
        return Vec3.atBottomCenterOf(CORE).add(Vec3.atLowerCornerOf(side.getClockWise().getUnitVec3i()).scale(right / 16)).add(0, up / 16, 0).add(Vec3.atLowerCornerOf(side.getUnitVec3i()).scale(out / 16));
    }

    @Test
    void itIsAsLargeAsTheUserChose() {
        int[] rows = {4, 6, 8, 8};
        for (Direction facing : Direction.Plane.HORIZONTAL) for (int ports = 1; ports <= SiloBlockEntity.MAX_PORTS; ports++) {
            List<BlockPos> cells = SiloCells.of(ports, facing);
            String what = ports + " ports, front to the " + facing;
            assertEquals(BlockPos.ZERO, cells.getFirst(), what);
            assertEquals(cells.size(), new HashSet<>(cells).size(), what + ": a cell twice");
            assertEquals(rows[ports - 1], cells.stream().mapToInt(BlockPos::getY).max().orElseThrow() + 1, what + ": rows");
            assertEquals(3 * ports, cells.stream().filter(c -> SiloCells.side(c) != null).count(), what + ": cells of ports");
            for (int y = 0; y < rows[ports - 1] - 1; y++) {
                int row = y;
                assertEquals(9, cells.stream().filter(c -> c.getY() == row && SiloCells.side(c) == null).count(), what + ": the tank in row " + y);
            }
            if (ports > 1) assertTrue(new HashSet<>(cells).containsAll(SiloCells.of(ports - 1, facing)), what + ": the next port should leave every cell in use");
            for (int k = 0; k < 4; k++) {
                Direction side = Direction.from2DDataValue(facing.get2DDataValue() + k);
                assertEquals(k < ports, cells.contains(BlockPos.ZERO.relative(side, 2)), what + ": a port to the " + side);
            }
        }
    }

    @Test
    void everyCellHoldsAPieceAndFindsItsCore() {
        for (Direction facing : Direction.Plane.HORIZONTAL) for (int ports = 1; ports <= SiloBlockEntity.MAX_PORTS; ports++) {
            World world = new World();
            world.silo(CORE, facing, ports);
            BlockPos beside = CORE.offset(0, 0, 5), over = CORE.above(8);
            world.small(beside, facing, 2);
            world.small(over, facing, 1);
            for (BlockPos cell : SiloCells.of(ports, facing)) {
                BlockPos at = CORE.offset(cell);
                AABB box = world.getBlockState(at).getShape(world, at).bounds();
                assertTrue(box.minX >= 0 && box.minY >= 0 && box.minZ >= 0 && box.maxX <= 1 && box.maxY <= 1 && box.maxZ <= 1, "the shape at " + cell + " reaches out of its cell: " + box);
                assertEquals(CORE, SiloBlock.coreOf(world, at), "the core of the cell at " + cell);
            }
            assertEquals(over, SiloBlock.coreOf(world, over.above()));
            assertEquals(beside, SiloBlock.coreOf(world, beside.above()));
            assertNull(SiloBlock.coreOf(world, CORE.offset(3, 0, 0)));
            BlockState core = world.getBlockState(CORE);
            if (ports > 1) {   // cells of a port that the silo no longer has
                world.blocks().put(CORE, core.setValue(SiloBlock.PORTS, 1));
                Direction last = facing;
                for (int k = 1; k < ports; k++) last = last.getClockWise();
                assertNull(SiloBlock.coreOf(world, CORE.relative(last, 2)));
            }
            world.blocks().remove(CORE);
            for (BlockPos cell : SiloCells.of(ports, facing)) assertNull(SiloBlock.coreOf(world, CORE.offset(cell)), "a cell without its core at " + cell);
        }
    }

    @Test
    void aLookAtAPortFindsItsScreenAndButton() {
        for (Direction facing : Direction.Plane.HORIZONTAL) for (int ports = 1; ports <= SiloBlockEntity.MAX_PORTS; ports++) {
            World world = new World();
            world.silo(CORE, facing, ports);
            Direction side = facing;
            for (int k = 0; k < 4; k++, side = side.getClockWise()) {
                String what = ports + " ports, front to the " + facing + ", seen from the " + side;
                if (k >= ports) {
                    for (double up : new double[]{5, 25, 33, 41, 45}) assertEquals(new Spot(-1, Part.TANK), world.look(place(side, 0, up, 90), place(side, 0, up, 0)), what);
                    continue;
                }
                for (double right : new double[]{-5, 0, 5}) {
                    assertEquals(new Spot(k, Part.BEFORE), world.look(place(side, right, 41, 90), place(side, right, 41, 0)), what);
                    assertEquals(new Spot(k, Part.CHOSEN), world.look(place(side, right, 33, 90), place(side, right, 33, 0)), what);
                    assertEquals(new Spot(k, Part.NEXT), world.look(place(side, right, 25, 90), place(side, right, 25, 0)), what);
                    assertEquals(new Spot(k, Part.BUTTON), world.look(place(side, right, 10, 90), place(side, right, 10, 0)), what);
                    // from where somebody stands who has the screen before them, and looks down at the button or along at the cells
                    Vec3 eye = place(side, 6, 1.62 * 16, 78);
                    assertEquals(new Spot(k, Part.BUTTON), world.look(eye, place(side, right, 17, 31)), what);
                    assertEquals(new Spot(k, Part.CHOSEN), world.look(eye, place(side, right, 33, 30)), what);
                }
                assertEquals(new Spot(k, Part.TANK), world.look(place(side, 7.5, 33, 90), place(side, 7.5, 33, 0)), what + ": the board beside the screen");
                assertEquals(new Spot(k, Part.TANK), world.look(place(side, 0, 55, 90), place(side, 0, 55, 0)), what + ": the tank over the port");
                assertEquals(new Spot(k, Part.TANK), world.look(place(side, 0, 200, 40), place(side, 0, 0, 2)), what + ": the dome from above, from that side");
                assertEquals(new Spot(k, Part.TANK), world.look(place(side, 90, 30, 30), place(side, 0, 30, 30)), what + ": the side of the port");
            }
        }
    }

    @Test
    void waterDoesNotWashItAway() {
        for (Block block : List.of(McSlimeBlocks.SILO.get(), McSlimeBlocks.SILO_PART.get())) for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            state.initCache();
            assertFalse(state.canBeReplaced(Fluids.WATER), state + " would give way to a bucket of water");
        }
    }

    @Test
    void savedSmallSilosKeepTheirStates() {
        assertEquals("half", SiloBlock.CELL.getName());
        assertEquals("lower", SiloBlock.CELL.getName(SiloBlock.Cell.LOWER));
        assertEquals("upper", SiloBlock.CELL.getName(SiloBlock.Cell.UPPER));
        assertEquals(SiloBlock.Cell.LOWER, McSlimeBlocks.SILO.get().defaultBlockState().getValue(SiloBlock.CELL));
    }
}
