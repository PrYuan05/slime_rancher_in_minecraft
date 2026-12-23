package com.pryuan.mcslime.client.render;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 野化表情（照 SR2 的 face_default_feral／face_hunter_feral）。 */
class FeralFaceTest {
    private static List<float[]> face(SlimeFace.Palette pal, boolean lod, boolean hunter) {
        return SlimeFace.build(SlimeFace.Expr.FERAL.params, pal, lod, false, hunter, false, hunter || SlimeFace.hasCatEars(pal), hunter);
    }

    private static float area(float[] q) {
        float a = 0f;
        for (int v = 0; v < 4; v++) {
            int i = 1 + v * 6, j = 1 + ((v + 1) % 4) * 6;
            a += q[i] * q[j + 1] - q[j] * q[i + 1];
        }
        return a;
    }

    /** 遊戲依四邊形的繞向挑亮面或暗面：左右眼的光圈繞向要一樣，不然一隻白、一隻灰。 */
    @Test
    void bothFeralEyesFaceTheLight() {
        for (boolean hunter : new boolean[]{false, true}) for (boolean lod : new boolean[]{false, true}) {
            int left = 0, right = 0;
            for (float[] q : face(SlimeFace.Palette.PINK, lod, hunter)) {
                if (q[0] < SlimeFace.L_RING0 || q[0] > SlimeFace.L_RING4) continue;
                assertTrue(area(q) >= 0f, "ring quad wound the wrong way (hunter=" + hunter + ", lod=" + lod + ")");
                if (q[1] < 0) left++; else right++;
            }
            assertTrue(left > 0 && left == right, "rings: left " + left + ", right " + right);
        }
    }

    /** SR2：光圈不跟身體顏色換，每一種都是同一組紅白。 */
    @Test
    void ringsKeepTheSameColoursOnEverySpecies() {
        for (SlimeFace.Palette pal : new SlimeFace.Palette[]{SlimeFace.Palette.ROCK, SlimeFace.Palette.TABBY, SlimeFace.Palette.HUNTER})
            for (int c = 0; c < SlimeFace.Palette.PINK_FERAL_HEX.length; c++)
                assertArrayEquals(SlimeFace.Palette.PINK.get(c), pal.get(c), 0f);
    }

    /** 獵手（和獵手 Largo）用自己的野化臉，但只在野化時。 */
    @Test
    void huntersHaveTheirOwnFeralFaceOnly() {
        assertFalse(same(face(SlimeFace.Palette.PINK, false, true), SlimeFace.build(SlimeFace.Expr.FERAL.params,
                SlimeFace.Palette.PINK, false, false, true, false, true, false)), "a Hunter Largo should not wear the default feral face");
        for (SlimeFace.Expr e : SlimeFace.Expr.values()) {
            if (e == SlimeFace.Expr.FERAL) continue;
            assertTrue(same(SlimeFace.build(e.params, SlimeFace.Palette.PINK, false, false, true, false, true, true),
                    SlimeFace.build(e.params, SlimeFace.Palette.PINK, false, false, true, false, true, false)), e + " changed");
        }
    }

    /** 同一層的兩塊顏色疊在一起會搶深度（雜點、閃動）：野化和變化途中，同一層疊到的地方誰在上面看起來都要一樣。 */
    @Test
    void noTwoPiecesOfOneLayerFight() {
        StringBuilder bad = new StringBuilder();
        for (SlimeFace.Palette pal : new SlimeFace.Palette[]{SlimeFace.Palette.PINK, SlimeFace.Palette.TABBY, SlimeFace.Palette.QUANTUM, SlimeFace.Palette.HUNTER})
            for (boolean hunter : new boolean[]{false, true}) for (SlimeFace.Expr from : new SlimeFace.Expr[]{SlimeFace.Expr.FERAL, SlimeFace.Expr.NEUTRAL, SlimeFace.Expr.SURPRISED, SlimeFace.Expr.HAPPY})
                for (float mix = from == SlimeFace.Expr.FERAL ? 1f : 0.3f; mix <= 1f; mix += 0.2f) {
                    List<float[]> quads = SlimeFace.build(blend(from, mix), pal, false, false, SlimeFace.hasCatEars(pal) || hunter, false, SlimeFace.hasCatEars(pal) || hunter, hunter);
                    int hits = 0;
                    for (float x = -3.5f; x <= 3.5f; x += 0.05f) for (float y = -0.8f; y <= 2.6f; y += 0.05f) {
                        float[][] under = new float[SlimeFace.L_GLINT + 1][];
                        for (float[] q : quads) {
                            int layer = (int) q[0];
                            if (layer != SlimeFace.L_BLUSH && layer != SlimeFace.L_SMOKE) continue;
                            float[] c = at(q, x, y);
                            if (c == null) continue;
                            if (under[layer] != null && (1 - under[layer][3]) * c[3] + c[3] * under[layer][3] * colour(c, under[layer]) > 0.15f) hits++;
                            under[layer] = c;
                        }
                    }
                    if (hits > 25) bad.append(from).append(' ').append(mix).append(" hunter ").append(hunter).append(": ").append(hits).append(" points\n");
                }
        assertTrue(bad.isEmpty(), bad.toString());
    }

    /** 野化途中，發光眼不能比野化時還大（驚訝的眼睛比較大，以前中間會跳一下）。 */
    @Test
    void feralEyesNeverSwellOnTheWay() {
        float full = ringWidth(SlimeFace.Expr.FERAL.params);
        for (SlimeFace.Expr from : SlimeFace.Expr.values())
            for (float mix = 0.05f; mix < 1f; mix += 0.05f) {
                float[] a = blend(from, mix).arr();
                a[0] *= 1.3f;   // 表情切換的彈性會讓眼睛再衝大一點
                assertTrue(ringWidth(SlimeFace.FaceParams.of(a)) <= full * 1.12f, from + " at " + mix);
            }
    }

    /** 使用者：「saber野化後眼睛跑位了」「hyper…應該要在淡一點」：劍齒用自己平常的眼睛位置；Hyper 收在鏡片裡，顏色混進鏡片色。 */
    @Test
    void saberAndHyperKeepTheirOwnEyePlace() {
        float[] plain = ringBox(SlimeFace.build(SlimeFace.Expr.FERAL.params, SlimeFace.Palette.PINK, false));
        float[] saber = ringBox(SlimeFace.build(SlimeFace.Expr.FERAL.params, SlimeFace.Palette.PINK, false, true, false));
        assertTrue(Math.abs((saber[0] + saber[1]) / 2 - 3.2f) < 0.15f && Math.abs((saber[2] + saber[3]) / 2 - 2.1f) < 0.35f, "saber eyes " + Arrays.toString(saber));
        List<float[]> hyper = SlimeFace.build(SlimeFace.hyperLayout(SlimeFace.Expr.FERAL.params), SlimeFace.Palette.PINK, false);
        float[] h = ringBox(hyper);
        assertTrue(h[0] > 1.8f && h[1] < 3.4f && h[2] > 2.2f && h[3] < 3.9f, "hyper eyes " + Arrays.toString(h));
        assertTrue(plain[4] > 0.95f && h[4] < 0.75f, "hyper rings should be tinted by the lens: blue " + plain[4] + " -> " + h[4]);
    }

    /** 右眼光圈的 {左, 右, 下, 上, 最亮的藍}。 */
    private static float[] ringBox(List<float[]> quads) {
        float[] b = {9, -9, 9, -9, 0};
        for (float[] q : quads) if (q[0] >= SlimeFace.L_RING0 && q[0] <= SlimeFace.L_RING4 && q[1] > 0)
            for (int v = 0; v < 4; v++) {
                b[0] = Math.min(b[0], q[1 + v * 6]); b[1] = Math.max(b[1], q[1 + v * 6]);
                b[2] = Math.min(b[2], q[2 + v * 6]); b[3] = Math.max(b[3], q[2 + v * 6]); b[4] = Math.max(b[4], q[5 + v * 6]);
            }
        return b;
    }

    /** 劍齒的眼睛跨在吻部的彎折上：照遊戲的方式疊起來，後畫的那層不能被先畫的蓋掉（以前光圈下緣會碎掉）。 */
    @Test
    void saberLayersDoNotCutIntoEachOther() {
        assertTrue(hidden(1f) > 200, "this check should notice the layers cutting into each other without the spread");
        assertTrue(hidden(SlimeBodyRenderer.SABER_FERAL_SPREAD) == 0, "pixels lost to a lower layer: " + hidden(SlimeBodyRenderer.SABER_FERAL_SPREAD));
    }

    /** 從正面和側面看，有幾個像素上面那層輸給下面那層。 */
    private static int hidden(float spread) {
        SlimeFace.Surface s = new SlimeBodyMesh.FaceSurface().begin(SlimeBodyMesh.Params.REST, SlimeBodyMesh.Shape.SABER).decal(true, 0f, spread);
        final int w = 600, h = 400;
        int lost = 0;
        List<float[]> quads = new java.util.ArrayList<>(SlimeFace.build(SlimeFace.Expr.FERAL.params, SlimeFace.Palette.PINK, false, true, false));
        quads.sort(java.util.Comparator.comparingInt(q -> (int) q[0]));
        for (double yaw : new double[]{0, 35, -60}) {
            float cos = (float) Math.cos(Math.toRadians(yaw)), sin = (float) Math.sin(Math.toRadians(yaw));
            float[] depth = new float[w * h];
            int[] owner = new int[w * h];
            Arrays.fill(depth, Float.MAX_VALUE);
            for (float[] q : quads) {
                int layer = (int) q[0], n = Math.max(SlimeFace.subdivFor(q, s.maxSubdiv()), s.minSubdiv());
                for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
                    float[][] c = {point(q, s, i, j, n, layer, cos, sin), point(q, s, i + 1, j, n, layer, cos, sin), point(q, s, i + 1, j + 1, n, layer, cos, sin), point(q, s, i, j + 1, n, layer, cos, sin)};
                    lost += triangle(c[0], c[1], c[2], layer, depth, owner, w, h) + triangle(c[2], c[3], c[0], layer, depth, owner, w, h);
                }
            }
        }
        return lost;
    }

    private static float[] point(float[] q, SlimeFace.Surface s, int i, int j, int n, int layer, float cos, float sin) {
        float u = i / (float) n, v = j / (float) n;
        float[] t = new float[6], m = new float[3];
        for (int k = 0; k < 6; k++) t[k] = (1 - u) * (1 - v) * q[1 + k] + u * (1 - v) * q[7 + k] + u * v * q[13 + k] + (1 - u) * v * q[19 + k];
        s.map(t[0], t[1], SlimeFace.FACE_Z + layer * SlimeFace.LAYER_DZ, m);
        return new float[]{(m[0] * cos - m[2] * sin) * 50f + 300f, (m[1] - 4f) * 50f + 130f, m[0] * sin + m[2] * cos, t[5]};
    }

    private static int triangle(float[] a, float[] b, float[] c, int layer, float[] depth, int[] owner, int w, int h) {
        float d = (b[1] - c[1]) * (a[0] - c[0]) + (c[0] - b[0]) * (a[1] - c[1]);
        if (Math.abs(d) < 1e-6f) return 0;
        int lost = 0;
        for (int y = Math.max(0, (int) Math.min(a[1], Math.min(b[1], c[1]))); y <= Math.min(h - 1, (int) Math.max(a[1], Math.max(b[1], c[1]))); y++)
            for (int x = Math.max(0, (int) Math.min(a[0], Math.min(b[0], c[0]))); x <= Math.min(w - 1, (int) Math.max(a[0], Math.max(b[0], c[0]))); x++) {
                float u = ((b[1] - c[1]) * (x + .5f - c[0]) + (c[0] - b[0]) * (y + .5f - c[1])) / d, v = ((c[1] - a[1]) * (x + .5f - c[0]) + (a[0] - c[0]) * (y + .5f - c[1])) / d, r = 1 - u - v;
                if (u < 0 || v < 0 || r < 0 || u * a[3] + v * b[3] + r * c[3] < 0.1f) continue;   // 幾乎透明的不算
                float z = u * a[2] + v * b[2] + r * c[2];
                int g = y * w + x;
                if (z <= depth[g]) { depth[g] = z; owner[g] = layer; }
                else if (owner[g] != layer) lost++;   // 同一層的由 noTwoPiecesOfOneLayerFight 檢查
            }
        return lost;
    }

    private static SlimeFace.FaceParams blend(SlimeFace.Expr from, float mix) {
        float[] a = from.params.arr(), b = SlimeFace.Expr.FERAL.params.arr();
        for (int i = 0; i < a.length; i++) a[i] += (b[i] - a[i]) * Math.min(1f, mix);
        return SlimeFace.FaceParams.of(a);
    }

    private static float ringWidth(SlimeFace.FaceParams p) {
        float lo = Float.MAX_VALUE, hi = -Float.MAX_VALUE;
        for (float[] q : SlimeFace.build(p, SlimeFace.Palette.PINK, false)) {
            if (q[0] < SlimeFace.L_RING0 || q[0] > SlimeFace.L_RING4 || q[1] < 0) continue;
            for (int v = 0; v < 4; v++) { lo = Math.min(lo, q[1 + v * 6]); hi = Math.max(hi, q[1 + v * 6]); }
        }
        return Math.max(0f, hi - lo);
    }

    private static float colour(float[] a, float[] b) { return Math.max(Math.abs(a[0] - b[0]), Math.max(Math.abs(a[1] - b[1]), Math.abs(a[2] - b[2]))); }

    /** 四邊形（兩個三角形）在這一點的 rgba；沒蓋到是 null。 */
    private static float[] at(float[] q, float x, float y) {
        int[][] tris = {{0, 1, 2}, {2, 3, 0}};
        for (int[] t : tris) {
            int a = 1 + t[0] * 6, b = 1 + t[1] * 6, c = 1 + t[2] * 6;
            float d = (q[b + 1] - q[c + 1]) * (q[a] - q[c]) + (q[c] - q[b]) * (q[a + 1] - q[c + 1]);
            if (Math.abs(d) < 1e-7f) continue;
            float u = ((q[b + 1] - q[c + 1]) * (x - q[c]) + (q[c] - q[b]) * (y - q[c + 1])) / d, v = ((q[c + 1] - q[a + 1]) * (x - q[c]) + (q[a] - q[c]) * (y - q[c + 1])) / d, w = 1 - u - v;
            if (u <= 1e-3f || v <= 1e-3f || w <= 1e-3f) continue;
            float[] o = new float[4];
            for (int k = 0; k < 4; k++) o[k] = u * q[a + 2 + k] + v * q[b + 2 + k] + w * q[c + 2 + k];
            return o;
        }
        return null;
    }

    private static boolean same(List<float[]> a, List<float[]> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (!Arrays.equals(a.get(i), b.get(i))) return false;
        return true;
    }
}
