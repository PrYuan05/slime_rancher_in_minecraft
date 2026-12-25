package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.*;

import com.pryuan.mcslime.block.PortalRingShape.Face;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The great portal ring: every face lands in one cell, none lies on another (they would flicker), nothing covers the pad. */
class PortalRingShapeTest {
    private static final int R = PortalRingShape.REACH;

    @Test
    void theCellsHoldTheWholeRing() {
        for (boolean small : new boolean[]{false, true}) {
            int n = 0;
            for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) {
                n += PortalRingShape.cell(small, x, z).size();
                assertEquals(!PortalRingShape.cell(small, x, z).isEmpty(), PortalRingShape.used(small, x, z));
                if (Math.abs(x) <= 1 && Math.abs(z) <= 1) assertFalse(PortalRingShape.used(small, x, z), "nothing stands on the pad");
                for (Face f : PortalRingShape.cell(small, x, z)) for (int c = 0; c < 12; c += 3)
                    assertTrue(Math.abs(f.at()[c] - 0.5) <= 1.6 && Math.abs(f.at()[c + 2] - 0.5) <= 1.6, "a face far out of its cell " + x + "," + z);
            }
            assertEquals(PortalRingShape.build(small).size(), n);
        }
        assertFalse(PortalRingShape.used(false, R + 1, 0));
    }

    /** SR2: 17.5 blocks across, Saber's three quarters of that; low enough to walk onto. */
    @Test
    void itIsAsBigAsInSr2AndFlat() {
        for (boolean small : new boolean[]{false, true}) {
            double far = 0, high = 0;
            for (Face f : PortalRingShape.build(small)) for (int c = 0; c < 12; c += 3) {
                far = Math.max(far, Math.hypot(f.at()[c], f.at()[c + 2]));
                high = Math.max(high, f.at()[c + 1]);
                assertTrue(f.at()[c + 1] >= 0);
            }
            assertEquals(small ? 6.56 : 8.75, far, 0.12);
            assertTrue(high <= 0.45, "a step the player walks up: " + high);
        }
    }

    @Test
    void noFaceLiesOnAnother() {
        for (boolean small : new boolean[]{false, true}) {
            List<Face> flat = new ArrayList<>();
            for (Face f : PortalRingShape.build(small)) if (Math.abs(f.at()[1] - f.at()[7]) < 1e-4) flat.add(f);
            for (double x = -8.71; x < 8.8; x += 0.0931) for (double z = -8.73; z < 8.8; z += 0.0917) {
                List<Double> here = new ArrayList<>();
                for (Face f : flat) if (covers(f.at(), x, z)) here.add((double) f.at()[1]);
                here.sort(null);
                for (int i = 1; i < here.size(); i++)
                    assertTrue(here.get(i) - here.get(i - 1) > 0.02, "two faces in one plane at " + x + "," + z + ": " + here);
            }
        }
    }

    /** The collision is where the stone is: high on the bronze, nothing past the outer stones. */
    @Test
    void whatYouSeeIsWhatYouStandOn() {
        assertEquals(6 / 16F, PortalRingShape.high(false, 5, 0, 1, 1), 0.07F);
        assertEquals(0, PortalRingShape.high(false, R, R, 1, 1));
        int stone = 0;
        for (int x = -R; x <= R; x++) for (int z = -R; z <= R; z++) if (PortalRingShape.high(false, x, z, 1, 1) > 0) stone++;
        assertTrue(stone > 170 && stone < 235, "cells with something to stand on: " + stone);
    }

    private static boolean covers(float[] p, double x, double z) {
        for (int a = 0, b = 3; a < 4; b = a++) {
            double s = (p[a * 3] - p[b * 3]) * (z - p[b * 3 + 2]) - (p[a * 3 + 2] - p[b * 3 + 2]) * (x - p[b * 3]);
            if (s < 0) return false;
        }
        return true;
    }
}
