package com.pryuan.mcslime.world.labyrinth;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.zip.GZIPInputStream;

/**
 * Which zone a place of the labyrinth belongs to. The rebuilt zones lie over and under one another (the Terrarium's garden over the Sky's
 * long road, the Dream Land's bridges over the Waterworks' court), so a zone is no longer a piece of the ground ({@link LabyrinthZone#at}) but
 * the space round its buildings: every 4 x 4 x 4 blocks belong to the zone of the nearest building, up to 24 blocks away, and the open air
 * beyond to the Impossible Sky. The grid comes from {@code scripts/sr2/labyrinth_map.py}, which works it out from the buildings of {@link LabyrinthMap}.
 */
public final class LabyrinthZones {
    private static final String FILE = "/data/mcslime/labyrinth/zones.bin";
    private static final LabyrinthZone[] ZONES = LabyrinthZone.values();
    /** The numbers in the file after the zones' own: the Dream Land's north (the garden wing) and west (the lighthouse, the maze). */
    private static final int DREAM_NORTH = 6, DREAM_WEST = 7;
    /** How far a zone's colours reach into the next one. */
    public static final int FADE = 16;
    /** The colours are worked out for cells of 8 blocks and eased between their middles. */
    private static final int STEP = 8;

    private static volatile LabyrinthZones instance;

    private final int x0, y0, z0, wide, high, deep;   // in cells of 4 blocks
    private final byte[] cells;                       // y, z, x
    private volatile byte[][] near;                   // per zone, per cell of 8 blocks: 255 in the zone, 0 from FADE blocks on

    private LabyrinthZones(DataInputStream in) throws IOException {
        x0 = in.readInt();
        y0 = in.readInt();
        z0 = in.readInt();
        wide = in.readInt();
        high = in.readInt();
        deep = in.readInt();
        cells = in.readNBytes(wide * high * deep);
        if (cells.length != wide * high * deep) throw new IOException(FILE + " is cut short");
    }

    public static LabyrinthZones get() {
        LabyrinthZones z = instance;
        if (z == null) {
            synchronized (LabyrinthZones.class) {
                if (instance == null) {
                    try (InputStream in = LabyrinthZones.class.getResourceAsStream(FILE)) {
                        if (in == null) throw new IllegalStateException("no " + FILE);
                        instance = new LabyrinthZones(new DataInputStream(new GZIPInputStream(in, 1 << 16)));
                    } catch (IOException e) {
                        throw new IllegalStateException(FILE, e);
                    }
                }
                z = instance;
            }
        }
        return z;
    }

    private int cell(int qx, int qy, int qz) {
        int x = qx - x0, y = Math.clamp(qy - y0, 0, high - 1), z = qz - z0;
        return x < 0 || x >= wide || z < 0 || z >= deep ? 0 : cells[x + wide * (z + deep * y)];
    }

    private static LabyrinthZone zone(int cell) {
        return cell >= DREAM_NORTH ? LabyrinthZone.DREAM : ZONES[cell];
    }

    /** The zone of the 4 x 4 x 4 blocks with these quart coordinates, the cells biomes come in. */
    public static LabyrinthZone atQuart(int qx, int qy, int qz) {
        return zone(get().cell(qx, qy, qz));
    }

    public static LabyrinthZone at(int x, int y, int z) {
        return atQuart(x >> 2, y >> 2, z >> 2);
    }

    /** The part of the Dream Land a place is in; {@link LabyrinthZone.Subzone#NONE} elsewhere. */
    public static LabyrinthZone.Subzone subzoneAt(int x, int y, int z) {
        int c = get().cell(x >> 2, y >> 2, z >> 2);
        if (zone(c) != LabyrinthZone.DREAM) return LabyrinthZone.Subzone.NONE;
        return c == DREAM_NORTH ? LabyrinthZone.Subzone.DREAM_NORTH : c == DREAM_WEST ? LabyrinthZone.Subzone.DREAM_WEST : LabyrinthZone.Subzone.DREAM_CENTRAL;
    }

    // ------------------------------------------------------------------ the blend of the zones' colours

    /** Each zone's share of the colours at a place, one all together, by {@link LabyrinthZone#ordinal()}. Walking from one zone into the next they change over within {@link #FADE} blocks. */
    public static float[] weights(double x, double y, double z) {
        LabyrinthZones g = get();
        byte[][] near = g.near();
        int w = g.wide / 2, h = g.high / 2, d = g.deep / 2;
        double fx = x / STEP - g.x0 / 2.0 - 0.5, fy = Math.clamp(y / STEP - g.y0 / 2.0 - 0.5, 0, h - 1), fz = z / STEP - g.z0 / 2.0 - 0.5;
        int ix = (int) Math.floor(fx), iy = Math.min((int) Math.floor(fy), h - 2), iz = (int) Math.floor(fz);
        float[] out = new float[ZONES.length];
        float total = 0;
        for (int dy = 0; dy < 2; dy++) for (int dz = 0; dz < 2; dz++) for (int dx = 0; dx < 2; dx++) {
            float part = (float) ((dx == 0 ? 1 - (fx - ix) : fx - ix) * (dy == 0 ? 1 - (fy - iy) : fy - iy) * (dz == 0 ? 1 - (fz - iz) : fz - iz));
            if (part <= 0) continue;
            int cx = ix + dx, cz = iz + dz;
            if (cx < 0 || cx >= w || cz < 0 || cz >= d) {
                out[LabyrinthZone.SKY.ordinal()] += part;
                total += part;
                continue;
            }
            int c = cx + w * (cz + d * (iy + dy));
            for (int i = 0; i < out.length; i++) {
                float n = (near[i][c] & 255) / 255F;
                if (n <= 0) continue;
                n *= n * part;
                out[i] += n;
                total += n;
            }
        }
        if (total <= 0) {
            out[LabyrinthZone.SKY.ordinal()] = 1;
            return out;
        }
        for (int i = 0; i < out.length; i++) out[i] /= total;
        return out;
    }

    private byte[][] near() {
        byte[][] n = near;
        if (n == null) {
            synchronized (this) {
                if (near == null) near = howNear();
                n = near;
            }
        }
        return n;
    }

    /** How near each zone is to every cell of 8 blocks: its distance by steps of a cell (straight 1, over an edge 1.4, over a corner 1.7), there and back once over the grid. */
    private byte[][] howNear() {
        int w = wide / 2, h = high / 2, d = deep / 2;
        byte[][] out = new byte[ZONES.length][w * h * d];
        float[] far = new float[w * h * d];
        for (LabyrinthZone zone : ZONES) {
            Arrays.fill(far, 99);
            for (int y = 0; y < h; y++) for (int z = 0; z < d; z++) for (int x = 0; x < w; x++) {
                int same = 0;
                for (int k = 0; k < 8; k++) if (zone(cells[2 * x + (k & 1) + wide * (2 * z + (k >> 1 & 1) + deep * (2 * y + (k >> 2)))]) == zone) same++;
                if (same >= 4) far[x + w * (z + d * y)] = 0;
            }
            for (int way = 1; way >= -1; way -= 2) for (int i = 0; i < far.length; i++) {
                int c = way > 0 ? i : far.length - 1 - i, x = c % w, z = c / w % d, y = c / w / d;
                float best = far[c];
                if (best == 0) continue;
                for (int dy = -1; dy <= 0; dy++) for (int dz = -1; dz <= 1; dz++) for (int dx = -1; dx <= 1; dx++) {
                    if (dy == 0 && (dz > 0 || dz == 0 && dx >= 0)) continue;   // only the ones gone over before
                    int ax = x + way * dx, ay = y + way * dy, az = z + way * dz;
                    if (ax < 0 || ax >= w || ay < 0 || ay >= h || az < 0 || az >= d) continue;
                    int s = Math.abs(dx) + Math.abs(dy) + Math.abs(dz);
                    best = Math.min(best, far[ax + w * (az + d * ay)] + (s == 1 ? 1 : s == 2 ? 1.414F : 1.732F));
                }
                far[c] = best;
            }
            byte[] to = out[zone.ordinal()];
            for (int c = 0; c < far.length; c++) to[c] = (byte) Math.round(255 * Math.max(0, 1 - far[c] * STEP / FADE));
        }
        return out;
    }

    /** The zones' fog and sky colour at a place, by {@link #weights}; the Prisma Core's drifts with {@code phase01}. */
    public static float[] fogRgbAt(double x, double y, double z, float phase01) {
        float[] w = weights(x, y, z), sum = new float[3];
        for (LabyrinthZone zone : ZONES) {
            float k = w[zone.ordinal()];
            if (k <= 0) continue;
            float[] c = zone == LabyrinthZone.CORE ? LabyrinthZone.coreRainbow(phase01) : zone.fogRgbF();
            for (int i = 0; i < 3; i++) sum[i] += c[i] * k;
        }
        return sum;
    }
}
