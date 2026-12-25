package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.LabyrinthTowerGateBlock;
import com.pryuan.mcslime.block.LabyrinthTowerGateBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The leaf of a water gate in the Waterworks' tower ({@link LabyrinthTowerGateBlock}), shut and on its way into the floor. What is under the floor is cut off. */
public class LabyrinthTowerGateRenderer implements BlockEntityRenderer<LabyrinthTowerGateBlockEntity, LabyrinthTowerGateRenderer.RenderState> {
    /** The parts are in px, the leaf's middle at 0 0 and the wall's face at z = 0 (docs/art_spec_v7/labyrinth/gen_tower_gate.py). */
    private static final float SIZE = 1.0F;
    private static final Identifier TEXTURE = PixelBoxes.blockTexture("labyrinth_tower_gate");
    private static final Identifier GLASS = Identifier.withDefaultNamespace("textures/block/light_blue_stained_glass.png");
    /** The column whose cells give the leaf its light, row by row. */
    private static final int LIT_BY = 2;

    public LabyrinthTowerGateRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public boolean tall;
        public float depth;
        public final int[] light = new int[LabyrinthTowerGateBlock.REACH];
        public CardinalLighting shade = CardinalLighting.DEFAULT;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(LabyrinthTowerGateBlockEntity be) {
        BlockPos p = be.getBlockPos();
        return AABB.encapsulatingFullBlocks(p, LabyrinthTowerGateBlock.cell(p, be.getBlockState().getValue(LabyrinthTowerGateBlock.FACING),
                LabyrinthTowerGateBlock.REACH, LabyrinthTowerGateBlock.REACH));
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public void extractRenderState(LabyrinthTowerGateBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        state.facing = be.getBlockState().getValue(LabyrinthTowerGateBlock.FACING);
        state.tall = be.getBlockState().getValue(LabyrinthTowerGateBlock.TALL);
        state.depth = be.depthNow(partialTick);
        if (be.getLevel() == null) return;
        for (int up = 0; up < state.light.length; up++) {
            BlockPos p = LabyrinthTowerGateBlock.cell(be.getBlockPos(), state.facing, LIT_BY, up);
            state.light[up] = be.getLevel().getBlockState(p).isSolidRender() ? state.light[Math.max(up - 1, 0)] : LightCoordsUtil.getLightCoords(be.getLevel(), p);
        }
        if (be.getLevel() instanceof ClientLevel level) state.shade = level.cardinalLighting();
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        float down = LabyrinthTowerGateBlock.under(s.tall) + s.depth, floor = 16.0F * down;
        int colour = ARGB.gray(s.shade.byFace(Direction.UP));
        String name = "labyrinth_tower_gate_" + (s.tall ? "tall" : "low");
        PartModel steel = PartModel.large(name), glass = PartModel.large(name + "_glass");
        java.util.function.ToIntFunction<PartModel.Box> light = b -> s.light[Mth.clamp((int) ((b.y0() + b.y1()) / 32 - down), 0, s.light.length - 1)];
        poseStack.pushPose();
        poseStack.translate(0.5, -down, 0.5);
        poseStack.rotateDegrees(Axis.YP, -s.facing.toYRot());                 // the front looks to +z now, and the leaf reaches to +x
        poseStack.translate(-0.5, 0, 0.5);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(TEXTURE), (pose, vc) -> LabyrinthCopperGateRenderer.above(steel, pose, vc, SIZE, floor, colour, light));
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucent(GLASS), (pose, vc) -> LabyrinthCopperGateRenderer.above(glass, pose, vc, SIZE, floor, colour, light));
        poseStack.popPose();
    }
}
