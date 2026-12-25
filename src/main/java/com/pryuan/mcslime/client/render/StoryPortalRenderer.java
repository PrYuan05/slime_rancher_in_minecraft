package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.block.PortalRingBlock;
import com.pryuan.mcslime.block.StoryPortalBlock;
import com.pryuan.mcslime.block.StoryPortalBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 島際傳送門（story_portal）的光柱：SR2 傳送器連線後從中央射出的光。只在啟動（active）時畫，而且只畫在 3×3 傳送台的
 * 中央那格或單獨一格上（{@link StoryPortalBlock.Part#beam()}），九格不會各冒一根。
 * 3×3 的是又寬又亮的彩虹光柱（見 bigBeam）；單格的是細的青色光柱＋亮芯，加兩圈往上飄的光環。
 */
public class StoryPortalRenderer implements BlockEntityRenderer<StoryPortalBlockEntity, StoryPortalRenderer.RenderState> {
    private static final float BEAM_HEIGHT = 18.0F;
    /** A woken 3 x 3 portal's shaft: tall and faint, seen from far off over the land (SR2's portal beacons). */
    private static final float TALL_HEIGHT = 96.0F;
    /** SR2's shaft over a portal with its great ring: 2.9 blocks in radius, 41 high. */
    private static final float RING_BEAM_R = 2.9F;
    private static final float R = 0.37F, G = 0.89F, B = 0.88F;

    public StoryPortalRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public boolean show;
        public boolean big;
        public float time;
        /** 0..1: how far the beam has grown since the pad rose out of its dais (1 for a pad that was always up). */
        public float grow = 1.0F;
        /** The great ring round the pad (PortalRingBlock): 1, 0.75 the small one, 0 none. Its shaft is as wide as SR2's. */
        public float ring;
    }

    /** Ticks for the beam to climb out of a newly risen pad to full height. */
    static final float GROW_TICKS = 30.0F;

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(StoryPortalBlockEntity be) {
        var p = be.getBlockPos();
        return new AABB(p.getX() - 4, p.getY(), p.getZ() - 4, p.getX() + 5, p.getY() + TALL_HEIGHT + 2, p.getZ() + 5);
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public void extractRenderState(StoryPortalBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        var bs = be.getBlockState();
        StoryPortalBlock.Part part = bs.hasProperty(StoryPortalBlock.PART) ? bs.getValue(StoryPortalBlock.PART) : StoryPortalBlock.Part.SINGLE;
        state.show = bs.hasProperty(StoryPortalBlock.ACTIVE) && bs.getValue(StoryPortalBlock.ACTIVE) && part.beam()
                && !be.noBeam();   // L6 A2: the Labyrinth gateways' pads (in the prism curtain) have no shaft
        state.big = part == StoryPortalBlock.Part.CENTER;
        Level level = be.getLevel();
        state.time = level == null ? 0 : (level.getGameTime() % 24000L) + partialTick;
        state.ring = level == null || !state.show || !state.big ? 0 : PortalRingBlock.around(level, be.getBlockPos());
        long risen = be.risenAt();
        state.grow = level == null || risen == Long.MIN_VALUE ? 1.0F
                : net.minecraft.util.Mth.clamp((level.getGameTime() - risen + partialTick) / GROW_TICKS, 0.0F, 1.0F);
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!s.show) return;
        int light = LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 15);
        int overlay = OverlayTexture.NO_OVERLAY;
        float t = s.time;
        float pulse0 = 0.85F + 0.15F * (float) Math.sin(t * 0.08);
        // a newly risen pad: the halo flares as it lights, and the beam climbs out of the pad from the bottom up
        float g = s.grow, rise = g * g * (3.0F - 2.0F * g);   // eased both ends: the beam visibly climbs
        float pulse = g < 1.0F ? pulse0 * Math.min(1.0F, 0.25F + g * 3.0F) * (1.0F + 0.6F * (1.0F - g)) : pulse0;
        poseStack.pushPose();
        poseStack.translate(0.5, 1.0, 0.5);
        if (g < 1.0F) poseStack.scale(1.0F, Math.max(0.02F, rise), 1.0F);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE), (pose, vc) -> {
            if (s.big) {
                bigBeam(pose, vc, t, pulse, s.ring, light, overlay);
            } else {
                beam(pose, vc, 0.02F, BEAM_HEIGHT * 0.6F, 0.21F, R, G, B, 0.26F * pulse, light, overlay);
                beam(pose, vc, 0.02F, BEAM_HEIGHT * 0.5F, 0.08F, 0.8F, 1.0F, 1.0F, 0.62F * pulse, light, overlay);
                for (int i = 0; i < 2; i++) {
                    float ph = (t * 0.015F + i * 0.5F) % 1.0F;
                    ring(pose, vc, 0.05F + ph * 1.5F, (1.15F - 0.5F * ph) * 0.5F, 0.035F, R, G, B, 0.55F * (1.0F - ph), light, overlay);
                }
            }
        });
        poseStack.popPose();
    }

    /**
     * 3×3 傳送台的大光柱（使用者 2026-12-09：「大傳送台的光柱再大一點，像是圖片」，SR2 的傳送門光柱）：
     * 幾乎和主機一樣寬的圓柱光幕，沿圓周流動的彩虹色（青→綠→黃→粉→紫），中間白青色亮芯，
     * 十幾條往上竄、會閃的細亮紋，台面一圈彩虹光暈，再加兩圈往上飄的彩色光環。
     * 外面有大石環的（{@code ring} > 0）照 SR2 的光柱：半徑 2.9、高 41 格，光暈浮在石環的白圈上面。
     */
    private static void bigBeam(PoseStack.Pose pose, VertexConsumer vc, float t, float pulse, float ring, int light, int overlay) {
        float flow = t * 0.004F;
        float wide = ring > 0 ? RING_BEAM_R * ring / 1.30F : 1, tall = ring > 0 ? 41.0F / 9.5F : 1, lift = ring > 0 ? 0.33F * ring : 0;
        cylinder(pose, vc, 0.0F, 9.5F * tall, 1.30F * wide, flow, 0.30F * pulse, light, overlay);
        cylinder(pose, vc, 0.0F, ring > 0 ? 24.0F : 12.0F, 0.95F * wide, flow + 0.35F, 0.22F * pulse, light, overlay);
        cylinder(pose, vc, 0.0F, ring > 0 ? 18.0F : 14.0F, 0.50F * wide, -1.0F, 0.50F * pulse, light, overlay);   // 白青色亮芯
        beam(pose, vc, 0.0F, BEAM_HEIGHT, 0.20F, 0.9F, 1.0F, 1.0F, 0.55F * pulse, light, overlay);
        // the tall shaft (fading out upward), its colour slowly running through the rainbow
        float[] tc = rainbow(flow * 2.0F);
        beam(pose, vc, 0.0F, TALL_HEIGHT, 0.42F, lerp(tc[0], 1, 0.3F), lerp(tc[1], 1, 0.3F), lerp(tc[2], 1, 0.3F), 0.30F * pulse, light, overlay);
        beam(pose, vc, 0.0F, TALL_HEIGHT * 0.8F, 0.14F, 0.95F, 1.0F, 1.0F, 0.45F * pulse, light, overlay);
        // 往上竄的細亮紋：每條自己的角度、半徑、高度，繞軸慢轉，亮度閃爍
        for (int i = 0; i < 14; i++) {
            float seed = i * 2.399F;                                   // 黃金角
            float ang = seed + t * 0.012F * (i % 2 == 0 ? 1 : -1);
            float rad = (0.35F + 0.85F * ((i * 0.618F) % 1.0F)) * wide;
            float h = 5.0F + 6.0F * ((i * 0.377F) % 1.0F);
            float a = 0.45F + 0.4F * (float) Math.sin(t * 0.21F + i * 1.7F);
            float[] c = rainbow(flow + i * 0.07F);
            streak(pose, vc, ang, rad, 0.0F, h, 0.06F, lerp(c[0], 1, 0.5F), lerp(c[1], 1, 0.5F), lerp(c[2], 1, 0.5F),
                    Math.max(0.0F, a) * pulse, light, overlay);
        }
        // 台面彩虹光暈
        for (int k = 0; k < 6; k++) {
            float[] c = rainbow(k / 6.0F + flow);
            ring(pose, vc, lift + 0.03F + k * 0.002F, 1.30F * wide + k * 0.09F, 0.09F, c[0], c[1], c[2], 0.32F * pulse, light, overlay);
        }
        // 往上飄的彩色光環
        for (int i = 0; i < 2; i++) {
            float ph = (t * 0.012F + i * 0.5F) % 1.0F;
            float[] c = rainbow(ph + flow);
            ring(pose, vc, lift + 0.05F + ph * 4.0F, (1.45F - 0.4F * ph) * wide, 0.08F, c[0], c[1], c[2], 0.6F * (1.0F - ph), light, overlay);
        }
    }

    /** 青→綠→黃→粉→紫→青 循環。 */
    private static float[] rainbow(float u) {
        float[][] stops = {{0.37F, 0.89F, 0.88F}, {0.45F, 0.95F, 0.55F}, {0.98F, 0.93F, 0.55F}, {0.98F, 0.55F, 0.80F},
                {0.68F, 0.55F, 0.98F}};
        u = u - (float) Math.floor(u);
        float x = u * stops.length;
        int i = (int) x % stops.length, j = (i + 1) % stops.length;
        float f = x - (int) x;
        return new float[]{lerp(stops[i][0], stops[j][0], f), lerp(stops[i][1], stops[j][1], f), lerp(stops[i][2], stops[j][2], f)};
    }

    private static float lerp(float a, float b, float f) {
        return a + (b - a) * f;
    }

    /** 圓柱光幕（24 段，雙面），每段顏色取彩虹的一點（hue < 0 時是白青色），由下往上淡出。 */
    private static void cylinder(PoseStack.Pose pose, VertexConsumer vc, float y0, float h, float rad, float hue, float a, int light, int overlay) {
        int seg = 24;
        float y1 = y0 + h;
        for (int k = 0; k < seg; k++) {
            double a0 = k * Math.PI * 2 / seg, a1 = (k + 1) * Math.PI * 2 / seg;
            float x0 = (float) Math.cos(a0) * rad, z0 = (float) Math.sin(a0) * rad;
            float x1 = (float) Math.cos(a1) * rad, z1 = (float) Math.sin(a1) * rad;
            float[] c = hue < 0 ? new float[]{0.85F, 1.0F, 1.0F} : rainbow(hue + k / (float) seg);
            vertex(pose, vc, x0, y0, z0, c[0], c[1], c[2], a, light, overlay);
            vertex(pose, vc, x1, y0, z1, c[0], c[1], c[2], a, light, overlay);
            vertex(pose, vc, x1, y1, z1, c[0], c[1], c[2], 0, light, overlay);
            vertex(pose, vc, x0, y1, z0, c[0], c[1], c[2], 0, light, overlay);
            vertex(pose, vc, x0, y1, z0, c[0], c[1], c[2], 0, light, overlay);
            vertex(pose, vc, x1, y1, z1, c[0], c[1], c[2], 0, light, overlay);
            vertex(pose, vc, x1, y0, z1, c[0], c[1], c[2], a, light, overlay);
            vertex(pose, vc, x0, y0, z0, c[0], c[1], c[2], a, light, overlay);
        }
    }

    /** 一條細亮紋：在 (ang, rad) 的位置立一片朝外的細長面，由下往上淡出。 */
    private static void streak(PoseStack.Pose pose, VertexConsumer vc, float ang, float rad, float y0, float h, float w,
                               float r, float g, float b, float a, int light, int overlay) {
        float cx = (float) Math.cos(ang) * rad, cz = (float) Math.sin(ang) * rad;
        float tx = -(float) Math.sin(ang) * w, tz = (float) Math.cos(ang) * w;   // 切線方向
        float y1 = y0 + h;
        vertex(pose, vc, cx - tx, y0, cz - tz, r, g, b, a, light, overlay);
        vertex(pose, vc, cx + tx, y0, cz + tz, r, g, b, a, light, overlay);
        vertex(pose, vc, cx + tx, y1, cz + tz, r, g, b, 0, light, overlay);
        vertex(pose, vc, cx - tx, y1, cz - tz, r, g, b, 0, light, overlay);
        vertex(pose, vc, cx - tx, y1, cz - tz, r, g, b, 0, light, overlay);
        vertex(pose, vc, cx + tx, y1, cz + tz, r, g, b, 0, light, overlay);
        vertex(pose, vc, cx + tx, y0, cz + tz, r, g, b, a, light, overlay);
        vertex(pose, vc, cx - tx, y0, cz - tz, r, g, b, a, light, overlay);
    }

    private static void ring(PoseStack.Pose pose, VertexConsumer vc, float y, float rad, float thick, float r, float g, float b, float a, int light, int overlay) {
        int seg = 20;
        for (int k = 0; k < seg; k++) {
            double a0 = k * Math.PI * 2 / seg, a1 = (k + 1) * Math.PI * 2 / seg;
            float x0 = (float) Math.cos(a0), z0 = (float) Math.sin(a0), x1 = (float) Math.cos(a1), z1 = (float) Math.sin(a1);
            quad2(pose, vc, x0 * rad, y, z0 * rad, x1 * rad, y, z1 * rad, x1 * (rad + thick), y, z1 * (rad + thick), x0 * (rad + thick), y, z0 * (rad + thick),
                    r, g, b, a, light, overlay);
        }
    }

    /** Four faces of a square column whose alpha fades from {@code a} at the bottom to 0 at the top (both windings). */
    private static void beam(PoseStack.Pose pose, VertexConsumer vc, float y0, float h, float w, float r, float g, float b, float a, int light, int overlay) {
        float y1 = y0 + h;
        float[][] c = {{-w, -w}, {w, -w}, {w, w}, {-w, w}};
        for (int k = 0; k < 4; k++) {
            float[] p = c[k], q = c[(k + 1) % 4];
            vertex(pose, vc, p[0], y0, p[1], r, g, b, a, light, overlay);
            vertex(pose, vc, q[0], y0, q[1], r, g, b, a, light, overlay);
            vertex(pose, vc, q[0], y1, q[1], r, g, b, 0, light, overlay);
            vertex(pose, vc, p[0], y1, p[1], r, g, b, 0, light, overlay);
            vertex(pose, vc, p[0], y1, p[1], r, g, b, 0, light, overlay);
            vertex(pose, vc, q[0], y1, q[1], r, g, b, 0, light, overlay);
            vertex(pose, vc, q[0], y0, q[1], r, g, b, a, light, overlay);
            vertex(pose, vc, p[0], y0, p[1], r, g, b, a, light, overlay);
        }
    }

    private static void quad2(PoseStack.Pose pose, VertexConsumer vc,
                              float x0, float y0, float z0, float x1, float y1, float z1,
                              float x2, float y2, float z2, float x3, float y3, float z3,
                              float r, float g, float b, float a, int light, int overlay) {
        vertex(pose, vc, x0, y0, z0, r, g, b, a, light, overlay);
        vertex(pose, vc, x1, y1, z1, r, g, b, a, light, overlay);
        vertex(pose, vc, x2, y2, z2, r, g, b, a, light, overlay);
        vertex(pose, vc, x3, y3, z3, r, g, b, a, light, overlay);
        vertex(pose, vc, x3, y3, z3, r, g, b, a, light, overlay);
        vertex(pose, vc, x2, y2, z2, r, g, b, a, light, overlay);
        vertex(pose, vc, x1, y1, z1, r, g, b, a, light, overlay);
        vertex(pose, vc, x0, y0, z0, r, g, b, a, light, overlay);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float r, float g, float b, float a, int light, int overlay) {
        vc.addVertex(pose, x, y, z).setColor(r, g, b, a).setUv(0.5F, 0.5F).setOverlay(overlay).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
