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
        world = ember.sculpt(PX - 40, PZ - 70, PX + 40, PZ + 40, null);
    }

    private static Mat at(int dx, int y, int dz) {
        return world.get(PX + dx, y, PZ + dz);
    }

    @Test
    void caveMouthIsSixWideSevenTallInTheSheerNorthFace() {
        int face = -EmberValley.VAULT_FACE;
        for (int dx = -3; dx <= 2; dx++) {
            for (int y = F + 1; y <= F + 7; y++) assertEquals(Mat.AIR, at(dx, y, face), "mouth not open at dx " + dx + " y " + y);
            assertTrue(at(dx, F, face).solid(), "mouth has no floor at dx " + dx);
            assertTrue(at(dx, F + 8, face).solid(), "mouth taller than 7 at dx " + dx);
        }
        assertTrue(at(-4, F + 3, face).solid() && at(3, F + 3, face).solid(), "mouth wider than 6");
        // the face is sheer: rock from the bowl to the lip on both sides of the mouth
        for (int y = ember.vaultBowlTop() + 1; y <= ember.vaultMesaTop(); y++) {
            assertTrue(at(-6, y, face).solid() && at(5, y, face).solid(), "face not sheer at y " + y);
            assertFalse(at(-6, y, face - 1).solid(), "face overhung at y " + y);
        }
    }

    @Test
    void tunnelRunsFromTheMouthToTheHubOnTheVaultCorner() {
        for (int dz = -EmberValley.VAULT_FACE; dz <= 0; dz++) {
            assertEquals(Mat.AIR, at(0, F + 1, dz), "tunnel blocked at dz " + dz);
            assertEquals(Mat.AIR, at(-3, F + 7, dz), "tunnel blocked at dz " + dz);
        }
        // the hub opens into the room's corner (template offset 2,2 inward) whichever way the room turns
        for (int sx = -1; sx <= 1; sx += 2) {
            for (int sz = -1; sz <= 1; sz += 2) assertEquals(Mat.AIR, at(3 * sx, F + 2, 3 * sz), "hub misses the corner " + sx + "," + sz);
        }
    }

    @Test
    void theRoomSitsInSolidRockUnderTheMesaWhicheverWayItTurns() {
        int stray = 0;
        for (int dx = -17; dx <= 17; dx++) {
            for (int dz = -17; dz <= 17; dz++) {
                boolean carved = (dx >= -3 && dx <= 2 && dz <= 0) || (Math.abs(dx) <= 4 && Math.abs(dz) <= 4);
                for (int y = F; y <= F + 13; y++) {
                    boolean hollow = carved && y >= F + 1 && y <= F + 7;
                    if (!hollow && !at(dx, y, dz).solid()) stray++;
                }
            }
        }
        assertEquals(0, stray, "open voxels where the room's walls and roof must meet rock");
    }

    @Test
    void springSitsThreeBackFromTheLipAndFallsAsASevenWideCurtainIntoThePool() {
        int lip = -EmberValley.VAULT_FACE, top = ember.vaultMesaTop();
        for (int dx = -3; dx <= 3; dx++) {
            assertEquals(Mat.WATER, at(dx, top, lip + EmberValley.SPRING_BACK), "no spring at dx " + dx);
            for (int dz = lip; dz < lip + EmberValley.SPRING_BACK; dz++) assertEquals(Mat.AIR, at(dx, top, dz), "channel blocked");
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
