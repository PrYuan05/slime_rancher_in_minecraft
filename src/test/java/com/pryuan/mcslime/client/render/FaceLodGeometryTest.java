package com.pryuan.mcslime.client.render;

import com.pryuan.mcslime.slime.SlimeSpecies;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 遠處的臉（協調 #6）：大塊貼花從 4×4 改切 2×2 後，每一小塊畫出來的平面（GPU 用 0-1-2、2-3-0 兩個三角形）和真正的曲面差多少。
 * 全部物種 × 全部表情 × LOD 開關，逐層記錄最多「往外凸」和「往內陷」多少（沿表面法線，模型像素）。
 * 上下層不換位置的條件：任何下層最多外凸 + 任何上層最多內陷 &lt; 兩層的間距（層數差 × LAYER_DZ）；
 * 最底層內陷要小於 FACE_Z（不陷進身體）。用最壞情況相加（不管兩塊是不是疊在同一個位置），比實際嚴格。
 */
class FaceLodGeometryTest {
    private static final int LAYERS = SlimeFace.L_GLINT + 1;

    @Test
    void farSubdivisionKeepsFaceLayersApart() {
        float[][] bulge = new float[5][LAYERS], sink = new float[5][LAYERS], colErr = new float[5][LAYERS];
        float[][] cc4 = new float[4][4];
        boolean[] present = new boolean[LAYERS];
        float[] t = new float[6], a = new float[3], b = new float[3], c = new float[3], d = new float[3], tp = new float[3], tn = new float[3];
        for (SlimeSpecies sp : SlimeSpecies.values()) {
            SlimeBodyMesh.Shape shape = SlimeBodyMesh.Style.forSpecies(sp, false).shape();
            SlimeFace.Palette pal = SlimeFace.Palette.forSpecies(sp);
            float lift = shape == SlimeBodyMesh.Shape.SABER ? 0.6f : 0.0f;
            SlimeFace.Surface s = new SlimeBodyMesh.FaceSurface().begin(SlimeBodyMesh.Params.REST, shape).lifted(lift);
            for (SlimeFace.Expr ex : SlimeFace.Expr.values()) {
                for (boolean lod : new boolean[]{false, true}) {
                    List<float[]> quads = SlimeFace.build(ex.params, pal, lod, false, true, sp == SlimeSpecies.SABER || sp == SlimeSpecies.HUNTER,
                            SlimeFace.hasCatEars(pal));
                    for (float[] q : quads) {
                        int layer = (int) q[0];
                        present[layer] = true;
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
                                    // 正面 a-b-c、c-d-a（對角線 a–c）；雙面的背面倒著送 d-c-b、b-a-d（對角線 b–d），兩種都算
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
                                    bulge[slot][layer] = Math.max(bulge[slot][layer], Math.max(devAC, devBD));
                                    // 顏色：GPU 在三角形上線性內插，和原本貼花的雙線性顏色差幾階（0-255）
                                    for (int k = 0; k < 4; k++) {
                                        float ca = cc4[0][k], cb = cc4[1][k], cc = cc4[2][k], cd = cc4[3][k];
                                        float ac = u >= v ? ca + u * (cb - ca) + v * (cc - cb) : ca + u * (cc - cd) + v * (cd - ca);
                                        float bd = u + v <= 1f ? ca + u * (cb - ca) + v * (cd - ca) : cc + (1f - u) * (cd - cc) + (1f - v) * (cb - cc);
                                        float e = Math.max(Math.abs(ac - t[2 + k]), Math.abs(bd - t[2 + k])) * 255f;
                                        colErr[slot][layer] = Math.max(colErr[slot][layer], e);
                                    }
                                    sink[slot][layer] = Math.max(sink[slot][layer], -Math.min(devAC, devBD));
                                }
                            }
                        }
                    }
                }
            }
        }
        StringBuilder rep = new StringBuilder("layer  near(4x4) bulge/sink   far(2x2) bulge/sink   (model px)   colour error near/far (0-255)\n");
        for (int l = 0; l < LAYERS; l++) {
            if (!present[l]) continue;
            rep.append(String.format("%5d  %.4f / %.4f        %.4f / %.4f              %.2f / %.2f%n", l, bulge[4][l], sink[4][l], bulge[2][l], sink[2][l],
                    colErr[4][l], colErr[2][l]));
        }
        System.out.println(rep);
        int lowest = -1;
        for (int l = 0; l < LAYERS && lowest < 0; l++) if (present[l]) lowest = l;
        assertTrue(sink[2][lowest] < SlimeFace.FACE_Z, "lowest face layer sinks into the body\n" + rep);
        for (int lo = 0; lo < LAYERS; lo++) {
            for (int hi = lo + 1; hi < LAYERS; hi++) {
                if (!present[lo] || !present[hi]) continue;
                float gap = (hi - lo) * SlimeFace.LAYER_DZ;
                float far = bulge[2][lo] + sink[2][hi];
                assertTrue(far < gap, String.format("layers %d/%d could swap at a distance: %.4f >= gap %.4f%n%s", lo, hi, far, gap, rep));
            }
        }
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
