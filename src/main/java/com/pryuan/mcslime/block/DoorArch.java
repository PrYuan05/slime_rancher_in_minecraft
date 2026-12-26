package com.pryuan.mcslime.block;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The stone over a door with a round top: the barred copper gate ({@link LabyrinthCopperGateBlock}) and the two Shadow vault doors
 * ({@link ShadowSundialDoorBlock}). Their hole is square; what the round frame leaves of it is wall, as SR2's arches are (user 2026-12-26:
 * 「迷宮的銅柵欄與暗影金庫門上面要圓弧的石磚」). The arch follows the outside of the frame, which is made of straight pieces 22.5 degrees apart.
 *
 * <p>The door's own cells hold that stone, so it stays in the wall when the door is gone, and doors that stand already have it as well.
 * {@code DoorArchModel} draws it like the wall beside the hole; here is where it lies and what of it stands in the way.
 * All lengths are px, x from the hole's western or northern side and y from its foot, or from those sides of a cell.
 */
public final class DoorArch {
    /** The copper gate's and the small vault door's: a half circle as wide as the hole. */
    public static final DoorArch FOUR_WIDE = new DoorArch(4, 4, 32, 32, 32);
    /** The big vault door's: it stands on the door's crossbar and is narrower than that. */
    public static final DoorArch FIVE_WIDE = new DoorArch(5, 6, 56, 34, 58);

    /** A door that has such an arch over it. */
    public interface Door {
        /** Where this cell lies in the arch's hole; null for a cell of a door without an arch. */
        @Nullable Cell archCell(BlockState state);

        /** Whether the door itself is still to be seen in this cell. */
        default boolean stands(BlockState state) { return true; }
    }

    /** A cell of the hole: how many lie west or north of it and how many under it. */
    public record Cell(DoorArch arch, Direction.Axis along, int column, int row) {
        public VoxelShape shape() { return arch.shape(column, row, along); }

        /** The cell of the same hole where its western or northern top corner lies ({@code way} -1), or the other one (1). */
        public Cell corner(int way) { return new Cell(arch, along, way < 0 ? 0 : arch.columns - 1, arch.rows - 1); }
    }

    /**
     * A piece of the stone in a cell, on the arch's western or northern half ({@code way} -1) or on the other (1): between {@code from} and
     * {@code to} it reaches from a straight edge up to the cell's top.
     */
    public record Piece(int way, double from, double lowFrom, double to, double lowTo) {}

    /** A piece of the arch's underside in a cell, from its lower end to its upper one, {@code start} px along the arch from that half's foot. */
    public record Under(int way, double x0, double y0, double x1, double y1, double start) {
        public double length() { return Math.hypot(x1 - x0, y1 - y0); }
    }

    public final int columns, rows;
    /** The arch's edge, {x, y}, from the one side of the hole over the top to the other. */
    private final List<double[]> edge = new ArrayList<>();
    private final List<List<Piece>> stone = new ArrayList<>();
    private final List<List<Under>> under = new ArrayList<>();
    private final List<VoxelShape> alongX = new ArrayList<>(), alongZ = new ArrayList<>();

    /**
     * @param middle how high the middle of the round part lies
     * @param radius how far the stone is from there
     * @param foot   how high the arch's two ends stand
     */
    private DoorArch(int columns, int rows, int middle, int radius, int foot) {
        this.columns = columns;
        this.rows = rows;
        double half = 8 * columns, out = radius / Math.cos(Math.toRadians(11.25));
        edge.add(new double[]{0, foot});
        edge.add(new double[]{half - radius, foot});
        for (int n = 0; n < 8; n++) {
            double a = Math.toRadians(-78.75 + 22.5 * n);
            edge.add(new double[]{half + out * Math.sin(a), middle + out * Math.cos(a)});
        }
        edge.add(new double[]{half + radius, foot});
        edge.add(new double[]{2 * half, foot});
        List<double[]> left = cut(edge.subList(0, edge.size() / 2), half), right = new ArrayList<>();
        for (double[] s : left) right.add(new double[]{2 * half - s[0], s[1], 2 * half - s[2], s[3], s[4]});
        for (int n = 0; n < columns * rows; n++) {
            int column = n % columns, row = n / columns;
            List<Piece> pieces = new ArrayList<>(pieces(left, -1, column, row));
            pieces.addAll(pieces(right, 1, column, row));
            stone.add(List.copyOf(pieces));
            List<Under> below = new ArrayList<>(under(left, -1, column, row));
            below.addAll(under(right, 1, column, row));
            under.add(List.copyOf(below));
            alongX.add(boxes(column, row, true));
            alongZ.add(boxes(column, row, false));
        }
    }

    /** The left half of the edge up to the middle, cut wherever it passes from one cell to the next: {x, y, x, y, how far from its foot}. */
    private static List<double[]> cut(List<double[]> points, double half) {
        List<double[]> ends = new ArrayList<>(points), out = new ArrayList<>();
        ends.add(new double[]{half, points.getLast()[1]});                    // the topmost piece lies level over the middle
        double start = 0;
        for (int n = 1; n < ends.size(); n++) {
            double[] a = ends.get(n - 1), b = ends.get(n);
            double length = Math.hypot(b[0] - a[0], b[1] - a[1]);
            if (length < 1.0E-6) continue;
            List<Double> at = new ArrayList<>(List.of(0.0, 1.0));
            for (int axis = 0; axis < 2; axis++) for (int line = 16; line < 16 * 8; line += 16) {
                double t = (line - a[axis]) / (b[axis] - a[axis]);
                if (t > 1.0E-6 && t < 1 - 1.0E-6) at.add(t);
            }
            at.sort(null);
            for (int k = 1; k < at.size(); k++) {
                double t = at.get(k - 1), u = at.get(k);
                if (u - t < 1.0E-6) continue;
                out.add(new double[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[0] + (b[0] - a[0]) * u, a[1] + (b[1] - a[1]) * u, start + length * t});
            }
            start += length;
        }
        return out;
    }

    private static List<Piece> pieces(List<double[]> edge, int way, int column, int row) {
        List<Piece> out = new ArrayList<>();
        for (double[] s : edge) {
            double x = 16 * column, y = 16 * row, middle = (s[0] + s[2]) / 2 - x;
            if (Math.abs(s[2] - s[0]) < 1.0E-6 || middle < 0 || middle > 16) continue;
            double low0 = Math.clamp(s[1] - y, 0, 16), low1 = Math.clamp(s[3] - y, 0, 16);
            if (low0 + low1 > 32 - 1.0E-6) continue;
            Piece p = way < 0 ? new Piece(way, s[0] - x, low0, s[2] - x, low1) : new Piece(way, s[2] - x, low1, s[0] - x, low0), last = out.isEmpty() ? null : out.getLast();
            if (last != null && last.lowFrom + last.lowTo + low0 + low1 < 1.0E-6) {         // one more that fills the cell's height
                out.removeLast();
                p = new Piece(way, Math.min(last.from, p.from), 0, Math.max(last.to, p.to), 0);
            }
            out.add(p);
        }
        return out;
    }

    /** Cut once more every 16 px along the arch, as its texture goes on there. What lies on the hole's own side is the wall's, not the arch's. */
    private List<Under> under(List<double[]> edge, int way, int column, int row) {
        List<Under> out = new ArrayList<>();
        for (double[] s : edge) {
            double dx = s[2] - s[0], dy = s[3] - s[1], length = Math.hypot(dx, dy);
            double x = (s[0] + s[2]) / 2 + 0.01 * way * dy / length, y = (s[1] + s[3]) / 2 - 0.01 * way * dx / length;      // a hair into the stone
            if (x < 16 * column || x > 16 * column + 16 || y < 16 * row || y > 16 * row + 16) continue;
            for (double from = s[4], end = s[4] + length; from < end - 1.0E-6; ) {
                double to = Math.min(end, 16 * Math.floor(from / 16 + 1 + 1.0E-9)), t = (from - s[4]) / length, u = (to - s[4]) / length;
                out.add(new Under(way, s[0] + dx * t - 16 * column, s[1] + dy * t - 16 * row, s[0] + dx * u - 16 * column, s[1] + dy * u - 16 * row, from));
                from = to;
            }
        }
        return out;
    }

    /** How high the stone begins over a place of the hole. */
    public double edge(double x) {
        for (int n = 1; n < edge.size(); n++) {
            double[] a = edge.get(n - 1), b = edge.get(n);
            if (x >= a[0] && x <= b[0] && b[0] - a[0] > 1.0E-6) return a[1] + (b[1] - a[1]) * (x - a[0]) / (b[0] - a[0]);
        }
        return edge.getFirst()[1];
    }

    /** What stands in the way: steps 2 px wide, to the nearest px. */
    private VoxelShape boxes(int column, int row, boolean alongX) {
        VoxelShape out = Shapes.empty();
        for (int x = 0; x < 16; x += 2) {
            double low = Math.max(Math.round(edge(16 * column + x + 1)) - 16 * row, 0) / 16.0, from = x / 16.0, to = (x + 2) / 16.0;
            if (low < 1) out = Shapes.or(out, alongX ? Shapes.box(from, low, 0, to, 1, 1) : Shapes.box(0, low, from, 1, 1, to));
        }
        return out.optimize();
    }

    public List<Piece> stone(int column, int row) { return stone.get(row * columns + column); }

    public List<Under> under(int column, int row) { return under.get(row * columns + column); }

    public VoxelShape shape(int column, int row, Direction.Axis along) { return (along == Direction.Axis.X ? alongX : alongZ).get(row * columns + column); }
}
