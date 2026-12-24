package com.pryuan.mcslime;

import com.pryuan.mcslime.progression.MapNodeTracker;
import com.pryuan.mcslime.progression.RegionMap;
import com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain;
import com.pryuan.mcslime.world.archipelago.RegionMapBaker;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.File;

import static org.junit.jupiter.api.Assertions.*;

/** 區域地圖：底圖取樣與「節點 → 區域」的對應（每一格陸地都屬於一個節點，每個節點都有自己的一塊，而且只在自己那座島）。 */
class RegionMapTest {
    private static byte[] raster;

    @BeforeAll
    static void bake() throws Exception {
        ArchipelagoTerrain.bind(777L);
        long t0 = System.nanoTime();
        raster = RegionMapBaker.bake();
        System.out.println("[RegionMapTest] bake " + (System.nanoTime() - t0) / 1_000_000 + " ms");
        // a preview for reviewers: region colours, darker by height band, water blue, sea navy
        int n = RegionMap.SIZE;
        int[] col = {0x1d4f6e, 0x55c7a8, 0xef9a3c, 0xb8603a, 0x7d8fe0, 0xe68ec6, 0xe8f1f6};
        BufferedImage img = new BufferedImage(n, n, BufferedImage.TYPE_INT_RGB);
        byte[] region = RegionMap.regionIndex(raster);
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
            byte b = raster[j * n + i];
            int c = col[RegionMap.zone(b)];
            if (RegionMap.water(b)) c = RegionMap.lava(b) ? 0xe0552a : 0x3aa0d8;
            float k = 1.0F - 0.12F * RegionMap.band(b);
            int r = (int) (((c >> 16) & 255) * k), g = (int) (((c >> 8) & 255) * k), bl = (int) ((c & 255) * k);
            // node borders in black
            if (region[j * n + i] >= 0 && i + 1 < n && region[j * n + i + 1] >= 0 && region[j * n + i + 1] != region[j * n + i]) r = g = bl = 20;
            img.setRGB(i, j, (r << 16) | (g << 8) | bl);
        }
        new File("build/previews").mkdirs();
        javax.imageio.ImageIO.write(img, "png", new File("build/previews/region_map_seed777.png"));
    }

    /** Offline previews of what the M screen draws: the client's own painting, with the cloud puffs on top. */
    @Test
    void writeClientPreviews() throws Exception {
        int m = RegionMap.SIZE * com.pryuan.mcslime.client.map.RegionMapClient.UP;
        int[] px = com.pryuan.mcslime.client.map.RegionMapClient.paintIslandPixels(raster);
        var puffs = com.pryuan.mcslime.client.map.RegionMapClient.makePuffs(raster, RegionMap.regionIndex(raster));
        BufferedImage cloud;
        try (var in = RegionMapTest.class.getResourceAsStream("/assets/mcslime/textures/gui/map/cloud.png")) {
            cloud = javax.imageio.ImageIO.read(in);
        }
        String[][] cases = {{"none"}, {"two", "node:rainbow_fields", "node:ember_basin"}, {"all"}};
        for (String[] c : cases) {
            BufferedImage img = new BufferedImage(m, m, BufferedImage.TYPE_INT_ARGB);
            img.setRGB(0, 0, m, m, px, 0, m);
            java.util.Set<String> open = new java.util.HashSet<>(java.util.Arrays.asList(c).subList(1, c.length));
            boolean[] covered = new boolean[MapNodeTracker.ALL_NODES.size()];
            for (int k = 0; k < covered.length; k++)
                covered[k] = !c[0].equals("all") && !open.contains(MapNodeTracker.ALL_NODES.get(k).id());
            BufferedImage cover = new BufferedImage(m, m, BufferedImage.TYPE_INT_ARGB);
            cover.setRGB(0, 0, m, m, com.pryuan.mcslime.client.map.RegionMapClient.paintCloudCover(puffs, covered), 0, m);
            var g = img.createGraphics();
            g.drawImage(cover, 0, 0, null);
            // one loose puff beside the cover, the look of a cloud breaking off while it clears
            g.drawImage(cloud, 40, 40, 64, 64, null);
            g.dispose();
            javax.imageio.ImageIO.write(img, "png", new File("build/previews/region_map_client_" + c[0] + ".png"));
        }
        int lm = com.pryuan.mcslime.client.map.RegionMapClient.LAB_SIZE;
        BufferedImage lab = new BufferedImage(lm, lm, BufferedImage.TYPE_INT_ARGB);
        lab.setRGB(0, 0, lm, lm, com.pryuan.mcslime.client.map.RegionMapClient.paintLabyrinthPixels(), 0, lm);
        javax.imageio.ImageIO.write(lab, "png", new File("build/previews/region_map_client_labyrinth.png"));
        assertFalse(puffs.isEmpty());
    }

    @AfterAll
    static void unbind() {
        ArchipelagoTerrain.clear();
    }

    @Test
    void everyLandPixelBelongsToANodeOnItsOwnIsland() {
        int n = RegionMap.SIZE;
        int land = 0;
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
            byte b = raster[j * n + i];
            if (!RegionMap.land(b)) continue;
            land++;
            MapNodeTracker.NodeSpec node = RegionMap.nodeFor(RegionMap.worldOf(i), RegionMap.worldOf(j), RegionMap.zone(b));
            assertNotNull(node, "land pixel " + i + "," + j + " has no node");
            assertEquals(RegionMap.group(RegionMap.zone(b)), RegionMap.groupOf(node),
                    "land pixel " + i + "," + j + " is revealed by a node on another island: " + node.id());
        }
        assertTrue(land > n * n / 20, "too little land: " + land);
    }

    @Test
    void everyNodeRevealsLand() {
        byte[] region = RegionMap.regionIndex(raster);
        int[] count = new int[MapNodeTracker.ALL_NODES.size()];
        for (byte r : region) if (r >= 0) count[r]++;
        for (int k = 0; k < count.length; k++)
            assertTrue(count[k] > 200, MapNodeTracker.ALL_NODES.get(k).id() + " reveals only " + count[k] + " pixels");
    }

    /** The beacon that was listed at (8, 8) is gone: its land is not left under the clouds, and no other land changes hands. */
    @Test
    void theLandAroundTheSpawnBelongsToRainbowFields() {
        int n = RegionMap.SIZE, near = 0, fields = 0, east = 0;
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
            byte b = raster[j * n + i];
            if (RegionMap.zone(b) != RegionMap.RAINBOW) continue;
            int x = RegionMap.worldOf(i), z = RegionMap.worldOf(j);
            String id = RegionMap.nodeFor(x, z, RegionMap.RAINBOW).id();
            double hub = Math.hypot(x - 8, z - 8), f = Math.hypot(x + 11, z + 59), e = Math.hypot(x - 232, z - 232);
            assertEquals(f <= e ? "node:rainbow_fields" : "node:rainbow_east", id, x + ", " + z);
            if (Math.hypot(x, z) < 100) {
                near++;
                assertEquals("node:rainbow_fields", id, x + ", " + z);
            }
            if (hub < Math.min(f, e)) {
                if (id.equals("node:rainbow_fields")) fields++;
                else east++;
            }
        }
        System.out.println("[RegionMapTest] the old spawn beacon's land: " + fields + " to rainbow_fields, " + east + " to rainbow_east");
        assertTrue(near > 200, "only " + near + " pixels of land around the spawn");
        assertTrue(fields > 0);
    }

    @Test
    void everyNodeStandsOnItsOwnIsland() {
        for (MapNodeTracker.NodeSpec node : MapNodeTracker.ALL_NODES) {
            assertNotEquals(RegionMap.GROUP_NONE, RegionMap.groupOf(node), node.id());
            int i = (int) RegionMap.pixelOf(node.pos().getX()), j = (int) RegionMap.pixelOf(node.pos().getZ());
            assertTrue(i >= 0 && j >= 0 && i < RegionMap.SIZE && j < RegionMap.SIZE, node.id() + " is off the map");
        }
    }
}
