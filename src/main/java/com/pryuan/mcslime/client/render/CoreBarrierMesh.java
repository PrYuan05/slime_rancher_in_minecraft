package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

/**
 * The barrier of Tarr round the core (SR2's CoreTarrShield at 70 %): one skin, 26 blocks across, that swells and sinks in lobes; red, it is full of
 * points. In blocks from its middle. The same shape every time; only how far it heaves goes with the time.
 */
final class CoreBarrierMesh {
    static final float RADIUS = 12.9F;
    /** Lower than this lies the hall's floor. */
    static final float FLOOR = -12.5F;
    /** Nothing of it is farther out than this. */
    static final float REACH = 21;
    private static final int CELLS = 15, PICTURE = 256;

    /** By point: its direction, how much it stands out by the lobes and by the points, and when it heaves. */
    private static final float[] WAY, LOBE, POINT, WHEN;
    private static final int[] QUADS;
    private static final float[] UV;

    static {
        FloatArrayList way = new FloatArrayList(), uv = new FloatArrayList();
        IntArrayList quads = new IntArrayList();
        Map<Long, Integer> known = new HashMap<>();              // the sides' edges share their points, so that the light runs on over them
        float cell = Math.round(RADIUS * Math.PI / 2 * 16 / CELLS) / (float) PICTURE;
        for (int k = 0; k < 6; k++) {
            int[][] point = new int[CELLS + 1][CELLS + 1];
            for (int i = 0; i <= CELLS; i++) for (int j = 0; j <= CELLS; j++) {
                float[] d = CoreTarMesh.direction(k, (double) i / CELLS, (double) j / CELLS);
                long key = 0;
                for (float v : d) key = key * 4001 + Math.round(v * 2000) + 2000;
                Integer at = known.get(key);
                if (at == null) {
                    known.put(key, at = way.size() / 3);
                    for (float v : d) way.add(v);
                }
                point[i][j] = at;
            }
            float u = 13F * k / PICTURE, v = 7F * k / PICTURE;
            for (int i = 0; i < CELLS; i++) for (int j = 0; j < CELLS; j++) {
                int[] q = {point[i][j], point[i + 1][j], point[i + 1][j + 1], point[i][j + 1]};
                float[] t = {u + j * cell, v + i * cell, u + j * cell, v + (i + 1) * cell, u + (j + 1) * cell, v + (i + 1) * cell, u + (j + 1) * cell, v + i * cell};
                for (int c = 0; c < 4; c++) {
                    quads.add(q[c]);
                    uv.add(t[c * 2]);
                    uv.add(t[c * 2 + 1]);
                }
            }
        }
        WAY = way.toFloatArray();
        int n = WAY.length / 3;
        LOBE = new float[n];
        POINT = new float[n];
        WHEN = new float[n];
        for (int k = 0; k < n; k++) {
            float x = WAY[k * 3], y = WAY[k * 3 + 1], z = WAY[k * 3 + 2];
            LOBE[k] = noise(x, y, z, 1.75F, 6) + 0.35F * noise(x, y, z, 3.3F, 12);
            POINT[k] = noise(x, y, z, 4.7F, 8);
            WHEN[k] = 4 * noise(x, y, z, 1.2F, 21);
        }
        // what would lie under the floor, however it heaves, is left out
        IntArrayList shown = new IntArrayList();
        FloatArrayList texture = new FloatArrayList();
        for (int q = 0; q < quads.size(); q += 4) {
            float high = -99;
            for (int c = 0; c < 4; c++) {
                int k = quads.getInt(q + c);
                high = Math.max(high, WAY[k * 3 + 1] * RADIUS * (1 + Math.min(out(k, 0, 0, 0), out(k, 1, 0, 0)) - 0.03F));
            }
            if (high < FLOOR) continue;
            for (int c = 0; c < 4; c++) shown.add(quads.getInt(q + c));
            for (int c = 0; c < 8; c++) texture.add(uv.getFloat(q * 2 + c));
        }
        QUADS = shown.toIntArray();
        UV = texture.toFloatArray();
    }

    /** Smooth noise from -1 to 1. */
    static float noise(double x, double y, double z, double f, int seed) {
        double[] q = {x * f + 37.7 * seed + 100, y * f + 37.7 * seed + 100, z * f + 37.7 * seed + 100}, t = new double[3];
        long[] at = new long[3];
        for (int i = 0; i < 3; i++) {
            at[i] = (long) Math.floor(q[i]);
            double r = q[i] - at[i];
            t[i] = r * r * (3 - 2 * r);
        }
        double s = 0;
        for (int c = 0; c < 8; c++) {
            int a = c >> 2 & 1, b = c >> 1 & 1, d = c & 1;
            long h = (at[0] + a) * 73856093L ^ (at[1] + b) * 19349663L ^ (at[2] + d) * 83492791L;
            h = (h ^ h >> 13) * 1274126177L;
            s += (((h ^ h >> 16) & 0xffff) / 32767.5 - 1) * (a == 1 ? t[0] : 1 - t[0]) * (b == 1 ? t[1] : 1 - t[1]) * (d == 1 ? t[2] : 1 - t[2]);
        }
        return (float) s;
    }

    /** How much farther out than {@link #RADIUS} point k is, as a part of it: {@code red} 0 to 1, {@code heave} how strongly it moves. */
    private static float out(int k, float red, float t, float heave) {
        float lobe = LOBE[k] + 0.13F * heave * Mth.sin(t * 0.7 + WHEN[k]);
        float point = Math.max(0, POINT[k] - 0.16F) * (1 + 0.14F * heave * Mth.sin(t * 2.6 + WHEN[k] * 3));
        return -0.07F + 0.19F * lobe + Mth.lerp(red, 0.07F * POINT[k], 0.46F * point);
    }

    private final float[] at = new float[WAY.length], normal = new float[WAY.length];

    /**
     * The skin at one moment.
     * @param red 0 black to 1 red, with its points out
     * @param grown 0 to 1: it comes out of the core
     */
    CoreBarrierMesh compute(float red, float grown, float t) {
        for (int k = 0, i = 0; k < LOBE.length; k++, i += 3) {
            float r = RADIUS * grown * (1 + out(k, red, t, 1)), y = WAY[i + 1], wide = y < 0 ? r / Mth.sqrt(1 - 0.6F * y * y) : r;     // below it goes down more steeply than a ball
            at[i] = WAY[i] * wide;
            at[i + 1] = y * r;
            at[i + 2] = WAY[i + 2] * wide;
        }
        SlimeBodyMesh.normals(at, QUADS, normal);
        return this;
    }

    static int faces() { return QUADS.length / 4; }

    float[] at() { return at; }

    static int[] quads() { return QUADS; }

    /** It is so large that no light of the world would suit all of it: it has its own. {@code glows}: as bright on every side. */
    void emit(PoseStack.Pose pose, VertexConsumer vc, boolean glows) {
        int n = LOBE.length;
        float[] p = new float[n * 3], q = new float[n * 3];
        Vector3f to = new Vector3f();
        for (int i = 0; i < n * 3; i += 3) {
            pose.pose().transformPosition(at[i], at[i + 1], at[i + 2], to);
            p[i] = to.x;
            p[i + 1] = to.y;
            p[i + 2] = to.z;
            if (glows) pose.transformNormal(0, 1, 0, to);
            else pose.transformNormal(normal[i], normal[i + 1], normal[i + 2], to);
            q[i] = to.x;
            q[i + 1] = to.y;
            q[i + 2] = to.z;
        }
        for (int c = 0; c < QUADS.length; c++) {
            int i = QUADS[c] * 3;
            vc.addVertex(p[i], p[i + 1], p[i + 2], 0xFFFFFFFF, UV[c * 2], UV[c * 2 + 1], OverlayTexture.NO_OVERLAY, LightCoordsUtil.FULL_BRIGHT, q[i], q[i + 1], q[i + 2]);
        }
    }
}
