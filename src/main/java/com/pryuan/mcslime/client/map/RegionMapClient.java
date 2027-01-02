package com.pryuan.mcslime.client.map;

import com.mojang.blaze3d.platform.NativeImage;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.network.RegionMapPayloads;
import com.pryuan.mcslime.progression.MapNodeTracker;
import com.pryuan.mcslime.progression.RegionMap;
import com.pryuan.mcslime.world.labyrinth.LabyrinthMap;
import com.pryuan.mcslime.world.labyrinth.LabyrinthZone;
import com.pryuan.mcslime.world.labyrinth.LabyrinthZones;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Properties;
import java.util.Set;

/**
 * 區域地圖（M）在 client 這邊的狀態：Rainbow Island 底圖（server 傳來的格子，畫成 2 倍的貼圖：平滑海岸、深色海岸線、
 * 淺水圈、海上的波紋、高度帶的等高線）、每個節點那塊的雲團位置、Grey Labyrinth 底圖（佈局是固定的，client 自己算），
 * 以及這個世界已經看過哪幾塊雲散開（存在 config/mcslime_region_map_seen.properties，下次打開才不會重播）。
 */
public final class RegionMapClient {
    public static final Identifier ISLAND_TEX = McSlimeMod.id("dynamic/region_map/island");
    public static final Identifier LABYRINTH_TEX = McSlimeMod.id("dynamic/region_map/labyrinth");
    /** Texels per map pixel of the island texture. */
    public static final int UP = 2;

    /** A cloud puff in island map pixels. */
    public record Puff(float x, float y, float r, int node) {}

    private static byte[] raster;
    private static byte[] region;
    private static List<Puff> puffs = List.of();
    private static boolean islandReady, requested;
    private static volatile boolean labyrinthReady, labyrinthStarted;

    private RegionMapClient() {}

    // ------------------------------------------------------------------ island

    /** Asks the server for the island raster (once per connection). */
    public static void request() {
        if (requested || islandReady) return;
        requested = true;
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new RegionMapPayloads.Request());
    }

    public static boolean islandReady() {
        return islandReady;
    }

    public static void reset() {
        COVERS.clear();
        COVERS_BUSY.clear();
        islandReady = false;
        requested = false;
        raster = null;
        region = null;
        puffs = List.of();
    }

    /** Paints the island and lays out the clouds off the render thread, then uploads the texture on it. */
    public static void acceptRaster(int size, byte[] raw) {
        if (size != RegionMap.SIZE || raw.length != size * size) return;
        net.minecraft.util.Util.backgroundExecutor().execute(() -> {
            byte[] reg = RegionMap.regionIndex(raw);
            int[] px = paintIslandPixels(raw);
            List<Puff> p = makePuffs(raw, reg);
            Minecraft.getInstance().execute(() -> {
                int m = RegionMap.SIZE * UP;
                NativeImage img = new NativeImage(m, m, false);
                for (int v = 0; v < m; v++) for (int u = 0; u < m; u++) img.setPixel(u, v, px[v * m + u]);
                Minecraft.getInstance().getTextureManager().register(ISLAND_TEX, new DynamicTexture(ISLAND_TEX::toString, img));
                raster = raw;
                region = reg;
                puffs = p;
                islandReady = true;
            });
        });
    }

    /** Land zone at island map pixel (i, j), or {@link RegionMap#SEA}. */
    public static int zoneAt(int i, int j) {
        if (raster == null || i < 0 || j < 0 || i >= RegionMap.SIZE || j >= RegionMap.SIZE) return RegionMap.SEA;
        return RegionMap.zone(raster[j * RegionMap.SIZE + i]);
    }

    /** Index of the node that reveals island map pixel (i, j), or -1. */
    public static int regionAt(int i, int j) {
        if (region == null || i < 0 || j < 0 || i >= RegionMap.SIZE || j >= RegionMap.SIZE) return -1;
        return region[j * RegionMap.SIZE + i];
    }

    public static List<Puff> puffs() {
        return puffs;
    }

    // SR2 colours: a zone's four height bands, low to high (higher ground lighter)
    private static final int[][] ZONE = {
            {},
            {0x37b89a, 0x48c8a8, 0x5fd6b7, 0x7ce3c8},   // Rainbow Fields: teal green
            {0xef8a28, 0xf59d38, 0xf9b14e, 0xfcc46c},   // Ember basin: orange
            {0x8c5b55, 0xa06c62, 0xb48173, 0xc89a88},   // Ember volcano: ash brown-purple
            {0x8a7ade, 0x9c8ce6, 0xb0a0ee, 0xc4b7f4},   // Starlight blue shore: purple
            {0xe27bbd, 0xeb91ca, 0xf2a8d7, 0xf8c1e4},   // Starlight pink shore: pink
            {0xb4d5ea, 0xc7e2f2, 0xd9ecf7, 0xebf5fb}};  // Powderfall: white blue
    private static final int SEA = 0x1b5a84, SEA_WAVE = 0x2a6f9b, SHALLOW = 0x2f88b3, COAST = 0x123b58;
    /** SR2's lavender shore rocks: a wavy rim of rounded rock just inside the coastline. */
    private static final int ROCK = 0xb3a2d6, ROCK_LIGHT = 0xc8bbe6, ROCK_DARK = 0x9483bd;
    private static final int LAKE = 0x5cc4e6, LAKE_RIM = 0x3f9fc8, LAVA = 0xff6a2a, LAVA_RIM = 0xd8452a;

    /** The island map, {@link #UP} texels per map pixel, as ARGB (pure: the unit test renders previews from it). */
    public static int[] paintIslandPixels(byte[] r) {
        int n = RegionMap.SIZE, m = n * UP;
        boolean[] land = new boolean[m * m];
        int[] cell = new int[m * m];
        // the land mask at UP x, from a bilinear blend of the cells: coasts come out smooth instead of in 8-block steps
        for (int v = 0; v < m; v++) for (int u = 0; u < m; u++) {
            double fx = (u + 0.5) / UP - 0.5, fy = (v + 0.5) / UP - 0.5;
            int i0 = (int) Math.floor(fx), j0 = (int) Math.floor(fy);
            double tx = fx - i0, ty = fy - j0;
            double s = 0;
            int best = -1;
            double bw = -1;
            for (int dj = 0; dj <= 1; dj++) for (int di = 0; di <= 1; di++) {
                int i = Math.max(0, Math.min(n - 1, i0 + di)), j = Math.max(0, Math.min(n - 1, j0 + dj));
                double w = (di == 0 ? 1 - tx : tx) * (dj == 0 ? 1 - ty : ty);
                boolean l = RegionMap.land(r[j * n + i]);
                if (l) {
                    s += w;
                    if (w > bw) { bw = w; best = j * n + i; }
                }
            }
            land[v * m + u] = s >= 0.5;
            cell[v * m + u] = best;
        }
        int[] dist = coastDistance(land, m);
        boolean[] sea = new boolean[m * m];
        for (int k = 0; k < sea.length; k++) sea[k] = !land[k];
        int[] inland = coastDistance(sea, m);   // texels from each land texel to the sea
        int[] out = new int[m * m];
        for (int v = 0; v < m; v++) for (int u = 0; u < m; u++) {
            int k = v * m + u;
            int c;
            if (!land[k]) {
                int d = dist[k];
                if (d <= 1) c = COAST;
                else if (d <= 7) c = SHALLOW;
                else if (d <= 9) c = SEA;
                else {
                    // SR2's wavy stripes: gentle sine lines every 14 texels
                    double w = v + 2.6 * Math.sin(u * (2 * Math.PI / 30.0));
                    c = Math.floorMod((int) Math.floor(w), 14) < 2 ? SEA_WAVE : SEA;
                }
            } else {
                byte b = r[cell[k]];
                int zone = RegionMap.zone(b), band = RegionMap.band(b);
                boolean edge = dist[k] == 0 && touchesSea(land, m, u, v);
                // the rock rim swells and narrows along the shore, like SR2's piled round boulders
                double wob = Math.sin(u * 0.23 + Math.sin(v * 0.11) * 2.0) * Math.sin(v * 0.19 + Math.sin(u * 0.13) * 2.0);
                int rim = 4 + (int) Math.round(3.2 * (1 + wob));
                int d = inland[k];
                if (edge) c = COAST;
                else if (d <= rim && !RegionMap.water(b)) c = d == rim ? ROCK_DARK : d <= 2 ? ROCK_LIGHT : ROCK;
                else if (RegionMap.water(b)) {
                    boolean shore = !sameFluid(r, n, cell, m, u, v, b);
                    c = RegionMap.lava(b) ? (shore ? LAVA_RIM : LAVA) : (shore ? LAKE_RIM : LAKE);
                } else {
                    c = ZONE[zone][band];
                    // contour line: a pixel above a lower band (to its right or below) gets a darker step
                    if (lowerNeighbour(r, n, cell, m, u, v, band)) c = shade(c, 0.86F);
                }
            }
            out[k] = 0xFF000000 | c;
        }
        return out;
    }

    private static boolean touchesSea(boolean[] land, int m, int u, int v) {
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            int x = u + d[0], y = v + d[1];
            if (x >= 0 && y >= 0 && x < m && y < m && !land[y * m + x]) return true;
        }
        return false;
    }

    private static boolean sameFluid(byte[] r, int n, int[] cell, int m, int u, int v, byte b) {
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            int x = u + d[0], y = v + d[1];
            if (x < 0 || y < 0 || x >= m || y >= m) continue;
            int c = cell[y * m + x];
            if (c < 0) continue;
            byte o = r[c];
            if (!RegionMap.water(o) || RegionMap.lava(o) != RegionMap.lava(b)) return false;
        }
        return true;
    }

    private static boolean lowerNeighbour(byte[] r, int n, int[] cell, int m, int u, int v, int band) {
        for (int[] d : new int[][]{{1, 0}, {0, 1}}) {
            int x = u + d[0], y = v + d[1];
            if (x >= m || y >= m) continue;
            int c = cell[y * m + x];
            if (c < 0) continue;
            byte o = r[c];
            if (!RegionMap.water(o) && RegionMap.band(o) < band) return true;
        }
        return false;
    }

    /** Chessboard distance (texels) from each sea texel to the nearest land texel, capped at 64; land is 0. */
    static int[] coastDistance(boolean[] land, int m) {
        int[] d = new int[m * m];
        int inf = 64;
        for (int k = 0; k < d.length; k++) d[k] = land[k] ? 0 : inf;
        for (int v = 0; v < m; v++) for (int u = 0; u < m; u++) {
            int k = v * m + u, best = d[k];
            if (u > 0) best = Math.min(best, d[k - 1] + 1);
            if (v > 0) {
                best = Math.min(best, d[k - m] + 1);
                if (u > 0) best = Math.min(best, d[k - m - 1] + 1);
                if (u < m - 1) best = Math.min(best, d[k - m + 1] + 1);
            }
            d[k] = best;
        }
        for (int v = m - 1; v >= 0; v--) for (int u = m - 1; u >= 0; u--) {
            int k = v * m + u, best = d[k];
            if (u < m - 1) best = Math.min(best, d[k + 1] + 1);
            if (v < m - 1) {
                best = Math.min(best, d[k + m] + 1);
                if (u < m - 1) best = Math.min(best, d[k + m + 1] + 1);
                if (u > 0) best = Math.min(best, d[k + m - 1] + 1);
            }
            d[k] = best;
        }
        return d;
    }

    static int shade(int rgb, float f) {
        int r = (int) (((rgb >> 16) & 255) * f), g = (int) (((rgb >> 8) & 255) * f), b = (int) ((rgb & 255) * f);
        return (r << 16) | (g << 8) | b;
    }

    /**
     * Cloud puffs over every node's land and a margin of sea around it: a jittered grid, each puff assigned to the
     * node of the nearest land, sorted top to bottom so lower puffs overlap higher ones (SR2's scalloped edges).
     */
    public static List<Puff> makePuffs(byte[] r, byte[] reg) {
        int n = RegionMap.SIZE, margin = 10;
        // the node of the nearest land within the margin (breadth-first from all land pixels)
        int[] owner = new int[n * n];
        int[] depth = new int[n * n];
        java.util.Arrays.fill(owner, -1);
        int[] queue = new int[n * n];
        int qh = 0, qt = 0;
        for (int k = 0; k < n * n; k++) if (reg[k] >= 0) { owner[k] = reg[k]; queue[qt++] = k; }
        while (qh < qt) {
            int k = queue[qh++];
            if (depth[k] >= margin) continue;
            int i = k % n, j = k / n;
            for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int x = i + d[0], y = j + d[1];
                if (x < 0 || y < 0 || x >= n || y >= n) continue;
                int o = y * n + x;
                if (owner[o] >= 0) continue;
                owner[o] = owner[k];
                depth[o] = depth[k] + 1;
                queue[qt++] = o;
            }
        }
        List<Puff> out = new ArrayList<>();
        int step = 9;
        for (int j = 0; j < n; j += step) for (int i = 0; i < n; i += step) {
            long h = hash(i * 7919L + j * 104729L);
            float x = i + (h & 7) - 3.5F, y = j + ((h >> 3) & 7) - 3.5F;
            int xi = Math.max(0, Math.min(n - 1, (int) x)), yi = Math.max(0, Math.min(n - 1, (int) y));
            int k = owner[yi * n + xi];
            if (k < 0) continue;
            float rad = 10.0F + ((h >> 6) & 7);
            out.add(new Puff(x, y, rad, k));
        }
        out.sort((a, b) -> Float.compare(a.y, b.y));
        return List.copyOf(out);
    }

    // SR2's cloud cover: one merged mass, white in the middle, a pale blue-grey step and a darker edge line, and a
    // translucent blue halo around it (docs/collab/reference_sr2_map/sr2_walkthrough_map_fog_4657.jpg)
    private static final int CLOUD_EDGE = 0xFFB4C2E0, CLOUD_STEP = 0xFFDCE4F3, CLOUD_MID = 0xFFEEF2FA, CLOUD_TOP = 0xFFFBFCFE;
    private static final int HALO_NEAR = 0x7090B4DC, HALO_FAR = 0x3890B4DC;

    /** The cloud cover over the given nodes' areas, as ARGB at {@link #UP} texels per map pixel (pure). */
    public static int[] paintCloudCover(List<Puff> all, boolean[] covered) {
        int m = RegionMap.SIZE * UP;
        boolean[] mask = new boolean[m * m];
        for (Puff p : all) {
            if (!covered[p.node()]) continue;
            float cx = p.x() * UP, cy = p.y() * UP, r = p.r() * UP * 0.92F;
            int x0 = Math.max(0, (int) (cx - r)), x1 = Math.min(m - 1, (int) (cx + r));
            int y0 = Math.max(0, (int) (cy - r)), y1 = Math.min(m - 1, (int) (cy + r));
            for (int y = y0; y <= y1; y++) for (int x = x0; x <= x1; x++) {
                float dx = x + 0.5F - cx, dy = y + 0.5F - cy;
                if (dx * dx + dy * dy <= r * r) mask[y * m + x] = true;
            }
        }
        boolean[] open = new boolean[m * m];
        for (int k = 0; k < open.length; k++) open[k] = !mask[k];
        int[] in = coastDistance(open, m);    // depth inside the cloud
        int[] out = coastDistance(mask, m);   // distance outside it
        int[] px = new int[m * m];
        for (int v = 0; v < m; v++) for (int u = 0; u < m; u++) {
            int k = v * m + u;
            if (mask[k]) {
                int d = in[k];
                // soft brighter billows deep inside, from two crossing low-frequency waves
                double billow = Math.sin(u * 0.045 + Math.sin(v * 0.031) * 2.4) + Math.sin(v * 0.052 + Math.sin(u * 0.027) * 2.1);
                px[k] = d <= 2 ? CLOUD_EDGE : d <= 9 ? CLOUD_STEP : (d > 16 && billow > 0.55) ? CLOUD_TOP : CLOUD_MID;
            } else {
                int d = out[k];
                px[k] = d <= 5 ? HALO_NEAR : d <= 10 ? HALO_FAR : 0;
            }
        }
        return px;
    }

    private static final java.util.Map<String, Identifier> COVERS = new java.util.HashMap<>();
    private static final Set<String> COVERS_BUSY = new HashSet<>();

    /**
     * The uploaded cloud cover over exactly these nodes, or null while it is painted in the background (the screen
     * draws loose puffs meanwhile). Kept per node set, so the cover before and after a reveal are both at hand.
     */
    public static Identifier cloudCover(boolean[] covered) {
        String key = java.util.Arrays.toString(covered);
        Identifier have = COVERS.get(key);
        if (have != null) return have;
        if (!islandReady || !COVERS_BUSY.add(key)) return null;
        List<Puff> p = puffs;
        boolean[] c = covered.clone();
        Identifier id = McSlimeMod.id("dynamic/region_map/clouds_" + Integer.toHexString(key.hashCode()));
        net.minecraft.util.Util.backgroundExecutor().execute(() -> {
            int[] px = paintCloudCover(p, c);
            Minecraft.getInstance().execute(() -> {
                int m = RegionMap.SIZE * UP;
                NativeImage img = new NativeImage(m, m, false);
                for (int v = 0; v < m; v++) for (int u = 0; u < m; u++) img.setPixel(u, v, px[v * m + u]);
                Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, img));
                COVERS.put(key, id);
                COVERS_BUSY.remove(key);
            });
        });
        return null;
    }

    // ------------------------------------------------------------------ open water beyond the map's edge

    /** Tiles of open sea (island) and cloud void (labyrinth), wave-for-wave the same as the maps' own water. */
    public static final Identifier SEA_TILE = McSlimeMod.id("dynamic/region_map/sea_tile");
    public static final Identifier VOID_TILE = McSlimeMod.id("dynamic/region_map/void_tile");
    /** Tile sizes in map texels: whole periods of the sine (30 / 26) and of the stripe spacing (14 / 12). */
    public static final int SEA_TW = 120, SEA_TH = 70, VOID_TW = 104, VOID_TH = 60;
    private static boolean tilesMade;

    public static void ensureTiles() {
        if (tilesMade) return;
        tilesMade = true;
        NativeImage sea = new NativeImage(SEA_TW, SEA_TH, false);
        for (int v = 0; v < SEA_TH; v++) for (int u = 0; u < SEA_TW; u++) {
            double w = v + 2.6 * Math.sin(u * (2 * Math.PI / 30.0));
            sea.setPixel(u, v, 0xFF000000 | (Math.floorMod((int) Math.floor(w), 14) < 2 ? SEA_WAVE : SEA));
        }
        NativeImage vd = new NativeImage(VOID_TW, VOID_TH, false);
        for (int v = 0; v < VOID_TH; v++) for (int u = 0; u < VOID_TW; u++) {
            double w = v + 2.2 * Math.sin(u * (2 * Math.PI / 26.0));
            vd.setPixel(u, v, 0xFF000000 | (Math.floorMod((int) Math.floor(w), 12) < 2 ? LAB_VOID_WAVE : LAB_VOID));
        }
        var tm = Minecraft.getInstance().getTextureManager();
        tm.register(SEA_TILE, new DynamicTexture(SEA_TILE::toString, sea));
        tm.register(VOID_TILE, new DynamicTexture(VOID_TILE::toString, vd));
    }

    private static long hash(long x) {
        x ^= x >>> 33;
        x *= 0xff51afd7ed558ccdL;
        x ^= x >>> 33;
        x *= 0xc4ceb9fe1a85ec53L;
        x ^= x >>> 33;
        return x;
    }

    // ------------------------------------------------------------------ Grey Labyrinth

    /** The labyrinth map: {@link #LAB_SIZE} squared texels, {@link #LAB_SCALE} blocks each, from this corner on. */
    public static final int LAB_X = -656, LAB_Z = -816, LAB_SCALE = 2, LAB_SIZE = 656;

    public static boolean labyrinthReady() {
        if (!labyrinthStarted) {
            labyrinthStarted = true;
            net.minecraft.util.Util.backgroundExecutor().execute(() -> {
                NativeImage img = paintLabyrinth();
                Minecraft.getInstance().execute(() -> {
                    Minecraft.getInstance().getTextureManager().register(LABYRINTH_TEX, new DynamicTexture(LABYRINTH_TEX::toString, img));
                    labyrinthReady = true;
                });
            });
        }
        return labyrinthReady;
    }

    /** Labyrinth texel of world x (or z). */
    public static double labPixelOf(double world, boolean isX) {
        return (world - (isX ? LAB_X : LAB_Z)) / LAB_SCALE;
    }

    /** The highest block of every texel's place once the map is painted, -1 where there is none. */
    private static volatile short[] labTop;

    /** The zone one sees from above at a texel of the labyrinth map; null over the open clouds. */
    public static LabyrinthZone labZone(int u, int v) {
        short[] top = labTop;
        int i = v * LAB_SIZE + u;
        return top == null || u < 0 || v < 0 || u >= LAB_SIZE || v >= LAB_SIZE || top[i] < 0 ? null : LabyrinthZones.at(LAB_X + u * LAB_SCALE, top[i], LAB_Z + v * LAB_SCALE);
    }

    /** The stone of each zone, by {@link LabyrinthZone#ordinal()}: the Sky, the Core, Lava, Water, Dream Land, the Terrarium. */
    private static final int[] ZONE_STONE = {0xb7aec6, 0xd3b6dc, 0xbf8f7f, 0x8faac8, 0xab98cc, 0x9fba95};
    private static final int LAB_VOID = 0x3d3658, LAB_VOID_WAVE = 0x4a4268, LAB_EDGE = 0x231e38;

    static NativeImage paintLabyrinth() {
        int m = LAB_SIZE;
        int[] px = paintLabyrinthPixels();
        NativeImage img = new NativeImage(m, m, false);
        for (int v = 0; v < m; v++) for (int u = 0; u < m; u++) img.setPixel(u, v, px[v * m + u]);
        return img;
    }

    /** The labyrinth map as ARGB (pure). */
    public static int[] paintLabyrinthPixels() {
        LabyrinthMap map = LabyrinthMap.get();
        int m = LAB_SIZE;
        int[] col = new int[m * m];
        short[] top = new short[m * m];
        net.minecraft.world.level.block.state.BlockState[] what = new net.minecraft.world.level.block.state.BlockState[m * m];
        java.util.Arrays.fill(top, (short) -1);
        for (int cz = LAB_Z >> 4; cz < LAB_Z + m * LAB_SCALE >> 4; cz++) for (int cx = LAB_X >> 4; cx < LAB_X + m * LAB_SCALE >> 4; cx++)
            map.blocks(cx, cz, (x, y, z, state) -> {
                int i = (z - LAB_Z) / LAB_SCALE * m + (x - LAB_X) / LAB_SCALE;
                if (y < top[i] || state.isAir() || state.is(net.minecraft.world.level.block.Blocks.LIGHT)) return;
                top[i] = (short) y;
                what[i] = state;
            });
        for (int i = 0; i < col.length; i++)
            col[i] = top[i] < 0 ? -1 : labColour(what[i], LabyrinthZones.at(LAB_X + i % m * LAB_SCALE, top[i], LAB_Z + i / m * LAB_SCALE), top[i]);
        labTop = top;
        int[] out = new int[m * m];
        for (int v = 0; v < m; v++) for (int u = 0; u < m; u++) {
            int k = v * m + u, c = col[k];
            if (c < 0) {
                boolean edge = false;
                for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int x = u + d[0], y = v + d[1];
                    if (x >= 0 && y >= 0 && x < m && y < m && col[y * m + x] >= 0) edge = true;
                }
                double w = v + 2.2 * Math.sin(u * (2 * Math.PI / 26.0));
                c = edge ? LAB_EDGE : Math.floorMod((int) Math.floor(w), 12) < 2 ? LAB_VOID_WAVE : LAB_VOID;
            } else if (u + 1 < m && v + 1 < m && (top[k + 1] < top[k] - 2 || top[k + m] < top[k] - 2)) {
                c = shade(c, 0.82F);   // a drop to its right or below: a ledge line
            }
            out[k] = 0xFF000000 | c;
        }
        return out;
    }

    /** Water, lava, leaves and glass have their own colours, everything else that of its zone; the higher the lighter. */
    static int labColour(net.minecraft.world.level.block.state.BlockState state, LabyrinthZone zone, int y) {
        String name = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        var fluid = state.getFluidState();
        int base;
        if (fluid.is(net.minecraft.tags.FluidTags.LAVA)) base = LAVA;
        else if (state.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock) base = LAKE;
        else if (state.is(net.minecraft.tags.BlockTags.LEAVES) || name.contains("grass") || name.contains("moss") || name.contains("leaf") || name.contains("ivy") || name.contains("curl_plant")) base = zone == LabyrinthZone.DREAM ? 0xc08fd0 : 0x63c07e;
        else if (name.contains("glass") || name.contains("round_pane") || name.contains("window")) base = 0xc4e7f1;
        else base = ZONE_STONE[zone.ordinal()];
        float k = 0.80F + Math.max(0, Math.min(8, (y - 80) / 16)) * 0.03F;
        return shade(base, Math.min(1.04F, k)) & 0xFFFFFF;
    }

    // ------------------------------------------------------------------ which reveals this world has already shown

    private static final Path SEEN_FILE = Path.of("config", "mcslime_region_map_seen.properties");
    private static Properties seenProps;

    /** A key for this world: the save's folder name in single player, the server address otherwise. */
    public static String worldKey() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getSingleplayerServer() != null)
            return "sp:" + mc.getSingleplayerServer().getWorldData().getLevelName();
        var sd = mc.getCurrentServer();
        return sd != null ? "mp:" + sd.ip : "unknown";
    }

    public static Set<String> seen() {
        String v = props().getProperty(worldKey(), "");
        Set<String> out = new HashSet<>();
        for (String s : v.split(",")) if (!s.isBlank()) out.add(s.trim());
        return out;
    }

    public static void markSeen(Set<String> nodes) {
        props().setProperty(worldKey(), String.join(",", nodes));
        try {
            Files.createDirectories(SEEN_FILE.getParent());
            try (Writer w = Files.newBufferedWriter(SEEN_FILE)) {
                seenProps.store(w, "mcslime region map: nodes whose clouds have already cleared, per world");
            }
        } catch (IOException e) {
            McSlimeMod.LOGGER.warn("[RegionMap] could not save {}: {}", SEEN_FILE, e.toString());
        }
    }

    private static Properties props() {
        if (seenProps == null) {
            seenProps = new Properties();
            if (Files.exists(SEEN_FILE)) {
                try (Reader r = Files.newBufferedReader(SEEN_FILE)) {
                    seenProps.load(r);
                } catch (IOException e) {
                    McSlimeMod.LOGGER.warn("[RegionMap] could not read {}: {}", SEEN_FILE, e.toString());
                }
            }
        }
        return seenProps;
    }

    /** Nodes the player has activated, as indices into {@link MapNodeTracker#ALL_NODES}. */
    public static boolean[] revealed(Set<String> flags) {
        boolean[] out = new boolean[MapNodeTracker.ALL_NODES.size()];
        for (int k = 0; k < out.length; k++) out[k] = flags.contains(MapNodeTracker.ALL_NODES.get(k).id());
        return out;
    }
}
