package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.PrismaCoreTrophyBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Prisma 核心獎盃上方的稜鏡鑽石：繞垂直軸慢慢轉、上下浮 1 px，自己發光。
 * 幾何和 docs/art_spec_v7/models/build_prisma_models.py 的 TROPHY_GEM 一致（物品模型是它的靜態版）。
 */
public class PrismaCoreTrophyRenderer implements BlockEntityRenderer<PrismaCoreTrophyBlockEntity, PrismaCoreTrophyRenderer.RenderState> {
    private static final Identifier GEM = PixelBoxes.blockTexture("prisma_gem");
    private static final int[][] DIAMOND = {{7, 9, 7, 9, 10, 9}, {6, 10, 6, 10, 11, 10}, {5, 11, 5, 11, 13, 11},
            {6, 13, 6, 10, 14, 10}, {7, 14, 7, 9, 15, 9}};

    public PrismaCoreTrophyRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public float time;
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public void extractRenderState(PrismaCoreTrophyBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        long gt = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.time = (gt % 72000L + partialTick) / 20.0F;
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int frames = PixelBoxes.frames(GEM);
        int frame = (int) (s.time * 20.0F / 3.0F) % frames;
        int light = LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 15);
        poseStack.pushPose();
        poseStack.translate(0.5, Math.round(Mth.sin(s.time * 2.0F)) / 16.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, s.time * 45.0F % 360.0F);
        poseStack.translate(-0.5, 0.0, -0.5);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(GEM), (pose, vc) -> {
            for (int[] b : DIAMOND) PixelBoxes.box(pose, vc, b[0], b[1], b[2], b[3], b[4], b[5], light, frame, frames, 0xFFFFFFFF);
        });
        poseStack.popPose();
    }
}
