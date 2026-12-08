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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 和諧鐘會轉的部分（照 SR2 gadgetHarmonizer 的 Spinning Pivot）：黃銅 C 形環＋兩根尖角，環中間是該色的發光球。
 * 底座是方塊模型 harmonizer_base；幾何和 docs/art_spec_v7/models/build_tall_prisma.py 的 HARMONIZER_RING／SPHERE 一致。
 * 啟動後環慢慢轉（每秒 40°）；被敲時多轉一圈半、越轉越慢（60 tick）。
 */
public class HarmonizerRenderer implements BlockEntityRenderer<HarmonizerBlockEntity, HarmonizerRenderer.RenderState> {
    private static final Identifier BRASS = PixelBoxes.blockTexture("prisma_brass");
    private static final int[][] RING = {
            {3, 13, 7, 13, 15, 9}, {2, 14, 7, 3, 16, 9}, {13, 14, 7, 14, 16, 9},
            {1, 15, 7, 3, 27, 9}, {13, 15, 7, 15, 27, 9},
            {2, 27, 7, 4, 29, 9}, {12, 27, 7, 14, 29, 9},
            {3, 29, 7, 5, 32, 9}, {11, 29, 7, 13, 32, 9}};
    private static final int[][] SPHERE = {{4, 17, 5, 12, 25, 11}, {3, 18, 6, 13, 24, 10}, {5, 18, 4, 11, 24, 12}, {5, 16, 6, 11, 26, 10}};
    private static final int SPIN_TICKS = 60;
    private static final float SPIN_DEGREES = 540.0F;
    private static final float IDLE_DEGREES_PER_TICK = 2.0F;

    public HarmonizerRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public String color = "gold";
        public boolean active;
        public float ticks = -1.0F;
        public float time;
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public AABB getRenderBoundingBox(HarmonizerBlockEntity be) {
        var p = be.getBlockPos();
        return new AABB(p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 2, p.getZ() + 1);
    }

    @Override
    public void extractRenderState(HarmonizerBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        BlockState bs = be.getBlockState();
        state.color = bs.getBlock() instanceof HarmonizerBlock h ? h.getColorId() : "gold";
        state.active = bs.hasProperty(HarmonizerBlock.ACTIVE) && bs.getValue(HarmonizerBlock.ACTIVE);
        long now = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.time = (now % 3600L) + partialTick;
        state.ticks = be.ringTime < 0L ? -1.0F : (now - be.ringTime) + partialTick;
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float angle = s.active ? s.time * IDLE_DEGREES_PER_TICK : 0.0F;
        if (s.ticks >= 0.0F && s.ticks < SPIN_TICKS) {
            float t = s.ticks / SPIN_TICKS;
            angle += SPIN_DEGREES * (1.0F - (1.0F - t) * (1.0F - t));   // 先快後慢
        }
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, Mth.wrapDegrees(angle));
        poseStack.translate(-0.5, 0.0, -0.5);
        int light = s.lightCoords;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(BRASS), (pose, vc) -> {
            for (int[] b : RING) PixelBoxes.box(pose, vc, b[0], b[1], b[2], b[3], b[4], b[5], light, 0, 1, 0xFFFFFFFF);
        });
        Identifier orb = PixelBoxes.blockTexture("prisma_orb_" + s.color + (s.active ? "_on" : "_off"));
        int glow = s.active ? LightCoordsUtil.lightCoordsWithEmission(light, 14) : LightCoordsUtil.lightCoordsWithEmission(light, 5);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(orb), (pose, vc) -> {
            for (int[] b : SPHERE) PixelBoxes.box(pose, vc, b[0], b[1], b[2], b[3], b[4], b[5], glow, 0, 1, 0xFFFFFFFF);
        });
        poseStack.popPose();
    }
}
