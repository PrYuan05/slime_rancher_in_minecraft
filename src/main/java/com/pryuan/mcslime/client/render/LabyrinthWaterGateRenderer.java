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
 *       shut 14 s, parts over 10 s (the upper up, the lower down, {@link #TRAVEL} blocks each, into the wall and the
 *       floor), stays open 24 s and closes over 10 s (LabyrinthWaterGateBlock).</li>
 *   <li>Our round gate (not in SR2): turns once every 40 s ({@link #DISC_DEGREES_PER_TICK}).</li>
 * </ul>
 * Each gate starts at its own point in the cycle.
 */
public class LabyrinthWaterGateRenderer implements BlockEntityRenderer<LabyrinthWaterGateBlockEntity, LabyrinthWaterGateRenderer.RenderState> {
    public static final int CYCLE = LabyrinthWaterGateBlock.CYCLE;
    public static final float TRAVEL = LabyrinthWaterGateBlockEntity.TRAVEL;
    public static final float DISC_DEGREES_PER_TICK = 360.0F / 800.0F;
    /** For the dev captures only: when 0..1, every SR2 gate stands this far open (-1: they move by themselves). */
    public static volatile float captureOpen = -1.0F;
    private static final float SCALE = 8.0F;
    /** The brass's tone sheet: each face of the part models takes one tone, lit from the upper left (the user: 「缺乏陰影變化」). */
    /** The brass's five tones, each a texture of one colour all over (skill G-2 1-2 A: faces overlapping in one plane
     *  must share such a texture); a part model comes split by tone, {@code <name>__<tone>} (gen_water_gate.py). */
    private static final String[] TONES = {"hi", "light", "mid", "dark", "deep"};
    private static final Identifier[] BRASS = java.util.Arrays.stream(TONES)
            .map(t -> PixelBoxes.blockTexture("labyrinth_brass_flat_" + t)).toArray(Identifier[]::new);
    /** The rectangular gate's side faces (the bars' edges): brushed along each edge, darker towards the wall (the user:
     *  「水閘側面也加材質」); its part is {@code <name>__sides}, faces hidden inside the brass left out (gen_water_gate.py). */
    private static final Identifier SIDES = PixelBoxes.blockTexture("labyrinth_gate_brass_sides");
    private static final Identifier GLASS = Identifier.withDefaultNamespace("textures/block/white_stained_glass.png");
    /** The SR2 gate's two panes: each one element on one whole connected-glass texture outside the block atlas, bound
     *  here (entityTranslucent below); see {@link LabyrinthWaterGateGlass}. */
    private static final Identifier GLASS_UPPER = LabyrinthWaterGateGlass.UPPER;
    private static final Identifier GLASS_LOWER = LabyrinthWaterGateGlass.LOWER;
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
        return new AABB(be.getBlockPos()).inflate(9.0).expandTowards(0, 36.0, 0).expandTowards(0, -18.0, 0);   // open: 17 up and down
    }

    @Override
    public boolean shouldRenderOffScreen() { return true; }

    @Override
    public int getViewDistance() { return 256; }

    @Override
    public void extractRenderState(LabyrinthWaterGateBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        BlockState bs = be.getBlockState();
        state.facing = bs.hasProperty(LabyrinthWaterGateBlock.FACING) ? bs.getValue(LabyrinthWaterGateBlock.FACING) : Direction.NORTH;
        state.flip = bs.hasProperty(LabyrinthWaterGateBlock.FLIP) && bs.getValue(LabyrinthWaterGateBlock.FLIP);
        state.disc = bs.getBlock() instanceof LabyrinthWaterGateBlock g && g.isDisc();
        long now = be.getLevel() != null ? be.getLevel().getGameTime() : 0L;
        long phase = LabyrinthWaterGateBlock.phase(be.getBlockPos());
        float t = ((now + phase) % CYCLE) + partialTick;
        state.open = captureOpen >= 0.0F ? captureOpen : LabyrinthWaterGateBlock.openness(t);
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
            brass(collector, poseStack, "labyrinth_water_disc_collar", light, false);
            poseStack.popPose();
            poseStack.rotateDegrees(Axis.ZP, s.angle);
            poseStack.scale(SCALE, SCALE, SCALE);
            brass(collector, poseStack, "labyrinth_water_disc", light, false);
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
            // the upside-down gate's pieces are lit from the other corner in their own models, so turned over they are
            // lit from the upper left too
            brass(collector, poseStack, s.flip ? "labyrinth_water_gate_upper_flip" : "labyrinth_water_gate_upper", light, true);
            part(collector, poseStack, "labyrinth_water_gate_upper_glass", GLASS_UPPER, light, GLASS_ARGB, true);
            poseStack.popPose();
            poseStack.pushPose();
            poseStack.translate(0.0, -d, 0.0);
            poseStack.scale(SCALE, SCALE, SCALE);
            brass(collector, poseStack, s.flip ? "labyrinth_water_gate_lower_flip" : "labyrinth_water_gate_lower", light, true);
            part(collector, poseStack, "labyrinth_water_gate_lower_glass", GLASS_LOWER, light, GLASS_ARGB, true);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private static void brass(SubmitNodeCollector collector, PoseStack poseStack, String name, int light, boolean sides) {
        for (int i = 0; i < TONES.length; i++) part(collector, poseStack, name + "__" + TONES[i], BRASS[i], light, 0xFFFFFFFF, false);
        if (sides) part(collector, poseStack, name + "__sides", SIDES, light, 0xFFFFFFFF, false);
    }

    private static void part(SubmitNodeCollector collector, PoseStack poseStack, String name, Identifier tex, int light, int argb, boolean translucent) {
        PartModel m = PartModel.get(name);
        collector.submitCustomGeometry(poseStack, translucent ? RenderTypes.entityTranslucent(tex) : RenderTypes.entityCutout(tex),
                (pose, vc) -> m.render(pose, vc, light, argb));
    }
}
