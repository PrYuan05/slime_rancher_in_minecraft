package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.PlortStatueBlock;
import com.pryuan.mcslime.block.PlortStatueBlockEntity;
import com.pryuan.mcslime.slime.SlimeExpression;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * The plort statue's slime: a carved stone likeness of the slime whose plort opens it (its body, ears, wings,
 * horns, tail and a sleeping face, from the slime's own meshes), sitting on the block's plinth and facing the way the
 * statue faces. Fed its plort it wakes in the slime's own colours, smiling and softly lit.
 */
public class PlortStatueRenderer implements BlockEntityRenderer<PlortStatueBlockEntity, PlortStatueRenderer.RenderState> {
    /** Height of the plinth the slime sits on (pixels), and the slime's size against a living one. */
    private static final float PLINTH = 4.0F, SIZE = 0.78F;
    /** How much of the slime's own hue an idle statue keeps, so each one reads as its slime at a glance. */
    private static final float HUE_KEPT = 0.22F;
    private static final Map<SlimeBodyMesh.Shape, SlimeBodyMesh.Frame> FRAMES = new EnumMap<>(SlimeBodyMesh.Shape.class);

    public PlortStatueRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public @Nullable SlimeSpecies species;
        public boolean active;
        public float yaw;
        public double distSq;
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public void extractRenderState(PlortStatueBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        try {
            state.species = SlimeSpecies.valueOf(be.getRequiredSpecies().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            state.species = null;
        }
        var bs = be.getBlockState();
        state.active = bs.hasProperty(PlortStatueBlock.ACTIVATED) && bs.getValue(PlortStatueBlock.ACTIVATED);
        Direction facing = bs.hasProperty(PlortStatueBlock.FACING) ? bs.getValue(PlortStatueBlock.FACING) : Direction.NORTH;
        state.yaw = facing.toYRot();
        state.distSq = cameraPos.distanceToSqr(Vec3.atCenterOf(be.getBlockPos()));
        // the block is solid, so its own cell is dark: light the slime with the air it sits in
        if (be.getLevel() != null) state.lightCoords = LightCoordsUtil.getLightCoords(be.getLevel(), be.getBlockPos().above());
    }

    private static SlimeBodyMesh.Frame frame(SlimeBodyMesh.Shape shape) {
        return FRAMES.computeIfAbsent(shape, s -> new SlimeBodyMesh.Frame().compute(SlimeBodyMesh.Params.REST, SlimeBodyMesh.Params.REST, s));
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.species == null) return;
        final SlimeSpecies sp = s.species;
        final boolean active = s.active;
        SlimeBodyMesh.Style style = SlimeBodyMesh.Style.forSpecies(sp, false);
        SlimeBodyMesh.Shape shape = style.shape();
        SlimeBodyMesh.Frame frame = frame(shape);
        SlimeBodyMesh.Params shellP = SlimeBodyMesh.Params.REST;
        final int light = active ? LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 12) : s.lightCoords;
        final int overlay = OverlayTexture.NO_OVERLAY;
        final float keep = active ? 1.0F : HUE_KEPT;

        poseStack.pushPose();
        poseStack.translate(0.5, PLINTH / 16.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, 180.0F - s.yaw);
        float xz = SIZE * SlimeTraitMeshes.speciesScaleXZ(sp), y = SIZE * SlimeTraitMeshes.speciesScaleY(sp);
        poseStack.scale(xz / 16.0F, y / 16.0F, xz / 16.0F);

        // the body: carved stone with a hint of the slime's colour, or (awake) the slime's own jelly, opaque
        if (active) {
            collector.order(0).submitCustomGeometry(poseStack, RenderTypes.entityCutout(style.tex()),
                    (pose, vc) -> SlimeBodyMesh.emitShell(pose, vc, frame, light, overlay));
        } else {
            final float[] hue = style.bounceRgb();
            collector.order(0).submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeSkillVisuals.STONE_TEX),
                    (pose, vc) -> SlimeBodyMesh.emitShell(pose, new StoneTintConsumer(new HueTint(vc, hue, HUE_KEPT), 0), frame, light, overlay));
        }
        if (style.hasHoneycombCrown()) {
            collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                    (pose, vc) -> SlimeBodyMesh.emitHoneycombCrown(pose, active ? vc : new StoneTintConsumer(vc, keep), shellP, light, overlay));
        }

        // its ears, wings, horns, tail, crystals ... from the slime's own trait meshes
        SlimeFace.FaceParams face = SlimeFace.Expr.from(active ? SlimeExpression.HAPPY : SlimeExpression.SLEEPING).params;
        SlimeTraitMeshes.nextStatue = active ? 0.0F : 1.0F - HUE_KEPT;
        SlimeTraitMeshes.submitAll(collector, poseStack, sp, null, false, false, shellP, 0.0F, 0.0F, light, overlay, face);

        // and a face: closed, carved eyes while it waits; awake and smiling once fed
        SlimeFace.Palette pal = SlimeFace.Palette.forSpecies(sp);
        java.util.List<float[]> quads = SlimeFace.build(face, pal, s.distSq > 24.0D * 24.0D, shape == SlimeBodyMesh.Shape.SABER, false);
        final float lift = shape == SlimeBodyMesh.Shape.SABER ? 0.6F : 0.0F;
        SlimeFace.Surface surface = (fx, fy, dz, out) -> SlimeBodyMesh.facePoint(fx, fy, dz + lift, shellP, shape, out);
        collector.order(3).submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeFace.WHITE),
                (pose, vc) -> SlimeFace.emitLayers(pose, active ? vc : new StoneTintConsumer(vc, keep), light, quads,
                        SlimeFace.L_SHADE, SlimeFace.L_EYE, surface));
        poseStack.popPose();
    }

    /** Multiplies colours toward a hue by {@code amount} (an idle statue's faint colour of its slime). */
    private static final class HueTint implements com.mojang.blaze3d.vertex.VertexConsumer {
        private final com.mojang.blaze3d.vertex.VertexConsumer d;
        private final float r, g, b;

        HueTint(com.mojang.blaze3d.vertex.VertexConsumer d, float[] hue, float amount) {
            this.d = d;
            float max = Math.max(1e-3F, Math.max(hue[0], Math.max(hue[1], hue[2])));
            this.r = 1 + (hue[0] / max - 1) * amount;
            this.g = 1 + (hue[1] / max - 1) * amount;
            this.b = 1 + (hue[2] / max - 1) * amount;
        }

        @Override public com.mojang.blaze3d.vertex.VertexConsumer addVertex(float x, float y, float z) { d.addVertex(x, y, z); return this; }
        @Override public com.mojang.blaze3d.vertex.VertexConsumer setColor(int cr, int cg, int cb, int ca) {
            d.setColor(Math.round(cr * r), Math.round(cg * g), Math.round(cb * b), ca);
            return this;
        }
        @Override public com.mojang.blaze3d.vertex.VertexConsumer setColor(int argb) {
            return setColor((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF);
        }
        @Override public com.mojang.blaze3d.vertex.VertexConsumer setUv(float u, float v) { d.setUv(u, v); return this; }
        @Override public com.mojang.blaze3d.vertex.VertexConsumer setUv1(int u, int v) { d.setUv1(u, v); return this; }
        @Override public com.mojang.blaze3d.vertex.VertexConsumer setUv2(int u, int v) { d.setUv2(u, v); return this; }
        @Override public com.mojang.blaze3d.vertex.VertexConsumer setUv3(float u, float v) { d.setUv3(u, v); return this; }
        @Override public com.mojang.blaze3d.vertex.VertexConsumer setNormal(float x, float y, float z) { d.setNormal(x, y, z); return this; }
        @Override public com.mojang.blaze3d.vertex.VertexConsumer setLineWidth(float w) { d.setLineWidth(w); return this; }
    }
}
