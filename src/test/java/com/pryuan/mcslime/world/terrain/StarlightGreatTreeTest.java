package com.pryuan.mcslime.world.terrain;

import com.pryuan.mcslime.world.archipelago.ArchipelagoTopology;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The great tree stands at the strand's centre, towers over it, and its crown is split pink / blue like the ground. */
class StarlightGreatTreeTest {
    @Test
    void greatTreeTowersAtTheCentreWithATwoColourCrownAndOpenGround() {
        int hx = ArchipelagoTopology.STARLIGHT_TREE_X, hz = ArchipelagoTopology.STARLIGHT_TREE_Z;
        TerrainKits.StarlightStrand f = (TerrainKits.StarlightStrand) TerrainKits.Zone.STARLIGHT_STRAND.field(99L);
        f.withSide(ArchipelagoTopology::starlightSide, -1, 1).withHeart(hx, hz);

        Sculpt trunk = f.sculpt(hx - 8, hz - 8, hx + 7, hz + 7, null);
        int ground = (int) Math.floor(f.plain(hx, hz));
        int woodTop = 0;
        for (int x = hx - 8; x < hx + 8; x++)   // its trunk winds, so no one column holds all of it
            for (int z = hz - 8; z < hz + 8; z++)
                for (int y = ground; y < TerrainKits.HEIGHT; y++) if (trunk.get(x, y, z) == Mat.TREE_WOOD) woodTop = Math.max(woodTop, y);
        assertTrue(woodTop - ground >= 50, "trunk only " + (woodTop - ground) + " tall");

        int pink = 0, blue = 0;
        for (int cx = hx - 48; cx < hx + 48; cx += 16) {
            for (int cz = hz - 48; cz < hz + 48; cz += 16) {
                Sculpt s = f.sculpt(cx, cz, cx + 15, cz + 15, null);
                for (int x = cx; x <= cx + 15; x++)
                    for (int z = cz; z <= cz + 15; z++)
                        for (int y = ground + 20; y < TerrainKits.HEIGHT; y++) {
                            Mat m = s.get(x, y, z);
                            if (m == Mat.SS_PINK_LEAVES) pink++;
                            if (m == Mat.SS_BLUE_LEAVES) blue++;
                        }
            }
        }
        assertTrue(pink > 2000 && blue > 2000, "crown not split pink / blue: " + pink + " / " + blue);

        for (int a = 0; a < 360; a += 5) {
            double x = hx + Math.cos(Math.toRadians(a)) * 100, z = hz + Math.sin(Math.toRadians(a)) * 100;
            Landforms.Kind k = f.landform((int) x, (int) z);
            assertTrue(k == Landforms.Kind.GROUND, "landform " + k + " crowds the great tree at angle " + a);
        }
        // the pink / blue seam runs through the trunk: both colours meet there
        boolean p = false, b = false;
        for (int a = 0; a < 360; a += 10) {
            double sd = ArchipelagoTopology.starlightSide(hx + Math.cos(Math.toRadians(a)) * 30, hz + Math.sin(Math.toRadians(a)) * 30);
            if (sd >= 0) p = true; else b = true;
        }
        assertTrue(p && b, "pink / blue seam does not pass the tree");
    }
}
