package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.pryuan.mcslime.block.CrystalSpikeBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** 地上的 Crystal 晶簇：與史萊姆技能同一套藍青六角晶柱＋洋紅晶液幾何，形狀由方塊座標決定。 */
public class CrystalSpikeRenderer implements BlockEntityRenderer<CrystalSpikeBlockEntity, CrystalSpikeRenderer.RenderState> {
    public CrystalSpikeRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public int seed;
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public void extractRenderState(CrystalSpikeBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        long h = be.getBlockPos().asLong() * 0x9E3779B97F4A7C15L;
        state.seed = (int) ((h >>> 40) & 0xFF);
    }

    @Override
    public void submit(RenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int seed = state.seed;
        int light = LightCoordsUtil.lightCoordsWithEmission(state.lightCoords, 12);
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE),
                (pose, vc) -> SlimeSkillVisuals.emitCrystalCluster(pose, vc, 0, 0, 1.35F, seed, light, OverlayTexture.NO_OVERLAY));
        poseStack.popPose();
    }
}
