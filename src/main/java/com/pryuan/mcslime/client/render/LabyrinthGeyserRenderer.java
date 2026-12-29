package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.block.LabyrinthGeyserBlock;
import com.pryuan.mcslime.block.LabyrinthGeyserBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 迷宮噴泉往上噴的水柱（SR2 塔 A 錄影：一道直的淺藍綠色水柱）：八角柱，下濃上淡，裡面一條條亮紋往上跑。
 */
public class LabyrinthGeyserRenderer implements BlockEntityRenderer<LabyrinthGeyserBlockEntity, LabyrinthGeyserRenderer.RenderState> {
    private static final float HEIGHT = 9.0F, RADIUS = 0.5F, BOTTOM = 0.72F;
    private static final int SIDES = 8, BANDS = 18;

    public LabyrinthGeyserRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public float time;
        /** 0..1: how far the jet has risen. */
        public float height;
        /** The geyser's size against the 5-wide one's. */
        public float scale = 1.0F;
        /** Where its middle is in its middle block. */
        public double centre = 0.5;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(LabyrinthGeyserBlockEntity be) {
        var p = be.getBlockPos();
        return new AABB(p.getX() - 1, p.getY(), p.getZ() - 1, p.getX() + 2, p.getY() + HEIGHT + 1, p.getZ() + 2);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public void extractRenderState(LabyrinthGeyserBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        state.time = be.getLevel() == null ? 0 : (be.getLevel().getGameTime() % 24000L) + partialTick;
        state.height = be.height(partialTick);
        state.centre = LabyrinthGeyserBlock.centre(be.getBlockState());
        state.scale = be.getBlockState().getBlock() instanceof LabyrinthGeyserBlock geyser ? (float) geyser.scale() : 1.0F;
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.height < 0.02F) return;
        int light = LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 13);
        poseStack.pushPose();
        poseStack.translate(s.centre, 0.0, s.centre);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE), (pose, vc) -> {
            float dy = HEIGHT * s.height * s.scale / BANDS, wide = (0.5F + 0.5F * s.height) * s.scale;
            for (int k = 0; k < SIDES; k++) {
                double a0 = (k - 0.5) * Math.PI * 2 / SIDES, a1 = (k + 0.5) * Math.PI * 2 / SIDES;
                float c0 = (float) Math.cos(a0), s0 = (float) Math.sin(a0), c1 = (float) Math.cos(a1), s1 = (float) Math.sin(a1);
                for (int b = 0; b < BANDS; b++) {
                    float y0 = BOTTOM * s.scale + b * dy, y1 = y0 + dy;
                    // each side's streaks run up at the same speed, shifted from its neighbours'
                    float w0 = streak(b, k, s.time), w1 = streak(b + 1, k, s.time);
                    float r0 = radius(b) * wide, r1 = radius(b + 1) * wide;
                    // outside faces only: the far side stays culled, so no two layers of water cross
                    vertex(pose, vc, c1 * r0, y0, s1 * r0, w0, alpha(b), light);
                    vertex(pose, vc, c0 * r0, y0, s0 * r0, w0, alpha(b), light);
                    vertex(pose, vc, c0 * r1, y1, s0 * r1, w1, alpha(b + 1), light);
                    vertex(pose, vc, c1 * r1, y1, s1 * r1, w1, alpha(b + 1), light);
                }
            }
        });
        poseStack.popPose();
    }

    /** 0..1: how white the water is here. */
    private static float streak(int band, int side, float time) {
        double t = Math.sin(band * 1.1 + side * 2.4 - time * 0.55) * 0.5 + 0.5;
        return (float) (t * t);
    }

    private static float radius(int band) {
        return RADIUS * (1.08F - 0.3F * band / BANDS);
    }

    private static float alpha(int band) {
        float t = 1.0F - (float) band / BANDS;
        return 0.62F * Math.min(1.0F, t * 1.6F);
    }

    private static void vertex(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float white, float a, int light) {
        vc.addVertex(pose, x, y, z).setColor(0.42F + 0.5F * white, 0.86F + 0.12F * white, 0.88F + 0.1F * white, a)
                .setUv(0.5F, 0.5F).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
