package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.block.AuroraBridgeBlock;
import com.pryuan.mcslime.block.GuideBeaconBlockEntity;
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
 * 嚮導晶標：浮空旋轉的全息八面體晶體（外層半透明、內核明亮），往上 40 格的柔光柱（顏色＝下一個目標的區域），
 * 以及繞著晶體、指向目標方位的浮空箭頭。夜晚更亮，白天淡一些。全部畫在世界裡，不碰 HUD／UI。
 */
public class GuideBeaconRenderer implements BlockEntityRenderer<GuideBeaconBlockEntity, GuideBeaconRenderer.RenderState> {
    private static final float BEAM_HEIGHT = 40.0F;

    public GuideBeaconRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public float r = 1, g = 1, b = 1;
        public float time;
        public float bright = 1;
        public boolean hasTarget;
        public float targetYaw;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(GuideBeaconBlockEntity be) {
        var p = be.getBlockPos();
        return new AABB(p.getX() - 3, p.getY(), p.getZ() - 3, p.getX() + 4, p.getY() + BEAM_HEIGHT + 6, p.getZ() + 4);
    }

    @Override
    public int getViewDistance() {
        return 256;
    }

    @Override
    public void extractRenderState(GuideBeaconBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        GuideBeaconBlockEntity.Goal goal = be.goal();
        state.r = ((goal.rgb() >> 16) & 0xFF) / 255.0F;
        state.g = ((goal.rgb() >> 8) & 0xFF) / 255.0F;
        state.b = (goal.rgb() & 0xFF) / 255.0F;
        Level level = be.getLevel();
        state.time = level == null ? 0 : (level.getGameTime() % 24000L) + partialTick;
        state.bright = level != null && AuroraBridgeBlock.isAuroraNight(level) ? 1.0F : 0.6F;
        state.hasTarget = goal.hasTarget();
        var p = be.getBlockPos();
        state.targetYaw = (float) Math.atan2(goal.z() - (p.getZ() + 0.5), goal.x() - (p.getX() + 0.5));
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 15);
        int overlay = OverlayTexture.NO_OVERLAY;
        float t = s.time;
        float bob = (float) Math.sin(t * 0.05) * 0.12F;
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE), (pose, vc) -> {
            float spin = t * 0.025F;
            // outer hologram shell and bright core
            octahedron(pose, vc, 0, 2.5F + bob, 0, 0.62F, 0.9F, spin, s.r, s.g, s.b, 0.38F * s.bright + 0.12F, light, overlay);
            octahedron(pose, vc, 0, 2.5F + bob, 0, 0.26F, 0.4F, -spin * 1.7F, lerp(s.r, 1, 0.6F), lerp(s.g, 1, 0.6F), lerp(s.b, 1, 0.6F),
                    0.85F, light, overlay);
            // two thin scan rings sliding up and down the crystal
            for (int k = 0; k < 2; k++) {
                float ph = (t * 0.02F + k * 0.5F) % 1.0F;
                float y = 1.75F + bob + ph * 1.5F;
                float rad = 0.62F * (1.0F - Math.abs(ph - 0.5F) * 2.0F) + 0.06F;
                ring(pose, vc, y, rad, 0.05F, s.r, s.g, s.b, 0.5F * s.bright, light, overlay);
            }
            // the light column
            beam(pose, vc, 3.4F + bob, BEAM_HEIGHT, 0.22F, s.r, s.g, s.b, 0.42F * s.bright, light, overlay);
            // a chevron circling to the target's bearing and pointing at it
            if (s.hasTarget) {
                float a = s.targetYaw, ca = (float) Math.cos(a), sa = (float) Math.sin(a);
                float y = 1.35F + bob * 0.5F, push = 0.15F * (float) Math.sin(t * 0.12);
                float tipR = 2.35F + push, baseR = 1.55F + push, w = 0.5F;
                float tx = ca * tipR, tz = sa * tipR;
                float lx = ca * baseR - sa * w, lz = sa * baseR + ca * w;
                float rx = ca * baseR + sa * w, rz = sa * baseR - ca * w;
                float mx = ca * (baseR + 0.3F), mz = sa * (baseR + 0.3F);
                quad2(pose, vc, tx, y, tz, lx, y, lz, mx, y, mz, rx, y, rz, s.r, s.g, s.b, 0.9F, light, overlay);
            }
        });
        poseStack.popPose();
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static void octahedron(PoseStack.Pose pose, VertexConsumer vc, float cx, float cy, float cz, float rad, float half, float spin,
                                   float r, float g, float b, float a, int light, int overlay) {
        float[] ex = new float[4], ez = new float[4];
        for (int k = 0; k < 4; k++) {
            double ang = spin + k * Math.PI / 2;
            ex[k] = cx + (float) Math.cos(ang) * rad;
            ez[k] = cz + (float) Math.sin(ang) * rad;
        }
        for (int k = 0; k < 4; k++) {
            int j = (k + 1) % 4;
            float shade = 0.82F + 0.18F * (k % 2);
            quad2(pose, vc, cx, cy + half, cz, ex[k], cy, ez[k], ex[j], cy, ez[j], ex[j], cy, ez[j], r * shade, g * shade, b * shade, a, light, overlay);
            quad2(pose, vc, cx, cy - half, cz, ex[j], cy, ez[j], ex[k], cy, ez[k], ex[k], cy, ez[k], r * shade * 0.8F, g * shade * 0.8F, b * shade * 0.8F, a, light, overlay);
        }
    }

    private static void ring(PoseStack.Pose pose, VertexConsumer vc, float y, float rad, float thick, float r, float g, float b, float a, int light, int overlay) {
        int seg = 16;
        for (int k = 0; k < seg; k++) {
            double a0 = k * Math.PI * 2 / seg, a1 = (k + 1) * Math.PI * 2 / seg;
            float x0 = (float) Math.cos(a0), z0 = (float) Math.sin(a0), x1 = (float) Math.cos(a1), z1 = (float) Math.sin(a1);
            quad2(pose, vc, x0 * rad, y, z0 * rad, x1 * rad, y, z1 * rad, x1 * (rad + thick), y, z1 * (rad + thick), x0 * (rad + thick), y, z0 * (rad + thick),
                    r, g, b, a, light, overlay);
        }
    }

    /** Four faces of a square column whose alpha fades from {@code a} at the bottom to 0 at the top. */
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

    /** A quad drawn with both windings, so back-face culling never hides it. */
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
