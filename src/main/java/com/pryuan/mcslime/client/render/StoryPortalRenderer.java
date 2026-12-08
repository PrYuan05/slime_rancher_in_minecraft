package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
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
 * 外層柔光柱＋內層亮芯（往上漸淡），加兩圈從台面往上飄的光環。顏色是傳送台光點的青色。
 */
public class StoryPortalRenderer implements BlockEntityRenderer<StoryPortalBlockEntity, StoryPortalRenderer.RenderState> {
    private static final float BEAM_HEIGHT = 18.0F;
    private static final float R = 0.37F, G = 0.89F, B = 0.88F;

    public StoryPortalRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public boolean show;
        public boolean big;
        public float time;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(StoryPortalBlockEntity be) {
        var p = be.getBlockPos();
        return new AABB(p.getX() - 2, p.getY(), p.getZ() - 2, p.getX() + 3, p.getY() + BEAM_HEIGHT + 2, p.getZ() + 3);
    }

    @Override
    public int getViewDistance() {
        return 160;
    }

    @Override
    public void extractRenderState(StoryPortalBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        var bs = be.getBlockState();
        StoryPortalBlock.Part part = bs.hasProperty(StoryPortalBlock.PART) ? bs.getValue(StoryPortalBlock.PART) : StoryPortalBlock.Part.SINGLE;
        state.show = bs.hasProperty(StoryPortalBlock.ACTIVE) && bs.getValue(StoryPortalBlock.ACTIVE) && part.beam();
        state.big = part == StoryPortalBlock.Part.CENTER;
        Level level = be.getLevel();
        state.time = level == null ? 0 : (level.getGameTime() % 24000L) + partialTick;
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!s.show) return;
        int light = LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 15);
        int overlay = OverlayTexture.NO_OVERLAY;
        float t = s.time;
        float k = s.big ? 1.0F : 0.5F;
        float pulse = 0.85F + 0.15F * (float) Math.sin(t * 0.08);
        poseStack.pushPose();
        poseStack.translate(0.5, 1.0, 0.5);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE), (pose, vc) -> {
            beam(pose, vc, 0.02F, BEAM_HEIGHT * (s.big ? 1.0F : 0.6F), 0.42F * k, R, G, B, 0.26F * pulse, light, overlay);
            beam(pose, vc, 0.02F, BEAM_HEIGHT * (s.big ? 0.8F : 0.5F), 0.16F * k, 0.8F, 1.0F, 1.0F, 0.62F * pulse, light, overlay);
            for (int i = 0; i < 2; i++) {
                float ph = (t * 0.015F + i * 0.5F) % 1.0F;
                float y = 0.05F + ph * 3.0F * k;
                ring(pose, vc, y, (1.15F - 0.5F * ph) * k, 0.07F * k, R, G, B, 0.55F * (1.0F - ph), light, overlay);
            }
        });
        poseStack.popPose();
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
