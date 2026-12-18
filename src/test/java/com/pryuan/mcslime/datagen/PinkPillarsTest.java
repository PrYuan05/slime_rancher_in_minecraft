package com.pryuan.mcslime.datagen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Pink's home (SR2: the Gordo in a narrow gap between tall rounded rock pillars): the tower, two pillars either side of
 * the Gordo's arch and a rock lintel over it; the switch room stays sealed and the way from the hollow to the arch open.
 */
class PinkPillarsTest {
    private static final int N = 51, BASE = 4;
    private static final int TX = (int) (N / 2.0), TZ = (int) (N / 2.0) + StoryStructureBuilder.PINK_TOWER_DZ;
    private static final int TOP = BASE + 1 + StoryStructureBuilder.PINK_SWITCH_RISE;

    private static boolean solid(StoryStructureBuilder.TemplateGrid g, int x, int y, int z) {
        String id = g.idAt(x, y, z);
        return id != null && !id.endsWith("air") && !id.equals("mcslime:gordo_barrier");
    }

    @Test
    void pillarsLintelRoomAndPassage() {
        StoryStructureBuilder.TemplateGrid g = StoryStructureBuilder.gridForTest("rf_pink_geyser_ledge", 0);
        // slices for a look: y = base+2 (the passage), base+6, base+9 (the lintel)
        for (int y : new int[]{BASE + 2, BASE + 6, BASE + 9, TOP + 2}) {
            StringBuilder sb = new StringBuilder("y=" + y + "\n");
            for (int z = TZ - 8; z <= TZ + 12; z++) {
                for (int x = TX - 11; x <= TX + 11; x++) {
                    String id = g.idAt(x, y, z);
                    sb.append(id == null ? '.' : id.endsWith("air") ? ' ' : id.contains("grass") ? '"' : id.contains("barrier") ? 'B' : '#');
                }
                sb.append('\n');
            }
            System.out.println(sb);
        }
        // the switch room is closed all round: every room cell's side neighbours are room or rock
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = TOP + 1; y <= TOP + 3; y++) {
            int[][] nb = {{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}};
            for (int[] d : nb) {
                int x = TX + dx + d[0], yy = y + d[1], z = TZ + dz + d[2];
                boolean inRoom = Math.abs(x - TX) <= 2 && Math.abs(z - TZ) <= 2 && yy >= TOP + 1 && yy <= TOP + 3;
                assertTrue(inRoom || solid(g, x, yy, z), "switch room open at " + x + "," + yy + "," + z);
            }
        }
        // the passage from the open hollow to the Gordo's arch is clear (feet and head)
        for (int z = TZ + 4; z <= TZ + 11; z++)
            for (int y = BASE + 1; y <= BASE + 2; y++) assertTrue(!solid(g, TX, y, z), "passage blocked at z+" + (z - TZ) + " y" + y);
        // the two pillars stand either side of the arch, above the Gordo's height
        int west = 0, east = 0;
        for (int x = TX - 9; x <= TX - 3; x++) for (int z = TZ + 1; z <= TZ + 7; z++) if (solid(g, x, BASE + 9, z)) west++;
        for (int x = TX + 3; x <= TX + 10; x++) for (int z = TZ + 1; z <= TZ + 7; z++) if (solid(g, x, BASE + 8, z)) east++;
        assertTrue(west >= 8 && east >= 8, "pillars thin or missing: west " + west + ", east " + east);
        // the lintel spans the passage over the Gordo, clear of its head
        boolean lintel = false;
        for (int y = BASE + 8; y <= BASE + 12; y++) for (int z = TZ + 3; z <= TZ + 6; z++) if (solid(g, TX, y, z)) lintel = true;
        assertTrue(lintel, "no lintel over the Gordo");
        for (int y = BASE + 1; y <= BASE + 3; y++) assertTrue(!solid(g, TX, y, TZ + 5), "the Gordo's spot is filled at y" + y);
    }
}
