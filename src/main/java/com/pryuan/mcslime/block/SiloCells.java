package com.pryuan.mcslime.block;

import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The cells of a full-size silo (user 2026-12-26: as large as SR2's, 5x5 with all its ports; one of SR2's metres is 0.64 block): a tank three
 * blocks wide and, with its dome, 4, 6 or 8 rows high, and on each side in use a port of one cell, three rows high. All cells are counted from
 * the core, the middle of the lowest row, where the block entity is. The column over the core is made of {@link SiloBlock}, whose states hold
 * what a model depends on; every other cell is a {@link SiloPartBlock} and knows only how far away its core is.
 * A cell that would hold nothing of the silo (the corners beside the top of the dome) is not taken up.
 */
final class SiloCells {
    /** Cells from the core to a port, rows of the highest tank, rows of a port. */
    static final int REACH = 2, ROWS = 8, PORT_ROWS = 3;

    // Everything below is in px from the silo's axis and its floor, after the models of sheet 136; it follows them when they change.
    private static final double RADIUS = 20.6;
    /** Where the straight wall ends and the dome begins, with 1, 2, 3 and 4 ports. */
    private static final double[] WALL = {41.2, 68.9, 98.3, 98.3};
    /** The dome, as steps: how wide, and how far over the wall each ends. */
    private static final double[][] DOME = {{19.6, 4.8}, {16.7, 9.1}, {12.1, 12.5}, {6.4, 15.5}};
    /** A port that looks to the south (x0, y0, z0, x1, y1, z1): its little body, and the board with the screen over it. */
    private static final double[][] PORT = {{-8, 0, 24, 8, 20, 39.5}, {-8, 13, 24, 8, 48, 31}};
    /** The screen: where its lowest cell begins, how high each of the three is, half its width. Under it is the button. */
    static final double SCREEN_LOW = 21, SCREEN_CELL = 8, SCREEN_HALF = 6.2;

    private static final VoxelShape[][] TANKS = new VoxelShape[SiloBlockEntity.MAX_PORTS][ROWS * 9];
    private static final VoxelShape[][] PORTS = new VoxelShape[4][PORT_ROWS];

    static {
        for (int ports = 1; ports <= SiloBlockEntity.MAX_PORTS; ports++) {
            List<double[]> tank = tank(WALL[ports - 1]);
            for (int y = 0; y < ROWS; y++) for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) TANKS[ports - 1][index(x, y, z)] = cut(tank, x, y, z);
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            List<double[]> port = new ArrayList<>();
            for (double[] b : PORT) port.add(switch (side) {
                case NORTH -> new double[]{b[0], b[1], -b[5], b[3], b[4], -b[2]};
                case EAST -> new double[]{b[2], b[1], b[0], b[5], b[4], b[3]};
                case WEST -> new double[]{-b[5], b[1], b[0], -b[2], b[4], b[3]};
                default -> b;
            });
            for (int y = 0; y < PORT_ROWS; y++) PORTS[side.get2DDataValue()][y] = cut(port, side.getStepX() * REACH, y, side.getStepZ() * REACH);
        }
    }

    private SiloCells() {}

    private static int index(int x, int y, int z) {
        return y * 9 + (x + 1) * 3 + z + 1;
    }

    private static List<double[]> tank(double wall) {
        List<double[]> out = new ArrayList<>();
        round(out, RADIUS, 0, wall);
        double from = wall;
        for (double[] step : DOME) {
            round(out, step[0], from, wall + step[1]);
            from = wall + step[1];
        }
        return out;
    }

    /** Something round, of three boxes like {@link RanchShapes#round}. */
    private static void round(List<double[]> out, double r, double y0, double y1) {
        double a = 0.41 * r, b = 0.75 * r;
        out.add(new double[]{-r, y0, -a, r, y1, a});
        out.add(new double[]{-a, y0, -r, a, y1, r});
        out.add(new double[]{-b, y0, -b, b, y1, b});
    }

    /** What of these boxes lies in one cell. */
    private static VoxelShape cut(List<double[]> boxes, int x, int y, int z) {
        double[] low = {x * 16 - 8, y * 16, z * 16 - 8};
        VoxelShape out = Shapes.empty();
        for (double[] b : boxes) {
            double[] c = new double[6];
            boolean any = true;
            for (int i = 0; i < 3; i++) {
                c[i] = Math.max(0, b[i] - low[i]);
                c[i + 3] = Math.min(16, b[i + 3] - low[i]);
                any &= c[i + 3] - c[i] > 0.01;
            }
            if (any) out = Shapes.or(out, Block.box(c[0], c[1], c[2], c[3], c[4], c[5]));
        }
        return out;
    }

    /** The side of the silo where a port's cell stands; null for a cell of the tank. */
    static @Nullable Direction side(BlockPos cell) {
        int x = cell.getX(), z = cell.getZ();
        if (x == 0 && Math.abs(z) == REACH) return z < 0 ? Direction.NORTH : Direction.SOUTH;
        if (z == 0 && Math.abs(x) == REACH) return x < 0 ? Direction.WEST : Direction.EAST;
        return null;
    }

    /** The number of the port on a side, clockwise from the front; the silo may not have that many. */
    static int port(Direction facing, Direction side) {
        return Math.floorMod(SiloBlock.quarter(side) - SiloBlock.quarter(facing), 4);
    }

    /** The part of the silo in a cell; empty where there is none. A port looks the same however many there are. */
    static VoxelShape shape(int ports, BlockPos cell) {
        int x = cell.getX(), y = cell.getY(), z = cell.getZ();
        if (y < 0 || y >= ROWS) return Shapes.empty();
        Direction side = side(cell);
        if (side != null) return y < PORT_ROWS ? PORTS[side.get2DDataValue()][y] : Shapes.empty();
        return Math.abs(x) > 1 || Math.abs(z) > 1 ? Shapes.empty() : TANKS[ports - 1][index(x, y, z)];
    }

    /** Whether a silo with this many ports takes up a cell. */
    static boolean has(int ports, Direction facing, BlockPos cell) {
        Direction side = side(cell);
        return (side == null || port(facing, side) < ports) && !shape(ports, cell).isEmpty();
    }

    /** All cells of a silo, the core first. */
    static List<BlockPos> of(int ports, Direction facing) {
        List<BlockPos> out = new ArrayList<>();
        out.add(BlockPos.ZERO);
        for (BlockPos p : BlockPos.betweenClosed(-REACH, 0, -REACH, REACH, ROWS - 1, REACH)) if (!p.equals(BlockPos.ZERO) && has(ports, facing, p)) out.add(p.immutable());
        return out;
    }

    /** The block that stands in a cell. */
    static BlockState state(BlockPos cell, Direction facing, int ports) {
        if (cell.getX() != 0 || cell.getZ() != 0) return McSlimeBlocks.SILO_PART.get().at(cell);
        return McSlimeBlocks.SILO.get().defaultBlockState().setValue(SiloBlock.FACING, facing).setValue(SiloBlock.PORTS, ports).setValue(SiloBlock.CELL, SiloBlock.Cell.row(cell.getY()));
    }

    /** Where things that lie about are taken in: round the lowest row of the tank and of every port. */
    static List<AABB> mouths(BlockPos core, Direction facing, int ports) {
        List<AABB> out = new ArrayList<>();
        out.add(new AABB(core).inflate(1.45, 0.45, 1.45));
        Direction side = facing;
        for (int k = 0; k < ports; k++, side = side.getClockWise()) out.add(new AABB(core.relative(side, REACH)).inflate(0.45));
        return out;
    }

    /**
     * What somebody points at. {@code at} and {@code eye} are blocks from the middle of the core's floor. Whoever points at a port is before that port,
     * from whichever side; on the tank it is the side pointed at, on top of it the one the eye is nearest to.
     */
    static SiloBlock.Spot spot(Direction facing, int ports, BlockPos cell, Vec3 at, Direction hit, Vec3 eye) {
        Direction own = side(cell), side = own != null ? own : hit.getAxis() == Direction.Axis.Y ? Direction.getApproximateNearest(eye.x, 0, eye.z) : hit;
        int port = port(facing, side);
        if (port >= ports) return new SiloBlock.Spot(-1, SiloBlock.Part.TANK);
        double across = (at.x * side.getStepZ() - at.z * side.getStepX()) * 16, y = at.y * 16 - SCREEN_LOW;
        boolean front = hit == side || hit == Direction.UP && y < 0;   // the button lies on the body's slope: it is reached from above, too
        if (own == null || !front || Math.abs(across) > SCREEN_HALF || y >= 3 * SCREEN_CELL) return new SiloBlock.Spot(port, SiloBlock.Part.TANK);
        if (y < 0) return new SiloBlock.Spot(port, SiloBlock.Part.BUTTON);
        return new SiloBlock.Spot(port, y < SCREEN_CELL ? SiloBlock.Part.NEXT : y < 2 * SCREEN_CELL ? SiloBlock.Part.CHOSEN : SiloBlock.Part.BEFORE);
    }
}
