package com.pryuan.mcslime.mechanic.rising;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.zip.GZIPInputStream;

/**
 * The sea of clouds over the long road to the Prisma Core ({@code scripts/sr2/core_road_clouds.py}). One part of it goes {@link #DROP} blocks down once
 * the rainbow ball is pressed, and the road that lay under it comes into sight; the rest stays, as banks on both sides of the road and as the floor
 * between them. Only ruins stand out of it before (user 2027-01-01; SR2's CloudsMover). Heights are in the buildings' own coordinates, 0 is none.
 */
public final class CloudSea {
    public static final CloudSea CORE_ROAD = read("/data/mcslime/labyrinth/core_road_clouds.bin");

    /** How far the moving part goes down, how long after the switch it starts to, and when it is there. As the user's recording of 2026-12-20 has it (seg_008). */
    public static final double DROP = 57.75D;
    public static final int WAITS = 20, TICKS = 210;
    /** Where its edges end: under the clouds that lie below the whole labyrinth. */
    public static final float UNDER = 27.0F;
    private static final float HEIGHT = 1 / 32.0F;

    /** Blocks from one height to the next, how many there are in x and z, and where the first cell's low corner is. */
    public final int step, wide, deep, lowX, lowZ;
    private final short[] still, moving;
    private final byte[] stillLight, movingLight;

    private CloudSea(DataInputStream in) throws IOException {
        step = in.readShort();
        wide = in.readShort();
        deep = in.readShort();
        lowX = in.readShort();
        lowZ = in.readShort();
        still = shorts(in);
        moving = shorts(in);
        stillLight = in.readNBytes(wide * deep);
        movingLight = in.readNBytes(wide * deep);
    }

    private short[] shorts(DataInputStream in) throws IOException {
        short[] out = new short[wide * deep];
        for (int i = 0; i < out.length; i++) out[i] = in.readShort();
        return out;
    }

    private static CloudSea read(String path) {
        try (InputStream in = CloudSea.class.getResourceAsStream(path)) {
            if (in == null) throw new IllegalStateException("no " + path);
            return new CloudSea(new DataInputStream(new GZIPInputStream(in)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** How far the moving part has gone down so many ticks after the switch was pressed. */
    public static double gone(double ticks) {
        double t = Math.clamp((ticks - WAITS) / (TICKS - WAITS), 0.0D, 1.0D);
        return t * t * (3.0D - 2.0D * t) * DROP;
    }

    private boolean has(int i, int k) { return i >= 0 && k >= 0 && i < wide && k < deep; }

    /** The top of what stays, and of what goes while it is still up, in this cell. */
    public float still(int i, int k) { return has(i, k) ? still[i * deep + k] * HEIGHT : 0; }

    public float moving(int i, int k) { return has(i, k) ? moving[i * deep + k] * HEIGHT : 0; }

    /** The top of the clouds in this cell with the moving part so far down. */
    public float top(int i, int k, float gone) {
        float m = moving(i, k);
        return Math.max(still(i, k), m > 0 ? m - gone : 0);
    }

    /** How bright that place is, 0 to 1. */
    public float light(int i, int k, float gone) {
        if (!has(i, k)) return 0.5F;
        float m = moving(i, k);
        return ((m > 0 && m - gone > still(i, k) ? movingLight : stillLight)[i * deep + k] & 255) / 255.0F;
    }

    public int cellX(double x) { return (int) Math.floor((x - lowX) / step); }

    public int cellZ(double z) { return (int) Math.floor((z - lowZ) / step); }

    public double top(double x, double z, double gone) { return top(cellX(x), cellZ(z), (float) gone); }

    /** Whether this place is so deep in the moving part, while it is up, that one is lost there. Its edges, which lie round other buildings, do not count. */
    public boolean swallows(double x, double y, double z) {
        float m = moving(cellX(x), cellZ(z));
        return m > UNDER + 40 && m > still(cellX(x), cellZ(z)) && y < m - 4;
    }
}
