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
 * 開關台（一比一，審查者 session 2026-12-11）：SR2 原始模型的石座與頸（4 px 大塊）加上一顆置中的 16 px 白石立方體
 * （取代原本的球，前後各一顆圓鈕），是方塊模型（大方塊元素、45° 斜放八角石座，貼圖取自 SR2 原貼圖）；這裡只畫啟動的光。
 * <ul>
 *   <li>關：紫粉石座、喇叭形頸、石球，前後各一顆粉色圓鈕；圓鈕外圈、刻溝、頸圈都是暗色。</li>
 *   <li>啟動動畫（30 tick）：圓鈕外圈從頂端順時針亮成彩虹；圓鈕面閃白光；三圈粉紫光暈從圓鈕往外擴散（在圓鈕平面上）；
 *       頸圈亮起；立方體頂冒出白粉光柱升到約 4 格再淡掉；地上一圈粉光漣漪。</li>
 *   <li>啟動後：彩虹外圈、刻溝、圓鈕緩緩呼吸。</li>
 * </ul>
 * 座標（1/16 格，原點在方塊底面中心）：圓鈕中心 (0, {@value #CY_PX}, ±{@value #FRONT_PX})，正面朝 +Z（facing south），依 facing 轉。
 */
public class PortalSwitchRenderer implements BlockEntityRenderer<PortalSwitchBlockEntity, PortalSwitchRenderer.RenderState> {
    private static final float PX = 1.0F / 16.0F;
    /** The button's centre height and its front plane, in px: the centre cube is the block above (16..32 px). */
    static final float CY_PX = 24.0F, FRONT_PX = 10.0F;
    private static final float RING_R = 5.8F;                         // px, the button's outer ring
    private static final float TOP = 2.0F;                            // blocks, the top of the cube
    private static final float ANIM = 30.0F;                          // the switch-on animation, in ticks
    /** The ring's light, from the top clockwise: yellow, orange, coral, pink, lilac, back to yellow. */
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
        return new AABB(p.getX() - 2, p.getY() - 1, p.getZ() - 2, p.getX() + 3, p.getY() + 7, p.getZ() + 3);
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
        int light = s.lightCoords;
        int full = LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 15);
        int ov = OverlayTexture.NO_OVERLAY;
        float p = s.on ? Math.min(1.0F, s.age / ANIM) : 0.0F;   // 0..1 through the switch-on
        boolean anim = s.on && p < 1.0F;
        float breathe = 0.5F + 0.5F * (float) Math.sin(s.time * 0.08);
        float yRot = modelYRot(s.facing);
        int turns = Math.round(yRot / 90.0F) & 3;

        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(-yRot));
        poseStack.scale(PX, PX, PX);

        // the switch itself is the block model (portal_switch_off/on); this draws only the light on top of it
        float sweep = Math.min(1.0F, p * 1.6F) * 360.0F;
        float flash = anim ? Math.max(0.0F, 1.0F - Math.abs(p - 0.35F) / 0.35F) : 0.0F;
        float lit = s.on ? (anim ? Math.min(1.0F, p * 2.0F) : 0.75F + 0.25F * breathe) : 0.0F;

        // on the buttons' planes: the white light and the halo rings spreading out
        if (s.on) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE), (pose, vc) -> {
                for (int side = -1; side <= 1; side += 2) {
                    float z = side * (FRONT_PX + 0.3F);
                    float a = anim ? 0.25F + 0.6F * flash : 0.18F + 0.1F * breathe;
                    disc(pose, vc, RING_R - 0.5F, z, side, 1.0F, 0.97F, 0.99F, a, full, ov);
                    if (!anim) continue;
                    for (int k = 0; k < 3; k++) {
                        float q = (p * 1.5F) - k * 0.25F;
                        if (q <= 0.0F || q >= 1.0F) continue;
                        float rad = RING_R + 1.0F + q * 26.0F;
                        annulus(pose, vc, rad, rad + 2.0F, z, side, 0.97F, 0.66F, 0.95F, 0.6F * (1.0F - q), full, ov);
                    }
                }
            });
        }
        poseStack.popPose();

        // the light beam rising off the top of the ball, then fading; the ripple on the ground
        if (anim) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE), (pose, vc) -> {
                float rise = Math.min(1.0F, Math.max(0.0F, (p - 0.15F) / 0.35F));
                float fade = 1.0F - Math.max(0.0F, (p - 0.6F) / 0.4F);
                float h = 4.0F * rise;
                beam(pose, vc, TOP - 0.1F, TOP - 0.1F + h, 3.0F * PX, 0.85F * fade, full, ov);
                beam(pose, vc, TOP - 0.1F, TOP - 0.1F + h * 0.85F, 6.0F * PX, 0.3F * fade, full, ov);
            });
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE), (pose, vc) -> {
                float rad = 1.6F + p * 2.0F;
                GuideBeaconRenderer.ring(pose, vc, 0.2F, rad, 0.08F, 1.0F, 0.66F, 0.86F, 0.5F * (1.0F - p), full, ov);
            });
        }
        poseStack.popPose();
    }

    private static int rgb(float[] c, float k) {
        return ((int) (Math.min(1F, c[0] * k) * 255) << 16) | ((int) (Math.min(1F, c[1] * k) * 255) << 8) | (int) (Math.min(1F, c[2] * k) * 255);
    }

    private static int mix(int a, int b, float t) {
        t = Math.max(0.0F, Math.min(1.0F, t));
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return (r << 16) | (g << 8) | bl;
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

    /** A flat ring round the button centre (0, CY_PX) in the plane z, facing +z (side 1) or -z (side -1); px units. */
    private static void annulus(PoseStack.Pose pose, VertexConsumer vc, float rIn, float rOut, float z, int side,
                                float r, float g, float b, float a, int light, int ov) {
        int segs = 48;
        float[] c = {r, g, b};
        for (int i = 0; i < segs; i++) {
            float t0 = i * 360.0F / segs, t1 = (i + 1) * 360.0F / segs;
            float x0 = sin(t0) * side, y0 = cos(t0), x1 = sin(t1) * side, y1 = cos(t1);
            vert(vc, pose, x0 * rOut, CY_PX + y0 * rOut, z, c, a, light, ov);
            vert(vc, pose, x0 * rIn, CY_PX + y0 * rIn, z, c, a, light, ov);
            vert(vc, pose, x1 * rIn, CY_PX + y1 * rIn, z, c, a, light, ov);
            vert(vc, pose, x1 * rOut, CY_PX + y1 * rOut, z, c, a, light, ov);
        }
    }

    /** A flat disc on the button, brighter in the middle; px units. */
    private static void disc(PoseStack.Pose pose, VertexConsumer vc, float rad, float z, int side, float r, float g, float b, float a, int light, int ov) {
        if (rad <= 0.0F || a <= 0.0F) return;
        int segs = 32;
        float[] c = {r, g, b};
        for (int i = 0; i < segs; i++) {
            float t0 = i * 360.0F / segs, t1 = (i + 1) * 360.0F / segs;
            vert(vc, pose, 0, CY_PX, z, c, a, light, ov);
            vert(vc, pose, sin(t0) * rad * side, CY_PX + cos(t0) * rad, z, c, a * 0.35F, light, ov);
            vert(vc, pose, sin(t1) * rad * side, CY_PX + cos(t1) * rad, z, c, a * 0.35F, light, ov);
            vert(vc, pose, 0, CY_PX, z, c, a, light, ov);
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
