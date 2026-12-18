package com.pryuan.mcslime.datagen;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The Boom Gordo's outer wall (the Ember gate, story_ev_labyrinth_gate). User: the rock round the arched wall was a
 * flat-topped block like a square pillar, and the hall's dome behind it stood over the hill with a straight drop between
 * them. Behind the niche no column drops more than a little under its neighbour, the crag's top is no flat slab, and the
 * way out from the Gordo through the doorway stays open.
 */
class BoomGateWallsTest {
    private static final int BASE = 4;

    private static boolean solid(String id) {
        return id != null && !id.endsWith("air") && !id.contains("light") && !id.contains("vine") && !id.contains("barrier");
    }

    private static int top(StoryStructureBuilder.TemplateGrid g, int x, int z, int h) {
        for (int y = h - 1; y >= 0; y--) if (solid(g.idAt(x, y, z))) return y;
        return -1;
    }

    @Test
    void noSheerWallsBehindTheNiche() {
        StoryStructureBuilder.TemplateGrid g = StoryStructureBuilder.gridForTest("ev_labyrinth_gate", 0);
        int n = g.sx(), h = 30;
        double c = n / 2.0;
        // the hill's face on the tunnel line (as the builder finds it)
        int face = (int) c;
        for (int z = n - 1; z > (int) c; z--) if (solid(g.idAt((int) c, BASE + 7, z))) { face = z; break; }
        int[][] t = new int[n][n];
        StringBuilder map = new StringBuilder("tops over base (hex):\n");
        for (int z = 0; z < n; z++) {
            for (int x = 0; x < n; x++) {
                t[x][z] = top(g, x, z, h);
                map.append(t[x][z] < 0 ? '.' : Character.forDigit(Math.max(0, Math.min(35, t[x][z] - BASE)), 36));
            }
            map.append('\n');
        }
        System.out.println(map);
        // behind the niche (the hall's dome, the saddle, the crag's back and sides): steps of 5 or more stay short
        int worst = 0;
        for (int z = 1; z < face - 3; z++) for (int x = 1; x < n; x++) {
            int[][] nb = {{x - 1, z}, {x, z - 1}};
            for (int[] p : nb) {
                if (t[x][z] < 0 || t[p[0]][p[1]] < 0) continue;
                int step = Math.abs(t[x][z] - t[p[0]][p[1]]);
                worst = Math.max(worst, step);
            }
        }
        // no run of 5+ steps 6 or more long along x or z
        for (int axis = 0; axis < 2; axis++) for (int line = 1; line < n; line++) {
            int run = 0;
            for (int u = 0; u < face - 3 && u < n; u++) {
                int x = axis == 0 ? line : u, z = axis == 0 ? u : line, x0 = axis == 0 ? line - 1 : u, z0 = axis == 0 ? u : line - 1;
                if (z >= face - 3 || z0 >= face - 3) { run = 0; continue; }
                boolean cliff = t[x][z] >= 0 && t[x0][z0] >= 0 && Math.abs(t[x][z] - t[x0][z0]) >= 5;
                run = cliff ? run + 1 : 0;
                assertTrue(run < 6, "straight cliff between " + (axis == 0 ? "x=" : "z=") + (line - 1) + "/" + line + " at " + u);
            }
        }
        System.out.println("worst single step behind the niche: " + worst);
        // the crag over the niche is no flat slab: across its width the top changes from column to column
        int flat = 0, longest = 0;
        for (int x = 1; x < n; x++) {
            int z = face - 2;
            if (t[x][z] >= 0 && t[x][z] == t[x - 1][z] && t[x][z] >= BASE + 12) longest = Math.max(longest, ++flat);
            else flat = 0;
        }
        assertTrue(longest < 10, "the crag's top runs flat for " + longest);
        // the way out from the Gordo through the doorway to the front stays open (nothing buries it or hides it)
        int cx = (int) c;
        for (int z = face + 1; z < n; z++) for (int y = BASE + 1; y <= BASE + 3; y++) {
            String id = g.idAt(cx, y, z);
            assertTrue(!solid(id), "the Gordo's way out is blocked at z " + z + " y " + y + ": " + id);
        }
    }
}
