package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.PortalSwitchBlock;
import com.pryuan.mcslime.block.PortalSwitchBlock.Lift;
import com.pryuan.mcslime.block.PortalSwitchBlockEntity;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.multiplayer.ClientLevel;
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
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 開關台：站著和藏著的時候整個是方塊模型（2026-12-25 重做，docs/art_spec_v7/labyrinth/build_rising_switch.py），這裡畫啟動的光；
 * 升降的時候，會動的那一組（柱座、立方體或球、前後圓鈕）和兩片蓋子也由這裡畫，圓洞底下的部分切掉。
 * <ul>
 *   <li>啟動動畫（30 tick）：圓鈕面閃白光；三圈粉紫光暈從圓鈕往外擴散（在圓鈕平面上）；頂上冒出白粉光柱，升到約 4 格再淡掉；地上一圈粉光漣漪。</li>
 *   <li>啟動後：圓鈕緩緩呼吸；沉下去、蓋子關上以後什麼都不亮。</li>
 * </ul>
 * 座標（1/16 格，原點在方塊底面中心）：圓鈕中心 (0, {@value #CY_PX}, 0) 前後，正面朝 +Z（facing south），依 facing 轉。
 */
public class PortalSwitchRenderer implements BlockEntityRenderer<PortalSwitchBlockEntity, PortalSwitchRenderer.RenderState> {
    private static final float PX = 1.0F / 16.0F;
    /** The button's centre height and its front plane, in px: the centre cube is the block above (16..32 px). */
    static final float CY_PX = 24.0F;
    private static final float RING_R = 5.8F;                         // px, the button's outer ring
    private static final float TOP = 2.0F;                            // blocks, the top of the cube
    private static final float ANIM = 30.0F;                          // the switch-on animation, in ticks
    /** The ring's light, from the top clockwise: yellow, orange, coral, pink, lilac, back to yellow. */
    private static final float[][] RAINBOW = {{1.0F, 0.88F, 0.48F}, {1.0F, 0.69F, 0.40F}, {1.0F, 0.56F, 0.60F},
            {0.90F, 0.56F, 0.94F}, {0.66F, 0.65F, 1.0F}, {1.0F, 0.88F, 0.48F}};

    /** px: how far each lid slides away under the flags, and how high the dark bottom of the hole lies (build_rising_switch.py SLIDE, pit). */
    private static final float SLIDE = 11.4F, PIT = 0.3F;

    /**
     * One kind of switch.
     *
     * @param parts  what its moving parts' names begin with
     * @param middle the buttons' middle over the floor, in px
     * @param front  how far a pressed button's front lies from the head's middle, in px
     */
    private record Look(String parts, Identifier off, Identifier on, float middle, float front) {
        static Look of(String style, float middle, float front) {
            String name = "portal_switch_" + style;
            return new Look(name + "_", PixelBoxes.blockTexture(name), PixelBoxes.blockTexture(name + "_on"), middle, front);
        }
    }

    private static final Look WHITE = Look.of("white", 24.0F, 9.0F), BRONZE = Look.of("bronze", 23.5F, 9.6F);

    public PortalSwitchRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public boolean on;
        public float age;      // ticks since it turned on (large when it was on before it loaded)
        public float time;
        public Direction facing = Direction.SOUTH;
        public Lift lift = Lift.UP;
        /** How far the head is down, in px, and how far the lids are open, from 0 to 1. */
        public float down, open;
        /** Whether it came to rest only just now, and may not be in the chunk's mesh yet. */
        public boolean settles;
        Look look = WHITE;
        public CardinalLighting shade = CardinalLighting.DEFAULT;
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
        s.look = st.is(McSlimeBlocks.LABYRINTH_PORTAL_SWITCH.get()) ? BRONZE : WHITE;
        s.lift = st.hasProperty(PortalSwitchBlock.LIFT) ? st.getValue(PortalSwitchBlock.LIFT) : Lift.UP;
        s.down = PortalSwitchBlockEntity.down(s.lift, be.ticks(partialTick));
        s.open = PortalSwitchBlockEntity.open(s.lift, be.ticks(partialTick));
        s.settles = be.settles();
        if (level instanceof ClientLevel cl) s.shade = cl.cardinalLighting();
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (s.lift.moves() || s.settles) moving(s, poseStack, collector);
        if (s.lift == Lift.DOWN) return;
        int light = s.lightCoords;
        int full = LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 15);
        int ov = OverlayTexture.NO_OVERLAY;
        float p = s.on ? Math.min(1.0F, s.age / ANIM) : 0.0F;   // 0..1 through the switch-on
        boolean anim = s.on && p < 1.0F;
        float breathe = 0.5F + 0.5F * (float) Math.sin(s.time * 0.08);
        float yRot = modelYRot(s.facing);
        int turns = Math.round(yRot / 90.0F) & 3;

        poseStack.pushPose();
        poseStack.translate(0.5, -s.down * PX, 0.5);
        poseStack.pushPose();
        poseStack.rotate(Axis.YP.rotationDegrees(-yRot));
        poseStack.scale(PX, PX, PX);

        poseStack.translate(0.0, s.look.middle - CY_PX, 0.0);

        // the standing switch itself is the block model; this draws only the light on top of it
        float sweep = Math.min(1.0F, p * 1.6F) * 360.0F;
        float flash = anim ? Math.max(0.0F, 1.0F - Math.abs(p - 0.35F) / 0.35F) : 0.0F;
        float lit = s.on ? (anim ? Math.min(1.0F, p * 2.0F) : 0.75F + 0.25F * breathe) : 0.0F;

        // on the buttons' planes: the white light and the halo rings spreading out
        if (s.on) {
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(SlimeBodyMesh.WHITE), (pose, vc) -> {
                for (int side = -1; side <= 1; side += 2) {
                    float z = side * (s.look.front + 0.16F);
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
                GuideBeaconRenderer.ring(pose, vc, 0.2F + s.down * PX, rad, 0.08F, 1.0F, 0.66F, 0.86F, 0.5F * (1.0F - p), full, ov);
            });
        }
        poseStack.popPose();
    }

    /** The head on its way, cut off at the bottom of the hole, and the two lids. Once at rest: a hair inside the block model that takes its place. */
    private static void moving(RenderState s, PoseStack poseStack, SubmitNodeCollector collector) {
        int colour = ARGB.gray(s.shade.byFace(Direction.UP)), light = s.lightCoords, glow = LightCoordsUtil.lightCoordsWithEmission(light, s.on ? 13 : 6);
        String on = s.on ? "_on" : "";
        PartModel head = PartModel.get(s.look.parts + "head" + on), ring = PartModel.get(s.look.parts + "light" + on);
        float floor = s.down + PIT;
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotate(Axis.YP.rotationDegrees(-modelYRot(s.facing)));
        poseStack.translate(0.0, -s.down * PX, 0.0);
        if (s.down < PortalSwitchBlockEntity.DEPTH) {
            poseStack.pushPose();
            if (s.settles) poseStack.scale(0.998F, 0.998F, 0.998F);
            poseStack.translate(-0.5, 0.0, -0.5);
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(s.on ? s.look.on : s.look.off), (pose, vc) -> {
                LabyrinthCopperGateRenderer.above(head, pose, vc, 1.0F, floor, colour, b -> light);
                LabyrinthCopperGateRenderer.above(ring, pose, vc, 1.0F, floor, colour, b -> glow);
            });
            poseStack.popPose();
        }
        poseStack.translate(-0.5, (s.down - (s.settles ? 0.03F : 0.0F)) * PX, -0.5);
        if (s.open < 1.0F) for (int side = -1; side <= 1; side += 2) {
            PartModel lid = PartModel.get(s.look.parts + (side > 0 ? "lid_front" : "lid_back"));
            poseStack.pushPose();
            poseStack.translate(0.0, 0.0, side * s.open * SLIDE * PX);
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(s.look.off), (pose, vc) -> LabyrinthCopperGateRenderer.above(lid, pose, vc, 1.0F, -16.0F, colour, b -> light));
            poseStack.popPose();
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
