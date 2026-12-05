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
 * a white cap ring with a blue band and a dark dome on top. All parts sample incinerator_atlas.png:
 * row 0 = white metal / blue metal / striped core / dome, row 1 = flame / ember floor / curb / warning plate.
 */
public class IncineratorRenderer implements BlockEntityRenderer<IncineratorBlockEntity, IncineratorRenderer.RenderState> {
    public static final Identifier ATLAS = McSlimeMod.id("textures/block/incinerator_atlas.png");
    public static final int WHITE = 0, BLUE = 1, CORE = 2, DOME = 3, FLAME = 4, EMBER = 5, CURB = 6, PLATE = 7;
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
            leg(pose, vc, c, s, 0.08F, 0.40F, 0.74F, 0.58F, 0.17F, 0.16F, 0.08F, 0.38F, BLUE, light);
            leg(pose, vc, c, s, 0.40F, 0.58F, 0.62F, 0.36F, 0.16F, 0.12F, 0.38F, 1.02F, WHITE, light);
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

    /** UV inset per edge (0.1 texel on the 64 px ranch atlas). */
    private static final float UV_INSET = 0.0016F;

    private static boolean onGrid(float v, float step) {
        float r = v / step;
        return Math.abs(r - Math.round(r)) < 1e-4F;
    }

    // ------------------------------------------------------------------ primitives
    private static float u0(int region) { return (region % 4) * 0.25F; }
    private static float v0(int region) { return (region / 4) * 0.5F; }

    static void cylinder(PoseStack.Pose pose, VertexConsumer vc, float cy, float y0, float rBottom, float rTop, float h,
                         int region, float r, float g, float b, int light, boolean shadeStripes) {
        cylinderAt(pose, vc, 0, 0, y0, rBottom, rTop, h, region, r, g, b, light, shadeStripes);
    }

    static void cylinderAt(PoseStack.Pose pose, VertexConsumer vc, float ox, float oz, float y0, float rBottom, float rTop, float h,
                           int region, float r, float g, float b, int light, boolean shadeStripes) {
        float y1 = y0 + h;
        float ua = u0(region), va = v0(region);
        for (int i = 0; i < SIDES; i++) {
            double a0 = 2 * Math.PI * i / SIDES, a1 = 2 * Math.PI * (i + 1) / SIDES;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float nx = (float) Math.cos((a0 + a1) / 2), nz = (float) Math.sin((a0 + a1) / 2);
            // simple baked side light so the round shape reads even when self-lit
            float shade = 0.90F + 0.10F * (0.5F + 0.5F * (nx * 0.6F - nz * 0.8F));
            if (shadeStripes) {
                // wrap the texture once around the core (1/12 per face, half its height) so the stripes stay diagonal
                float uA = ua + 0.25F * i / SIDES, uB = ua + 0.25F * (i + 1) / SIDES;
                quad(pose, vc, ox + c0 * rBottom, y0, oz + s0 * rBottom, ox + c1 * rBottom, y0, oz + s1 * rBottom,
                        ox + c1 * rTop, y1, oz + s1 * rTop, ox + c0 * rTop, y1, oz + s0 * rTop,
                        uA, va + 0.25F, uB, va, r * shade, g * shade, b * shade, 1.0F, nx, 0, nz, light);
                continue;
            }
            quad(pose, vc, ox + c0 * rBottom, y0, oz + s0 * rBottom, ox + c1 * rBottom, y0, oz + s1 * rBottom,
                    ox + c1 * rTop, y1, oz + s1 * rTop, ox + c0 * rTop, y1, oz + s0 * rTop,
                    ua, va + 0.5F, ua + 0.25F, va, r * shade, g * shade, b * shade, 1.0F, nx, 0, nz, light);
        }
    }

    private static void cylinder4(PoseStack.Pose pose, VertexConsumer vc, float y0, float rad, float h,
                                  float r, float g, float b, float a) {
        float y1 = y0 + h;
        for (int i = 0; i < SIDES; i++) {
            double a0 = 2 * Math.PI * i / SIDES, a1 = 2 * Math.PI * (i + 1) / SIDES;
            float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
            float nx = (float) Math.cos((a0 + a1) / 2), nz = (float) Math.sin((a0 + a1) / 2);
            quad(pose, vc, c1 * rad, y0, s1 * rad, c0 * rad, y0, s0 * rad, c0 * rad, y1, s0 * rad, c1 * rad, y1, s1 * rad,
                    FLAME, r, g, b, a, nx, 0, nz, FULL_BRIGHT);
        }
    }

    static void disc(PoseStack.Pose pose, VertexConsumer vc, float y, float rad, boolean up, int region, float tint, int light) {
        // sample only the plain upper part of the region (rows 1..6): the seam line in the middle would show as spokes
        float ua = u0(region) + 0.03F, va = v0(region) + 0.03F;
        for (int i = 0; i < SIDES; i++) {
            double a0 = 2 * Math.PI * i / SIDES, a1 = 2 * Math.PI * (i + 1) / SIDES;
            float x0 = (float) Math.cos(a0) * rad, z0 = (float) Math.sin(a0) * rad;
            float x1 = (float) Math.cos(a1) * rad, z1 = (float) Math.sin(a1) * rad;
            if (up) quad(pose, vc, 0, y, 0, x1, y, z1, x0, y, z0, 0, y, 0, ua, va, ua + 0.18F, va + 0.17F, tint, tint, tint, 1, 0, 1, 0, light);
            else quad(pose, vc, 0, y, 0, x0, y, z0, x1, y, z1, 0, y, 0, ua, va, ua + 0.18F, va + 0.17F, tint, tint, tint, 1, 0, -1, 0, light);
        }
    }

    private static void dome(PoseStack.Pose pose, VertexConsumer vc, float y, float rad, int light) {
        domeAt(pose, vc, 0, 0, y, rad, DOME, light);
    }

    static void domeAt(PoseStack.Pose pose, VertexConsumer vc, float ox, float oz, float y, float rad, int region, int light) {
        int rings = 4;
        float ua = u0(region), va = v0(region);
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
                quad(pose, vc, ox + c0 * r0, h0, oz + s0 * r0, ox + c1 * r0, h0, oz + s1 * r0, ox + c1 * r1, h1, oz + s1 * r1, ox + c0 * r1, h1, oz + s0 * r1,
                        ua, va + 0.5F - j * 0.12F, ua + 0.25F, va + 0.5F - (j + 1) * 0.12F, shade, shade, shade, 1, nx, ny, nz, light);
            }
        }
    }

    /**
     * One leg segment along direction (c, s): from radius rIn0..rOut0 at y0 to rIn1..rOut1 at y1 with half widths w0 / w1.
     * (outer edge leans in as it rises, so the legs curve up into the collar like the SR2 fins)
     */
    private static void leg(PoseStack.Pose pose, VertexConsumer vc, float c, float s,
                            float rIn0, float rIn1, float rOut0, float rOut1, float w0, float w1, float y0, float y1,
                            int region, int light) {
        float tx = -s, tz = c;
        float[][] b = {
                {c * rIn0 - tx * w0, y0, s * rIn0 - tz * w0}, {c * rIn0 + tx * w0, y0, s * rIn0 + tz * w0},
                {c * rOut0 + tx * w0, y0, s * rOut0 + tz * w0}, {c * rOut0 - tx * w0, y0, s * rOut0 - tz * w0}};
        float[][] u = {
                {c * rIn1 - tx * w1, y1, s * rIn1 - tz * w1}, {c * rIn1 + tx * w1, y1, s * rIn1 + tz * w1},
                {c * rOut1 + tx * w1, y1, s * rOut1 + tz * w1}, {c * rOut1 - tx * w1, y1, s * rOut1 - tz * w1}};
        float ua = u0(region), va = v0(region);
        // outer face (brightest), two side faces, top
        face(pose, vc, b[3], b[2], u[2], u[3], ua, va, 1.0F, c, 0.3F, s, light);
        face(pose, vc, b[2], b[1], u[1], u[2], ua, va, 0.92F, tx, 0, tz, light);
        face(pose, vc, b[0], b[3], u[3], u[0], ua, va, 0.92F, -tx, 0, -tz, light);
        face(pose, vc, u[0], u[3], u[2], u[1], ua, va, 0.95F, 0, 1, 0, light);
        face(pose, vc, b[1], b[0], u[0], u[1], ua, va, 0.85F, -c, 0, -s, light);
    }

    private static void face(PoseStack.Pose pose, VertexConsumer vc, float[] p0, float[] p1, float[] p2, float[] p3,
                             float ua, float va, float shade, float nx, float ny, float nz, int light) {
        quad(pose, vc, p0[0], p0[1], p0[2], p1[0], p1[1], p1[2], p2[0], p2[1], p2[2], p3[0], p3[1], p3[2],
                ua, va + 0.5F, ua + 0.25F, va, shade, shade, shade, 1, nx, ny, nz, light);
    }

    static void box(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1,
                    int region, float tint, int light) {
        float ua = u0(region), va = v0(region), ub = ua + 0.25F, vb = va + 0.5F;
        quad(pose, vc, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, ua, va, ub, vb, tint, tint, tint, 1, 0, 1, 0, light);
        float sd = tint * 0.92F;
        quad(pose, vc, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, ua, vb, ub, va + 0.45F, sd, sd, sd, 1, 0, 0, -1, light);
        quad(pose, vc, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, ua, vb, ub, va + 0.45F, sd, sd, sd, 1, 0, 0, 1, light);
        quad(pose, vc, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, ua, vb, ub, va + 0.45F, sd, sd, sd, 1, -1, 0, 0, light);
        quad(pose, vc, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, ua, vb, ub, va + 0.45F, sd, sd, sd, 1, 1, 0, 0, light);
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
        if (onGrid(ua, 0.25F)) ua += iu;
        if (onGrid(ub, 0.25F)) ub -= iu;
        if (onGrid(va, 0.5F)) va += iv;
        if (onGrid(vb, 0.5F)) vb -= iv;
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
        quad(pose, vc, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, ua, va + 0.5F, ua + 0.25F, va, r * sh, g * sh, b * sh, a, nx, ny, nz, light);
    }
}
