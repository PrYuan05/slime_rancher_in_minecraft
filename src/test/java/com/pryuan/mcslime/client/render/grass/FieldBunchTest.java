package com.pryuan.mcslime.client.render.grass;

import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Farmland bunches (GPU only): two or three plants a block, none overlapping, none leaving the block. */
class FieldBunchTest {
    @Test
    void plantsNeverOverlapOrLeaveTheBlock() {
        for (float half : new float[]{0.2F, 0.23F, 0.27F, 0.32F, 0.45F}) {
            for (long seed = 0; seed < 2000; seed++) {
                float[][] b = SwayingPlants.bunch(seed * 7919L, half);
                assertTrue(b.length == 2 || b.length == 3, "2 or 3 plants");
                for (int i = 0; i < b.length; i++) {
                    float r = half * b[i][2];
                    // a turned plant reaches at most r out along each axis (quarter turns keep it a square of side 2r)
                    assertTrue(Math.abs(b[i][0]) + r <= 0.5F + 1e-4F && Math.abs(b[i][1]) + r <= 0.5F + 1e-4F,
                            "plant leaves its block: seed " + seed + " half " + half);
                    for (int j = i + 1; j < b.length; j++) {
                        float rj = half * b[j][2];
                        boolean apart = Math.abs(b[i][0] - b[j][0]) >= r + rj - 1e-4F || Math.abs(b[i][1] - b[j][1]) >= r + rj - 1e-4F;
                        assertTrue(apart, "plants overlap: seed " + seed + " half " + half);
                    }
                }
            }
        }
    }
}
