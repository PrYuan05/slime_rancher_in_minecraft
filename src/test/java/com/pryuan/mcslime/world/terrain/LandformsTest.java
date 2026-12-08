package com.pryuan.mcslime.world.terrain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Curtain walls block routes but have passes; every way up a plateau is walkable (at most 1 block up per block). */
class LandformsTest {
    private static final double GROUND = 40;

    private static Landforms forms(long seed) {
        return new Landforms(seed, new Landforms.Spec(), (x, z) -> GROUND, (x, z) -> true);
    }

    @Test
    void wallsStandTallAndLeavePasses() {
        Landforms f = forms(7L);
        int wall = 0, tall = 0, passes = 0;
        Landforms.Hit h = new Landforms.Hit();
        for (int x = -1200; x <= 1200; x += 3) {
            for (int z = -1200; z <= 1200; z += 3) {
                f.at(x, z, h);
                if (h.kind == Landforms.Kind.WALL && h.h > GROUND) {
                    wall++;
                    if (h.h >= GROUND + 17) tall++;
                }
                if (Math.abs(f.lineF(x, z)) < 0.002 && f.gapOpen(x, z) >= 1) passes++;
            }
        }
        assertTrue(wall > 500, "no curtain walls: " + wall);
        assertTrue(tall > 200, "walls are not tall enough to block a route: " + tall);
        assertTrue(passes > 0, "walls have no passes");
    }

    @Test
    void everyConnectionClimbsAtMostOneBlockPerBlock() {
        for (int style = 0; style < 3; style++) {
            for (int rise = 6; rise <= 10; rise++) {
                double len = Landforms.run(style, rise), prev = 0;
                for (double s = 0; s <= len; s += 1) {
                    double h = Landforms.climb(style, rise, s);
                    assertTrue(h - prev <= 1.0 + 1e-9, "style " + style + " rise " + rise + " jumps at " + s);
                    prev = h;
                }
                assertEquals(rise, Landforms.climb(style, rise, len), 1e-9, "style " + style + " does not reach the top");
            }
        }
    }

    @Test
    void plateausHaveTiersAndEachTierHasAWayUp() {
        Landforms f = forms(11L);
        int seen = 0;
        Landforms.Hit h = new Landforms.Hit();
        for (int i = -6; i <= 6; i++) {
            for (int j = -6; j <= 6; j++) {
                Landforms.Mesa m = f.mesa(i, j);
                if (!f.isMesa(m)) continue;
                seen++;
                assertTrue(m.r().length >= 2, "plateau with a single tier");
                for (int t = 0; t < m.r().length; t++) {
                    // the column just past the end of tier t's connection, on its arc, stands at the tier's top
                    double rm = m.r()[t] + f.sp.rampWidth * 0.5;
                    double low = t == 0 ? m.base() : m.top()[t - 1];
                    double end = Landforms.run(m.style()[t], m.top()[t] - low) / rm;
                    double a = m.rampAngle()[t] + end - 0.5 / rm;
                    double rad = rm * Landforms.rim(m, a);
                    f.at(m.x() + Math.cos(a) * rad, m.z() + Math.sin(a) * rad, h);
                    assertTrue(h.h >= m.top()[t] - 1, "tier " + t + " way up ends at " + h.h + " below top " + m.top()[t]);
                }
            }
        }
        assertTrue(seen > 10, "too few plateaus: " + seen);
    }

    @Test
    void bridgesAreWalkable() {
        Landforms f = forms(13L);
        Landforms.Hit a = new Landforms.Hit(), b = new Landforms.Hit();
        int bridge = 0;
        for (int x = -700; x <= 700; x++) {
            for (int z = -700; z <= 700; z += 2) {
                f.at(x, z, a);
                if (a.kind != Landforms.Kind.BRIDGE) continue;
                bridge++;
                f.at(x + 1, z, b);
                if (b.kind == Landforms.Kind.BRIDGE) assertTrue(Math.abs(b.h - a.h) <= 1.0, "bridge too steep at " + x + "," + z);
            }
        }
        assertTrue(bridge > 0, "no land bridges between plateaus");
    }
}
