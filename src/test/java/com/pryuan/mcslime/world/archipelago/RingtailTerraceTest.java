package com.pryuan.mcslime.world.archipelago;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.datagen.StoryStructureBuilder;
import com.pryuan.mcslime.world.terrain.TerrainKits;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * SR2's Ringtail Gordo out in the open ({@code datagen.RingtailTerrace}): its data puts it on its level pad, a player on foot
 * gets from the marsh road up the stair to the Gordo and to the map node, the Gordo sees the sky (it turns to stone by day),
 * and in every world the ground under it is level and no tree stands in it.
 */
class RingtailTerraceTest {
    private static final int BASE = 4, RING_X = 26, RING_Z = 24, TOP = BASE + 8;
    private static StoryStructureBuilder.TemplateGrid g;
    private static int x0, y0, z0;

    @BeforeAll
    static void load() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        g = StoryStructureBuilder.gridForTest("ss_ringtail_terrace", 0);
        JsonObject st = json("structure/story_ss_gordo_caves.json"), at = json("structure_set/story_ss_gordo_caves.json").getAsJsonObject("placement");
        assertEquals("mcslime:fixed_template", st.get("type").getAsString());
        assertEquals("mcslime:story/ss_ringtail_terrace", st.get("template").getAsString());
        x0 = at.get("chunk_x").getAsInt() * 16 + st.get("offset_x").getAsInt();
        z0 = at.get("chunk_z").getAsInt() * 16 + st.get("offset_z").getAsInt();
        y0 = st.getAsJsonObject("start_height").get("absolute").getAsInt();
    }

    private static JsonObject json(String path) throws Exception {
        Path root = Path.of(System.getProperty("user.dir"));
        while (!Files.exists(root.resolve("src/main/resources"))) root = root.getParent();
        return JsonParser.parseString(Files.readString(root.resolve("src/main/resources/data/mcslime/worldgen/" + path))).getAsJsonObject();
    }

    @Test
    void itStandsInTheMiddleOfItsPad() {
        int[] p = ArchipelagoTerrain.RINGTAIL_PAD;
        assertEquals(p[0], x0 + g.sx() / 2);
        assertEquals(p[1], z0 + g.sz() / 2);
        assertEquals(p[2], y0 + BASE);
        assertTrue(Math.hypot(g.sx() / 2.0, g.sz() / 2.0) <= ArchipelagoTerrain.PAD_LEVEL, "its corners reach past the level ground");
        for (int[] d : ArchipelagoTerrain.DOOR_PADS) assertTrue(Math.hypot(d[0] * 16 - p[0], d[1] * 16 - p[1]) > 2 * ArchipelagoTerrain.PAD_END);
    }

    @Test
    void theOldPlacesOfThePortalAndTheMapNodeAreTheNewOnes() {
        assertEquals(new net.minecraft.core.BlockPos(x0 + RING_X, y0 + TOP, z0 + RING_Z), PortalNetwork.NICHE_STARLIGHT.fallback());
        int[] node = g.cellsOf("mcslime:map_data_node").getFirst();
        var spec = com.pryuan.mcslime.progression.MapNodeTracker.ALL_NODES.stream().filter(s -> s.id().equals("node:starlight_coast")).findFirst().orElseThrow();
        assertEquals(new net.minecraft.core.BlockPos(x0 + node[0], y0 + node[1], z0 + node[2]), spec.pos());
    }

    @Test
    void theGordoSitsUnderTheOpenSky() {
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = TOP + 2; y < g.sy(); y++)
            assertTrue(open(RING_X + dx, y, RING_Z + dz), "over the Gordo at " + dx + ", " + y + ", " + dz + ": " + g.idAt(RING_X + dx, y, RING_Z + dz));
    }

    @Test
    void aPlayerWalksUpFromTheRoad() {
        double[] road = TerrainKits.StarlightStrand.GORDO_CAVES_MOUTH;
        int sx = (int) road[0] - x0, sz = (int) road[1] - z0;
        int[] node = g.cellsOf("mcslime:map_data_node").getFirst();
        Set<Long> on = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{sx, BASE + 1, sz});
        boolean gordo = false, map = false;
        while (!q.isEmpty()) {
            int[] c = q.poll();
            if (!on.add((c[0] + 100L) << 40 | (c[1] + 100L) << 20 | c[2] + 100L)) continue;
            if (c[1] >= TOP + 1 && Math.hypot(c[0] - RING_X, c[2] - RING_Z) <= 3) gordo = true;
            if (Math.abs(c[1] - node[1]) <= 1 && Math.hypot(c[0] - node[0], c[2] - node[2]) <= 2) map = true;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c[0] + d[0], z = c[2] + d[1];
                if (x < -2 || z < -2 || x > sx + 2 || z > g.sz() + 2) continue;
                for (int y = c[1] + 1; y >= c[1] - 3; y--) {
                    if (y > c[1] && !open(c[0], c[1] + 2, c[2])) continue;
                    if (open(x, y, z) && open(x, y + 1, z) && !open(x, y - 1, z) && open(x, Math.max(y, c[1]) + 1, z)) q.add(new int[]{x, y, z});
                }
            }
        }
        assertTrue(gordo, "no way to the Gordo on foot");
        assertTrue(map, "no way to the map node on foot");
    }

    @Test
    void theGroundUnderItIsLevelAndNoTreeStandsInIt() {
        int[] p = ArchipelagoTerrain.RINGTAIL_PAD;
        for (long seed : new long[]{777, 1, 42}) {
            ArchipelagoTerrain.bind(seed);
            var land = ArchipelagoTerrain.window(ArchipelagoTerrain.kitZone(p[0], p[1]), x0, z0, x0 + g.sx() - 1, z0 + g.sz() - 1);
            int trees = 0;
            for (int x = 0; x < g.sx(); x++) for (int z = 0; z < g.sz(); z++) {
                assertEquals(p[2], ArchipelagoTerrain.kitGround(x0 + x, z0 + z), "seed " + seed + " at " + x + ", " + z);
                int low = 0;
                while (low < g.sy() && open(x, low, z)) low++;
                assertTrue(low >= g.sy() || low <= BASE + 1, "seed " + seed + ": it hangs over the ground at " + x + ", " + z + " from " + low);
                for (int y = p[2] + 3; y < p[2] + 36; y++) if (land.get(x0 + x, y - ArchipelagoTerrain.BASE_Y, z0 + z).solid()) trees++;
            }
            assertEquals(0, trees, "seed " + seed + ": a tree stands in it");
            // the road from its stair out into the marsh climbs no step of more than one
            int last = p[2];
            for (int d = 0; d <= 60; d++) {
                int y = ArchipelagoTerrain.kitGround(972 + (int) Math.round(d * 118 / 137.2), 880 + (int) Math.round(d * 70 / 137.2));
                assertTrue(Math.abs(y - last) <= 1, "seed " + seed + ": the road steps from " + last + " to " + y + " " + d + " out");
                last = y;
            }
        }
    }

    private static boolean open(int x, int y, int z) {
        String s = g.idAt(x, y, z);
        if (s == null) return y > BASE;
        return s.endsWith("air") || s.contains("tuft") || s.contains("shroom") || s.contains("portal_ring") || s.startsWith("minecraft:light[");
    }
}
