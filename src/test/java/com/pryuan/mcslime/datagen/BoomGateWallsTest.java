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
        g = StoryStructureBuilder.gridForTest("ev_labyrinth_gate", 0);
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
        assertEquals(ArchipelagoTerrain.EMBER_GATE_Z0, oz, "the forecourt");
        assertEquals(ArchipelagoTerrain.EMBER_GATE_Z1, oz + EmberGate.FACE + EmberGate.BACK_U, "the back wall");
        assertArrayEquals(ground(777L), ground(12345L), "the ground over the cave changes with the seed");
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
