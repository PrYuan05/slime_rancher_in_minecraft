package com.pryuan.mcslime.client.render;

import com.pryuan.mcslime.slime.SlimeSpecies;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 遠處的臉（協調 #6；使用者：近距離原樣、遠距離再改）：大塊貼花從 4×4 改切 2×2 後，每一小塊畫出來的平面
 * （GPU 用 0-1-2、2-3-0 兩個三角形；雙面的背面倒著送，對角線換邊，兩種都算）和真正的曲面差多少。
 * 逐物種 × 全部表情（身體用 Params.REST），記每層最多「往內陷」多少（沿表面法線，模型像素），以及漸層顏色差幾階。
 * 會切粗的物種（FaceSurface.farAllowed）要過兩條：
 * 1. 多陷下去的量在門檻距離（FACE_LOD_BLOCKS × 體型）、1080p、FOV 70 的畫面上小於 1 個像素（和體型無關：陷的量和距離都跟著體型放大）；
 * 2. 比近處多陷進身體（下陷超過 FACE_Z + 層高 + 抬高的部分）的量，在同一個畫面上小於半個像素
 *    （2026-12-19 量到最多 Sloomber 嘴 0.143 模型像素 = 0.43 像素；拍照比對看不出來）。
 */
class FaceLodGeometryTest {
    private static final int LAYERS = SlimeFace.L_GLINT + 1;
    /** 1080p、垂直 FOV 70°：距離 D 格時每格約 771 / D 個像素；模型像素 = 1/16 格 × 體型，距離 = FACE_LOD_BLOCKS × 體型。 */
    private static final double PX_PER_MODEL_PX = 1080.0 / (2.0 * Math.tan(Math.toRadians(35.0))) / 16.0 / SlimeBodyRenderer.FACE_LOD_BLOCKS;

    @Test
    void farSubdivisionStaysUnderAPixel() {
        float[] t = new float[6], a = new float[3], b = new float[3], c = new float[3], d = new float[3], tp = new float[3], tn = new float[3];
        float[][] cc4 = new float[4][4];
        StringBuilder rep = new StringBuilder(String.format("threshold %.0f blocks x size; extra sink -> px at 1080p = x %.2f%n",
                SlimeBodyRenderer.FACE_LOD_BLOCKS, PX_PER_MODEL_PX));
        rep.append("species       shape      far  sink near/far (model px): shade      blush      mouth      tongue     smoke    | worst extra px  colour n/f\n");
        StringBuilder fail = new StringBuilder();
        for (SlimeSpecies sp : SlimeSpecies.values()) {
            SlimeBodyMesh.Shape shape = SlimeBodyMesh.Style.forSpecies(sp, false).shape();
            boolean farOk = SlimeBodyMesh.FaceSurface.farAllowed(shape);
            SlimeFace.Palette pal = SlimeFace.Palette.forSpecies(sp);
            float lift = shape == SlimeBodyMesh.Shape.SABER ? 0.6f : 0.0f;
            SlimeFace.Surface s = new SlimeBodyMesh.FaceSurface().begin(SlimeBodyMesh.Params.REST, shape).lifted(lift);
            float[][] sink = new float[5][LAYERS], colErr = new float[5][LAYERS];
            for (SlimeFace.Expr ex : SlimeFace.Expr.values()) {
                for (boolean lod : new boolean[]{false, true}) {
                    List<float[]> quads = SlimeFace.build(ex.params, pal, lod, false, true, sp == SlimeSpecies.SABER || sp == SlimeSpecies.HUNTER,
                            SlimeFace.hasCatEars(pal));
                    for (float[] q : quads) {
                        int layer = (int) q[0];
                        float z = SlimeFace.FACE_Z + layer * SlimeFace.LAYER_DZ;
                        for (int far = 0; far < 2; far++) {
                            int n = SlimeFace.subdivFor(q, far == 1 ? 2 : 4), slot = far == 1 ? 2 : 4;
                            for (int i = 0; i < n; i++) for (int j = 0; j < n; j++) {
                                corner(q, s, (float) i / n, (float) j / n, z, t, a, cc4[0]);
                                corner(q, s, (float) (i + 1) / n, (float) j / n, z, t, b, cc4[1]);
                                corner(q, s, (float) (i + 1) / n, (float) (j + 1) / n, z, t, c, cc4[2]);
                                corner(q, s, (float) i / n, (float) (j + 1) / n, z, t, d, cc4[3]);
                                for (int si = 1; si < 6; si++) for (int sj = 1; sj < 6; sj++) {
                                    float u = si / 6f, v = sj / 6f;
                                    bilerp(q, (i + u) / n, (j + v) / n, t);
                                    s.map(t[0], t[1], z, tp);
                                    s.map(t[0], t[1], z + 1f, tn);
                                    float devAC = 0f, devBD = 0f;
                                    for (int k = 0; k < 3; k++) {
                                        float nk = tn[k] - tp[k];
                                        float ac = u >= v ? a[k] + u * (b[k] - a[k]) + v * (c[k] - b[k])
                                                          : a[k] + u * (c[k] - d[k]) + v * (d[k] - a[k]);
                                        float bd = u + v <= 1f ? a[k] + u * (b[k] - a[k]) + v * (d[k] - a[k])
                                                               : c[k] + (1f - u) * (d[k] - c[k]) + (1f - v) * (b[k] - c[k]);
                                        devAC += (ac - tp[k]) * nk;
                                        devBD += (bd - tp[k]) * nk;
                                    }
                                    sink[slot][layer] = Math.max(sink[slot][layer], -Math.min(devAC, devBD));
                                    for (int k = 0; k < 4; k++) {
                                        float ca = cc4[0][k], cb = cc4[1][k], cc = cc4[2][k], cd = cc4[3][k];
                                        float ac = u >= v ? ca + u * (cb - ca) + v * (cc - cb) : ca + u * (cc - cd) + v * (cd - ca);
                                        float bd = u + v <= 1f ? ca + u * (cb - ca) + v * (cd - ca) : cc + (1f - u) * (cd - cc) + (1f - v) * (cb - cc);
                                        colErr[slot][layer] = Math.max(colErr[slot][layer], Math.max(Math.abs(ac - t[2 + k]), Math.abs(bd - t[2 + k])) * 255f);
                                    }
                                }
                            }
                        }
                    }
                }
            }
            float worstExtra = 0f, colN = 0f, colF = 0f;
            for (int l = 0; l < LAYERS; l++) {
                worstExtra = Math.max(worstExtra, sink[2][l] - sink[4][l]);
                colN = Math.max(colN, colErr[4][l]);
                colF = Math.max(colF, colErr[2][l]);
                float allowed = SlimeFace.FACE_Z + l * SlimeFace.LAYER_DZ + lift;
                float penNear = Math.max(0f, sink[4][l] - allowed), penFar = Math.max(0f, sink[2][l] - allowed);
                if (farOk && (penFar - penNear) * PX_PER_MODEL_PX >= 0.5) {
                    fail.append(String.format("%s layer %d sinks into the body at a distance: %.3f (near %.3f) = %.2f px%n", sp, l, penFar, penNear,
                            (penFar - penNear) * PX_PER_MODEL_PX));
                }
            }
            double px = worstExtra * PX_PER_MODEL_PX;
            if (farOk && px >= 1.0) fail.append(String.format("%s: extra sink %.3f model px = %.2f px at the threshold%n", sp, worstExtra, px));
            rep.append(String.format("%-13s %-10s %-4s %s%s%s%s%s | %.3f = %.2f px   %.1f/%.1f%n", sp, shape, farOk ? "yes" : "no",
                    pair(sink, SlimeFace.L_SHADE), pair(sink, SlimeFace.L_BLUSH), pair(sink, SlimeFace.L_MOUTH), pair(sink, SlimeFace.L_TONGUE),
                    pair(sink, SlimeFace.L_SMOKE), worstExtra, px, colN, colF));
        }
        System.out.println(rep);
        assertTrue(fail.length() == 0, fail + "\n" + rep);
    }

    private static String pair(float[][] sink, int layer) {
        return String.format("%.3f/%.3f ", sink[4][layer], sink[2][layer]);
    }

    private static void corner(float[] q, SlimeFace.Surface s, float u, float v, float z, float[] t, float[] out, float[] col) {
        bilerp(q, u, v, t);
        s.map(t[0], t[1], z, out);
        System.arraycopy(t, 2, col, 0, 4);
    }

    /** = SlimeFace.bilerp：四邊形 a→b→c→d 的雙線性內插（u 沿 a→b，v 沿 a→d）。 */
    private static void bilerp(float[] q, float u, float v, float[] out) {
        for (int k = 0; k < 6; k++) {
            float qa = q[1 + k], qb = q[7 + k], qc = q[13 + k], qd = q[19 + k];
            float ab = qa + (qb - qa) * u, dc = qd + (qc - qd) * u;
            out[k] = ab + (dc - ab) * v;
        }
    }
}
