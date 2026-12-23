package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/**
 * The rainbow halo of a radiant slime: the ordinary halo's vertices and strength, with SR2's RadiantGradient_01 running once round
 * the body and slowly on (SR2 draws it with SR/AMP/VFX/RadiantAura and SphereLightRadiant; its rainbow saturation is 0.8).
 */
final class RadiantHalo {
    /** RadiantGradient_01, every eighth of its 128 pixels; it closes on itself. */
    private static final int[] GRADIENT = {0xE92778, 0xFF6D36, 0xFFA702, 0xFFA30E, 0xFF9F1B, 0xD5AE21, 0xB8C522, 0x9BDB2B, 0x76E681, 0x51F0D8, 0x3BD4EE, 0x2CA5E7, 0x2A76E4, 0x5343F0, 0x7C0FFB, 0xB00FC7};
    private static final float SATURATION = 0.8F;
    /** Turns a second. SR2's own speed is set in its material, which we do not have: an estimate. */
    private static final float SPEED = 0.10F;
    private static final int STEPS = 256;
    private static final float[][] TABLE = table();

    private RadiantHalo() {}

    static void emit(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Frame f, float toCamX, float toCamY, float toCamZ, float glow, float seconds) {
        SlimeBodyMesh.emitHalo(pose, vc, f, toCamX, toCamY, toCamZ, glow, k -> colour(f.snrm[3 * k], f.snrm[3 * k + 1], f.snrm[3 * k + 2], seconds));
    }

    /** Once round the body, slanting with the height, with a gentle wave in it. */
    static float[] colour(float nx, float ny, float nz, float seconds) {
        float turn = (float) (Math.atan2(nx, nz) / (2 * Math.PI));
        float at = turn + 0.30F * ny + 0.05F * (float) Math.sin(3 * 2 * Math.PI * turn + 2.5F * ny) + SPEED * seconds;
        return TABLE[Math.floorMod((int) Math.floor(at * STEPS), STEPS)];
    }

    private static float[][] table() {
        float[][] out = new float[STEPS][3];
        for (int i = 0; i < STEPS; i++) {
            float x = (float) i / STEPS * GRADIENT.length;
            int a = GRADIENT[(int) x], b = GRADIENT[((int) x + 1) % GRADIENT.length];
            for (int c = 0; c < 3; c++) {
                int shift = 16 - 8 * c;
                float v = ((a >> shift & 255) * (1 - x % 1) + (b >> shift & 255) * (x % 1)) / 255F;
                out[i][c] = 1 - SATURATION * (1 - v);
            }
        }
        return out;
    }
}
