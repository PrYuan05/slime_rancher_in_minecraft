package com.pryuan.mcslime.client.model;

/**
 * The light on a corner of a part without ambient occlusion (rings, trims, round pipes): a thing of many cells takes in each cell only that cell's
 * light, and shows it as steps (user, 2026-12-30: 「光影渲染在你的材質上時會是一塊一塊不是連續的」). Here a corner takes the light between the
 * middles of the eight cells round it, so that two cells agree where they meet. Only the light: ambient occlusion would let the parts' faces that
 * lie on one another flicker.
 */
public final class PartLight {
    /** The light of a cell that is full stone: there is none in it, it does not count. */
    public static final int CLOSED = -1;
    /** How much the part's own cell counts besides: all there is for a corner in the middle of stone. */
    private static final float OWN = 0.02F;

    private PartLight() {}

    /** The place of the cell (dx, dy, dz), each -1..1, in {@code around}. */
    public static int index(int dx, int dy, int dz) {
        return (dx + 1) * 9 + (dy + 1) * 3 + dz + 1;
    }

    /**
     * @param around the light coords of the 27 cells round the part's own, by {@link #index}, or {@link #CLOSED}
     * @param own    the light the game gives the face
     * @param x      where the corner is in the part's cell, 0..1 inside it; so y and z
     */
    public static int at(int[] around, int own, float x, float y, float z) {
        float px = place(x), py = place(y), pz = place(z);
        int x0 = Math.min((int) px, 1), y0 = Math.min((int) py, 1), z0 = Math.min((int) pz, 1);
        float fx = px - x0, fy = py - y0, fz = pz - z0;
        float block = OWN * (own & 0xFF), sky = OWN * (own >> 16 & 0xFF), all = OWN;
        for (int i = 0; i < 8; i++) {
            int cx = i & 1, cy = i >> 1 & 1, cz = i >> 2;
            int light = around[(x0 + cx) * 9 + (y0 + cy) * 3 + z0 + cz];
            if (light == CLOSED) continue;
            float w = (cx == 0 ? 1 - fx : fx) * (cy == 0 ? 1 - fy : fy) * (cz == 0 ? 1 - fz : fz);
            block += w * (light & 0xFF);
            sky += w * (light >> 16 & 0xFF);
            all += w;
        }
        return Math.round(block / all) | Math.round(sky / all) << 16;
    }

    /** Counted in cells from the middle of the first of the three. */
    private static float place(float v) {
        return Math.clamp(v + 0.5F, 0.0F, 2.0F);
    }
}
