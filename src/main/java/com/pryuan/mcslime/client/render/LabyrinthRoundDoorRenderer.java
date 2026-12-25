package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.LabyrinthBronzeDoorBlock;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock;
import com.pryuan.mcslime.block.LabyrinthRoundDoorBlock;
import com.pryuan.mcslime.block.LabyrinthRoundDoorBlockEntity;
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

/**
 * The round door's leaf on its way into the wall under it ({@link LabyrinthRoundDoorBlock}): shut it is part of the block models and
 * down it is not there, so this draws it only while it sinks. What is under the tube is cut off, so nothing hangs out of a room below.
 * The bronze door's leaf ({@link LabyrinthBronzeDoorBlock}) goes the same way.
 */
public class LabyrinthRoundDoorRenderer implements BlockEntityRenderer<LabyrinthRoundDoorBlockEntity, LabyrinthRoundDoorRenderer.RenderState> {
    /** The leaf's bronze and stone, and what shines on it, a quarter of its size, the door's middle at 8 8 8 px (docs/art_spec_v7/labyrinth/build_round_door.py). */
    private static final String LEAF = "labyrinth_round_door_leaf", BALL = "labyrinth_round_door_ball";
    private static final float SIZE = 4.0F;
    private static final Identifier TEXTURE = PixelBoxes.blockTexture("labyrinth_round_door"), LIGHT = PixelBoxes.blockTexture("labyrinth_round_door_light_open");
    /** The bronze door's, which has nothing that shines (docs/art_spec_v7/labyrinth/build_bronze_door.py). */
    private static final String BRONZE_LEAF = "labyrinth_bronze_door_leaf";
    private static final Identifier BRONZE = PixelBoxes.blockTexture("labyrinth_bronze_door");
    private static final int HALF = LabyrinthRoundDoorBlock.SIZE / 2;

    public LabyrinthRoundDoorRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public boolean sinking, bronze;
        public Direction facing = Direction.SOUTH;
        public float depth;
        /** The light the shut door's models get up its middle, row by row from the top: in the front's cells and in those behind. */
        public final int[][] light = new int[2][LabyrinthRoundDoorBlock.SIZE];
        public CardinalLighting shade = CardinalLighting.DEFAULT;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(LabyrinthRoundDoorBlockEntity be) {
        return new AABB(be.middle()).inflate(HALF + 0.5);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public void extractRenderState(LabyrinthRoundDoorBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        state.sinking = be.getBlockState().getValue(LabyrinthRoundDoorBlock.GATE) == LabyrinthCopperGateBlock.Gate.SINKING;
        if (!state.sinking || be.getLevel() == null) return;
        state.bronze = be.getBlockState().getBlock() instanceof LabyrinthBronzeDoorBlock;
        state.facing = be.getBlockState().getValue(LabyrinthRoundDoorBlock.FACING);
        state.depth = be.depthNow(partialTick);
        BlockPos top = be.middle().above(HALF);
        for (int row = 0; row < LabyrinthRoundDoorBlock.SIZE; row++) {
            state.light[0][row] = LightCoordsUtil.getLightCoords(be.getLevel(), top.below(row));
            state.light[1][row] = LightCoordsUtil.getLightCoords(be.getLevel(), top.below(row).relative(state.facing, -1));
        }
        if (be.getLevel() instanceof ClientLevel level) state.shade = level.cardinalLighting();
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!s.sinking) return;
        int colour = ARGB.gray(s.shade.byFace(Direction.UP));
        float floor = 8.0F + 16.0F * (s.depth - LabyrinthRoundDoorBlock.SIZE / 2.0F) / SIZE;       // the hole's foot, in the parts' px
        poseStack.pushPose();
        poseStack.translate(0.5, HALF + 0.5 - s.depth, 0.5);                                       // from the lowest middle cell to the leaf's middle,
        poseStack.rotateDegrees(Axis.YP, -s.facing.toYRot());
        poseStack.translate(-0.5 * SIZE, -0.5 * SIZE, -0.5 - 0.5 * SIZE);                          // which lies between the front's cells and those behind
        PartModel leaf = PartModel.get(s.bronze ? BRONZE_LEAF : LEAF), ball = s.bronze ? null : PartModel.get(BALL);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(s.bronze ? BRONZE : TEXTURE), (pose, vc) -> LabyrinthCopperGateRenderer.above(leaf, pose, vc, SIZE, floor, colour,
                b -> s.light[b.z0() + b.z1() < 15.9F ? 1 : 0][Mth.clamp(HALF - Math.round(((b.y0() + b.y1()) / 2 - 8) * SIZE / 16), 0, 2 * HALF)]));
        if (ball != null) collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(LIGHT), (pose, vc) -> LabyrinthCopperGateRenderer.above(ball, pose, vc, SIZE, floor, colour,
                b -> LightCoordsUtil.FULL_BRIGHT));
        poseStack.popPose();
    }
}
