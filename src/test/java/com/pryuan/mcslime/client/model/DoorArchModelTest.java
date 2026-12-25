package com.pryuan.mcslime.client.model;

import com.pryuan.mcslime.block.DoorArch;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.Direction;
import net.minecraft.util.TriState;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The stone over a round-topped door as it is drawn: cut out of the faces of the stone beside it, looking the right way, with the wall's pattern running on. */
class DoorArchModelTest {
    private static final BakedQuad.MaterialInfo NONE = new BakedQuad.MaterialInfo(null, null, null, null, null, -1, null, 0, true);

    /** What a block's faces look like from outside: to the right and up, for each side. */
    private static Vector3f right(Direction side) {
        return switch (side) {
            case SOUTH, UP, DOWN -> new Vector3f(1, 0, 0);
            case NORTH -> new Vector3f(-1, 0, 0);
            case EAST -> new Vector3f(0, 0, -1);
            case WEST -> new Vector3f(0, 0, 1);
        };
    }

    private static Vector3f up(Direction side) {
        return switch (side) {
            case UP -> new Vector3f(0, 0, -1);
            case DOWN -> new Vector3f(0, 0, 1);
            default -> new Vector3f(0, 1, 0);
        };
    }

    /** A whole face of a block; its texture lies at u 0.5 .. 0.75, v 0.25 .. 0.5 from the top down. {@code first}: the corner that it begins with. */
    private static BakedQuad whole(Direction side, int first) {
        Vector3f middle = new Vector3f(0.5F).add(new Vector3f(side.getStepX(), side.getStepY(), side.getStepZ()).mul(0.5F));
        int[][] at = {{0, 1}, {0, 0}, {1, 0}, {1, 1}};
        Vector3f[] p = new Vector3f[4];
        long[] uv = new long[4];
        for (int n = 0; n < 4; n++) {
            int[] a = at[n + first & 3];
            p[n] = new Vector3f(middle).add(right(side).mul(a[0] - 0.5F)).add(up(side).mul(a[1] - 0.5F));
            uv[n] = UVPair.pack(0.5F + 0.25F * a[0], 0.5F - 0.25F * a[1]);
        }
        return new BakedQuad(p[0], p[1], p[2], p[3], uv[0], uv[1], uv[2], uv[3], side, NONE);
    }

    private record Drawn(DoorArch.Cell cell, int way, @Nullable Direction side, BakedQuad quad) {
        /** By its diagonals: where the stone comes to a point two of its corners lie in one place. */
        Vector3f normal() {
            return new Vector3f(quad.position(2)).sub(quad.position(0)).cross(new Vector3f(quad.position(3)).sub(quad.position(1))).normalize();
        }

        double area() {
            Vector3f a = new Vector3f(quad.position(1)).sub(quad.position(0)).cross(new Vector3f(quad.position(2)).sub(quad.position(0)));
            Vector3f b = new Vector3f(quad.position(2)).sub(quad.position(0)).cross(new Vector3f(quad.position(3)).sub(quad.position(0)));
            return (a.length() + b.length()) / 2;
        }
    }

    private static List<Drawn> drawn(DoorArch arch, Direction.Axis axis, int first) {
        List<Drawn> out = new ArrayList<>();
        Direction front = axis == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
        for (int column = 0; column < arch.columns; column++) for (int row = 0; row < arch.rows; row++) for (int way = -1; way <= 1; way += 2) {
            DoorArch.Cell cell = new DoorArch.Cell(arch, axis, column, row);
            int w = way;
            for (Direction face : List.of(front, front.getOpposite())) {
                DoorArchModel.quads(cell, way, face, side -> List.of(whole(side, first)), (side, q) -> out.add(new Drawn(cell, w, side, q)));
            }
        }
        return out;
    }

    private interface Check {
        void of(DoorArch arch, Direction.Axis axis, List<Drawn> all);
    }

    private static void each(Check check) {
        for (DoorArch arch : List.of(DoorArch.FOUR_WIDE, DoorArch.FIVE_WIDE)) for (Direction.Axis axis : new Direction.Axis[]{Direction.Axis.X, Direction.Axis.Z}) {
            for (int first = 0; first < 4; first++) check.of(arch, axis, drawn(arch, axis, first));
        }
    }

    /** Along the wall and up, in the hole's px. */
    private static double[] inHole(Drawn d, int n) {
        return new double[]{16 * (d.cell.column() + d.quad.position(n).get(d.cell.along().ordinal())), 16 * (d.cell.row() + d.quad.position(n).y())};
    }

    @Test
    void everyFaceLooksOutOfTheStone() {
        each((arch, axis, all) -> {
            for (Drawn d : all) {
                Vector3f n = d.normal();
                for (int c = 0; c < 4; c++) for (int a = 0; a < 3; a++) assertTrue(d.quad.position(c).get(a) > -1.0E-5F && d.quad.position(c).get(a) < 1 + 1.0E-5F, "in its own cell");
                assertTrue(d.area() > 1.0E-5, "no face without an area");
                if (d.side != null) {
                    assertEquals(1, n.dot(d.side.getStepX(), d.side.getStepY(), d.side.getStepZ()), 1.0E-4F, d.side + " " + d.cell);
                    assertEquals(d.side, d.quad.direction());
                    float plane = d.side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0;
                    for (int c = 0; c < 4; c++) assertEquals(plane, d.quad.position(c).get(d.side.getAxis().ordinal()), 1.0E-6F, "on that side of its cell");
                } else {                                                            // the underside: down and to the arch's middle, never out of the wall
                    assertEquals(0, n.get(axis == Direction.Axis.X ? 2 : 0), 1.0E-4F);
                    assertTrue(n.y() < 1.0E-4F && n.get(axis.ordinal()) * -d.way > -1.0E-4F, d.cell + " " + n);
                }
            }
        });
    }

    /** From either side of the wall the stone is seen whole: as much as lies over the arch, and each of its edges has the underside behind it. */
    @Test
    void theStoneIsClosed() {
        each((arch, axis, all) -> {
            double over = 0;
            for (double x = 0.005; x < 16 * arch.columns; x += 0.01) over += 0.01 * (16 * arch.rows - arch.edge(x)) / 256;
            Direction front = axis == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
            for (Direction face : List.of(front, front.getOpposite())) {
                assertEquals(over, all.stream().filter(d -> d.side == face).mapToDouble(Drawn::area).sum(), 0.002, "seen from the " + face);
            }
            // where the arch runs along the top of the hole itself, the wall over it is seen from below
            double length = all.stream().filter(d -> d.side == null).mapToDouble(Drawn::area).sum(), arc = 0, x = 0, y = arch.edge(0);
            for (double at = 0.01; at <= 16 * arch.columns + 1.0E-6; at += 0.01) {
                double up = arch.edge(Math.min(at, 16 * arch.columns));
                if (up < 16 * arch.rows - 1.0E-6 || y < 16 * arch.rows - 1.0E-6) arc += Math.hypot(at - x, up - y);
                x = at;
                y = up;
            }
            assertEquals(arc / 16, length, 0.05, "the underside is as long as the arch");
            for (Drawn d : all) if (d.side == null) for (int c = 0; c < 4; c++) {
                double[] at = inHole(d, c);
                double nearest = Double.MAX_VALUE;
                for (double dx = -0.001; dx <= 0.001; dx += 0.001) nearest = Math.min(nearest, Math.abs(arch.edge(Math.clamp(at[0] + dx, 0, 16 * arch.columns)) - at[1]));
                assertTrue(nearest < 0.02 || Math.abs(Math.abs(at[0] - 8 * arch.columns) - 34) < 0.7, "on the arch: " + at[0] + "," + at[1]);
            }
        });
    }

    /** The wall's pattern runs on: where a front lies in its cell, there it shows what the stone's own face shows. */
    @Test
    void thePatternRunsOnFromTheWall() {
        each((arch, axis, all) -> {
            for (Drawn d : all) {
                if (d.side == null) continue;
                for (int c = 0; c < 4; c++) {
                    Vector3f from = new Vector3f(d.quad.position(c)).sub(0.5F, 0.5F, 0.5F);
                    assertEquals(0.5F + 0.25F * (0.5F + from.dot(right(d.side))), UVPair.unpackU(d.quad.packedUV(c)), 1.0E-5F, d.side + " " + d.cell);
                    assertEquals(0.5F - 0.25F * (0.5F + from.dot(up(d.side))), UVPair.unpackV(d.quad.packedUV(c)), 1.0E-5F, d.side + " " + d.cell);
                }
            }
        });
    }

    /** 16 texels a block along the arch and through the wall, inside the stone's own piece of the atlas, and going on from chord to chord. */
    @Test
    void theUndersideIsNotStretched() {
        each((arch, axis, all) -> {
            for (Drawn d : all) {
                if (d.side != null) continue;
                for (int c = 0; c < 4; c++) {
                    int o = c + 1 & 3;
                    double far = new Vector3f(d.quad.position(c)).distance(d.quad.position(o));
                    double u = UVPair.unpackU(d.quad.packedUV(c)), v = UVPair.unpackV(d.quad.packedUV(c));
                    double texels = Math.hypot(UVPair.unpackU(d.quad.packedUV(o)) - u, UVPair.unpackV(d.quad.packedUV(o)) - v) / 0.25;
                    assertEquals(far, texels, 1.0E-3, "as long on the texture as in the world");
                    assertTrue(u > 0.5 - 1.0E-5 && u < 0.75 + 1.0E-5 && v > 0.25 - 1.0E-5 && v < 0.5 + 1.0E-5, "within the stone's own texture");
                }
            }
        });
    }

    /** Nothing is drawn twice in one place, so nothing flickers. */
    @Test
    void noTwoFacesLieInOnePlace() {
        each((arch, axis, all) -> {
            for (int i = 0; i < all.size(); i++) for (int j = 0; j < i; j++) {
                Drawn a = all.get(i), b = all.get(j);
                if (!a.cell.equals(b.cell) || a.side != b.side || a.side == null) continue;
                Direction.Axis one = a.side.getAxis() == Direction.Axis.Y ? Direction.Axis.X : Direction.Axis.Y, two = a.side.getAxis() == Direction.Axis.Z ? Direction.Axis.X : Direction.Axis.Z;
                if (a.side.getAxis() != Direction.Axis.Y) {                         // columns side by side over the arch
                    double[] x = span(a.quad, two), y = span(b.quad, two);
                    assertTrue(Math.min(x[1], y[1]) - Math.max(x[0], y[0]) < 1.0E-5, a.side + " " + a.cell);
                } else {
                    double[] x = span(a.quad, axis), y = span(b.quad, axis);
                    assertTrue(Math.min(x[1], y[1]) - Math.max(x[0], y[0]) < 1.0E-5, one + " " + a.cell);
                }
            }
        });
    }

    private static double[] span(BakedQuad q, Direction.Axis axis) {
        double lo = 1, hi = 0;
        for (int c = 0; c < 4; c++) {
            lo = Math.min(lo, q.position(c).get(axis.ordinal()));
            hi = Math.max(hi, q.position(c).get(axis.ordinal()));
        }
        return new double[]{lo, hi};
    }

    @Test
    void aFaceThatDoesNotFillItsSideIsLeftOut() {
        BakedQuad all = whole(Direction.SOUTH, 0);
        assertNotNull(DoorArchModel.Sheet.of(all, Direction.Axis.X, Direction.Axis.Y));
        Vector3f low = new Vector3f(1, 0.5F, 1);
        BakedQuad half = new BakedQuad(new Vector3f(0, 0.5F, 1), all.position(1), all.position(2), low, all.packedUV0(), all.packedUV1(), all.packedUV2(), all.packedUV3(), Direction.SOUTH, NONE);
        assertNull(DoorArchModel.Sheet.of(half, Direction.Axis.X, Direction.Axis.Y));
        assertFalse(drawn(DoorArch.FOUR_WIDE, Direction.Axis.X, 0).isEmpty());
    }

    /** The vault doors shine; their stone keeps the soft shadows that the wall beside it has. A stone that shines itself has none, as in the wall. */
    @Test
    void theStoneIsLitLikeTheWallBesideAShiningDoor() {
        assertEquals(TriState.TRUE, DoorArchModel.soft(TriState.DEFAULT, 0));
        assertEquals(TriState.FALSE, DoorArchModel.soft(TriState.DEFAULT, 7));
        for (int light : new int[]{0, 7}) {
            assertEquals(TriState.TRUE, DoorArchModel.soft(TriState.TRUE, light));
            assertEquals(TriState.FALSE, DoorArchModel.soft(TriState.FALSE, light));
        }
    }
}
