package com.pryuan.mcslime.client.render;

import static com.pryuan.mcslime.client.render.SlimeBodyMesh.argb;
import static com.pryuan.mcslime.client.render.SlimeBodyMesh.clamp;
import static com.pryuan.mcslime.client.render.SlimeBodyMesh.smoothstep;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.client.render.SlimeBodyMesh.Base;
import com.pryuan.mcslime.client.render.SlimeBodyMesh.Draw;
import com.pryuan.mcslime.client.render.SlimeBodyMesh.Params;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;

/**
 * The Tarr as the user approved it on 2026-12-24 (sheet 79): one skin of black tar under a dim film of oil, SR2's egg with its crown a little to one
 * side, slow swellings, and a white-hot mouth and eyes. The face is laid on by direction, so it follows every squash and bite; its four looks take turns
 * and flow into one another. Near, a Tarr is 384 faces of skin, 240 of mouth and eyes and 152 of glow round them.
 *
 * <p>Body space as in {@link SlimeBodyMesh}: px, front -z, the viewer's right -x, foot y 0, 12 high. Skin: docs/art_spec_v7/slime_tex/paint_tarr_skin.py.
 */
final class TarrMesh {
    private TarrMesh() {}

    /** The skin at full, half and a quarter of its size: entity textures have no smaller copies of their own, and its thin streaks would sparkle far away. */
    static final Identifier[] SKINS = {skin(""), skin("_half"), skin("_quarter")};

    private static Identifier skin(String size) {
        return McSlimeMod.id("textures/entity/slime/tarr_skin" + size + ".png");
    }

    /** A Tarr's size in the world, its Attributes.SCALE. */
    static final float SCALE = 1.8F;
    /** Beyond these distances (blocks, for one of that size) the next smaller skin; from the last on the body and the face are coarser too. */
    private static final double[] FARTHER = {8, 16, 26};

    /** What a Tarr {@code blocks} away is drawn with, 0 (near) to 3; {@code now}: with what it was drawn before, so that it does not switch to and fro. */
    static int detail(double blocks, int now) {
        int d = 0;
        while (d < FARTHER.length && blocks > FARTHER[d] - (d < now ? 1 : 0)) d++;
        return d;
    }

    // ---- the body

    /** A grid of the common jelly, with what depends on the places at rest alone: the way round and the skin's texels. */
    private static final class Grid {
        final Base base;
        final SlimeBodyMesh.Rest rest;
        final float[] round, uv;

        Grid(Base base) {
            this.base = base;
            rest = new SlimeBodyMesh.Rest(base.pos);
            int n = base.vertexCount();
            round = new float[n];
            float[] v = new float[n];
            for (int k = 0; k < n; k++) {
                float x = base.pos[k * 3], y = base.pos[k * 3 + 1] - 6, z = base.pos[k * 3 + 2];
                round[k] = (float) Math.atan2(-x, -z);
                v[k] = 0.5F - (float) (Math.asin(clamp(y / (float) Math.sqrt(x * x + y * y + z * z), -1, 1)) / Math.PI);
            }
            uv = new float[base.quads.length * 2];
            for (int q = 0; q < base.quads.length; q += 4) {
                float least = 2;
                for (int c = 0; c < 4; c++) least = Math.min(least, turn(base.quads[q + c]));
                for (int c = 0; c < 4; c++) {
                    float u = turn(base.quads[q + c]);
                    uv[(q + c) * 2] = u - least > 0.5F ? u - 1 : u;      // a quad over the seam at the back
                    uv[(q + c) * 2 + 1] = v[base.quads[q + c]];
                }
            }
        }

        private float turn(int k) {
            return round[k] / (2 * (float) Math.PI) + 0.5F;
        }
    }

    private static final Grid NEAR = new Grid(SlimeBodyMesh.SHELL), FAR = new Grid(SlimeBodyMesh.SHELL_FAR);

    /** One Tarr's skin, worked out once for every picture; the arrays are used again. */
    static final class Frame {
        /** 0 near to 3 far, see {@link #detail}. */
        int detail;
        private final float[][] places = {new float[NEAR.base.pos.length], new float[FAR.base.pos.length]}, normals = {new float[NEAR.base.pos.length], new float[FAR.base.pos.length]};
        private final float[] seen = new float[NEAR.base.pos.length], lit = new float[NEAR.base.pos.length], bright = new float[NEAR.base.vertexCount()];
        private Params p = Params.REST;
        private float bite;
        /** Of the common squash: how high it is, and how wide so as to keep its volume. */
        private float high, wide;

        /** {@code bite}: 0 shut to 1, its mouth torn wide open. */
        Frame compute(Params p, float bite) {
            this.p = p;
            this.bite = bite;
            high = (1 + p.stretch()) / (1 + SlimeBodyMesh.VOL * p.sag());
            wide = 1 / (float) Math.sqrt(1 + Math.max(p.stretch(), 0));
            Grid g = grid();
            float[] to = place();
            SlimeBodyMesh.deform(g.rest, p, SlimeBodyMesh.Shape.STANDARD, to);
            for (int i = 0; i < to.length; i += 3) own(g.base.pos, i, p.t(), bite, true, to, i);
            SlimeBodyMesh.normals(to, g.base.quads, normal());
            return this;
        }

        Identifier skin() { return SKINS[Math.min(detail, SKINS.length - 1)]; }

        /** Far off it is coarser, but not while it bites: the torn mouth needs the fine grid. */
        private boolean far() { return detail > 2 && bite == 0; }

        private Grid grid() { return far() ? FAR : NEAR; }

        float[] place() { return places[far() ? 1 : 0]; }

        float[] normal() { return normals[far() ? 1 : 0]; }

        int[] quads() { return grid().base.quads; }
    }

    /** The common jelly squash has taken the place {@code r[i..]} at rest to {@code to[o..]}: here that gets the Tarr's own shape and its bite, {@code maw}: with the hollow of the torn mouth. */
    private static void own(float[] r, int i, float t, float bite, boolean maw, float[] to, int o) {
        float x = r[i], y = r[i + 1], z = r[i + 2], px = to[o], py = to[o + 1], pz = to[o + 2];
        float swell = 0.34F * sin(px * 0.42F + py * 0.35F + t * 1.15F) + 0.24F * cos(pz * 0.48F - py * 0.32F - t * 0.85F) + 0.18F * sin((px - pz) * 0.36F + t * 1.45F);
        float free = smoothstep(0.5F, 3, py), k = 1.03F + 0.03F * swell * free, crown = smoothstep(6, 12, y);
        px = px * k + 0.75F * crown;
        py = Math.max(0.08F, py * 0.93F + 0.15F * swell * free);
        pz = pz * k + 0.45F * crown;
        if (bite > 0.005F) {
            float front = smoothstep(2.8F, -4.4F, z), up = smoothstep(3.9F, 6.1F, y) * (0.3F + 0.7F * front);   // what lies above the mouth tips back
            float a = (float) Math.toRadians(17 * bite), ca = cos(a), sa = sin(a), ry = py - 5.2F, rz = pz - 2.6F;
            py += (5.2F + ry * ca - rz * sa - py) * up;
            pz += (2.6F + ry * sa + rz * ca - pz) * up;
            pz -= 2.7F * bite * smoothstep(4.2F, 1.2F, y) * front;                                             // the lower lip comes forward and down
            py -= 0.45F * bite * smoothstep(4.2F, 2.2F, y) * smoothstep(0, 1.4F, y) * front;
            px *= 1 + 0.16F * bite * (0.45F + 0.55F * front);
            if (maw) pz += 4.6F * Math.min(1, bite * 1.8F) * (1 - smoothstep(4.9F, 6.3F, Math.abs(x))) * (1 - smoothstep(1.2F, 2.6F, Math.abs(y - 5))) * smoothstep(-1.4F, -4.4F, z);
        }
        to[o] = px;
        to[o + 1] = py;
        to[o + 2] = pz;
    }

    private static float sin(double v) { return Mth.sin(v); }

    private static float cos(double v) { return Mth.cos(v); }

    /** The skin, lit by the world; its film drifts slowly round the body and its brightness with it. */
    static void emitBody(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, int overlay) { emitBody(pose, vc, f, light, overlay, 1, 1, false); }

    /**
     * The same in another skin, for the growths of the last battle.
     * @param round how many times the picture goes round it, and {@code down} from its top to its foot
     * @param glows as bright on every side, for tar that shines of its own
     */
    static void emitBody(PoseStack.Pose pose, VertexConsumer vc, Frame f, int light, int overlay, float round, float down, boolean glows) {
        Grid g = f.grid();
        float[] p = f.place(), n = f.normal(), rest = g.base.pos, seen = f.seen, lit = f.lit, bright = f.bright;
        float t = f.p.t(), drift = t * 0.012F % 1;
        org.joml.Vector3f to = new org.joml.Vector3f();
        for (int k = 0, i = 0; k < g.round.length; k++, i += 3) {
            pose.pose().transformPosition(p[i], p[i + 1], p[i + 2], to);
            seen[i] = to.x;
            seen[i + 1] = to.y;
            seen[i + 2] = to.z;
            if (glows) pose.transformNormal(0, 1, 0, to);
            else pose.transformNormal(n[i], n[i + 1], n[i + 2], to);
            lit[i] = to.x;
            lit[i + 1] = to.y;
            lit[i + 2] = to.z;
            bright[k] = glows ? 1 : clamp(0.86F + 0.22F * clamp(p[i + 1] / 11, 0, 1) + 0.20F * sin((g.round[k] * 2 + rest[i + 1] * 0.55F + t * 0.85F) * 1.5F), 0.3F, 1.15F) / 1.15F;
        }
        for (int c = 0; c < g.base.quads.length; c++) {
            int k = g.base.quads[c], i = k * 3;
            vc.addVertex(seen[i], seen[i + 1], seen[i + 2], argb(bright[k], bright[k], bright[k], 1), g.uv[c * 2] * round + drift, g.uv[c * 2 + 1] * down, overlay, light, lit[i], lit[i + 1], lit[i + 2]);
        }
    }

    /** The faint coloured edge a Tarr has at night, half a pixel off the skin: strongest where the skin turns away from the viewer, as {@link SlimeBodyMesh#emitHalo}. */
    static void emitRim(PoseStack.Pose pose, VertexConsumer vc, Frame f, float toCamX, float toCamY, float toCamZ, float glow, float[] rgb) {
        float[] p = f.place(), n = f.normal(), at = new float[p.length];
        int[] colour = new int[p.length / 3];
        for (int k = 0, i = 0; k < colour.length; k++, i += 3) {
            for (int d = 0; d < 3; d++) at[i + d] = p[i + d] + n[i + d] * SlimeBodyMesh.HALO_OUT;
            float rim = SlimeBodyMesh.haloRim(n[i] * toCamX + n[i + 1] * toCamY + n[i + 2] * toCamZ);
            colour[k] = argb(rgb[0], rgb[1], rgb[2], clamp(rim * 0.58F * glow, 0, 0.88F));
        }
        Draw.mesh(pose, vc, f.quads(), at, n, colour, 0, null, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, null, 0);
    }

    // ---- the face

    /** A look: the mouth from one end to the other with its upper and lower edge, and the two eyes' outlines; degrees to the viewer's right and up, seen from the middle. */
    private record Look(float from, float to, float[] up, float[] low, float[][] eyes) {}

    /** SR2's four faces, their places measured (assets face_tarr_rav); the drawing is this class's own. */
    private static final Look[] LOOKS = {
            new Look(-52F, 52.7F, new float[]{6.3F, 8.3F, 10.2F, 11.1F, 9.1F, 5.3F, 4, 4.9F, 5.4F, 4.7F, 1.4F, -3.5F, -7, -8.2F, -8.6F, -9, -8.2F, -5.5F, -3.2F, -3.2F, -5.4F, -8.1F, -9.5F,
                    -9.7F, -8.8F, -7, -5.3F, -4.6F, -4.9F, -5.6F, -6.2F, -6.3F, -5.8F, -4, -1.1F, 3.2F, 7.2F, 9.1F, 10.4F, 11.8F, 11.8F, 10.5F, 9, 6.9F, 4.9F},
                    new float[]{-0.4F, -3.3F, -6.5F, -8.4F, -9.1F, -8.4F, -7, -5.8F, -5.4F, -6.5F, -8.4F, -9.3F, -8.6F, -8.2F, -8.6F, -9, -10.7F, -14.1F, -16.9F, -17.2F, -16.5F, -16.2F, -16.2F,
                    -16.2F, -15.6F, -13.5F, -10.4F, -8.3F, -7.9F, -8.8F, -10.9F, -13.4F, -13.7F, -11.8F, -10.2F, -10, -10.7F, -11.6F, -11.6F, -10.7F, -10, -9.7F, -9.1F, -7.9F, -6.3F},
                    new float[][]{{-25.3F, 25.5F, -27.4F, 28.2F, -29.8F, 29.6F, -31.9F, 30.4F, -33.9F, 30.9F, -36.5F, 31.7F, -40.1F, 31.7F, -45.4F, 30.3F, -46.6F, 25.5F, -40.1F, 22.9F, -37.3F, 22.1F, -35.5F, 21.8F, -33.9F, 20.9F, -31.8F, 20.3F, -26.6F, 18.2F, -19.6F, 19.6F},
                            {43.6F, 28.5F, 40.5F, 33.8F, 36, 36.8F, 31.6F, 38, 27.6F, 38.1F, 23.9F, 37.4F, 20.9F, 35.2F, 18.2F, 32.4F, 15.3F, 28.5F, 15.5F, 23.4F, 17.6F, 18.4F, 23.1F, 17.4F, 27.6F, 19.7F, 31, 20.3F, 33.9F, 22.3F, 37.4F, 24.4F}}),
            new Look(-45F, 48.5F, new float[]{1.2F, 4.4F, 7.4F, 7.2F, 4.6F, 3.7F, 4.7F, 5.3F, 4.4F, 2.3F, 0.2F, -1.4F, -2.5F, -2.8F, -2.5F, -1.4F, 0.5F, 3, 4.2F, 3.2F, 0.9F, -1.1F, -1.9F,
                    -1.8F, -0.4F, 2.1F, 4.6F, 5.6F, 4.7F, 3, 1.4F, 0.4F, 0.4F, 1.9F, 5.4F, 10, 13.5F, 15.8F, 17.8F, 18.6F, 18.1F, 16.9F, 15.3F, 13, 10.7F},
                    new float[]{-4.9F, -8.4F, -11.6F, -12.8F, -11.8F, -9.1F, -7.4F, -7.6F, -9.3F, -12, -14.4F, -15.6F, -15.5F, -15.1F, -15.6F, -17.1F, -19.5F, -22.5F, -24.3F, -24.4F, -23.9F, -23.4F, -23.2F,
                    -23.6F, -24.4F, -25, -23.7F, -20.4F, -16.5F, -14.1F, -14.2F, -17.8F, -20.7F, -18.8F, -15.5F, -14.2F, -14.4F, -15.5F, -16.5F, -16.5F, -15.3F, -13.4F, -11.2F, -8.8F, -6.5F},
                    new float[][]{{-24.5F, 29.3F, -26.6F, 31.6F, -28.2F, 33.1F, -30.2F, 33.8F, -32.1F, 35.3F, -34.6F, 35.3F, -38, 35.2F, -41.2F, 33, -43, 29.3F, -38.1F, 26.8F, -34.7F, 26.7F, -33.5F, 25.9F, -32.1F, 25.2F, -30.1F, 24.6F, -25.2F, 22.4F, -21, 24.7F},
                            {33.2F, 35, 31, 38.8F, 28.9F, 41.9F, 26, 44.9F, 21.9F, 46.4F, 17.4F, 45.9F, 14, 42.9F, 11.9F, 39.2F, 11.9F, 35, 12.5F, 31.1F, 14.7F, 27.8F, 17.6F, 24.6F, 21.9F, 22.3F, 26.8F, 23.3F, 30.3F, 26.7F, 33.1F, 30.3F}}),
            new Look(-41.5F, 38.7F, new float[]{3, 6.9F, 7.7F, 4, 2.1F, 3.9F, 6.5F, 8.1F, 7.6F, 5.3F, 2.6F, -0.2F, -4.5F, -6.2F, -1.5F, 3.3F, 5.6F, 7.6F, 8.6F, 8.1F, 6.3F, 3.9F, 1.2F,
                    -0.4F, -0.4F, 0.7F, 2.6F, 5.1F, 7.2F, 8.4F, 8.3F, 7, 5.6F, 4.2F, 3.3F, 3.9F, 5.6F, 8.1F, 10.7F, 12.5F, 13, 13, 13.4F, 12.7F, 10.4F},
                    new float[]{-10.7F, -14.6F, -17.4F, -17.1F, -14.4F, -11.4F, -11.4F, -15.1F, -19.7F, -23.2F, -25, -24.6F, -20.3F, -15.6F, -17.7F, -22.9F, -26.5F, -29.4F, -30.9F, -30.6F, -29.2F, -28.3F, -28.5F,
                    -29.4F, -30.2F, -30.8F, -30.2F, -27.9F, -24.1F, -19.9F, -17.2F, -17.1F, -19.3F, -23.4F, -26.7F, -27.1F, -25.5F, -24.3F, -23.9F, -24.1F, -23.9F, -21.6F, -17.6F, -13.2F, -9.3F},
                    new float[][]{{-21.7F, 31.7F, -23.1F, 34.7F, -24.6F, 37.6F, -27.2F, 39.5F, -30.4F, 40.9F, -33.9F, 40.2F, -36.8F, 38.1F, -38.7F, 35.1F, -39.4F, 31.7F, -38.7F, 28.3F, -36.2F, 26, -33.7F, 23.8F, -30.4F, 23.1F, -26.6F, 22.5F, -22.5F, 23.8F, -21, 27.8F},
                            {30.4F, 34.5F, 29.6F, 37.6F, 28.1F, 40.7F, 26, 44.4F, 21.9F, 47.1F, 16.8F, 46.8F, 14, 42.4F, 13.3F, 38, 14, 34.5F, 14.9F, 31.6F, 16.1F, 28.6F, 18.1F, 25.2F, 21.9F, 20.9F, 27.4F, 21.2F, 30.3F, 26.2F, 31, 30.7F}}),
            new Look(-45F, 40.8F, new float[]{0.5F, 3.7F, 6.7F, 6.5F, 3.9F, 3, 4.2F, 5.4F, 5.3F, 3, -0.4F, -3.7F, -7.6F, -12, -14.2F, -12.9F, -8.6F, -3.9F, -0.2F, 1.2F, 0.2F, -1.8F, -3.9F,
                    -5.3F, -5.4F, -4.6F, -2.6F, -0.4F, 1.2F, 1.6F, 0.5F, -1.1F, -2.3F, -3.2F, -3.2F, -1.9F, 0.4F, 3.5F, 6.3F, 7.6F, 7.7F, 8.4F, 9.7F, 8.6F, 5.6F},
                    new float[]{-7.2F, -10.9F, -13.5F, -13.5F, -12, -10.2F, -9.3F, -10, -12.8F, -16.5F, -19.3F, -20.4F, -18.5F, -15.3F, -14.2F, -16.8F, -21.8F, -25.8F, -27.4F, -27.4F, -26.7F, -26.2F, -26.2F,
                    -26.7F, -27.6F, -28.5F, -28.1F, -26, -23.2F, -20.4F, -18.5F, -18.5F, -21.3F, -25.5F, -27.4F, -25.8F, -22.3F, -20.2F, -20.4F, -20.9F, -20.4F, -18.3F, -15.6F, -12.8F, -10.2F},
                    new float[][]{{-23.2F, 27.9F, -24.5F, 30.8F, -26.6F, 32.7F, -28.8F, 34.4F, -31.5F, 35.3F, -34.5F, 35.2F, -38, 34.5F, -41.5F, 32, -42.4F, 27.9F, -39.4F, 24.6F, -35.4F, 23.9F, -33.4F, 23.2F, -31.5F, 22.4F, -28.6F, 21, -21.8F, 18.2F, -21.1F, 23.6F},
                            {33.8F, 30.2F, 32.4F, 33.7F, 30.3F, 36.7F, 27.6F, 39.4F, 23.7F, 40.9F, 19.6F, 40.1F, 16.8F, 37.1F, 15.5F, 33.6F, 14.6F, 30.2F, 15.5F, 26.7F, 16.8F, 23.2F, 19.6F, 20.3F, 23.7F, 18.9F, 28.1F, 19.6F, 31.5F, 22.5F, 33.2F, 26.3F}})
    };
    private static final int MOUTH = 45, EYE = 16;
    /** The rows of the mouth from its lower to its upper edge, and of an eye from its middle to its edge. */
    private static final float[] ROWS = {0, 0.18F, 0.5F, 0.82F, 1}, RINGS = {0, 0.75F, 1};
    private static final float GLOW = 5;
    /** How far the face, the light round it (at its inner and at its outer edge) and the wet lights lie off the skin, px: its flat faces cut a little below the round shape these follow. */
    private static final float FACE = 0.13F, LIGHT = 0.09F, LIGHT_EDGE = 0.15F, WET = 0.10F;
    /** How much farther out the mouth and the eyes come with a full bite, px: the torn skin is bent more sharply. */
    private static final float POUT = 0.75F, LID = 0.1F;

    /** Rows of points on the skin, each with its colour, drawn as the quads between them. */
    private static final class Sheet {
        final int rows, columns;
        final float[][] at;
        final int[] colour;

        Sheet(int rows, int columns) {
            this.rows = rows;
            this.columns = columns;
            at = new float[rows * columns][3];
            colour = new int[rows * columns];
        }

        /** {@code turned}: the columns run clockwise, or the rows inwards; the quads face outwards either way. */
        void emit(PoseStack.Pose pose, VertexConsumer vc, boolean turned) {
            for (int r = 0; r + 1 < rows; r++) for (int c = 0; c + 1 < columns; c++) {
                int a = (r + 1) * columns + c, b = r * columns + c;
                if (turned) Draw.quad(pose, vc, at[a + 1], at[b + 1], at[b], at[a], colour[a + 1], colour[b + 1], colour[b], colour[a], 0, 1, 0, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                else Draw.quad(pose, vc, at[a], at[b], at[b + 1], at[a + 1], colour[a], colour[b], colour[b + 1], colour[a + 1], 0, 1, 0, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            }
        }
    }

    /** What the face is made of at one moment: the mouth and eyes, and the light round them. */
    static final class Face {
        private final Frame f;
        private final int step;
        private final int points;
        private final float[] az, up, low;
        private final float[][] eyes = new float[2][EYE * 2];
        private final float[] rest = new float[3], one = new float[3], two = new float[3], out3 = new float[3];

        /** The four looks take turns: each stays for a moment, then flows into the next. */
        Face(Frame f) {
            this.f = f;
            step = f.far() ? 2 : 1;
            points = (MOUTH - 1) / step + 1;
            float turn = f.p.t() * 0.9F % 4, w;
            if (turn < 0) turn += 4;
            int k = Math.min(3, (int) turn);
            w = smoothstep(0.55F, 1, turn - k);
            Look a = LOOKS[k], b = LOOKS[(k + 1) % 4];
            az = new float[points];
            up = new float[points];
            low = new float[points];
            float from = mix(a.from, b.from, w), to = mix(a.to, b.to, w), open = Math.min(1, f.bite * 1.4F);
            for (int i = 0; i < points; i++) {
                float s = (float) i / (points - 1);
                az[i] = from + (to - from) * s;
                up[i] = mix(a.up[i * step], b.up[i * step], w);
                low[i] = mix(a.low[i * step], b.low[i * step], w);
                if (f.bite > 0) {                                        // biting: torn open into a wide arch with a ragged edge, whatever the look
                    float arch = (float) Math.pow(Math.sin(Math.PI * clamp(s, 0.004F, 0.996F)), 0.24F);
                    az[i] = mix(az[i], -37 + 74 * s, open);
                    up[i] = mix(up[i], arch * (19 - 8.5F * tooth(s, 4.5F, 0.3F)) - 3, open);
                    low[i] = mix(low[i], arch * (-35 + 9 * tooth(s, 5, 0.1F)) - 3, open);
                }
            }
            for (int e = 0; e < 2; e++) for (int i = 0; i < EYE * 2; i++) eyes[e][i] = mix(a.eyes[e][i], b.eyes[e][i], w) - (i % 2 == 1 ? f.bite * 9 : 0);
        }

        private static float tooth(float s, float many, float shift) {
            return (float) (Math.pow(Math.abs(Math.sin(Math.PI * (many * s + shift))), 1.6) * Math.pow(Math.max(0, Math.sin(Math.PI * s)), 0.7));
        }

        /** The mouth and the eyes: white, with a breath of colour at their edges. */
        void emitSolid(PoseStack.Pose pose, VertexConsumer vc) {
            mouth().emit(pose, vc, false);
            for (int e = 0; e < 2; e++) eye(eyes[e]).emit(pose, vc, area(eyes[e], EYE) > 0);
        }

        private Sheet mouth() {
            int[] rows = f.far() ? new int[]{0, 2, 4} : new int[]{0, 1, 2, 3, 4};
            Sheet m = new Sheet(rows.length, points);
            for (int r = 0; r < rows.length; r++) for (int i = 0; i < points; i++) {
                float v = ROWS[rows[r]], e = Math.abs(v * 2 - 1);
                on(az[i], low[i] + (up[i] - low[i]) * v, FACE + POUT * f.bite, true, m.at[r * points + i]);
                m.colour[r * points + i] = white(az[i], e * e * e * e);
            }
            if (f.bite > 0) {                                            // the open maw: a sheet of light from lip to lip, bowed inwards
                float flat = Math.min(1, f.bite * 2.2F), deep = Math.max(0, f.bite * 2 - 1), pout = 0.5F * sin((float) Math.PI * f.bite);
                for (int i = 0; i < points; i++) {
                    float[] lowest = m.at[i], highest = m.at[(rows.length - 1) * points + i];
                    float across = sin((float) Math.PI * i / (points - 1));
                    for (int r = 1; r + 1 < rows.length; r++) {
                        float v = ROWS[rows[r]], bow = sin((float) Math.PI * v);
                        float[] at = m.at[r * points + i];
                        for (int d = 0; d < 3; d++) at[d] = mix(at[d], lowest[d] + (highest[d] - lowest[d]) * v + (d == 2 ? bow * (deep * across - pout) : 0), flat);
                    }
                }
            }
            return m;
        }

        private Sheet eye(float[] outline) {
            int skip = f.far() ? 2 : 1, columns = EYE / skip + 1;
            float[] rings = f.far() ? new float[]{0, 1} : RINGS;
            float mx = 0, my = 0;
            for (int i = 0; i < EYE; i++) {
                mx += outline[i * 2] / EYE;
                my += outline[i * 2 + 1] / EYE;
            }
            Sheet s = new Sheet(rings.length, columns);
            for (int r = 0; r < rings.length; r++) for (int c = 0; c < columns; c++) {
                int i = c * skip % EYE;
                float x = mx + (outline[i * 2] - mx) * rings[r], y = my + (outline[i * 2 + 1] - my) * rings[r];
                on(x, y, FACE + LID * f.bite, false, s.at[r * columns + c]);
                s.colour[r * columns + c] = white(x, (float) Math.pow(rings[r], 6));
            }
            return s;
        }

        /** A soft light round the mouth and the eyes, and two wet lights on the crown. */
        void emitGlow(PoseStack.Pose pose, VertexConsumer vc) {
            int ends = f.far() ? 2 : 4, n = 2 * (points - 1 + ends);
            float[] ring = new float[n * 2];                            // along the upper lip, down the one corner, back along the lower lip, up the other
            for (int i = 0; i < n; i++) {
                int side = i < points ? 0 : i < points + ends ? 1 : i < 2 * points + ends - 1 ? 2 : 3;
                int k = side == 0 ? i : side == 1 ? points - 1 : side == 2 ? 2 * points + ends - 2 - i : 0;
                float v = side == 0 ? 0 : side == 1 ? (float) (i - points + 1) / ends : side == 2 ? 1 : 1 - (float) (i - 2 * points - ends + 2) / ends;
                ring[i * 2] = az[k];
                ring[i * 2 + 1] = mix(up[k], low[k], v);
            }
            glow(pose, vc, ring, n, 1, true);
            for (float[] e : eyes) glow(pose, vc, e, EYE, f.far() ? 2 : 1, false);
            if (!f.far()) {
                wet(pose, vc, -40, 50, 8, 3.6F);
                wet(pose, vc, -19, 57, 2.6F, 1.8F);
            }
        }

        private void glow(PoseStack.Pose pose, VertexConsumer vc, float[] q, int n, int skip, boolean mouth) {
            int columns = n / skip + 1;
            boolean left = area(q, n) > 0;
            float more = mouth ? 0 : LID * f.bite, strong = mouth ? 0.34F * (1 - Math.min(1, f.bite * 1.6F)) : 0.34F;   // round the torn mouth it would lie in pieces, half under the lips
            Sheet s = new Sheet(2, columns);
            for (int c = 0; c < columns; c++) {
                int i = c * skip % n, next = (i + skip) % n, last = (i - skip + n) % n;
                float dx = q[next * 2] - q[last * 2], dy = q[next * 2 + 1] - q[last * 2 + 1], l = Math.max(1.0E-6F, (float) Math.sqrt(dx * dx + dy * dy)) * (left ? 1 : -1);
                float x = q[i * 2], y = q[i * 2 + 1], ox = x + dy / l * GLOW, oy = y - dx / l * GLOW;
                on(x, y, LIGHT + more, mouth, s.at[c]);
                on(ox, oy, LIGHT_EDGE + more, mouth, s.at[columns + c]);
                s.colour[c] = pearl(x, 0.35F, 0.65F, strong);
                s.colour[columns + c] = pearl(ox, 0.35F, 0.65F, 0);
            }
            s.emit(pose, vc, left);
        }

        private void wet(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float wide, float high) {
            Sheet s = new Sheet(2, 13);
            for (int c = 0; c < 13; c++) {
                float a = 2 * (float) Math.PI * c / 12, across = cos(a), upwards = sin(a);
                on(x, y, WET, true, s.at[c]);
                on(x + across * wide / cos((float) Math.toRadians(y)), y + upwards * high - across * 3, WET, true, s.at[13 + c]);
                s.colour[c] = argb(0.86F, 0.88F, 1, 1);
                s.colour[13 + c] = argb(0.86F, 0.88F, 1, 0.75F);
            }
            s.emit(pose, vc, true);
        }

        private int white(float x, float edge) {
            float tint = 0.18F * edge, h = x * 0.055F + f.p.t() * 0.8F;
            return argb(1 - tint + tint * hue(h, 0), 1 - tint + tint * hue(h, 1), 1 - tint + tint * hue(h, 2), 1);
        }

        private int pearl(float x, float least, float more, float alpha) {
            float h = x * 0.055F + f.p.t() * 0.8F;
            return argb(least + more * hue(h, 0), least + more * hue(h, 1), least + more * hue(h, 2), alpha);
        }

        private static float hue(float h, int channel) { return 0.5F + 0.5F * sin(h + channel * 2.094F); }

        /** The point of the skin one sees from the middle in this direction, {@code out} px off it; without {@code maw} as if the mouth were not hollow, for what lies over it. */
        private void on(float right, float high, float out, boolean maw, float[] to) {
            double a = Math.toRadians(right), e = Math.toRadians(high);
            float level = cos(e);
            skinAt(-sin(a) * level, sin(e), -cos(a) * level, maw, to, out3);
            float nx = out3[0], ny = out3[1], nz = out3[2];
            if (f.bite > 0.005F) {                                      // the torn mouth has turned the skin: which way it faces now
                double tiny = 0.02;
                skinAt(-sin(a) * cos(e + tiny), sin(e + tiny), -cos(a) * cos(e + tiny), maw, one, out3);
                skinAt(-sin(a + tiny) * level, sin(e), -cos(a + tiny) * level, maw, two, out3);
                float ax = one[0] - to[0], ay = one[1] - to[1], az = one[2] - to[2], bx = two[0] - to[0], by = two[1] - to[1], bz = two[2] - to[2];
                nx = ay * bz - az * by;
                ny = az * bx - ax * bz;
                nz = ax * by - ay * bx;
                float l = Math.max(1.0E-9F, (float) Math.sqrt(nx * nx + ny * ny + nz * nz)) * (nx * to[0] + ny * (to[1] - 5) + nz * to[2] < 0 ? -1 : 1);
                nx /= l;
                ny /= l;
                nz /= l;
            }
            to[0] += nx * out;
            to[1] += ny * out;
            to[2] += nz * out;
        }

        /** The place of the skin in this direction from the middle, and which way it faces at rest. */
        private void skinAt(float dx, float dy, float dz, boolean maw, float[] to, float[] facing) {
            float big = 6 / Math.max(Math.abs(dx), Math.max(Math.abs(dy), Math.abs(dz)));
            float x = dx * big, y = 6 + dy * big, z = dz * big;
            float side = SlimeBodyMesh.RADII_SHELL[0], top = SlimeBodyMesh.RADII_SHELL[1], foot = SlimeBodyMesh.RADII_SHELL[2];
            float cx = clamp(x, side - 6, 6 - side), cy = clamp(y, foot, 12 - top), cz = clamp(z, side - 6, 6 - side), h = y > cy ? top : foot;
            float ex = (x - cx) / side, ey = (y - cy) / h, ez = (z - cz) / side, l = Math.max(1.0E-9F, (float) Math.sqrt(ex * ex + ey * ey + ez * ez));
            rest[0] = cx + ex / l * side;
            rest[1] = cy + ey / l * h;
            rest[2] = cz + ez / l * side;
            float nx = ex / side, ny = ey / h, nz = ez / side, n = Math.max(1.0E-9F, (float) Math.sqrt(nx * nx + ny * ny + nz * nz));
            facing[0] = nx / n;
            facing[1] = ny / n;
            facing[2] = nz / n;
            squash(rest, f, to);
            own(rest, 0, f.p.t(), f.bite, maw, to, 0);
        }
    }

    /** One point of {@link SlimeBodyMesh#deform}'s common squash, with what is the same for the whole body taken from the frame. */
    static void squash(float[] r, Frame f, float[] to) {
        float x = r[0], y = r[1], z = r[2], h = clamp(y / SlimeBodyMesh.BODY_H, 0, 1);
        float foot = (1 - smoothstep(0, SlimeBodyMesh.FOOT_H * 2, h)) * f.p.ground();
        float lift = SlimeBodyMesh.DOME_UP * smoothstep(SlimeBodyMesh.DOME_H, 1, h) * (1 - clamp((x * x + z * z) / 36, 0, 1));
        float s = (1 + f.p.sag() * SlimeBodyMesh.sagProfile(h) * SlimeBodyMesh.SAG_K) * (1 + SlimeBodyMesh.FOOT_W * foot)
                * (1 + f.p.wobble() * sin(f.p.t() * SlimeBodyMesh.WOB_W + y * SlimeBodyMesh.WOB_K)) * f.wide;
        to[0] = x * s;
        to[1] = (y * (1 - SlimeBodyMesh.FOOT_PRESS * foot) + lift) * f.high;
        to[2] = z * s;
    }

    private static float mix(float a, float b, float w) { return a + (b - a) * w; }

    /** Twice the area a closed outline goes round, positive if it runs to the left as one looks at it. */
    private static float area(float[] q, int n) {
        float sum = 0;
        for (int i = 0, j = n - 1; i < n; j = i++) sum += q[j * 2] * q[i * 2 + 1] - q[i * 2] * q[j * 2 + 1];
        return sum;
    }
}
