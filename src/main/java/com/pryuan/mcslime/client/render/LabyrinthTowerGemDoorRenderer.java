package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.GemDoorMove;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock;
import com.pryuan.mcslime.block.LabyrinthRoundDoorBlock;
import com.pryuan.mcslime.block.LabyrinthTowerGemDoorBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The stone and the cut gem of tower D's {@link com.pryuan.mcslime.block.LabyrinthTowerGemDoorBlock} while they move: shut they are part
 * of the block models, and down they are not there.
 */
public class LabyrinthTowerGemDoorRenderer implements BlockEntityRenderer<LabyrinthTowerGemDoorBlockEntity, LabyrinthTowerGemDoorRenderer.RenderState> {
    private static final Identifier TEXTURE = PixelBoxes.blockTexture("labyrinth_tower_gem_door");
    private static final int SIZE = LabyrinthRoundDoorBlock.SIZE;

    public LabyrinthTowerGemDoorRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public boolean moves;
        public Direction facing = Direction.SOUTH;
        /** Ticks since it began. */
        public float t;
        /** The light the shut door's models get up its middle, from the floor. */
        public final int[] rows = new int[SIZE];
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(LabyrinthTowerGemDoorBlockEntity be) {
        return new AABB(be.middle()).inflate(SIZE / 2 + 0.5);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public void extractRenderState(LabyrinthTowerGemDoorBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   ModelFeatureRenderer.@Nullable CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        state.moves = be.getLevel() != null && be.getBlockState().getValue(LabyrinthRoundDoorBlock.GATE) == LabyrinthCopperGateBlock.Gate.SINKING;
        if (!state.moves) return;
        state.facing = be.getBlockState().getValue(LabyrinthRoundDoorBlock.FACING);
        state.t = be.ticks(partialTick);
        for (int row = 0; row < SIZE; row++) state.rows[row] = LightCoordsUtil.getLightCoords(be.getLevel(), be.getBlockPos().above(row));
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!s.moves || s.t >= GemDoorMove.DOWN) return;
        PartModel stone = PartModel.large("labyrinth_tower_gem_door_stone"), gem = PartModel.large("labyrinth_tower_gem_door_gem");
        boolean grinds = s.t > GemDoorMove.TURNS && s.t < GemDoorMove.TURNED || s.t > GemDoorMove.SINKS;
        float turn = GemDoorMove.turn(s.t), shake = grinds ? 0.012F * Mth.sin(s.t * 2.9F) : 0.0F;
        float down = GemDoorMove.way(SIZE) * GemDoorMove.down(s.t) - (grinds ? 0.1F * Mth.sin(s.t * 3.7F + 1.0F) : 0.0F);
        int shine = 8 + Math.round(7.0F * GemDoorMove.glow(s.t, 0.0F));                             // 8: what it has in the shut door's models
        int[] rows = s.rows.clone();
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, -s.facing.toYRot());
        poseStack.translate(shake - 0.5F, 0.0F, -0.5F);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(TEXTURE), (pose, vc) -> {
            GemDoorDraw.part(stone, pose, vc, SIZE, turn, down, -1, rows, 0);
            GemDoorDraw.part(gem, pose, vc, SIZE, turn, down, -1, rows, shine);
        });
        poseStack.popPose();
    }
}
