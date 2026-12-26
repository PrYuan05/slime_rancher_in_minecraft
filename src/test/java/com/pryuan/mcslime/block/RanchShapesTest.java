package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pryuan.mcslime.block.SiloBlock.Part;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.Test;

/** The ranch's machines can be clicked where their models show something to click, and their shapes turn with them. */
class RanchShapesTest {
    private static final BlockPos LOW = new BlockPos(40, 70, -30);
    private static final List<SiloBlock.Cell> HALVES = List.of(SiloBlock.Cell.LOWER, SiloBlock.Cell.UPPER);

    private static BlockState silo(Direction facing, int ports, SiloBlock.Cell half) {
        return McSlimeBlocks.SILO.get().defaultBlockState().setValue(SiloBlock.FACING, facing).setValue(SiloBlock.PORTS, ports).setValue(SiloBlock.CELL, half);
    }

    /** A place before a side of the silo: px from its middle to the right, px up, px out from its axis. */
    private static Vec3 place(Direction side, double right, double up, double out) {
        return Vec3.atBottomCenterOf(LOW).add(Vec3.atLowerCornerOf(side.getClockWise().getUnitVec3i()).scale(right / 16)).add(0, up / 16, 0)
                .add(Vec3.atLowerCornerOf(side.getUnitVec3i()).scale(out / 16));
    }

    /** What someone hits who stands two blocks before a side of the silo and looks straight at this place of it: px from its middle to the right, px up. */
    private static SiloBlock.Spot click(Direction facing, int ports, Direction side, double right, double up) {
        return look(facing, ports, place(side, right, up, 40), place(side, right, up, 0));
    }

    /** Which part of the silo a look from one place to another hits. */
    private static SiloBlock.Spot look(Direction facing, int ports, Vec3 from, Vec3 to) {
        BlockHitResult first = null;
        BlockState hit = null;
        for (SiloBlock.Cell half : HALVES) {
            BlockPos pos = half == SiloBlock.Cell.LOWER ? LOW : LOW.above();
            BlockState state = silo(facing, ports, half);
            BlockHitResult r = state.getShape(EmptyBlockGetter.INSTANCE, pos).clip(from, to, pos);
            if (r != null && (first == null || r.getLocation().distanceToSqr(from) < first.getLocation().distanceToSqr(from))) {
                first = r;
                hit = state;
            }
        }
        assertNotNull(first, "nothing there to click between " + from + " and " + to);
        return SiloBlock.spot(hit, first.getBlockPos(), first, from);
    }

    private static final Part[] ROWS = {Part.BEFORE, Part.CHOSEN, Part.NEXT};

    @Test
    void everyPlaceOfTheSiloIsKnown() {
        for (Direction facing : Direction.Plane.HORIZONTAL) for (int ports = 1; ports <= SiloBlockEntity.MAX_PORTS; ports++) {
            Direction side = facing;
            for (int port = 0; port < 4; port++, side = side.getClockWise()) {
                String what = "silo to the " + facing + " with " + ports + " ports, side " + port;
                if (port >= ports) {
                    for (double up : new double[]{5, 10, 13, 19}) assertEquals(new SiloBlock.Spot(-1, Part.TANK), click(facing, ports, side, 0, up), what);
                    continue;
                }
                for (int row = 0; row < ROWS.length; row++) for (double right : new double[]{-2.8, 0, 2.8}) for (double up : new double[]{0.1, 1, 1.9}) {
                    assertEquals(new SiloBlock.Spot(port, ROWS[row]), click(facing, ports, side, right, SiloBlock.BUTTON_Y[row] + up), what + ", row " + row);
                }
                assertEquals(new SiloBlock.Spot(port, Part.TANK), click(facing, ports, side, 0, 19), what + ": the panel's upper edge is a part of the tank");
                assertEquals(new SiloBlock.Spot(port, Part.BUTTON), click(facing, ports, side, 0, 5), what + ": the button is on the little body under the screen");
                assertEquals(new SiloBlock.Spot(port, Part.TANK), click(facing, ports, side, 5.5, 13), what + ": the tank beside it");
                assertEquals(new SiloBlock.Spot(port, Part.TANK), look(facing, ports, place(side, 2, 60, 9), place(side, 2, 8, 1)), what + ": the dome from above, seen from this side");
            }
        }
    }

    /** The little body before a panel hides a part of its lowest row from someone who stands there and looks down at it. The row is found all the same. */
    @Test
    void aPlayerWhoStandsBeforeTheSiloReachesEveryRow() {
        for (Direction facing : Direction.Plane.HORIZONTAL) for (int ports = 1; ports <= SiloBlockEntity.MAX_PORTS; ports++) {
            Direction side = facing;
            for (int port = 0; port < ports; port++, side = side.getClockWise()) {
                for (int row = 0; row < ROWS.length; row++) for (double away : new double[]{20, 40, 64}) for (double aside : new double[]{-16, 0, 16}) for (double up : new double[]{0.3, 1.1, 1.8}) {
                    Vec3 eye = place(side, aside, 1.62 * 16, 8 + away), cell = place(side, 0, SiloBlock.BUTTON_Y[row] + up, 8);
                    assertEquals(new SiloBlock.Spot(port, ROWS[row]), look(facing, ports, eye, cell.add(cell.subtract(eye).scale(0.05))),
                            "silo to the " + facing + " with " + ports + " ports, port " + port + ", row " + row + ", from " + away + " px away and " + aside + " px aside, " + up + " px up on it");
                }
            }
        }
    }

    @Test
    void theSiloGrowsWithItsPorts() {
        double before = 0;
        for (int ports = 1; ports <= SiloBlockEntity.MAX_PORTS; ports++) {
            double top = silo(Direction.NORTH, ports, SiloBlock.Cell.UPPER).getShape(EmptyBlockGetter.INSTANCE, LOW.above()).max(Direction.Axis.Y);
            assertTrue(top > before && top < 1, ports + " ports: " + top);
            before = top;
        }
    }

    /** A machine's front, its screen's slab and its back turn round with FACING, and none reaches out of its own block. */
    @Test
    void theShapesTurnWithTheMachines() {
        for (var block : List.of(McSlimeBlocks.AUTO_FEEDER, McSlimeBlocks.PLORT_COLLECTOR, McSlimeBlocks.SLIME_MUSIC_BOX, McSlimeBlocks.HARVESTER)) {
            for (BlockState state : block.get().getStateDefinition().getPossibleStates()) {
                VoxelShape shape = state.getShape(EmptyBlockGetter.INSTANCE, LOW);
                AABB box = shape.bounds();
                assertTrue(box.minX > -1e-6 && box.minZ > -1e-6 && box.maxX < 1 + 1e-6 && box.maxZ < 1 + 1e-6 && box.minY > -1e-6, state + ": " + box);
                Direction f = state.getValue(DynamicZoneBlock.FACING);
                AABB south = state.setValue(DynamicZoneBlock.FACING, Direction.SOUTH).getShape(EmptyBlockGetter.INSTANCE, LOW).bounds();
                double front = switch (f) { case SOUTH -> box.maxZ; case NORTH -> 1 - box.minZ; case EAST -> box.maxX; default -> 1 - box.minX; };
                assertEquals(south.maxZ, front, 1e-6, state.toString());
            }
        }
    }

    /** No machine takes light away from itself, whichever way it stands; the refinery's plain blocks still do. */
    @Test
    void daylightReachesEveryMachine() {
        for (var block : List.of(McSlimeBlocks.AUTO_FEEDER, McSlimeBlocks.PLORT_COLLECTOR, McSlimeBlocks.SLIME_MUSIC_BOX, McSlimeBlocks.HARVESTER, McSlimeBlocks.PLORT_INTAKE,
                McSlimeBlocks.GARDEN_DOME, McSlimeBlocks.PLORT_PRICE_SIGN, McSlimeBlocks.MARKET_LINK, McSlimeBlocks.REFINERY_LINK, McSlimeBlocks.SILO)) {
            for (BlockState state : block.get().getStateDefinition().getPossibleStates()) assertEquals(0, dampening(state), state.toString());
        }
        for (BlockState state : McSlimeBlocks.REFINERY.get().getStateDefinition().getPossibleStates()) {
            assertEquals(state.getValue(RefineryBlock.FORMED) ? 0 : 1, dampening(state), state.toString());
        }
        for (var part : List.of(McSlimeBlocks.REFINERY_CASING, McSlimeBlocks.REFINERY_BASE)) {
            for (BlockState state : part.get().getStateDefinition().getPossibleStates()) {
                assertEquals(state.getValue(RefineryPartBlock.VISUAL) == RefineryPartBlock.FormedVisual.NONE ? 1 : 0, dampening(state), state.toString());
            }
        }
    }

    /** The levels of daylight a block takes away, worked out here: without the game's own start the state still says 0. */
    private static int dampening(BlockState state) {
        state.initCache();
        return state.getLightDampening();
    }
}
