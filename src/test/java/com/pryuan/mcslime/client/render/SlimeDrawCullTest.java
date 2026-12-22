package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 史萊姆少送頂點之後，看得到的東西不能少：背面、轉到背後的臉。 */
class SlimeDrawCullTest {
    /** 記下每個頂點的 12 個數：位置、顏色（ARGB 位元）、uv、overlay、光、法線。 */
    static final class Rec implements VertexConsumer {
        final List<float[]> v = new ArrayList<>();
        private float[] c;

        @Override public VertexConsumer addVertex(float x, float y, float z) { c = new float[11]; c[0] = x; c[1] = y; c[2] = z; v.add(c); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return setColor(a << 24 | (r & 255) << 16 | (g & 255) << 8 | b & 255); }
        @Override public VertexConsumer setColor(int argb) { c[3] = argb >>> 16; c[4] = argb & 0xFFFF; return this; }
        @Override public VertexConsumer setUv(float u, float w) { c[5] = u; c[6] = w; return this; }
        @Override public VertexConsumer setUv1(int u, int w) { return this; }
        @Override public VertexConsumer setUv2(int u, int w) { c[7] = u * 65536f + w; return this; }
        @Override public VertexConsumer setUv3(float u, float w) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { c[8] = x; c[9] = y; c[10] = z; return this; }
        @Override public VertexConsumer setLineWidth(float w) { return this; }

        float[][] all() { return v.toArray(new float[0][]); }
    }

    private static final SlimeBodyMesh.Params REST = SlimeBodyMesh.Params.REST;
    private static final SlimeBodyMesh.Params SQUASH = new SlimeBodyMesh.Params(0.34f, -0.26f, 1, 2.3f, SlimeBodyMesh.WOB_AMP);

    /** 世界裡一隻史萊姆的 pose：鏡頭在原點，史萊姆在 dist 格外、轉 rot 度，鏡頭比它高 up 格。 */
    private static PoseStack.Pose pose(double dist, double up, float rot) {
        PoseStack ps = new PoseStack();
        ps.translate(0, -up, -dist);
        ps.rotateDegrees(Axis.YP, rot);
        ps.scale(1.25f / 16f, 1.2f / 16f, 1.25f / 16f);
        return ps.last();
    }

    private static SlimeBodyMesh.Frame frame(SlimeBodyMesh.Params p, SlimeBodyMesh.Shape shape) {
        return new SlimeBodyMesh.Frame().compute(p, p, shape);
    }

    /** 直接寫入的網格，送出去的每個數字都要跟逐項寫 VertexConsumer 一樣。 */
    @Test
    void meshSendsTheSameVertices() {
        PoseStack.Pose pose = pose(3, 1, 35);
        SlimeBodyMesh.Frame f = frame(SQUASH, SlimeBodyMesh.Shape.STANDARD);
        SlimeBodyMesh.Base m = SlimeBodyMesh.SHELL;
        Rec a = new Rec(), b = new Rec();
        for (int q = 0; q < m.quadCount() * 4; q++) {
            int i = m.quads[q] * 3;
            a.addVertex(pose, f.spos[i], f.spos[i + 1], f.spos[i + 2]).setColor(1f, 1f, 1f, 1f).setUv(m.uv[q * 2] / 64f, m.uv[q * 2 + 1] / 64f)
             .setOverlay(0).setLight(0xA000F0).setNormal(pose, f.snrm[i], f.snrm[i + 1], f.snrm[i + 2]);
        }
        SlimeBodyMesh.emitShell(pose, b, f, 0xA000F0, 0);
        assertArrayEquals(a.all(), b.all());
    }

    /** 顏色換算跟遊戲的 setColor(float…) 一樣，超出範圍的值也是。 */
    @Test
    void colourPacksLikeTheGame() {
        for (float v = -0.2f; v < 1.3f; v += 0.0071f) {
            Rec r = new Rec();
            r.addVertex(0, 0, 0).setColor(v, 1 - v, v * 0.5f, v * v);
            int c = SlimeBodyMesh.argb(v, 1 - v, v * 0.5f, v * v);
            assertEquals(c >>> 16, r.v.get(0)[3], "" + v);
            assertEquals(c & 0xFFFF, r.v.get(0)[4], "" + v);
        }
    }

    /** 事先算好靜止係數的變形，跟原本的算式逐位元相同。 */
    @Test
    void restDeformIsBitIdentical() {
        SlimeBodyMesh.Rest rest = new SlimeBodyMesh.Rest(SlimeBodyMesh.SHELL.pos);
        for (SlimeBodyMesh.Shape shape : SlimeBodyMesh.Shape.values()) for (int k = 0; k < 40; k++) {
            SlimeBodyMesh.Params p = new SlimeBodyMesh.Params(0.02f * k - 0.1f, 0.03f * (k % 21) - 0.3f, k % 3 * 0.5f, 0.37f * k, SlimeBodyMesh.WOB_AMP);
            float[] a = new float[SlimeBodyMesh.SHELL.pos.length], b = a.clone();
            SlimeBodyMesh.deform(SlimeBodyMesh.SHELL.pos, p, shape, a);
            SlimeBodyMesh.deform(rest, p, shape, b);
            assertArrayEquals(a, b, shape + " " + k);
        }
    }

    /** 封閉零件：只丟背對鏡頭的；物品欄、鏡頭在身體裡、半透明層一個都不丟。 */
    @Test
    void onlyBackFacesOfClosedOpaquePartsAreDropped() {
        SlimeBodyMesh.Frame f = frame(SQUASH, SlimeBodyMesh.Shape.STANDARD);
        for (float rot = 0; rot < 360; rot += 30) {
            PoseStack.Pose pose = pose(3, 1.2, rot);
            Rec full = new Rec(), cut = new Rec();
            SlimeBodyMesh.emitCore(pose, full, f, 0, 0);
            SlimeBodyMesh.Draw.layer(true, false, true, true, () -> SlimeBodyMesh.Draw.closed(1, () -> SlimeBodyMesh.emitCore(pose, cut, f, 0, 0)));
            int front = 0, at = 0;
            for (int q = 0; q < full.v.size(); q += 4) {
                boolean kept = at < cut.v.size() && Arrays.equals(full.v.get(q), cut.v.get(at)) && Arrays.equals(full.v.get(q + 2), cut.v.get(at + 2));
                if (kept) at += 4;
                float[] a = full.v.get(q), b = full.v.get(q + 1), c = full.v.get(q + 2), d = full.v.get(q + 3);
                if (facing(a, b, c) > 0 || facing(c, d, a) > 0) { front++; assertTrue(kept, "front face dropped, rot " + rot); }
            }
            assertEquals(cut.v.size(), at, "nothing new, same order");
            assertTrue(front > 0 && cut.v.size() < full.v.size() * 0.75, "rot " + rot + " sent " + cut.v.size());
        }
        PoseStack.Pose pose = pose(3, 1.2, 40);
        for (boolean[] k : new boolean[][]{{true, false, true}, {true, true, false}, {false, true, true}}) {   // 不透明、世界鏡頭、在外面
            Rec r = new Rec();
            SlimeBodyMesh.Draw.layer(k[0], false, k[1], k[2], () -> SlimeBodyMesh.Draw.closed(1, () -> SlimeBodyMesh.emitCore(pose, r, f, 0, 0)));
            assertEquals(SlimeBodyMesh.CORE.quadCount() * 4, r.v.size(), Arrays.toString(k));
        }
        Rec after = new Rec();
        SlimeBodyMesh.emitCore(pose, after, f, 0, 0);
        assertEquals(SlimeBodyMesh.CORE.quadCount() * 4, after.v.size(), "nothing is dropped outside a layer");
    }

    /** 三角形正面朝向原點時 > 0。 */
    private static float facing(float[] a, float[] b, float[] c) {
        Vector3f n = new Vector3f(b[0] - a[0], b[1] - a[1], b[2] - a[2]).cross(c[0] - a[0], c[1] - a[1], c[2] - a[2]);
        return -(n.x * a[0] + n.y * a[1] + n.z * a[2]);
    }

    /** 被拿掉的臉部貼花，每個角到鏡頭的視線都一定穿過身體；朝著鏡頭時一塊都不拿。 */
    @Test
    void droppedFaceDecalsAreHiddenByTheBody() {
        List<float[]> quads = new ArrayList<>();
        for (SlimeFace.Expr e : SlimeFace.Expr.values()) quads.addAll(SlimeFace.build(e.params, SlimeFace.Palette.HUNTER, false, false, true));
        int dropped = 0;
        for (SlimeBodyMesh.Shape shape : SlimeBodyMesh.Shape.values()) for (SlimeBodyMesh.Params p : new SlimeBodyMesh.Params[]{REST, SQUASH}) {
            SlimeBodyMesh.Frame f = frame(p, shape);
            boolean snout = shape == SlimeBodyMesh.Shape.SABER || shape == SlimeBodyMesh.Shape.HUNTER;
            float lift = shape == SlimeBodyMesh.Shape.SABER ? 1.15f : snout ? 1.0f : 0.25f;   // = SlimeBodyRenderer.faceLift
            SlimeBodyMesh.FaceSurface surf = new SlimeBodyMesh.FaceSurface();
            for (double dist : new double[]{2.5, 12}) for (double up : new double[]{0.4, 2}) for (float rot = 0; rot < 360; rot += 30) {
                PoseStack.Pose pose = pose(dist, up, rot);
                surf.begin(p, shape);
                List<float[]> kept = surf.facing(quads, pose, lift);
                if (rot == 180) assertSame(quads, kept, "face towards the camera, " + shape);
                if (rot == 0 && dist > 10 && shape == SlimeBodyMesh.Shape.STANDARD) assertTrue(kept.size() < quads.size() / 2, "seen from behind, " + shape + " kept " + kept.size());
                Set<float[]> keep = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
                keep.addAll(kept);
                Vector3f eye = new Vector3f();
                new org.joml.Matrix4f(pose.pose()).invert().transformPosition(eye);
                Map<Long, Boolean> seen = new HashMap<>();
                float[] m = new float[3];
                for (float[] q : quads) {
                    if (keep.contains(q)) continue;
                    dropped++;
                    for (int o = 1; o < 25; o += 6) {
                        long key = (long) Math.round(q[o] * 4) << 32 | Math.round(q[o + 1] * 4) & 0xFFFFFFFFL;   // 同一帶只查一次
                        if (seen.put(key, true) != null) continue;
                        SlimeBodyMesh.facePoint(q[o], q[o + 1], shape == SlimeBodyMesh.Shape.SABER ? 0.3f : snout ? 0.5f : lift, p, shape, m);
                        assertTrue(blocked(f, m, eye), shape + " rot " + rot + " dist " + dist + " decal at " + q[o] + "," + q[o + 1]);
                    }
                }
            }
        }
        assertTrue(dropped > 1000);
    }

    private static boolean blocked(SlimeBodyMesh.Frame f, float[] m, Vector3f eye) {
        Vector3f o = new Vector3f(m[0], m[1], m[2]), d = new Vector3f(eye).sub(o);
        int[] q = SlimeBodyMesh.SHELL.quads;
        for (int i = 0; i < q.length; i += 4)
            if (hit(f.spos, o, d, q[i], q[i + 1], q[i + 2]) || hit(f.spos, o, d, q[i + 2], q[i + 3], q[i])) return true;
        return false;
    }

    private static boolean hit(float[] p, Vector3f o, Vector3f d, int a, int b, int c) {
        Vector3f A = new Vector3f(p[a * 3], p[a * 3 + 1], p[a * 3 + 2]);
        Vector3f e1 = new Vector3f(p[b * 3], p[b * 3 + 1], p[b * 3 + 2]).sub(A), e2 = new Vector3f(p[c * 3], p[c * 3 + 1], p[c * 3 + 2]).sub(A);
        Vector3f h = new Vector3f(d).cross(e2);
        float det = e1.dot(h);
        if (Math.abs(det) < 1e-9f) return false;
        Vector3f s = new Vector3f(o).sub(A);
        float u = s.dot(h) / det;
        if (u < 0 || u > 1) return false;
        Vector3f k = s.cross(e1);
        float v = d.dot(k) / det, t = e2.dot(k) / det;
        return v >= 0 && u + v <= 1 && t > 0 && t < 1;
    }
}
