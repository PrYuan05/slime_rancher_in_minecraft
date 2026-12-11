package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.PortalSwitchBlock;
import com.pryuan.mcslime.block.PortalSwitchBlockEntity;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/**
 * 開關台啟動的光（第二版，球體，材質 session 2026-12-12，照 SR2 實機：docs/collab/reference_sr2_switch/）。
 * <ul>
 *   <li>啟動動畫（30 tick）：銅環內緣從頂端順時針亮起一圈彩虹；球從中心亮成白光；
 *       三圈粉紫光暈從球往外擴散淡出（永遠面向鏡頭）；球頂冒出一道白粉光柱，升到約 4 格高再淡掉；地上一圈粉光漣漪。</li>
 *   <li>啟動後：彩虹內緣和球的白光緩緩呼吸。</li>
 * </ul>
 * 座標：球心在 (8, 18, 8) px，銅環在 z = 6..10 px（正面朝 +Z＝facing south），依 facing 轉，和 blockstate 的模型一致。
 */
public class PortalSwitchRenderer implements BlockEntityRenderer<PortalSwitchBlockEntity, PortalSwitchRenderer.RenderState> {
    private static final float PX = 1.0F / 16.0F;
    private static final float CY = 18 * PX, FRONT = 2.0F * PX;       // the ball's centre height and the ring's front plane
    private static final float BALL_R = 5.0F * PX;
    private static final float ANIM = 30.0F;                          // the switch-on animation, in ticks
    /** The ring's inner light, from the top clockwise: yellow, orange, coral, pink, lilac, back to yellow. */
    private static final float[][] RAINBOW = {{1.0F, 0.88F, 0.48F}, {1.0F, 0.69F, 0.40F}, {1.0F, 0.56F, 0.60F},
            {0.90F, 0.56F, 0.94F}, {0.66F, 0.65F, 1.0F}, {1.0F, 0.88F, 0.48F}};

    public PortalSwitchRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public boolean on;
        public float age;      // ticks since it turned on (large when it was on before it loaded)
        public float time;
        public Direction facing = Direction.SOUTH;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(PortalSwitchBlockEntity be) {
        var p = be.getBlockPos();
        return new AABB(p.getX() - 2, p.getY(), p.getZ() - 2, p.getX() + 3, p.getY() + 6, p.getZ() + 3);
    }

    @Override
    public void extractRenderState(PortalSwitchBlockEntity be, RenderState s, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, s, partialTick, cameraPos, crumblingOverlay);
        var st = be.getBlockState();
        s.on = st.hasProperty(PortalSwitchBlock.ACTIVE) && st.getValue(PortalSwitchBlock.ACTIVE);
        s.facing = st.hasProperty(PortalSwitchBlock.FACING) ? st.getValue(PortalSwitchBlock.FACING) : Direction.SOUTH;
        Level level = be.getLevel();
        long now = level == null ? 0 : level.getGameTime();
        s.time = (now % 24000L) + partialTick;
        s.age = be.activatedAt() < 0 ? 1000.0F : (now - be.activatedAt()) + partialTick;
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!s.on) return;
        int light = LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 15);
        int ov = OverlayTexture.NO_OVERLAY;
        float p = Math.min(1.0F, s.age / ANIM);                 // 0..1 through the switch-on
        boolean anim = p < 1.0F;
        float breathe = 0.5F + 0.5F * (float) Math.sin(s.time * 0.08);
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);

        // in the ring's plane: the rainbow on its inner edge, sweeping round from the top
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(-modelYRot(s.facing)));
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE), (pose, vc) -> {
            float sweep = Math.min(1.0F, p * 1.6F) * 360.0F;
            float bandA = anim ? 0.95F : 0.5F + 0.25F * breathe;
            annulus(pose, vc, 5.0F * PX, 6.4F * PX, FRONT + 0.03F * PX, 0.0F, sweep, true, 1, 1, 1, bandA, light, ov);
            annulus(pose, vc, 5.0F * PX, 6.4F * PX, -FRONT - 0.03F * PX, 0.0F, sweep, true, 1, 1, 1, bandA, light, ov);
        });
        poseStack.popPose();

        // facing the camera, round the ball: its white light, the halo rings spreading out
        poseStack.pushPose();
        poseStack.translate(0.0, CY, 0.0);
        poseStack.rotate(new Quaternionf().rotationYXZ(
                (float) (-Math.PI / 180.0) * (camera.yRot - 180.0F), (float) (Math.PI / 180.0) * -camera.xRot, 0.0F));
        poseStack.translate(0.0, 0.0, BALL_R + 0.2F * PX);   // just in front of the ball, toward the camera
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE), (pose, vc) -> {
            float grow = Math.min(1.0F, p * 2.5F);
            float flash = anim ? 0.9F * (1.0F - Math.max(0.0F, p - 0.4F) / 0.6F) + 0.3F : 0.3F + 0.15F * breathe;
            disc(pose, vc, (BALL_R + 2.5F * PX) * grow, 0.0F, 1.0F, 0.86F, 0.93F, flash * 0.6F, light, ov);
            disc(pose, vc, BALL_R * 0.75F * grow, 0.01F * PX, 1.0F, 0.99F, 0.98F, Math.min(1.0F, flash + 0.15F), light, ov);
            if (anim) {
                for (int k = 0; k < 3; k++) {
                    float q = (p * 1.5F) - k * 0.25F;
                    if (q <= 0.0F || q >= 1.0F) continue;
                    float rad = BALL_R + (2.0F + q * 18.0F) * PX;
                    annulus(pose, vc, rad, rad + 1.4F * PX, 0.02F * PX, 0.0F, 360.0F, false, 0.97F, 0.66F, 0.95F,
                            0.6F * (1.0F - q), light, ov, 0.0F);
                }
            }
        });
        poseStack.popPose();

        // the light beam rising off the top of the ball, then fading
        if (anim) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE), (pose, vc) -> {
                float rise = Math.min(1.0F, Math.max(0.0F, (p - 0.15F) / 0.35F));
                float fade = 1.0F - Math.max(0.0F, (p - 0.6F) / 0.4F);
                float h = 4.0F * rise;
                float y0 = CY + BALL_R * 0.6F;
                beam(pose, vc, y0, y0 + h, 1.6F * PX, 0.85F * fade, light, ov);
                beam(pose, vc, y0, y0 + h * 0.85F, 3.2F * PX, 0.3F * fade, light, ov);
            });
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE), (pose, vc) -> {
                float rad = 0.45F + p * 1.6F;
                GuideBeaconRenderer.ring(pose, vc, 0.14F, rad, 0.05F, 1.0F, 0.66F, 0.86F, 0.5F * (1.0F - p), light, ov);
            });
        }
        poseStack.popPose();
    }

    /** A square light column round the y axis from y0 to y1, white at the foot fading to pink and nothing at the top. */
    private static void beam(PoseStack.Pose pose, VertexConsumer vc, float y0, float y1, float half, float a, int light, int ov) {
        if (y1 <= y0 || a <= 0.0F) return;
        float[] foot = {1.0F, 0.97F, 0.98F}, top = {1.0F, 0.72F, 0.9F};
        float[][] c = {{-half, -half}, {half, -half}, {half, half}, {-half, half}};
        for (int i = 0; i < 4; i++) {
            float[] u = c[i], v = c[(i + 1) % 4];
            vert(vc, pose, u[0], y0, u[1], foot, a, light, ov);
            vert(vc, pose, v[0], y0, v[1], foot, a, light, ov);
            vert(vc, pose, v[0], y1, v[1], top, 0.0F, light, ov);
            vert(vc, pose, u[0], y1, u[1], top, 0.0F, light, ov);
        }
    }

    /** The blockstate's y rotation for a facing (the model's ring faces south). */
    static float modelYRot(Direction facing) {
        return switch (facing) {
            case WEST -> 90.0F;
            case NORTH -> 180.0F;
            case EAST -> 270.0F;
            default -> 0.0F;
        };
    }

    /**
     * A flat ring round (0, cy) in the local xy plane, from angle a0 to a1 measured clockwise from the top as
     * seen from the front; rainbow colours it by angle, otherwise it takes (r, g, b).
     */
    private static void annulus(PoseStack.Pose pose, VertexConsumer vc, float rIn, float rOut, float z, float a0, float a1,
                                boolean rainbow, float r, float g, float b, float a, int light, int ov) {
        annulus(pose, vc, rIn, rOut, z, a0, a1, rainbow, r, g, b, a, light, ov, CY);
    }

    private static void annulus(PoseStack.Pose pose, VertexConsumer vc, float rIn, float rOut, float z, float a0, float a1,
                                boolean rainbow, float r, float g, float b, float a, int light, int ov, float cy) {
        int segs = 48;
        for (int i = 0; i < segs; i++) {
            float t0 = i * 360.0F / segs, t1 = (i + 1) * 360.0F / segs;
            if (t0 >= a1 || t1 <= a0) continue;
            t1 = Math.min(t1, a1);
            float[] c0 = rainbow ? hue(t0) : new float[]{r, g, b};
            float[] c1 = rainbow ? hue(t1) : new float[]{r, g, b};
            float x0 = sin(t0), y0 = cos(t0), x1 = sin(t1), y1 = cos(t1);
            vert(vc, pose, x0 * rOut, cy + y0 * rOut, z, c0, a, light, ov);
            vert(vc, pose, x0 * rIn, cy + y0 * rIn, z, c0, a, light, ov);
            vert(vc, pose, x1 * rIn, cy + y1 * rIn, z, c1, a, light, ov);
            vert(vc, pose, x1 * rOut, cy + y1 * rOut, z, c1, a, light, ov);
        }
    }

    /** A flat disc round the local origin, brighter in the middle (a fan of quads). */
    private static void disc(PoseStack.Pose pose, VertexConsumer vc, float rad, float z, float r, float g, float b, float a, int light, int ov) {
        if (rad <= 0.0F || a <= 0.0F) return;
        int segs = 32;
        float[] c = {r, g, b};
        for (int i = 0; i < segs; i++) {
            float t0 = i * 360.0F / segs, t1 = (i + 1) * 360.0F / segs;
            vert(vc, pose, 0, 0, z, c, a, light, ov);
            vert(vc, pose, sin(t0) * rad, cos(t0) * rad, z, c, a * 0.35F, light, ov);
            vert(vc, pose, sin(t1) * rad, cos(t1) * rad, z, c, a * 0.35F, light, ov);
            vert(vc, pose, 0, 0, z, c, a, light, ov);
        }
    }

    private static float[] hue(float deg) {
        float f = (deg % 360.0F) / 360.0F * (RAINBOW.length - 1);
        int i = Math.min((int) f, RAINBOW.length - 2);
        float t = f - i;
        float[] a = RAINBOW[i], b = RAINBOW[i + 1];
        return new float[]{a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
    }

    private static float sin(float deg) {
        return (float) Math.sin(Math.toRadians(deg));
    }

    private static float cos(float deg) {
        return (float) Math.cos(Math.toRadians(deg));
    }

    private static void vert(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float[] c, float a, int light, int ov) {
        vc.addVertex(pose, x, y, z).setColor(c[0], c[1], c[2], a).setUv(0.5F, 0.5F).setOverlay(ov).setLight(light).setNormal(pose, 0, 0, 1);
    }
}
