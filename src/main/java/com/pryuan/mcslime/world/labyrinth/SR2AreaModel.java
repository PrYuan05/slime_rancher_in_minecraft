package com.pryuan.mcslime.world.labyrinth;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPInputStream;

/**
 * One SR2 Grey Labyrinth area as voxels (user 2026-12-21: 「把 grey labyrinth 完整的復刻」): every static mesh of the
 * area's SR2 scene files, solid, 0.4 across and 0.55 up, placed on the mod's zone by scripts/sr2/sr2_area_model.py.
 * Per column, spans of one class each (rock, brick, trim, pipe, water, lava, floor); and the area's points (its
 * mechanisms and doors at SR2's places, named after SR2's nodes).
 */
public final class SR2AreaModel {
    public static final int ROCK = 1, BRICK = 2, TRIM = 3, PIPE = 4, WATER = 5, LAVA = 6, FLOOR = 7;
    /**
     * v4 (#224 review: 材質照 SR2 網格的材質名): the SR2 material of each mesh part picks a finer class. GRASS a
     * grass-topped brick (WallFlat greenGrass, FloorBrick grassDetail), HILL SR2's grassy hill rock (areaHills_Green),
     * DARKROCK its dark and cave rock, LIGHTROCK its field boulders and rubble, GOLD the gold set over the stone
     * (GoldBlending), STEEL / BRONZE the steel and bronze trims, GLASS a pane or dome (a shell), COURSED the coursed
     * brick (WallBrick), ASHLAR the large blocks (LargeBrick), CRACK the damaged wall, SOIL the garden beds, SAND sand.
     */
    public static final int GRASS = 8, HILL = 9, DARKROCK = 10, LIGHTROCK = 11, GOLD = 12, STEEL = 13, BRONZE = 14, GLASS = 15,
            COURSED = 16, ASHLAR = 17, CRACK = 18, SOIL = 19, SAND = 20;

    public final String area;
    private final Map<Long, short[]> cols = new HashMap<>();   // y0, y1, class, repeated
    private final Map<String, int[]> points = new LinkedHashMap<>();   // x, y, z, facing
    public final int x0, z0, x1, z1, y0, y1;

    private SR2AreaModel(String area, InputStream raw) throws IOException {
        this.area = area;
        var d = new DataInputStream(new BufferedInputStream(new GZIPInputStream(raw)));
        if (d.readInt() != 0x53524131) throw new IllegalStateException("not an SR2 area model: " + area);
        int ax0 = Integer.MAX_VALUE, az0 = Integer.MAX_VALUE, ay0 = Integer.MAX_VALUE, ax1 = Integer.MIN_VALUE, az1 = Integer.MIN_VALUE, ay1 = Integer.MIN_VALUE;
        for (int n = d.readInt(); n > 0; n--) {
            int x = d.readShort(), z = d.readShort(), k = d.readUnsignedByte();
            short[] sp = new short[k * 3];
            for (int i = 0; i < k; i++) {
                sp[3 * i] = d.readShort();
                sp[3 * i + 1] = d.readShort();
                sp[3 * i + 2] = d.readByte();
                ay0 = Math.min(ay0, sp[3 * i]);
                ay1 = Math.max(ay1, sp[3 * i + 1]);
            }
            cols.put(key(x, z), sp);
            ax0 = Math.min(ax0, x); ax1 = Math.max(ax1, x); az0 = Math.min(az0, z); az1 = Math.max(az1, z);
        }
        for (int n = d.readInt(); n > 0; n--) {
            String name = d.readUTF();
            points.put(name, new int[]{d.readShort(), d.readShort(), d.readShort(), d.readByte()});
        }
        x0 = ax0; z0 = az0; y0 = ay0; x1 = ax1; z1 = az1; y1 = ay1;
    }

    /** The model of {@code area} (sky, water, lava, dream, terrarium, core) from data/mcslime/labyrinth/sr2_<area>_model.bin.gz. */
    public static SR2AreaModel load(String area) {
        String path = "/data/mcslime/labyrinth/sr2_" + area + "_model.bin.gz";
        try (InputStream in = SR2AreaModel.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("missing " + path);
            return new SR2AreaModel(area, in);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static long key(int x, int z) { return ((long) x << 32) ^ (z & 0xffffffffL); }

    /** The class at (x, y, z), 0 for air. */
    public int classAt(int x, int y, int z) {
        short[] sp = cols.get(key(x, z));
        if (sp == null) return 0;
        for (int i = 0; i < sp.length; i += 3) if (y >= sp[i] && y <= sp[i + 1]) return sp[i + 2];
        return 0;
    }

    /** The highest solid block of the column at or under {@code y}, MIN_VALUE when there is none. */
    public int topAtOrUnder(int x, int z, int y) {
        short[] sp = cols.get(key(x, z));
        if (sp == null) return Integer.MIN_VALUE;
        int best = Integer.MIN_VALUE;
        for (int i = 0; i < sp.length; i += 3) if (sp[i] <= y) best = Math.max(best, Math.min(y, sp[i + 1]));
        return best;
    }

    public int columns() { return cols.size(); }

    /** One span of a column: blocks y0..y1 of one class. */
    @FunctionalInterface
    public interface SpanVisitor { void span(int x, int z, int y0, int y1, int cls); }

    public void forEachSpan(SpanVisitor v) {
        for (var e : cols.entrySet()) {
            int x = (int) (e.getKey() >> 32), z = e.getKey().intValue();
            short[] sp = e.getValue();
            for (int i = 0; i < sp.length; i += 3) v.span(x, z, sp[i], sp[i + 1], sp[i + 2]);
        }
    }

    /** A point by its exported name (for example "gordotwin#1"); null when the model has none. */
    public int[] point(String name) { return points.get(name); }

    /** Every point whose name starts with {@code prefix}, in the file's order. */
    public List<Map.Entry<String, int[]>> pointsStarting(String prefix) {
        List<Map.Entry<String, int[]>> out = new ArrayList<>();
        for (var e : points.entrySet()) if (e.getKey().startsWith(prefix)) out.add(e);
        return out;
    }

    public Map<String, int[]> points() { return points; }
}
