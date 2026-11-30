package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The held Vacpack as a smooth procedural mesh (not boxes), modelled after the SR2 Vacpack and the
 * real-world build by Lightning Cosplay (docs/art_spec_v7/references/vacpack/lightning_cosplay/):
 * navy flared muzzle with a glowing intake turbine, ribbed navy barrel, copper ring, clear glass chamber
 * with a glowing cyan coil around a navy core, rounded navy rear cap, a yellow S-shaped frame on both
 * sides, the yellow lower housing with navy stripe + round boss, and the brown grip.
 *
 * Coordinates are in model pixels of the old box model (vacpack_held.json, whose display transforms are
 * reused as the base): muzzle toward -z (z = -13), rear at z = 16, barrel axis at x = 8, y = 11.
 */
public class VacpackSpecialRenderer implements NoDataSpecialModelRenderer {
    /** Barrel axis. Shifted so the brown handle (where the player holds it) sits at the old model's grip point. */
    private static final float AX = 8.0f, AY = 8.4f, Z0 = -19.9f;     // handle centre at (8, 8, 8): the item pivot
    /** Low-poly on purpose (Minecraft-ish facets): 8-sided revolutions, flat-shaded faces. */
    private static final int SEG = 8;
    /** centre of the current revolution axis (barrel by default; the tank ball sits lower and further back) */
    private static float cx = AX, cy = AY;

    // palette (SR2 Original: navy, copper, warm yellow, cyan glow)
    private static final float[] NAVY = rgb(0x2E366E), NAVY_L = rgb(0x4B58A2), NAVY_D = rgb(0x1D2350);
    private static final float[] COPPER = rgb(0xA0602F), COPPER_L = rgb(0xC9844A), COPPER_D = rgb(0x6E3C1E);
    private static final float[] YEL = rgb(0xF2B321), YEL_L = rgb(0xFFD763), YEL_D = rgb(0xC98618);
    private static final float[] BROWN = rgb(0x8E5230), BROWN_D = rgb(0x5E3220);
    private static final float[] GLOW = rgb(0x8EEBFF), GLOW_D = rgb(0x47C8F2), TURBINE = rgb(0xA8D4FF);
    private static final float[] GLASS = rgb(0xD6EEFF);

    /** quad = 4 vertices x (x, y, z, nx, ny, nz) + colour (r, g, b, a). */
    private record Quad(float[] p, float[] n, float[] c, float a) {}

    private static List<Quad> OPAQUE, GLASSQ, GLOWQ;

    private static float[] rgb(int c) {
        return new float[]{(c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f};
    }

    private static float[] mix(float[] a, float[] b, float t) {
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    // ------------------------------------------------------------------ mesh building
    private static void quad(List<Quad> out, float[][] v, float[][] n, float[] col, float a) {
        float[] p = new float[12], nn = new float[12];
        for (int i = 0; i < 4; i++) {
            System.arraycopy(v[i], 0, p, i * 3, 3);
            System.arraycopy(n[i], 0, nn, i * 3, 3);
        }
        out.add(new Quad(p, nn, col, a));
    }

    private static float[] norm(float x, float y, float z) {
        float l = (float) Math.sqrt(x * x + y * y + z * z);
        return l < 1e-6f ? new float[]{0, 1, 0} : new float[]{x / l, y / l, z / l};
    }

    private static float[] faceN(float[] a, float[] b, float[] c) {
        float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
        float vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
        return norm(uy * vz - uz * vy, uz * vx - ux * vz, ux * vy - uy * vx);
    }

    /** point on the barrel axis frame: (z along axis from the muzzle, radius, angle) */
    private static float[] axial(float z, float r, double ang) {
        return new float[]{cx + r * (float) Math.cos(ang), cy + r * (float) Math.sin(ang), Z0 + z};
    }

    /**
     * Surface of revolution around the barrel axis. prof = {z, r} pairs from front to back;
     * outward = normals point away from the axis (false for the inside of the bore).
     */
    private static void lathe(List<Quad> out, float[][] prof, float[] colA, float[] colB, float a, boolean outward) {
        for (int k = 0; k < prof.length - 1; k++) {
            float z0 = prof[k][0], r0 = prof[k][1], z1 = prof[k + 1][0], r1 = prof[k + 1][1];
            float dz = z1 - z0, dr = r1 - r0;
            for (int s = 0; s < SEG; s++) {
                double a0 = 2 * Math.PI * (s + 0.5) / SEG, a1 = 2 * Math.PI * (s + 1.5) / SEG;
                float[] p00 = axial(z0, r0, a0), p01 = axial(z0, r0, a1), p11 = axial(z1, r1, a1), p10 = axial(z1, r1, a0);
                float[][] nv = new float[4][];
                double[] angs = {a0, a1, a1, a0};
                for (int i = 0; i < 4; i++) {
                    // profile normal in (r, z): (dz, -dr) normalised
                    float[] pn = norm(dz, 0, -dr);
                    double mid = (a0 + a1) * 0.5;      // flat shading: one normal per face
                    float[] nn = norm((float) Math.cos(mid) * pn[0], (float) Math.sin(mid) * pn[0], pn[2]);
                    nv[i] = outward ? nn : new float[]{-nn[0], -nn[1], -nn[2]};
                }
                // light from above: colour varies with the angle (top lighter)
                float up = 0.5f + 0.5f * (float) Math.sin((a0 + a1) * 0.5);
                float[] col = mix(colA, colB, up);
                if (outward) quad(out, new float[][]{p00, p10, p11, p01}, nv, col, a);
                else quad(out, new float[][]{p00, p01, p11, p10}, new float[][]{nv[0], nv[3], nv[2], nv[1]}, col, a);
            }
        }
    }

    /** a ring band (flat annulus) facing -z (front=true) or +z. */
    private static void disc(List<Quad> out, float z, float rIn, float rOut, float[] col, boolean front) {
        for (int s = 0; s < SEG; s++) {
            double a0 = 2 * Math.PI * (s + 0.5) / SEG, a1 = 2 * Math.PI * (s + 1.5) / SEG;
            float[] o0 = axial(z, rOut, a0), o1 = axial(z, rOut, a1), i1 = axial(z, rIn, a1), i0 = axial(z, rIn, a0);
            float[] n = {0, 0, front ? -1 : 1};
            float[][] nv = {n, n, n, n};
            if (front) quad(out, new float[][]{o0, o1, i1, i0}, nv, col, 1f);
            else quad(out, new float[][]{o0, i0, i1, o1}, nv, col, 1f);
        }
    }

    /** a tube following a 3D polyline (round cross-section), e.g. the glowing coil. */
    private static void tube(List<Quad> out, List<float[]> path, float rad, int sides, float[] col, float a) {
        for (int i = 0; i < path.size() - 1; i++) {
            float[] p0 = path.get(i), p1 = path.get(i + 1);
            float[] t = norm(p1[0] - p0[0], p1[1] - p0[1], p1[2] - p0[2]);
            float[] ref = Math.abs(t[2]) > 0.9f ? new float[]{1, 0, 0} : new float[]{0, 0, 1};
            float[] u = norm(t[1] * ref[2] - t[2] * ref[1], t[2] * ref[0] - t[0] * ref[2], t[0] * ref[1] - t[1] * ref[0]);
            float[] v = norm(t[1] * u[2] - t[2] * u[1], t[2] * u[0] - t[0] * u[2], t[0] * u[1] - t[1] * u[0]);
            for (int s = 0; s < sides; s++) {
                double a0 = 2 * Math.PI * s / sides, a1 = 2 * Math.PI * (s + 1) / sides;
                float[] d0 = {u[0] * (float) Math.cos(a0) + v[0] * (float) Math.sin(a0), u[1] * (float) Math.cos(a0) + v[1] * (float) Math.sin(a0), u[2] * (float) Math.cos(a0) + v[2] * (float) Math.sin(a0)};
                float[] d1 = {u[0] * (float) Math.cos(a1) + v[0] * (float) Math.sin(a1), u[1] * (float) Math.cos(a1) + v[1] * (float) Math.sin(a1), u[2] * (float) Math.cos(a1) + v[2] * (float) Math.sin(a1)};
                float[] q00 = {p0[0] + d0[0] * rad, p0[1] + d0[1] * rad, p0[2] + d0[2] * rad};
                float[] q01 = {p0[0] + d1[0] * rad, p0[1] + d1[1] * rad, p0[2] + d1[2] * rad};
                float[] q10 = {p1[0] + d0[0] * rad, p1[1] + d0[1] * rad, p1[2] + d0[2] * rad};
                float[] q11 = {p1[0] + d1[0] * rad, p1[1] + d1[1] * rad, p1[2] + d1[2] * rad};
                float[] fm = norm(d0[0] + d1[0], d0[1] + d1[1], d0[2] + d1[2]);
                quad(out, new float[][]{q00, q10, q11, q01}, new float[][]{fm, fm, fm, fm}, col, a);
            }
        }
    }

    /**
     * Rounded slab swept along a path in the side plane (x fixed at xc, half thickness hx),
     * cross-section half height hw perpendicular to the path. path points are {z along the axis, y offset from the axis}.
     */
    private static void sweep(List<Quad> out, float xc, float hx, float[][] path, float hw, float[] col, float[] colTop) {
        int n = path.length;
        float[][] L = new float[n][], R = new float[n][];
        for (int i = 0; i < n; i++) {
            float[] a = path[Math.max(0, i - 1)], b = path[Math.min(n - 1, i + 1)];
            float dz = b[0] - a[0], dy = b[1] - a[1];
            float l = (float) Math.sqrt(dz * dz + dy * dy);
            float nz = -dy / l, ny = dz / l;          // perpendicular in (z, y)
            L[i] = new float[]{path[i][0] + nz * hw, AY + path[i][1] + ny * hw};
            R[i] = new float[]{path[i][0] - nz * hw, AY + path[i][1] - ny * hw};
        }
        float x0 = xc - hx, x1 = xc + hx;
        for (int i = 0; i < n - 1; i++) {
            // outer (+x side) and inner (-x side) faces
            for (float x : new float[]{x0, x1}) {
                float[] a = {x, L[i][1], Z0 + L[i][0]}, b = {x, L[i + 1][1], Z0 + L[i + 1][0]};
                float[] c = {x, R[i + 1][1], Z0 + R[i + 1][0]}, d = {x, R[i][1], Z0 + R[i][0]};
                float[] nn = {x == x1 ? 1 : -1, 0, 0};
                float[][] nv = {nn, nn, nn, nn};
                if (x == x1) quad(out, new float[][]{a, d, c, b}, nv, col, 1f);
                else quad(out, new float[][]{a, b, c, d}, nv, col, 1f);
            }
            // the two edge strips (top / bottom of the band)
            for (int side = 0; side < 2; side++) {
                float[][] E = side == 0 ? L : R;
                float[] a = {x0, E[i][1], Z0 + E[i][0]}, b = {x1, E[i][1], Z0 + E[i][0]};
                float[] c = {x1, E[i + 1][1], Z0 + E[i + 1][0]}, d = {x0, E[i + 1][1], Z0 + E[i + 1][0]};
                float[] fn = faceN(a, b, c);
                float[] mid = {(E[i][0] + E[i + 1][0]) * 0.5f, (E[i][1] + E[i + 1][1]) * 0.5f};
                float[] cen = {(path[i][0] + path[i + 1][0]) * 0.5f, AY + (path[i][1] + path[i + 1][1]) * 0.5f};
                float[] want = norm(0, mid[1] - cen[1], mid[0] - cen[0]);
                boolean flip = fn[1] * want[1] + fn[2] * want[2] < 0;
                float[] nn = flip ? new float[]{-fn[0], -fn[1], -fn[2]} : fn;
                float[][] nv = {nn, nn, nn, nn};
                float[] cc = nn[1] > 0.3f ? colTop : col;
                if (flip) quad(out, new float[][]{a, d, c, b}, nv, cc, 1f);
                else quad(out, new float[][]{a, b, c, d}, nv, cc, 1f);
            }
        }
        // end caps
        for (int e : new int[]{0, n - 1}) {
            float[] a = {x0, L[e][1], Z0 + L[e][0]}, b = {x1, L[e][1], Z0 + L[e][0]};
            float[] c = {x1, R[e][1], Z0 + R[e][0]}, d = {x0, R[e][1], Z0 + R[e][0]};
            float[] fn = faceN(a, b, c);
            float[] dir = e == 0 ? new float[]{path[0][0] - path[1][0], path[0][1] - path[1][1]}
                    : new float[]{path[n - 1][0] - path[n - 2][0], path[n - 1][1] - path[n - 2][1]};
            boolean flip = fn[2] * dir[0] + fn[1] * dir[1] < 0;
            float[] nn = flip ? new float[]{-fn[0], -fn[1], -fn[2]} : fn;
            if (flip) quad(out, new float[][]{a, d, c, b}, new float[][]{nn, nn, nn, nn}, col, 1f);
            else quad(out, new float[][]{a, b, c, d}, new float[][]{nn, nn, nn, nn}, col, 1f);
        }
    }

    /** axis-aligned box in model px. */
    private static void box(List<Quad> out, float x0, float y0, float z0, float x1, float y1, float z1, float[] col, float[] top) {
        float[][][] f = {
                {{x0, y1, z0}, {x0, y1, z1}, {x1, y1, z1}, {x1, y1, z0}},  // top
                {{x0, y0, z0}, {x1, y0, z0}, {x1, y0, z1}, {x0, y0, z1}},  // bottom
                {{x0, y0, z0}, {x0, y1, z0}, {x1, y1, z0}, {x1, y0, z0}},  // -z
                {{x0, y0, z1}, {x1, y0, z1}, {x1, y1, z1}, {x0, y1, z1}},  // +z
                {{x0, y0, z0}, {x0, y0, z1}, {x0, y1, z1}, {x0, y1, z0}},  // -x
                {{x1, y0, z0}, {x1, y1, z0}, {x1, y1, z1}, {x1, y0, z1}}}; // +x
        float[][] ns = {{0, 1, 0}, {0, -1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}};
        for (int i = 0; i < 6; i++) {
            float[] n = ns[i];
            quad(out, f[i], new float[][]{n, n, n, n}, i == 0 ? top : col, 1f);
        }
    }

    private static synchronized void build() {
        if (OPAQUE != null) return;
        List<Quad> op = new ArrayList<>(), gl = new ArrayList<>(), gw = new ArrayList<>();

        // 1. muzzle: flared navy bell + lip, dark bore, glowing intake turbine
        lathe(op, new float[][]{{0.0f, 4.3f}, {0.3f, 4.75f}, {1.6f, 4.75f}, {2.1f, 4.3f}, {2.4f, 3.95f}, {7.2f, 3.35f}}, NAVY_D, NAVY_L, 1f, true);
        disc(op, 0.0f, 3.35f, 4.3f, NAVY_L, true);
        lathe(op, new float[][]{{0.0f, 3.35f}, {2.6f, 3.0f}}, NAVY_D, NAVY, 1f, false);
        disc(op, 2.6f, 0.0f, 3.0f, NAVY_D, true);
        for (int b = 0; b < 8; b++) {                          // turbine blades, swept like the real intake
            double base = 2 * Math.PI * b / 8;
            for (int k = 0; k < 2; k++) {
                float r0 = 0.7f + k * 1.1f, r1 = r0 + 1.1f;
                double a0 = base + k * 0.3, a1 = base + (k + 1) * 0.3;
                float[] p0 = axial(2.5f, r0, a0), p1 = axial(2.5f, r1, a1);
                float[] p2 = axial(1.5f, r1, a1 + 0.22), p3 = axial(1.5f, r0, a0 + 0.22);
                float[] n = faceN(p0, p1, p2);
                quad(gw, new float[][]{p0, p1, p2, p3}, new float[][]{n, n, n, n}, k > 0 ? TURBINE : GLOW_D, 1f);
                float[] m = {-n[0], -n[1], -n[2]};
                quad(gw, new float[][]{p0, p3, p2, p1}, new float[][]{m, m, m, m}, k > 0 ? TURBINE : GLOW_D, 1f);
            }
        }
        // barrel ribs (raised vertical bars around the barrel)
        for (int r = 0; r < 8; r++) {
            double a = 2 * Math.PI * (r + 0.5) / 8;
            for (int k = 0; k < 2; k++) {
                float z0 = 2.5f + k * 2.3f, z1 = z0 + 2.0f;
                float ra = 3.9f - k * 0.3f, rb = ra - 0.3f;
                float[] p0 = axial(z0, ra + 0.12f, a - 0.11), p1 = axial(z0, ra + 0.12f, a + 0.11);
                float[] p2 = axial(z1, rb + 0.12f, a + 0.11), p3 = axial(z1, rb + 0.12f, a - 0.11);
                float[] n = norm((float) Math.cos(a), (float) Math.sin(a), 0.08f);
                quad(op, new float[][]{p0, p3, p2, p1}, new float[][]{n, n, n, n}, NAVY_L, 1f);
            }
        }
        // 2. copper ring
        lathe(op, new float[][]{{7.0f, 3.4f}, {7.3f, 4.05f}, {8.2f, 4.1f}, {8.4f, 3.9f}, {8.6f, 4.1f}, {9.5f, 4.05f}, {9.8f, 3.4f}}, COPPER_D, COPPER_L, 1f, true);
        disc(op, 7.0f, 3.2f, 3.4f, COPPER_D, true);
        // 3. glass chamber with navy core and glowing coil
        lathe(op, new float[][]{{9.6f, 1.25f}, {18.0f, 1.25f}}, NAVY_D, NAVY, 1f, true);
        List<float[]> coil = new ArrayList<>();
        float turns = 3.0f;
        for (int i = 0; i <= 24; i++) {
            float t = i / 24f;
            double ang = t * turns * 2 * Math.PI;
            float z = 10.4f + t * 6.8f;
            coil.add(axial(z, 2.3f, ang));
        }
        tube(gw, coil, 0.5f, 4, GLOW, 1f);
        lathe(gl, new float[][]{{9.7f, 3.3f}, {10.4f, 3.45f}, {17.4f, 3.45f}, {18.1f, 3.3f}}, GLASS, mix(GLASS, new float[]{1, 1, 1}, 0.6f), 0.26f, true);
        lathe(gl, new float[][]{{9.7f, 3.3f}, {10.4f, 3.45f}, {17.4f, 3.45f}, {18.1f, 3.3f}}, GLASS, GLASS, 0.14f, false);
        // 4. rounded navy rear cap with a cyan light slit
        lathe(op, new float[][]{{17.9f, 3.3f}, {18.3f, 3.75f}, {21.0f, 3.85f}, {23.0f, 3.5f}, {24.6f, 2.6f}, {25.6f, 1.3f}, {25.9f, 0.0f}}, NAVY_D, NAVY_L, 1f, true);
        for (int s = -1; s <= 1; s += 2) {
            box(gw, AX + s * 3.82f - 0.12f, AY - 0.9f, Z0 + 20.2f, AX + s * 3.82f + 0.12f, AY + 0.9f, Z0 + 20.6f, GLOW, GLOW);
        }
        // 5. yellow S-frame on both sides: over the rear of the chamber, down at mid-chamber, along the bottom
        float[][] frame = {{25.0f, -1.2f}, {24.4f, 2.4f}, {22.6f, 4.2f}, {19.0f, 4.6f}, {15.6f, 4.5f}, {14.0f, 3.6f},
                {13.4f, 1.8f}, {13.4f, -0.6f}, {12.6f, -2.6f}, {10.6f, -3.6f}, {8.4f, -3.9f}, {7.2f, -4.6f}};
        for (int s = -1; s <= 1; s += 2) {
            sweep(op, AX + s * 3.75f, 0.75f, frame, 0.75f, YEL, YEL_L);
        }
        box(op, AX - 3.75f, AY + 3.7f, Z0 + 21.8f, AX + 3.75f, AY + 5.2f, Z0 + 23.4f, YEL, YEL_L);   // top bridge at the rear
        // lower housing: rounded slab under the chamber with navy stripe and round navy boss each side
        float[][] body = {{7.2f, -5.6f}, {10.0f, -5.9f}, {16.0f, -5.9f}, {21.5f, -5.5f}, {24.4f, -4.2f}};
        for (int s = -1; s <= 1; s += 2) {
            sweep(op, AX + s * 1.6f, 1.6f, body, 1.5f, YEL, YEL_L);
        }
        box(op, AX - 3.21f, AY - 6.3f, Z0 + 11.0f, AX + 3.21f, AY - 5.9f, Z0 + 19.5f, NAVY, NAVY);  // navy stripe
        for (int s = -1; s <= 1; s += 2) {
            List<float[]> ring = new ArrayList<>();
            for (int i = 0; i <= 8; i++) {
                double a = 2 * Math.PI * i / 8;
                ring.add(new float[]{AX + s * 3.25f, AY - 5.6f + 0.8f * (float) Math.sin(a), Z0 + 8.9f + 0.8f * (float) Math.cos(a)});
            }
            tube(op, ring, 0.32f, 4, NAVY_L, 1f);
            box(op, AX + s * 3.25f - 0.2f, AY - 5.95f, Z0 + 8.55f, AX + s * 3.25f + 0.2f, AY - 5.25f, Z0 + 9.25f, NAVY_D, NAVY_D);
        }
        // 6. rear-top yellow horn of the frame, and the brown handle running from it down to the tank bracket
        //    (the player holds this handle)
        box(op, AX - 3.75f, AY + 2.6f, Z0 + 24.6f, AX + 3.75f, AY + 4.6f, Z0 + 27.2f, YEL, YEL_L);
        float[][] handle = {{26.6f, 3.4f}, {27.4f, 1.0f}, {28.3f, -1.6f}, {29.2f, -4.2f}};
        sweep(op, AX, 1.15f, handle, 1.25f, BROWN, rgb(0xB06A3E));
        box(op, AX - 0.45f, AY - 0.4f, Z0 + 25.4f, AX + 0.45f, AY + 1.0f, Z0 + 26.6f, BROWN_D, BROWN_D);   // trigger
        box(op, AX - 1.5f, AY - 4.9f, Z0 + 27.6f, AX + 1.5f, AY - 4.0f, Z0 + 30.6f, NAVY, NAVY_L);         // handle foot

        // 7. the tank ball at the very back (stores what you vacuum): yellow sphere with its pole facing back,
        //    a navy equator band, a navy rear cap with stepped rings, held by a navy bracket; ribbed grey hose
        cx = AX;
        cy = AY - 9.2f;
        float bz = 29.6f, br = 4.6f;
        float[][] front = new float[5][], back = new float[5][];
        for (int i = 0; i <= 4; i++) {
            double th = Math.PI / 2 * i / 4;                  // 0 = pole, 90deg = equator
            front[i] = new float[]{bz - br * (float) Math.cos(th), br * (float) Math.sin(th)};
            back[4 - i] = new float[]{bz + br * (float) Math.cos(th), br * (float) Math.sin(th)};
        }
        lathe(op, front, YEL_D, YEL_L, 1f, true);
        lathe(op, new float[][]{{bz - 0.9f, br + 0.25f}, {bz + 0.9f, br + 0.25f}}, NAVY_D, NAVY_L, 1f, true);   // navy equator band
        disc(op, bz - 0.9f, br * 0.97f, br + 0.25f, NAVY, true);
        disc(op, bz + 0.9f, br * 0.97f, br + 0.25f, NAVY, false);
        lathe(op, new float[][]{back[0], back[1], back[2]}, YEL_D, YEL_L, 1f, true);
        lathe(op, new float[][]{back[2], back[3], back[4]}, NAVY_D, NAVY_L, 1f, true);                       // navy rear cap
        lathe(op, new float[][]{{bz + br + 0.0f, 1.9f}, {bz + br + 0.5f, 1.9f}, {bz + br + 0.5f, 0.0f}}, NAVY_D, NAVY, 1f, true);
        disc(op, bz - br * 0.72f, br * 0.45f, br * 0.68f, YEL_L, true);                                     // front dome rim detail
        cx = AX;
        cy = AY;
        box(op, AX - 1.6f, AY - 6.4f, Z0 + 21.0f, AX + 1.6f, AY - 4.4f, Z0 + 28.6f, NAVY, NAVY_L);          // bracket to the ball
        box(op, AX - 1.2f, AY - 7.4f, Z0 + 26.0f, AX + 1.2f, AY - 6.4f, Z0 + 29.0f, NAVY_D, NAVY);
        List<float[]> hose = new ArrayList<>();
        for (int i = 0; i <= 10; i++) {
            float t = i / 10f;
            float z = 8.0f + t * (bz - 3.2f - 8.0f);
            float y = -7.0f - 5.0f * (float) Math.sin(t * Math.PI * 0.55) - 1.2f * t;
            hose.add(new float[]{AX, AY + y, Z0 + z});
        }
        tube(op, hose, 0.6f, 4, rgb(0x8C929C), 1f);

        OPAQUE = op;
        GLASSQ = gl;
        GLOWQ = gw;
    }

    private static void emit(PoseStack.Pose pose, VertexConsumer vc, List<Quad> qs, int light, int overlay) {
        for (Quad q : qs) {
            for (int i = 0; i < 4; i++) {
                vc.addVertex(pose, q.p[i * 3] / 16f, q.p[i * 3 + 1] / 16f, q.p[i * 3 + 2] / 16f)
                  .setColor(q.c[0], q.c[1], q.c[2], q.a).setUv(0.5f, 0.5f).setOverlay(overlay).setLight(light)
                  .setNormal(pose, q.n[i * 3], q.n[i * 3 + 1], q.n[i * 3 + 2]);
            }
        }
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
        build();
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                (pose, vc) -> emit(pose, vc, OPAQUE, light, overlay));
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                (pose, vc) -> emit(pose, vc, GLOWQ, net.minecraft.util.LightCoordsUtil.FULL_BRIGHT, overlay));
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE),
                (pose, vc) -> emit(pose, vc, GLASSQ, light, overlay));
    }

    @Override
    public void getExtents(Consumer<Vector3fc> out) {
        for (float x : new float[]{AX - 5, AX + 5}) {
            for (float y : new float[]{AY - 14.5f, AY + 5.5f}) {
                for (float z : new float[]{Z0, Z0 + 35}) {
                    out.accept(new Vector3f(x / 16f, y / 16f, z / 16f));
                }
            }
        }
    }

    public record Unbaked() implements NoDataSpecialModelRenderer.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<Void> bake(SpecialModelRenderer.BakingContext ctx) {
            return new VacpackSpecialRenderer();
        }
    }
}
