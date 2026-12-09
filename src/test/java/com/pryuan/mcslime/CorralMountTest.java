package com.pryuan.mcslime;

import com.pryuan.mcslime.ranch.CorralMount;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The SR2 twin-capsule Plort Collector (two blocks wide) must always end up OUTSIDE the corral fence, whatever shape
 * the player drew: rectangles, concave L / U / star shapes, triangles, diagonal diamonds, thin strips, circles, and
 * hundreds of random outlines, with every post tried as the preferred one.
 */
class CorralMountTest {

    private static List<double[]> poly(double... xz) {
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < xz.length; i += 2) out.add(new double[]{xz[i], xz[i + 1]});
        return out;
    }

    private static List<double[]> circle(double cx, double cz, double r) {
        int count = Math.max(10, Math.min(20, (int) Math.ceil(2.0 * Math.PI * r / 2.2)));   // same as CorralZoneSavedData.postPoints
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            double a = 2 * Math.PI * i / count;
            out.add(new double[]{cx + Math.cos(a) * r, cz + Math.sin(a) * r});
        }
        return out;
    }

    /** Random star-shaped (so never self-intersecting) outline with 4..10 posts, radius 3..9, optional .5 snapping. */
    private static List<double[]> randomOutline(Random rnd, boolean snapHalf) {
        int n = 4 + rnd.nextInt(7);
        double cx = rnd.nextDouble() * 40 - 20, cz = rnd.nextDouble() * 40 - 20;
        double[] ang = new double[n];
        for (int i = 0; i < n; i++) ang[i] = rnd.nextDouble() * 2 * Math.PI;
        java.util.Arrays.sort(ang);
        List<double[]> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (i > 0 && ang[i] - ang[i - 1] < 0.25) continue;
            double r = 3 + rnd.nextDouble() * 6;
            double x = cx + Math.cos(ang[i]) * r, z = cz + Math.sin(ang[i]) * r;
            if (snapHalf) { x = Math.floor(x) + 0.5; z = Math.floor(z) + 0.5; }
            out.add(new double[]{x, z});
        }
        return out;
    }

    /** Auto-Feeder: straight. Plort Collector: the corner L, or (no corner fits) its side-by-side fallback, as CorralDevices.place. */
    private static void assertMountedOutside(String name, List<double[]> posts) {
        assertMountedOutside(name + " feeder", posts, false);
        assertMountedOutside(name + " collector", posts, true);
    }

    private static void assertMountedOutside(String name, List<double[]> posts, boolean collector) {
        for (int pref = 0; pref < posts.size(); pref++) {
            CorralMount.Shape shape = collector ? CorralMount.Shape.CORNER : CorralMount.Shape.STRAIGHT;
            CorralMount.Mount m = CorralMount.choose(posts, pref, shape, (bx, bz, dx, dz) -> true);
            if (m == null && collector) {
                shape = CorralMount.Shape.STRAIGHT;
                m = CorralMount.choose(posts, pref, shape, (bx, bz, dx, dz) -> true);
            }
            assertNotNull(m, name + ": no outside mount found (preferred post " + pref + ")");
            double[][] drawn = new double[posts.size()][];
            double[][] raw = new double[posts.size()][];
            for (int k = 0; k < posts.size(); k++) {
                raw[k] = posts.get(k);
                drawn[k] = k == m.postIndex() ? new double[]{m.snapX(), m.snapZ()} : posts.get(k);
            }
            for (double[] p : CorralMount.footprintSamples(m.bx(), m.bz(), m.dirX(), m.dirZ(), shape)) {
                // the fence the player sees (post snapped behind the device): clear by the margin
                assertFalse(CorralMount.inside(drawn, p[0], p[1]), name + ": footprint inside the drawn fence at " + p[0] + "," + p[1]);
                assertTrue(CorralMount.distanceToOutline(drawn, p[0], p[1]) >= CorralMount.MARGIN - 1e-9,
                        name + ": footprint touches the drawn fence at " + p[0] + "," + p[1]);
                // the fence slimes are held by (raw outline): clear of it too
                assertFalse(CorralMount.inside(raw, p[0], p[1]), name + ": footprint inside the corral at " + p[0] + "," + p[1]);
                assertTrue(CorralMount.distanceToOutline(raw, p[0], p[1]) >= CorralMount.MARGIN - 1e-9,
                        name + ": footprint touches the corral's real fence at " + p[0] + "," + p[1]);
            }
            // the post the clamp hugs is right behind the device, and close enough to the real post for the renderer to snap it
            assertEquals(m.bx() + 0.5 - m.dirX(), m.snapX(), 1e-9, name);
            assertEquals(m.bz() + 0.5 - m.dirZ(), m.snapZ(), 1e-9, name);
            assertTrue(Math.hypot(m.snapX() - raw[m.postIndex()][0], m.snapZ() - raw[m.postIndex()][1]) < 1.8, name + ": snapped post too far");
            assertEquals(m.postIndex(), CorralMount.nearestPost(posts, m.snapX(), m.snapZ()), name + ": clamp would go to another post");
            // the Auto-Feeder's landing spot is inside the corral (both the real and the drawn outline)
            double[] target = CorralMount.feedTarget(posts, m);
            assertNotNull(target, name + ": no landing spot for the feeder");
            assertTrue(CorralMount.inside(raw, target[0], target[1]), name + ": feeder target outside the corral");
            assertTrue(CorralMount.inside(drawn, target[0], target[1]), name + ": feeder target outside the drawn fence");
            // facing points out of the corral
            assertFalse(CorralMount.inside(raw, m.bx() + 0.5, m.bz() + 0.5), name + ": device block inside the corral");
        }
    }

    @Test
    void fixedShapesAlwaysGetTheCollectorOutside() {
        assertMountedOutside("square", poly(0.5, 0.5, 8.5, 0.5, 8.5, 8.5, 0.5, 8.5));
        assertMountedOutside("square reversed", poly(0.5, 8.5, 8.5, 8.5, 8.5, 0.5, 0.5, 0.5));
        assertMountedOutside("off-grid rectangle", poly(-3.27, 1.81, 6.44, 1.93, 6.12, 7.66, -3.05, 7.4));
        assertMountedOutside("L shape", poly(0, 0, 10, 0, 10, 4, 4, 4, 4, 10, 0, 10));
        assertMountedOutside("U shape", poly(0, 0, 12, 0, 12, 9, 8, 9, 8, 4, 4, 4, 4, 9, 0, 9));
        assertMountedOutside("triangle", poly(0, 0, 9, 1, 3, 8));
        assertMountedOutside("thin triangle", poly(0, 0, 14, 2, 1, 3.5));
        assertMountedOutside("diamond", poly(5, 0, 10, 5, 5, 10, 0, 5));
        assertMountedOutside("pentagon", poly(-2.5, 1.5, 2.5, 1.5, 3.5, -2.5, 0.0, -5.0, -3.5, -2.5));
        assertMountedOutside("star", poly(0, -8, 2, -2, 8, -2, 3, 1.5, 5, 8, 0, 4, -5, 8, -3, 1.5, -8, -2, -2, -2));
        assertMountedOutside("thin strip", poly(0, 0, 16, 0, 16, 2.5, 0, 2.5));
        assertMountedOutside("small circle", circle(8.5, -1.5, 3.2));
        assertMountedOutside("big circle", circle(0, 0, 9));
    }

    @Test
    void randomOutlinesAlwaysGetTheCollectorOutside() {
        Random rnd = new Random(20261209L);
        int corner = 0, twin = 0;
        for (int i = 0; i < 400; i++) {
            List<double[]> posts = randomOutline(rnd, i % 2 == 0);
            if (posts.size() < 3) continue;
            assertMountedOutside("random #" + i, posts);
            if (CorralMount.choose(posts, 0, CorralMount.Shape.CORNER, (bx, bz, dx, dz) -> true) != null) corner++; else twin++;
        }
        System.out.println("[CorralMountTest] random outlines: corner L " + corner + ", side-by-side fallback " + twin);
    }

    /** On a corral with right-angle corners the corner collector takes a corner, with each capsule facing out of its side. */
    @Test
    void cornerCollectorTakesARightAngleCorner() {
        List<double[]> sq = poly(0.5, 0.5, 8.5, 0.5, 8.5, 8.5, 0.5, 8.5);
        List<double[]> ell = poly(0, 0, 10, 0, 10, 4, 4, 4, 4, 10, 0, 10);
        List<double[]> u = poly(0, 0, 12, 0, 12, 9, 8, 9, 8, 4, 4, 4, 4, 9, 0, 9);
        List<double[]> strip = poly(0, 0, 16, 0, 16, 2.5, 0, 2.5);
        List<double[]> rect = poly(-3.5, 1.5, 6.5, 1.5, 6.5, 7.5, -3.5, 7.5);
        for (List<double[]> posts : List.of(sq, ell, u, strip, rect)) {
            for (int pref = 0; pref < posts.size(); pref++) {
                CorralMount.Mount m = CorralMount.choose(posts, pref, CorralMount.Shape.CORNER, (bx, bz, dx, dz) -> true);
                assertNotNull(m);
                assertTrue(CorralMount.rightCorner(posts, m.postIndex(), m.dirX(), m.dirZ()), "not on a right-angle corner");
            }
        }
        // a second collector on the square goes to another corner (the first one's cells are taken)
        CorralMount.Mount a = CorralMount.choose(sq, 0, CorralMount.Shape.CORNER, (bx, bz, dx, dz) -> true);
        CorralMount.Mount b = CorralMount.choose(sq, 0, CorralMount.Shape.CORNER,
                (bx, bz, dx, dz) -> Math.abs(bx - a.bx()) > 2 || Math.abs(bz - a.bz()) > 2);
        assertNotNull(b);
        assertNotEquals(a.postIndex(), b.postIndex());
    }

    @Test
    void singleDeviceSitsDiagonallyOnASquaresCorners() {
        for (List<double[]> sq : List.of(poly(0.5, 0.5, 8.5, 0.5, 8.5, 8.5, 0.5, 8.5), poly(0.5, 8.5, 8.5, 8.5, 8.5, 0.5, 0.5, 0.5))) {
            for (int pref = 0; pref < 4; pref++) {
                CorralMount.Mount m = CorralMount.choose(sq, pref, CorralMount.Shape.DIAG, (bx, bz, dx, dz) -> true);
                assertNotNull(m);
                assertTrue(Math.abs(m.dirX()) == 1 && Math.abs(m.dirZ()) == 1, "not diagonal");
                double[] post = sq.get(m.postIndex());
                // straight out of the corner: the device's centre is further out than the post on both axes
                assertTrue((m.bx() + 0.5 - post[0]) * m.dirX() > 0.5 && (m.bz() + 0.5 - post[1]) * m.dirZ() > 0.5);
                double[][] poly = sq.toArray(new double[0][]);
                assertTrue(CorralMount.footprintClear(poly, m.bx(), m.bz(), m.dirX(), m.dirZ(), CorralMount.Shape.DIAG));
            }
        }
        // a diamond has no right-angle corner facing a diagonal... its corners point along the axes: no diagonal mount
        List<double[]> diamond = poly(5.5, 0.5, 10.5, 5.5, 5.5, 10.5, 0.5, 5.5);
        assertNull(CorralMount.choose(diamond, 0, CorralMount.Shape.DIAG, (bx, bz, dx, dz) -> true));
    }

    @Test
    void blockedCellsAreSkipped() {
        List<double[]> sq = poly(0.5, 0.5, 8.5, 0.5, 8.5, 8.5, 0.5, 8.5);
        CorralMount.Mount free = CorralMount.choose(sq, 0, (bx, bz, dx, dz) -> true);
        CorralMount.Mount m = CorralMount.choose(sq, 0, (bx, bz, dx, dz) -> !(bx == free.bx() && bz == free.bz()));
        assertNotNull(m);
        assertFalse(m.bx() == free.bx() && m.bz() == free.bz());
        assertNull(CorralMount.choose(sq, 0, (bx, bz, dx, dz) -> false));
    }
}
