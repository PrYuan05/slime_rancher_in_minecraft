package com.pryuan.mcslime.ranch;

import java.util.ArrayList;
import java.util.List;

/**
 * Where a corral device (the SR2-style Plort Collector and Auto-Feeder) goes: on the OUTSIDE of one of the corral's
 * posts, facing away from the corral, with its whole footprint clear of the fence.
 *
 * <p>Corrals can have any shape (concave, diagonal edges, circles), so the mount is searched, not assumed:
 * for each post (preferred one first) the four horizontal facings are tried in order of how well they point out of
 * the corral, with the device's block one block in front of the post's block. The post is then drawn snapped to that
 * block's centre (the device's clamp hugs it there). A spot counts only if every sample point of the footprint lies
 * outside BOTH the drawn (snapped) outline and the real one that holds the slimes, at least {@link #MARGIN} from
 * every wall of each.
 * If no post works one block out, two blocks out is tried (that post is then drawn one block further out).
 *
 * <p>Pure geometry (no Minecraft classes), so it is unit tested on many outlines.
 */
public final class CorralMount {
    /** Footprint in the device's own frame, in blocks from its block centre: lateral ±, forward (outward) back..front. */
    public static final double HALF_WIDTH = 1.0625;
    public static final double BACK = -0.6875;
    public static final double FRONT = 0.125;
    /** Minimum distance from any footprint point to a wall (the glass wall is ~0.1 thick). */
    public static final double MARGIN = 0.2;

    /**
     * The device's footprint: boxes {u0, u1, w0, w1} in blocks from its block centre, u along its right-hand side
     * (the model's +x: facing.getCounterClockWise(), i.e. (dirZ, -dirX)), w along its facing (out of the corral).
     */
    public enum Shape {
        /** One capsule or two side by side (Auto-Feeder): symmetric, 2 blocks wide. */
        STRAIGHT(new double[][]{{-1.0625, 1.0625, -0.6875, 0.125}}),
        /**
         * Plort Collector on a corner: capsule A in front of the post (facing out), capsule B beside the post on the
         * right (facing right), the lamp column in the elbow between them; the post sits in the L's inner corner.
         */
        CORNER(new double[][]{{-0.375, 0.375, -0.625, 0.1875}, {0.375, 1.1875, -1.375, -0.625}, {0.375, 0.75, -0.625, -0.25}}),
        /**
         * One capsule (Auto-Feeder, Music Box) on a corner post, turned 45°: the device's block is diagonally out from
         * the post's, facing that diagonal (dirX, dirZ both ±1), the post drawn 1 block behind its centre. The body
         * (model x 0..19, z -2..11 of 16 px) without the clamp that hugs the post.
         */
        DIAG(new double[][]{{-0.5, 0.6875, -0.625, 0.1875}});

        final double[][] boxes;

        Shape(double[][] boxes) { this.boxes = boxes; }
    }

    /** dirX/dirZ: the facing as a unit step (EAST = 1,0; SOUTH = 0,1; ...). snapX/snapZ: where the post is drawn. */
    public record Mount(int postIndex, int bx, int bz, int dirX, int dirZ, double snapX, double snapZ) {}

    /** Extra world checks for a candidate (blocks free, ground ok); the geometry is checked here. */
    @FunctionalInterface
    public interface CellTest {
        boolean ok(int bx, int bz, int dirX, int dirZ);
    }

    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] DIAGONALS = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
    private static final double SQRT_HALF = Math.sqrt(0.5);
    /** A corner takes a diagonal device only if its way out is within ~26° of the diagonal (a near right angle). */
    private static final double DIAG_MIN_SCORE = 0.9;

    public static Mount choose(List<double[]> posts, int preferred, CellTest cells) {
        return choose(posts, preferred, Shape.STRAIGHT, cells);
    }

    /**
     * For {@link Shape#CORNER} the corral's right-angle corners are tried first (both edges at the post run along
     * the device's two capsules, so each capsule faces straight out of its side of the fence), then any post.
     */
    public static Mount choose(List<double[]> posts, int preferred, Shape shape, CellTest cells) {
        int n = posts.size();
        if (n < 3) return null;
        for (int pass = shape == Shape.CORNER ? 0 : 1; pass <= 1; pass++) {
            for (int dist = 1; dist <= (shape == Shape.DIAG ? 1 : 2); dist++) {
                for (int step = 0; step < n; step++) {
                    int i = Math.floorMod(preferred + step, n);
                    Mount m = tryPost(posts, i, dist, shape, pass == 0, cells);
                    if (m != null) return m;
                }
            }
        }
        return null;
    }

    /** True if (dx, dz) and its right-hand side are the outward normals of the two edges at post i (snapped to axes). */
    public static boolean rightCorner(List<double[]> posts, int i, int dx, int dz) {
        int n = posts.size();
        double area = 0;
        for (int k = 0; k < n; k++) {
            double[] a = posts.get(k), b = posts.get((k + 1) % n);
            area += a[0] * b[1] - b[0] * a[1];
        }
        double s = area > 0 ? 1 : -1;
        double[] prev = posts.get(Math.floorMod(i - 1, n)), cur = posts.get(i), next = posts.get((i + 1) % n);
        int[] a = snapDir(normal(prev, cur, s)), b = snapDir(normal(cur, next, s));
        int rx = dz, rz = -dx;
        // the outward normals must really point out (the probe in outwardAt flips the sign for clockwise outlines)
        double[] out = outwardAt(posts, i);
        double[] bis = {dx + rx, dz + rz};
        if (bis[0] * out[0] + bis[1] * out[1] <= 0) return false;
        boolean ab = a[0] == dx && a[1] == dz && b[0] == rx && b[1] == rz;
        boolean ba = b[0] == dx && b[1] == dz && a[0] == rx && a[1] == rz;
        boolean ab2 = a[0] == -dx && a[1] == -dz && b[0] == -rx && b[1] == -rz;   // other winding
        boolean ba2 = b[0] == -dx && b[1] == -dz && a[0] == -rx && a[1] == -rz;
        return ab || ba || ab2 || ba2;
    }

    private static int[] snapDir(double[] v) {
        if (Math.abs(v[0]) >= Math.abs(v[1])) return new int[]{v[0] >= 0 ? 1 : -1, 0};
        return new int[]{0, v[1] >= 0 ? 1 : -1};
    }

    private static Mount tryPost(List<double[]> posts, int i, int dist, Shape shape, boolean cornersOnly, CellTest cells) {
        double[] raw = posts.get(i);
        double[] out = outwardAt(posts, i);
        double[][] rawPoly = posts.toArray(new double[0][]);
        // where the post can be drawn: the centres of the blocks within 0.75 of it, the more outward the better
        // (moving the drawn post outward never puts the device inside the real, unsnapped fence)
        List<int[]> snaps = new ArrayList<>();
        int fx = (int) Math.floor(raw[0]), fz = (int) Math.floor(raw[1]);
        for (int ox = -1; ox <= 1; ox++) {
            for (int oz = -1; oz <= 1; oz++) {
                if (Math.hypot(fx + ox + 0.5 - raw[0], fz + oz + 0.5 - raw[1]) <= 0.75) snaps.add(new int[]{fx + ox, fz + oz});
            }
        }
        snaps.sort((a, b) -> Double.compare(
                (b[0] + 0.5 - raw[0]) * out[0] + (b[1] + 0.5 - raw[1]) * out[1],
                (a[0] + 0.5 - raw[0]) * out[0] + (a[1] + 0.5 - raw[1]) * out[1]));
        boolean diag = shape == Shape.DIAG;
        List<int[]> dirs = new ArrayList<>(List.of(diag ? DIAGONALS : DIRS));
        // a corner device faces out along (facing + its right side): score that bisector instead of the facing alone
        java.util.function.ToDoubleFunction<int[]> score = shape == Shape.CORNER
                ? d -> (d[0] + d[1]) * out[0] + (d[1] - d[0]) * out[1]
                : diag ? d -> (d[0] * out[0] + d[1] * out[1]) * SQRT_HALF
                : d -> d[0] * out[0] + d[1] * out[1];
        dirs.sort((a, b) -> Double.compare(score.applyAsDouble(b), score.applyAsDouble(a)));
        for (int[] d : dirs) {
            if (score.applyAsDouble(d) <= (diag ? DIAG_MIN_SCORE : 0.05)) continue;
            if (cornersOnly && !rightCorner(posts, i, d[0], d[1])) continue;
            for (int[] pb : snaps) {
                int bx = pb[0] + d[0] * dist;
                int bz = pb[1] + d[1] * dist;
                // the post is drawn at the centre of the block right behind the device; a diagonal device's clamp is
                // 1 block behind its centre along the diagonal
                double sx = diag ? bx + 0.5 - d[0] * SQRT_HALF : pb[0] + 0.5 + d[0] * (dist - 1);
                double sz = diag ? bz + 0.5 - d[1] * SQRT_HALF : pb[1] + 0.5 + d[1] * (dist - 1);
                if (nearestPost(posts, sx, sz) != i) continue;   // the renderer gives the clamp to the nearest post
                double[][] drawn = snapped(posts, i, sx, sz);
                if (footprintClear(drawn, bx, bz, d[0], d[1], shape) && footprintClear(rawPoly, bx, bz, d[0], d[1], shape)
                        && cells.ok(bx, bz, d[0], d[1])) {
                    return new Mount(i, bx, bz, d[0], d[1], sx, sz);
                }
            }
        }
        return null;
    }

    /**
     * Where an Auto-Feeder hanging on post {@code m} should land its food: a point inside the corral 2..5 blocks from
     * the drawn post, in a fan of ±70° around the way into the corral, as far from every wall as possible (at least
     * 1 block when the corral allows it). Works for concave and narrow corrals, where "straight behind" can be outside.
     */
    public static double[] feedTarget(List<double[]> posts, Mount m) {
        double[][] poly = snapped(posts, m.postIndex(), m.snapX(), m.snapZ());
        double[][] raw = posts.toArray(new double[0][]);   // the slimes' real fence (the drawn one moves the post)
        double dl = Math.hypot(m.dirX(), m.dirZ());
        double inX = -m.dirX() / dl, inZ = -m.dirZ() / dl;
        double[] best = null;
        double bestScore = -1e9;
        for (int a = -70; a <= 70; a += 10) {
            double r = Math.toRadians(a);
            double dx = inX * Math.cos(r) - inZ * Math.sin(r), dz = inX * Math.sin(r) + inZ * Math.cos(r);
            for (double d = 2.0; d <= 5.0; d += 0.5) {
                double x = m.snapX() + dx * d, z = m.snapZ() + dz * d;
                if (!inside(poly, x, z) || !inside(raw, x, z)) continue;
                double clear = Math.min(Math.min(distanceToOutline(poly, x, z), distanceToOutline(raw, x, z)), 1.5);
                double score = clear * 10 - Math.abs(a) * 0.01 - Math.abs(d - 3.0) * 0.2;
                if (score > bestScore) { bestScore = score; best = new double[]{x, z}; }
            }
        }
        if (best != null) return best;
        // odd outlines (the post sits in a sliver): any point of the corral, roomy and not too far from the post
        double minX = 1e9, maxX = -1e9, minZ = 1e9, maxZ = -1e9;
        for (double[] v : poly) { minX = Math.min(minX, v[0]); maxX = Math.max(maxX, v[0]); minZ = Math.min(minZ, v[1]); maxZ = Math.max(maxZ, v[1]); }
        for (double x = minX; x <= maxX; x += 0.25) {
            for (double z = minZ; z <= maxZ; z += 0.25) {
                if (!inside(poly, x, z) || !inside(raw, x, z)) continue;
                double score = Math.min(Math.min(distanceToOutline(poly, x, z), distanceToOutline(raw, x, z)), 1.5) * 10 - Math.hypot(x - m.snapX(), z - m.snapZ()) * 0.5;
                if (score > bestScore) { bestScore = score; best = new double[]{x, z}; }
            }
        }
        return best;
    }

    public static int nearestPost(List<double[]> posts, double x, double z) {
        int best = -1;
        double bd = Double.MAX_VALUE;
        for (int k = 0; k < posts.size(); k++) {
            double d = Math.hypot(posts.get(k)[0] - x, posts.get(k)[1] - z);
            if (d < bd) { bd = d; best = k; }
        }
        return best;
    }

    static double[][] snapped(List<double[]> posts, int i, double sx, double sz) {
        double[][] poly = new double[posts.size()][];
        for (int k = 0; k < poly.length; k++) poly[k] = k == i ? new double[]{sx, sz} : posts.get(k).clone();
        return poly;
    }

    /** Unit vector pointing out of the corral at post i (sum of the two adjacent edges' outward normals). */
    static double[] outwardAt(List<double[]> posts, int i) {
        int n = posts.size();
        double area = 0;
        for (int k = 0; k < n; k++) {
            double[] a = posts.get(k), b = posts.get((k + 1) % n);
            area += a[0] * b[1] - b[0] * a[1];
        }
        double s = area > 0 ? 1 : -1;   // x/z is a left-handed view from above: flip so the normal points outward
        double[] prev = posts.get(Math.floorMod(i - 1, n)), cur = posts.get(i), next = posts.get((i + 1) % n);
        double[] n1 = normal(prev, cur, s), n2 = normal(cur, next, s);
        double x = n1[0] + n2[0], z = n1[1] + n2[1];
        double len = Math.hypot(x, z);
        if (len < 1e-6) {   // a hairpin: point straight away from the neighbours
            x = cur[0] - (prev[0] + next[0]) / 2;
            z = cur[1] - (prev[1] + next[1]) / 2;
            len = Math.max(1e-6, Math.hypot(x, z));
        }
        double[] o = {x / len, z / len};
        // check the side by probing: a step outward must leave the corral
        double[][] poly = posts.toArray(new double[0][]);
        if (inside(poly, cur[0] + o[0] * 0.3, cur[1] + o[1] * 0.3)) {
            o[0] = -o[0];
            o[1] = -o[1];
        }
        return o;
    }

    private static double[] normal(double[] a, double[] b, double s) {
        double ex = b[0] - a[0], ez = b[1] - a[1];
        double len = Math.max(1e-9, Math.hypot(ex, ez));
        return new double[]{s * ez / len, -s * ex / len};
    }

    /** Every sample point of the device at block (bx, bz) facing (dx, dz) is outside the outline and ≥ MARGIN from it. */
    public static boolean footprintClear(double[][] poly, int bx, int bz, int dx, int dz) {
        return footprintClear(poly, bx, bz, dx, dz, Shape.STRAIGHT);
    }

    public static boolean footprintClear(double[][] poly, int bx, int bz, int dx, int dz, Shape shape) {
        for (double[] p : footprintSamples(bx, bz, dx, dz, shape)) {
            if (inside(poly, p[0], p[1]) || distanceToOutline(poly, p[0], p[1]) < MARGIN) return false;
        }
        return true;
    }

    public static List<double[]> footprintSamples(int bx, int bz, int dx, int dz) {
        return footprintSamples(bx, bz, dx, dz, Shape.STRAIGHT);
    }

    /** A grid of points (at most 0.27 apart) over every box of the shape, in world x/z. */
    public static List<double[]> footprintSamples(int bx, int bz, int dx, int dz, Shape shape) {
        double cx = bx + 0.5, cz = bz + 0.5;
        double len = Math.hypot(dx, dz);   // diagonal devices: (±1, ±1) scaled to a unit step
        double fx = dx / len, fz = dz / len;
        double rx = fz, rz = -fx;   // the device's right-hand side (model +x)
        List<double[]> out = new ArrayList<>();
        for (double[] box : shape.boxes) {
            int nu = Math.max(2, (int) Math.ceil((box[1] - box[0]) / 0.27) + 1);
            int nw = Math.max(2, (int) Math.ceil((box[3] - box[2]) / 0.27) + 1);
            for (int a = 0; a < nu; a++) {
                double u = box[0] + (box[1] - box[0]) * a / (nu - 1);
                for (int b = 0; b < nw; b++) {
                    double w = box[2] + (box[3] - box[2]) * b / (nw - 1);
                    out.add(new double[]{cx + u * rx + w * fx, cz + u * rz + w * fz});
                }
            }
        }
        return out;
    }

    public static boolean inside(double[][] poly, double x, double z) {
        boolean in = false;
        int n = poly.length;
        for (int i = 0, j = n - 1; i < n; j = i++) {
            double xi = poly[i][0], zi = poly[i][1], xj = poly[j][0], zj = poly[j][1];
            if (((zi > z) != (zj > z)) && (x < (xj - xi) * (z - zi) / ((zj - zi) + 1e-12) + xi)) in = !in;
        }
        return in;
    }

    public static double distanceToOutline(double[][] poly, double x, double z) {
        double best = Double.MAX_VALUE;
        for (int i = 0; i < poly.length; i++) {
            double[] a = poly[i], b = poly[(i + 1) % poly.length];
            double ex = b[0] - a[0], ez = b[1] - a[1];
            double len2 = ex * ex + ez * ez;
            double t = len2 < 1e-12 ? 0 : Math.max(0, Math.min(1, ((x - a[0]) * ex + (z - a[1]) * ez) / len2));
            best = Math.min(best, Math.hypot(x - (a[0] + ex * t), z - (a[1] + ez * t)));
        }
        return best;
    }

    private CorralMount() {}
}
