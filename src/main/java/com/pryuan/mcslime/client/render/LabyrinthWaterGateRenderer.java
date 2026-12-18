package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.LabyrinthWaterGateBlock;
import com.pryuan.mcslime.block.LabyrinthWaterGateBlockEntity;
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
 * The Grey Labyrinth's water gates ({@link LabyrinthWaterGateBlock}), from the part models of
 * docs/art_spec_v7/labyrinth/gen_water_gate.py (authored at 1/8 scale, drawn 8 times bigger: 16 texels a block).
 * <ul>
 *   <li>SR2's rectangular gate: brass upper and lower pieces and their teal glass. SR2's gate does not move here (it
 *       opens on a switch); the user asked for ours to open and close by itself: every {@link #CYCLE} ticks it stays
 *       shut 20 s, parts over 10 s (the upper up, the lower down, {@link #TRAVEL} blocks each), stays open 20 s and
 *       closes over 10 s.</li>
 *   <li>Our round gate (not in SR2): turns once every 40 s ({@link #DISC_DEGREES_PER_TICK}).</li>
 * </ul>
 * Each gate starts at its own point in the cycle.
 */
public class LabyrinthWaterGateRenderer implements BlockEntityRenderer<LabyrinthWaterGateBlockEntity, LabyrinthWaterGateRenderer.RenderState> {
    public static final int CYCLE = 1200;
    public static final float TRAVEL = 3.0F;
    public static final float DISC_DEGREES_PER_TICK = 360.0F / 800.0F;
    /** For the dev captures only: when 0..1, every SR2 gate stands this far open (-1: they move by themselves). */
    public static volatile float captureOpen = -1.0F;
    private static final float SCALE = 8.0F;
    private static final Identifier BRASS = PixelBoxes.blockTexture("labyrinth_pipe_fitting_light");
    private static final Identifier GLASS = Identifier.withDefaultNamespace("textures/block/white_stained_glass.png");
    /** The SR2 gate's glass: a clear teal. */
    private static final int GLASS_ARGB = 0xA050B4B0;

    public LabyrinthWaterGateRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public Direction facing = Direction.NORTH;
        public boolean flip, disc;
        public float open, angle;
    }

    @Override
    public RenderState createRenderState() { return new RenderState(); }

    @Override
    public AABB getRenderBoundingBox(LabyrinthWaterGateBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(9.0).expandTowards(0, 13.0, 0).expandTowards(0, -13.0, 0);
    }

    @Override
    public boolean shouldRenderOffScreen() { return true; }

    @Override
    public int getViewDistance() { return 256; }

    /** How far open the rectangular gate is (0 shut, 1 open) at tick {@code t} of its cycle, eased. */
    public static float openness(float t) {
        float f;
        if (t < 400) f = 0;
        else if (t < 600) f = (t - 400) / 200.0F;
        else if (t < 1000) f = 1;
        else f = 1 - (t - 1000) / 200.0F;
        return f * f * (3 - 2 * f);
    }

    @Override
    public void extractRenderState(LabyrinthWaterGateBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        BlockState bs = be.getBlockState();
        state.facing = bs.hasProperty(LabyrinthWaterGateBlock.FACING) ? bs.getValue(LabyrinthWaterGateBlock.FACING) : Direction.NORTH;
        state.flip = bs.hasProperty(LabyrinthWaterGateBlock.FLIP) && bs.getValue(LabyrinthWaterGateBlock.FLIP);
        state.disc = bs.getBlock() instanceof LabyrinthWaterGateBlock g && g.isDisc();
        long now = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        long phase = Math.floorMod(be.getBlockPos().asLong() * 2654435761L, (long) CYCLE);
        float t = ((now + phase) % CYCLE) + partialTick;
        state.open = captureOpen >= 0.0F ? captureOpen : openness(t);
        state.angle = (((now + phase) % 800L) + partialTick) * DISC_DEGREES_PER_TICK;
        if (be.getLevel() != null) state.lightCoords = faceLight(be.getLevel(), be.getBlockPos().relative(state.facing), state.disc);
    }

    /**
     * The light on the gate's face: the brightest of a few cells in front of it, up its height (the anchor sits at the
     * foot, in the dark by the floor, and the face is 16 blocks tall).
     */
    private static int faceLight(net.minecraft.world.level.Level level, net.minecraft.core.BlockPos front, boolean disc) {
        int block = 0, sky = 0;
        for (int dy = disc ? -6 : 1; dy <= (disc ? 6 : 13); dy += 3) {
            net.minecraft.core.BlockPos q = front.above(dy);
            block = Math.max(block, level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, q));
            sky = Math.max(sky, level.getBrightness(net.minecraft.world.level.LightLayer.SKY, q));
        }
        return net.minecraft.util.LightCoordsUtil.pack(block, sky);
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        int light = s.lightCoords;
        poseStack.pushPose();
        poseStack.translate(0.5, s.disc ? 0.5 : 0.0, 0.5);
        poseStack.rotateDegrees(Axis.YP, 180.0F - s.facing.toYRot());     // north is the models' own facing (front -Z)
        poseStack.translate(0.0, 0.0, 0.5);                                // the back on the anchor's back face
        if (s.disc) {
            poseStack.pushPose();                                           // the round brass collar in the wall: does not turn
            poseStack.scale(SCALE, SCALE, SCALE);
            part(collector, poseStack, "labyrinth_water_disc_collar", BRASS, light, 0xFFFFFFFF, false);
            poseStack.popPose();
            poseStack.rotateDegrees(Axis.ZP, s.angle);
            poseStack.scale(SCALE, SCALE, SCALE);
            part(collector, poseStack, "labyrinth_water_disc", BRASS, light, 0xFFFFFFFF, false);
            part(collector, poseStack, "labyrinth_water_disc_glass", GLASS, light, GLASS_ARGB, true);
        } else {
            if (s.flip) {                                                   // upside down about the gate's middle
                poseStack.translate(0.0, 8.25, 0.0);
                poseStack.rotateDegrees(Axis.ZP, 180.0F);
                poseStack.translate(0.0, -8.25, 0.0);
            }
            poseStack.translate(0.0, 7.5, 0.0);                             // the models' foot is at -7.5 blocks
            float d = s.open * TRAVEL;
            poseStack.pushPose();
            poseStack.translate(0.0, d, 0.0);
            poseStack.scale(SCALE, SCALE, SCALE);
            part(collector, poseStack, "labyrinth_water_gate_upper", BRASS, light, 0xFFFFFFFF, false);
            part(collector, poseStack, "labyrinth_water_gate_upper_glass", GLASS, light, GLASS_ARGB, true);
            poseStack.popPose();
            poseStack.pushPose();
            poseStack.translate(0.0, -d, 0.0);
            poseStack.scale(SCALE, SCALE, SCALE);
            part(collector, poseStack, "labyrinth_water_gate_lower", BRASS, light, 0xFFFFFFFF, false);
            part(collector, poseStack, "labyrinth_water_gate_lower_glass", GLASS, light, GLASS_ARGB, true);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private static void part(SubmitNodeCollector collector, PoseStack poseStack, String name, Identifier tex, int light, int argb, boolean translucent) {
        PartModel m = PartModel.get(name);
        collector.submitCustomGeometry(poseStack, translucent ? RenderTypes.entityTranslucent(tex) : RenderTypes.entityCutout(tex),
                (pose, vc) -> m.render(pose, vc, light, argb));
    }
}
