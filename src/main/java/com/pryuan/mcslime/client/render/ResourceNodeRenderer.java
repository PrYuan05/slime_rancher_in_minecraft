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
 * 資源節點會動的部分。大小照 SR2 逐一量測（docs/art_spec_v7/models/sr2_node_reference.py，和礦物同一個換算 1 m ≈ 18.3 px）：
 * <ul>
 *   <li>間歇泉：噴口上方的鐘罩形液團（SR2 resourceNode_Spout，每 2 px 一層的半徑表），表面一圈圈往上的波紋，
 *       頂端微微起伏，水滴從鐘罩邊緣落回水窪；夢泡泡是一顆顆泡泡從深色池往上飄，完美雪花平放在池上慢慢轉。</li>
 *   <li>蜂巢：吊在樹枝下（{@code hanging=true}）或木架上，以頂梗為軸輕輕擺動；充能時下半截裹著蜜，底下的蜜絲慢慢長出一滴、落下。</li>
 * </ul>
 * 使用者 2026-12-10：「如果是水什麼的動畫可以再順一點」→ 位置、大小都用連續的小數（每一幀都移動一點），不再一格一格跳；
 * 方塊本身大小仍是整數 px，像素格不變。
 * 蜂巢本體讀 rebuild_resource_nodes.py 輸出的零件模型（{@link PartModel}，斜板有旋轉）。
 * 礦物節點不需要畫東西（晶體閃爍靠 .mcmeta，閃光靠方塊的 animateTick 粒子）。
 */
public class ResourceNodeRenderer implements BlockEntityRenderer<ResourceNodeBlockEntity, ResourceNodeRenderer.RenderState> {
    /** 蜂巢本體：工法 H 打包的零件（models/part/resource_node_hive_body.json，rebuild_resource_nodes.py 產生）。 */
    private static final Identifier HIVE_BODY_TEX = PixelBoxes.blockTexture("resource_node_hive_body");
    private static final int OPAQUE = 0xFFFFFFFF;
    private static final int LIQUID = 0xD9FFFFFF;
    /** 木架上的吊點（hiveNub 頂）；吊在樹下時主格的吊點在 y=16，整個蜂巢往下移 {@value #HANG_DROP} px。 */
    public static final int HIVE_HANG_Y = 30;
    public static final int HANG_DROP = HIVE_HANG_Y - 16;
    /** 噴口中心（像素）：整個間歇泉往 −x 移 3.5 px、+z 1 px（SR2 的底座偏一邊，不移會超出模型範圍）。 */
    private static final float GEYSER_X = 4.5F, GEYSER_Z = 9.0F;
    /** 夢泡泡／完美雪花的低丘中心。 */
    private static final float FLAT_X = 8.5F, FLAT_Z = 8.0F;
    /** SR2 resourceNode_Stream：0.78 m 粗的液柱（px 半徑）。 */
    private static final float STREAM_R = 7.1F;

    // SR2 resourceNode_Spout 的鐘罩：{底 y, 半徑}，每層 2 px 高（sr2_node_boxes.json 的 bell）
    private static final float[][] BELL_DEEP_BRINE = {{10, 17.3f}, {12, 17.3f}, {14, 16.9f}, {16, 16.5f}, {18, 16.5f}, {20, 16.2f},
            {22, 15.9f}, {24, 15.9f}, {26, 15.6f}, {28, 15.3f}, {30, 14.8f}, {32, 14.8f}, {34, 14.1f}, {36, 12.4f}, {38, 10.4f},
            {40, 6.5f}, {42, 2.7f}};
    private static final float[][] BELL_PRIMORDY = {{10, 11.7f}, {12, 11.4f}, {14, 11.4f}, {16, 11.1f}, {18, 11.0f}, {20, 10.9f},
            {22, 10.8f}, {24, 10.8f}, {26, 10.7f}, {28, 10.7f}, {30, 10.8f}, {32, 10.8f}, {34, 10.7f}, {36, 10.5f}, {38, 10.0f},
            {40, 8.8f}, {42, 7.6f}, {44, 5.4f}};
    private static final float[][] BELL_SPOUT = {{12, 13.3f}, {14, 13.1f}, {16, 13.0f}, {18, 12.6f}, {20, 12.6f}, {22, 12.3f},
            {24, 12.3f}, {26, 12.1f}, {28, 12.2f}, {30, 12.3f}, {32, 12.3f}, {34, 12.1f}, {36, 12.0f}, {38, 11.1f}, {40, 9.6f},
            {42, 7.6f}, {44, 5.0f}};

    // 蜂巢的蜜（木架座標，吊點 y=30）：每 2 px 一層八角，包住下半截；最後三條是 hiveHoneyGoop 蜜絲
    // （和 docs/art_spec_v7/models/rebuild_resource_nodes.py 的 HIVE_HONEY 一致）
    private static final int[][] HIVE_HONEY = {{-2, 8, 3, 18, 10, 13}, {3, 8, -2, 13, 10, 18}, {0, 8, 0, 16, 10, 16},
            {-2, 6, 4, 18, 8, 12}, {4, 6, -2, 12, 8, 18}, {1, 6, 1, 15, 8, 15}, {-1, 4, 4, 17, 6, 12}, {4, 4, -1, 12, 6, 17},
            {1, 4, 1, 15, 6, 15}, {1, 2, 5, 15, 4, 11}, {5, 2, 1, 11, 4, 15}, {2, 2, 2, 14, 4, 14}, {2, 0, 5, 14, 2, 11},
            {5, 0, 2, 11, 2, 14}, {3, 0, 3, 13, 2, 13}, {5, -2, 7, 11, 0, 9}, {7, -2, 5, 9, 0, 11}, {6, -2, 6, 10, 0, 10},
            {7, -9, 7, 9, 0, 9}, {10, -3, 6, 12, 0, 8}, {5, -4, 10, 7, 0, 12}};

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
        // 外觀凸出到鄰格（SR2 大小）：間歇泉岩堆和水窪約 2.7 格寬、鐘罩到 2.9 格高；蜂巢 1.6 格寬，吊掛時垂到下面第二格
        if (be.getBlockState().getBlock() instanceof ResourceNodeBlock n && n.getKind() == NodeKind.GEYSER) {
            return new AABB(p.getX() - 1, p.getY(), p.getZ() - 1, p.getX() + 2, p.getY() + 3, p.getZ() + 2);
        }
        return hanging ? new AABB(p.getX() - 0.5, p.getY() - 2, p.getZ() - 0.5, p.getX() + 1.6, p.getY() + 1, p.getZ() + 1.5)
                : new AABB(p.getX() - 0.5, p.getY() - 1, p.getZ() - 0.5, p.getX() + 1.6, p.getY() + 2, p.getZ() + 1.5);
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

    /** 動畫條往上捲（液柱往上噴）：每 2 tick 換一格（每格往上移 1 texel，這是像素貼圖最細的移動）。 */
    private static int frameUp(Identifier tex, float time) {
        int n = PixelBoxes.frames(tex);
        int f = (int) (time * 10.0F) % n;
        return n - 1 - f;
    }

    private static float[][] bellOf(NodeResource res) {
        return switch (res) {
            case PRIMORDY_OIL -> BELL_PRIMORDY;
            case SILKY_SAND, AQUA_GLASS, LAVA_DUST -> BELL_SPOUT;
            default -> BELL_DEEP_BRINE;
        };
    }

    /** 一層內接八角（十字兩塊＋中間一塊），和 rebuild_resource_nodes.octagon_layer 一樣的比例；位置可以是小數。 */
    private static void octagon(PoseStack.Pose pose, com.mojang.blaze3d.vertex.VertexConsumer vc, float cx, float cz, float r,
                                float y0, float y1, int light, int frame, int frames, int argb) {
        PixelBoxes.box(pose, vc, cx - r * .92F, y0, cz - r * .42F, cx + r * .92F, y1, cz + r * .42F, light, frame, frames, argb);
        PixelBoxes.box(pose, vc, cx - r * .42F, y0, cz - r * .92F, cx + r * .42F, y1, cz + r * .92F, light, frame, frames, argb);
        PixelBoxes.box(pose, vc, cx - r * .7F, y0, cz - r * .7F, cx + r * .7F, y1, cz + r * .7F, light, frame, frames, argb);
    }

    private void submitGeyser(RenderState s, PoseStack poseStack, SubmitNodeCollector collector) {
        Identifier tex = resTexture(s.resource, "sr2_part_cyan_glow");
        int frames = PixelBoxes.frames(tex);
        int frame = frameUp(tex, s.time);
        int light = LightCoordsUtil.lightCoordsWithEmission(s.lightCoords, 10);
        float t = s.time;
        if (s.resource == NodeResource.DREAM_BUBBLE) {
            // SR2 夢泡泡：深色池（烘焙模型）上冒出泡泡，邊晃邊往上飄、越飄越大，飄到約 1.3 格高破掉。位置連續移動
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(tex), (pose, vc) -> {
                for (int i = 0; i < 10; i++) {
                    float cyc = (t * 0.22F + i * 0.1F + s.phase * 0.159F) % 1.0F;
                    float ang = i * 2.39996F + s.phase;
                    float rad = 3.0F + (i * 7 % 11);
                    float x = FLAT_X + Mth.cos(ang) * rad + Mth.sin(t * 1.3F + i) * 1.2F;
                    float z = FLAT_Z + Mth.sin(ang) * rad + Mth.cos(t * 1.1F + i * 0.7F) * 1.2F;
                    float y = 9.0F + cyc * 20.0F;
                    float sz = 1.5F + cyc * 2.0F;
                    int a = (int) (204 * Math.min(1.0F, (1.0F - cyc) * 4.0F)) << 24 | 0xFFFFFF;
                    PixelBoxes.box(pose, vc, x - sz / 2, y, z - sz / 2, x + sz / 2, y + sz, z + sz / 2, light, frame, frames, a);
                }
            });
            return;
        }
        if (s.resource == NodeResource.PERFECT_SNOWFLAKE) {
            // 完美雪花：平放在深色池上的大雪花，六支 2 px 寬的臂、每支兩對側枝，慢慢轉、上下輕輕浮動
            float bob = Mth.sin(t * 1.2F + s.phase) * 0.6F;
            poseStack.pushPose();
            poseStack.translate(FLAT_X / 16.0, bob / 16.0, FLAT_Z / 16.0);
            poseStack.rotateDegrees(Axis.YP, t * 6.0F + s.phase * 57.3F);
            poseStack.translate(-0.5, 0.0, -0.5);
            for (int arm = 0; arm < 6; arm++) {
                poseStack.pushPose();
                poseStack.translate(0.5, 0.0, 0.5);
                poseStack.rotateDegrees(Axis.YP, arm * 60.0F);
                poseStack.translate(-0.5, 0.0, -0.5);
                collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(tex), (pose, vc) -> {
                    PixelBoxes.box(pose, vc, 7, 11, 8, 9, 12, 30, light, frame, frames, LIQUID);
                    PixelBoxes.box(pose, vc, 9, 11, 15, 13, 12, 17, light, frame, frames, LIQUID);
                    PixelBoxes.box(pose, vc, 3, 11, 15, 7, 12, 17, light, frame, frames, LIQUID);
                    PixelBoxes.box(pose, vc, 9, 11, 22, 12, 12, 24, light, frame, frames, LIQUID);
                    PixelBoxes.box(pose, vc, 4, 11, 22, 7, 12, 24, light, frame, frames, LIQUID);
                });
                poseStack.popPose();
            }
            poseStack.popPose();
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(tex), (pose, vc) ->
                    PixelBoxes.box(pose, vc, FLAT_X - 3, 10 + bob, FLAT_Z - 3, FLAT_X + 3, 13 + bob, FLAT_Z + 3, light, frame, frames, LIQUID));
            return;
        }
        // 鐘罩：每層的半徑跟著一圈往上跑的波紋輕輕脹縮（±0.45 px），頂端兩層上下浮動 ±0.8 px；全部是連續的小數
        float[][] bell = bellOf(s.resource);
        float bob = Mth.sin(t * 1.7F + s.phase) * 0.8F;
        float base = bell[0][0];
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(tex), (pose, vc) -> {
            // 噴口的液柱（SR2 Stream）：從岩堆裡冒出來接到鐘罩底
            PixelBoxes.box(pose, vc, GEYSER_X - STREAM_R * .7F, 2, GEYSER_Z - STREAM_R * .7F,
                    GEYSER_X + STREAM_R * .7F, base, GEYSER_Z + STREAM_R * .7F, light, frame, frames, LIQUID);
            for (int i = 0; i < bell.length; i++) {
                float y0 = bell[i][0], y1 = y0 + 2;
                float lift = bob * Math.max(0.0F, (y0 - 30.0F) / 14.0F);      // 越上面浮得越多
                float wave = Mth.sin(t * 3.2F - y0 * 0.35F + s.phase) * 0.45F;
                float r = bell[i][1] + wave;
                octagon(pose, vc, GEYSER_X, GEYSER_Z, r, y0 + lift, y1 + lift + (i == bell.length - 1 ? 0 : 0.01F),
                        light, frame, frames, LIQUID);
            }
            // 水滴：從鐘罩下緣甩出去、落回水窪（拋物線，連續位置）
            for (int i = 0; i < 10; i++) {
                float cyc = (t * 0.7F + i * 0.1F + s.phase * 0.159F) % 1.0F;
                double ang = i * 2.39996 + s.phase;
                float r0 = bell[0][1], rr = r0 + cyc * 6.0F;
                float x = GEYSER_X + (float) Math.cos(ang) * rr, z = GEYSER_Z + (float) Math.sin(ang) * rr;
                float y = base + 1.0F + cyc * 2.0F - cyc * cyc * (base + 2.0F);
                if (y < 0.5F) continue;
                PixelBoxes.box(pose, vc, x - 1, y, z - 1, x + 1, y + 2, z + 1, light, frame, frames, 0xCCFFFFFF);
            }
        });
    }

    private void submitHive(RenderState s, PoseStack poseStack, SubmitNodeCollector collector) {
        int light = s.lightCoords;
        float t = s.time;
        poseStack.pushPose();
        if (s.hanging) poseStack.translate(0.0, -HANG_DROP / 16.0, 0.0);
        // 以頂梗（吊點）為軸輕輕擺動（±3°）
        poseStack.translate(0.5, HIVE_HANG_Y / 16.0, 0.5);
        poseStack.rotateDegrees(Axis.XP, Mth.sin(t * 0.9F + s.phase) * 3.0F);
        poseStack.rotateDegrees(Axis.ZP, Mth.sin(t * 0.7F + s.phase * 1.3F) * 3.0F);
        poseStack.translate(-0.5, -HIVE_HANG_Y / 16.0, -0.5);
        PartModel body = PartModel.get("resource_node_hive_body");
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(HIVE_BODY_TEX), (pose, vc) -> body.render(pose, vc, light, OPAQUE));
        if (s.charged) {
            Identifier tex = resTexture(s.resource, "node_res_wild_honey");
            int frames = PixelBoxes.frames(tex);
            int frame = (int) (t * 5.0F) % frames;   // 蜜慢慢往下流（動畫條本身是往下捲）
            int glow = LightCoordsUtil.lightCoordsWithEmission(light, 6);
            // 中間那條蜜絲的尖端：一滴蜜慢慢長大（3 秒），然後加速落下、落地前消失。大小、位置都連續變化
            float cycle = (t / 3.0F + s.phase) % 1.0F;
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(tex), (pose, vc) -> {
                for (int[] b : HIVE_HONEY) PixelBoxes.box(pose, vc, b[0], b[1], b[2], b[3], b[4], b[5], glow, frame, frames, OPAQUE);
                float tip = -9.0F;
                if (cycle < 0.7F) {
                    float sz = 1.0F + cycle / 0.7F * 1.6F;
                    PixelBoxes.box(pose, vc, 8 - sz / 2, tip - sz, 8 - sz / 2, 8 + sz / 2, tip, 8 + sz / 2, glow, frame, frames, OPAQUE);
                } else {
                    float f = (cycle - 0.7F) / 0.3F;
                    float y = tip - 2.6F - f * f * 14.0F;
                    PixelBoxes.box(pose, vc, 6.7F, y, 6.7F, 9.3F, y + 2.6F, 9.3F, glow, frame, frames, OPAQUE);
                }
            });
        }
        poseStack.popPose();
    }
}
