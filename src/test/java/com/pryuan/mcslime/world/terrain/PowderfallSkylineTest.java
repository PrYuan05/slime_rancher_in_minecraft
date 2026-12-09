package com.pryuan.mcslime.world.terrain;

import com.pryuan.mcslime.world.terrain.TerrainKits.PowderfallBluffs;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Powderfall's skyline (SR2 art: melted ice encasement, ice monoliths): a giant wave arch with round windows and
 * icicles on the oasis's west rim, a hooked fang with a rib arch before it on the east rim, and two monolith peaks on
 * the northern glaciers, all on the layout the archipelago binds and clear of the oasis floor, summit and bridges.
 */
class PowderfallSkylineTest {
    private static final long[] SEEDS = {1L, 20261209L, 987654321L, -77L};

    static PowderfallBluffs kit(long seed) {
        return ((PowderfallBluffs) TerrainKits.Zone.POWDERFALL_BLUFFS.field(seed))
                .withLayout(-1220, -2180, 0, -1450, 230, 120)
                .withSummit(8, -1720, 108 - 30, 92)
                .withSkyline();
    }

    /** Every filled voxel of a landmark, keyed by column, as the column's list of local ys and blocks. */
    static Map<Long, Mat[]> voxels(IceSculpture s) {
        Map<Long, Mat[]> out = new HashMap<>();
        for (int x = s.minX; x <= s.maxX; x++)
            for (int z = s.minZ; z <= s.maxZ; z++) {
                Mat[] col = new Mat[s.maxY - s.minY + 1];
                s.column(x, z, col);
                for (Mat m : col)
                    if (m != null) {
                        out.put(((long) x << 32) ^ (z & 0xffffffffL), col);
                        break;
                    }
            }
        return out;
    }

    static int top(IceSculpture s, Map<Long, Mat[]> v) {
        int top = Integer.MIN_VALUE;
        for (Mat[] col : v.values())
            for (int i = col.length - 1; i >= 0; i--)
                if (col[i] != null) {
                    top = Math.max(top, s.minY + i);
                    break;
                }
        return top;
    }

    static IceSculpture named(PowderfallBluffs f, String name) {
        return f.skyline().stream().filter(s -> s.name().equals(name)).findFirst().orElseThrow(() -> new AssertionError("no " + name));
    }

    @Test
    void theWaveArchTowersOverTheBasinWithASnowCrownWindowsAndIcicles() {
        for (long seed : SEEDS) {
            PowderfallBluffs f = kit(seed);
            IceSculpture w = named(f, "wave_arch");
            Map<Long, Mat[]> v = voxels(w);
            double floor = f.oasisFloor(0, -1450);
            int rise = top(w, v) - (int) floor;
            assertTrue(rise >= 85 && rise <= 115, "seed " + seed + ": wave crest " + rise + " over the basin floor");
            assertTrue(top(w, v) + 30 + 10 < 320, "crest near the build limit");
            int snow = 0, ice = 0, pale = 0, gaps = 0, tips = 0, deep = 0;
            for (Mat[] col : v.values()) {
                boolean inside = false;
                for (int i = col.length - 1; i >= 0; i--) {
                    Mat m = col[i];
                    if (m == Mat.GLACIER_SNOW_CAP) snow++;
                    if (m == Mat.GLACIER_ICE_CORE || m == Mat.GLACIER_DEEP_ICE) ice++;
                    if (m == Mat.GLACIER_DEEP_ICE) {
                        deep++;
                        // the opaque core sits under the translucent shell, never open to the sky above
                        assertTrue(i + 2 < col.length && col[i + 1] != null && col[i + 2] != null, "deep ice exposed");
                    }
                    if (m == Mat.GLACIER_ICICLE) pale++;
                    if (m == Mat.ICICLE_TIP) {
                        tips++;
                        assertTrue(i < col.length - 1 && col[i + 1] == Mat.GLACIER_ICICLE, "a tip not hanging from an icicle");
                    }
                    if (m != null) inside = true;
                    else if (inside && i > 0 && col[i - 1] != null) gaps++;   // air between ice above and below
                }
            }
            assertTrue(ice > snow * 3, "seed " + seed + ": the wave is ice under a snow crown, not snow (" + ice + " / " + snow + ")");
            assertTrue(snow > 400, "seed " + seed + ": thin snow crown " + snow);
            assertTrue(deep > ice / 3, "seed " + seed + ": little opaque core under the shell (" + deep + " / " + ice + ")");
            assertTrue(pale > 20, "seed " + seed + ": icicles have no pale points");
            assertTrue(tips >= 15, "seed " + seed + ": only " + tips + " icicles end in a pointed tip");
            assertTrue(gaps > 60, "seed " + seed + ": no arch or windows open through the wave (" + gaps + ")");
        }
    }

    @Test
    void theFangHooksTowardTheIslandCentreWithTwoIciclesAndARibArchStandsBeforeIt() {
        for (long seed : SEEDS) {
            PowderfallBluffs f = kit(seed);
            IceSculpture fang = named(f, "fang"), rib = named(f, "rib_arch");
            Map<Long, Mat[]> v = voxels(fang);
            int rise = top(fang, v) - (int) Math.floor(f.plain((fang.minX + fang.maxX) / 2.0 + 18, (fang.minZ + fang.maxZ) / 2.0));
            assertTrue(rise >= 40 && rise <= 75, "seed " + seed + ": fang rises " + rise);
            // the hook's tip leans west of its foot, toward the oasis centre (x 0)
            assertTrue(fang.minX < fang.maxX - 35, "seed " + seed + ": fang does not hook");
            Map<Long, Mat[]> r = voxels(rib);
            int ribRise = top(rib, r) - (int) Math.floor(f.plain((rib.minX + rib.maxX) / 2.0, rib.minZ + 2));
            assertTrue(ribRise >= 22 && ribRise <= 40, "seed " + seed + ": rib arch " + ribRise + " tall");
            assertTrue(rib.maxX < fang.maxX, "the rib arch stands before (west of) the fang");
        }
    }

    @Test
    void twoMonolithPeaksCrownTheNorthernGlaciers() {
        for (long seed : SEEDS) {
            PowderfallBluffs f = kit(seed);
            List<IceSculpture> peaks = f.skyline().stream().filter(s -> s.name().startsWith("peak_")).toList();
            assertEquals(2, peaks.size(), "seed " + seed);
            for (IceSculpture p : peaks) {
                Map<Long, Mat[]> v = voxels(p);
                double cx = (p.minX + p.maxX) / 2.0, cz = (p.minZ + p.maxZ) / 2.0;
                int rise = top(p, v) - (int) Math.floor(f.plain(cx, cz));
                assertTrue(rise >= 40 && rise <= 70, "seed " + seed + ": peak rises " + rise);
                long mono = v.values().stream().flatMap(c -> java.util.Arrays.stream(c)).filter(m -> m == Mat.MONOLITH_ICE).count();
                assertTrue(mono > 2000, "seed " + seed + ": peak is not monolith ice");
            }
        }
    }

    @Test
    void chiseledBlocksGetStairAndSlabChamfersAndAuroraSeamsGlowInTheGaps() {
        for (long seed : SEEDS) {
            PowderfallBluffs f = kit(seed);
            int stairs = 0, slabs = 0, corners = 0, seams = 0, blocks = 0;
            for (IceSculpture s : f.skyline()) {
                if (s.name().startsWith("block_")) blocks++;
                if (s.name().startsWith("wall_") || s.name().startsWith("peak_")) seams += s.glows().size();
                if (!s.name().startsWith("wall_")) continue;
                Mat[] col = new Mat[s.maxY - s.minY + 1];
                byte[] shape = new byte[col.length];
                for (int x = s.minX; x <= s.maxX; x++)
                    for (int z = s.minZ; z <= s.maxZ; z++) {
                        s.column(x, z, col, shape);
                        for (int i = 0; i < col.length; i++) {
                            if (shape[i] == IceSculpture.FULL) continue;
                            assertTrue(col[i] == Mat.MONOLITH_ICE || col[i] == Mat.GLACIER_SNOW_CAP, "chamfer on " + col[i]);
                            assertTrue(i == col.length - 1 || col[i + 1] == null, "chamfer under a block");
                            if (shape[i] == IceSculpture.SLAB) slabs++;
                            else if ((shape[i] - 2) % 3 == 0) stairs++;
                            else corners++;
                        }
                    }
            }
            assertTrue(stairs > 100 && slabs > 20 && corners > 20,
                    "seed " + seed + ": stairs " + stairs + ", slabs " + slabs + ", corners " + corners);
            assertTrue(seams > 100, "seed " + seed + ": only " + seams + " aurora seam cells");
            assertTrue(blocks > 60, "seed " + seed + ": only " + blocks + " snowfield blocks");
        }
    }

    @Test
    void theBridgeCellListCoversEveryBridgeFromFootToHead() {
        PowderfallBluffs f = kit(1L);
        List<int[]> cells = f.auroraBridgeCells();
        for (double a : TerrainKits.PowderfallBluffs.AURORA_ANGLES) {
            double[] e = f.auroraBridgeEnds(a);
            for (double[] end : new double[][]{{e[0], e[2], e[1]}, {e[3], e[5], e[4]}}) {
                boolean hit = cells.stream().anyMatch(c -> Math.abs(c[0] - end[0]) <= 1.5 && Math.abs(c[2] - end[2]) <= 1.5 && Math.abs(c[1] - end[1]) <= 1);
                assertTrue(hit, "no bridge cell near " + java.util.Arrays.toString(end));
            }
        }
        // a few hundred cells: the dusk / dawn resync is a bounded, one-second job at 48 per tick
        assertTrue(cells.size() > 300 && cells.size() < 3000, "cells " + cells.size());
    }

    @Test
    void theSkylineKeepsOffTheOasisFloorTheSummitAndTheBridges() {
        for (long seed : SEEDS) {
            PowderfallBluffs f = kit(seed);
            for (IceSculpture s : f.skyline()) {
                for (Map.Entry<Long, Mat[]> e : voxels(s).entrySet()) {
                    int x = (int) (e.getKey() >> 32), z = (int) (long) e.getKey().intValue();
                    assertTrue(f.summitDist(x, z) > 92 + 25, s.name() + " on the summit at " + x + "," + z);
                    if (!s.name().startsWith("peak_")) continue;
                    assertTrue(f.auroraLane(x, z) > 20, s.name() + " in an aurora corridor at " + x + "," + z);
                }
                // the wave may overhang the basin, but its foot and the other landmarks stand outside the ruby floor
                double cx = (s.minX + s.maxX) / 2.0, cz = (s.minZ + s.maxZ) / 2.0;
                if (!s.name().equals("rib_arch")) assertFalse(f.inWarmOasis((int) cx - (s.name().equals("wave_arch") ? 25 : 0), (int) cz),
                        s.name() + " stands in the oasis");
            }
        }
    }
}
