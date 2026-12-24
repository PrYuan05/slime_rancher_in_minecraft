package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The Ember gate (story_ev_labyrinth_gate, {@link EmberGate}) in the ground it stands in. User (Boom Gordo's outer wall):
 * the rock round the arched wall was a flat-topped block standing out of the hill; now the whole cave is SR2's at 70 %
 * and lies under the hill, so nothing of it may stand up as a wall, show its inside rock or let the outside in.
 */
class BoomGateWallsTest {
    /** The template's minimum corner in the world, from the structure's json. */
    private static int ox, oy, oz;
    private static StoryStructureBuilder.TemplateGrid g;

    @BeforeAll
    static void load() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("src/main/resources"))) root = root.getParent();
        assertNotNull(root);
        var json = com.google.gson.JsonParser.parseString(Files.readString(root.resolve(
                "src/main/resources/data/mcslime/worldgen/structure/story_ev_labyrinth_gate.json"))).getAsJsonObject();
        assertEquals("mcslime:fixed_template", json.get("type").getAsString(), "a jigsaw would turn the cave out of its hill");
        ox = -112 * 16 + json.get("offset_x").getAsInt();
        oz = -44 * 16 + json.get("offset_z").getAsInt();
        oy = json.getAsJsonObject("start_height").get("absolute").getAsInt();
        g = StoryStructureBuilder.gridForTest("ev_labyrinth_gate_v2", 0);
    }

    private static boolean solid(String id) {
        return id != null && !StoryStructureBuilder.isOpen(id) && !id.contains("light[") && !id.contains("vine") && !id.contains("barrier")
                && !id.contains("lichen") && !id.contains("lamp") && !id.contains("flower") && !id.contains("curtain");
    }

    /** Is the world solid at template cell (x, y, z), the template laid into the ground {@code top} (template heights). */
    private static boolean rock(int[][] top, int x, int y, int z) {
        String id = g.idAt(x, y, z);
        return id == null ? y <= top[x][z] : solid(id);
    }

    private static int[][] ground(long seed) {
        ArchipelagoTerrain.bind(seed);
        int[][] t = new int[g.sx()][g.sz()];
        for (int x = 0; x < g.sx(); x++) for (int z = 0; z < g.sz(); z++) t[x][z] = ArchipelagoTerrain.kitGround(ox + x, oz + z) - oy;
        return t;
    }

    @Test
    void theHillOverTheCaveIsTheSameInEveryWorld() {
        assertEquals(ArchipelagoTerrain.EMBER_GATE_X, ox + EmberGate.CX, "the cave's middle line");
        assertTrue(ArchipelagoTerrain.EMBER_GATE_Z0 <= oz + EmberGate.FACE && ArchipelagoTerrain.EMBER_GATE_Z1 >= oz + EmberGate.FACE + EmberGate.PORTAL_U, "the wall to the portal");
        int[][] a = ground(777L);
        for (long seed : new long[]{12345L, 99L}) {
            int[][] b = ground(seed);
            for (int x = 0; x < g.sx(); x++) for (int z = 0; z < g.sz(); z++) {
                boolean cave = Math.abs(x - EmberGate.CX) <= 30 && z >= EmberGate.FACE - 6;
                assertTrue(Math.abs(a[x][z] - b[x][z]) <= (cave ? 0 : 2), "the ground changes with the seed at " + x + "," + z + ": " + a[x][z] + " / " + b[x][z]);
            }
        }
        // the structure may reach 8 chunks from its start chunk
        assertTrue(Math.floorDiv(ox, 16) >= -112 - 8 && Math.floorDiv(oz, 16) >= -44 - 8, "starts out of reach");
        assertTrue(Math.floorDiv(ox + g.sx() - 1, 16) <= -112 + 8 && Math.floorDiv(oz + g.sz() - 1, 16) <= -44 + 8, "ends out of reach");
    }

    @Test
    void nothingOfTheCaveStandsUpAsAWallOrLetsTheOutsideIn() {
        int[][] t = ground(777L);
        int sx = g.sx(), sy = g.sy(), sz = g.sz(), from = EmberGate.FACE + 6;
        int[][] top = new int[sx][sz];
        for (int x = 0; x < sx; x++) for (int z = 0; z < sz; z++) {
            top[x][z] = Math.max(t[x][z], 0);
            for (int y = sy - 1; y > t[x][z]; y--) if (solid(g.idAt(x, y, z))) { top[x][z] = y; break; }
        }
        for (int x = 1; x < sx; x++) for (int z = from + 1; z < sz; z++) {
            assertTrue(Math.abs(top[x][z] - top[x - 1][z]) <= 3 && Math.abs(top[x][z] - top[x][z - 1]) <= 3, "a wall on the hill at " + x + "," + z);
            if (x == 1 || x == sx - 1 || z == sz - 1) assertTrue(top[x][z] - t[x][z] <= 2, "the template's edge stands up at " + x + "," + z);
            assertFalse(String.valueOf(g.idAt(x, top[x][z], z)).contains("violet") && top[x][z] >= t[x][z], "the cave's rock shows at " + x + "," + z);
        }
        // from the puzzle's room, with the doorway plugged, the air never reaches the sky or the template's edge
        boolean[][][] seen = new boolean[sx][sy][sz];
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{EmberGate.CX, EmberGate.FLOOR + 2, EmberGate.FACE + 45});
        int cells = 0;
        while (!q.isEmpty()) {
            int[] c = q.poll();
            assertTrue(c[0] > 0 && c[1] > 0 && c[2] > 0 && c[0] < sx - 1 && c[1] < sy - 1 && c[2] < sz - 1, "the cave is open at " + c[0] + "," + c[1] + "," + c[2]);
            if (seen[c[0]][c[1]][c[2]] || c[2] <= EmberGate.FACE + 4 || rock(t, c[0], c[1], c[2])) continue;
            seen[c[0]][c[1]][c[2]] = true;
            cells++;
            for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}}) q.add(new int[]{c[0] + d[0], c[1] + d[1], c[2] + d[2]});
        }
        assertTrue(cells > 20000, "the cave is SR2's size at 70 %: " + cells);
    }

    private static boolean solidAt(int x, int y, int z) {
        String id = g.idAt(x, y, z);
        return id == null || solid(id);   // inside the cave whatever the template leaves alone is the hill's rock
    }

    @Test
    void noMonsterSpawnsInTheCave() {
        int sx = g.sx(), sy = g.sy(), sz = g.sz(), dark = 0;
        int[][][] light = new int[sx][sy][sz];
        ArrayDeque<int[]> q = new ArrayDeque<>();
        for (int x = 0; x < sx; x++) for (int y = 0; y < sy; y++) for (int z = 0; z < sz; z++) {
            String id = String.valueOf(g.idAt(x, y, z));
            light[x][y][z] = id.startsWith("minecraft:light[level=15") ? 15 : id.startsWith("minecraft:light[level=12") ? 12 : 0;
            if (light[x][y][z] > 0) q.add(new int[]{x, y, z});
        }
        while (!q.isEmpty()) {
            int[] c = q.poll();
            for (int[] d : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}}) {
                int x = c[0] + d[0], y = c[1] + d[1], z = c[2] + d[2], l = light[c[0]][c[1]][c[2]] - 1;
                if (x < 0 || y < 0 || z < 0 || x >= sx || y >= sy || z >= sz || solidAt(x, y, z) || light[x][y][z] >= l) continue;
                light[x][y][z] = l;
                q.add(new int[]{x, y, z});
            }
        }
        // monsters spawn in the overworld only where the block light is 0
        StringBuilder where = new StringBuilder();
        for (int x = 1; x < sx - 1; x++) for (int y = 1; y < sy - 1; y++) for (int z = EmberGate.FACE + 7; z < sz - 1; z++)
            if (solidAt(x, y - 1, z) && "minecraft:cave_air".equals(g.idAt(x, y, z)) && !solidAt(x, y + 1, z) && light[x][y][z] == 0) {
                dark++;
                where.append(' ').append(x).append(',').append(y).append(',').append(z);
            }
        assertEquals(0, dark, "dark floor at" + where);
    }

    /** Can a 2 x 2 x 2 body (a Largo is 1.7) stand with its low corner at (x, y, z), the beam door open? */
    private static boolean fits(int x, int y, int z) {
        for (int a = 0; a < 2; a++) for (int b = 0; b < 2; b++) for (int c = 0; c < 2; c++) {
            boolean door = z + c == EmberGate.FACE + EmberGate.DOOR_U && Math.abs(x + a - EmberGate.CX) <= EmberGate.DOOR / 2 && y + b > EmberGate.FLOOR && y + b <= EmberGate.FLOOR + EmberGate.DOOR;
            if (!door && solidAt(x + a, y + b, z + c)) return false;
        }
        return true;
    }

    private static boolean stands(int x, int y, int z) {
        return solidAt(x, y - 1, z) || solidAt(x + 1, y - 1, z) || solidAt(x, y - 1, z + 1) || solidAt(x + 1, y - 1, z + 1);
    }

    @Test
    void aLargoWalksFromTheDoorwayToThePortalAndBack() {
        int cx = EmberGate.CX - 1, in = EmberGate.FACE + 8, out = EmberGate.FACE + EmberGate.PORTAL_U - 3;
        assertTrue(walks(cx, EmberGate.BASE + 1, in, out), "in");
        assertTrue(walks(cx, EmberGate.FLOOR + 1, out, in), "out");
    }

    /** One step up at a time, any way down, no jump over a gap: from (x, y, z) to the middle line at z {@code to}. */
    private static boolean walks(int x0, int y0, int z0, int to) {
        assertTrue(fits(x0, y0, z0) && stands(x0, y0, z0), "no room to start at z " + z0);
        java.util.Set<Long> seen = new java.util.HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{x0, y0, z0});
        while (!q.isEmpty()) {
            int[] c = q.poll();
            if (!seen.add(net.minecraft.core.BlockPos.asLong(c[0], c[1], c[2]))) continue;
            if (c[2] == to && Math.abs(c[0] - x0) <= 1 && c[1] > EmberGate.PIT + 3) return true;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c[0] + d[0], y = c[1], z = c[2] + d[1];
                if (z < EmberGate.FACE + 7) continue;
                if (fits(x, y, z)) {
                    while (y > 1 && !stands(x, y, z)) y--;
                    q.add(new int[]{x, y, z});
                } else if (fits(c[0], y + 1, c[2]) && fits(x, y + 1, z) && stands(x, y + 1, z)) q.add(new int[]{x, y + 1, z});
            }
        }
        return false;
    }

    @Test
    void theWayInStaysOpenAndTheNodeIsWhereTheMapSaysItIs() {
        for (int z = 4; z <= EmberGate.FACE + 40; z++) {
            int floor = z < EmberGate.FACE + 3 ? EmberGate.BASE : EmberGate.floorAt(z - EmberGate.FACE);
            assertTrue(solid(g.idAt(EmberGate.CX, floor, z)), "no floor at z " + z);
            for (int y = floor + 1; y <= floor + 3; y++) assertFalse(solid(g.idAt(EmberGate.CX, y, z)), "the way in is blocked at z " + z + " y " + y + ": " + g.idAt(EmberGate.CX, y, z));
        }
        int[] n = g.cellsOf("mcslime:map_data_node").getFirst();
        var spec = com.pryuan.mcslime.progression.MapNodeTracker.ALL_NODES.stream().filter(s -> s.id().equals("node:ember_volcano")).findFirst().orElseThrow();
        assertEquals(new net.minecraft.core.BlockPos(ox + n[0], oy + n[1], oz + n[2]), spec.pos());
    }
}
