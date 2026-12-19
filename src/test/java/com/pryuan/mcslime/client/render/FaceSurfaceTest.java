package com.pryuan.mcslime.client.render;

import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 協調 #6（史萊姆太多會卡）：臉改用每隻一份的 FaceSurface 快取後，貼到外殼上的每個點都要和原本的 facePoint 逐位元相同，
 * 外觀才不會變。隨機的臉座標、外殼參數、體型、dz 和 lift，重複點（快取命中）和換幀（begin）都要對。
 */
class FaceSurfaceTest {
    @Test
    void cachedFaceSurfaceMatchesFacePointBitForBit() {
        Random rnd = new Random(20261219L);
        SlimeBodyMesh.FaceSurface fs = new SlimeBodyMesh.FaceSurface();
        float[] got = new float[3], want = new float[3];
        int checked = 0;
        for (int frame = 0; frame < 60; frame++) {
            SlimeBodyMesh.Params bp = new SlimeBodyMesh.Params(rnd.nextFloat() * 0.4f - 0.1f, rnd.nextFloat() * 0.5f - 0.2f,
                    rnd.nextFloat(), rnd.nextFloat() * 100f, rnd.nextFloat() * 0.05f);
            SlimeBodyMesh.Shape shape = SlimeBodyMesh.Shape.values()[frame % SlimeBodyMesh.Shape.values().length];
            float lift = (frame % 3 == 0) ? 0.6f : 0.0f;
            SlimeFace.Surface surface = fs.begin(bp, shape).lifted(lift);
            float[][] pts = new float[3000][];   // 不少於初始容量，會觸發擴充；一半是重複的點
            for (int i = 0; i < pts.length; i++) {
                pts[i] = (i % 2 == 1) ? pts[rnd.nextInt(i)] : new float[]{rnd.nextFloat() * 14f - 7f, rnd.nextFloat() * 14f - 7f};
            }
            for (float[] pt : pts) {
                float dz = 0.06f + rnd.nextInt(13) * 0.012f;
                surface.map(pt[0], pt[1], dz, got);
                SlimeBodyMesh.facePoint(pt[0], pt[1], dz + lift, bp, shape, want);
                for (int k = 0; k < 3; k++) {
                    assertEquals(Float.floatToRawIntBits(want[k]), Float.floatToRawIntBits(got[k]),
                            () -> "point differs: shape " + shape + " fx " + pt[0] + " fy " + pt[1]);
                }
                checked++;
            }
        }
        assertEquals(60 * 3000, checked);
    }
}
