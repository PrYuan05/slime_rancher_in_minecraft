package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.ResourceNodeBlock;
import com.pryuan.mcslime.block.ResourceNodeBlock.NodeKind;
import com.pryuan.mcslime.block.ResourceNodeBlock.NodeResource;
import com.pryuan.mcslime.block.ResourceNodeBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * 資源節點會動的部分（照 SR2 遊戲模型，參考圖 docs/collab/models_review/sr2_nodes_reference.png）：
 * <ul>
 *   <li>間歇泉：液柱從口內噴到第二格，高度起伏，頂端散成傘狀水花；夢泡泡改成一顆顆泡泡往上飄。</li>
 *   <li>蜂巢：吊在樹枝下（{@code hanging=true}，主要的樣子）或木架上的條紋蜂巢輕輕擺動；充能時外面裹著蜜，底下有蜜滴落下。
 *       吊掛時整個蜂巢往下移 {@value #HANG_DROP} px：吊點從木架的 y=22 變成主格 y=12（柄的下端，柄在烘焙模型裡）。</li>
 * </ul>
 * 幾何和烘焙模型同一套像素格（16 texel／格），座標與 docs/art_spec_v7/models/rebuild_resource_nodes.py 一致；
 * 蜂巢本體讀那支腳本輸出的零件模型（{@link PartModel}）。
 * 礦物節點不需要畫東西（晶體閃爍靠 .mcmeta，閃光靠方塊的 animateTick 粒子）。
 */
public class ResourceNodeRenderer implements BlockEntityRenderer<ResourceNodeBlockEntity, ResourceNodeRenderer.RenderState> {
    /** 蜂巢本體：工法 H 打包的零件（models/part/resource_node_hive_body.json，rebuild_resource_nodes.py 產生）。 */
    private static final Identifier HIVE_BODY_TEX = PixelBoxes.blockTexture("resource_node_hive_body");
    private static final int OPAQUE = 0xFFFFFFFF;
    private static final int LIQUID = 0xE6FFFFFF;
    /** 吊掛時蜂巢往下移的像素（吊點 22 → 12）。 */
    public static final int HANG_DROP = 10;

    // 蜂巢的蜜（吊點在 (8, 22, 8)），像素座標；和 docs/art_spec_v7/models/rebuild_resource_nodes.py 的 HIVE_HONEY 一致
    // （2026-12-10 蜂巢照 SR2 放大到 20 px 寬）
    private static final int[][] HIVE_HONEY = {
            {-2, 5, -2, 18, 8, 18}, {0, 2, 4, 2, 5, 6}, {14, 1, 10, 16, 5, 12}, {6, -2, 6, 10, 2, 10}, {-3, 7, 8, -2, 12, 12}};

    public ResourceNodeRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public NodeKind kind = NodeKind.MINERAL;
        public boolean charged;
        public NodeResource resource = NodeResource.UNSET;
        public float time;
        public float phase;
        public boolean hanging;
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public AABB getRenderBoundingBox(ResourceNodeBlockEntity be) {
        var p = be.getBlockPos();
        boolean hanging = be.getBlockState().hasProperty(ResourceNodeBlock.HANGING) && be.getBlockState().getValue(ResourceNodeBlock.HANGING);
        // 外觀凸出到鄰格：間歇泉外殼 2 格寬、水花到約 2.2 格高；蜂巢 1.25 格寬，吊掛時往下垂到下一格
        if (be.getBlockState().getBlock() instanceof ResourceNodeBlock n && n.getKind() == NodeKind.GEYSER) {
            return new AABB(p.getX() - 0.5, p.getY(), p.getZ() - 0.5, p.getX() + 1.5, p.getY() + 2.5, p.getZ() + 1.5);
        }
        return hanging ? new AABB(p.getX() - 0.25, p.getY() - 1, p.getZ() - 0.25, p.getX() + 1.25, p.getY() + 1, p.getZ() + 1.25)
                : new AABB(p.getX() - 0.25, p.getY(), p.getZ() - 0.25, p.getX() + 1.25, p.getY() + 2, p.getZ() + 1.25);
    }

    @Override
    public int getViewDistance() { return 64; }

    @Override
    public void extractRenderState(ResourceNodeBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        BlockState bs = be.getBlockState();
        state.kind = bs.getBlock() instanceof ResourceNodeBlock n ? n.getKind() : NodeKind.MINERAL;
        state.charged = bs.hasProperty(ResourceNodeBlock.CHARGED) && bs.getValue(ResourceNodeBlock.CHARGED);
        state.resource = bs.hasProperty(ResourceNodeBlock.RESOURCE) ? bs.getValue(ResourceNodeBlock.RESOURCE) : NodeResource.UNSET;
        state.hanging = bs.hasProperty(ResourceNodeBlock.HANGING) && bs.getValue(ResourceNodeBlock.HANGING);
        long gt = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        state.time = (gt % 72000L + partialTick) / 20.0F;
        state.phase = (float) ((be.getBlockPos().asLong() * 0x9E3779B97F4A7C15L >>> 40) & 0xFF) / 255.0F * Mth.TWO_PI;
    }

    @Override
    public void submit(RenderState state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        switch (state.kind) {
            case GEYSER -> { if (state.charged) submitGeyser(state, poseStack, collector); }
            case HIVE -> submitHive(state, poseStack, collector);
            default -> { }
        }
    }

    private static Identifier resTexture(NodeResource res, String fallback) {
        return PixelBoxes.blockTexture(res == NodeResource.UNSET ? fallback : "node_res_" + res.getSerializedName());
    }

    /** 動畫條往上捲（液柱往上噴）：每 2 tick 換一格。 */
    private static int frameUp(Identifier tex, float time) {
        int n = PixelBoxes.frames(tex);
        int f = (int) (time * 10.0F) % n;
        return n - 1 - f;
    }

    private void submitGeyser(RenderState s, PoseStack poseStack, SubmitNodeCollector collector) {
        Identifier tex = resTexture(s.resource, "sr2_part_cyan_glow");
        int frames = PixelBoxes.frames(tex);
        int frame = frameUp(tex, s.time);
        int light = LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 10);
        float t = s.time;
        if (s.resource == NodeResource.DREAM_BUBBLE) {
            // SR2 的夢幻泡泡是扁平寬池（2.55 × 0.6 格）：8 顆 3 px 泡泡在整個池面上冒出、飄到外殼上方約 0.6 格就破
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(tex), (pose, vc) -> {
                for (int i = 0; i < 8; i++) {
                    float cycle = (t * 3.0F + i * 1.9F + s.phase * 3.0F) % 12.0F;
                    int y = 5 + (int) cycle;
                    int dx = Math.round(Mth.sin(t * 1.4F + i * 1.7F) * 1.0F);
                    int x0 = 3 + (i * 5) % 8 + dx, z0 = 3 + (i * 3 + 1) % 8;
                    PixelBoxes.box(pose, vc, x0, y, z0, x0 + 3, y + 3, z0 + 3, light, frame, frames, 0xCCFFFFFF);
                }
            });
            return;
        }
        if (s.resource == NodeResource.PERFECT_SNOWFLAKE) {
            // SR2 的完美雪花是平放在池上的大雪花（約 4 格寬，這裡收在 2.75 格內）：六支 2 px 寬的臂，每支兩對側枝，慢慢轉
            poseStack.pushPose();
            poseStack.translate(0.5, 0.0, 0.5);
            poseStack.rotateDegrees(Axis.YP, t * 6.0F + s.phase * 57.3F);
            poseStack.translate(-0.5, 0.0, -0.5);
            for (int arm = 0; arm < 6; arm++) {
                poseStack.pushPose();
                poseStack.translate(0.5, 0.0, 0.5);
                poseStack.rotateDegrees(Axis.YP, arm * 60.0F);
                poseStack.translate(-0.5, 0.0, -0.5);
                collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(tex), (pose, vc) -> {
                    PixelBoxes.box(pose, vc, 7, 6, 8, 9, 7, 30, light, frame, frames, LIQUID);
                    PixelBoxes.box(pose, vc, 9, 6, 15, 13, 7, 17, light, frame, frames, LIQUID);
                    PixelBoxes.box(pose, vc, 3, 6, 15, 7, 7, 17, light, frame, frames, LIQUID);
                    PixelBoxes.box(pose, vc, 9, 6, 22, 12, 7, 24, light, frame, frames, LIQUID);
                    PixelBoxes.box(pose, vc, 4, 6, 22, 7, 7, 24, light, frame, frames, LIQUID);
                });
                poseStack.popPose();
            }
            poseStack.popPose();
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(tex), (pose, vc) ->
                    PixelBoxes.box(pose, vc, 5, 5, 5, 11, 8, 11, light, frame, frames, LIQUID));
            return;
        }
        // 液柱（SR2 噴口約 2.2 格高）：頂端在 30～36 px 之間起伏（整數像素，保持像素格）
        int top = 33 + Math.round(Mth.sin(t * 1.6F + s.phase) * 3.0F);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(tex), (pose, vc) -> {
            PixelBoxes.box(pose, vc, 5, 5, 5, 11, top, 11, light, frame, frames, LIQUID);
            // 噴口頂：8 px 寬的水冠＋4 px 尖；四周 8 顆水滴從頂端往外落回池裡（SR2 噴口的水花約 1.1～1.65 格寬）
            PixelBoxes.box(pose, vc, 4, top, 4, 12, top + 2, 12, light, frame, frames, LIQUID);
            PixelBoxes.box(pose, vc, 6, top + 2, 6, 10, top + 4, 10, light, frame, frames, LIQUID);
            for (int i = 0; i < 8; i++) {
                float cyc = (t * 0.9F + i * 0.125F + s.phase) % 1.0F;
                double ang = i * Math.PI / 4.0 + 0.3;
                float r = 4.0F + cyc * 7.0F;                                  // 往外飛
                int dy = Math.round(cyc * cyc * (top - 6));                    // 越落越快
                int x0 = Math.round(7 + (float) Math.cos(ang) * r), z0 = Math.round(7 + (float) Math.sin(ang) * r);
                int y0 = top + 1 - dy;
                PixelBoxes.box(pose, vc, x0, y0, z0, x0 + 2, y0 + 2, z0 + 2, light, frame, frames, 0xCCFFFFFF);
            }
        });
    }

    private void submitHive(RenderState s, PoseStack poseStack, SubmitNodeCollector collector) {
        int light = s.lightCoords;
        float t = s.time;
        poseStack.pushPose();
        if (s.hanging) poseStack.translate(0.0, -HANG_DROP / 16.0, 0.0);
        // 以吊點為軸輕輕擺動（±3°）
        poseStack.translate(0.5, 22.0 / 16.0, 0.5);
        poseStack.rotateDegrees(Axis.XP, Mth.sin(t * 0.9F + s.phase) * 3.0F);
        poseStack.rotateDegrees(Axis.ZP, Mth.sin(t * 0.7F + s.phase * 1.3F) * 3.0F);
        poseStack.translate(-0.5, -22.0 / 16.0, -0.5);
        PartModel body = PartModel.get("resource_node_hive_body");
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(HIVE_BODY_TEX), (pose, vc) -> body.render(pose, vc, light, OPAQUE));
        if (s.charged) {
            Identifier tex = resTexture(s.resource, "node_res_wild_honey");
            int frames = PixelBoxes.frames(tex);
            int frame = (int) (t * 5.0F) % frames;   // 蜜慢慢往下流（動畫條本身是往下捲）
            int glow = LightCoordsUtil.lightCoordsWithEmission(light, 6);
            // 底下的蜜滴：慢慢長大後落下（每 3 秒一滴）
            float cycle = (t / 3.0F + s.phase) % 1.0F;
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(tex), (pose, vc) -> {
                for (int[] b : HIVE_HONEY) PixelBoxes.box(pose, vc, b[0], b[1], b[2], b[3], b[4], b[5], glow, frame, frames, OPAQUE);
                if (cycle > 0.55F) {
                    int y = -4 - Math.round((cycle - 0.55F) / 0.45F * 6.0F);
                    if (y >= -9) PixelBoxes.box(pose, vc, 7, y, 7, 9, y + 2, 9, glow, frame, frames, OPAQUE);
                } else if (cycle > 0.25F) {
                    PixelBoxes.box(pose, vc, 7, -4, 7, 9, -2, 9, glow, frame, frames, OPAQUE);
                }
            });
        }
        poseStack.popPose();
    }
}
