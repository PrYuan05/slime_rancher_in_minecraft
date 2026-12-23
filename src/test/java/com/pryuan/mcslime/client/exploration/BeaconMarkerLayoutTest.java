package com.pryuan.mcslime.client.exploration;

import com.pryuan.mcslime.client.exploration.BeaconMarkerLayout.Box;
import com.pryuan.mcslime.client.exploration.BeaconMarkerLayout.Frame;
import com.pryuan.mcslime.client.exploration.BeaconMarkerLayout.Spot;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The beacon marker is where the beacon is, on the right side when that is behind, moves without jumps and covers nothing. */
class BeaconMarkerLayoutTest {
    /** 1080p at GUI scale 4, 3 and 2, 1440p at 4, 854x480 at 2, the smallest window Minecraft allows. */
    private static final int[][] SCREENS = {{480, 270}, {640, 360}, {960, 540}, {427, 240}, {320, 240}};
    /** Spyglass, a narrow and the usual view, sprinting, the widest. */
    private static final double[] FOVS = {7, 48, 70, 80, 110};
    private static final int LABEL = 46;

    /** A beacon seen from a camera at the origin with Minecraft's yaw and pitch (yaw 0 = south, +z; pitch down is positive). */
    private static Vector3d seen(double x, double y, double z, double yaw, double pitch) {
        double sy = Math.sin(Math.toRadians(yaw)), cy = Math.cos(Math.toRadians(yaw)), sp = Math.sin(Math.toRadians(pitch)), cp = Math.cos(Math.toRadians(pitch));
        Vector3d to = new Vector3d(x, y, z);
        return new Vector3d(-to.dot(cy, 0, sy), to.dot(-sy * sp, cp, cy * sp), to.dot(-sy * cp, -sp, cy * cp));
    }

    private static Spot place(int[] s, double fov, Vector3d v, Frame f, int side) {
        return BeaconMarkerLayout.place(v.x, v.y, v.z, fov, s[0], s[1], f, side, false);
    }

    @Test
    void inThePictureItIsWhereTheGameDrawsThatPlace() {
        int checked = 0;
        for (int[] s : SCREENS) for (double fov : FOVS) for (double yaw = -60; yaw <= 60; yaw += 5) for (double pitch = -40; pitch <= 40; pitch += 5) {
            Vector3d v = seen(0, 0, 80, yaw, pitch);
            Spot p = place(s, fov, v, BeaconMarkerLayout.frame(s[0], s[1], LABEL, false), 0);
            if (p.held()) continue;
            Vector3f clip = new Matrix4f().setPerspective((float) Math.toRadians(fov), (float) s[0] / s[1], 0.05F, 1000)
                    .transformProject(new Vector3f((float) v.x, (float) v.y, (float) -v.z));
            assertEquals((clip.x + 1) / 2 * s[0], p.x(), 0.05);
            double y = (1 - clip.y) / 2 * s[1] - BeaconMarkerLayout.LIFT;
            if (p.y() < y - 0.05) {   // only ever moved up, and only near the crosshair
                assertTrue(Math.abs(p.x() - s[0] / 2F) < 110 && y > s[1] / 2F - 33, p + " instead of " + y);
                continue;
            }
            assertEquals(y, p.y(), 0.05);
            checked++;
        }
        assertTrue(checked > 300, "only " + checked + " places in the picture");
    }

    @Test
    void outOfThePictureItIsOnTheSideToTurnTo() {
        for (int[] s : SCREENS) for (double fov : FOVS) for (boolean bars : new boolean[]{false, true}) {
            Frame f = BeaconMarkerLayout.frame(s[0], s[1], LABEL, bars);
            Spot west = place(s, fov, seen(-80, 0, 0, 0, 0), f, 0), east = place(s, fov, seen(80, 0, 0, 0, 0), f, 0);   // looking south
            assertEquals(1, west.ax());
            assertEquals(f.x1(), west.x(), 0.01);
            assertEquals(-1, east.ax());
            assertEquals(f.x0(), east.x(), 0.01);
            for (double pitch : new double[]{-30, 0, 30}) {
                assertEquals(-1, place(s, fov, seen(20, 0, -80, 0, pitch), f, 0).ax(), "behind to the left");
                assertEquals(1, place(s, fov, seen(-20, 0, -80, 0, pitch), f, 0).ax(), "behind to the right");
            }
            Spot above = place(s, fov, seen(0, 80, 10, 0, 0), f, 0), below = place(s, fov, seen(0, -80, 10, 0, 0), f, 0);
            assertEquals(-1, above.ay());
            assertEquals(f.y0(), above.y(), 0.01);
            assertEquals(1, below.ay());
            if (s[1] >= 270) assertEquals(f.y1(), below.y(), 0.01);   // a lower screen has no room for it under the crosshair
            for (int sx : new int[]{-1, 1}) for (int sy : new int[]{-1, 1}) {
                Spot corner = place(s, fov, seen(sx * 80, sy * 200, 5, 0, 0), f, 0);
                assertEquals(-sx, corner.ax());
                assertEquals(-sy, corner.ay());
            }
        }
    }

    @Test
    void straightBehindItDoesNotFlicker() {
        int[] s = SCREENS[0];
        Frame f = BeaconMarkerLayout.frame(s[0], s[1], LABEL, false);
        for (int start : new int[]{-1, 1}) {
            int side = start;
            for (int i = 0; i < 40; i++) {
                Spot p = place(s, 70, seen(i % 2 == 0 ? 3 : -3, 0, -80, 0, 0), f, side);
                side = p.side();
                assertEquals(start, side);
                assertEquals(start, p.ax());
            }
        }
        assertEquals(1, place(s, 70, seen(-40, 0, -80, 0, 0), f, -1).side(), "clearly on the other side it changes over");
    }

    @Test
    void movesWithoutJumpsWhileThePlayerTurns() {
        for (int[] s : SCREENS) for (double fov : new double[]{48, 70, 110}) for (boolean bars : new boolean[]{false, true}) for (double pitch = -50; pitch <= 50; pitch += 25) {
            Frame f = BeaconMarkerLayout.frame(s[0], s[1], LABEL, bars);
            for (int height : new int[]{-30, 0, 30}) {
                Spot last = null;
                int side = 0, changes = 0;
                boolean under = false;
                for (double yaw = -168; yaw <= 168; yaw += 0.05) {
                    Vector3d v = seen(0, height, 80, yaw, pitch);
                    Spot p = BeaconMarkerLayout.place(v.x, v.y, v.z, fov, s[0], s[1], f, side, under);
                    side = p.side();
                    if (last != null && p.below() != under) changes++;   // the marker fades there
                    else if (last != null) {
                        double step = Math.hypot(p.x() - last.x(), p.y() - last.y());
                        assertTrue(step < s[1] * 0.012, "jumps " + step + " at yaw " + yaw + ", pitch " + pitch + ", fov " + fov + " on " + s[0] + "x" + s[1]);
                    }
                    under = p.below();
                    last = p;
                }
                assertTrue(changes <= 4, changes + " changes of place in one turn");
            }
        }
    }

    @Test
    void keepsOffTheRestOfTheHud() {
        for (int[] s : SCREENS) for (boolean bars : new boolean[]{false, true}) for (int label : new int[]{22, 46, 58}) {
            Frame f = BeaconMarkerLayout.frame(s[0], s[1], label, bars);
            assertTrue(f.x0() < s[0] / 2F && f.x1() > s[0] / 2F && f.y0() < f.y1(), "no room on " + s[0] + "x" + s[1]);
            for (double yaw = -180; yaw < 180; yaw += 3) for (double pitch = -89; pitch <= 89; pitch += 6) {
                Spot p = place(s, 70, seen(0, 0, 80, yaw, pitch), f, 0);
                Box b = BeaconMarkerLayout.box(p, label);
                String at = b + " on " + s[0] + "x" + s[1] + ", yaw " + yaw + ", pitch " + pitch;
                assertTrue(b.x0() >= 0 && b.x1() <= s[0], at);
                assertTrue(b.y0() >= 44, "on the purse, the clock or a short message: " + at);
                assertTrue(b.y1() <= s[1] - 76, "on the Vacpack's cards, its label or the bars: " + at);
                if (bars) assertFalse(b.meets(s[0] - 98, s[1] / 2F - 22, s[0], s[1]), "on the bars at the right: " + at);
                assertFalse(b.meets(s[0] / 2F - 8, s[1] / 2F - 8, s[0] / 2F + 8, s[1] / 2F + 8), "on the crosshair: " + at);
            }
        }
    }

    @Test
    void walkingTowardsTheBeaconItIsAlwaysThere() {
        for (int[] s : SCREENS) for (double fov : new double[]{48, 70, 110}) for (int height : new int[]{-21, 0, 10}) {
            Frame f = BeaconMarkerLayout.frame(s[0], s[1], LABEL, false);
            boolean under = false;
            int changes = 0;
            Spot last = null;
            for (double pitch = -45; pitch <= 45; pitch += 0.05) {   // looking from the sky to the ground, straight at the beacon's side
                Vector3d v = seen(0, height, 80, 0, pitch);
                Spot p = BeaconMarkerLayout.place(v.x, v.y, v.z, fov, s[0], s[1], f, 1, under);
                Box b = BeaconMarkerLayout.box(p, LABEL);
                assertFalse(b.meets(s[0] / 2F - 8, s[1] / 2F - 8, s[0] / 2F + 8, s[1] / 2F + 8), "on the crosshair: " + b);
                if (last != null && p.below() != under) changes++;
                else if (last != null) assertTrue(Math.abs(p.y() - last.y()) < s[1] * 0.012, "jumps at pitch " + pitch);
                under = p.below();
                last = p;
            }
            assertTrue(changes <= 1, "changes sides " + changes + " times");
        }
    }

    @Test
    void goesWhenTheBeaconIsClose() {
        assertEquals(0, BeaconMarkerLayout.near(3));
        assertEquals(0.5, BeaconMarkerLayout.near(10), 0.01);
        assertEquals(1, BeaconMarkerLayout.near(40));
    }

    @Test
    void fadesByTimeAndOnlyOnceForAMessageThatIsSentAgain() {
        for (float frame : new float[]{0.05F, 0.33F, 1}) {   // 400, 60 and 20 pictures a second
            float fade = 1, free = 100, t = 0;
            while (fade > 0) {
                fade = BeaconMarkerLayout.fade(fade, true, 0, frame);
                t += frame;
            }
            assertEquals(4, t, 1.01);
            free = 0;
            // the card is gone for a moment between two messages: nothing comes back in between
            for (; free < 3; free += frame) assertEquals(0, fade = BeaconMarkerLayout.fade(fade, false, free, frame));
            for (t = 0, free = 4; fade < 1; t += frame) fade = BeaconMarkerLayout.fade(fade, false, free, frame);
            assertEquals(6, t, 1.01);
        }
    }

    @Test
    void everyPixelIsDrawnOnce() {
        for (int ax = -1; ax <= 1; ax++) for (int ay = -1; ay <= 1; ay++) {
            int[][] seen = new int[40][40];
            int mark = 0;
            for (int[] r : BeaconMarkerLayout.runs(ax, ay)) for (int x = r[1]; x < r[2]; x++) {
                assertEquals(0, seen[r[0] + 15][x + 15]++, "twice at " + x + ", " + r[0]);
                if (r[3] == BeaconMarkerLayout.MARK) mark++;
            }
            assertTrue(mark > 40, "no picture in it");
            boolean tip = seen[15 + BeaconMarkerLayout.TIP][15] > 0;
            assertEquals(ax == 0 && ay == 0, tip, "only the pin has a tip");
        }
    }
}
