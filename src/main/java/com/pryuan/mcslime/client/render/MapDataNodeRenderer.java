package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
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
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 地圖資料節點的全息投影（使用者 2026-12-10：「地圖資料節點(可以參考遊戲內開啟地圖或者是故事線的漂浮信標)」）：石座上方
 * 浮著一顆緩慢旋轉的全息菱形晶體（和 {@link GuideBeaconRenderer} 同一套：半透明外殼＋亮核），下面一片轉動的地圖圓盤
 * （三圈細環＝等高線），一圈掃描環在晶體上下滑動。未啟動：灰青、暗、慢；啟動後：青光加金核、亮，並往上一道短光柱。
 */
public class MapDataNodeRenderer implements BlockEntityRenderer<MapDataNodeBlockEntity, MapDataNodeRenderer.RenderState> {
    public MapDataNodeRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public float time;
        public boolean on;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(MapDataNodeBlockEntity be) {
        var p = be.getBlockPos();
        return new AABB(p.getX() - 1, p.getY(), p.getZ() - 1, p.getX() + 2, p.getY() + 12, p.getZ() + 2);
    }

    @Override
    public void extractRenderState(MapDataNodeBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        Level level = be.getLevel();
        state.time = level == null ? 0 : (level.getGameTime() % 24000L) + partialTick;
        state.on = be.getBlockState().hasProperty(MapDataNodeBlock.UNLOCKED) && be.getBlockState().getValue(MapDataNodeBlock.UNLOCKED);
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 15);
        int ov = OverlayTexture.NO_OVERLAY;
        float t = s.time;
        boolean on = s.on;
        // locked: a dim grey-teal; unlocked: bright teal with a gold core (the top ring's glow colours)
        float r = on ? 0.35F : 0.45F, g = on ? 0.92F : 0.62F, b = on ? 0.86F : 0.70F;
        float speed = on ? 1.0F : 0.4F, glow = on ? 1.0F : 0.55F;
        float bob = (float) Math.sin(t * 0.06) * 0.06F;
        float cy = 1.55F + bob;
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentCull(SlimeBodyMesh.WHITE), (pose, vc) -> {
            float spin = t * 0.03F * speed;
            // the diamond crystal: translucent shell and bright core
            GuideBeaconRenderer.octahedron(pose, vc, 0, cy, 0, 0.30F, 0.42F, spin, r, g, b, 0.34F * glow + 0.08F, light, ov);
            GuideBeaconRenderer.octahedron(pose, vc, 0, cy, 0, 0.12F, 0.18F, -spin * 1.6F,
                    on ? 1.0F : 0.75F, on ? 0.86F : 0.82F, on ? 0.48F : 0.86F, 0.9F * glow, light, ov);
            // the map disc: three contour rings turning slowly just over the capital
            for (int k = 0; k < 3; k++) {
                float rad = 0.18F + k * 0.17F + 0.02F * (float) Math.sin(t * 0.04 * speed + k);
                GuideBeaconRenderer.ring(pose, vc, 1.02F + k * 0.005F, rad, 0.035F, r, g, b, (0.45F - k * 0.1F) * glow, light, ov);
            }
            // a scan ring sliding up and down the crystal
            float ph = (t * 0.015F * speed) % 1.0F;
            float sy = cy - 0.42F + ph * 0.84F;
            float sr = 0.30F * (1.0F - Math.abs(ph - 0.5F) * 2.0F) + 0.05F;
            GuideBeaconRenderer.ring(pose, vc, sy, sr, 0.03F, r, g, b, 0.5F * glow, light, ov);
            // unlocked: a short light column over the crystal
            if (on) GuideBeaconRenderer.beam(pose, vc, cy + 0.45F, 9.0F, 0.07F, r, g, b, 0.35F, light, ov);
        });
        poseStack.popPose();
    }
}
