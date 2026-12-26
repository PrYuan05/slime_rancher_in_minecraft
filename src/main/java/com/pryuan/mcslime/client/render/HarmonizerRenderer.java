package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.BellProgressBlock;
import com.pryuan.mcslime.block.HarmonizerBlock;
import com.pryuan.mcslime.block.HarmonizerBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * 小共鳴器會動的部分：縮小版的大鐘（SR2 沒有這樣的小鐘，所以照大鐘的樣子做）。支架是方塊模型 harmonizer_stand；
 * 鐘、裡面的兩顆和最下面的小牌掛在支架頂端，被敲時前後擺（{@link com.pryuan.mcslime.block.HarmonizerSwing}），平常不動。
 * 印記跟著鐘擺：敲過才亮，沒敲過是暗的。零件 models/part/harmonizer_* 由 docs/art_spec_v7/labyrinth/build_harmonizer.py 產生。
 */
public class HarmonizerRenderer implements BlockEntityRenderer<HarmonizerBlockEntity, HarmonizerRenderer.RenderState> {
    private static final Identifier TEXTURE = PixelBoxes.blockTexture("harmonizer_bell"), SIGNS = PixelBoxes.blockTexture("harmonizer_sign");
    private static final String[] BODIES = {"harmonizer_bell", "harmonizer_inner", "harmonizer_plate"};
    /** What it swings from, over the block's floor. */
    private static final double PIVOT = 28.6 / 16;

    public HarmonizerRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public String color = "gold";
        public boolean active;
        public float yaw;
        public final float[] lean = new float[BODIES.length];
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    /** Swinging, it reaches a little past its block to the front and the back. */
    @Override
    public AABB getRenderBoundingBox(HarmonizerBlockEntity be) {
        return new AABB(be.getBlockPos()).expandTowards(0, 1, 0).inflate(0.25, 0, 0.25);
    }

    @Override
    public void extractRenderState(HarmonizerBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        BlockState bs = be.getBlockState();
        state.color = bs.getBlock() instanceof HarmonizerBlock h ? h.getColorId() : bs.hasProperty(BellProgressBlock.COLOR) ? bs.getValue(BellProgressBlock.COLOR).getSerializedName() : "gold";
        state.active = bs.hasProperty(HarmonizerBlock.ACTIVE) && bs.getValue(HarmonizerBlock.ACTIVE);
        state.yaw = bs.hasProperty(HarmonizerBlock.FACING) ? -bs.getValue(HarmonizerBlock.FACING).toYRot() : 0.0F;   // like its blockstate
        for (int i = 0; i < BODIES.length; i++) state.lean[i] = (float) be.lean(i, partialTick);
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = s.lightCoords;
        poseStack.pushPose();
        poseStack.translate(0.5, PIVOT, 0.5);
        poseStack.rotateDegrees(Axis.YP, s.yaw);
        for (int i = 0; i < BODIES.length; i++) {
            PartModel body = PartModel.get(BODIES[i]);
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.XP, -s.lean[i]);          // its foot goes to the front
            poseStack.translate(-0.5, -PIVOT, -0.5);
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(TEXTURE), (pose, vc) -> body.render(pose, vc, light, 0xFFFFFFFF));
            if (i == 0) sign(poseStack, collector, "harmonizer_sign_" + s.color + (s.active ? "_on" : "_off"), s.active, light);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    /** The sign on the bell's front. Once lit it shines: as bright as its picture whichever way the bell looks, so its normal is straight up. */
    private static void sign(PoseStack poseStack, SubmitNodeCollector collector, String name, boolean lit, int light) {
        PartModel sign = PartModel.get(name);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(SIGNS), (pose, vc) -> {
            if (!lit) {
                sign.render(pose, vc, light, 0xFFFFFFFF);
                return;
            }
            for (PartModel.Box b : sign.boxes()) PartModel.corners(b, (x, y, z, u, v) -> vc.addVertex(pose, x / 16, y / 16, z / 16).setColor(0xFFFFFFFF)
                    .setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0, 1, 0));
        });
    }
}
