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
 * 底座是方塊模型 harmonizer_base；環和球是工法 H 打包的零件模型（models/part/harmonizer_ring、harmonizer_sphere，
 * docs/art_spec_v7/models/build_tall_prisma.py 產生），兩個零件共用同一張貼圖 harmonizer_spin_<色>_<on|off>。
 * 啟動後環慢慢轉（每秒 40°）；被敲時多轉一圈半、越轉越慢（60 tick）。
 */
public class HarmonizerRenderer implements BlockEntityRenderer<HarmonizerBlockEntity, HarmonizerRenderer.RenderState> {
    private static final int SPIN_TICKS = 60;
    private static final float SPIN_DEGREES = 540.0F;
    private static final float IDLE_DEGREES_PER_TICK = 2.0F;

    public HarmonizerRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public String color = "gold";
        public boolean active;
        public float yaw;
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
        state.yaw = bs.hasProperty(HarmonizerBlock.FACING) ? -bs.getValue(HarmonizerBlock.FACING).toYRot() : 0.0F;   // like its blockstate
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
        poseStack.rotateDegrees(Axis.YP, Mth.wrapDegrees(angle + s.yaw));
        poseStack.translate(-0.5, 0.0, -0.5);
        int light = s.lightCoords;
        Identifier tex = PixelBoxes.blockTexture("harmonizer_spin_" + s.color + (s.active ? "_on" : "_off"));
        int glow = s.active ? LightCoordsUtil.lightCoordsWithEmission(light, 14) : LightCoordsUtil.lightCoordsWithEmission(light, 5);
        PartModel ring = PartModel.get("harmonizer_ring");
        PartModel sphere = PartModel.get("harmonizer_sphere");
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(tex), (pose, vc) -> {
            ring.render(pose, vc, light, 0xFFFFFFFF);
            sphere.render(pose, vc, glow, 0xFFFFFFFF);
        });
        poseStack.popPose();
    }
}
