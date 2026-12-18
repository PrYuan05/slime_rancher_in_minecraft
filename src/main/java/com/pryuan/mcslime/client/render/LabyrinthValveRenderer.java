package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.LabyrinthPipeValveBlock;
import com.pryuan.mcslime.block.LabyrinthPipeValveBlockEntity;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The handwheel on a {@link LabyrinthPipeValveBlock}: the hub and three spokes (part models
 * {@code labyrinth_valve_wheel_hub} / {@code _arm}, docs/art_spec_v7/labyrinth/gen_valve_models.py, 16 texels a block)
 * turning about the valve's axis. SR2's valve does not turn (one mesh, base and wheel together); the user asked for
 * a turning one, so the speed is ours: one turn every 8 seconds, clockwise seen from the front. Each valve starts at
 * its own angle so a row of them is not in lockstep.
 */
public class LabyrinthValveRenderer implements BlockEntityRenderer<LabyrinthPipeValveBlockEntity, LabyrinthValveRenderer.RenderState> {
    /** One turn every 8 seconds (160 ticks). */
    public static final float DEGREES_PER_TICK = 360.0F / 160.0F;
    /** The parts' one texture (PartModel takes one per call): their faces all sample the brass tone sheet (#b). */
    private static final Identifier TEXTURE = PixelBoxes.blockTexture("labyrinth_brass_tones");

    public LabyrinthValveRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public Direction facing = Direction.UP;
        public LabyrinthPipeValveBlock.Offset offset = LabyrinthPipeValveBlock.Offset.NONE;
        public float angle;
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    /** The wheel stands up to 1.5 blocks out of the block and half a block to the side with an offset. */
    @Override
    public AABB getRenderBoundingBox(LabyrinthPipeValveBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(1.5);
    }

    @Override
    public int getViewDistance() {
        return 96;
    }

    @Override
    public void extractRenderState(LabyrinthPipeValveBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        BlockState bs = be.getBlockState();
        state.facing = bs.hasProperty(LabyrinthPipeValveBlock.FACING) ? bs.getValue(LabyrinthPipeValveBlock.FACING) : Direction.UP;
        state.offset = bs.hasProperty(LabyrinthPipeValveBlock.OFFSET) ? bs.getValue(LabyrinthPipeValveBlock.OFFSET) : LabyrinthPipeValveBlock.Offset.NONE;
        long now = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float phase = (float) Math.floorMod(be.getBlockPos().asLong() * 2654435761L, 360L);
        state.angle = ((now % 160L) + partialTick) * DEGREES_PER_TICK + phase;
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        PartModel hub = PartModel.get("labyrinth_valve_wheel_hub");
        PartModel arm = PartModel.get("labyrinth_valve_wheel_arm");
        int light = s.lightCoords;
        poseStack.pushPose();
        Direction.Axis axis = s.facing.getAxis();
        poseStack.translate(0.5 + (s.offset == LabyrinthPipeValveBlock.Offset.X && axis != Direction.Axis.X ? 0.5 : 0.0),
                0.5 + (s.offset == LabyrinthPipeValveBlock.Offset.Y && axis != Direction.Axis.Y ? 0.5 : 0.0),
                0.5 + (s.offset == LabyrinthPipeValveBlock.Offset.Z && axis != Direction.Axis.Z ? 0.5 : 0.0));
        // the parts are drawn with their axis along +Y (back at y = 0): turn +Y to the facing
        switch (s.facing) {
            case DOWN -> poseStack.rotateDegrees(Axis.XP, 180.0F);
            case NORTH -> poseStack.rotateDegrees(Axis.XP, -90.0F);
            case SOUTH -> poseStack.rotateDegrees(Axis.XP, 90.0F);
            case EAST -> poseStack.rotateDegrees(Axis.ZP, -90.0F);
            case WEST -> poseStack.rotateDegrees(Axis.ZP, 90.0F);
            default -> { }
        }
        poseStack.rotateDegrees(Axis.YP, -s.angle);                 // clockwise seen from the front (from +Y)
        poseStack.translate(-0.5, -0.5, -0.5);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEXTURE), (pose, vc) -> hub.render(pose, vc, light, 0xFFFFFFFF));
        for (int i = 0; i < 3; i++) {
            poseStack.pushPose();
            poseStack.translate(0.5, 0.0, 0.5);
            poseStack.rotateDegrees(Axis.YP, 120.0F * i);
            poseStack.translate(-0.5, 0.0, -0.5);
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEXTURE), (pose, vc) -> arm.render(pose, vc, light, 0xFFFFFFFF));
            poseStack.popPose();
        }
        poseStack.popPose();
    }
}
