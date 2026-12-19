package com.pryuan.mcslime.client.render.grass;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Crop plants (GPU, user 2026-12-19: 「要有大有小，有斜的有略倒的，且要有連貫性」): sizes and leans vary, a few lie over,
 * and next-door plants are more alike than plants far apart. A plant alone in its block stands upright
 * (「單一株作物就擺好不要斜放」).
 */
class PlantPoseTest {
    @Test
    void sizesAndLeansVaryButNeighboursMatch() {
        float minS = 9, maxS = 0, near = 0, far = 0;
        int lying = 0, n = 0;
        for (int x = 0; x < 120; x++) {
            for (int z = 0; z < 120; z++) {
                float[] single = SwayingPlants.plantPose(x, z, 0, 0, 0, false);
                assertTrue(single[3] == 0.0F && single[5] == 0.0F, "a single plant leans or turns");
                float[] p = SwayingPlants.plantPose(x, z, 0, 0, 0, true);
                float deg = (float) Math.toDegrees(Math.atan2(p[3], p[4]));
                assertTrue(deg >= 0 && deg <= 50, "leans too far: " + deg);
                assertTrue(p[0] >= 0.62F && p[0] <= 1.0F, "size out of range: " + p[0]);
                assertTrue(single[0] >= 0.62F && single[0] <= 1.25F, "single size out of range: " + single[0]);
                minS = Math.min(minS, single[0]);
                maxS = Math.max(maxS, single[0]);
                if (deg > 24) lying++;
                near += Math.abs(single[0] - SwayingPlants.plantPose(x + 1, z, 0, 0, 0, false)[0]);
                far += Math.abs(single[0] - SwayingPlants.plantPose(x + 37, z + 53, 0, 0, 0, false)[0]);
                n++;
                float[] b = SwayingPlants.plantPose(x, z, 1, 0.25F, -0.25F, true);
                assertTrue(b[0] <= 1.0F, "a bunched plant grew past its quarter");
            }
        }
        assertTrue(maxS - minS > 0.35F, "sizes barely vary: " + minS + ".." + maxS);
        assertTrue(lying > n / 25 && lying < n / 3, "lying-over plants: " + lying + "/" + n);
        assertTrue(near * 1.6F < far, "neighbours no more alike than strangers: " + near / n + " vs " + far / n);
    }
}
