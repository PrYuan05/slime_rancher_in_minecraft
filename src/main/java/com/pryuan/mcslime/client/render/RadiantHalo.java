package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * The rainbow glow round a radiant slime. SR2 draws it behind the body: its shader (SR/AMP/VFX/RadiantAura) swells a copy of the body
 * and pushes it away from the camera, so that only a rim shows and the slime keeps its own colours. Here that is the half of the
 * swollen shell that looks away from the camera; the body in front hides all of it but the rim, which fades outwards.
 * The colours are SR2's RadiantGradient_01, once round the body and slowly on, at its shader's rainbow saturation of 0.8.
 */
final class RadiantHalo {
    /** RadiantGradient_01, every eighth of its 128 pixels; it closes on itself. */
    private static final int[] GRADIENT = {0xE92778, 0xFF6D36, 0xFFA702, 0xFFA30E, 0xFF9F1B, 0xD5AE21, 0xB8C522, 0x9BDB2B, 0x76E681, 0x51F0D8, 0x3BD4EE, 0x2CA5E7, 0x2A76E4, 0x5343F0, 0x7C0FFB, 0xB00FC7};
    private static final float SATURATION = 0.8F;
    /** Turns a second. SR2's own speed is set in its material, which we do not have: an estimate. */
    private static final float SPEED = 0.10F;
    /** How far the glow reaches out of the body, in pixels: the 0.1 m of SR2's shader on its slime of about a metre. */
    private static final float REACH = 1.8F;
    /** Strength beside the body, and how far round the back (as normal · view) it takes to get there from the outer edge. */
    private static final float STRENGTH = 0.90F, FADE = 0.50F;
    /** On the ground the glow dies away over the last pixels above it, or the ground would cut it off in a hard line. */
    private static final float LOW = 4.0F;
    private static final int STEPS = 256;
    private static final float[][] TABLE = table();
    private static final int[] INSIDE_OUT = insideOut(SlimeBodyMesh.SHELL.quads), INSIDE_OUT_FAR = insideOut(SlimeBodyMesh.SHELL_FAR.quads);

    private RadiantHalo() {}

    /** @param ground 1 when the slime rests on the ground, 0 in the air */
    static void emit(PoseStack.Pose pose, VertexConsumer vc, SlimeBodyMesh.Frame f, float toCamX, float toCamY, float toCamZ, float seconds, float ground) {
        int n = f.shell.vertexCount();
        float[] pos = new float[3 * n], strength = new float[n];
        int[] argb = new int[n];
        for (int k = 0, i = 0; k < n; k++, i += 3) {
            float nx = f.snrm[i], ny = f.snrm[i + 1], nz = f.snrm[i + 2];
            pos[i] = f.spos[i] + REACH * nx;
            pos[i + 1] = f.spos[i + 1] + REACH * ny;
            pos[i + 2] = f.spos[i + 2] + REACH * nz;
            float up = Mth.clamp(pos[i + 1] / LOW, 0, 1);
            strength[k] = STRENGTH * Mth.clamp(-(nx * toCamX + ny * toCamY + nz * toCamZ) / FADE, 0, 1) * Mth.lerp(ground, 1, up * up * (3 - 2 * up));
            float[] c = colour(nx, ny, nz, seconds);
            argb[k] = (int) (255 * strength[k]) << 24 | (int) (255 * c[0]) << 16 | (int) (255 * c[1]) << 8 | (int) (255 * c[2]);
        }
        SlimeBodyMesh.Draw.mesh(pose, vc, f.shell == SlimeBodyMesh.SHELL_FAR ? INSIDE_OUT_FAR : INSIDE_OUT, pos, f.snrm, argb, 0, null,
                LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, strength, 0.004F);
    }

    /** Once round the body, slanting with the height, with a gentle wave in it. */
    static float[] colour(float nx, float ny, float nz, float seconds) {
        float turn = (float) (Math.atan2(nx, nz) / (2 * Math.PI));
        float at = turn + 0.30F * ny + 0.05F * (float) Math.sin(3 * 2 * Math.PI * turn + 2.5F * ny) + SPEED * seconds;
        return TABLE[Math.floorMod((int) Math.floor(at * STEPS), STEPS)];
    }

    /** The same quads seen from the other side. */
    private static int[] insideOut(int[] quads) {
        int[] out = new int[quads.length];
        for (int q = 0; q < quads.length; q += 4) for (int v = 0; v < 4; v++) out[q + v] = quads[q + 3 - v];
        return out;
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
