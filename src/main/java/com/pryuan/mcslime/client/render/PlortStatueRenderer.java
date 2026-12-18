package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.PlortStatueBlock;
import com.pryuan.mcslime.block.PlortStatueBlockEntity;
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
 * The plort statue's slime, as in SR2: a grey stone likeness of the slime whose plort opens it (its body, ears,
 * wings, horns, tail and crystals, from the slime's own meshes) with two pale round eyes and a wide round mouth
 * holding a diamond-shaped socket, standing on the ground and facing the way the statue faces. Fed, it stays
 * stone: its plort sits in the socket, softly lit.
 */
public class PlortStatueRenderer implements BlockEntityRenderer<PlortStatueBlockEntity, PlortStatueRenderer.RenderState> {
    /** The statue's size against a living slime: it stands right on the ground, a little bigger than one. */
    private static final float SIZE = 1.15F;
    /** The face (mesh pixels, face coordinates): eyes and the mouth with its diamond socket. */
    private static final float EYE_X = 3.3F, EYE_Y = 2.4F, EYE_R = 1.2F, MOUTH_Y = -0.9F, MOUTH_R = 2.9F, SOCKET_R = 2.2F, HOLE_R = 1.6F;
    private static final Map<SlimeBodyMesh.Shape, SlimeBodyMesh.Frame> FRAMES = new EnumMap<>(SlimeBodyMesh.Shape.class);

    public PlortStatueRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public @Nullable SlimeSpecies species;
        public boolean active;
        public float yaw;
        public float scale = 1.0F;
        public float shiftX, shiftZ;
        public final net.minecraft.client.renderer.item.ItemStackRenderState plort = new net.minecraft.client.renderer.item.ItemStackRenderState();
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
        state.scale = be.getScale();
        state.shiftX = facing.getStepX() * be.getShift();
        state.shiftZ = facing.getStepZ() * be.getShift();
        state.plort.clear();
        if (state.active && state.species != null && be.getLevel() != null) {
            net.minecraft.world.item.Item item = com.pryuan.mcslime.registry.McSlimeItems.getPlortItem(state.species);
            if (item != null) net.minecraft.client.Minecraft.getInstance().getItemModelResolver().updateForTopItem(state.plort,
                    new net.minecraft.world.item.ItemStack(item), net.minecraft.world.item.ItemDisplayContext.FIXED, be.getLevel(), null, 0);
        }
        // the block is solid, so its own cell is dark: light the slime with the air it sits in
        if (be.getLevel() != null) state.lightCoords = LightCoordsUtil.getLightCoords(be.getLevel(), be.getBlockPos().above());
    }

    private static SlimeBodyMesh.Frame frame(SlimeBodyMesh.Shape shape) {
        return FRAMES.computeIfAbsent(shape, s -> new SlimeBodyMesh.Frame().compute(SlimeBodyMesh.Params.REST, SlimeBodyMesh.Params.REST, s));
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.species == null) return;
        poseStack.pushPose();
        if (s.shiftX != 0.0F || s.shiftZ != 0.0F) poseStack.translate(s.shiftX, 0.0, s.shiftZ);
        if (s.scale != 1.0F) {
            // a bigger statue (L6's avenue) grows from the middle of its block's floor
            poseStack.translate(0.5, 0.0, 0.5);
            poseStack.scale(s.scale, s.scale, s.scale);
            poseStack.translate(-0.5, 0.0, -0.5);
        }
        submitStatue(poseStack, collector, s.species, s.yaw, s.plort.isEmpty() ? null : s.plort, s.lightCoords);
        poseStack.popPose();
    }

    @Override
    public net.minecraft.world.phys.AABB getRenderBoundingBox(PlortStatueBlockEntity be) {
        var p = be.getBlockPos();
        double r = Math.max(1.0, be.getScale()) * 0.75;
        return new net.minecraft.world.phys.AABB(p.getX() + 0.5 - r, p.getY(), p.getZ() + 0.5 - r,
                p.getX() + 0.5 + r, p.getY() + 1.6 * Math.max(1.0, be.getScale()), p.getZ() + 0.5 + r);
    }

    /**
     * The statue in block space (0..1, standing on y 0, centred in x and z) facing {@code yaw}; shared by the block
     * and its inventory icon ({@link PlortStatueSpecialRenderer}). {@code plort}, when given, sits in the socket.
     */
    public static void submitStatue(PoseStack poseStack, SubmitNodeCollector collector, SlimeSpecies sp, float yaw,
                                    net.minecraft.client.renderer.item.@Nullable ItemStackRenderState plort, int light) {
        SlimeBodyMesh.Style style = SlimeBodyMesh.Style.forSpecies(sp, false);
        final SlimeBodyMesh.Shape shape = style.shape();
        SlimeBodyMesh.Frame frame = frame(shape);
        final SlimeBodyMesh.Params shellP = SlimeBodyMesh.Params.REST;
        final int overlay = OverlayTexture.NO_OVERLAY;

        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, 180.0F - yaw);
        float xz = SIZE * SlimeTraitMeshes.speciesScaleXZ(sp), y = SIZE * SlimeTraitMeshes.speciesScaleY(sp);
        poseStack.scale(xz / 16.0F, y / 16.0F, xz / 16.0F);

        // the body, carved in grey stone
        collector.order(0).submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeSkillVisuals.STONE_TEX),
                (pose, vc) -> SlimeBodyMesh.emitShell(pose, new StoneTintConsumer(vc, 0), frame, light, overlay));
        if (style.hasHoneycombCrown()) {
            collector.order(2).submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE),
                    (pose, vc) -> SlimeBodyMesh.emitHoneycombCrown(pose, new StoneTintConsumer(vc, 0), shellP, light, overlay));
        }
        // its ears, wings, horns, tail, crystals ... from the slime's own trait meshes, in the same stone
        SlimeTraitMeshes.nextStatue = 1.0F;
        SlimeTraitMeshes.submitAll(collector, poseStack, sp, null, false, false, shellP, 0.0F, 0.0F, light, overlay, null);

        // the face: two pale round eyes, a wide dark mouth and the diamond socket the plort fits in
        final float lift = shape == SlimeBodyMesh.Shape.SABER ? 0.06F : 0.0F;
        collector.order(3).submitCustomGeometry(poseStack, RenderTypes.entityCutout(SlimeBodyMesh.WHITE), (pose, vc) -> {
            for (int side : new int[]{-1, 1}) {
                disc(pose, vc, shape, shellP, side * EYE_X, EYE_Y, EYE_R * 1.2F, EYE_R, 0.06F + lift, 20, 0.36F, 0.37F, 0.40F, light);   // the eye's carved rim
                disc(pose, vc, shape, shellP, side * EYE_X, EYE_Y, EYE_R, EYE_R * 0.84F, 0.10F + lift, 20, 0.86F, 0.87F, 0.90F, light);
            }
            disc(pose, vc, shape, shellP, 0, MOUTH_Y, MOUTH_R, MOUTH_R * 0.9F, 0.06F + lift, 28, 0.15F, 0.15F, 0.17F, light);
            disc(pose, vc, shape, shellP, 0, MOUTH_Y, SOCKET_R, SOCKET_R, 0.10F + lift, 4, 0.58F, 0.59F, 0.63F, light);   // the socket's rim
            disc(pose, vc, shape, shellP, 0, MOUTH_Y, HOLE_R, HOLE_R, 0.14F + lift, 4, 0.08F, 0.08F, 0.10F, light);
        });

        // fed: the plort sits in the socket, softly lit
        if (plort != null) {
            float[] m = new float[3];
            SlimeBodyMesh.facePoint(0, MOUTH_Y, 0.15F + lift, shellP, shape, m);
            poseStack.pushPose();
            poseStack.translate(m[0], m[1], m[2]);
            poseStack.rotateDegrees(Axis.ZP, 45.0F);   // the plort turned point-down, like the diamond socket
            poseStack.scale(5.2F, 5.2F, 5.2F);
            plort.submit(poseStack, collector, LightCoordsUtil.lightCoordsWithEmission(light, 10), overlay, 0);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    /**
     * A flat ellipse (n = 4: a diamond) laid on the body's face at face coordinates (cx, cy), {@code dz} out from the
     * surface, as a fan of quads in one colour.
     */
    private static void disc(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer vc, SlimeBodyMesh.Shape shape,
                             SlimeBodyMesh.Params p, float cx, float cy, float rx, float ry, float dz, int n,
                             float r, float g, float b, int light) {
        float[] c = new float[3], a = new float[3], q = new float[3], nOut = new float[3];
        SlimeBodyMesh.facePoint(cx, cy, dz, p, shape, c);
        SlimeBodyMesh.facePoint(cx, cy, dz + 1, p, shape, nOut);
        float nx = nOut[0] - c[0], ny = nOut[1] - c[1], nz = nOut[2] - c[2];
        float phase = n == 4 ? 0 : (float) Math.PI / n;
        for (int i = 0; i < n; i++) {
            double t0 = phase + 2 * Math.PI * i / n, t1 = phase + 2 * Math.PI * (i + 1) / n;
            SlimeBodyMesh.facePoint(cx + rx * (float) Math.sin(t0), cy + ry * (float) Math.cos(t0), dz, p, shape, a);
            SlimeBodyMesh.facePoint(cx + rx * (float) Math.sin(t1), cy + ry * (float) Math.cos(t1), dz, p, shape, q);
            // a triangle as a quad (its last corner doubled), wound both ways so culling keeps the outward one
            for (float[] v : new float[][]{c, q, a, a, c, a, q, q}) {
                vc.addVertex(pose, v[0], v[1], v[2]).setColor(r, g, b, 1.0F).setUv(0.5F, 0.5F)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, nx, ny, nz);
            }
        }
    }
}
