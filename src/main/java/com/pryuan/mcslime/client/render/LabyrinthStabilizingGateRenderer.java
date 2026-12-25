package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.LabyrinthStabilizingGateBlock;
import com.pryuan.mcslime.block.LabyrinthStabilizingGateBlockEntity;
import it.unimi.dsi.fastutil.HashCommon;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * What moves at the labyrinth's stabilizing gate ({@link LabyrinthStabilizingGateBlock}): the bronze ring with its golden inside, the two rollers,
 * whose tops run towards the ring, a golden haze before and behind the ring, and small stars round it. The still stone and bronze are block models.
 */
public class LabyrinthStabilizingGateRenderer implements BlockEntityRenderer<LabyrinthStabilizingGateBlockEntity, LabyrinthStabilizingGateRenderer.RenderState> {
    /** What turns, a quarter of its size, its middle at 8 8 8 px (docs/art_spec_v7/labyrinth/build_stabilizing_gate.py). Either gate has parts of its own. */
    private record Turning(String ring, String gold, String roller, Identifier rings, Identifier rollers) {
        private static Turning of(String gate) {
            return new Turning(gate + "_ring", gate + "_gold", gate + "_roller", PixelBoxes.blockTexture(gate + "_ring"), PixelBoxes.blockTexture(gate + "_roller"));
        }
    }

    private static final Turning LARGE = Turning.of("labyrinth_stabilizing_gate"), SMALL = Turning.of("labyrinth_stabilizing_gate_small");
    private static final Identifier HAZE = McSlimeMod.id("textures/effect/labyrinth_stabilizing_gate_light.png"), STAR = McSlimeMod.id("textures/effect/labyrinth_stabilizing_gate_star.png");
    /** Blocks a px of those parts. */
    private static final float SIZE = 4.0F / 16.0F;
    /** In blocks, at the large gate: the ring's middle over the floor, a roller's axle under it and before the ring; the haze before the ring, and half its width. */
    private static final float MIDDLE = 46.5F / 16.0F, AXLE = -3.0F / 16.0F, BEFORE = 18.0F / 16.0F, HAZE_BEFORE = 11.7F / 16.0F, HAZE_WIDE = 4.0F;
    /** After so many ticks all is again as it was. In this time the ring turns ten times and the haze three, a degree and 0.3 a tick; every star comes 75 times. */
    static final int ROUND = 3600;
    /** How many stars there are, how long one shines, and after how many ticks it comes again elsewhere; beyond so many blocks none is drawn. */
    private static final int STARS = 26, SHINES = 22, EVERY = 48, STARS_SEEN = 64;
    /** How often each of the picture's five colours is taken: up to which of a hundred. */
    private static final int[] COLOURS = {36, 60, 74, 86, 100};

    public LabyrinthStabilizingGateRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public Direction facing = Direction.SOUTH;
        /** How large the gate is against the large one. */
        public float scale = 1;
        public float time;
        /** The light at the ring, the front roller and the back one. */
        public final int[] light = new int[3];
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(LabyrinthStabilizingGateBlockEntity be) {
        float scale = LabyrinthStabilizingGateBlock.size(be.getBlockState()).scale;
        return new AABB(be.getBlockPos()).inflate(4 * scale, 0, 4 * scale).expandTowards(0, 5.5 * scale, 0);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public void extractRenderState(LabyrinthStabilizingGateBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        if (be.getLevel() == null) return;
        state.facing = be.getBlockState().getValue(LabyrinthStabilizingGateBlock.FACING);
        state.scale = LabyrinthStabilizingGateBlock.size(be.getBlockState()).scale;
        state.time = be.getLevel().getGameTime() % ROUND + partialTick;
        BlockPos middle = be.getBlockPos();
        state.light[0] = LightCoordsUtil.getLightCoords(be.getLevel(), middle.above(Math.round(4 * state.scale)));
        state.light[1] = LightCoordsUtil.getLightCoords(be.getLevel(), middle.above().relative(state.facing));
        state.light[2] = LightCoordsUtil.getLightCoords(be.getLevel(), middle.above().relative(state.facing, -1));
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        Turning turning = s.scale < 1 ? SMALL : LARGE;
        PartModel ring = PartModel.get(turning.ring), gold = PartModel.get(turning.gold), roller = PartModel.get(turning.roller);
        poseStack.pushPose();
        poseStack.translate(0.5, 0, 0.5);
        poseStack.rotateDegrees(Axis.YP, -s.facing.toYRot());                                       // its front is at +z
        poseStack.pushPose();
        poseStack.translate(0, MIDDLE * s.scale, 0);
        poseStack.rotateDegrees(Axis.ZP, s.time);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(turning.rings), (pose, vc) -> {
            turned(ring, pose, vc, false, s.time, 0.84F, 1.0F, s.light[0]);
            turned(gold, pose, vc, false, s.time, 1.0F, 1.0F, LightCoordsUtil.FULL_BRIGHT);
        });
        poseStack.popPose();
        for (int side = 1; side >= -1; side -= 2) {
            float turn = side > 0 ? -s.time : 180 + s.time;
            int light = s.light[side > 0 ? 1 : 2];
            poseStack.pushPose();
            poseStack.translate(0, AXLE * s.scale, side * BEFORE * s.scale);
            poseStack.rotateDegrees(Axis.XP, turn);
            collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(turning.rollers), (pose, vc) -> turned(roller, pose, vc, true, turn, 0.72F, 1.0F, light));
            poseStack.popPose();
        }
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(HAZE), (pose, vc) -> {
            for (int side = -1; side <= 1; side += 2) haze(pose, vc, s.scale, side * HAZE_BEFORE * s.scale, (side > 0 ? 0 : 77) - 0.3F * s.time);
        });
        poseStack.popPose();
        Vector3f middle = new Vector3f(0.5F, MIDDLE * s.scale, 0.5F), out = camera.pos.subtract(Vec3.atLowerCornerOf(s.blockPos)).toVector3f().sub(middle);
        if (out.length() < STARS_SEEN) {
            Vector3f right = camera.orientation.transform(new Vector3f(1, 0, 0)), up = camera.orientation.transform(new Vector3f(0, 1, 0));
            collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(STAR), (pose, vc) -> {
                for (int k = 0; k < STARS; k++) star(pose, vc, middle, right, up, k, s);
            });
        }
    }

    /**
     * A part that {@code pose} turns by {@code degrees}, about a roller's {@code axle} or the ring's middle. Light and dark are painted in its texture
     * and stay on it as it turns, so every side is lit as one that looks up; only as a whole a box is {@code low} bright at the bottom, {@code high} at the top.
     */
    private static void turned(PartModel part, PoseStack.Pose pose, VertexConsumer vc, boolean axle, float degrees, float low, float high, int light) {
        float sin = Mth.sin(degrees * Mth.DEG_TO_RAD), cos = Mth.cos(degrees * Mth.DEG_TO_RAD);
        for (PartModel.Box b : part.boxes()) {
            float y = (b.y0() + b.y1()) / 2 - 8, side = axle ? 8 - (b.z0() + b.z1()) / 2 : (b.x0() + b.x1()) / 2 - 8;
            float up = (y * cos + side * sin) / Math.max(Mth.length(side, y), 1.0E-3F);              // -1 at the bottom, 1 at the top
            int colour = ARGB.gray(low + (high - low) * (up + 1) / 2);
            PartModel.corners(b, (px, py, pz, u, v) -> vc.addVertex(pose, (px - 8) * SIZE, (py - 8) * SIZE, (pz - 8) * SIZE).setColor(colour).setUv(u, v)
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0, 1, 0));
        }
    }

    /** The golden haze: a pane {@code z} before the ring's middle, turned by {@code degrees}. */
    private static void haze(PoseStack.Pose pose, VertexConsumer vc, float scale, float z, float degrees) {
        float sin = Mth.sin(degrees * Mth.DEG_TO_RAD), cos = Mth.cos(degrees * Mth.DEG_TO_RAD);
        for (int i = 0; i < 4; i++) {
            float wide = HAZE_WIDE * scale, x = i > 1 ? wide : -wide, y = i == 0 || i == 3 ? wide : -wide;
            shining(pose, vc, x * cos - y * sin, MIDDLE * scale + x * sin + y * cos, z, i > 1 ? 1 : 0, y > 0 ? 0 : 1, 255);
        }
    }

    /** Star {@code k} of them: it grows, drifts a little and goes out, then comes again elsewhere round the ring. It always faces the viewer. */
    private static void star(PoseStack.Pose pose, VertexConsumer vc, Vector3f middle, Vector3f right, Vector3f up, int k, RenderState s) {
        float age = s.time + random(k) * EVERY;
        int life = (int) (age / EVERY);
        float t = (age - life * EVERY) / SHINES;
        if (t > 1) return;
        int seed = (int) s.blockPos.asLong() * 31 + life % (ROUND / EVERY) * 97 + (k + 1) * 7919;
        float turn = random(seed) * Mth.TWO_PI, far = random(seed + 1), before = s.scale * (-1.4F + 3.3F * random(seed + 2));
        far = s.scale * (far < 0.4F ? 1.0F + 2.0F * far : 1.8F + 2.5F * (far - 0.4F));
        Direction front = s.facing, side = front.getCounterClockWise();
        float x = far * Mth.sin(turn), y = far * Mth.cos(turn) + 0.25F * t;
        Vector3f at = new Vector3f(middle).add(side.getStepX() * x + front.getStepX() * before, y, side.getStepZ() * x + front.getStepZ() * before)
                .add((random(seed + 3) - 0.5F) * 0.7F * t, (random(seed + 4) - 0.5F) * 0.7F * t, (random(seed + 5) - 0.5F) * 0.7F * t);
        if (at.y < 0.1F) return;
        float shines = (float) Math.pow(Mth.sin(Mth.PI * t), 0.7), half = (0.2F + 0.32F * random(seed + 6)) * (0.5F + 0.5F * shines);
        int colour = 0, of = (int) (100 * random(seed + 7));
        while (of >= COLOURS[colour]) colour++;
        for (int i = 0; i < 4; i++) {
            float a = i > 1 ? half : -half, b = i == 0 || i == 3 ? half : -half;
            shining(pose, vc, at.x + right.x * a + up.x * b, at.y + right.y * a + up.y * b, at.z + right.z * a + up.z * b,
                    (colour + (i > 1 ? 1 : 0)) / 8.0F, b > 0 ? 0 : 1, (int) (255 * shines));
        }
    }

    private static void shining(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, float u, float v, int alpha) {
        vc.addVertex(pose, x, y, z).setColor(255, 255, 255, alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0, 1, 0);
    }

    private static float random(int seed) {
        return (HashCommon.murmurHash3(seed) >>> 8) / (float) (1 << 24);
    }
}
