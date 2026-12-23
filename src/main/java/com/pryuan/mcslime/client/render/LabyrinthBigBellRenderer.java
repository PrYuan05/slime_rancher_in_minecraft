package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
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
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

/**
 * The great bell, whole: its seat, which stays still, and three bodies that swing from one point under it, with the region's sign on the
 * middle one, dark until the bell has been rung. The part models {@code part_models/labyrinth_big_bell_*} are stand-ins
 * (docs/art_spec_v7/labyrinth/build_big_bell.py, which says where they lie).
 */
public class LabyrinthBigBellRenderer implements BlockEntityRenderer<LabyrinthBigBellBlockEntity, LabyrinthBigBellRenderer.RenderState> {
    private static final Identifier TEXTURE = PixelBoxes.blockTexture("labyrinth_big_bell");
    private static final String[] BODIES = {"labyrinth_big_bell_upper", "labyrinth_big_bell_middle", "labyrinth_big_bell_lower"};
    /** What it swings from, over the main block's floor. */
    private static final double PIVOT = 100 / 16.0;

    public LabyrinthBigBellRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public float facing;
        public int sign;
        public boolean lit;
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
        state.lit = bell.getValue(LabyrinthBigBellBlock.ACTIVE);
        int light = bell.getValue(LabyrinthBigBellBlock.COLOR).light;
        state.sign = state.lit ? ARGB.opaque(light) : ARGB.color(255, (light >> 16 & 255) / 4, (light >> 8 & 255) / 4, (light & 255) / 4);
        for (int i = 0; i < BODIES.length; i++) state.lean[i] = be.lean(i, partialTick);
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = s.lightCoords;
        poseStack.pushPose();
        turn(poseStack, s.facing);
        part(poseStack, collector, "labyrinth_big_bell_seat", light);
        poseStack.popPose();
        for (int i = 0; i < BODIES.length; i++) {
            poseStack.pushPose();
            poseStack.translate(0.5, PIVOT, 0.5);
            poseStack.rotateDegrees(Axis.ZP, (float) s.lean[i][0]);    // its foot goes east
            poseStack.rotateDegrees(Axis.XP, (float) -s.lean[i][1]);   // and south
            poseStack.translate(-0.5, -PIVOT, -0.5);
            turn(poseStack, s.facing);
            part(poseStack, collector, BODIES[i], light);
            if (i == 1) {
                PartModel sign = PartModel.large("labyrinth_big_bell_sign");
                collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(SlimeBodyMesh.WHITE),
                        (pose, vc) -> sign.render(pose, vc, s.lit ? LightCoordsUtil.FULL_BRIGHT : light, s.sign));
            }
            poseStack.popPose();
        }
    }

    private static void turn(PoseStack poseStack, float degrees) {
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, degrees);
        poseStack.translate(-0.5, 0.0, -0.5);
    }

    private static void part(PoseStack poseStack, SubmitNodeCollector collector, String name, int light) {
        PartModel model = PartModel.large(name);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(TEXTURE), (pose, vc) -> model.render(pose, vc, light, 0xFFFFFFFF));
    }
}
