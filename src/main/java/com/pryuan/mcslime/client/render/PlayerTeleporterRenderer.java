package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.HomePortalBlockEntity;
import com.pryuan.mcslime.block.TeleporterBlock;
import com.pryuan.mcslime.block.TeleporterBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * SR2-style player-crafted portal renderer shared by {@link TeleporterBlockEntity} (8 color channels)
 * and {@link HomePortalBlockEntity} (cyan-emerald home portal):
 * <ul>
 *     <li>Continuous spinning metallic ring resting on the portal base with glowing colored clasps and core disc.</li>
 *     <li>Large circular translucent warped teleport sphere above the pad with real-time wave distortion,
 *         Fresnel rim glow, rising vertical energy wisps, and twinkling star/plus motes tinted to the crafted color.</li>
 * </ul>
 */
public class PlayerTeleporterRenderer<T extends BlockEntity>
        implements BlockEntityRenderer<T, PlayerTeleporterRenderer.RenderState> {

    /**
     * Per-channel RGB palettes: {primaryR, primaryG, primaryB, rimR, rimG, rimB, accentR, accentG, accentB}.
     * Indices 0..7 match {@link TeleporterBlock#CHANNEL_NAMES}: Pink, Blue, Amber, Grey, Violet, Red, Gold, Green.
     * Index 8 is the Home Portal's violet (matching its pad since 2026-12-19; it was cyan-emerald).
     */
    private static final float[][] PALETTES = {
            {1.00F, 0.58F, 0.84F, 1.00F, 0.88F, 0.96F, 1.00F, 0.48F, 0.78F}, // 0: Pink
            {0.42F, 0.80F, 1.00F, 0.82F, 0.96F, 1.00F, 0.34F, 0.70F, 1.00F}, // 1: Blue
            {1.00F, 0.74F, 0.38F, 1.00F, 0.93F, 0.76F, 1.00F, 0.64F, 0.28F}, // 2: Amber
            {0.82F, 0.87F, 0.94F, 0.96F, 0.99F, 1.00F, 0.72F, 0.78F, 0.86F}, // 3: Grey
            {0.80F, 0.56F, 1.00F, 0.94F, 0.86F, 1.00F, 0.70F, 0.46F, 1.00F}, // 4: Violet
            {1.00F, 0.48F, 0.54F, 1.00F, 0.84F, 0.86F, 1.00F, 0.38F, 0.44F}, // 5: Red
            {1.00F, 0.90F, 0.44F, 1.00F, 0.98F, 0.82F, 1.00F, 0.82F, 0.32F}, // 6: Gold
            {0.34F, 0.96F, 0.78F, 0.78F, 1.00F, 0.94F, 0.28F, 0.92F, 0.88F}, // 7: Green
            {0.75F, 0.56F, 0.96F, 0.85F, 0.65F, 0.96F, 0.57F, 0.42F, 0.86F}, // 8: Home Portal (violet, its pad's colours; user 2026-12-19)
            {0.78F, 0.66F, 1.00F, 0.96F, 0.90F, 1.00F, 0.50F, 0.94F, 0.96F}, // 9: Grey Labyrinth Portal (lilac, cyan clasps)
    };

    private static final int LAT_SEGS = 16;
    private static final int LON_SEGS = 24;
    private static final int RING_SEGS = 24;

    private final float baseY;
    private final boolean isHomePortal;
    /** A fixed palette index for gadgets other than the teleporter and home portal, or -1. */
    private int fixedIndex = -1;
    /** Widens the spinning ring (x and z only) for a bigger pad; 1 for the teleporter and home portal. */
    private float ringScale = 1.0F;

    public PlayerTeleporterRenderer(BlockEntityRendererProvider.Context ctx, float baseY, boolean isHomePortal) {
        this.baseY = baseY;
        this.isHomePortal = isHomePortal;
    }

    public static PlayerTeleporterRenderer<TeleporterBlockEntity> forTeleporter(BlockEntityRendererProvider.Context ctx) {
        return new PlayerTeleporterRenderer<>(ctx, 0.50F, false);
    }

    public static PlayerTeleporterRenderer<HomePortalBlockEntity> forHomePortal(BlockEntityRendererProvider.Context ctx) {
        return new PlayerTeleporterRenderer<>(ctx, 0.50F, true);   // the teleporter's half-height pad (user 2026-12-19)
    }

    /** 光影 session: SR2's Grey Labyrinth Portal, palette 9, its ring widened over the 3-block telepad (dome 5 px). */
    public static PlayerTeleporterRenderer<com.pryuan.mcslime.block.GreyLabyrinthPortalBlockEntity> forGreyLabyrinthPortal(
            BlockEntityRendererProvider.Context ctx) {
        PlayerTeleporterRenderer<com.pryuan.mcslime.block.GreyLabyrinthPortalBlockEntity> r = new PlayerTeleporterRenderer<>(ctx, 0.32F, false);
        r.fixedIndex = 9;
        r.ringScale = 1.6F;
        return r;
    }

    public static class RenderState extends BlockEntityRenderState {
        public float time;
        /** A teleporter with a partner on its channel (home and labyrinth portals always count as linked). */
        public boolean linked = true;
        public int colorIndex;
        public float baseY;
        public float ringScale = 1.0F;
        /** Unit vector from sphere center toward camera (for Fresnel rim glow). */
        public float viewX = 0.0F, viewY = 0.0F, viewZ = 1.0F;
        /** Camera position relative to the (un-bobbed) sphere centre, for per-quad front-face culling. */
        public float camX = 0.0F, camY = 0.0F, camZ = 8.0F;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(T be) {
        var p = be.getBlockPos();
        return new AABB(p.getX() - 1.5, p.getY(), p.getZ() - 1.5,
                p.getX() + 2.5, p.getY() + baseY + 2.6, p.getZ() + 2.5);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public void extractRenderState(T be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        Level level = be.getLevel();
        state.time = level == null ? 0.0F : (level.getGameTime() % 24000L) + partialTick;
        state.baseY = this.baseY;
        var bsLink = be.getBlockState();
        state.linked = !bsLink.hasProperty(TeleporterBlock.LINKED) || bsLink.getValue(TeleporterBlock.LINKED);
        state.ringScale = this.ringScale;
        if (fixedIndex >= 0) {
            state.colorIndex = fixedIndex;
        } else if (isHomePortal) {
            state.colorIndex = 8;
        } else {
            var bs = be.getBlockState();
            int ch = bs.hasProperty(TeleporterBlock.CHANNEL) ? bs.getValue(TeleporterBlock.CHANNEL) : 0;
            state.colorIndex = Mth.clamp(ch, 0, 7);
        }
        var p = be.getBlockPos();
        double cx = p.getX() + 0.5;
        double cy = p.getY() + baseY + 1.08;
        double cz = p.getZ() + 0.5;
        double dx = cameraPos.x - cx;
        double dy = cameraPos.y - cy;
        double dz = cameraPos.z - cz;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        state.camX = (float) dx;
        state.camY = (float) dy;
        state.camZ = (float) dz;
        if (len > 1.0E-4) {
            state.viewX = (float) (dx / len);
            state.viewY = (float) (dy / len);
            state.viewZ = (float) (dz / len);
        } else {
            state.viewX = 0.0F;
            state.viewY = 0.0F;
            state.viewZ = 1.0F;
        }
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int fullBright = LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 15);
        int overlay = OverlayTexture.NO_OVERLAY;
        float[] pal = PALETTES[s.colorIndex];
        float pr = pal[0], pg = pal[1], pb = pal[2];
        float rr = pal[3], rg = pal[4], rb = pal[5];
        float t = s.time;

        // 1. Continuously spinning ring resting on the base: slow while the teleporter has no partner, quick once linked.
        // Drawn opaque (entityCutout): as a translucent mesh its parts were re-sorted every frame while it spun and
        // swapped in front of each other (playtest 2026-12-19: 「下方圓形會一直轉的會閃」).
        poseStack.pushPose();
        poseStack.translate(0.5, s.baseY + 0.035, 0.5);
        poseStack.rotateDegrees(Axis.YP, t * (s.linked ? 2.6F : 0.7F));
        if (s.ringScale != 1.0F) poseStack.scale(s.ringScale, 1.0F, s.ringScale);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE), (pose, vc) -> {
            drawSpinningBaseRing(pose, vc, pr, pg, pb, rr, rg, rb, fullBright, s.lightCoords, overlay);
        });
        poseStack.popPose();

        // 2. Translucent warped giant teleport sphere + rising wisps + twinkling sparkles, only once linked
        // (user 2026-12-19: 「還沒兩個互相連接的時候沒有球體只有空轉還轉比較慢，兩個連接後才有」)
        if (!s.linked) return;
        float bob = (float) Math.sin(t * 0.065F) * 0.045F;
        poseStack.pushPose();
        poseStack.translate(0.5, s.baseY + 1.08 + bob, 0.5);
        // entityTranslucentEmissive: translucent WITHOUT depth write. The old entityTranslucent wrote depth with
        // culling off, so the per-frame back-to-front quad sort made the sphere's back half, and a second inner
        // sphere that crossed through it, pop in and out (playtest 2026-12-19: the sphere flickered).
        float camLx = s.camX, camLy = s.camY - bob, camLz = s.camZ;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(SlimeBodyMesh.WHITE), (pose, vc) -> {
            // Base glowing core disc & rising vertical energy wisps
            drawRisingWisps(pose, vc, -1.04F - bob, t, pr, pg, pb, rr, rg, rb, fullBright, overlay);
            // One warped teleport sphere, camera-facing half only, so every pixel has a single sphere layer:
            // crystal-clear center + bright wavy Fresnel rim (rim alpha raised to match the old four stacked layers)
            drawWarpedSphere(pose, vc, 0.86F, 0.080F, t, 1.0F,
                    pr, pg, pb, rr, rg, rb, 0.050F, 0.85F,
                    s.viewX, s.viewY, s.viewZ, camLx, camLy, camLz, fullBright, overlay);
            // Twinkling star diamonds & plus motes floating inside the sphere
            drawSparkleMotes(pose, vc, t, pr, pg, pb, rr, rg, rb, s.viewX, s.viewY, s.viewZ, fullBright, overlay);
        });
        poseStack.popPose();
    }

    /**
     * Sleek metallic outer ring + 4 radial struts + 4 glowing color clasps + glowing center energy collar,
     * spinning continuously on top of the portal base.
     */
    private static void drawSpinningBaseRing(PoseStack.Pose pose, VertexConsumer vc,
                                             float pr, float pg, float pb, float rr, float rg, float rb,
                                             int fullBright, int blockLight, int overlay) {
        // Metallic slate-blue outer torus hoop (radius 0.56..0.67, height 0.0..0.065)
        drawRingTube(pose, vc, 0.56F, 0.67F, 0.00F, 0.065F, 0.36F, 0.42F, 0.50F, 1.0F, blockLight, overlay);
        // Inner luminous channel-colored accent rail just inside the metallic hoop
        // Rail stops 0.012 short of the hoop's inner wall (it used to share the r=0.56 wall with it: z-fighting)
        drawRingTube(pose, vc, 0.52F, 0.548F, 0.015F, 0.055F, pr, pg, pb, 1.0F, fullBright, overlay);
        // Central glowing energy collar
        drawRingTube(pose, vc, 0.16F, 0.25F, 0.005F, 0.05F, rr, rg, rb, 1.0F, fullBright, overlay);

        // 4 radial struts + 4 glowing colored clasps every 90° so the rotation reads unmistakably
        for (int i = 0; i < 4; i++) {
            float ang = i * (Mth.HALF_PI);
            float ca = Mth.cos(ang), sa = Mth.sin(ang);
            float tx = -sa, tz = ca;
            // Metallic strut sunk into the collar and the hoop at both ends; its top (0.045) sits below the
            // collar top (0.05) so no two faces share a plane
            drawBeamQuadBox(pose, vc, ca * 0.20F, tz * 0.0F, sa * 0.20F,
                    ca * 0.62F, sa * 0.62F, tx, tz, 0.032F, 0.01F, 0.045F,
                    0.44F, 0.50F, 0.58F, 1.0F, blockLight, overlay);
            // Glowing clasp node perched on the outer edge of the spinning ring (radius 0.62..0.72)
            drawBeamQuadBox(pose, vc, ca * 0.60F, 0.0F, sa * 0.60F,
                    ca * 0.72F, sa * 0.72F, tx, tz, 0.055F, 0.005F, 0.085F,
                    rr, rg, rb, 1.0F, fullBright, overlay);
        }
    }

    private static void drawRingTube(PoseStack.Pose pose, VertexConsumer vc,
                                     float rIn, float rOut, float y0, float y1,
                                     float r, float g, float b, float a, int light, int overlay) {
        for (int i = 0; i < RING_SEGS; i++) {
            float a0 = i * Mth.TWO_PI / RING_SEGS;
            float a1 = (i + 1) * Mth.TWO_PI / RING_SEGS;
            float c0 = Mth.cos(a0), s0 = Mth.sin(a0);
            float c1 = Mth.cos(a1), s1 = Mth.sin(a1);
            // Top face
            quad2(vc, pose, c0 * rIn, y1, s0 * rIn, c0 * rOut, y1, s0 * rOut,
                    c1 * rOut, y1, s1 * rOut, c1 * rIn, y1, s1 * rIn,
                    Math.min(1.0F, r * 1.15F), Math.min(1.0F, g * 1.15F), Math.min(1.0F, b * 1.15F), a, light, overlay);
            // Bottom face
            quad2(vc, pose, c0 * rIn, y0, s0 * rIn, c1 * rIn, y0, s1 * rIn,
                    c1 * rOut, y0, s1 * rOut, c0 * rOut, y0, s0 * rOut,
                    r * 0.72F, g * 0.72F, b * 0.72F, a, light, overlay);
            // Outer rim
            quad2(vc, pose, c0 * rOut, y0, s0 * rOut, c1 * rOut, y0, s1 * rOut,
                    c1 * rOut, y1, s1 * rOut, c0 * rOut, y1, s0 * rOut,
                    r * 0.90F, g * 0.90F, b * 0.90F, a, light, overlay);
            // Inner rim
            quad2(vc, pose, c0 * rIn, y0, s0 * rIn, c0 * rIn, y1, s0 * rIn,
                    c1 * rIn, y1, s1 * rIn, c1 * rIn, y0, s1 * rIn,
                    r * 0.85F, g * 0.85F, b * 0.85F, a, light, overlay);
        }
    }

    private static void drawBeamQuadBox(PoseStack.Pose pose, VertexConsumer vc,
                                        float x0, float unused, float z0, float x1, float z1,
                                        float tx, float tz, float hw, float y0, float y1,
                                        float r, float g, float b, float a, int light, int overlay) {
        float ax = x0 - tx * hw, az = z0 - tz * hw;
        float bx = x0 + tx * hw, bz = z0 + tz * hw;
        float cx = x1 + tx * hw, cz = z1 + tz * hw;
        float dx = x1 - tx * hw, dz = z1 - tz * hw;
        // Top
        quad2(vc, pose, ax, y1, az, bx, y1, bz, cx, y1, cz, dx, y1, dz, r, g, b, a, light, overlay);
        // Sides
        quad2(vc, pose, ax, y0, az, dx, y0, dz, dx, y1, dz, ax, y1, az, r * 0.85F, g * 0.85F, b * 0.85F, a, light, overlay);
        quad2(vc, pose, bx, y0, bz, bx, y1, bz, cx, y1, cz, cx, y0, cz, r * 0.85F, g * 0.85F, b * 0.85F, a, light, overlay);
        // Outer end cap
        quad2(vc, pose, dx, y0, dz, cx, y0, cz, cx, y1, cz, dx, y1, dz, r * 0.95F, g * 0.95F, b * 0.95F, a, light, overlay);
    }

    /**
     * Translucent 3D warped sphere: vertices ripple smoothly via multi-frequency spherical harmonics,
     * with view-dependent Fresnel alpha so the interior stays glassy/transparent while the wavy edge glows bright.
     */
    private static void drawWarpedSphere(PoseStack.Pose pose, VertexConsumer vc,
                                         float baseR, float warpAmp, float t, float dir,
                                         float pr, float pg, float pb, float rr, float rg, float rb,
                                         float centerAlpha, float rimAlpha,
                                         float vx, float vy, float vz,
                                         float camX, float camY, float camZ, int light, int overlay) {
        int rows = LAT_SEGS + 1;
        int cols = LON_SEGS + 1;
        float[] px = new float[rows * cols];
        float[] py = new float[rows * cols];
        float[] pz = new float[rows * cols];
        float[] cr = new float[rows * cols];
        float[] cg = new float[rows * cols];
        float[] cb = new float[rows * cols];
        float[] ca = new float[rows * cols];

        float t1 = t * 0.09F * dir;
        float t2 = t * 0.13F * dir;

        for (int i = 0; i <= LAT_SEGS; i++) {
            float v = (float) i / LAT_SEGS;
            float theta = v * Mth.PI;
            float st = Mth.sin(theta), ct = Mth.cos(theta);
            for (int j = 0; j <= LON_SEGS; j++) {
                float u = (float) j / LON_SEGS;
                float phi = u * Mth.TWO_PI;
                float sp = Mth.sin(phi), cp = Mth.cos(phi);

                float nx = st * cp;
                float ny = ct;
                float nz = st * sp;

                // Layered wavy plasma displacement (matching SR2's organic rippled sphere contour)
                float w1 = Mth.sin(3.0F * theta + t1) * Mth.cos(4.0F * phi - t1 * 0.85F);
                float w2 = Mth.sin(5.0F * phi + 2.0F * theta + t2) * 0.55F;
                float w3 = Mth.cos(4.0F * theta - 3.0F * phi + t2 * 0.7F) * 0.35F;
                float rad = baseR + warpAmp * (w1 + w2 + w3);

                int idx = i * cols + j;
                px[idx] = nx * rad;
                py[idx] = ny * rad;
                pz[idx] = nz * rad;

                // Sharp Fresnel rim: crystal-clear center, bright luminous wavy silhouette edge
                float ndotv = Math.abs(nx * vx + ny * vy + nz * vz);
                float rim = 1.0F - Mth.clamp(ndotv, 0.0F, 1.0F);
                float r2 = rim * rim;
                float fresnel = r2 * r2;
                float crest = Mth.clamp((w1 + w2) * 0.5F + 0.5F, 0.0F, 1.0F);
                float blend = Mth.clamp(fresnel * 0.70F + crest * 0.30F, 0.0F, 1.0F);

                cr[idx] = Mth.lerp(blend, pr, rr);
                cg[idx] = Mth.lerp(blend, pg, rg);
                cb[idx] = Mth.lerp(blend, pb, rb);
                ca[idx] = Mth.lerp(fresnel, centerAlpha, rimAlpha) * (0.80F + 0.20F * crest);
            }
        }

        for (int i = 0; i < LAT_SEGS; i++) {
            for (int j = 0; j < LON_SEGS; j++) {
                int a = i * cols + j;
                int b = (i + 1) * cols + j;
                int c = (i + 1) * cols + (j + 1);
                int d = i * cols + (j + 1);
                // Front faces only (culling is off in this pipeline): skip quads whose outward normal points away
                // from the camera, so the back half never draws over or under the front half.
                float mx = (px[a] + px[b] + px[c] + px[d]) * 0.25F;
                float my = (py[a] + py[b] + py[c] + py[d]) * 0.25F;
                float mz = (pz[a] + pz[b] + pz[c] + pz[d]) * 0.25F;
                float e1x = px[c] - px[a], e1y = py[c] - py[a], e1z = pz[c] - pz[a];
                float e2x = px[d] - px[b], e2y = py[d] - py[b], e2z = pz[d] - pz[b];
                float nX = e1y * e2z - e1z * e2y, nY = e1z * e2x - e1x * e2z, nZ = e1x * e2y - e1y * e2x;
                if (nX * mx + nY * my + nZ * mz < 0.0F) { nX = -nX; nY = -nY; nZ = -nZ; }
                if (nX * (camX - mx) + nY * (camY - my) + nZ * (camZ - mz) <= 0.0F) continue;
                vtx(vc, pose, px[d], py[d], pz[d], cr[d], cg[d], cb[d], ca[d], light, overlay);
                vtx(vc, pose, px[c], py[c], pz[c], cr[c], cg[c], cb[c], ca[c], light, overlay);
                vtx(vc, pose, px[b], py[b], pz[b], cr[b], cg[b], cb[b], ca[b], light, overlay);
                vtx(vc, pose, px[a], py[a], pz[a], cr[a], cg[a], cb[a], ca[a], light, overlay);
            }
        }
    }

    /** Faint vertical energy wisps rising from the base core up through the warped sphere. */
    private static void drawRisingWisps(PoseStack.Pose pose, VertexConsumer vc, float yBottom, float t,
                                        float pr, float pg, float pb, float rr, float rg, float rb,
                                        int light, int overlay) {
        for (int i = 0; i < 8; i++) {
            float ang = i * (Mth.TWO_PI / 8.0F) + t * 0.016F;
            float rad = 0.14F + (i % 3) * 0.14F;
            float cx = Mth.cos(ang) * rad;
            float cz = Mth.sin(ang) * rad;
            float tx = -Mth.sin(ang) * 0.032F;
            float tz = Mth.cos(ang) * 0.032F;
            float phase = (t * 0.02F + i * 0.27F) % 1.0F;
            float y0 = yBottom + phase * 0.65F;
            float y1 = y0 + 0.95F;
            float alpha = 0.34F * Mth.sin(phase * Mth.PI);
            if (alpha <= 0.02F) continue;
            // One ribbon fading at top & bottom (culling is off, so it shows from both sides)
            vtx(vc, pose, cx - tx, y0, cz - tz, pr, pg, pb, 0.0F, light, overlay);
            vtx(vc, pose, cx + tx, y0, cz + tz, pr, pg, pb, 0.0F, light, overlay);
            vtx(vc, pose, cx + tx, y1, cz + tz, rr, rg, rb, alpha, light, overlay);
            vtx(vc, pose, cx - tx, y1, cz - tz, rr, rg, rb, alpha, light, overlay);
        }
    }

    /** Floating 4-point diamond stars and '+' cross motes drifting inside the warped sphere. */
    private static void drawSparkleMotes(PoseStack.Pose pose, VertexConsumer vc, float t,
                                         float pr, float pg, float pb, float rr, float rg, float rb,
                                         float vx, float vy, float vz, int light, int overlay) {
        // Compute camera-facing billboard right & up basis vectors
        float rx = vz, ry = 0.0F, rz = -vx;
        float rlen = Mth.sqrt(rx * rx + rz * rz);
        if (rlen < 1.0E-4F) {
            rx = 1.0F;
            rz = 0.0F;
        } else {
            rx /= rlen;
            rz /= rlen;
        }
        float ux = ry * vz - rz * vy;
        float uy = rz * vx - rx * vz;
        float uz = rx * vy - ry * vx;

        for (int i = 0; i < 14; i++) {
            float seed = i * 2.39996F;
            float orbit = seed + t * 0.018F * (i % 2 == 0 ? 1.0F : -1.0F);
            float rad = 0.20F + 0.44F * ((i * 0.618F) % 1.0F);
            float mx = Mth.cos(orbit) * rad;
            float mz = Mth.sin(orbit) * rad;
            float my = ((i * 0.377F + t * 0.011F) % 1.0F - 0.5F) * 1.10F;
            float twinkle = 0.45F + 0.55F * Mth.sin(t * 0.17F + i * 1.9F);
            float sz = (0.045F + 0.045F * ((i * 0.41F) % 1.0F)) * (0.75F + 0.25F * twinkle);
            float r = i % 3 == 0 ? 1.0F : (i % 3 == 1 ? rr : pr);
            float g = i % 3 == 0 ? 1.0F : (i % 3 == 1 ? rg : pg);
            float b = i % 3 == 0 ? 1.0F : (i % 3 == 1 ? rb : pb);
            float a = 0.85F * twinkle;

            if (i % 3 == 2) {
                // Crisp '+' cross mote
                float thick = sz * 0.30F;
                billboardRect(vc, pose, mx, my, mz, rx, ry, rz, ux, uy, uz, sz, thick, r, g, b, a, light, overlay);
                billboardRect(vc, pose, mx, my, mz, rx, ry, rz, ux, uy, uz, thick, sz, r, g, b, a, light, overlay);
            } else {
                // Glowing 4-point diamond star
                float x0 = mx - rx * sz, y0 = my - ry * sz, z0 = mz - rz * sz;
                float x1 = mx + ux * sz, y1 = my + uy * sz, z1 = mz + uz * sz;
                float x2 = mx + rx * sz, y2 = my + ry * sz, z2 = mz + rz * sz;
                float x3 = mx - ux * sz, y3 = my - uy * sz, z3 = mz - uz * sz;
                quad2(vc, pose, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, a, light, overlay);
            }
        }
    }

    private static void billboardRect(VertexConsumer vc, PoseStack.Pose pose,
                                      float cx, float cy, float cz,
                                      float rx, float ry, float rz, float ux, float uy, float uz,
                                      float hw, float hh, float r, float g, float b, float a, int light, int overlay) {
        float x0 = cx - rx * hw - ux * hh, y0 = cy - ry * hw - uy * hh, z0 = cz - rz * hw - uz * hh;
        float x1 = cx + rx * hw - ux * hh, y1 = cy + ry * hw - uy * hh, z1 = cz + rz * hw - uz * hh;
        float x2 = cx + rx * hw + ux * hh, y2 = cy + ry * hw + uy * hh, z2 = cz + rz * hw + uz * hh;
        float x3 = cx - rx * hw + ux * hh, y3 = cy - ry * hw + uy * hh, z3 = cz - rz * hw + uz * hh;
        quad2(vc, pose, x0, y0, z0, x1, y1, z1, x2, y2, z2, x3, y3, z3, r, g, b, a, light, overlay);
    }

    private static void quad2(VertexConsumer vc, PoseStack.Pose pose,
                              float x0, float y0, float z0, float x1, float y1, float z1,
                              float x2, float y2, float z2, float x3, float y3, float z3,
                              float r, float g, float b, float a, int light, int overlay) {
        vtx(vc, pose, x0, y0, z0, r, g, b, a, light, overlay);
        vtx(vc, pose, x1, y1, z1, r, g, b, a, light, overlay);
        vtx(vc, pose, x2, y2, z2, r, g, b, a, light, overlay);
        vtx(vc, pose, x3, y3, z3, r, g, b, a, light, overlay);
        // No reversed copy: entity translucent pipelines draw both sides, so a second winding was a coplanar duplicate.
    }

    private static void vtx(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z,
                            float r, float g, float b, float a, int light, int overlay) {
        vc.addVertex(pose, x, y, z)
                .setColor(r, g, b, a)
                .setUv(0.5F, 0.5F)
                .setOverlay(overlay)
                .setLight(light)
                .setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
