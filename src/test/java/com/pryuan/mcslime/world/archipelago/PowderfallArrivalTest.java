package com.pryuan.mcslime.world.archipelago;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.datagen.StoryStructureBuilder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Powderfall's arrival in its ice cave ({@code datagen.PowderfallCave}): it stands on the summit's level middle in every
 * world, the ring lies under a roof that is high and closed but for its hole, no icicle hangs in the way, and a player on
 * foot gets from the ring out of the mouth to the Saber Gordo and the map node.
 */
class PowderfallArrivalTest {
    private static final int RING_X = 29, RING_Z = 29, SABER_X = 29, SABER_Z = 62;
    private static StoryStructureBuilder.TemplateGrid g;
    private static int x0, y0, z0;

    @BeforeAll
    static void load() throws Exception {
        net.minecraft.SharedConstants.tryDetectVersion();
        g = StoryStructureBuilder.gridForTest("pb_saber_return", 0);
        JsonObject st = json("structure/story_pb_saber_return.json"), at = json("structure_set/story_pb_saber_return.json").getAsJsonObject("placement");
        assertEquals("mcslime:fixed_template", st.get("type").getAsString());
        assertEquals("mcslime:story/pb_saber_return", st.get("template").getAsString());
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
    void itStandsOnTheSummitsLevelMiddleInEveryWorld() {
        int[] p = ArchipelagoTerrain.SUMMIT_PAD;
        assertEquals(p[2], y0, "its lowest level is the ground's top block");
        for (long seed : new long[]{777, 1, 42}) {
            ArchipelagoTerrain.bind(seed);
            for (int x = 0; x < g.sx(); x++) for (int z = 0; z < g.sz(); z++) {
                boolean stands = false;
                for (int y = 1; y <= 3; y++) stands |= !open(x, y, z);
                double d = Math.hypot(x0 + x - p[0], z0 + z - p[1]);
                if (stands) assertTrue(d <= ArchipelagoTerrain.PAD_LEVEL, "it reaches past the level ground at " + x + ", " + z);
                if (d <= ArchipelagoTerrain.PAD_LEVEL) assertEquals(p[2], ArchipelagoTerrain.kitGround(x0 + x, z0 + z), "seed " + seed + " at " + x + ", " + z);
            }
        }
    }

    @Test
    void theFallbackPlacesAreTheRealOnes() {
        assertEquals(new net.minecraft.core.BlockPos(x0 + SABER_X, y0 + 1, z0 + SABER_Z), PortalNetwork.NICHE_SABER.fallback());
        int[] node = g.cellsOf("mcslime:map_data_node").getFirst();
        var spec = com.pryuan.mcslime.progression.MapNodeTracker.ALL_NODES.stream().filter(s -> s.id().equals("node:powderfall")).findFirst().orElseThrow();
        assertEquals(new net.minecraft.core.BlockPos(x0 + node[0], y0 + node[1], z0 + node[2]), spec.pos());
        // the vault's portal still sends whoever finds no pad to (8, 110, -1720): on the ring, under the roof
        int lx = 8 - x0, lz = -1720 - z0, ly = 110 - y0;
        assertTrue(open(lx, ly, lz) && open(lx, ly + 1, lz) && !open(lx, ly - 1, lz), "nowhere to stand at the old landing");
    }

    @Test
    void theRingLiesUnderAHighRoofAndTheGordoUnderTheSky() {
        int covered = 0, cells = 0;
        for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) {
            if (Math.hypot(dx, dz) > 8.5) continue;
            cells++;
            int y = 2;
            while (y < g.sy() && open(RING_X + dx, y, RING_Z + dz)) y++;
            assertTrue(y >= 7, "only " + (y - 2) + " of head room over the ring at " + dx + ", " + dz);
            if (y < g.sy()) covered++;
        }
        assertTrue(covered > cells * 0.6 && covered < cells, covered + " of " + cells + " of the ring under the roof");
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = 3; y < g.sy(); y++)
            assertTrue(open(SABER_X + dx, y, SABER_Z + dz), "over the Gordo at " + dx + ", " + y + ", " + dz);
    }

    @Test
    void theOnlyWaysOutAreTheMouthAndTheRoof() {
        // from the ring's middle, level with a player's head, straight out: rock everywhere but toward the Gordo
        for (int a = 0; a < 360; a += 5) for (int y : new int[]{3, 6, 9}) {
            double cos = Math.cos(Math.toRadians(a)), sin = Math.sin(Math.toRadians(a));
            boolean hit = false;
            for (double d = 10; d < 26 && !hit; d += 0.5) hit = !open(RING_X + (int) Math.round(cos * d), y, RING_Z + (int) Math.round(sin * d));
            if (sin < 0.35) assertTrue(hit, "a hole in the wall at " + a + " degrees, " + y + " up");
        }
    }

    @Test
    void aPlayerWalksOutOfTheMouthToTheGordoAndTheMapNode() {
        int[] node = g.cellsOf("mcslime:map_data_node").getFirst();
        Set<Long> on = new HashSet<>();
        ArrayDeque<int[]> q = new ArrayDeque<>();
        q.add(new int[]{RING_X, 2, RING_Z});
        boolean gordo = false, map = false;
        while (!q.isEmpty()) {
            int[] c = q.poll();
            if (!on.add((c[0] + 100L) << 40 | (c[1] + 100L) << 20 | c[2] + 100L)) continue;
            if (Math.hypot(c[0] - SABER_X, c[2] - SABER_Z) <= 3) gordo = true;
            if (Math.abs(c[1] - node[1]) <= 1 && Math.hypot(c[0] - node[0], c[2] - node[2]) <= 2) map = true;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = c[0] + d[0], z = c[2] + d[1];
                if (x < 0 || z < 0 || x >= g.sx() || z >= g.sz()) continue;
                for (int y = c[1] + 1; y >= Math.max(1, c[1] - 3); y--) {
                    if (y > c[1] && !open(c[0], c[1] + 2, c[2])) continue;
                    if (open(x, y, z) && open(x, y + 1, z) && !open(x, y - 1, z) && open(x, Math.max(y, c[1]) + 1, z)) q.add(new int[]{x, y, z});
                }
            }
        }
        assertTrue(gordo, "no way to the Gordo on foot");
        assertTrue(map, "no way to the map node on foot");
    }

    private static boolean open(int x, int y, int z) {
        String s = g.idAt(x, y, z);
        if (s == null) return y > 0;   // the world's: its ground is the lowest level
        return s.endsWith("air") || s.contains("frost_") || s.startsWith("minecraft:snow[") || s.contains("portal_ring") || s.startsWith("minecraft:light[");
    }
}
