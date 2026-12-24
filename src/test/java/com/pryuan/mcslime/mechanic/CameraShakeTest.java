package com.pryuan.mcslime.mechanic;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The view shakes near a struck bell, hardly any further off, never too far, and is still again soon. One after the other: the shakes are shared. */
class CameraShakeTest {
    private static double most(Vec3 eye, double from, double to) {
        double far = 0;
        for (double t = from; t < to; t += 0.1) for (double a : CameraShake.at(eye, t)) far = Math.max(far, Math.abs(a));
        return far;
    }

    @Test
    void nearItIsFeltFarOffItIsNot() {
        CameraShake.add(Vec3.ZERO, 8, 32, 1, 30, 1000);
        double near = most(new Vec3(5, 0, 0), 1000, 1010), off = most(new Vec3(22, 0, 0), 1000, 1010);
        assertTrue(near > 1 && near < 2, "near: " + near);
        assertTrue(off > 0 && off < near / 2, "off: " + off);
        assertEquals(0, most(new Vec3(33, 0, 0), 1000, 1030));
        assertTrue(most(new Vec3(5, 0, 0), 1020, 1030) < near / 8, "dies away");
        assertEquals(0, most(new Vec3(5, 0, 0), 1031, 1040));
    }

    @Test
    void howeverManyAtOnceItStaysBearable() {
        for (int i = 0; i < 12; i++) CameraShake.add(Vec3.ZERO, 8, 32, 1, 30, 2000 + i);
        assertTrue(most(Vec3.ZERO, 2012, 2050) <= CameraShake.MOST * CameraShake.FAR[1] + 1e-9);
        assertEquals(0, most(Vec3.ZERO, 2060, 2070));
    }

    /** With the option "Damage Tilt" at 0 the view is never asked for: a bell rung again and again must not leave its old shakes behind. */
    @Test
    void oldShakesGoWhenANewOneComes() {
        for (int i = 0; i < 50; i++) CameraShake.add(Vec3.ZERO, 8, 32, 1, 30, 20_000 + 40 * i);
        assertEquals(1, CameraShake.kept());
    }

    @Test
    void aShakeOfAnotherTimeIsForgotten() {
        CameraShake.add(Vec3.ZERO, 8, 32, 1, 30, 9000);
        assertEquals(0, most(Vec3.ZERO, 100, 101));   // another world, whose clock is behind
        assertEquals(0, most(Vec3.ZERO, 9001, 9010));
    }
}
