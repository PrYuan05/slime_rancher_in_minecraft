package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.pryuan.mcslime.block.MapDataNodeBlock;
import com.pryuan.mcslime.block.MapDataNodeBlockEntity;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

/**
 * 地圖資料節點的浮空全息圖示（2026-12-11 第二版，使用者給的 SR2 實機截圖：「你把它改成這種形是可以嗎?」）。
 * SR2 的資料節點是一台貼地小裝置，上方浮著一個永遠面向玩家的圖示：粗亮的圓環、環內一張史萊姆笑臉、四周四個三角箭頭
 * （貼圖 textures/misc/map_node_hologram.png，畫法見 docs/art_spec_v7/story/paint_map_node_hologram.py）。
 * 未啟動：圖示上下輕輕浮動、微微呼吸，裝置鏡頭下方一圈淡淡的掃描環；啟動後圖示消失（和 SR2 一樣），只留鏡頭上一圈慢轉的綠光。
 */
public class MapDataNodeRenderer implements BlockEntityRenderer<MapDataNodeBlockEntity, MapDataNodeRenderer.RenderState> {
    public static final Identifier HOLOGRAM = Identifier.fromNamespaceAndPath("mcslime", "textures/misc/map_node_hologram.png");

    /** The icon's centre above the block's floor (the device itself is 6 px tall). */
    public static final double ICON_Y = 0.96;   // B: the icon sits just on the device, as in SR2 (user chose B over 1.45)
    /** Dev captures only: overrides {@link #ICON_Y} per node, to put two heights side by side. Null in play. */
    public static java.util.function.ToDoubleFunction<net.minecraft.core.BlockPos> devIconY;

    public MapDataNodeRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public float time;
        public boolean on;
        public double iconY = ICON_Y;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(MapDataNodeBlockEntity be) {
        var p = be.getBlockPos();
        return new AABB(p.getX() - 1, p.getY(), p.getZ() - 1, p.getX() + 2, p.getY() + 3, p.getZ() + 2);
    }

    @Override
    public void extractRenderState(MapDataNodeBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        Level level = be.getLevel();
        state.time = level == null ? 0 : (level.getGameTime() % 24000L) + partialTick;
        state.on = be.getBlockState().hasProperty(MapDataNodeBlock.UNLOCKED) && be.getBlockState().getValue(MapDataNodeBlock.UNLOCKED);
        state.iconY = devIconY == null ? ICON_Y : devIconY.applyAsDouble(be.getBlockPos());
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 15);
        int ov = OverlayTexture.NO_OVERLAY;
        float t = s.time;
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        if (s.on) {
            // unlocked: the icon is gone; a slow green ring turns just over the lens
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE), (pose, vc) -> {
                float rad = 0.16F + 0.03F * (float) Math.sin(t * 0.05);
                GuideBeaconRenderer.ring(pose, vc, 0.40F, rad, 0.03F, 0.55F, 0.95F, 0.55F, 0.55F, light, ov);
            });
        } else {
            // a faint scan ring rising off the lens toward the icon, every 2 s
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE), (pose, vc) -> {
                float ph = (t % 40.0F) / 40.0F;
                GuideBeaconRenderer.ring(pose, vc, 0.40F + ph * 0.6F, 0.10F + ph * 0.25F, 0.025F,
                        0.47F, 0.91F, 0.95F, 0.45F * (1.0F - ph), light, ov);
            });
            // the icon: a camera-facing square, bobbing and breathing a little
            float bob = (float) Math.sin(t * 0.06) * 0.05F;
            float half = 0.55F * (1.0F + 0.025F * (float) Math.sin(t * 0.11));
            poseStack.translate(0.0, s.iconY + bob, 0.0);
            poseStack.rotate(new Quaternionf().rotationYXZ(
                    (float) (-Math.PI / 180.0) * (camera.yRot - 180.0F), (float) (Math.PI / 180.0) * -camera.xRot, 0.0F));
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(HOLOGRAM), (pose, vc) -> {
                quad(pose, vc, -half, -half, half, half, light, ov);
            });
        }
        poseStack.popPose();
    }

    private static void quad(PoseStack.Pose pose, VertexConsumer vc, float x0, float y0, float x1, float y1, int light, int ov) {
        vc.addVertex(pose, x0, y1, 0).setColor(1F, 1F, 1F, 1F).setUv(0, 0).setOverlay(ov).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x0, y0, 0).setColor(1F, 1F, 1F, 1F).setUv(0, 1).setOverlay(ov).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x1, y0, 0).setColor(1F, 1F, 1F, 1F).setUv(1, 1).setOverlay(ov).setLight(light).setNormal(pose, 0, 0, 1);
        vc.addVertex(pose, x1, y1, 0).setColor(1F, 1F, 1F, 1F).setUv(1, 0).setOverlay(ov).setLight(light).setNormal(pose, 0, 0, 1);
    }
}
