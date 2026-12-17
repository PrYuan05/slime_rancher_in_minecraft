package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.LabyrinthWallMountBlock;
import com.pryuan.mcslime.block.LabyrinthWindmillHubBlock;
import com.pryuan.mcslime.block.LabyrinthWindmillHubBlockEntity;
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
 * Grey Labyrinth windmill blades (SR2 labyWindmill02_blade): three gold openwork blades and a gold ring hub turning in
 * front of the hub block. Part models (method H, docs/art_spec_v7/labyrinth_entry/build_windmill.py):
 * {@code part/labyrinth_windmill_blade} (one blade along +Y from the rotor centre) drawn three times 120 degrees apart,
 * and {@code part/labyrinth_windmill_rotor_hub}; both on {@code block/labyrinth_windmill_rotor}, 16 texels per block.
 * One turn every 8 seconds, clockwise seen from the front; each hub starts at its own angle so a row of mills is not
 * in lockstep. The hub's {@link LabyrinthWindmillHubBlock#SCALE} scales the whole rotor about its centre (the Sky's
 * landmark towers use 8, a 23-block tip radius).
 */
public class LabyrinthWindmillRenderer implements BlockEntityRenderer<LabyrinthWindmillHubBlockEntity, LabyrinthWindmillRenderer.RenderState> {
    private static final float DEGREES_PER_TICK = 360.0F / 160.0F;
    /** Rotor centre inside the hub block (pixels): middle of the block across and up, 7 px out from the back. */
    private static final float CX = 8.0F, CY = 8.0F, CZ = 7.0F;
    private static final Identifier TEXTURE = PixelBoxes.blockTexture("labyrinth_windmill_rotor");

    public LabyrinthWindmillRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public float angle;
        public int scale = 1;
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public AABB getRenderBoundingBox(LabyrinthWindmillHubBlockEntity be) {
        var p = be.getBlockPos();
        BlockState bs = be.getBlockState();
        int scale = bs.hasProperty(LabyrinthWindmillHubBlock.SCALE) ? bs.getValue(LabyrinthWindmillHubBlock.SCALE) : 1;
        return new AABB(p).inflate(3.0 * scale + 1.0);   // the rotor disc (tip radius 2.9 blocks a scale) in any facing, with margin
    }

    /**
     * Only as far as the terrain itself is drawn: past the render distance the tower under the hub is not, and its
     * blades would hang in the sky on their own (seen from the Sky's portal landing, L6 A4).
     */
    @Override
    public boolean shouldRender(LabyrinthWindmillHubBlockEntity be, Vec3 cameraPos) {
        double reach = Math.min(getViewDistance(), net.minecraft.client.Minecraft.getInstance().options.getEffectiveRenderDistance() * 16.0 - 8.0);
        var p = be.getBlockPos();
        return Math.hypot(p.getX() + 0.5 - cameraPos.x, p.getZ() + 0.5 - cameraPos.z) < reach;
    }

    /** A scaled rotor reaches far past its hub's chunk section: draw it whenever its box is in view, like a beacon. */
    @Override
    public boolean shouldRenderOffScreen() {
        return true;
    }

    /** The windmills stand on the Sky's far arcades, 150-350 blocks from where players watch them turn. */
    @Override
    public int getViewDistance() {
        return 384;
    }

    @Override
    public void extractRenderState(LabyrinthWindmillHubBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        BlockState bs = be.getBlockState();
        state.facing = bs.hasProperty(LabyrinthWallMountBlock.FACING) ? bs.getValue(LabyrinthWallMountBlock.FACING) : Direction.NORTH;
        state.scale = bs.hasProperty(LabyrinthWindmillHubBlock.SCALE) ? bs.getValue(LabyrinthWindmillHubBlock.SCALE) : 1;
        long now = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        float phase = (float) Math.floorMod(be.getBlockPos().asLong() * 2654435761L, 360L);
        state.angle = ((now % 1600L) + partialTick) * DEGREES_PER_TICK + phase;
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        PartModel blade = PartModel.get("labyrinth_windmill_blade");
        PartModel hub = PartModel.get("labyrinth_windmill_rotor_hub");
        int light = s.lightCoords;
        poseStack.pushPose();
        poseStack.translate(0.5, 0.5, 0.5);
        poseStack.rotateDegrees(Axis.YP, 180.0F - s.facing.toYRot());          // north is the model's own facing
        poseStack.translate((CX - 8.0F) / 16.0F, (CY - 8.0F) / 16.0F, (CZ - 8.0F) / 16.0F);
        poseStack.scale(s.scale, s.scale, s.scale);                            // about the rotor centre
        poseStack.rotateDegrees(Axis.ZP, -s.angle);                             // clockwise seen from the front (-Z)
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEXTURE), (pose, vc) -> hub.render(pose, vc, light, 0xFFFFFFFF));
        for (int i = 0; i < 3; i++) {
            poseStack.pushPose();
            poseStack.rotateDegrees(Axis.ZP, 120.0F * i);
            // blade model coordinates are authored at 0.5x so every element stays inside Minecraft's [-16, 32] ModelManager bounds
            poseStack.scale(2.0F, 2.0F, 2.0F);
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEXTURE), (pose, vc) -> blade.render(pose, vc, light, 0xFFFFFFFF));
            poseStack.popPose();
        }
        poseStack.popPose();
    }
}
