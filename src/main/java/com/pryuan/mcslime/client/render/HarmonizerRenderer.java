package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.HarmonizerBlock;
import com.pryuan.mcslime.block.HarmonizerBlockEntity;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 和諧鐘的銅鐘＋頂上的符號環：吊在鐘架橫樑下（樞軸 y=15 px），被敲時照原版鐘的公式擺動 50 tick。
 * 鐘架是方塊模型；幾何和 docs/art_spec_v7/models/build_prisma_models.py 的 HARMONIZER_BELL 一致。
 */
public class HarmonizerRenderer implements BlockEntityRenderer<HarmonizerBlockEntity, HarmonizerRenderer.RenderState> {
    private static final Identifier COPPER = PixelBoxes.blockTexture("prisma_copper");
    private static final int[][] BELL = {{2, 1, 2, 14, 3, 14}, {3, 3, 3, 13, 6, 13}, {4, 6, 4, 12, 8, 12}, {5, 8, 5, 11, 9, 11}};
    private static final int[] RING = {4, 9, 7, 12, 14, 9};
    private static final int SWING_TICKS = 50;

    public HarmonizerRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public String color = "gold";
        public boolean active;
        public float ticks = -1.0F;
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public void extractRenderState(HarmonizerBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        BlockState bs = be.getBlockState();
        state.color = bs.getBlock() instanceof HarmonizerBlock h ? h.getColorId() : "gold";
        state.active = bs.hasProperty(HarmonizerBlock.ACTIVE) && bs.getValue(HarmonizerBlock.ACTIVE);
        long now = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.ticks = be.ringTime < 0L ? -1.0F : (now - be.ringTime) + partialTick;
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        poseStack.pushPose();
        if (s.ticks >= 0.0F && s.ticks < SWING_TICKS) {
            // 原版鐘（BellModel）的擺動：振幅隨時間衰減
            float angle = Mth.sin(s.ticks / Mth.PI) / (4.0F + s.ticks / 3.0F);
            poseStack.translate(0.5, 15.0 / 16.0, 0.5);
            poseStack.rotateDegrees(Axis.XP, angle * Mth.RAD_TO_DEG);
            poseStack.translate(-0.5, -15.0 / 16.0, -0.5);
        }
        int light = s.lightCoords;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(COPPER), (pose, vc) -> {
            for (int[] b : BELL) PixelBoxes.box(pose, vc, b[0], b[1], b[2], b[3], b[4], b[5], light, 0, 1, 0xFFFFFFFF);
        });
        Identifier symbol = PixelBoxes.blockTexture("prisma_symbol_" + s.color + (s.active ? "_on" : "_off"));
        int glow = s.active ? LightCoordsUtil.lightCoordsWithEmission(light, 12) : light;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(symbol), (pose, vc) ->
                PixelBoxes.box(pose, vc, RING[0], RING[1], RING[2], RING[3], RING[4], RING[5], glow, 0, 1, 0xFFFFFFFF));
        poseStack.popPose();
    }
}
