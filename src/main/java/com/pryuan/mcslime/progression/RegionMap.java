package com.pryuan.mcslime.progression;

import java.util.List;

/**
 * 區域地圖（M 鍵）的共用定義：底圖格子、每格的編碼、以及「哪個地圖資料節點揭開哪一塊」（使用者 2026-12-11：「要做地圖」）。
 * <p>底圖：Rainbow Island 以 (0, 0) 為中心、邊長 {@code 2 * HALF} 格，每 {@link #CELL} 格取樣一次，成 {@link #SIZE} × {@link #SIZE}。
 * 每格一個 byte：bit 0..2 區域（{@link #SEA} 或 1..6 的陸地區域），bit 3..4 高度帶（0..3），bit 6 陸地上的液體（湖、潟湖、岩漿），bit 5 那液體是岩漿。
 * <p>揭開：每塊陸地屬於「同一座島（區域群）裡最近的地圖資料節點」，所以每一格陸地都正好屬於一個節點；
 * 那個節點啟動後，它的那一塊在地圖上的雲散開。
 */
public final class RegionMap {
    public static final int CELL = 8;
    public static final int HALF = 2432;
    public static final int SIZE = 2 * HALF / CELL;

    public static final int SEA = 0, RAINBOW = 1, EMBER_BASIN = 2, EMBER_VOLCANO = 3, STARLIGHT_BLUE = 4, STARLIGHT_PINK = 5, POWDERFALL = 6;
    public static final int WATER_BIT = 0x40, LAVA_BIT = 0x20;

    /** Island groups: each node reveals land of its own group only. */
    public static final int GROUP_NONE = -1, GROUP_RAINBOW = 0, GROUP_EMBER = 1, GROUP_STARLIGHT = 2, GROUP_POWDERFALL = 3;

    private RegionMap() {}

    public static int zone(byte b) {
        return b & 7;
    }

    public static int band(byte b) {
        return (b >> 3) & 3;
    }

    public static boolean water(byte b) {
        return (b & WATER_BIT) != 0;
    }

    public static boolean land(byte b) {
        return zone(b) != SEA;
    }

    public static boolean lava(byte b) {
        return (b & LAVA_BIT) != 0;
    }

    public static byte encode(int zone, int band, boolean water, boolean lava) {
        return (byte) ((zone & 7) | ((band & 3) << 3) | (water ? WATER_BIT : 0) | (water && lava ? LAVA_BIT : 0));
    }

    /** The biome name key of a land zone (a node names the biome it stands in). */
    public static String zoneKey(int zone) {
        return switch (zone) {
            case RAINBOW -> "biome.mcslime.rainbow_fields";
            case EMBER_BASIN -> "biome.mcslime.ember_valley_basin";
            case EMBER_VOLCANO -> "biome.mcslime.ember_valley_volcano";
            case STARLIGHT_BLUE -> "biome.mcslime.starlight_strand_blue";
            case STARLIGHT_PINK -> "biome.mcslime.starlight_strand_pink";
            case POWDERFALL -> "biome.mcslime.powderfall_bluffs";
            default -> "";
        };
    }

    /** World x (or z) at the centre of map pixel {@code i}. */
    public static int worldOf(int i) {
        return -HALF + i * CELL + CELL / 2;
    }

    /** Map pixel (fractional) of world x (or z). */
    public static double pixelOf(double world) {
        return (world + HALF) / CELL;
    }

    public static int group(int zone) {
        return switch (zone) {
            case RAINBOW -> GROUP_RAINBOW;
            case EMBER_BASIN, EMBER_VOLCANO -> GROUP_EMBER;
            case STARLIGHT_BLUE, STARLIGHT_PINK -> GROUP_STARLIGHT;
            case POWDERFALL -> GROUP_POWDERFALL;
            default -> GROUP_NONE;
        };
    }

    /** A node's island group, from the region its spec names. */
    public static int groupOf(MapNodeTracker.NodeSpec spec) {
        String k = spec.regionNameKey();
        if (k.contains("rainbow")) return GROUP_RAINBOW;
        if (k.contains("ember")) return GROUP_EMBER;
        if (k.contains("starlight")) return GROUP_STARLIGHT;
        if (k.contains("powderfall")) return GROUP_POWDERFALL;
        return GROUP_NONE;
    }

    /**
     * The node whose activation reveals the land at (x, z) of the given zone: the nearest node standing in the same
     * biome (so Ember's basin and volcano, and Starlight's blue and pink shores, open separately along their real
     * border), else the nearest node on the same island.
     */
    public static MapNodeTracker.NodeSpec nodeFor(int x, int z, int zone) {
        int g = group(zone);
        String key = zoneKey(zone);
        List<MapNodeTracker.NodeSpec> all = MapNodeTracker.ALL_NODES;
        MapNodeTracker.NodeSpec same = null, best = null, any = null;
        double sd = Double.MAX_VALUE, bd = Double.MAX_VALUE, ad = Double.MAX_VALUE;
        for (MapNodeTracker.NodeSpec n : all) {
            double d = (double) (n.pos().getX() - x) * (n.pos().getX() - x) + (double) (n.pos().getZ() - z) * (n.pos().getZ() - z);
            if (d < ad) { ad = d; any = n; }
            if (groupOf(n) == g && d < bd) { bd = d; best = n; }
            if (n.regionNameKey().equals(key) && d < sd) { sd = d; same = n; }
        }
        return same != null ? same : best != null ? best : any;
    }

    /** Index of a node in {@link MapNodeTracker#ALL_NODES}. */
    public static int nodeIndex(MapNodeTracker.NodeSpec spec) {
        return MapNodeTracker.ALL_NODES.indexOf(spec);
    }

    /** Per map pixel, the index of the node that reveals it, or -1 for the sea. */
    public static byte[] regionIndex(byte[] raster) {
        byte[] out = new byte[raster.length];
        for (int j = 0; j < SIZE; j++) for (int i = 0; i < SIZE; i++) {
            byte b = raster[j * SIZE + i];
            out[j * SIZE + i] = land(b) ? (byte) nodeIndex(nodeFor(worldOf(i), worldOf(j), zone(b))) : (byte) -1;
        }
        return out;
    }
}
