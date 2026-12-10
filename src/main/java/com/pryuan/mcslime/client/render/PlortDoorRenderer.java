package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.PlortDoorBlock;
import com.pryuan.mcslime.block.PlortDoorBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The plort door opening: once its statues are fed the block turns to its open frame at once (and lets players
 * through), and this draws the door's stone slab sinking into the ground inside the frame over
 * {@link PlortDoorBlockEntity#SINK_TICKS}, with a short shudder as it breaks loose.
 */
public class PlortDoorRenderer implements BlockEntityRenderer<PlortDoorBlockEntity, PlortDoorRenderer.RenderState> {
    private static final Identifier DOOR_TEX = McSlimeMod.id("textures/block/plort_door_closed.png");
    private static final Identifier FRAME_TEX = McSlimeMod.id("textures/block/plort_door_frame.png");
    /** The slab, as in the closed model (pixels): x 3..13, y 3..13, z 1..15. */
    private static final float X0 = 3, X1 = 13, Y0 = 3, Y1 = 13, Z0 = 1, Z1 = 15;

    public PlortDoorRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        /** 0 (closed, still in the frame) .. 1 (sunk), or negative when there is nothing to draw. */
        public float progress = -1;
        public float age;
        public boolean alongZ;
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public void extractRenderState(PlortDoorBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        state.progress = -1;
        var bs = be.getBlockState();
        if (be.getLevel() == null || !bs.hasProperty(PlortDoorBlock.OPEN) || !bs.getValue(PlortDoorBlock.OPEN) || be.getOpenedAt() < 0) return;
        float age = (be.getLevel().getGameTime() - be.getOpenedAt()) + partialTick;
        if (age < 0 || age >= PlortDoorBlockEntity.SINK_TICKS) return;
        state.age = age;
        state.progress = age / PlortDoorBlockEntity.SINK_TICKS;
        state.alongZ = bs.hasProperty(PlortDoorBlock.AXIS) && bs.getValue(PlortDoorBlock.AXIS) == Direction.Axis.Z;
        state.lightCoords = LightCoordsUtil.getLightCoords(be.getLevel(), be.getBlockPos());
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.progress < 0) return;
        // a beat of shuddering in place, then an eased slide down until the slab's top is level with the floor
        float hold = 0.15F;
        float t = Math.max(0, (s.progress - hold) / (1 - hold));
        float ease = t * t * (3 - 2 * t);
        float drop = ease * (Y1 + 0.2F);
        float shake = s.progress < 0.35F ? 0.35F * (1 - s.progress / 0.35F) * (float) Math.sin(s.age * 4.1F) : 0;
        final int light = s.lightCoords;

        poseStack.pushPose();
        poseStack.translate(0.5, 0, 0.5);
        if (s.alongZ) poseStack.rotateDegrees(Axis.YP, 90.0F);
        poseStack.translate(-0.5 + shake / 16.0F, -drop / 16.0F, -0.5);
        poseStack.scale(1 / 16.0F, 1 / 16.0F, 1 / 16.0F);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(DOOR_TEX), (pose, vc) -> {
            // the carved faces, front and back
            face(pose, vc, light, new float[][]{{X1, Y1, Z0}, {X0, Y1, Z0}, {X0, Y0, Z0}, {X1, Y0, Z0}}, 16 - X1, 16 - Y1, 16 - X0, 16 - Y0, 0, 0, -1);
            face(pose, vc, light, new float[][]{{X0, Y1, Z1}, {X1, Y1, Z1}, {X1, Y0, Z1}, {X0, Y0, Z1}}, X0, 16 - Y1, X1, 16 - Y0, 0, 0, 1);
        });
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(FRAME_TEX), (pose, vc) -> {
            face(pose, vc, light, new float[][]{{X0, Y1, Z0}, {X0, Y1, Z1}, {X0, Y0, Z1}, {X0, Y0, Z0}}, Z0, 16 - Y1, Z1, 16 - Y0, -1, 0, 0);
            face(pose, vc, light, new float[][]{{X1, Y1, Z1}, {X1, Y1, Z0}, {X1, Y0, Z0}, {X1, Y0, Z1}}, 16 - Z1, 16 - Y1, 16 - Z0, 16 - Y0, 1, 0, 0);
            face(pose, vc, light, new float[][]{{X0, Y1, Z0}, {X1, Y1, Z0}, {X1, Y1, Z1}, {X0, Y1, Z1}}, X0, Z0, X1, Z1, 0, 1, 0);
            face(pose, vc, light, new float[][]{{X0, Y0, Z1}, {X1, Y0, Z1}, {X1, Y0, Z0}, {X0, Y0, Z0}}, X0, 16 - Z1, X1, 16 - Z0, 0, -1, 0);
        });
        poseStack.popPose();
    }

    /** One face, corners from its top-left as seen from outside, UVs in texture pixels; wound both ways. */
    private static void face(PoseStack.Pose pose, VertexConsumer vc, int light, float[][] q,
                             float u0, float v0, float u1, float v1, float nx, float ny, float nz) {
        float[][] uv = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
        int[][] orders = {{0, 1, 2, 3}, {3, 2, 1, 0}};
        for (int[] order : orders) {
            for (int i : order) {
                vc.addVertex(pose, q[i][0], q[i][1], q[i][2]).setColor(1.0F, 1.0F, 1.0F, 1.0F)
                        .setUv(uv[i][0] / 16.0F, uv[i][1] / 16.0F).setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light).setNormal(pose, nx, ny, nz);
            }
        }
    }
}
