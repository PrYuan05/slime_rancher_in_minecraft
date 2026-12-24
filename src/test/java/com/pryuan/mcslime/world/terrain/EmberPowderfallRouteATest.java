package com.pryuan.mcslime.world.terrain;

import com.pryuan.mcslime.world.archipelago.ArchipelagoTopology;
import com.pryuan.mcslime.world.archipelago.SeaFog;
import com.pryuan.mcslime.world.terrain.TerrainKits.EmberValley;
import com.pryuan.mcslime.world.terrain.TerrainKits.PowderfallBluffs;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Route A M2: the Ember waterfall cliff of the three-statue vault (blueprint 1.1-4), the aurora bridges' climb
 * (3.1, 26-32) and the sea-fog barrier's offshore test (3.5). Uses the layout the archipelago binds.
 */
class EmberPowderfallRouteATest {
    private static final long SEED = 20261208L;
    /** ev_waterfall_vault: corner on chunk (-64, -76)'s minimum, floor block at world y 96 = local 66. */
    private static final int PX = -1024, PZ = -1216, F = 96 - 30;
    private static EmberValley ember;
    private static Sculpt world;

    @BeforeAll
    static void build() {
        ember = ((EmberValley) TerrainKits.Zone.EMBER_VALLEY.field(SEED))
                .withLayout(ArchipelagoTopology::emberVolcanoT, -950, -1150, -1560, -1060, 150)
                .withVault(PX, PZ, F);
        world = ember.sculpt(PX - 44, PZ - 80, PX + 44, PZ + 48, null);
    }

    private static Mat at(int dx, int y, int dz) {
        return world.get(PX + dx, y, PZ + dz);
    }

    @Test
    void caveMouthIsANaturalArchAtLeastSixWideAndSevenTallInTheSheerNorthFace() {
        int face = -EmberValley.VAULT_FACE;
        int floorW = 0, mid = 0;
        for (int dx = -6; dx <= 6; dx++) if (at(dx, F + 1, face) == Mat.AIR) floorW++;
        for (int y = F + 1; y <= F + 12; y++) if (at(0, y, face) == Mat.AIR) mid++;
        assertTrue(floorW >= 6 && floorW <= 8, "mouth " + floorW + " wide at the floor");
        assertEquals(7, mid, "mouth height at its centre");
        int topW = 0;
        for (int dx = -6; dx <= 6; dx++) if (at(dx, F + 7, face) == Mat.AIR) topW++;
        assertTrue(topW < floorW, "mouth is a box, not an arch (" + topW + " wide at the top)");
        for (int dx = -3; dx <= 3; dx++) assertTrue(at(dx, F, face).solid(), "mouth has no floor at dx " + dx);
        // the face is sheer and whole: rock from the bowl to the lip except the arch
        for (int y = ember.vaultBowlTop() + 1; y <= ember.vaultMesaTop(); y++) {
            for (int dx : new int[]{-12, -6, 6, 12}) {
                assertTrue(at(dx, y, face).solid(), "face broken at dx " + dx + " y " + y);
                if (Math.abs(dx) <= 6) assertFalse(at(dx, y, face - 1).solid(), "face not sheer at dx " + dx + " y " + y);
            }
        }
    }

    /** The room (it keeps its facing, its seal's middle on the pivot): what it holds, seen from the pivot on level {@code y} over the cavern's floor. */
    private static String room(com.pryuan.mcslime.datagen.StoryStructureBuilder.TemplateGrid g, int dx, int y, int dz) {
        return g.idAt(g.sx() / 2 + dx, g.sy() - 16 + y, g.sz() / 2 + dz);
    }

    @Test
    void theRoomFitsTheCavernAndTheIceCaveUnderItStaysInsideTheRock() {
        net.minecraft.SharedConstants.tryDetectVersion();
        var g = com.pryuan.mcslime.datagen.StoryStructureBuilder.gridForTest("ev_waterfall_vault", 0);
        int half = g.sx() / 2, deep = g.sy() - 16, open = 0;
        for (int dx = -half; dx <= half; dx++) for (int dz = -half; dz <= half; dz++) {
            // the chamber: rock under everything the room lays on the floor, nothing of the cavern's rock over it or round the Gordo
            boolean laid = room(g, dx, 0, dz) != null;
            if (laid) for (int y = 1; y <= 7; y++) assertFalse(at(dx, F + y, dz).solid(), "the cavern's rock stands in the room at " + dx + ",+" + y + "," + dz);
            for (int y = 1; y <= 9; y++) if (room(g, dx, y, dz) != null && Math.hypot(dx, dz) < 13 && !room(g, dx, y, dz).contains("infested_stone") && y < 8)
                assertFalse(at(dx, F + y, dz).solid(), "a room piece is buried at " + dx + ",+" + y + "," + dz);
            // the ice cave: every open cell of it, and three blocks more all round and over it, lies in the cliff's own rock
            for (int y = -deep + 1; y < 0; y++) {
                if (!"minecraft:cave_air".equals(room(g, dx, y, dz))) continue;
                open++;
                for (int[] d : new int[][]{{0, 0, 0}, {3, 0, 0}, {-3, 0, 0}, {0, 0, 3}, {0, 0, -3}, {0, 3, 0}}) {
                    if (Math.hypot(dx + d[0], dz + d[2]) < 13.5 && y + d[1] > 0) continue;   // the chamber over the shaft
                    assertTrue(at(dx + d[0], F + y + d[1], dz + d[2]).solid(), "the ice cave breaks out of the rock at " + dx + "," + y + "," + dz);
                }
            }
        }
        assertTrue(open > 6000, "the ice cave is only " + open + " blocks of room");
    }

    @Test
    void theCaveIsLitByHiddenLightsUnderItsRoof() {
        // SR2-style soft light with no visible source: invisible light blocks (level 15) under the roof, no glowing
        // blocks scattered over the rock (the cave rock review: "不要把整格發光方塊散在牆上")
        java.util.List<int[]> lights = new java.util.ArrayList<>();
        for (int dx = -40; dx <= 40; dx++)
            for (int dz = -EmberValley.VAULT_FACE - 2; dz <= 40; dz++)
                for (int y = F; y <= F + EmberValley.VAULT_ROOF + 1; y++)
                    if (at(dx, y, dz) == Mat.CAVE_LIGHT) lights.add(new int[]{dx, y, dz});
                    else assertTrue(at(dx, y, dz) != Mat.SHROOMLIGHT, "a glow block is scattered in the vault cave");
        int floor = 0, lit = 0, worst = 0;
        for (int dx = -30; dx <= 30; dx++) {
            for (int dz = -EmberValley.VAULT_FACE; dz <= 30; dz++) {
                for (int y = F + 1; y <= F + 6; y++) {
                    if (at(dx, y, dz) == Mat.AIR && at(dx, y - 1, dz).solid() && ember.vaultCave(dx, y - F, dz)) {
                        int best = 99;
                        for (int[] l : lights) best = Math.min(best, Math.abs(l[0] - dx) + Math.abs(l[1] - y) + Math.abs(l[2] - dz));
                        floor++;
                        if (best <= 10) lit++;
                        worst = Math.max(worst, best);
                        break;
                    }
                }
            }
        }
        System.out.println("vault cave: " + lights.size() + " hidden lights, " + lit + "/" + floor + " floor cells within 10, worst " + worst);
        assertTrue(lights.size() >= 8, "only " + lights.size() + " lights in the cave");
        assertTrue(lit >= floor * 0.9, "only " + lit + " of " + floor + " cave floor cells within 10 of a light");
        assertTrue(worst <= 11, "a cave floor cell is " + worst + " from the nearest light (the floor must stay at light 5 or more)");
    }

    @Test
    void theTunnelLeadsFromTheMouthIntoTheCavern() {
        // walkable flood fill: air with headroom 2 over rock, stepping at most 1 up or down
        int face = -EmberValley.VAULT_FACE;
        java.util.ArrayDeque<int[]> q = new java.util.ArrayDeque<>();
        java.util.Set<Long> seen = new java.util.HashSet<>();
        q.add(new int[]{0, F + 1, face});
        boolean reached = false;
        while (!q.isEmpty() && !reached) {
            int[] c = q.poll();
            if (!seen.add(((long) (c[0] + 64) << 32) | ((long) (c[1]) << 16) | (c[2] + 64))) continue;
            if (Math.abs(c[0]) <= 2 && Math.abs(c[2]) <= 2) reached = true;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nx = c[0] + d[0], nz = c[2] + d[1];
                if (Math.abs(nx) > 40 || nz < face || nz > 30) continue;
                for (int dy = -1; dy <= 1; dy++) {
                    int ny = c[1] + dy;
                    if (at(nx, ny - 1, nz).solid() && !at(nx, ny, nz).solid() && !at(nx, ny + 1, nz).solid()) {
                        q.add(new int[]{nx, ny, nz});
                        break;
                    }
                }
            }
        }
        assertTrue(reached, "no walkable way from the mouth to the cavern's centre");
    }

    @Test
    void theCaveIsCarvedNotBoxed() {
        // the roof over the cavern takes many heights (dome, lumps, stalactites) ...
        java.util.Set<Integer> roofs = new java.util.HashSet<>();
        for (int dx = -16; dx <= 16; dx += 2) {
            for (int dz = -14; dz <= 16; dz += 2) {
                int y = F + 1;
                while (y <= F + EmberValley.VAULT_ROOF + 1 && !at(dx, y, dz).solid()) y++;
                roofs.add(y);
            }
        }
        assertTrue(roofs.size() >= 6, "flat roof: only " + roofs.size() + " heights");
        // ... and its wall stands at different distances in different directions
        double min = 99, max = 0;
        for (int k = 0; k < 24; k++) {
            double a = k * Math.PI / 12;
            int d = 0;
            while (d < 30 && at((int) Math.round(Math.cos(a) * d), F + 3, (int) Math.round(Math.sin(a) * d)) == Mat.AIR) d++;
            if (Math.sin(a) < -0.5) continue;   // toward the mouth the tunnel runs on
            min = Math.min(min, d);
            max = Math.max(max, d);
        }
        assertTrue(max - min >= 3, "the cavern wall is a perfect circle (" + min + ".." + max + ")");
        // the tunnel's width changes along its length
        java.util.Set<Integer> widths = new java.util.HashSet<>();
        for (int dz = -EmberValley.VAULT_FACE; dz <= -EmberValley.VAULT_FACE + 10; dz++) {
            int w = 0;
            for (int dx = -8; dx <= 8; dx++) if (at(dx, F + 3, dz) == Mat.AIR) w++;
            widths.add(w);
        }
        assertTrue(widths.size() >= 3, "the tunnel is a straight box: widths " + widths);
    }

    @Test
    void theRockCaveAndLavaCaveBackDoorsAreFiveByFiveOpeningsInAWholeFaceWithAPassageBehind() {
        int px = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.ROCK_CAVERN_PIVOT_X;
        int pz = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.ROCK_CAVERN_PIVOT_Z;
        int floor = com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.ROCK_CAVERN_FLOOR_Y - 30;
        for (int kind = 0; kind < 2; kind++) for (int rot = 0; rot < 4; rot++) {
            EmberValley e = ((EmberValley) TerrainKits.Zone.EMBER_VALLEY.field(SEED))
                    .withLayout(ArchipelagoTopology::emberVolcanoT, -950, -1150, -1560, -1060, 150)
                    .withGrotto(px, pz, floor, rot, kind);
            double[] c = e.grottoCentres().get(0);
            int dx = (int) Math.floor(c[0]), dz = (int) Math.floor(c[1]) - 8;   // template (8, 0): the door's centre
            Sculpt s = e.sculpt(dx - 30, dz - 50, dx + 30, dz + 20, null);
            String at = " (kind " + kind + ", turn " + rot + ")";
            for (int bl = -7; bl <= 7; bl++) for (int ly = 1; ly <= 7; ly++) {
                Mat m = s.get(dx + bl, floor + ly, dz);
                if (Math.abs(bl) <= 2 && ly <= 5) assertFalse(m.solid(), "door opening blocked at " + bl + ",+" + ly + at);   // air or a hidden light
                else assertTrue(m.solid(), "the door's face is open at " + bl + ",+" + ly + at);
            }
            for (int in = 1; in <= 3; in++) for (int bl = -2; bl <= 2; bl++) {
                assertTrue(s.get(dx + bl, floor, dz + in).solid(), "no floor in the vestibule" + at);
                for (int ly = 1; ly <= 4; ly++) assertFalse(s.get(dx + bl, floor + ly, dz + in).solid(), "vestibule blocked" + at);
            }
            for (int a = 1; a <= 10; a++) {
                boolean way = false;
                for (int bl = -3; bl <= 3 && !way; bl++)
                    way = !s.get(dx + bl, floor + 1, dz - a).solid() && !s.get(dx + bl, floor + 2, dz - a).solid();
                assertTrue(way, "the passage behind the door is shut " + a + " north" + at);
            }
            // the rock cave's Boom statues, 3 x 3 x 3: rock under their seats, room for them, over them and before them
            if (kind == 0) for (int[][] row : com.pryuan.mcslime.datagen.StoryStructureBuilder.ROCK_STATUES) for (int[] p : row) {
                for (int i = -1; i <= 1; i++) for (int k = -1; k <= 3; k++) {
                    int x = dx - 8 + p[0] + i, z = dz + p[2] + k;
                    assertTrue(s.get(x, floor, z).solid(), "no floor under the statue at " + p[0] + "," + p[2] + at);
                    for (int y = p[1]; y <= p[1] + 3; y++) assertFalse(s.get(x, floor + y, z).solid(), "the statue at " + p[0] + "," + p[2] + " is buried at " + i + ",+" + y + "," + k + at);
                }
            }
        }
    }

    @Test
    void theCaveNeverBreaksThroughTheMesaTop() {
        for (int dx = -30; dx <= 30; dx++) {
            for (int dz = -EmberValley.VAULT_FACE + 1; dz <= 28; dz++) {
                for (int y = F + EmberValley.VAULT_ROOF; y < ember.vaultMesaTop(); y++) {
                    if (Math.abs(dx) <= 3 && dz <= -EmberValley.VAULT_FACE + 3) continue;   // spring channel
                    if (Math.abs(dx) <= 25 && Math.abs(dz) <= 25)
                        assertTrue(at(dx, y, dz).solid(), "roof hole at " + dx + "," + y + "," + dz);
                }
            }
        }
    }

    @Test
    void springSitsThreeBackFromTheLipAndFallsAsASevenWideCurtainIntoThePool() {
        int lip = -EmberValley.VAULT_FACE, top = ember.vaultMesaTop();
        for (int dx = -3; dx <= 3; dx++) {
            assertEquals(Mat.WATER, at(dx, top, lip + EmberValley.SPRING_BACK), "no spring at dx " + dx);
            for (int dz = lip; dz < lip + EmberValley.SPRING_BACK; dz++) assertEquals(Mat.AIR, at(dx, top, dz), "channel blocked");
            for (int dz = lip; dz <= lip + EmberValley.SPRING_BACK; dz++) assertEquals(Mat.SMOOTH_SANDSTONE, at(dx, top - 1, dz), "soil in the channel: a crop would grow there and hold the water back");
            for (int y = ember.vaultBowlTop() + 1; y <= top; y++) assertFalse(at(dx, y, lip - 1).solid(), "curtain column blocked at y " + y);
            assertEquals(Mat.WATER, at(dx, ember.vaultBowlTop(), lip - 1), "no plunge pool under the curtain at dx " + dx);
        }
        assertTrue(at(-4, top, lip + EmberValley.SPRING_BACK).solid() && at(4, top, lip + EmberValley.SPRING_BACK).solid(), "spring wider than 7");
    }

    @Test
    void jumpPlatformIsSixteenBelowAndSixteenOutFromTheMouth() {
        int pz = -EmberValley.VAULT_FACE - EmberValley.PLATFORM_OUT;
        int top = world.top(PX, PZ + pz);
        assertEquals(ember.vaultPlatformTop(), top, "platform top");
        int rise = (F + 1) - (top + 1), out = EmberValley.PLATFORM_OUT;
        assertTrue(rise >= 15 && rise <= 20, "mouth " + rise + " above the platform");
        assertTrue(out >= 14 && out <= 18, "mouth " + out + " out from the platform");
        assertTrue(rise > 12 && rise <= 24, "plain jetpack reaches it, or the booster does not");
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) assertEquals(top, world.top(PX + dx, PZ + pz + dz), "platform not flat 5x5");
        assertTrue(world.top(PX + 3, PZ + pz) < top, "platform not raised above the bowl");
    }

    @Test
    void auroraBridgesClimbTwentySixToThirtyTwoOnEverySeed() {
        for (long seed = 1; seed <= 24; seed++) {
            PowderfallBluffs f = (PowderfallBluffs) TerrainKits.Zone.POWDERFALL_BLUFFS.field(seed * 7919L);
            f.withLayout(-1220, -2180, 0, -1450, 230, 120).withSummit(8, -1720, 78, 92);
            for (double a : PowderfallBluffs.AURORA_ANGLES) {
                double[] e = f.auroraBridgeEnds(a);
                double gain = e[5] - e[2];
                assertTrue(gain >= 26 && gain <= 32, "seed " + seed + " bridge " + a + " climbs " + gain);
                assertTrue(Math.floor(f.plain(e[0], e[1])) < e[2], "bridge foot buried, seed " + seed);
            }
        }
    }

    @Test
    void seaFogEngagesOnlyFarFromEveryCoast() {
        assertFalse(SeaFog.farOffshore(0, 0), "the spawn plateau counts as open sea");
        assertTrue(SeaFog.farOffshore(ArchipelagoTopology.CORE_RADIUS + 400, 0), "the outer sea is not foggy");
        int found = 0;
        for (int x = -2000; x <= 2000; x += 80) {
            for (int z = -2000; z <= 2000; z += 80) {
                if (!SeaFog.farOffshore(x, z)) continue;
                found++;
                for (int k = 0; k < 16; k++) {
                    double ang = k * Math.PI / 8;
                    var y = ArchipelagoTopology.targetSurfaceY(x + (int) Math.round(12 * Math.cos(ang)), z + (int) Math.round(12 * Math.sin(ang)), true);
                    assertTrue(y.isEmpty() || y.getAsInt() < ArchipelagoTopology.SEA_LEVEL, "fog over land near " + x + "," + z);
                }
            }
        }
        assertTrue(found > 0, "the fog never engages between the islands");
    }
}
