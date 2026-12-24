package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.LabyrinthBigBellBlock;
import com.pryuan.mcslime.block.LabyrinthBigBellBlockEntity;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The great bell, whole: its seat, which stays still, and three bodies, one inside the other, that swing from one point under it. Once it
 * has been rung the region's sign shines in the round frame on the outer one; until then the frame holds only its bare plate, as in SR2.
 * The part models {@code part_models/labyrinth_big_bell_*} are made by docs/art_spec_v7/labyrinth/build_big_bell.py, which says where they lie.
 */
public class LabyrinthBigBellRenderer implements BlockEntityRenderer<LabyrinthBigBellBlockEntity, LabyrinthBigBellRenderer.RenderState> {
    private static final Identifier TEXTURE = PixelBoxes.blockTexture("labyrinth_big_bell"), SIGNS = PixelBoxes.blockTexture("labyrinth_big_bell_sign");
    private static final String[] BODIES = {"labyrinth_big_bell_upper", "labyrinth_big_bell_middle", "labyrinth_big_bell_lower"};
    /** What it swings from, over the main block's floor. */
    private static final double PIVOT = 100 / 16.0;

    public LabyrinthBigBellRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public float facing;
        /** The part with its region's sign, or null before it has been rung. */
        public @Nullable String sign;
        public final double[][] lean = new double[BODIES.length][];
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public AABB getRenderBoundingBox(LabyrinthBigBellBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(2.2, 0, 2.2).expandTowards(0, 6, 0);
    }

    @Override
    public void extractRenderState(LabyrinthBigBellBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        BlockState bell = be.getBlockState();
        state.facing = 180.0F - bell.getValue(LabyrinthBigBellBlock.FACING).toYRot();   // the model's own front is to the north
        state.sign = bell.getValue(LabyrinthBigBellBlock.ACTIVE) ? "labyrinth_big_bell_sign_" + bell.getValue(LabyrinthBigBellBlock.COLOR).getSerializedName() : null;
        for (int i = 0; i < BODIES.length; i++) state.lean[i] = be.lean(i, partialTick);
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = s.lightCoords;
        poseStack.pushPose();
        turn(poseStack, s.facing);
        part(poseStack, collector, "labyrinth_big_bell_seat", TEXTURE, light);
        poseStack.popPose();
        for (int i = 0; i < BODIES.length; i++) {
            poseStack.pushPose();
            poseStack.translate(0.5, PIVOT, 0.5);
            poseStack.rotateDegrees(Axis.ZP, (float) s.lean[i][0]);    // its foot goes east
            poseStack.rotateDegrees(Axis.XP, (float) -s.lean[i][1]);   // and south
            poseStack.translate(-0.5, -PIVOT, -0.5);
            turn(poseStack, s.facing);
            part(poseStack, collector, BODIES[i], TEXTURE, light);
            if (i == 0 && s.sign != null) sign(poseStack, collector, s.sign);
            poseStack.popPose();
        }
    }

    private static void turn(PoseStack poseStack, float degrees) {
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, degrees);
        poseStack.translate(-0.5, 0.0, -0.5);
    }

    private static void part(PoseStack poseStack, SubmitNodeCollector collector, String name, Identifier texture, int light) {
        PartModel model = PartModel.large(name);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(texture), (pose, vc) -> model.render(pose, vc, light, 0xFFFFFFFF));
    }

    /** The sign's one face, to the north. It shines: as bright as its picture whichever way the bell looks, so its normal is straight up. */
    private static void sign(PoseStack poseStack, SubmitNodeCollector collector, String name) {
        List<PartModel.Box> boxes = PartModel.large(name).boxes();
        if (boxes.isEmpty()) return;                              // its file is missing: PartModel has said so
        PartModel.Box b = boxes.getFirst();
        float[] uv = b.uv()[1];
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(SIGNS), (pose, vc) -> {
            corner(pose, vc, b.x1(), b.y1(), b.z0(), uv[0], uv[1]);
            corner(pose, vc, b.x1(), b.y0(), b.z0(), uv[0], uv[3]);
            corner(pose, vc, b.x0(), b.y0(), b.z0(), uv[2], uv[3]);
            corner(pose, vc, b.x0(), b.y1(), b.z0(), uv[2], uv[1]);
        });
    }

    private static void corner(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float u, float v) {
        vc.addVertex(pose, x / 16, y / 16, z / 16).setColor(0xFFFFFFFF).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0, 1, 0);
    }
}
