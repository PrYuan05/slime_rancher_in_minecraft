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

    // 蜂巢的蜜（吊點在 (8, 22, 8)），像素座標
    private static final int[][] HIVE_HONEY = {
            {3, 8, 3, 13, 11, 13}, {4, 6, 6, 5, 8, 7}, {11, 5, 9, 12, 8, 10}, {7, 3, 7, 9, 6, 9}, {2, 9, 8, 3, 14, 10}};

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
        return hanging ? new AABB(p.getX(), p.getY() - 1, p.getZ(), p.getX() + 1, p.getY() + 1, p.getZ() + 1)
                : new AABB(p.getX(), p.getY(), p.getZ(), p.getX() + 1, p.getY() + 2, p.getZ() + 1);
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
            // 泡泡：4 顆 3 px 泡泡從口內往上飄到第二格頂端，左右輕晃
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(tex), (pose, vc) -> {
                for (int i = 0; i < 4; i++) {
                    float cycle = (t * 5.0F + i * 6.5F + s.phase * 3.0F) % 26.0F;
                    int y = 5 + (int) cycle;
                    int dx = Math.round(Mth.sin(t * 2.0F + i * 1.7F) * 1.5F);
                    int dz = Math.round(Mth.cos(t * 1.6F + i * 2.3F) * 1.5F);
                    int x0 = 6 + dx + (i % 2 == 0 ? -1 : 1), z0 = 6 + dz + (i < 2 ? -1 : 1);
                    PixelBoxes.box(pose, vc, x0, y, z0, x0 + 3, y + 3, z0 + 3, light, frame, frames, 0xCCFFFFFF);
                }
            });
            return;
        }
        // 液柱：高度在 21～27 px 之間起伏（整數像素，保持像素格）
        int top = 24 + Math.round(Mth.sin(t * 1.6F + s.phase) * 3.0F);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(tex), (pose, vc) -> {
            PixelBoxes.box(pose, vc, 6, 5, 6, 10, top, 10, light, frame, frames, LIQUID);
            // 傘狀水花：頂蓋＋四面往下垂的水幕
            PixelBoxes.box(pose, vc, 4, top, 4, 12, top + 2, 12, light, frame, frames, LIQUID);
            int curtain = top - 4;
            PixelBoxes.box(pose, vc, 3, curtain, 3, 4, top + 1, 13, light, frame, frames, 0xB3FFFFFF);
            PixelBoxes.box(pose, vc, 12, curtain, 3, 13, top + 1, 13, light, frame, frames, 0xB3FFFFFF);
            PixelBoxes.box(pose, vc, 4, curtain, 3, 12, top + 1, 4, light, frame, frames, 0xB3FFFFFF);
            PixelBoxes.box(pose, vc, 4, curtain, 12, 12, top + 1, 13, light, frame, frames, 0xB3FFFFFF);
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
                    int y = 2 - Math.round((cycle - 0.55F) / 0.45F * 6.0F);
                    if (y >= -3) PixelBoxes.box(pose, vc, 7, y, 7, 9, y + 2, 9, glow, frame, frames, OPAQUE);
                } else if (cycle > 0.25F) {
                    PixelBoxes.box(pose, vc, 7, 2, 7, 9, 3, 9, glow, frame, frames, OPAQUE);
                }
            });
        }
        poseStack.popPose();
    }
}
