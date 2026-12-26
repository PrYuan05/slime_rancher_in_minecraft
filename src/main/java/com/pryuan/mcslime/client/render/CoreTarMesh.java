package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.function.Predicate;
import net.minecraft.util.Mth;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * Round lumps of tar, for the growths of the last battle: each is a cube of cells blown up to a ball, its skin laid at so many texels a block, over
 * the cube's six sides or in one piece. In blocks, the front to the south.
 */
final class CoreTarMesh {
    /** A cube's sides as one looks at each from outside: outwards, to the right, down. */
    private static final int[][][] SIDES = {{{0, 0, 1}, {1, 0, 0}, {0, -1, 0}}, {{0, 0, -1}, {-1, 0, 0}, {0, -1, 0}}, {{1, 0, 0}, {0, 0, -1}, {0, -1, 0}},
            {{-1, 0, 0}, {0, 0, 1}, {0, -1, 0}}, {{0, 1, 0}, {1, 0, 0}, {0, 0, 1}}, {{0, -1, 0}, {1, 0, 0}, {0, 0, -1}}};

    /** A lump: its middle, half its size, and into how many cells each side of its cube is cut. */
    record Lump(float x, float y, float z, float wide, float high, float deep, int cells) {}

    /** How its skin is laid: texels a block, and the picture's size. */
    record Skin(float density, int width, int height) {}

    /** A skin laid in one piece: from this direction (length 1) to all sides, there with the picture's place {@code u} (0 to 1 across, half way down). */
    record Laid(Vector3f from, float u) {}

    private final FloatArrayList at = new FloatArrayList(), normal = new FloatArrayList(), uv = new FloatArrayList();
    private final IntArrayList lump = new IntArrayList(), quads = new IntArrayList();
    private int lumps;

    /** The direction from the middle to a point of side {@code k}: down 0 to 1 and across 0 to 1. */
    static float[] direction(int k, double down, double across) {
        double u = Math.tan((2 * across - 1) * Math.PI / 4), v = Math.tan((2 * down - 1) * Math.PI / 4), l = Math.sqrt(1 + u * u + v * v);
        int[][] s = SIDES[k];
        float[] d = new float[3];
        for (int i = 0; i < 3; i++) d[i] = (float) ((s[0][i] + u * s[1][i] + v * s[2][i]) / l);
        return d;
    }

    /** One more lump, its skin over the cube's sides, without the cells whose four corners {@code hidden} says are out of sight. */
    CoreTarMesh add(Lump b, Skin skin, Predicate<float[]> hidden) { return add(b, skin, null, hidden); }

    /**
     * One more lump, without the cells whose four corners {@code hidden} says are out of sight.
     * @param laid lays its skin in one piece: streaks go on from cell to cell, and the picture's edges meet on the far side. Null: over the cube's sides,
     *             each from another place of the picture.
     */
    CoreTarMesh add(Lump b, Skin skin, @Nullable Laid laid, Predicate<float[]> hidden) {
        int n = b.cells;
        int texels = Math.max(n, Math.round((b.wide + b.high + b.deep) / 3 * (float) Math.PI / 2 * skin.density / n) * n), cell = texels / n;
        for (int k = 0; k < 6; k++) {
            int first = at.size() / 3;
            for (int i = 0; i <= n; i++) for (int j = 0; j <= n; j++) {
                float[] d = direction(k, (double) i / n, (double) j / n);
                at.add(b.x + d[0] * b.wide);
                at.add(b.y + d[1] * b.high);
                at.add(b.z + d[2] * b.deep);
                float nx = d[0] / b.wide, ny = d[1] / b.high, nz = d[2] / b.deep, l = Mth.sqrt(nx * nx + ny * ny + nz * nz);
                normal.add(nx / l);
                normal.add(ny / l);
                normal.add(nz / l);
                lump.add(lumps);
            }
            float u = 13 * k + 29 * lumps, v = 0.3F * skin.height + 7 * k;      // each side and each lump from another place of the picture, away from its poles
            for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
                int a = first + i * (n + 1) + j;
                int[] q = {a, a + n + 1, a + n + 2, a + 1};
                boolean out = true;
                for (int c : q) out &= hidden.test(new float[]{at.getFloat(c * 3), at.getFloat(c * 3 + 1), at.getFloat(c * 3 + 2)});
                if (out) continue;
                float u0 = (u + j * cell) / skin.width, v0 = (v + i * cell) / skin.height, u1 = u0 + (float) cell / skin.width, v1 = v0 + (float) cell / skin.height;
                float[] t = {u0, v0, u0, v1, u1, v1, u1, v0};
                if (laid != null) for (int c = 0; c < 4; c++) place(b, skin, laid, direction(k, (double) (i + (c == 1 || c == 2 ? 1 : 0)) / n, (double) (j + c / 2) / n), t, c * 2);
                for (int c = 0; c < 4; c++) {
                    quads.add(q[c]);
                    uv.add(t[c * 2]);
                    uv.add(t[c * 2 + 1]);
                }
            }
        }
        lumps++;
        return this;
    }

    /** Where the picture is at the direction {@code d}: as far from its middle as the way over the lump is long, each lump's turned another way. */
    private void place(Lump b, Skin skin, Laid laid, float[] d, float[] to, int at) {
        Vector3f f = laid.from, side = new Vector3f(d).sub(new Vector3f(f).mul(f.dot(d[0], d[1], d[2])));
        double turn = Math.atan2(side.length(), f.dot(d[0], d[1], d[2])), way = 0;
        if (side.length() > 1.0E-5F) side.normalize();
        Vector3f size = new Vector3f(b.wide, b.high, b.deep), last = new Vector3f(f).mul(size), next = new Vector3f();
        for (int k = 1; k <= 12; k++) {
            double a = turn * k / 12;
            next.set(f).mul((float) Math.cos(a)).fma((float) Math.sin(a), side).mul(size);
            way += next.distance(last);
            last.set(next);
        }
        Vector3f right = (Math.abs(f.y) > 0.8F ? new Vector3f(1, 0, 0) : new Vector3f(0, 1, 0)).cross(f).normalize(), down = new Vector3f(f).cross(right);
        double turned = Math.atan2(side.dot(down), side.dot(right)) + 1.9 * lumps;
        to[at] = (float) (laid.u + way * skin.density * Math.cos(turned) / skin.width);
        to[at + 1] = (float) (0.5 + way * skin.density * Math.sin(turned) / skin.height);      // from the picture's middle, away from its poles
    }

    int faces() { return quads.size() / 4; }

    /** The corner {@code c} of quad {@code q}. */
    float[] corner(int q, int c) {
        int i = quads.getInt(q * 4 + c) * 3;
        return new float[]{at.getFloat(i), at.getFloat(i + 1), at.getFloat(i + 2)};
    }

    /** Where the picture is at the corner {@code c} of quad {@code q}. */
    float[] picture(int q, int c) { return new float[]{uv.getFloat((q * 4 + c) * 2), uv.getFloat((q * 4 + c) * 2 + 1)}; }

    /**
     * Draws it. Each lump swells and sinks a little by itself as {@code t} (seconds) goes on.
     * @param glows as bright on every side, for tar that shines of its own
     */
    void emit(PoseStack.Pose pose, VertexConsumer vc, float t, int light, int overlay, int argb, boolean glows) {
        int points = lump.size();
        float[] p = new float[points * 3], n = new float[points * 3];
        Vector3f to = new Vector3f();
        for (int k = 0, i = 0; k < points; k++, i += 3) {
            float swell = 0.028F * Mth.sin(t * 1.3 + lump.getInt(k) * 2.4), nx = normal.getFloat(i), ny = normal.getFloat(i + 1), nz = normal.getFloat(i + 2);
            pose.pose().transformPosition(at.getFloat(i) + nx * swell, at.getFloat(i + 1) + ny * swell, at.getFloat(i + 2) + nz * swell, to);
            p[i] = to.x;
            p[i + 1] = to.y;
            p[i + 2] = to.z;
            if (glows) pose.transformNormal(0, 1, 0, to);
            else pose.transformNormal(nx, ny, nz, to);
            n[i] = to.x;
            n[i + 1] = to.y;
            n[i + 2] = to.z;
        }
        for (int c = 0; c < quads.size(); c++) {
            int i = quads.getInt(c) * 3;
            vc.addVertex(p[i], p[i + 1], p[i + 2], argb, uv.getFloat(c * 2), uv.getFloat(c * 2 + 1), overlay, light, n[i], n[i + 1], n[i + 2]);
        }
    }
}
