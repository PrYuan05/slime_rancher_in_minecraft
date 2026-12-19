package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Mosaic 史萊姆的身體（2026-12 整個重做，照使用者給的兩張實機圖）：
 * 透明虹彩的五／六邊形平面玻璃磁磚殼、白色細接縫，裡面一團會微微發光的暖色果凍（頂部黃綠 → 黃 → 下面蜜桃橘）。
 * <p>
 * 幾何是 Goldberg 多面體（測地球的對偶）：12 片五邊形＋其餘六邊形，頭頂正中是一片五邊形。
 * 磁磚角點先投影到 {@link SlimeBodyMesh} 的標準外殼（-6..6 × 0..12 × -6..6、同樣的圓角），
 * 每一幀再用同一個 {@link SlimeBodyMesh#deform} 變形，所以大小、身形、跳躍壓扁都和其他史萊姆一樣。
 * 設計稿與離線預覽：docs/art_spec_v7/slime_tex/mosaic_glass/design_mosaic.py
 */
public final class MosaicGlass {
    private MosaicGlass() {}

    /** 磁磚密度：2 = 42 片（12 五邊形＋30 六邊形），3 = 92 片（12＋80）。 */
    static final int FREQ = 2;
    /** 裡面果凍的網格密度與大小（外殼的 0.9 倍）。 */
    static final int JELLY_FREQ = 4;
    static final float JELLY_K = 0.90f;
    /** 接縫寬（模型單位，1 = 1/16 格的 1 px）。 */
    static final float SEAM_W = 0.08f;   // 使用者：白框太明顯 → 細、淡

    static final float[] CENTER = {0f, 6f, 0f};
    static final float[] SPEC_DIR = norm(-0.36f, 0.52f, -0.78f);
    /** 果凍漸層（高度 0..1 → 顏色），取自使用者參考圖。 */
    static final float[][] JELLY_STOPS = {
            {0.00f, 0xFF / 255f, 0xB0 / 255f, 0x7E / 255f},   // 底：蜜桃橘
            {0.28f, 0xFF / 255f, 0xC8 / 255f, 0x52 / 255f},
            {0.52f, 0xFF / 255f, 0xE6 / 255f, 0x60 / 255f},   // 中：黃
            {0.78f, 0xEE / 255f, 0xEA / 255f, 0x6A / 255f},
            {1.00f, 0xD4 / 255f, 0xEA / 255f, 0x80 / 255f}};  // 頂：淡黃綠（使用者「可以略改」：審核說整體偏橄欖 → 上半段提亮、少一點綠）
    /** 玻璃虹彩：橘、藍、綠、粉、香檳（使用者「可以略改」：往 SR 的橘／藍／綠多色玻璃靠；原本淡紫、粉、淡青、薰衣草、香檳）。 */
    static final float[][] IRID = {
            {0xF2 / 255f, 0xA0 / 255f, 0x50 / 255f},
            {0x6A / 255f, 0xAE / 255f, 0xF0 / 255f},
            {0x84 / 255f, 0xD4 / 255f, 0x7C / 255f},
            {0xE5 / 255f, 0x8C / 255f, 0xC4 / 255f},
            {0xF2 / 255f, 0xD9 / 255f, 0x8C / 255f}};

    /** 一組磁磚：rest = 每片的中心接著角點（外殼上的靜止座標），start/count 指向 rest 裡的角點。 */
    static final class Tiles {
        final int n;
        final int[] centerAt, cornerAt, cornerCount;
        final float[] rest, dir;   // dir = 單位球方向（果凍法線用）
        Tiles(int n, int[] centerAt, int[] cornerAt, int[] cornerCount, float[] rest, float[] dir) {
            this.n = n; this.centerAt = centerAt; this.cornerAt = cornerAt; this.cornerCount = cornerCount; this.rest = rest; this.dir = dir;
        }
    }

    static final Tiles GLASS = build(FREQ, 1.0f);
    static final Tiles JELLY = build(JELLY_FREQ, JELLY_K);

    /**
     * Mosaic 當 Largo 副種族時的「磁磚花紋」：同一組磁磚，但每片切細、貼著主種族的圓滑外殼（不是平面刻面），
     * 這樣主種族身體大小不變、花紋又不會沉進殼裡看不見。
     * coatRest = 三角形頂點（每 3 個一組），coatTile = 每個三角形屬於哪一片磁磚；seamRest = 接縫四邊形（每 4 個一組），seamTile 同理。
     */
    static final int COAT_SUB = 3, SEAM_SEG = 4;
    static final float COAT_LIFT = 1.012f, SEAM_FRAC = 0.07f;
    static final float[] COAT_REST, SEAM_REST;
    static final int[] COAT_TILE, SEAM_TILE;
    static {
        List<float[]> tri = new ArrayList<>(), seam = new ArrayList<>();
        List<Integer> triTile = new ArrayList<>(), seamTile = new ArrayList<>();
        Tiles t = GLASS;
        for (int i = 0; i < t.n; i++) {
            float[] c = dirAt(t, t.centerAt[i]);
            int k0 = t.cornerAt[i], kn = t.cornerCount[i];
            for (int k = 0; k < kn; k++) {
                float[] a = dirAt(t, k0 + k), b = dirAt(t, k0 + (k + 1) % kn);
                // 扇形三角形 (c, a, b) 再切成 COAT_SUB² 個小三角形
                for (int u = 0; u < COAT_SUB; u++) {
                    for (int v = 0; v < COAT_SUB - u; v++) {
                        tri.add(bary(c, a, b, u, v)); tri.add(bary(c, a, b, u + 1, v)); tri.add(bary(c, a, b, u, v + 1));
                        triTile.add(i);
                        if (u + v < COAT_SUB - 1) {
                            tri.add(bary(c, a, b, u + 1, v)); tri.add(bary(c, a, b, u + 1, v + 1)); tri.add(bary(c, a, b, u, v + 1));
                            triTile.add(i);
                        }
                    }
                }
                // 接縫：沿邊 a→b 切 SEAM_SEG 段，內緣往磁磚中心縮 SEAM_FRAC
                for (int g = 0; g < SEAM_SEG; g++) {
                    float f0 = g / (float) SEAM_SEG, f1 = (g + 1) / (float) SEAM_SEG;
                    float[] p0 = slerp(a, b, f0), p1 = slerp(a, b, f1);
                    seam.add(p0); seam.add(p1); seam.add(slerp(p1, c, SEAM_FRAC)); seam.add(slerp(p0, c, SEAM_FRAC));
                    seamTile.add(i);
                }
            }
        }
        COAT_REST = shellPoints(tri);
        SEAM_REST = shellPoints(seam);
        COAT_TILE = triTile.stream().mapToInt(Integer::intValue).toArray();
        SEAM_TILE = seamTile.stream().mapToInt(Integer::intValue).toArray();
    }

    private static float[] dirAt(Tiles t, int v) { return new float[]{t.dir[v * 3], t.dir[v * 3 + 1], t.dir[v * 3 + 2]}; }

    private static float[] bary(float[] c, float[] a, float[] b, int u, int v) {
        float fu = u / (float) COAT_SUB, fv = v / (float) COAT_SUB, fc = 1f - fu - fv;
        float[] p = {c[0] * fc + a[0] * fu + b[0] * fv, c[1] * fc + a[1] * fu + b[1] * fv, c[2] * fc + a[2] * fu + b[2] * fv};
        normalize(p);
        return p;
    }

    private static float[] slerp(float[] a, float[] b, float f) {
        float[] p = {a[0] + (b[0] - a[0]) * f, a[1] + (b[1] - a[1]) * f, a[2] + (b[2] - a[2]) * f};
        normalize(p);
        return p;
    }

    private static float[] shellPoints(List<float[]> dirs) {
        float[] out = new float[dirs.size() * 3], tmp = new float[3];
        for (int i = 0; i < dirs.size(); i++) {
            float[] d = dirs.get(i);
            toShell(d[0], d[1], d[2], COAT_LIFT, tmp);
            System.arraycopy(tmp, 0, out, i * 3, 3);
        }
        return out;
    }

    /** 每片磁磚（變形後）的平面法線，out = n×3。 */
    private static void tileNormals(float[] pos, float[] out) {
        Tiles t = GLASS;
        for (int i = 0; i < t.n; i++) {
            int c = t.centerAt[i] * 3, k0 = t.cornerAt[i], kn = t.cornerCount[i];
            float nx = 0, ny = 0, nz = 0;
            for (int k = 0; k < kn; k++) {
                int a = (k0 + k) * 3, b = (k0 + (k + 1) % kn) * 3;
                float ax = pos[a] - pos[c], ay = pos[a + 1] - pos[c + 1], az = pos[a + 2] - pos[c + 2];
                float bx = pos[b] - pos[c], by = pos[b + 1] - pos[c + 1], bz = pos[b + 2] - pos[c + 2];
                nx += ay * bz - az * by; ny += az * bx - ax * bz; nz += ax * by - ay * bx;
            }
            float l = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (l < 1e-6f) l = 1f;
            out[i * 3] = nx / l; out[i * 3 + 1] = ny / l; out[i * 3 + 2] = nz / l;
        }
    }

    /**
     * Mosaic 當 Largo 副種族：主種族身體表面貼一層虹彩磁磚花紋＋淡白接縫（RenderTypes.entityTranslucent(WHITE)）。
     * 大小和主種族的外殼一樣（只浮出 1.2%）。
     */
    public static void emitCoat(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                float toCamX, float toCamY, float toCamZ, int light, int overlay, float[] baseRgb) {
        float[] gpos = new float[GLASS.rest.length];
        SlimeBodyMesh.deform(GLASS.rest, shellP, SlimeBodyMesh.Shape.STANDARD, gpos);
        float[] tn = new float[GLASS.n * 3];
        tileNormals(gpos, tn);
        float[] tcol = new float[GLASS.n * 3], ta = new float[GLASS.n], col = new float[3];
        for (int i = 0; i < GLASS.n; i++) {
            float nd = tn[i * 3] * toCamX + tn[i * 3 + 1] * toCamY + tn[i * 3 + 2] * toCamZ;
            float nv = Math.abs(nd);
            iridColor(nv, ((i * 7919) % 13) / 13f, col);
            // 用主種族自己的顏色染虹彩，透明度平均、不在邊緣變白（邊緣變白會像外面多一層玻璃，主體看起來變小）
            for (int c = 0; c < 3; c++) tcol[i * 3 + c] = baseRgb[c] * 0.55f + col[c] * 0.45f;
            ta[i] = (nd > 0 ? 0.16f : 0.0f);
        }
        float[] pos = new float[COAT_REST.length];
        SlimeBodyMesh.deform(COAT_REST, shellP, SlimeBodyMesh.Shape.STANDARD, pos);
        float[] n = new float[3], c = new float[3];
        for (int q = 0; q < COAT_TILE.length; q++) {
            int i = COAT_TILE[q], o = q * 9;
            if (ta[i] <= 0f) continue;   // 背面不畫（也不寫深度）
            System.arraycopy(tn, i * 3, n, 0, 3);
            System.arraycopy(tcol, i * 3, c, 0, 3);
            put(pose, vc, pos[o], pos[o + 1], pos[o + 2], c, ta[i], n, light, overlay);
            put(pose, vc, pos[o + 3], pos[o + 4], pos[o + 5], c, ta[i], n, light, overlay);
            put(pose, vc, pos[o + 6], pos[o + 7], pos[o + 8], c, ta[i], n, light, overlay);
            put(pose, vc, pos[o + 6], pos[o + 7], pos[o + 8], c, ta[i], n, light, overlay);
        }
        float[] spos = new float[SEAM_REST.length];
        SlimeBodyMesh.deform(SEAM_REST, shellP, SlimeBodyMesh.Shape.STANDARD, spos);
        float[] white = {0.93f, 0.94f, 1f};
        for (int q = 0; q < SEAM_TILE.length; q++) {
            int i = SEAM_TILE[q], o = q * 12;
            System.arraycopy(tn, i * 3, n, 0, 3);
            float nd = n[0] * toCamX + n[1] * toCamY + n[2] * toCamZ;
            if (nd <= 0) continue;
            float ea = 0.42f;
            for (int v = 0; v < 4; v++) put(pose, vc, spos[o + v * 3], spos[o + v * 3 + 1], spos[o + v * 3 + 2], white, ea, n, light, overlay);
        }
    }

    /** 玻璃殼的面數（PR 說明用）：每片 n 邊形 = n 個三角形＋n 條接縫。 */
    public static int glassTriangles() {
        int t = 0;
        for (int i = 0; i < GLASS.n; i++) t += GLASS.cornerCount[i];
        return t;
    }

    public static int jellyTriangles() {
        int t = 0;
        for (int i = 0; i < JELLY.n; i++) t += JELLY.cornerCount[i];
        return t;
    }

    /** 世界座標的「實體 → 鏡頭」向量轉成模型座標（身體轉了 rotDeg）的單位向量。 */
    public static float[] toCamLocal(double cx, double cy, double cz, float rotDeg) {
        double len = Math.sqrt(cx * cx + cy * cy + cz * cz);
        double ux = len > 1.0e-6D ? cx / len : 0.0D, uy = len > 1.0e-6D ? cy / len : 0.0D, uz = len > 1.0e-6D ? cz / len : 1.0D;
        double r = Math.toRadians(rotDeg);
        return new float[]{(float) (ux * Math.cos(r) - uz * Math.sin(r)), (float) uy, (float) (ux * Math.sin(r) + uz * Math.cos(r))};
    }

    // ---- 送出頂點 ----------------------------------------------------------------------

    /**
     * 裡面的果凍：RenderTypes.entityCutout(WHITE)，不透明、頂點色漸層。
     * @param tint 副種族顏色（Largo 時混 40%），null = 純 Mosaic
     */
    public static void emitJelly(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                 int light, int overlay, float[] tint) {
        Tiles t = JELLY;
        float[] pos = new float[t.rest.length];
        SlimeBodyMesh.deform(t.rest, shellP, SlimeBodyMesh.Shape.STANDARD, pos);
        float[] col = new float[t.rest.length];
        for (int v = 0; v < t.rest.length / 3; v++) {
            float h = SlimeBodyMesh.clamp(t.rest[v * 3 + 1] / 11f, 0f, 1f);
            jellyColor(h, col, v * 3);
            if (tint != null) {
                for (int c = 0; c < 3; c++) col[v * 3 + c] = col[v * 3 + c] * 0.72f + tint[c] * 0.28f;   // 混太多會變土黃
            }
        }
        for (int i = 0; i < t.n; i++) {
            int c = t.centerAt[i], k0 = t.cornerAt[i], kn = t.cornerCount[i];
            for (int k = 0; k < kn; k++) {
                int a = k0 + k, b = k0 + (k + 1) % kn;
                putJellyVertex(pose, vc, pos, col, t.dir, c, light, overlay);
                putJellyVertex(pose, vc, pos, col, t.dir, a, light, overlay);
                putJellyVertex(pose, vc, pos, col, t.dir, b, light, overlay);
                putJellyVertex(pose, vc, pos, col, t.dir, b, light, overlay);
            }
        }
    }

    /**
     * 玻璃磁磚＋接縫：RenderTypes.entityTranslucent(WHITE)（不剔除，背面的磁磚也看得到，像實機圖）。
     * @param toCam  模型座標裡指向鏡頭的單位向量（算虹彩、正面透明度）
     * @param alphaMul 整體透明度倍率（Mosaic 當 Largo 副種族時 &lt; 1）
     * @param scale  以原點縮放（副種族時略大於 1，蓋在主種族的身體外面）
     */
    public static void emitGlass(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Params shellP,
                                 float toCamX, float toCamY, float toCamZ, int light, int overlay,
                                 float alphaMul, float scale) {
        Tiles t = GLASS;
        float[] pos = new float[t.rest.length];
        SlimeBodyMesh.deform(t.rest, shellP, SlimeBodyMesh.Shape.STANDARD, pos);
        if (scale != 1f) {
            for (int i = 0; i < pos.length; i++) pos[i] *= scale;
        }
        float[] n = new float[3], col = new float[3];
        for (int i = 0; i < t.n; i++) {
            int c = t.centerAt[i] * 3, k0 = t.cornerAt[i], kn = t.cornerCount[i];
            // 平面法線（每片磁磚一個 → 刻面感）
            n[0] = n[1] = n[2] = 0;
            for (int k = 0; k < kn; k++) {
                int a = (k0 + k) * 3, b = (k0 + (k + 1) % kn) * 3;
                float ax = pos[a] - pos[c], ay = pos[a + 1] - pos[c + 1], az = pos[a + 2] - pos[c + 2];
                float bx = pos[b] - pos[c], by = pos[b + 1] - pos[c + 1], bz = pos[b + 2] - pos[c + 2];
                n[0] += ay * bz - az * by; n[1] += az * bx - ax * bz; n[2] += ax * by - ay * bx;
            }
            float nl = (float) Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]);
            if (nl < 1e-6f) continue;
            n[0] /= nl; n[1] /= nl; n[2] /= nl;
            float nd = n[0] * toCamX + n[1] * toCamY + n[2] * toCamZ;
            float nv = Math.abs(nd);
            boolean facing = nd > 0;
            float spec = n[0] * SPEC_DIR[0] + n[1] * SPEC_DIR[1] + n[2] * SPEC_DIR[2];
            spec = spec > 0 ? (float) Math.pow(spec, 24) : 0f;
            float flash = (i * 37) % 11 == 0 ? 0.55f : 0f;   // 少數磁磚剛好反到天光，整片泛白
            iridColor(nv, ((i * 7919) % 13) / 13f, col);
            for (int q = 0; q < 3; q++) col[q] = Math.min(1f, col[q] + spec + flash * 0.5f);
            float a = (0.14f + 0.55f * (float) Math.pow(1f - nv, 1.2f) + 0.6f * spec + flash) * (facing ? 1f : 0.45f);
            a = Math.min(0.92f, a) * alphaMul;
            for (int k = 0; k < kn; k++) {
                int ia = (k0 + k) * 3, ib = (k0 + (k + 1) % kn) * 3;
                put(pose, vc, pos[c], pos[c + 1], pos[c + 2], col, a, n, light, overlay);
                put(pose, vc, pos[ia], pos[ia + 1], pos[ia + 2], col, a, n, light, overlay);
                put(pose, vc, pos[ib], pos[ib + 1], pos[ib + 2], col, a, n, light, overlay);
                put(pose, vc, pos[ib], pos[ib + 1], pos[ib + 2], col, a, n, light, overlay);
            }
            // 接縫：沿每條邊往磁磚中心內縮一條白色亮帶，略浮出磁磚面
            float ea = (facing ? 0.45f : 0.15f) * alphaMul;
            float[] white = {0.93f, 0.94f, 1f};
            float lift = 0.015f;
            for (int k = 0; k < kn; k++) {
                int ia = (k0 + k) * 3, ib = (k0 + (k + 1) % kn) * 3;
                float mx = (pos[ia] + pos[ib]) * 0.5f - pos[c], my = (pos[ia + 1] + pos[ib + 1]) * 0.5f - pos[c + 1], mz = (pos[ia + 2] + pos[ib + 2]) * 0.5f - pos[c + 2];
                float md = (float) Math.sqrt(mx * mx + my * my + mz * mz);
                if (md < 1e-4f) continue;
                float s = Math.min(0.45f, SEAM_W / md);
                float ax = pos[ia] + n[0] * lift, ay = pos[ia + 1] + n[1] * lift, az = pos[ia + 2] + n[2] * lift;
                float bx = pos[ib] + n[0] * lift, by = pos[ib + 1] + n[1] * lift, bz = pos[ib + 2] + n[2] * lift;
                float cx = pos[c] + n[0] * lift, cy = pos[c + 1] + n[1] * lift, cz = pos[c + 2] + n[2] * lift;
                put(pose, vc, ax, ay, az, white, ea, n, light, overlay);
                put(pose, vc, bx, by, bz, white, ea, n, light, overlay);
                put(pose, vc, bx + (cx - bx) * s, by + (cy - by) * s, bz + (cz - bz) * s, white, ea, n, light, overlay);
                put(pose, vc, ax + (cx - ax) * s, ay + (cy - ay) * s, az + (cz - az) * s, white, ea, n, light, overlay);
            }
        }
    }

    private static void put(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float[] col, float a,
                            float[] n, int light, int overlay) {
        vc.addVertex(pose, x, y, z).setColor(col[0], col[1], col[2], a).setUv(0.5f, 0.5f)
          .setOverlay(overlay).setLight(light).setNormal(pose, n[0], n[1], n[2]);
    }

    private static void putJellyVertex(PoseStack.Pose pose, VertexConsumer vc, float[] pos, float[] col, float[] dir,
                                       int v, int light, int overlay) {
        int i = v * 3;
        vc.addVertex(pose, pos[i], pos[i + 1], pos[i + 2]).setColor(col[i], col[i + 1], col[i + 2], 1f).setUv(0.5f, 0.5f)
          .setOverlay(overlay).setLight(light).setNormal(pose, dir[i], dir[i + 1], dir[i + 2]);
    }

    static void jellyColor(float h, float[] out, int o) {
        float[] lo = JELLY_STOPS[0], hi = JELLY_STOPS[JELLY_STOPS.length - 1];
        for (int s = 0; s < JELLY_STOPS.length - 1; s++) {
            if (h <= JELLY_STOPS[s + 1][0]) { lo = JELLY_STOPS[s]; hi = JELLY_STOPS[s + 1]; break; }
        }
        float t = hi[0] > lo[0] ? SlimeBodyMesh.clamp((h - lo[0]) / (hi[0] - lo[0]), 0f, 1f) : 0f;
        for (int c = 0; c < 3; c++) out[o + c] = lo[c + 1] * (1 - t) + hi[c + 1] * t;
    }

    /** 越斜看顏色越濃（淡紫→粉→淡青→薰衣草→香檳），正對時偏珍珠白。 */
    static void iridColor(float nv, float seed, float[] out) {
        float t = ((1f - nv) * 2.2f + seed * 1.7f) % IRID.length;
        int i = (int) t;
        float f = t - i;
        float[] a = IRID[i % IRID.length], b = IRID[(i + 1) % IRID.length];
        float w = 0.30f * nv;
        for (int c = 0; c < 3; c++) out[c] = (a[c] * (1 - f) + b[c] * f) * (1 - w) + w;
    }

    // ---- Goldberg 多面體 ----------------------------------------------------------------

    static Tiles build(int freq, float k) {
        float t = (1f + (float) Math.sqrt(5)) / 2f;
        float[][] ico = {{-1, t, 0}, {1, t, 0}, {-1, -t, 0}, {1, -t, 0}, {0, -1, t}, {0, 1, t}, {0, -1, -t}, {0, 1, -t},
                {t, 0, -1}, {t, 0, 1}, {-t, 0, -1}, {-t, 0, 1}};
        int[][] faces = {{0, 11, 5}, {0, 5, 1}, {0, 1, 7}, {0, 7, 10}, {0, 10, 11}, {1, 5, 9}, {5, 11, 4}, {11, 10, 2},
                {10, 7, 6}, {7, 1, 8}, {3, 9, 4}, {3, 4, 2}, {3, 2, 6}, {3, 6, 8}, {3, 8, 9}, {4, 9, 5}, {2, 4, 11},
                {6, 2, 10}, {8, 6, 7}, {9, 8, 1}};
        for (float[] v : ico) normalize(v);
        // 轉一下讓頂點 0 正朝上 → 對偶後頭頂正中是一片五邊形
        float[][] rot = rotationTo(ico[0], new float[]{0, 1, 0});
        for (int i = 0; i < ico.length; i++) ico[i] = mul(rot, ico[i]);

        // 1. 測地球：每個面細分 freq 次
        List<float[]> verts = new ArrayList<>();
        Map<Long, Integer> index = new HashMap<>();
        List<int[]> tris = new ArrayList<>();
        for (int[] f : faces) {
            float[] A = ico[f[0]], B = ico[f[1]], C = ico[f[2]];
            int[][] grid = new int[freq + 1][freq + 1];
            for (int i = 0; i <= freq; i++) {
                for (int j = 0; j <= freq - i; j++) {
                    int kk = freq - i - j;
                    float[] p = {(A[0] * i + B[0] * j + C[0] * kk) / freq, (A[1] * i + B[1] * j + C[1] * kk) / freq,
                            (A[2] * i + B[2] * j + C[2] * kk) / freq};
                    normalize(p);
                    long key = (Math.round(p[0] * 10000) + 20000L) * 1_000_000_000L
                            + (Math.round(p[1] * 10000) + 20000L) * 100_000L + (Math.round(p[2] * 10000) + 20000L);
                    Integer id = index.get(key);
                    if (id == null) { id = verts.size(); verts.add(p); index.put(key, id); }
                    grid[i][j] = id;
                }
            }
            for (int i = 0; i < freq; i++) {
                for (int j = 0; j < freq - i; j++) {
                    tris.add(new int[]{grid[i][j], grid[i + 1][j], grid[i][j + 1]});
                    if (i + j < freq - 1) tris.add(new int[]{grid[i + 1][j], grid[i + 1][j + 1], grid[i][j + 1]});
                }
            }
        }
        // 2. 對偶：每個測地頂點 = 一片磁磚，角點 = 周圍小三角形的重心（依外側看逆時針排）
        List<List<Integer>> around = new ArrayList<>();
        for (int i = 0; i < verts.size(); i++) around.add(new ArrayList<>());
        float[][] cent = new float[tris.size()][];
        for (int ti = 0; ti < tris.size(); ti++) {
            int[] tr = tris.get(ti);
            float[] a = verts.get(tr[0]), b = verts.get(tr[1]), c = verts.get(tr[2]);
            float[] m = {(a[0] + b[0] + c[0]) / 3, (a[1] + b[1] + c[1]) / 3, (a[2] + b[2] + c[2]) / 3};
            normalize(m);
            cent[ti] = m;
            for (int v : tr) around.get(v).add(ti);
        }
        int n = verts.size();
        int total = 0;
        for (List<Integer> l : around) total += l.size();
        float[] dir = new float[(n + total) * 3];
        int[] centerAt = new int[n], cornerAt = new int[n], cornerCount = new int[n];
        int w = 0;
        for (int vi = 0; vi < n; vi++) {
            float[] p = verts.get(vi);
            float[] u = cross(p, new float[]{0.31f, 0.77f, 0.55f});
            normalize(u);
            float[] ww = cross(p, u);
            List<Integer> l = around.get(vi);
            Integer[] order = l.toArray(new Integer[0]);
            java.util.Arrays.sort(order, (x, y) -> Float.compare(angle(cent[x], p, u, ww), angle(cent[y], p, u, ww)));
            centerAt[vi] = w;
            System.arraycopy(p, 0, dir, w * 3, 3);
            w++;
            cornerAt[vi] = w;
            cornerCount[vi] = order.length;
            for (Integer ti : order) {
                System.arraycopy(cent[ti], 0, dir, w * 3, 3);
                w++;
            }
        }
        float[] rest = new float[dir.length];
        float[] tmp = new float[3];
        for (int i = 0; i < dir.length; i += 3) {
            toShell(dir[i], dir[i + 1], dir[i + 2], k, tmp);
            System.arraycopy(tmp, 0, rest, i, 3);
        }
        return new Tiles(n, centerAt, cornerAt, cornerCount, rest, dir);
    }

    /** 單位方向 → 標準外殼上的點（k &lt; 1 往中心縮）。 */
    static void toShell(float dx, float dy, float dz, float k, float[] out) {
        float m = Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
        float[] lo = {-6, 0, -6}, hi = {6, 12, 6};
        SlimeBodyMesh.roundPoint(CENTER[0] + dx / m * 6f, CENTER[1] + dy / m * 6f, CENTER[2] + dz / m * 6f,
                lo, hi, SlimeBodyMesh.RADII_SHELL, out);
        for (int c = 0; c < 3; c++) out[c] = CENTER[c] + (out[c] - CENTER[c]) * k;
    }

    private static float angle(float[] c, float[] p, float[] u, float[] w) {
        float dx = c[0] - p[0], dy = c[1] - p[1], dz = c[2] - p[2];
        return (float) Math.atan2(dx * w[0] + dy * w[1] + dz * w[2], dx * u[0] + dy * u[1] + dz * u[2]);
    }

    private static float[][] rotationTo(float[] a, float[] b) {
        float[] ax = cross(a, b);
        float s = (float) Math.sqrt(ax[0] * ax[0] + ax[1] * ax[1] + ax[2] * ax[2]);
        float c = a[0] * b[0] + a[1] * b[1] + a[2] * b[2];
        if (s < 1e-6f) return new float[][]{{1, 0, 0}, {0, 1, 0}, {0, 0, 1}};
        ax[0] /= s; ax[1] /= s; ax[2] /= s;
        float[][] K = {{0, -ax[2], ax[1]}, {ax[2], 0, -ax[0]}, {-ax[1], ax[0], 0}};
        float[][] R = new float[3][3];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                float kk = 0;
                for (int m = 0; m < 3; m++) kk += K[i][m] * K[m][j];
                R[i][j] = (i == j ? 1 : 0) + K[i][j] * s + kk * (1 - c);
            }
        }
        return R;
    }

    private static float[] mul(float[][] R, float[] v) {
        return new float[]{R[0][0] * v[0] + R[0][1] * v[1] + R[0][2] * v[2],
                R[1][0] * v[0] + R[1][1] * v[1] + R[1][2] * v[2],
                R[2][0] * v[0] + R[2][1] * v[1] + R[2][2] * v[2]};
    }

    private static float[] cross(float[] a, float[] b) {
        return new float[]{a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0]};
    }

    private static void normalize(float[] v) {
        float l = (float) Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]);
        v[0] /= l; v[1] /= l; v[2] /= l;
    }

    private static float[] norm(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return new float[]{x / l, y / l, z / l};
    }
}
