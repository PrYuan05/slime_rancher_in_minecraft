package com.pryuan.mcslime.world.terrain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The SR2-map layouts: Starlight golden north / giant south wall, Powderfall snow slope / sunken oasis / high north. */
class IslandLayoutTest {
    @Test
    void starlightHasGoldenHeightsInTheNorthAndTheGiantWallOnTheRim() {
        TerrainKits.StarlightStrand f = (TerrainKits.StarlightStrand) TerrainKits.Zone.STARLIGHT_STRAND.field(5L);
        f.withLayout(220, 2150, 1544, 1576);
        int sea = 32;
        assertTrue(f.northT(1200, 240) > 0.9, "north shore is not on the golden heights");
        assertTrue(f.plain(1200, 240) >= sea + 15, "golden heights too low: " + f.plain(1200, 240));
        assertEquals(0, f.northT(1200, 1000), 1e-9, "golden heights reach the forests");
        // the giant wall, away from its ends: towering over the platform
        double a = Math.toRadians(60), x = Math.cos(a) * 2150, z = Math.sin(a) * 2150;
        double best = Double.NEGATIVE_INFINITY;
        for (int dr = -20; dr <= 20; dr++) best = Math.max(best, f.giantWall(x + Math.cos(a) * dr, z + Math.sin(a) * dr));
        assertTrue(best >= sea + 65, "giant wall too low: " + best);
        assertTrue(f.southT(Math.cos(a) * 2085, Math.sin(a) * 2085) > 0.8, "no high platform before the wall");
        assertTrue(f.plain(Math.cos(a) * 2085, Math.sin(a) * 2085) >= sea + 18, "platform too low");
    }

    @Test
    void powderfallHasASunkenOasisRingedByIceWithPassesAndHigherNorthernGlaciers() {
        TerrainKits.PowderfallBluffs f = (TerrainKits.PowderfallBluffs) TerrainKits.Zone.POWDERFALL_BLUFFS.field(5L);
        f.withLayout(-1220, -2180, 0, -1450, 230, 120);
        assertTrue(f.plain(0, -1450) < f.snow(0, -1450) - 1, "oasis is not sunken below the snowfield");
        double east = 0;
        for (int dx = 230; dx <= 290; dx += 2) east = Math.max(east, f.oasisRing(dx, -1450));
        assertTrue(east > 12, "no ice wall ringing the oasis: " + east);
        double south = 0;
        for (int dz = 110; dz <= 170; dz += 2) south = Math.max(south, f.oasisRing(0, -1450 + dz));
        assertTrue(south < 2, "the south pass into the oasis is walled off: " + south);
        assertTrue(f.wallT(0, -1260) < 0.01 && f.wallT(150, -1290) < 0.01, "glacier cliffs on the southern snow slope");
        double northMax = 0, midMax = 0;
        for (int x = -400; x <= 400; x += 8) {
            northMax = Math.max(northMax, f.plain(x, -2050));
            midMax = Math.max(midMax, f.plain(x, -1350));
        }
        assertTrue(northMax >= f.base + 50, "northern glaciers not high: " + northMax);
        assertTrue(northMax > midMax + 15, "north not higher than the south: " + northMax + " vs " + midMax);
    }

    @Test
    void powderfallSaberSummitIsAFlatCliffTopOutsideTheWarmOasis() {
        TerrainKits.PowderfallBluffs f = (TerrainKits.PowderfallBluffs) TerrainKits.Zone.POWDERFALL_BLUFFS.field(5L);
        f.withLayout(-1220, -2180, 0, -1450, 230, 120).withSummit(8, -1720, 78, 92);
        for (int a = 0; a < 16; a++) {
            double ang = a * Math.PI / 8;
            assertEquals(78, f.plain(8 + 60 * Math.cos(ang), -1720 + 60 * Math.sin(ang)), 2.5, "summit top not flat");
        }
        assertTrue(f.inWarmOasis(0, -1450), "oasis centre is not warm");
        assertFalse(f.inWarmOasis(8, -1720), "the summit counts as warm");
        assertFalse(f.inWarmOasis(0, -1250), "the southern snow slope counts as warm");
    }
}
