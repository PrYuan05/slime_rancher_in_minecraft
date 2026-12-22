package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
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
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The barred copper gate on its way into the floor ({@link LabyrinthCopperGateBlock}): shut it is a block model and down it is
 * not there, so this draws it only while it sinks. What is under the floor is cut off, so nothing hangs out of a ceiling below.
 */
public class LabyrinthCopperGateRenderer implements BlockEntityRenderer<LabyrinthCopperGateBlockEntity, LabyrinthCopperGateRenderer.RenderState> {
    /** The whole gate, straight, its foot at y = 0, its middle at x = z = 8 px, a quarter of its size (scripts/sr2/labyrinth_copper_gate.py). */
    private static final String PART = "labyrinth_copper_gate";
    private static final float SIZE = 4.0F;
    private static final Identifier TEXTURE = PixelBoxes.blockTexture("labyrinth_copper_gate");

    public LabyrinthCopperGateRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public boolean sinking;
        public int turn;
        public float depth;
        /** The light the shut gate's models get: those of the lower and of the upper half. */
        public final int[] light = new int[2];
        public CardinalLighting shade = CardinalLighting.DEFAULT;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(LabyrinthCopperGateBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(4.0, 0.0, 4.0).expandTowards(0.0, LabyrinthCopperGateBlock.HEIGHT, 0.0);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public void extractRenderState(LabyrinthCopperGateBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        state.sinking = be.getBlockState().getValue(LabyrinthCopperGateBlock.GATE) == LabyrinthCopperGateBlock.Gate.SINKING;
        state.turn = be.getBlockState().getValue(LabyrinthCopperGateBlock.TURN);
        state.depth = be.depthNow(partialTick);
        if (be.getLevel() == null) return;
        BlockPos second = LabyrinthCopperGateBlock.step(be.getBlockPos(), state.turn, 1);
        state.light[0] = LightCoordsUtil.getLightCoords(be.getLevel(), second.above());
        state.light[1] = LightCoordsUtil.getLightCoords(be.getLevel(), second.above(3));
        if (be.getLevel() instanceof ClientLevel level) state.shade = level.cardinalLighting();
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!s.sinking) return;
        double a = Math.toRadians(45 * s.turn), n = (LabyrinthCopperGateBlock.columns(s.turn) - 1) / 2.0;     // from the first cell to the gate's middle
        poseStack.pushPose();
        poseStack.translate(0.5 + n * Math.round(Math.cos(a)), -s.depth, 0.5 - n * Math.round(Math.sin(a)));
        poseStack.rotateDegrees(Axis.YP, 45.0F * s.turn);
        poseStack.translate(-0.5 * SIZE, 0.0, -0.5 * SIZE);
        PartModel model = PartModel.get(PART);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutout(TEXTURE), (pose, vc) -> above(model, pose, vc, s, 16.0F * s.depth / SIZE));
        poseStack.popPose();
    }

    /** The corners of a box's faces as they are drawn, 0 or 1 for the low or the high side of x, y and z; faces as in {@link PartModel.Box#uv}. */
    private static final int[][][] CORNERS = {
            {{0, 1, 1}, {0, 0, 1}, {1, 0, 1}, {1, 1, 1}}, {{1, 1, 0}, {1, 0, 0}, {0, 0, 0}, {0, 1, 0}},
            {{1, 1, 1}, {1, 0, 1}, {1, 0, 0}, {1, 1, 0}}, {{0, 1, 0}, {0, 0, 0}, {0, 0, 1}, {0, 1, 1}},
            {{0, 1, 0}, {0, 1, 1}, {1, 1, 1}, {1, 1, 0}}, {{0, 0, 1}, {0, 0, 0}, {1, 0, 0}, {1, 0, 1}}};
    private static final float[][] NORMALS = {{0, 0, 1}, {0, 0, -1}, {1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}};

    /**
     * Draws the part of the model over the level {@code floor} (px): every face cut along it. A face gets the brightness it has in
     * the shut gate's block model, by the side of the world it looks to, or the gate would change its look as it sets off; the
     * normal straight up keeps the entity shader from shading it again.
     */
    private static void above(PartModel model, PoseStack.Pose pose, VertexConsumer vc, RenderState s, float floor) {
        double a = Math.toRadians(45 * s.turn);
        for (PartModel.Box b : model.boxes()) {
            int light = s.light[(b.y0() + b.y1()) / 2 * SIZE < 40.0F ? 0 : 1];
            for (int f = 0; f < 6; f++) {
                float[] uv = b.uv()[f];
                if (uv == null) continue;
                List<float[]> face = new ArrayList<>(4);
                for (int i = 0; i < 4; i++) {
                    int[] c = CORNERS[f][i];
                    float[] p = turned(b.rot(), b.origin(), c[0] == 0 ? b.x0() : b.x1(), c[1] == 0 ? b.y0() : b.y1(), c[2] == 0 ? b.z0() : b.z1());
                    face.add(new float[] {p[0], p[1], p[2], uv[i < 2 ? 0 : 2], uv[i == 0 || i == 3 ? 1 : 3]});
                }
                List<float[]> cut = cut(face, floor);
                if (cut.size() < 3) continue;
                float[] n = turned(b.rot(), new float[3], NORMALS[f][0], NORMALS[f][1], NORMALS[f][2]);
                int colour = ARGB.gray(s.shade.byFace(side(n[0] * Math.cos(a) + n[2] * Math.sin(a), n[1], n[2] * Math.cos(a) - n[0] * Math.sin(a))));
                for (int i = 1; i + 1 < cut.size(); i += 2) {
                    for (float[] v : List.of(cut.getFirst(), cut.get(i), cut.get(i + 1), cut.get(Math.min(i + 2, cut.size() - 1)))) {
                        vc.addVertex(pose, v[0] * SIZE / 16.0F, v[1] * SIZE / 16.0F, v[2] * SIZE / 16.0F).setColor(colour).setUv(v[3], v[4])
                                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
                    }
                }
            }
        }
    }

    /** The side of the world a face looks to most, as FaceBakery picks it for a block model: of two as near, north or south. */
    private static Direction side(double x, double y, double z) {
        double ax = Math.abs(x) - 1.0E-3, ay = Math.abs(y), az = Math.abs(z);
        if (ay >= az && ay >= ax) return y < 0 ? Direction.DOWN : Direction.UP;
        if (az >= ax) return z < 0 ? Direction.NORTH : Direction.SOUTH;
        return x < 0 ? Direction.WEST : Direction.EAST;
    }

    private static float[] turned(float @Nullable [] m, float[] o, float x, float y, float z) {
        if (m == null) return new float[] {x, y, z};
        float a = x - o[0], b = y - o[1], c = z - o[2];
        return new float[] {m[0] * a + m[1] * b + m[2] * c + o[0], m[3] * a + m[4] * b + m[5] * c + o[1], m[6] * a + m[7] * b + m[8] * c + o[2]};
    }

    /** What is left of a face (corners x y z u v, in order round it) at and over the level y = {@code floor}. */
    static List<float[]> cut(List<float[]> face, float floor) {
        List<float[]> out = new ArrayList<>(5);
        for (int i = 0; i < face.size(); i++) {
            float[] p = face.get(i), q = face.get((i + 1) % face.size());
            if (p[1] >= floor) out.add(p);
            if (p[1] >= floor != q[1] >= floor) {
                float t = (floor - p[1]) / (q[1] - p[1]);
                float[] c = new float[5];
                for (int k = 0; k < 5; k++) c[k] = p[k] + t * (q[k] - p[k]);
                out.add(c);
            }
        }
        return out;
    }
}
