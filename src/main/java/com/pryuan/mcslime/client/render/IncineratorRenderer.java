package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.IncineratorBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The SR2 incinerator column (after the in-game look): a dark core with glowing orange diagonal stripes held by
 * four white-and-blue legs, a white collar, a ~1.4-block tube of white-hot fire with a flickering orange halo,
 * a white cap ring with a blue band and a dark dome on top. All parts sample incinerator_atlas.png (8 x 4 regions of
 * 64 px = 16 art pixels per block): row 0 = side textures (white metal, blue metal, striped core, dome, flame, embers,
 * curb, warning plate), row 1 = the matching top textures, row 2 = lime lamp, ash.
 */
public class IncineratorRenderer implements BlockEntityRenderer<IncineratorBlockEntity, IncineratorRenderer.RenderState> {
    public static final Identifier ATLAS = McSlimeMod.id("textures/block/incinerator_atlas.png");
    public static final int WHITE = 0, BLUE = 1, CORE = 2, DOME = 3, FLAME = 4, EMBER = 5, CURB = 6, PLATE = 7;
    public static final int LIME = 16, ASH = 17;
    private static final int FULL_BRIGHT = LightCoordsUtil.FULL_BRIGHT;
    private static final int SIDES = 12;

    public IncineratorRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public float time;
        /** Drawn by CorralZoneRenderer instead (centre of an incinerator space). */
        public boolean zoneDraws;
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public AABB getRenderBoundingBox(IncineratorBlockEntity be) {
        var p = be.getBlockPos();
        return new AABB(p.getX() - 0.5, p.getY(), p.getZ() - 0.5, p.getX() + 1.5, p.getY() + 3.2, p.getZ() + 1.5);
    }

    @Override
    public int getViewDistance() { return 96; }

    @Override
    public void extractRenderState(IncineratorBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        long gt = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.time = (gt % 24000L + partialTick) / 20.0F;
        state.zoneDraws = false;
        if (be.getLevel() instanceof net.minecraft.client.multiplayer.ClientLevel cl) {
            for (var z : CorralZoneClientCache.getZones()) {
                if (z.incinerator() && be.getBlockPos().equals(CorralZoneRenderer.incineratorCenter(cl, z))) { state.zoneDraws = true; break; }
            }
        }
    }

    @Override
    public void submit(RenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (state.zoneDraws) return;
        int light = state.lightCoords;
        float t = state.time;
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(ATLAS), (pose, vc) -> emitBody(pose, vc, light));
        collector.submitCustomGeometry(poseStack, RenderTypes.eyes(ATLAS), (pose, vc) -> emitHalo(pose, vc, t));   // unlit glow layer
        poseStack.popPose();
    }

    // ------------------------------------------------------------------ geometry
    static final float TUBE_Y0 = 1.14F, TUBE_Y1 = 2.56F;

    static void emitBody(PoseStack.Pose pose, VertexConsumer vc, int light) {
        // base plate
        box(pose, vc, -0.74F, 0.0F, -0.74F, 0.74F, 0.08F, 0.74F, BLUE, 0.85F, light);
        // dark core with glowing stripes (self-lit)
        cylinder(pose, vc, 0, 0.06F, 0.27F, 0.27F, 1.0F, CORE, 1, 1, 1, FULL_BRIGHT, true);
        // four legs: blue boots, white fins curving in to the collar
        for (int i = 0; i < 4; i++) {
            double a = Math.PI / 4 + i * Math.PI / 2;
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            // the boot's top is covered by the fin (no top face: it would sit coplanar with the fin's underside),
            // and the fin's inner and outer faces no longer cross each other (they used to, which flickered)
            leg(pose, vc, c, s, 0.27F, 0.40F, 0.74F, 0.62F, 0.17F, 0.16F, 0.08F, 0.38F, BLUE, false, light);
            leg(pose, vc, c, s, 0.40F, 0.27F, 0.62F, 0.36F, 0.16F, 0.12F, 0.38F, 1.02F, WHITE, true, light);
        }
        // collar under the tube
        cylinder(pose, vc, 0, 0.98F, 0.44F, 0.44F, 0.16F, WHITE, 1, 1, 1, light, false);
        disc(pose, vc, 1.14F, 0.44F, true, WHITE, 0.92F, light);
        cylinder(pose, vc, 0, 1.0F, 0.445F, 0.445F, 0.04F, BLUE, 1, 1, 1, light, false);
        // white-hot flame tube
        cylinder(pose, vc, 0, TUBE_Y0, 0.33F, 0.33F, TUBE_Y1 - TUBE_Y0, FLAME, 1, 1, 1, FULL_BRIGHT, false);
        // cap: flared underside, white ring with a blue band, dark dome
        cylinder(pose, vc, 0, TUBE_Y1 - 0.02F, 0.38F, 0.46F, 0.08F, WHITE, 0.86F, 0.88F, 0.9F, light, false);
        disc(pose, vc, TUBE_Y1 + 0.06F, 0.46F, false, WHITE, 0.8F, light);
        cylinder(pose, vc, 0, TUBE_Y1 + 0.06F, 0.47F, 0.47F, 0.18F, WHITE, 1, 1, 1, light, false);
        cylinder(pose, vc, 0, TUBE_Y1 + 0.10F, 0.475F, 0.475F, 0.05F, BLUE, 1, 1, 1, light, false);
        disc(pose, vc, TUBE_Y1 + 0.24F, 0.47F, true, WHITE, 1.0F, light);
        dome(pose, vc, TUBE_Y1 + 0.24F, 0.27F, light);
    }

    /** Orange glow around the tube plus two flame tongues licking up its sides (like the SR2 incinerator). */
    static void emitHalo(PoseStack.Pose pose, VertexConsumer vc, float t) {
        // white-hot core: drawn unlit (eyes pass) over the tube so it reads glowing even in daylight
        cylinder4(pose, vc, TUBE_Y0, 0.335F, TUBE_Y1 - TUBE_Y0, 1.0F, 1.0F, 1.0F, 1.0F);
        float pulse = 0.30F + 0.06F * (float) Math.sin(t * 7.0F) + 0.03F * (float) Math.sin(t * 13.0F);
        cylinder4(pose, vc, TUBE_Y0 - 0.02F, 0.40F, TUBE_Y1 - TUBE_Y0 + 0.04F, 1.0F, 0.78F, 0.38F, pulse);
        cylinder4(pose, vc, TUBE_Y0, 0.50F, TUBE_Y1 - TUBE_Y0 - 0.1F, 1.0F, 0.55F, 0.15F, pulse * 0.55F);
        for (int k = 0; k < 2; k++) {
            double a = k * Math.PI + 0.6 + Math.sin(t * 0.9 + k) * 0.5;
            float c = (float) Math.cos(a), s = (float) Math.sin(a);
            float sway = 0.05F * (float) Math.sin(t * 5.0F + k * 2.0F);
            float h = 0.85F + 0.15F * (float) Math.sin(t * 6.0F + k);
            float r0 = 0.30F, r1 = 0.52F;
            float y0 = TUBE_Y0 + 0.05F, y1 = y0 + h;
            float tx = -s, tz = c;   // tangent
            // tongue: wide at the bottom, pointed and leaning out at the top
            quad(pose, vc,
                    c * r0 + tx * 0.16F, y0, s * r0 + tz * 0.16F,
                    c * r0 - tx * 0.16F, y0, s * r0 - tz * 0.16F,
                    c * (r1 + sway) - tx * 0.02F, y1, s * (r1 + sway) - tz * 0.02F,
                    c * (r1 + sway) + tx * 0.02F, y1, s * (r1 + sway) + tz * 0.02F,
                    FLAME, 1.0F, 0.72F, 0.30F, 0.85F, c, 0, s, FULL_BRIGHT);
            quad(pose, vc,
                    c * (r1 + sway) + tx * 0.02F, y1, s * (r1 + sway) + tz * 0.02F,
                    c * (r1 + sway) - tx * 0.02F, y1, s * (r1 + sway) - tz * 0.02F,
                    c * r0 - tx * 0.16F, y0, s * r0 - tz * 0.16F,
                    c * r0 + tx * 0.16F, y0, s * r0 + tz * 0.16F,
                    FLAME, 1.0F, 0.72F, 0.30F, 0.85F, -c, 0, -s, FULL_BRIGHT);
        }
    }

    // ------------------------------------------------------------------ atlas layout
    /**
     * Both the incinerator atlas and the ranch atlas are an 8 x 4 grid of regions. Row 0 holds each material's SIDE
     * texture, row 1 directly below holds the same material's TOP texture (so {@link #top} is just "+8"), rows 2-3 hold
     * extras. Every region is one block of texture (16 art pixels), and every face is mapped at that density.
     */
    static final int COLS = 8, ROWS = 4;
    static final float RW = 1.0F / COLS, RH = 1.0F / ROWS;
    /** UV inset per edge on a region border (a fraction of a texel). */
    private static final float UV_INSET = 0.0006F;

    /** The top-face region of a side region. */
    static int top(int region) { return region < COLS ? region + COLS : region; }

    private static boolean onGrid(float v, float step) {
        float r = v / step;
        return Math.abs(r - Math.round(r)) < 1e-4F;
    }

    // ------------------------------------------------------------------ primitives
    static float u0(int region) { return (region % COLS) * RW; }
    static float v0(int region) { return (region / COLS) * RH; }

    /** Start offset that centres a span shorter than one block in the texture (so thin parts show its middle). */
    static float centred(float len) { return len < 1.0F ? (1.0F - len) * 0.5F : 0.0F; }

    /**
     * Density-mapped quad, the way Blockbench maps a face: 16 texels per block, never stretched. p0..p3 are the
     * bottom-left, bottom-right, top-right and top-left corners (any quad shape: bilinear in between); s and t are the
     * face's texture coordinates in blocks (t grows upwards, t0 at the bottom edge). Atlas regions can't wrap, so a
     * face longer than one block is cut at every whole block and each piece repeats the region.
     */
    static void dq(PoseStack.Pose pose, VertexConsumer vc, float[] p0, float[] p1, float[] p2, float[] p3,
                   float s0, float s1, float t0, float t1, int region, float r, float g, float b, float a,
                   float nx, float ny, float nz, int light) {
        float sh = CorralZoneRenderer.shadeFor(nx, ny, nz);
        dqRaw(pose, vc, p0, p1, p2, p3, s0, s1, t0, t1, region, r * sh, g * sh, b * sh, a, nx, ny, nz, light);
    }

    /** {@link #dq} without the baked facing shade (for callers that shade the colour themselves).
     *  Supports both ascending and descending s/t spans so adjacent 3D box faces share exact pixel-aligned creases. */
    static void dqRaw(PoseStack.Pose pose, VertexConsumer vc, float[] p0, float[] p1, float[] p2, float[] p3,
                      float s0, float s1, float t0, float t1, int region, float r, float g, float b, float a,
                      float nx, float ny, float nz, int light) {
        float sl = Math.abs(s1 - s0), tl = Math.abs(t1 - t0);
        if (sl < 1e-5F || tl < 1e-5F) return;
        float ua = u0(region), va = v0(region);
        boolean sAsc = s1 > s0, tAsc = t1 > t0;
        float sa = s0;
        while (sAsc ? sa < s1 - 1e-4F : sa > s1 + 1e-4F) {
            float sBase = sAsc ? (float) Math.floor(sa + 1e-4F) : (float) Math.ceil(sa - 1e-4F) - 1.0F;
            float sb = sAsc ? Math.min(s1, sBase + 1.0F) : Math.max(s1, sBase);
            float ta = t0;
            while (tAsc ? ta < t1 - 1e-4F : ta > t1 + 1e-4F) {
                float tBase = tAsc ? (float) Math.floor(ta + 1e-4F) : (float) Math.ceil(ta - 1e-4F) - 1.0F;
                float tb = tAsc ? Math.min(t1, tBase + 1.0F) : Math.max(t1, tBase);
                float a0 = Math.abs(sa - s0) / sl, a1 = Math.abs(sb - s0) / sl;
                float b0 = Math.abs(ta - t0) / tl, b1 = Math.abs(tb - t0) / tl;
                float[] q0 = bil(p0, p1, p2, p3, a0, b0), q1 = bil(p0, p1, p2, p3, a1, b0);
                float[] q2 = bil(p0, p1, p2, p3, a1, b1), q3 = bil(p0, p1, p2, p3, a0, b1);
                float uL = ua + (sa - sBase) * RW, uR = ua + (sb - sBase) * RW;
                float vB = va + (1.0F - (ta - tBase)) * RH, vT = va + (1.0F - (tb - tBase)) * RH;
                quad(pose, vc, q0[0], q0[1], q0[2], q1[0], q1[1], q1[2], q2[0], q2[1], q2[2], q3[0], q3[1], q3[2],
                        uL, vB, uR, vT, r, g, b, a, nx, ny, nz, light);
                ta = tb;
            }
            sa = sb;
        }
    }

    private static float[] bil(float[] p0, float[] p1, float[] p2, float[] p3, float a, float b) {
        float[] out = new float[3];
        for (int k = 0; k < 3; k++) {
            float bot = p0[k] + (p1[k] - p0[k]) * a, top = p3[k] + (p2[k] - p3[k]) * a;
            out[k] = bot + (top - bot) * b;
        }
        return out;
    }

    private static float[] v3(float x, float y, float z) { return new float[]{x, y, z}; }

    static void cylinder(PoseStack.Pose pose, VertexConsumer vc, float cy, float y0, float rBottom, float rTop, float h,
                         int region, float r, float g, float b, int light, boolean shadeStripes) {
        cylinderAt(pose, vc, 0, 0, y0, rBottom, rTop, h, region, r, g, b, light, shadeStripes);
    }

    /**
     * Upright cylinder (12 sides). The side texture runs around it at 16 texels per block: the circumference is rounded
     * to whole blocks so the wrap closes without a seam, and the height is measured in blocks from the local origin
     * (stacked parts line up). The CORE stripes keep their own single wrap.
     */
    static void cylinderAt(PoseStack.Pose pose, VertexConsumer vc, float ox, float oz, float y0, float rBottom, float rTop, float h,
                           int region, float r, float g, float b, int light, boolean shadeStripes) {
        float y1 = y0 + h;
        float ua = u0(region), va = v0(region);
        float rr = (rBottom + rTop) * 0.5F;
        float circ = (float) (2 * Math.PI * rr);
        float wrap = circ < 0.75F ? circ : Math.max(1, Math.round(circ));
        float t0 = y0, t1 = y1;
        if (h < 1.0F) {   // short rings: centre them on the texture instead of cutting at whole blocks
            t0 = centred(h); t1 = t0 + h;
        }
        for (int i = 0; i < SIDES; i++) {
            double a0 = 2 * Math.PI * i / SIDES, a1 = 2 * Math.PI * (i + 1) / SIDES;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float nx = (float) Math.cos((a0 + a1) / 2), nz = (float) Math.sin((a0 + a1) / 2);
            // simple baked side light so the round shape reads even when self-lit
            float shade = 0.90F + 0.10F * (0.5F + 0.5F * (nx * 0.6F - nz * 0.8F));
            if (shadeStripes) {
                // wrap the texture once around the core (1/12 per face, half its height) so the stripes stay diagonal
                float uA = ua + RW * i / SIDES, uB = ua + RW * (i + 1) / SIDES;
                quad(pose, vc, ox + c0 * rBottom, y0, oz + s0 * rBottom, ox + c1 * rBottom, y0, oz + s1 * rBottom,
                        ox + c1 * rTop, y1, oz + s1 * rTop, ox + c0 * rTop, y1, oz + s0 * rTop,
                        uA, va + RH * 0.5F, uB, va, r * shade, g * shade, b * shade, 1.0F, nx, 0, nz, light);
                continue;
            }
            dqRaw(pose, vc, v3(ox + c0 * rBottom, y0, oz + s0 * rBottom), v3(ox + c1 * rBottom, y0, oz + s1 * rBottom),
                    v3(ox + c1 * rTop, y1, oz + s1 * rTop), v3(ox + c0 * rTop, y1, oz + s0 * rTop),
                    wrap * i / SIDES, wrap * (i + 1) / SIDES, t0, t1, region, r * shade, g * shade, b * shade, 1.0F,
                    nx, 0, nz, light);
        }
    }

    private static void cylinder4(PoseStack.Pose pose, VertexConsumer vc, float y0, float rad, float h,
                                  float r, float g, float b, float a) {
        float y1 = y0 + h;
        float circ = (float) (2 * Math.PI * rad), wrap = Math.max(1, Math.round(circ));
        for (int i = 0; i < SIDES; i++) {
            double a0 = 2 * Math.PI * i / SIDES, a1 = 2 * Math.PI * (i + 1) / SIDES;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float nx = (float) Math.cos((a0 + a1) / 2), nz = (float) Math.sin((a0 + a1) / 2);
            dqRaw(pose, vc, v3(c1 * rad, y0, s1 * rad), v3(c0 * rad, y0, s0 * rad), v3(c0 * rad, y1, s0 * rad), v3(c1 * rad, y1, s1 * rad),
                    wrap * (SIDES - i - 1) / SIDES, wrap * (SIDES - i) / SIDES, y0, y1, FLAME, r, g, b, a, nx, 0, nz, FULL_BRIGHT);
        }
    }

    /** Flat round lid: the region's TOP texture projected straight down (16 texels per block, centred on the axis). */
    static void disc(PoseStack.Pose pose, VertexConsumer vc, float y, float rad, boolean up, int region, float tint, int light) {
        discAt(pose, vc, 0, 0, y, rad, up, region, tint, light);
    }

    static void discAt(PoseStack.Pose pose, VertexConsumer vc, float ox, float oz, float y, float rad, boolean up, int region, float tint, int light) {
        int tr = top(region);
        float ua = u0(tr), va = v0(tr);
        float rc = Math.min(rad, 0.499F);
        for (int i = 0; i < SIDES; i++) {
            double a0 = 2 * Math.PI * i / SIDES, a1 = 2 * Math.PI * (i + 1) / SIDES;
            float x0 = (float) Math.cos(a0) * rad, z0 = (float) Math.sin(a0) * rad;
            float x1 = (float) Math.cos(a1) * rad, z1 = (float) Math.sin(a1) * rad;
            float k = rc / rad;
            float[] uv0 = {ua + (0.5F + x0 * k) * RW, va + (0.5F + z0 * k) * RH};
            float[] uv1 = {ua + (0.5F + x1 * k) * RW, va + (0.5F + z1 * k) * RH};
            float[] uvc = {ua + 0.5F * RW, va + 0.5F * RH};
            if (up) quadUV(pose, vc, ox, y, oz, ox + x1, y, oz + z1, ox + x0, y, oz + z0, ox, y, oz, uvc, uv1, uv0, uvc, tint, light, 0, 1, 0);
            else quadUV(pose, vc, ox, y, oz, ox + x0, y, oz + z0, ox + x1, y, oz + z1, ox, y, oz, uvc, uv0, uv1, uvc, tint, light, 0, -1, 0);
        }
    }

    /** A quad with its own UV per corner (planar projections: discs, domes). */
    private static void quadUV(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
                               float x2, float y2, float z2, float x3, float y3, float z3,
                               float[] t0, float[] t1, float[] t2, float[] t3, float tint, int light, float nx, float ny, float nz) {
        float[][] p = {{x0, y0, z0}, {x1, y1, z1}, {x2, y2, z2}, {x3, y3, z3}};
        float[][] t = {t0, t1, t2, t3};
        int[] order = CorralZoneRenderer.windsAgainst(x0, y0, z0, x1, y1, z1, x3, y3, z3, nx, ny, nz) ? new int[]{0, 3, 2, 1} : new int[]{0, 1, 2, 3};
        for (int k : order) {
            vc.addVertex(pose, p[k][0], p[k][1], p[k][2]).setColor(tint, tint, tint, 1.0F).setUv(t[k][0], t[k][1])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        }
    }

    private static void dome(PoseStack.Pose pose, VertexConsumer vc, float y, float rad, int light) {
        domeAt(pose, vc, 0, 0, y, rad, DOME, light);
    }

    /**
     * Half-sphere cap. The incinerator's dark DOME keeps its sky-like gradient running from rim to top; every other
     * material gets its TOP texture projected from above, so the cap matches the lids and tops beside it.
     */
    static void domeAt(PoseStack.Pose pose, VertexConsumer vc, float ox, float oz, float y, float rad, int region, int light) {
        int rings = 4;
        boolean gradient = region == DOME;
        int tr = gradient ? region : top(region);
        float ua = u0(tr), va = v0(tr);
        float rc = Math.min(rad, 0.499F) / rad;
        for (int j = 0; j < rings; j++) {
            double p0 = (Math.PI / 2) * j / rings, p1 = (Math.PI / 2) * (j + 1) / rings;
            float r0 = (float) Math.cos(p0) * rad, r1 = (float) Math.cos(p1) * rad;
            float h0 = y + (float) Math.sin(p0) * rad * 0.9F, h1 = y + (float) Math.sin(p1) * rad * 0.9F;
            for (int i = 0; i < SIDES; i++) {
                double a0 = 2 * Math.PI * i / SIDES, a1 = 2 * Math.PI * (i + 1) / SIDES;
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                float ny = (float) Math.sin((p0 + p1) / 2), nh = (float) Math.cos((p0 + p1) / 2);
                float nx = (float) Math.cos((a0 + a1) / 2) * nh, nz = (float) Math.sin((a0 + a1) / 2) * nh;
                float shade = 0.85F + 0.15F * ny;
                if (gradient) {
                    quad(pose, vc, ox + c0 * r0, h0, oz + s0 * r0, ox + c1 * r0, h0, oz + s1 * r0, ox + c1 * r1, h1, oz + s1 * r1, ox + c0 * r1, h1, oz + s0 * r1,
                            ua, va + RH - j * RH * 0.24F, ua + RW, va + RH - (j + 1) * RH * 0.24F, shade, shade, shade, 1, nx, ny, nz, light);
                    continue;
                }
                float[] t0 = {ua + (0.5F + c0 * r0 * rc) * RW, va + (0.5F + s0 * r0 * rc) * RH};
                float[] t1 = {ua + (0.5F + c1 * r0 * rc) * RW, va + (0.5F + s1 * r0 * rc) * RH};
                float[] t2 = {ua + (0.5F + c1 * r1 * rc) * RW, va + (0.5F + s1 * r1 * rc) * RH};
                float[] t3 = {ua + (0.5F + c0 * r1 * rc) * RW, va + (0.5F + s0 * r1 * rc) * RH};
                quadUV(pose, vc, ox + c0 * r0, h0, oz + s0 * r0, ox + c1 * r0, h0, oz + s1 * r0, ox + c1 * r1, h1, oz + s1 * r1, ox + c0 * r1, h1, oz + s0 * r1,
                        t0, t1, t2, t3, shade, light, nx, ny, nz);
            }
        }
    }

    /**
     * One leg segment along direction (c, s): from radius rIn0..rOut0 at y0 to rIn1..rOut1 at y1 with half widths w0 / w1.
     * (outer edge leans in as it rises, so the legs curve up into the collar like the SR2 fins)
     */
    private static void leg(PoseStack.Pose pose, VertexConsumer vc, float c, float s,
                            float rIn0, float rIn1, float rOut0, float rOut1, float w0, float w1, float y0, float y1,
                            int region, boolean topFace, int light) {
        float tx = -s, tz = c;
        float[][] b = {
                {c * rIn0 - tx * w0, y0, s * rIn0 - tz * w0}, {c * rIn0 + tx * w0, y0, s * rIn0 + tz * w0},
                {c * rOut0 + tx * w0, y0, s * rOut0 + tz * w0}, {c * rOut0 - tx * w0, y0, s * rOut0 - tz * w0}};
        float[][] u = {
                {c * rIn1 - tx * w1, y1, s * rIn1 - tz * w1}, {c * rIn1 + tx * w1, y1, s * rIn1 + tz * w1},
                {c * rOut1 + tx * w1, y1, s * rOut1 + tz * w1}, {c * rOut1 - tx * w1, y1, s * rOut1 - tz * w1}};
        // outer face (brightest), two side faces, top, inner face
        face(pose, vc, b[3], b[2], u[2], u[3], region, 1.0F, c, 0.3F, s, light);
        face(pose, vc, b[2], b[1], u[1], u[2], region, 0.92F, tx, 0, tz, light);
        face(pose, vc, b[0], b[3], u[3], u[0], region, 0.92F, -tx, 0, -tz, light);
        if (topFace) face(pose, vc, u[0], u[3], u[2], u[1], top(region), 0.95F, 0, 1, 0, light);
        face(pose, vc, b[1], b[0], u[0], u[1], region, 0.85F, -c, 0, -s, light);
    }

    /** A face at real size: width from its bottom edge, height from its left edge, each centred when under a block. */
    private static void face(PoseStack.Pose pose, VertexConsumer vc, float[] p0, float[] p1, float[] p2, float[] p3,
                             int region, float shade, float nx, float ny, float nz, int light) {
        float w = dist(p0, p1), h = Math.max(dist(p0, p3), dist(p1, p2));
        float s0 = centred(w), t0 = centred(h);
        dqRaw(pose, vc, p0, p1, p2, p3, s0, s0 + w, t0, t0 + h, region, shade, shade, shade, 1, nx, ny, nz, light);
    }

    private static float dist(float[] a, float[] b) {
        float dx = a[0] - b[0], dy = a[1] - b[1], dz = a[2] - b[2];
        return (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    static void box(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
                    int region, float tint, int light) {
        box(pose, vc, x0, y0, z0, x1, y1, z1, region, tint, tint, tint, light);
    }

    /**
     * Axis-aligned box mapped like a Blockbench cube with world-aligned UVs: the top shows the material's TOP region
     * (x / z in blocks), each side its SIDE region (along the side / height in blocks), so neighbouring boxes and the
     * top-to-side edges line up instead of every face squeezing the whole texture in.
     */
    static void box(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
                    int region, float r, float g, float b, int light) {
        int tr = top(region);
        dqRaw(pose, vc, v3(x0, y1, z1), v3(x1, y1, z1), v3(x1, y1, z0), v3(x0, y1, z0), x0, x1, -z1, -z0, tr, r, g, b, 1, 0, 1, 0, light);
        float sd = 0.92F;
        dqRaw(pose, vc, v3(x1, y0, z0), v3(x0, y0, z0), v3(x0, y1, z0), v3(x1, y1, z0), x1, x0, y0, y1, region, r * sd, g * sd, b * sd, 1, 0, 0, -1, light);
        dqRaw(pose, vc, v3(x0, y0, z1), v3(x1, y0, z1), v3(x1, y1, z1), v3(x0, y1, z1), x0, x1, y0, y1, region, r * sd, g * sd, b * sd, 1, 0, 0, 1, light);
        dqRaw(pose, vc, v3(x0, y0, z0), v3(x0, y0, z1), v3(x0, y1, z1), v3(x0, y1, z0), z0, z1, y0, y1, region, r * sd, g * sd, b * sd, 1, -1, 0, 0, light);
        dqRaw(pose, vc, v3(x1, y0, z1), v3(x1, y0, z0), v3(x1, y1, z0), v3(x1, y1, z1), z1, z0, y0, y1, region, r * sd, g * sd, b * sd, 1, 1, 0, 0, light);
    }

    static void quad(PoseStack.Pose pose, VertexConsumer vc,
                     float x0, float y0, float z0, float x1, float y1, float z1,
                     float x2, float y2, float z2, float x3, float y3, float z3,
                     float ua, float va, float ub, float vb,
                     float r, float g, float b, float a, float nx, float ny, float nz, int light) {
        // pull every UV edge a hair inward: atlas regions sit edge to edge, and a UV landing exactly on a region border
        // can pick up a texel row of the neighbouring texture (a thin broken line along the face edge)
        // (only edges ON a region border move, so wrapped stripes and dome rings still meet exactly)
        float iu = Math.signum(ub - ua) * UV_INSET, iv = Math.signum(vb - va) * UV_INSET;
        if (onGrid(ua, RW)) ua += iu;
        if (onGrid(ub, RW)) ub -= iu;
        if (onGrid(va, RH)) va += iv;
        if (onGrid(vb, RH)) vb -= iv;
        // normal always up: shading is baked into the colours, so white parts stay white in daylight (world light still darkens at night)
        if (CorralZoneRenderer.windsAgainst(x0, y0, z0, x1, y1, z1, x3, y3, z3, nx, ny, nz)) {   // keep faces front-facing
            vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(ua, va).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(ua, vb).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(ub, vb).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(ub, va).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
            return;
        }
        vc.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(ua, va).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(ub, va).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(ub, vb).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        vc.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(ua, vb).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
    }

    /** Overload taking an atlas region instead of explicit UVs (flame tongues). */
    static void quad(PoseStack.Pose pose, VertexConsumer vc,
                     float x0, float y0, float z0, float x1, float y1, float z1,
                     float x2, float y2, float z2, float x3, float y3, float z3,
                     int region, float r, float g, float b, float a, float nx, float ny, float nz, int light) {
        float ua = u0(region), va = v0(region);
        float sh = CorralZoneRenderer.shadeFor(nx, ny, nz);
        quad(pose, vc, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, ua, va + RH, ua + RW, va, r * sh, g * sh, b * sh, a, nx, ny, nz, light);
    }
}
