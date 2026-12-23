package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.NullifierBlock;
import com.pryuan.mcslime.block.NullifierBlockEntity;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A working Nullifier's ring with its two prongs, turning round the ball as in SR2 (clockwise seen from above, 4 seconds a turn),
 * and the wave between the prongs. An idle one is all block model and is not drawn here. The ring is the part model
 * {@code part/nullifier_arms}, its lamps {@code part/nullifier_arms_lamp} (docs/art_spec_v7/labyrinth/build_nullifier.py).
 */
public class NullifierRenderer implements BlockEntityRenderer<NullifierBlockEntity, NullifierRenderer.RenderState> {
    private static final Identifier TEXTURE = PixelBoxes.blockTexture("nullifier_lit");
    /** The wave, in px: its middle over the floor, how far it reaches to each prong's button, its height, its length, half its glow's and its core's width. */
    private static final double MIDDLE = 29.4, REACH = 2.5, HIGH = 2.3, LENGTH = 2.7, GLOW = 0.95, CORE = 0.42;
    private static final double WAVES_PER_TICK = 0.075;
    private static final int PIECES = 20;
    private static final float[] GLOW_COLOR = {47 / 255F, 205 / 255F, 250 / 255F}, CORE_COLOR = {220 / 255F, 253 / 255F, 1.0F};

    public NullifierRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public float facing, turned, risen;
        public double wave;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public boolean shouldRender(NullifierBlockEntity be, Vec3 cameraPos) {
        return be.getBlockState().getValue(NullifierBlock.LIT) && BlockEntityRenderer.super.shouldRender(be, cameraPos);
    }

    @Override
    public AABB getRenderBoundingBox(NullifierBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(0.2, 0.0, 0.2).expandTowards(0.0, 1.1, 0.0);
    }

    @Override
    public void extractRenderState(NullifierBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        Direction facing = be.getBlockState().getValue(NullifierBlock.FACING);
        state.facing = 180.0F - facing.toYRot();                       // the model's own front is to the north
        state.turned = be.turned(partialTick);
        state.risen = be.risen(partialTick);
        state.wave = be.getLevel() == null ? 0.0 : (Math.floorMod(be.getLevel().getGameTime(), 40L) + partialTick) * WAVES_PER_TICK;
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        PartModel arms = PartModel.get("nullifier_arms"), lamps = PartModel.get("nullifier_arms_lamp");
        int light = s.lightCoords;
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, s.facing - s.turned);
        poseStack.translate(-0.5, 0.0, -0.5);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(TEXTURE), (pose, vc) -> {
            arms.render(pose, vc, light, 0xFFFFFFFF);
            lamps.render(pose, vc, LightCoordsUtil.FULL_BRIGHT, 0xFFFFFFFF);
        });
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(SlimeBodyMesh.WHITE), (pose, vc) -> wave(pose, vc, s.wave, s.risen));
        poseStack.popPose();
    }

    /** An upright band from prong to prong, both of its sides: a bright line with the glow above and below it, nothing on top of anything. */
    private static void wave(PoseStack.Pose pose, VertexConsumer vc, double shift, float risen) {
        double[] edges0 = edges(-REACH, shift, risen);
        for (int k = 0; k < PIECES; k++) {
            double u0 = -REACH + 2 * REACH * k / PIECES, u1 = -REACH + 2 * REACH * (k + 1) / PIECES;
            double[] edges1 = edges(u1, shift, risen);
            for (int b = 0; b < 3; b++) {
                float[] c = b == 1 ? CORE_COLOR : GLOW_COLOR;
                corner(pose, vc, u0, edges0[b], c); corner(pose, vc, u0, edges0[b + 1], c); corner(pose, vc, u1, edges1[b + 1], c); corner(pose, vc, u1, edges1[b], c);
                corner(pose, vc, u1, edges1[b], c); corner(pose, vc, u1, edges1[b + 1], c); corner(pose, vc, u0, edges0[b + 1], c); corner(pose, vc, u0, edges0[b], c);
            }
            edges0 = edges1;
        }
    }

    /** At u px from the middle: the glow's upper edge, the core's two, the glow's lower one, in px over the floor. As wide across its slope as along the flat. */
    private static double[] edges(double u, double shift, float risen) {
        double y = height(u, shift) * risen, slope = (height(u + 0.05, shift) - height(u - 0.05, shift)) * risen / 0.1;
        double lean = Math.min(Math.sqrt(1.0 + slope * slope), 2.2);
        return new double[]{MIDDLE + y + GLOW * lean, MIDDLE + y + CORE * lean, MIDDLE + y - CORE * lean, MIDDLE + y - GLOW * lean};
    }

    /** Highest halfway between the prongs. */
    private static double height(double u, double shift) {
        return (0.55 + 0.45 * Math.cos(Math.PI * u / 2.6)) * HIGH * Math.sin(2.0 * Math.PI * (u / LENGTH + shift));
    }

    /** One corner; full light and a normal straight up, so that neither side is shaded. */
    private static void corner(PoseStack.Pose pose, VertexConsumer vc, double u, double y, float[] c) {
        vc.addVertex(pose, (float) (8.0 + u) / 16.0F, (float) y / 16.0F, 0.5F).setColor(c[0], c[1], c[2], 1.0F).setUv(0.5F, 0.5F)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
