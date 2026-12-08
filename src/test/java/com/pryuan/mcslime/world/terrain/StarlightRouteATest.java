package com.pryuan.mcslime.world.terrain;

import com.pryuan.mcslime.item.JetpackBoosterItem;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTopology;
import com.pryuan.mcslime.world.terrain.TerrainKits.StarlightStrand;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Route A M3 (blueprint 1.1, 2): Starlight's golden north climbs in two cliff steps an early jetpack clears one at a
 * time, the route corridors never step more than one block, and the giant wall opens in a cleft around the labyrinth
 * gate room, flat at its floor whichever way the room turns. Uses the layout the archipelago binds.
 */
class StarlightRouteATest {
    private static final long SEED = 20261208L;
    private static final int PX = ArchipelagoTerrain.RIFT_PIVOT_X, PZ = ArchipelagoTerrain.RIFT_PIVOT_Z;
    private static final int F = ArchipelagoTerrain.RIFT_FLOOR_Y - ArchipelagoTerrain.BASE_Y;

    private static StarlightStrand strand(int rotation) {
        return ((StarlightStrand) TerrainKits.Zone.STARLIGHT_STRAND.field(SEED))
                .withSide(ArchipelagoTopology::starlightSide, 1, 0)
                .withHeart(ArchipelagoTopology.STARLIGHT_TREE_X, ArchipelagoTopology.STARLIGHT_TREE_Z)
                .withLayout(220, ArchipelagoTerrain.STARLIGHT_WALL_R, PX + 9, PZ + 9)
                .withRift(PX, PZ, F, rotation);
    }

    /** Top solid block of a column whose ground is {@code g} (voxel y is solid when y + 0.5 < g). */
    private static int top(double g) {
        return (int) Math.ceil(g - 0.5) - 1;
    }

    private static int median(List<Integer> v) {
        assertFalse(v.isEmpty(), "no samples");
        List<Integer> s = new ArrayList<>(v);
        Collections.sort(s);
        return s.get(s.size() / 2);
    }

    @Test
    void goldenCliffStepsAreSteepAndEachOneIsWithinAnEarlyJetpacksClimb() {
        StarlightStrand f = strand(0);
        int columns = 0;
        for (int x = 1250; x <= 1650; x += 50) {
            double[] stepsAt = {0.3, 0.68};
            List<int[]> col = new ArrayList<>();   // {z, top, u * 1000}
            boolean clear = true;
            for (int z = 150; z <= 620; z++) {
                if (f.routeDist(x, z) < 25) clear = false;
                col.add(new int[]{z, top(f.ground(x, z)), (int) Math.round(f.northU(x, z) * 1000)});
            }
            if (!clear) continue;
            columns++;
            for (double s : stepsAt) {
                List<Integer> below = new ArrayList<>(), above = new ArrayList<>();
                int steepest = 0;
                for (int i = 0; i < col.size(); i++) {
                    double u = col.get(i)[2] / 1000.0;
                    if (u > s - 0.12 && u < s - 0.06) below.add(col.get(i)[1]);
                    if (u > s + 0.06 && u < s + 0.12) above.add(col.get(i)[1]);
                    if (i > 0 && Math.abs(u - s) < 0.04) steepest = Math.max(steepest, Math.abs(col.get(i)[1] - col.get(i - 1)[1]));
                }
                int rise = median(above) - median(below);
                assertTrue(rise >= 8 && rise <= JetpackBoosterItem.BASE_CLIMB,
                        "golden step " + s + " at x " + x + " rises " + rise + " (8-12: one early jetpack climb)");
                assertTrue(steepest >= 2, "golden step " + s + " at x " + x + " is walkable: at most " + steepest + " per block");
            }
        }
        assertTrue(columns >= 5, "only " + columns + " columns away from the routes");
    }

    @Test
    void routeCorridorsNeverStepMoreThanOneBlock() {
        StarlightStrand f = strand(0);
        for (double[][] route : StarlightStrand.ROUTES) {
            for (int i = 0; i + 1 < route.length; i++) {
                double ax = route[i][0], az = route[i][1], bx = route[i + 1][0], bz = route[i + 1][1];
                int n = (int) Math.ceil(Math.hypot(bx - ax, bz - az) * 2);
                int px = Integer.MIN_VALUE, pz = 0, ph = 0;
                for (int k = 0; k <= n; k++) {
                    int x = (int) Math.floor(ax + (bx - ax) * k / n), z = (int) Math.floor(az + (bz - az) * k / n);
                    if (x == px && z == pz) continue;
                    int h = top(f.ground(x, z));
                    if (px != Integer.MIN_VALUE) {
                        assertTrue(Math.abs(h - ph) <= 1, "route step of " + (h - ph) + " at " + x + "," + z);
                    }
                    assertTrue(h >= 32 + 1, "route wades at " + x + "," + z + " (top " + h + ")");
                    px = x;
                    pz = z;
                    ph = h;
                }
            }
        }
    }

    @Test
    void theRiftRoomIsFlatAtItsFloorWhicheverWayItTurns() {
        for (int rot = 0; rot < 4; rot++) {
            StarlightStrand f = strand(rot);
            for (int tx = 0; tx < 18; tx++) {
                for (int tz = 0; tz < 18; tz++) {
                    double[] w = f.riftWorld(tx + 0.5, tz + 0.5);
                    int x = (int) Math.floor(w[0]), z = (int) Math.floor(w[1]);
                    assertEquals(F, top(f.ground(x, z)), "rift room floor at template " + tx + "," + tz + " turn " + rot);
                }
            }
        }
    }

    @Test
    void theGiantWallTowersOverTheCleftOnBothSidesAndTheCleftRunsRightThrough() {
        StarlightStrand f = strand(0);
        double[] c = f.riftWorld(9, 9);
        double r = Math.hypot(c[0], c[1]), ux = c[0] / r, uz = c[1] / r;
        // straight out from the world centre: open at the floor from the platform side to the far side
        for (int a = -36; a <= 36; a++) {
            int x = (int) Math.floor(c[0] + ux * a), z = (int) Math.floor(c[1] + uz * a);
            assertTrue(top(f.ground(x, z)) <= F + 1, "cleft closed " + a + " blocks out: top " + top(f.ground(x, z)));
        }
        // either side: the wall stands at least 30 over the cleft floor
        for (int side : new int[]{-1, 1}) {
            double best = 0;
            for (int a = -30; a <= 30; a++) {
                for (int s = 22; s <= 34; s++) {
                    best = Math.max(best, f.ground(c[0] + ux * a - uz * s * side, c[1] + uz * a + ux * s * side));
                }
            }
            assertTrue(best >= F + 30, "wall beside the cleft only " + (best - F) + " over its floor (side " + side + ")");
        }
    }

    @Test
    void theGateRoomTurnIsTheOneTheWorldWillUse() {
        // the vault's in-game check (two capture worlds) pinned the formula; here: deterministic and in range
        for (long seed : new long[]{SEED, -2344298938469566438L, -4234929016348167461L}) {
            int rot = StarlightStrand.jigsawRotation(seed, PX >> 4, PZ >> 4);
            assertTrue(rot >= 0 && rot < 4);
            assertEquals(rot, StarlightStrand.jigsawRotation(seed, PX >> 4, PZ >> 4));
        }
        assertEquals(3, StarlightStrand.jigsawRotation(-2344298938469566438L, -64, -76), "vault capture world 2: CCW90");
        assertEquals(0, StarlightStrand.jigsawRotation(-4234929016348167461L, -64, -76), "vault capture world 3: NONE");
    }

    @Test
    void explorationCavesAreRealCavesUnderTheGoldenHeights() {
        StarlightStrand f = strand(0);
        var caves = f.caves(900, 150, 1900, 620);
        assertFalse(caves.isEmpty(), "no exploration caves under the golden north");
        int floorG = 32 + 2 + (int) StarlightStrand.CLIFF_STEP;   // the lower step's ledge
        for (var cave : caves.subList(0, Math.min(2, caves.size()))) {
            Shape lobe = cave.air()[0];
            int cx = (int) Math.floor(lobe.cx), cz = (int) Math.floor(lobe.cz);
            Sculpt s = f.sculpt(cx - 48, cz - 48, cx + 48, cz + 48, null);
            assertTrue(cave.rock().length >= 3, "only " + cave.rock().length + " stalactites / stalagmites");
            // open air at the cavern's heart, rock overhead all the way up to the top step
            int y0 = (int) Math.floor(lobe.cy);
            assertEquals(Mat.AIR, s.get(cx, y0, cz), "cavern heart is not open at " + cx + "," + y0 + "," + cz);
            // an uneven roof and walls of rock, not grass or soil
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE, roofCols = 0;
            for (int x = cx - 12; x <= cx + 12; x++) {
                for (int z = cz - 12; z <= cz + 12; z++) {
                    int y = floorG;
                    while (y < floorG + 14 && s.get(x, y, z) != Mat.AIR) y++;
                    if (y >= floorG + 14) continue;
                    while (y < floorG + 14 && s.get(x, y, z) == Mat.AIR) y++;
                    if (y >= floorG + 13) continue;
                    roofCols++;
                    lo = Math.min(lo, y);
                    hi = Math.max(hi, y);
                    assertTrue(s.top(x, z) > y + 1, "cavern roof breaks through the top step at " + x + "," + z);
                }
            }
            assertTrue(roofCols > 60, "cavern too small: " + roofCols + " roofed columns");
            assertTrue(hi - lo >= 3, "cavern roof is flat like a box: " + lo + ".." + hi);
            for (int x = cx - 30; x <= cx + 30; x++) {
                for (int z = cz - 30; z <= cz + 30; z++) {
                    int top = s.top(x, z);
                    for (int y = floorG - 4; y < Math.min(top - 1, floorG + 12); y++) {
                        Mat m = s.get(x, y, z);
                        if (!m.solid() || s.get(x, y + 1, z) != Mat.AIR && s.get(x, y - 1, z) != Mat.AIR) continue;
                        assertFalse(m == Mat.SS_PINK_GRASS || m == Mat.SS_BLUE_GRASS || m == Mat.DIRT || m == Mat.GRASS,
                                "cave wall of " + m + " at " + x + "," + y + "," + z);
                    }
                }
            }
            // a way out: open air connects the cavern's heart to the open sky
            java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
            java.util.HashSet<Long> seen = new java.util.HashSet<>();
            q.add(new int[]{cx, y0, cz});
            boolean out = false;
            while (!q.isEmpty() && !out) {
                int[] p = q.poll();
                if (p[1] > s.top(p[0], p[2])) { out = true; break; }
                for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                    int x = p[0] + d[0], y = p[1] + d[1], z = p[2] + d[2];
                    if (Math.abs(x - cx) > 46 || Math.abs(z - cz) > 46 || y < 1 || y > floorG + 14) continue;
                    if (s.get(x, y, z).solid()) continue;
                    if (seen.add(((long) x << 40) ^ ((long) y << 20) ^ (z & 0xFFFFF))) q.add(new int[]{x, y, z});
                }
            }
            assertTrue(out, "cavern at " + cx + "," + cz + " has no way out");
        }
    }

    @Test
    void mangrovesStandInTheMarsh() {
        StarlightStrand f = strand(0);
        Sculpt s = f.sculpt(1000, 760, 1160, 920, null);
        int wood = 0;
        for (int x = 1000; x <= 1160; x++) for (int z = 760; z <= 920; z++) for (int y = 30; y < 60; y++) if (s.get(x, y, z) == Mat.CHERRY_WOOD) wood++;
        assertTrue(wood > 100, "no mangroves in the marsh (" + wood + " wood blocks)");
    }
}
