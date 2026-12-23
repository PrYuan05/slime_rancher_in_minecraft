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
        return strand(rotation, 0);
    }

    private static StarlightStrand strand(int rotation, int caveRotation) {
        return ((StarlightStrand) TerrainKits.Zone.STARLIGHT_STRAND.field(SEED))
                .withSide(ArchipelagoTopology::starlightSide, 1, 0)
                .withHeart(ArchipelagoTopology.STARLIGHT_TREE_X, ArchipelagoTopology.STARLIGHT_TREE_Z)
                .withLayout(220, ArchipelagoTerrain.STARLIGHT_WALL_R, PX + 9, PZ + 9)
                .withRift(PX, PZ, F, rotation)
                .withGordoCaves(ArchipelagoTerrain.GORDO_CAVES_PIVOT_X, ArchipelagoTerrain.GORDO_CAVES_PIVOT_Z,
                        ArchipelagoTerrain.GORDO_CAVES_FLOOR_Y - ArchipelagoTerrain.BASE_Y, caveRotation);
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
    void theFlutterGardenIsFlatAtItsFloorWhicheverWayItTurns() {
        for (int rot = 0; rot < 4; rot++) {
            StarlightStrand f = strand(rot);
            for (int tx = 0; tx < 32; tx++) {
                for (int tz = 0; tz < 22; tz++) {
                    double[] w = f.riftWorld(tx + 0.5, tz + 0.5);
                    int x = (int) Math.floor(w[0]), z = (int) Math.floor(w[1]);
                    assertEquals(F, top(f.ground(x, z)), "Flutter garden floor at template " + tx + "," + tz + " turn " + rot);
                }
            }
        }
    }

    @Test
    void theRoomAlwaysFacesTheGiantWallAndCoversTheTurnedPiecesSquare() {
        for (int rot = 0; rot < 4; rot++) {
            double[] a = strand(rot).riftWorld(0, 0), b = strand(rot).riftWorld(32, 32);
            assertTrue(b[0] > a[0] && b[1] > a[1], "template z+ must run to world z+ (turn " + rot + ")");
            // the square the jigsaw's turned piece covers (pivot at the chunk corner)
            double minX = rot == 1 || rot == 2 ? PX - 31 : PX, minZ = rot == 2 || rot == 3 ? PZ - 31 : PZ;
            assertEquals(minX, a[0], 1e-9);
            assertEquals(minZ, a[1], 1e-9);
        }
    }

    @Test
    void theCleftLeadsUpToTheGordosWallAndTheWallStandsWholeBehindIt() {
        StarlightStrand f = strand(0);
        double[] c = f.riftWorld(16, 16);
        double r = Math.hypot(c[0], c[1]), ux = c[0] / r, uz = c[1] / r;
        // in from the platform side: open at the floor up to the garden
        for (int a = -36; a <= -8; a++) {
            int x = (int) Math.floor(c[0] + ux * a), z = (int) Math.floor(c[1] + uz * a);
            assertTrue(top(f.ground(x, z)) <= F + 1, "cleft closed " + a + " blocks in: top " + top(f.ground(x, z)));
        }
        // behind the Gordo's wall the giant wall is not cut: no cleft anywhere past its face
        for (int a = 0; a <= 40; a += 2) {
            for (int side = -20; side <= 20; side += 4) {
                double[] w = f.riftWorld(16 + side, 23 + a);
                assertEquals(Double.POSITIVE_INFINITY, f.riftEdge(w[0], w[1]), "cleft behind the wall at " + side + "," + a);
            }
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

    /** Template spots of the Gordo caves room's pieces: statues, door, node, portal, then the four Gordos. */
    private static final double[][] GORDO_ROOM_PIECES = java.util.stream.Stream.concat(
            java.util.Arrays.stream(com.pryuan.mcslime.datagen.StoryStructureBuilder.GORDO_CAVES_STATUE_SPOTS).map(p -> new double[]{p[0] + 0.5, p[1] + 0.5}),
            java.util.stream.Stream.of(new double[][]{{3.5, 10.5}, {14.5, 15.5}, {15.5, 5.5}, {5, 6}, {10, 6}, {5, 11}, {14, 11}}))
            .toArray(double[][]::new);   // every spot a statue may stand on (the layouts pick from them), then the rest

    @Test
    void theGordoCavesHunterDoorIsAFiveByFiveOpeningInAWholeFaceWithAPassageBehind() {
        for (int rot = 0; rot < 4; rot++) {
            StarlightStrand f = strand(0, rot);
            int floor = f.gordoCavesFloor();
            double[] c = f.gordoCavesWorld(10, 10), d = f.gordoCavesWorld(3.5, 10.5);
            int dx = (int) Math.floor(d[0]), dz = (int) Math.floor(d[1]);
            Sculpt s = f.sculpt((int) c[0] - 60, (int) c[1] - 60, (int) c[0] + 60, (int) c[1] + 60, null);
            for (int bl = -7; bl <= 7; bl++) for (int ly = 1; ly <= 7; ly++) {
                boolean opening = Math.abs(bl) <= 2 && ly <= 5;
                Mat m = s.get(dx, floor + ly, dz + bl);
                if (opening) assertFalse(m.solid(), "door opening blocked at " + bl + ",+" + ly + " (turn " + rot + ")");   // air or a hidden light (the slab replaces it)
                else assertTrue(m.solid(), "the door's face is open at " + bl + ",+" + ly + " (turn " + rot + ")");
            }
            for (int in = 1; in <= 3; in++) for (int bl = -2; bl <= 2; bl++) for (int ly = 1; ly <= 4; ly++)
                assertFalse(s.get(dx + in, floor + ly, dz + bl).solid(), "vestibule blocked (turn " + rot + ")");
            // the passage runs on west: head room at every step for the first ten blocks
            for (int a = 1; a <= 10; a++) {
                boolean way = false;
                for (int bl = -3; bl <= 3 && !way; bl++)
                    way = !s.get(dx - a, floor + 1, dz + bl).solid() && !s.get(dx - a, floor + 2, dz + bl).solid();
                assertTrue(way, "the passage behind the door is shut " + a + " west (turn " + rot + ")");
            }
        }
    }

    @Test
    void theGordoCavesKnollIsARoundedHillNotAFlatTopBox() {
        for (int rot = 0; rot < 4; rot++) {
            StarlightStrand f = strand(0, rot);
            int floor = f.gordoCavesFloor();
            double[] c = f.gordoCavesWorld(10, 10);
            int cx = (int) Math.floor(c[0]), cz = (int) Math.floor(c[1]);
            Sculpt s = f.sculpt(cx - 40, cz - 40, cx + 40, cz + 40, null);
            java.util.Set<Integer> tops = new java.util.TreeSet<>();
            int peak = 0, levelPatches = 0;
            for (int x = cx - 18; x <= cx + 18; x++) {
                for (int z = cz - 18; z <= cz + 18; z++) {
                    if (Math.hypot(x - c[0], z - c[1]) > 18) continue;
                    int t = s.top(x, z);
                    tops.add(t);
                    peak = Math.max(peak, t);
                    boolean level = t > floor + 1;   // a 4 x 4 patch all at one height: a flat roof, not a hill (the skylight's floor aside)
                    for (int i = 0; i < 4 && level; i++) for (int j = 0; j < 4 && level; j++) level = s.top(x + i, z + j) == t;
                    if (level) levelPatches++;
                }
            }
            assertTrue(peak >= floor + 12, "knoll only " + (peak - floor) + " over the cave floor (turn " + rot + ")");
            assertTrue(tops.size() >= 8, "knoll top is nearly flat: heights " + tops + " (turn " + rot + ")");
            // the old calcite box's 20 x 20 roof alone was ~290 such patches; a hill has only a few small flats
            assertTrue(levelPatches <= 20, "knoll has " + levelPatches + " dead-level 4x4 patches (turn " + rot + ")");
            // it blends into the marsh: 34 out from the centre the ground is back near the marsh
            for (int a = 0; a < 16; a++) {
                double ang = a * Math.PI / 8;
                int x = (int) Math.floor(c[0] + Math.cos(ang) * 36), z = (int) Math.floor(c[1] + Math.sin(ang) * 36);
                assertTrue(top(f.ground(x, z)) <= floor + 6, "knoll edge stands " + (top(f.ground(x, z)) - floor) + " high at " + x + "," + z);
            }
        }
    }

    @Test
    void theGordoCavesAreARealCaveWithRoomForTheRoomAndASkylightOverTheRingtail() {
        for (int rot = 0; rot < 4; rot++) {
            StarlightStrand f = strand(0, rot);
            int floor = f.gordoCavesFloor();
            double[] c = f.gordoCavesWorld(10, 10);
            int cx = (int) Math.floor(c[0]), cz = (int) Math.floor(c[1]);
            Sculpt s = f.sculpt(cx - 60, cz - 60, cx + 60, cz + 60, null);
            // every piece of the room stands on flat rock with 4 blocks of air over it (Gordos are 2.4 tall)
            for (double[] p : GORDO_ROOM_PIECES) {
                double[] w = f.gordoCavesWorld(p[0], p[1]);
                int x = (int) Math.floor(w[0]), z = (int) Math.floor(w[1]);
                assertTrue(s.get(x, floor, z).solid(), "no floor under piece " + p[0] + "," + p[1] + " (turn " + rot + ")");
                for (int y = floor + 1; y <= floor + 4; y++) {
                    assertEquals(Mat.AIR, s.get(x, y, z), "piece " + p[0] + "," + p[1] + " blocked at +" + (y - floor) + " (turn " + rot + ")");
                }
            }
            // a roofed cave: an uneven roof of rock over the cavern, walls of rock rather than grass or soil
            int lo = Integer.MAX_VALUE, hi = Integer.MIN_VALUE, roofed = 0;
            for (int x = cx - 14; x <= cx + 14; x++) {
                for (int z = cz - 14; z <= cz + 14; z++) {
                    if (s.get(x, floor + 1, z) != Mat.AIR) continue;
                    int y = floor + 1;
                    while (y < s.height - 1 && s.get(x, y, z) == Mat.AIR) y++;
                    if (y > s.top(x, z)) continue;   // the skylight
                    roofed++;
                    lo = Math.min(lo, y);
                    hi = Math.max(hi, y);
                }
            }
            // the user asked for snug SR2-sized Gordo caves (GC_CAVERN_R 14 -> 11): about 290 roofed columns now
            assertTrue(roofed > 230, "cavern too small: " + roofed + " roofed columns (turn " + rot + ")");
            assertTrue(hi - lo >= 4, "cavern roof flat like a box: " + lo + ".." + hi + " (turn " + rot + ")");
            for (int x = cx - 20; x <= cx + 20; x++) {
                for (int z = cz - 20; z <= cz + 20; z++) {
                    int top = top(f.ground(x, z));   // the ground's own top (trees on the slopes stand over it)
                    for (int y = floor; y < top - 1; y++) {
                        Mat m = s.get(x, y, z);
                        if (!m.solid() || s.get(x, y + 1, z) != Mat.AIR && s.get(x, y - 1, z) != Mat.AIR) continue;
                        assertFalse(m == Mat.SS_PINK_GRASS || m == Mat.SS_BLUE_GRASS || m == Mat.DIRT || m == Mat.GRASS,
                                "cave surface of " + m + " at " + x + "," + y + "," + z + " (turn " + rot + ")");
                    }
                }
            }
            // the Ringtail Gordo's column is open to the sky
            double[] r = f.gordoCavesWorld(14, 11);
            int rx = (int) Math.floor(r[0]), rz = (int) Math.floor(r[1]);
            assertTrue(s.top(rx, rz) < floor + 1, "the Ringtail Gordo sees no sky: rock at " + s.top(rx, rz) + " (turn " + rot + ")");
            // a walk out at floor level: along the tunnel's line to the mouth, rock underfoot and head room
            double[] m = StarlightStrand.GORDO_CAVES_MOUTH;
            double len = Math.hypot(m[0] - c[0], m[1] - c[1]);
            for (double a = 0; a <= len; a += 0.5) {
                int x = (int) Math.floor(c[0] + (m[0] - c[0]) * a / len), z = (int) Math.floor(c[1] + (m[1] - c[1]) * a / len);
                int under = floor;
                while (under < floor + 2 && s.get(x, under + 1, z).solid()) under++;
                assertTrue(under <= floor + 1 && s.get(x, under, z).solid(), "no footing " + a + " out at " + x + "," + z + " (turn " + rot + ")");
                assertFalse(s.get(x, under + 1, z).solid() || s.get(x, under + 2, z).solid(), "tunnel blocked " + a + " out at " + x + "," + z + " (turn " + rot + ")");
            }
        }
    }

    /** The gate's garden has its own blue half and pink half; wherever a world lays it, the ground round it splits in line with it. */
    @Test
    void theSeamMeetsTheGatesGardenInEveryWorld() {
        for (long world : new long[]{777, 1, 2, 3, 4, 5, 12345, -99}) {
            com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.bind(world);
            StarlightStrand k = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.starlight();
            double[] corner = k.riftWorld(0, 0);
            for (int x = 0; x < 32; x++) for (int z = 0; z < 22; z++) {
                if (Math.abs(x - 15.5) > 5) assertEquals(x > 15.5, k.side(corner[0] + x + 0.5, corner[1] + z + 0.5) > 0, "seed " + world + " garden cell " + x + "," + z);
            }
        }
    }
}
