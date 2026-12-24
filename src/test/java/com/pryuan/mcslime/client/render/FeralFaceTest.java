package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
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
        for (boolean lod : new boolean[]{false, true})   // 獵手：紅色杏仁眼（最外層是紅的）；其他：最外圈是白的
            for (boolean hunter : new boolean[]{false, true}) {
                float green = strongest(face(SlimeFace.Palette.PINK, lod, hunter), SlimeFace.L_RING0, SlimeFace.L_RING0, 1);
                assertTrue(hunter ? green < 0.4f : green > 0.8f, "outermost ring, hunter=" + hunter + ", lod=" + lod + ": green " + green);
            }
        for (SlimeFace.Expr e : SlimeFace.Expr.values()) {
            if (e == SlimeFace.Expr.FERAL) continue;
            assertTrue(same(SlimeFace.build(e.params, SlimeFace.Palette.PINK, false, false, true, false, true, true),
                    SlimeFace.build(e.params, SlimeFace.Palette.PINK, false, false, true, false, true, false)), e + " changed");
        }
    }

    /** 遊戲裡會有的臉：色盤，加上另一隻是獵手（h）、劍齒（s）、Hyper（y）的 Largo。 */
    private static List<float[]> quads(SlimeFace.Palette pal, String with, SlimeFace.FaceParams p) {
        boolean hunter = with.contains("h") || pal == SlimeFace.Palette.HUNTER, whiskers = hunter || pal == SlimeFace.Palette.TABBY, saber = with.contains("s");
        return SlimeFace.build(with.contains("y") && !saber ? SlimeFace.hyperLayout(p) : p, pal, false, saber, whiskers, false, whiskers || saber || SlimeFace.hasCatEars(pal), hunter);
    }

    private interface Face { void look(String name, SlimeFace.Palette pal, String with); }

    private static void everyFace(Face f) {
        Object[][] all = {{"pink", SlimeFace.Palette.PINK, "", "h", "s", "hs", "y"}, {"tabby", SlimeFace.Palette.TABBY, "", "s", "y"}, {"hunter", SlimeFace.Palette.HUNTER, "", "s", "y"}, {"quantum", SlimeFace.Palette.QUANTUM, "", "h", "s"},
                {"hyper", SlimeFace.Palette.HYPER, "", "sy"}, {"saber", SlimeFace.Palette.SABER, ""}, {"puddle", SlimeFace.Palette.PUDDLE, ""}, {"fire", SlimeFace.Palette.FIRE, ""}, {"yolky", SlimeFace.Palette.YOLKY, ""}};
        for (Object[] a : all) for (int i = 2; i < a.length; i++) f.look(a[0] + (a[i].equals("") ? "" : "+" + a[i]), (SlimeFace.Palette) a[1], (String) a[i]);
    }

    /**
     * 同一層的兩塊疊在一起會搶深度（碎點、閃動），遊戲又會把同一層的面依遠近重排，誰先畫不一定：
     * 野化和變化途中疊到的地方，不管誰先畫、哪一塊輸了，看起來都要一樣。最多 0.1 平方像素（嘴線自己轉彎的地方）。
     */
    @Test
    void noTwoPiecesOfOneLayerFight() {
        StringBuilder bad = new StringBuilder();
        everyFace((name, pal, with) -> {
            for (SlimeFace.Expr from : SlimeFace.Expr.values()) {
                int plain = overlaps(quads(pal, with, from == SlimeFace.Expr.FERAL ? SlimeFace.Expr.NEUTRAL.params : from.params));   // 平常就有的（害羞的腮紅斜線）不算
                for (float mix : from == SlimeFace.Expr.FERAL ? new float[]{1f} : new float[]{0.03f, 0.1f, 0.13f, 0.2f, 0.35f, 0.5f, 0.75f, 0.9f}) {
                    int hits = overlaps(quads(pal, with, blend(from, mix))) - plain;
                    if (hits > 40) bad.append(name).append(' ').append(from).append(' ').append(mix).append(": ").append(hits).append(" points\n");
                }
            }
        });
        assertTrue(bad.isEmpty(), bad.toString());
    }

    /** 同一層裡有幾點（每 0.05 px 一點）疊了兩塊，而且先畫的那塊蓋掉另一塊時看得出來。 */
    private static int overlaps(List<float[]> quads) {
        final int n = 241;   // −6..6
        float[][][] under = new float[SlimeFace.L_GLINT + 1][][];
        int hits = 0;
        for (float[] q : quads) {
            int layer = (int) q[0];
            float[][] last = under[layer] == null ? under[layer] = new float[n * n][] : under[layer];
            float x0 = 9, x1 = -9, y0 = 9, y1 = -9;
            for (int v = 0; v < 4; v++) { x0 = Math.min(x0, q[1 + v * 6]); x1 = Math.max(x1, q[1 + v * 6]); y0 = Math.min(y0, q[2 + v * 6]); y1 = Math.max(y1, q[2 + v * 6]); }
            for (int i = Math.max(0, (int) ((x0 + 6f) * 20f)); i < n && i <= (x1 + 6f) * 20f; i++) for (int j = Math.max(0, (int) ((y0 + 6f) * 20f)); j < n && j <= (y1 + 6f) * 20f; j++) {
                float[] c = at(q, i / 20f - 6f, j / 20f - 6f), u = last[j * n + i];
                if (c == null) continue;
                if (u != null && Math.max(missing(c, u), missing(u, c)) > 0.35f) hits++;
                last[j * n + i] = c;
            }
        }
        return hits;
    }

    /** b 先畫、a 在同一個深度輸掉時，畫面差多少。 */
    private static float missing(float[] a, float[] b) { return a[3] * (1 - b[3] + b[3] * colour(a, b)); }

    /** 臉只貼得到 ±6 的範圍，再過去會被切齊：以前野化時鬍鬚往外移，尾端就少了一截。 */
    @Test
    void nothingReachesPastTheEdgeOfTheFace() {
        everyFace((name, pal, with) -> {
            for (SlimeFace.Expr from : SlimeFace.Expr.values()) for (float mix : new float[]{0.3f, 0.6f, 1f}) for (float look : new float[]{-0.45f, 0.45f}) {
                float[] a = blend(from, mix).arr();
                a[6] = look;
                for (float[] q : quads(pal, with, SlimeFace.FaceParams.of(a))) for (int v = 0; v < 4; v++)
                    assertTrue(Math.abs(q[1 + v * 6]) <= 6f, name + " " + from + " " + mix + ": layer " + (int) q[0] + " reaches " + q[1 + v * 6]);
            }
        });
    }

    /** 野化的鬍鬚往外移，但外端不能超出臉，所以會短一點（一般剩八成、劍齒 Largo 九成）：不能短於平常的四分之三。劍齒 Largo 曾經剩七成，看起來只有一小段鉤子。 */
    @Test
    void feralWhiskersKeepTheirLength() {
        for (String face : new String[]{"TABBY", "HUNTER", "PINK h", "PINK hs", "TABBY s"}) {
            SlimeFace.Palette pal = face.startsWith("TABBY") ? SlimeFace.Palette.TABBY : face.startsWith("HUNTER") ? SlimeFace.Palette.HUNTER : SlimeFace.Palette.PINK;
            float[] length = new float[2];
            for (int wild = 0; wild < 2; wild++) {
                float in = 9f, out = 0f;
                for (float[] q : quads(pal, face.substring(face.indexOf(' ') + 1).toLowerCase(java.util.Locale.ROOT).replaceAll("tabby|hunter", ""), blend(SlimeFace.Expr.NEUTRAL, wild))) for (int v = 0; v < 4; v++)
                    if ((int) q[0] == SlimeFace.L_LINE && q[1 + v * 6] > 2.8f) { in = Math.min(in, q[1 + v * 6]); out = Math.max(out, q[1 + v * 6]); }   // 嘴在 2.8 以內
                length[wild] = out - in;
            }
            assertTrue(length[0] > 1.5f && length[1] >= 0.75f * length[0], face + ": whiskers go from " + length[0] + " to " + length[1] + " px");
        }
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

    /** 使用者：「hyper…應該要在淡一點」，選 60%（45% 還不夠淡）：Hyper（和 Hyper Largo）野化的眼睛像隔著橘黃色鏡片看：白圈變黃、黑框變褐；其他史萊姆的不變。位置見 hyperEyesStayOnTheGlasses。 */
    @Test
    void hyperEyesAreTintedByTheLens() {
        for (Slime s : ALL) {
            List<float[]> quads = s.quads(SlimeFace.Expr.FERAL.params);
            float white = strongest(quads, SlimeFace.L_RING0, SlimeFace.L_RING4, 2), frame = strongest(quads, SlimeFace.L_SMOKE, SlimeFace.L_SMOKE, 0);
            assertTrue(s.hyper ? white < 0.5f && frame > 0.55f : white > 0.9f && frame < 0.15f, s.name + ": blue of the white rings " + white + ", red of the dark frame " + frame);
        }
    }

    /** 這幾層最強的紅（0）、綠（1）或藍（2）。 */
    private static float strongest(List<float[]> quads, int from, int to, int channel) {
        float b = 0f;
        for (float[] q : quads) if (q[0] >= from && q[0] <= to) for (int v = 0; v < 4; v++) b = Math.max(b, q[3 + channel + v * 6]);
        return b;
    }

    // ---- 把臉真的畫出來檢查。照遊戲的規則：先畫身體，再一層一層畫，每一層（連透明的地方）都寫深度 ------------------

    private static final SlimeBodyMesh.Params REST = SlimeBodyMesh.Params.REST,
            SQUASH = new SlimeBodyMesh.Params(0.34f, -0.26f, 1, 2.3f, SlimeBodyMesh.WOB_AMP), STRETCH = new SlimeBodyMesh.Params(-0.2f, 0.25f, 0, 1.1f, SlimeBodyMesh.WOB_AMP);

    /** 一隻史萊姆的臉：排版和色盤照 SlimeBodyRenderer。 */
    private record Slime(String name, SlimeFace.Palette pal, boolean saber, boolean hunter, boolean hyper) {
        SlimeBodyMesh.Shape shape() { return saber ? SlimeBodyMesh.Shape.SABER : SlimeBodyMesh.Shape.STANDARD; }
        List<float[]> quads(SlimeFace.FaceParams p) {
            return SlimeFace.build(hyper && !saber ? SlimeFace.hyperLayout(p) : p, pal, false, saber, hunter, false, hunter || saber || SlimeFace.hasCatEars(pal), hunter);
        }
        SlimeFace.Surface[] surfaces(SlimeBodyMesh.Params body, boolean far, float feral) {
            return SlimeBodyRenderer.faceSurfaces(new SlimeBodyMesh.FaceSurface().begin(body, shape(), far), saber, hyper, feral);
        }
        /** 眼睛那幾層在 Hyper 上貼著鏡片。 */
        boolean onLens(int layer) { return hyper && layer >= SlimeFace.L_SMOKE; }
        List<float[]> body(SlimeBodyMesh.Params p) {
            SlimeDrawCullTest.Rec r = new SlimeDrawCullTest.Rec();
            SlimeBodyMesh.emitShell(FLAT, r, new SlimeBodyMesh.Frame().compute(p, p, shape()), 0, 0);
            if (saber) {
                SlimeTraitMeshes.MuzzleGrid g = SlimeTraitMeshes.MuzzleGrid.NEAR;
                float[] at = SlimeTraitMeshes.MuzzleGrid.surface(p, shape(), g.point, g.point.length, null, null);
                for (int i : g.quads) r.addVertex(at[i * 3], at[i * 3 + 1], at[i * 3 + 2]);
            }
            return r.v;
        }
    }

    private static final PoseStack.Pose FLAT = new PoseStack().last();
    private static final Slime DEFAULT = new Slime("default", SlimeFace.Palette.PINK, false, false, false), HUNTER = new Slime("hunter largo", SlimeFace.Palette.PINK, false, true, false),
            SABER = new Slime("saber", SlimeFace.Palette.SABER, true, false, false), SABER_LARGO = new Slime("saber largo", SlimeFace.Palette.PINK, true, false, false),
            HYPER = new Slime("hyper largo", SlimeFace.Palette.PINK, false, false, true), HYPER_HUNTER = new Slime("hyper hunter", SlimeFace.Palette.HUNTER, false, true, true),
            HYPER_SABER = new Slime("hyper saber", SlimeFace.Palette.HYPER, true, false, true);
    private static final Slime[] ALL = {DEFAULT, HUNTER, SABER, SABER_LARGO, HYPER, HYPER_HUNTER, HYPER_SABER};

    private static List<float[]> layer(List<float[]> quads, int layer, SlimeFace.Surface s) {
        SlimeDrawCullTest.Rec r = new SlimeDrawCullTest.Rec();
        SlimeFace.emitLayers(FLAT, r, 0, quads, layer, layer, s);
        return r.v;
    }

    private static List<float[]> glasses(SlimeBodyMesh.Params p) {
        SlimeDrawCullTest.Rec r = new SlimeDrawCullTest.Rec();
        SlimeTraitMeshes.emitHyperVisor(FLAT, r, p, 0, 0);
        return r.v;
    }

    /** 從正面偏 yaw 度看的一張圖，(x, y) 在正中央，每個身體像素 k 個點。 */
    private static final class Picture {
        static final int N = 420;
        final float cos, sin, k, x, y;
        final float[] back = new float[N * N], depth = new float[N * N], alpha = new float[N * N];
        final int[] owner = new int[N * N];
        final boolean[] beyond = new boolean[N * N];
        /** 朝著鏡頭的面上：輸給下面那層的點、陷進後面那個東西的點、總共幾點、離後面那個東西最高和最低多少（垂直表面，身體像素）。 */
        int lost, sunk, seen;
        float highest, lowest = 9f;

        Picture(double yaw, float k, float[] middle) {
            cos = (float) Math.cos(Math.toRadians(yaw)); sin = (float) Math.sin(Math.toRadians(yaw));
            this.k = k; x = middle[0] * cos - middle[2] * sin; y = middle[1];
            Arrays.fill(back, Float.MAX_VALUE); Arrays.fill(depth, Float.MAX_VALUE);
        }

        /** 身體或鏡片：只記深度。 */
        Picture behind(List<float[]> v) { draw(v, -1); return this; }

        void draw(List<float[]> v, int layer) {
            Arrays.fill(alpha, 0f);
            for (int q = 0; q + 3 < v.size(); q += 4) {
                triangle(v.get(q), v.get(q + 1), v.get(q + 2), layer);
                triangle(v.get(q + 2), v.get(q + 3), v.get(q), layer);
            }
        }

        private void triangle(float[] a, float[] b, float[] c, int layer) {
            double ax = (a[0] * cos - a[2] * sin - x) * k + N / 2., ay = (a[1] - y) * k + N / 2., bx = (b[0] * cos - b[2] * sin - x) * k + N / 2., by = (b[1] - y) * k + N / 2.,
                    cx = (c[0] * cos - c[2] * sin - x) * k + N / 2., cy = (c[1] - y) * k + N / 2.;
            double d = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy);
            if (Math.abs(d) < 1e-12) return;
            float az = a[0] * sin + a[2] * cos, bz = b[0] * sin + b[2] * cos, cz = c[0] * sin + c[2] * cos;
            // 往外的那一面朝不朝鏡頭（鏡頭在 −z 那邊）：和這個面離身體中心的方向比
            float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2], vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
            float nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            boolean facing = (nx * sin + nz * cos) * (nx * a[0] + ny * (a[1] - 6f) + nz * a[2]) < 0f;
            float slope = Math.abs(nx * sin + nz * cos) / (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            for (int py = (int) Math.max(0, Math.min(ay, Math.min(by, cy)) - 1); py <= Math.min(N - 1, Math.max(ay, Math.max(by, cy))); py++)
                for (int px = (int) Math.max(0, Math.min(ax, Math.min(bx, cx)) - 1); px <= Math.min(N - 1, Math.max(ax, Math.max(bx, cx))); px++) {
                    double u = ((by - cy) * (px + .5 - cx) + (cx - bx) * (py + .5 - cy)) / d, w = ((cy - ay) * (px + .5 - cx) + (ax - cx) * (py + .5 - cy)) / d, r = 1 - u - w;
                    if (u < 0 || w < 0 || r < 0) continue;
                    float z = (float) (u * az + w * bz + r * cz);
                    int g = py * N + px;
                    if (layer < 0) { back[g] = Math.min(back[g], z); continue; }
                    float al = (float) (u * ((int) a[3] >>> 8) + w * ((int) b[3] >>> 8) + r * ((int) c[3] >>> 8)) / 255f;
                    boolean visible = al >= 0.1f;
                    if (visible) { alpha[g] = Math.max(alpha[g], al); seen++; }
                    if (z > back[g]) { if (visible && facing && z - back[g] < 0.5f) sunk++; continue; }
                    if (visible && facing) {
                        float up = (back[g] - z) * slope;
                        if (back[g] == Float.MAX_VALUE) beyond[g] = true;
                        else { highest = Math.max(highest, up); lowest = Math.min(lowest, up); }
                    }
                    if (z <= depth[g]) { depth[g] = z; owner[g] = layer; }
                    else if (visible && facing && owner[g] != layer && z - depth[g] < 0.3f) lost++;   // 差更多的是被臉的另一段擋住；同一層的由 noTwoPiecesOfOneLayerFight 檢查
                }
        }

        /** 臉伸到後面那個東西的外面最遠多少（身體像素，最多量到 3）。 */
        float overhang() {
            float most = 0f;
            for (int py = 0; py < N; py++) for (int px = 0; px < N; px++) {
                if (!beyond[py * N + px]) continue;
                float near = 3f * k;
                for (int r = 1; r < near; r++)
                    for (int i = -r; i <= r; i++) for (int[] d : new int[][]{{i, -r}, {i, r}, {-r, i}, {r, i}}) {
                        int qx = px + d[0], qy = py + d[1];
                        if (qx >= 0 && qy >= 0 && qx < N && qy < N && back[qy * N + qx] != Float.MAX_VALUE) near = Math.min(near, (float) Math.hypot(d[0], d[1]));
                    }
                most = Math.max(most, near);
            }
            return most / k;
        }

        /** 剛畫的那一層：四周都塗滿、自己卻空著的點（兩塊之間的縫）。 */
        int holes() {
            int n = 0;
            for (int py = 1; py < N - 1; py++) for (int px = 1; px < N - 1; px++) {
                int g = py * N + px;
                if (alpha[g] == 0f && alpha[g - 1] > 0.9f && alpha[g + 1] > 0.9f && alpha[g - N] > 0.9f && alpha[g + N] > 0.9f) n++;
            }
            return n;
        }
    }

    /** 右眼中心（平常的位置）在身體上的點。 */
    private static float[] eye(Slime s, SlimeBodyMesh.Params body) {
        float[] m = new float[3];
        s.surfaces(body, false, 0f)[1].map(s.saber ? 3.2f : 2.9f, s.saber ? 2.3f : s.hyper ? 3.1f : 0.9f, SlimeFace.FACE_Z, m);
        return m;
    }

    private static void check(Slime s, float mix, SlimeBodyMesh.Params body, boolean far, double yaw, StringBuilder bad) {
        SlimeFace.FaceParams p = blend(SlimeFace.Expr.NEUTRAL, mix);
        int[] n = drawEye(s, s.quads(p), s.surfaces(body, far, p.feral()), body, yaw);
        if (n[0] + n[1] > 0) bad.append(s.name).append(far ? " far" : "").append(" feral ").append(mix).append(" yaw ").append(yaw).append(": ")
                .append(n[0]).append(" points lost to a lower layer, ").append(n[1]).append(" holes\n");
    }

    /** 畫一隻野化的右眼，回傳 {輸給下面那層的點, 兩塊之間的縫}。 */
    private static int[] drawEye(Slime s, List<float[]> quads, SlimeFace.Surface[] on, SlimeBodyMesh.Params body, double yaw) {
        Picture pic = new Picture(yaw, 150f, eye(s, body)).behind(s.hyper ? glasses(body) : s.body(body));
        int holes = 0;
        for (int l = SlimeFace.L_SHADE; l <= SlimeFace.L_GLINT; l++) {
            if (s.hyper && !s.onLens(l)) continue;
            pic.draw(layer(quads, l, on[s.onLens(l) ? 1 : 0]), l);
            if (l >= SlimeFace.L_RING0) holes += pic.holes();
        }
        return new int[]{pic.lost, holes};
    }

    /** 使用者：「saber野化後眼睛跑位了」：以前為了不讓各層互相穿插把它們拉開，斜看眼睛就飄在臉外面。現在每一層貼在同一套平面上，間距不用拉開。 */
    @Test
    void feralEyesAreWholeFromEverySide() {
        StringBuilder bad = new StringBuilder();
        for (Slime s : ALL) {
            for (SlimeBodyMesh.Params body : new SlimeBodyMesh.Params[]{REST, SQUASH}) for (boolean far : new boolean[]{false, true})
                for (double yaw : new double[]{0, 45, -45, -60}) check(s, 1f, body, far, yaw, bad);
            for (float mix : new float[]{0.1f, 0.25f, 0.5f, 0.75f}) for (double yaw : new double[]{0, -45}) check(s, mix, REST, false, yaw, bad);   // 變成野化的途中
        }
        assertTrue(bad.isEmpty(), bad.toString());
        // 這個檢查抓得到以前的樣子：各自切細、不在同一套平面上（surfaces 的 feral 是 0），眼睛又跨在吻部的彎折上
        int lost = drawEye(SABER, DEFAULT.quads(SlimeFace.Expr.FERAL.params), SABER.surfaces(REST, false, 0f), REST, 0)[0];
        int holes = drawEye(SABER, SABER.quads(SlimeFace.Expr.FERAL.params), SABER.surfaces(REST, false, 0f), REST, 0)[1];
        assertTrue(lost > 1000 && holes > 10, "this check should notice layers that are only subdivided: lost " + lost + ", holes " + holes);
    }

    /** 貼花沿格子切開：小塊合起來就是原本那塊，每塊都在同一個小三角形裡；相鄰兩塊貼花的共用邊切在一模一樣的點上，才不會有縫。 */
    @Test
    void cutPiecesFitTogether() {
        java.util.Random rnd = new java.util.Random(26);
        for (float cell : new float[]{0.25f, 0.5f, 1f}) for (int n = 0; n < 400; n++) {
            float ax = rnd.nextFloat() * 6 - 3, ay = rnd.nextFloat() * 6 - 3, dx = rnd.nextFloat() * 3 - 1.5f, dy = rnd.nextFloat() * 3 - 1.5f, bx = ax + dx, by = ay + dy;
            float h = 0.1f + rnd.nextFloat(), k = 0.2f + rnd.nextFloat(), slide = rnd.nextFloat() - 0.5f;
            // a–b 是共用邊：左邊一塊、右邊一塊（反著走），有時是三角形
            float[] left = {0, ax, ay, 1, 0, 0, 1, bx, by, 0, 1, 0, 0, bx - dy * h, by + dx * h, 0, 0, 1, 1, ax - dy * k, ay + dx * k, 1, 1, 1, 1};
            float[] right = {0, bx, by, 0, 1, 0, 0, ax, ay, 1, 0, 0, 1, ax + dy * h + dx * slide, ay - dx * h + dy * slide, 0, 0, 1, 1, bx + dy * k, by - dx * k, 1, 1, 1, 1};
            if (n % 3 == 0) System.arraycopy(left, 13, left, 19, 6);
            List<float[]> edge = null;
            for (float[] q : new float[][]{left, right}) {
                FaceCellCutter c = new FaceCellCutter(cell);
                c.cut(q);
                double whole = Math.abs(area(q)), sum = 0;
                List<float[]> on = new java.util.ArrayList<>();
                for (int i = 0; i < c.pieces; i++) {
                    float[] p = c.piece[i];
                    double cx = 0, cy = 0;
                    for (int v = 0; v < c.corners[i]; v++) { cx += p[v * 6] / c.corners[i]; cy += p[v * 6 + 1] / c.corners[i]; }
                    double x0 = Math.floor(cx / cell) * cell, y0 = Math.floor(cy / cell) * cell;
                    boolean lower = cx - x0 >= cy - y0;
                    for (int v = 0; v < c.corners[i]; v++) {
                        double u = p[v * 6] - x0, w = p[v * 6 + 1] - y0;
                        assertTrue(u > -1e-5 && w > -1e-5 && u < cell + 1e-5 && w < cell + 1e-5 && (lower ? u - w : w - u) > -1e-5, "a piece crosses a cell line: " + u + ", " + w + " in " + cell);
                        int o = (v + 1) % c.corners[i] * 6;
                        sum += (p[v * 6] * p[o + 1] - p[o] * p[v * 6 + 1]) * Math.signum(area(q)) / 2 * 2;
                        double t = ((p[v * 6] - ax) * dx + (p[v * 6 + 1] - ay) * dy) / (dx * dx + dy * dy), off = Math.abs((p[v * 6] - ax) * dy - (p[v * 6 + 1] - ay) * dx) / Math.hypot(dx, dy);
                        if (off < 3e-6 && t > -1e-6 && t < 1 + 1e-6) on.add(Arrays.copyOfRange(p, v * 6, v * 6 + 6));
                    }
                }
                assertTrue(Math.abs(sum - whole) < 1e-3 * Math.max(1, whole), "the pieces cover " + sum + " of " + whole);
                assertTrue(on.size() >= 2, "no points on the shared edge");
                if (edge != null) { sameCuts(edge, on); sameCuts(on, edge); }
                edge = on;
            }
        }
    }

    /** a 的每一點在 b 都有一模一樣的點（位置和顏色）；太小而省略的碎片可以差 0.00005 px。 */
    private static void sameCuts(List<float[]> a, List<float[]> b) {
        for (float[] p : a) {
            boolean same = false;
            double near = 9;
            for (float[] q : b) { same |= Arrays.equals(p, q); near = Math.min(near, Math.hypot(p[0] - q[0], p[1] - q[1])); }
            assertTrue(same || near < 5e-5 && near > 0, "the shared edge is cut at " + p[0] + ", " + p[1] + " on one side only, off by " + near);
        }
    }

    /** 野化的臉到處都貼在身體上：不陷進去，也不浮起來。 */
    @Test
    void feralFaceStaysOnTheBody() {
        float near = 0f;
        for (Slime s : new Slime[]{DEFAULT, HUNTER, SABER, SABER_LARGO}) for (SlimeBodyMesh.Params body : new SlimeBodyMesh.Params[]{REST, SQUASH, STRETCH}) for (boolean far : new boolean[]{false, true}) {
            float[] middle = new float[3];
            s.surfaces(body, false, 1f)[0].map(0f, 0.5f, 0f, middle);
            Picture pic = new Picture(0, 38f, middle).behind(s.body(body));
            List<float[]> quads = s.quads(SlimeFace.Expr.FERAL.params);
            for (int l = SlimeFace.L_SHADE; l <= SlimeFace.L_GLINT; l++) pic.draw(layer(quads, l, s.surfaces(body, far, 1f)[0]), l);
            assertTrue(pic.seen > 10000 && pic.sunk == 0, s.name + (far ? " far" : "") + ": " + pic.sunk + " of " + pic.seen + " points sink into the body");
            assertTrue(pic.highest < 0.4f && pic.lowest > 0.02f, s.name + (far ? " far" : "") + " is " + pic.lowest + " to " + pic.highest + " px off the body");
            if (far) assertTrue(pic.lowest >= near, s.name + ": far away the face may not lie closer to the body (" + pic.lowest + ") than nearby (" + near + ")");   // 越遠，深度越粗，太貼會閃
            else near = pic.lowest;
        }
    }

    /** 眼睛中心在畫面上的位置（身體像素），野化和平常差多少：正面和左右 45°。 */
    @Test
    void feralEyesSitWhereTheNormalEyesAre() {
        // 劍齒＋Hyper 例外：眼睛抬高才整顆在鏡片裡，而且平常的眼睛浮在鏡片前面 2 px，野化時貼回鏡片，斜著看差比較多
        float[][] allowed = {{0.3f, 0.3f}, {0.3f, 0.3f}, {0.15f, 0.15f}, {0.15f, 0.15f}, {0.3f, 0.3f}, {0.3f, 0.3f}, {0.55f, 1f}};
        StringBuilder bad = new StringBuilder();
        for (int i = 0; i < ALL.length; i++) for (double yaw : new double[]{0, 45, -45}) {
            Slime s = ALL[i];
            double[] normal = middle(s, SlimeFace.Expr.NEUTRAL, SlimeFace.L_EYE, yaw), feral = middle(s, SlimeFace.Expr.FERAL, s.hunter ? SlimeFace.L_RING0 + 2 : SlimeFace.L_RING0 + 3, yaw);
            double off = Math.hypot(feral[0] - normal[0], feral[1] - normal[1]);
            if (off > allowed[i][yaw == 0 ? 0 : 1]) bad.append(String.format(java.util.Locale.ROOT, "%s yaw %.0f: feral eye is %.2f px away (%.2f, %.2f)%n", s.name, yaw, off, feral[0] - normal[0], feral[1] - normal[1]));
        }
        assertTrue(bad.isEmpty(), bad.toString());
    }

    private static double[] middle(Slime s, SlimeFace.Expr e, int layer, double yaw) {
        List<float[]> right = new java.util.ArrayList<>(s.quads(e.params));
        right.removeIf(q -> q[1] < 0 || (int) q[0] != layer);
        Picture pic = new Picture(yaw, 120f, eye(s, REST));
        double weight = 0;
        pic.draw(layer(right, layer, s.surfaces(REST, false, e.params.feral())[1]), layer);
        for (float a : pic.alpha) weight += a;
        assertTrue(weight > 20, s.name + " " + e + " has no eye");
        double x = 0, y = 0;
        for (int g = 0; g < pic.alpha.length; g++) { x += pic.alpha[g] * (g % Picture.N); y += pic.alpha[g] * (g / Picture.N); }
        return new double[]{x / weight / pic.k, y / weight / pic.k};
    }

    /** 使用者：「hyper…他的眼睛是在眼鏡外部」：野化的眼睛整顆在鏡片的範圍裡，緊貼著鏡片。 */
    @Test
    void hyperEyesStayOnTheGlasses() {
        for (Slime s : new Slime[]{HYPER, HYPER_HUNTER, HYPER_SABER}) for (SlimeBodyMesh.Params body : new SlimeBodyMesh.Params[]{REST, SQUASH, STRETCH}) for (double yaw : new double[]{0, 45, -45}) {
            Picture pic = onGlasses(s, body, yaw, 1f);
            String where = s.name + " yaw " + yaw + (body == REST ? "" : body == SQUASH ? " squashed" : " stretched") + ": ";
            assertTrue(pic.seen > 2000, where + "only " + pic.seen + " points drawn");
            assertTrue(pic.sunk == 0, where + pic.sunk + " points sink into the lens");
            float beyond = pic.overhang();
            assertTrue(beyond < (s.saber ? 0.15f : 0.08f), where + "the eye reaches " + beyond + " px beyond the glasses");
            assertTrue(pic.highest < (s.saber ? 0.45f : 0.32f), where + "the eye floats " + pic.highest + " px in front of the lens");
        }
        Picture before = onGlasses(HYPER, REST, -45, 0f);   // 以前的貼法（浮在臉前面）要抓得到
        assertTrue(before.highest > 0.6f && before.overhang() > 0.2f, "this check should notice eyes in front of the glasses: " + before.highest + ", " + before.overhang());
    }

    /** 野化的眼睛畫在鏡片前面；feral：貼在哪個面上（0 = 平常的貼法）。 */
    private static Picture onGlasses(Slime s, SlimeBodyMesh.Params body, double yaw, float feral) {
        List<float[]> quads = s.quads(SlimeFace.Expr.FERAL.params);
        SlimeFace.Surface eyes = s.surfaces(body, false, feral)[1];
        Picture pic = new Picture(yaw, 80f, eye(s, body)).behind(glasses(body));
        for (int l = SlimeFace.L_SMOKE; l <= SlimeFace.L_GLINT; l++) pic.draw(layer(quads, l, eyes), l);
        return pic;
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
