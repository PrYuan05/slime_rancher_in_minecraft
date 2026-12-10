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

/**
 * 開關台啟動的光（材質 session 2026-12-11，照 SR2 實機：docs/collab/reference_sr2_switch/）。
 * <ul>
 *   <li>啟動動畫（約 1.5 秒）：圓環的凹槽從頂端順時針亮起一圈黃→橘→粉→紫的彩虹光帶；鏡面中心一道白光往外擴到整面；
 *       三圈粉紫光暈在鏡面的平面上往外擴散淡出，地上一圈粉光漣漪。</li>
 *   <li>啟動後：彩虹光帶和鏡面的白光緩緩呼吸。</li>
 * </ul>
 * 座標：鏡面朝 +Z（facing=south），中心在 (8, 22) px，正面 z = 9 px；依 facing 轉，和 blockstate 的模型一致。
 */
public class PortalSwitchRenderer implements BlockEntityRenderer<PortalSwitchBlockEntity, PortalSwitchRenderer.RenderState> {
    private static final float PX = 1.0F / 16.0F;
    private static final float CY = 22 * PX, FRONT = 1.15F * PX;      // the mirror's centre height and front plane (z from the block centre)
    private static final float ANIM = 30.0F;                          // the switch-on animation, in ticks
    /** The groove's light, from the top clockwise: yellow, orange, coral, pink, lilac, back to yellow. */
    private static final float[][] RAINBOW = {{1.0F, 0.84F, 0.36F}, {1.0F, 0.68F, 0.37F}, {1.0F, 0.56F, 0.53F},
            {1.0F, 0.55F, 0.79F}, {0.79F, 0.61F, 1.0F}, {1.0F, 0.84F, 0.36F}};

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
        return new AABB(p.getX() - 2, p.getY(), p.getZ() - 2, p.getX() + 3, p.getY() + 3, p.getZ() + 3);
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
        float breathe = 0.5F + 0.5F * (float) Math.sin(s.time * 0.08);
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotate(Axis.YP.rotationDegrees(-modelYRot(s.facing)));
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE), (pose, vc) -> {
            // the rainbow band in the groove, sweeping round from the top during the switch-on
            float sweep = Math.min(1.0F, p * 1.6F) * 360.0F;
            float bandA = p < 1.0F ? 0.95F : 0.55F + 0.25F * breathe;
            annulus(pose, vc, 5.35F * PX, 6.65F * PX, FRONT + 0.02F * PX, 0.0F, sweep, true, 1, 1, 1, bandA, light, ov);
            // the mirror's white light: a flash spreading from the middle, then a soft glow
            float grow = Math.min(1.0F, p * 2.2F);
            float flash = p < 1.0F ? 0.85F * (1.0F - Math.max(0.0F, p - 0.45F) / 0.55F) + 0.25F : 0.18F + 0.12F * breathe;
            disc(pose, vc, 5.0F * PX * grow, FRONT - 0.95F * PX, 1.0F, 0.98F, 0.96F, flash, light, ov);
            disc(pose, vc, 2.2F * PX * grow, FRONT - 0.9F * PX, 1.0F, 1.0F, 1.0F, Math.min(1.0F, flash + 0.2F), light, ov);
            // pink-violet halo ripples spreading out in the mirror's plane during the switch-on
            if (p < 1.0F) {
                for (int k = 0; k < 3; k++) {
                    float q = (p * 1.4F) - k * 0.22F;
                    if (q <= 0.0F || q >= 1.0F) continue;
                    float rad = (7.0F + q * 13.0F) * PX;
                    float a = 0.55F * (1.0F - q);
                    annulus(pose, vc, rad, rad + 1.3F * PX, FRONT + 0.05F * PX, 0.0F, 360.0F, false, 0.96F, 0.62F, 0.95F, a, light, ov);
                }
            }
        });
        // a pink ripple on the ground under it during the switch-on
        if (p < 1.0F) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE), (pose, vc) -> {
                float rad = 0.45F + p * 1.6F;
                GuideBeaconRenderer.ring(pose, vc, 0.14F, rad, 0.05F, 1.0F, 0.66F, 0.86F, 0.5F * (1.0F - p), light, ov);
            });
        }
        poseStack.popPose();
    }

    /** The blockstate's y rotation for a facing (the model's mirror faces south). */
    static float modelYRot(Direction facing) {
        return switch (facing) {
            case WEST -> 90.0F;
            case NORTH -> 180.0F;
            case EAST -> 270.0F;
            default -> 0.0F;
        };
    }

    /**
     * A flat ring in the mirror's plane (around the mirror's centre), from angle a0 to a1 measured clockwise from the top as
     * seen from the front; rainbow colours it by angle, otherwise it takes (r, g, b).
     */
    private static void annulus(PoseStack.Pose pose, VertexConsumer vc, float rIn, float rOut, float z, float a0, float a1,
                                boolean rainbow, float r, float g, float b, float a, int light, int ov) {
        int segs = 48;
        for (int i = 0; i < segs; i++) {
            float t0 = i * 360.0F / segs, t1 = (i + 1) * 360.0F / segs;
            if (t0 >= a1 || t1 <= a0) continue;
            t1 = Math.min(t1, a1);
            float[] c0 = rainbow ? hue(t0) : new float[]{r, g, b};
            float[] c1 = rainbow ? hue(t1) : new float[]{r, g, b};
            float x0 = sin(t0), y0 = cos(t0), x1 = sin(t1), y1 = cos(t1);
            vert(vc, pose, x0 * rOut, CY + y0 * rOut, z, c0, a, light, ov);
            vert(vc, pose, x0 * rIn, CY + y0 * rIn, z, c0, a, light, ov);
            vert(vc, pose, x1 * rIn, CY + y1 * rIn, z, c1, a, light, ov);
            vert(vc, pose, x1 * rOut, CY + y1 * rOut, z, c1, a, light, ov);
        }
    }

    /** A flat disc in the mirror's plane, brighter in the middle (a fan of quads). */
    private static void disc(PoseStack.Pose pose, VertexConsumer vc, float rad, float z, float r, float g, float b, float a, int light, int ov) {
        if (rad <= 0.0F || a <= 0.0F) return;
        int segs = 32;
        float[] c = {r, g, b};
        for (int i = 0; i < segs; i++) {
            float t0 = i * 360.0F / segs, t1 = (i + 1) * 360.0F / segs;
            vert(vc, pose, 0, CY, z, c, a, light, ov);
            vert(vc, pose, sin(t0) * rad, CY + cos(t0) * rad, z, c, a * 0.35F, light, ov);
            vert(vc, pose, sin(t1) * rad, CY + cos(t1) * rad, z, c, a * 0.35F, light, ov);
            vert(vc, pose, 0, CY, z, c, a, light, ov);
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
