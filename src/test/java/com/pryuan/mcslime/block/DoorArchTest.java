package com.pryuan.mcslime.block;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The stone over the round-topped doors: it fills what their frames leave of the square hole, once, and stops you where it is seen. */
class DoorArchTest {
    private static final List<DoorArch> ALL = List.of(DoorArch.FOUR_WIDE, DoorArch.FIVE_WIDE);

    @BeforeAll
    static void boot() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    /** How high a stone's lower edge lies over {@code x} px of its cell. */
    private static double low(DoorArch.Piece p, double x) { return p.lowFrom() + (p.lowTo() - p.lowFrom()) * (x - p.from()) / (p.to() - p.from()); }

    @Test
    void theStoneFillsTheHoleOverTheArchOnce() {
        for (DoorArch arch : ALL) for (int column = 0; column < arch.columns; column++) for (int row = 0; row < arch.rows; row++) {
            for (DoorArch.Piece p : arch.stone(column, row)) {
                assertTrue(p.from() >= 0 && p.to() <= 16 && p.from() < p.to() && Math.min(p.lowFrom(), p.lowTo()) >= 0 && Math.max(p.lowFrom(), p.lowTo()) <= 16, "inside its cell: " + p);
            }
            for (double x = 0.125; x < 16; x += 0.25) for (double y = 0.125; y < 16; y += 0.25) {
                double edge = arch.edge(16 * column + x), over = 16 * row + y - edge;
                if (Math.abs(over) < 0.01) continue;
                int due = over > 0 ? 1 : 0, way = 16 * column + x < 8 * arch.columns ? -1 : 1, is = 0;
                for (DoorArch.Piece p : arch.stone(column, row)) if (x > p.from() && x < p.to() && y > low(p, x)) {
                    is++;
                    assertEquals(way, p.way(), "each half is like the wall on its side");
                }
                assertEquals(due, is, arch.columns + " wide, cell " + column + "," + row + " at " + x + "," + y);
            }
        }
    }

    /** The outsides of the frames, as {@code scripts/sr2/labyrinth_copper_gate.py}, {@code build_shadow_door_small.py} and {@code build_shadow_door_big.py} make them. */
    @Test
    void itLiesCloseToTheFrame() {
        for (double x = 0.5; x < 64; x++) {
            double round = Math.sqrt(32 * 32 - (x - 32) * (x - 32)), edge = DoorArch.FOUR_WIDE.edge(x) - 32;
            assertTrue(edge > round - 1.0E-6 && Math.hypot(edge, x - 32) < 32 / Math.cos(Math.toRadians(11.25)) + 1.0E-6, "a half circle of radius 32 px, " + x + ": " + edge);
        }
        assertEquals(64, DoorArch.FOUR_WIDE.edge(32), 1.0E-6, "its top touches the wall over the hole");
        for (double x = 0.5; x < 80; x++) {
            double edge = DoorArch.FIVE_WIDE.edge(x), a = Math.abs(x - 40);
            if (a > 34) assertEquals(58, edge, 1.0E-6, "beside the round part it stands on the crossbar");
            else assertTrue(edge > 56 + Math.sqrt(34 * 34 - a * a) - 1.0E-6 && edge < 91, "a circle of radius 34 px, " + x + ": " + edge);
        }
        assertEquals(90, DoorArch.FIVE_WIDE.edge(40), 1.0E-6);
        assertTrue(DoorArch.FIVE_WIDE.edge(16) < 80.1, "the big door's corner cells are stone all through");
    }

    /** From where the arch leaves the hole's side to where it meets the hole's top: there the wall's own blocks are seen. */
    @Test
    void theUndersideRunsAlongTheArchWithoutAGap() {
        for (DoorArch arch : ALL) for (int way = -1; way <= 1; way += 2) {
            List<double[]> run = new ArrayList<>();
            for (int column = 0; column < arch.columns; column++) for (int row = 0; row < arch.rows; row++) for (DoorArch.Under u : arch.under(column, row)) {
                if (u.way() != way) continue;
                run.add(new double[]{u.start(), u.length(), 16 * column + u.x0(), 16 * row + u.y0(), 16 * column + u.x1(), 16 * row + u.y1()});
                assertTrue(Math.floor(u.start() / 16 + 1.0E-6) * 16 + 16 >= u.start() + u.length() - 1.0E-6, "a piece of the texture is not longer than it: " + u);
                assertTrue(arch.stone(column, row).stream().anyMatch(p -> p.way() == u.way()), "there is stone over it in the same cell: " + column + "," + row + " " + u);
            }
            run.sort(Comparator.comparingDouble(r -> r[0]));
            double x = way < 0 ? 0 : 16 * arch.columns, at = run.getFirst()[0], y = run.getFirst()[3];
            assertEquals(arch.edge(x), y, 1.0E-6, "from the hole's side");
            for (double[] r : run) {
                assertEquals(at, r[0], 1.0E-6, "goes on where the last one ended");
                assertEquals(0, Math.hypot(r[2] - x, r[3] - y), 1.0E-6);
                at += r[1];
                x = r[4];
                y = r[5];
            }
            assertEquals(arch.edge(x), y, 1.0E-6);
            assertTrue(Math.abs(x - 8 * arch.columns) < 1.0E-6 || Math.abs(y - 16 * arch.rows) < 1.0E-6, "as far as the middle or the hole's top: " + x + "," + y);
        }
    }

    private static double volume(VoxelShape shape) {
        double sum = 0;
        for (AABB b : shape.toAabbs()) sum += b.getXsize() * b.getYsize() * b.getZsize();
        return sum;
    }

    @Test
    void whatStandsInTheWayIsWhatIsSeen() {
        for (DoorArch arch : ALL) for (int column = 0; column < arch.columns; column++) for (int row = 0; row < arch.rows; row++) {
            double stone = 0;
            for (DoorArch.Piece p : arch.stone(column, row)) stone += (p.to() - p.from()) * (16 - (p.lowFrom() + p.lowTo()) / 2) / 256;
            VoxelShape x = arch.shape(column, row, Direction.Axis.X), z = arch.shape(column, row, Direction.Axis.Z);
            String cell = arch.columns + " wide, cell " + column + "," + row;
            assertEquals(stone, volume(x), 0.05, cell);
            assertEquals(volume(x), volume(z), 1.0E-9, cell);
            assertEquals(volume(x), volume(arch.shape(arch.columns - 1 - column, row, Direction.Axis.X)), 1.0E-9, cell + " is like the one across");
            if (x.isEmpty()) continue;
            assertEquals(1, x.bounds().maxY, 1.0E-9, cell + " hangs from the wall");
            assertEquals(x.bounds().minX, z.bounds().minZ, 1.0E-9, cell);
            assertEquals(x.bounds().maxX, z.bounds().maxZ, 1.0E-9, cell);
        }
        for (int column : new int[]{0, 4}) assertEquals(1, volume(DoorArch.FIVE_WIDE.shape(column, 5, Direction.Axis.X)), 1.0E-9);
    }

    /** A player walks through under the arch: nothing hangs lower than two blocks up, and the middle is free to the top. */
    @Test
    void theWayThroughStaysFree() {
        for (DoorArch arch : ALL) for (int column = 0; column < arch.columns; column++) for (int row = 0; row < 2; row++) assertTrue(arch.stone(column, row).isEmpty());
        for (int column : new int[]{1, 2}) for (int row = 0; row < 3; row++) assertTrue(DoorArch.FOUR_WIDE.shape(column, row, Direction.Axis.X).isEmpty());
        for (int column = 1; column < 4; column++) for (int row = 0; row < 4; row++) assertTrue(DoorArch.FIVE_WIDE.shape(column, row, Direction.Axis.Z).isEmpty());
    }

    /** Whichever way a gate or a door counts its cells: for the arch they are counted from the west or the north, and from the floor. */
    @Test
    void everyCellOfADoorKnowsItsPlace() {
        for (int turn = 0; turn < 4; turn++) for (int part = 0; part < 16; part++) {
            DoorArch.Cell at = LabyrinthCopperGateBlock.archCell(turn, part);
            if (turn % 2 != 0) {
                assertNull(at, "askew, a gate has no stone over it");
                continue;
            }
            Direction.Axis along = turn == 0 ? Direction.Axis.X : Direction.Axis.Z;
            BlockPos pos = LabyrinthCopperGateBlock.step(BlockPos.ZERO, turn, part % 4), last = LabyrinthCopperGateBlock.step(BlockPos.ZERO, turn, 3);
            assertEquals(new DoorArch.Cell(DoorArch.FOUR_WIDE, along, pos.get(along) - Math.min(0, last.get(along)), part / 4), at, "turned " + turn + ", part " + part);
            assertEquals(0, pos.get(turn == 0 ? Direction.Axis.Z : Direction.Axis.X));
        }
        for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) for (ShadowSundialDoorBlock.Style style : ShadowSundialDoorBlock.Style.values()) {
            DoorArch arch = style == ShadowSundialDoorBlock.Style.VAULT ? DoorArch.FIVE_WIDE : style == ShadowSundialDoorBlock.Style.VAULT_SMALL ? DoorArch.FOUR_WIDE : null;
            for (int part = 0; part <= 30; part++) {
                DoorArch.Cell at = ShadowSundialDoorBlock.archCell(style, part, axis);
                if (arch == null || part == 0 || part > arch.columns * arch.rows) assertNull(at, style + " " + part);
                else assertEquals(part, (arch.rows - 1 - at.row()) * arch.columns + at.column() + 1, "row by row from the top: " + at);
                if (at != null) assertTrue(at.arch() == arch && at.along() == axis && at.column() >= 0 && at.column() < arch.columns, style + " " + part + " " + at);
            }
        }
    }

    @Test
    void theCornerOfAHoleIsItsTopRowsEnd() {
        for (DoorArch arch : ALL) for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
            DoorArch.Cell cell = new DoorArch.Cell(arch, axis, 1, 2);
            assertEquals(new DoorArch.Cell(arch, axis, 0, arch.rows - 1), cell.corner(-1));
            assertEquals(new DoorArch.Cell(arch, axis, arch.columns - 1, arch.rows - 1), cell.corner(1));
        }
    }
}
