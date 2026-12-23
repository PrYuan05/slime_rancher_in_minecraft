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

    private static boolean same(List<float[]> a, List<float[]> b) {
        if (a.size() != b.size()) return false;
        for (int i = 0; i < a.size(); i++) if (!Arrays.equals(a.get(i), b.get(i))) return false;
        return true;
    }
}
