package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.pryuan.mcslime.block.LabyrinthCopperGateBlock.Gate;
import com.pryuan.mcslime.block.WaterworksGateBlock;
import com.pryuan.mcslime.block.WaterworksGateBlock.Size;
import com.pryuan.mcslime.block.WaterworksGateBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.level.CardinalLighting;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The leaf of the Waterworks' steel gate ({@link WaterworksGateBlock}), shut and on its way down: a round frame, four bars down to the sill, a
 * small arc in each lower corner and, in the smaller gate, half a ring under the crown, as SR2 has them. Its curves are cut from
 * wedges that meet edge to edge, so nothing lies over anything else and nothing flickers. What is under the sill's top is cut off.
 */
public class WaterworksGateRenderer implements BlockEntityRenderer<WaterworksGateBlockEntity, WaterworksGateRenderer.RenderState> {
    /** One picture 8 blocks wide: the whole gate fits on it, 16 texels a block, with no edge of the picture in it. */
    private static final Identifier TEXTURE = PixelBoxes.blockTexture("waterworks_steel_smooth");
    private static final float SHEET = 128.0F;
    private static final Map<Size, List<Face>> LEAVES = new EnumMap<>(Size.class);

    /** Four corners in order round it: x along the gate from its middle, y up from the floor, z through it (px), u, v; how bright it is. */
    record Face(List<float[]> corners, float shade, boolean high) {}

    public WaterworksGateRenderer(BlockEntityRendererProvider.Context context) {}

    public static class RenderState extends BlockEntityRenderState {
        public Size size = Size.GREAT;
        public boolean there;
        public boolean alongZ;
        public float depth;
        /** The light at the foot and under the arch. */
        public final int[] light = new int[2];
        public CardinalLighting shade = CardinalLighting.DEFAULT;
    }

    @Override
    public RenderState createRenderState() {
        return new RenderState();
    }

    @Override
    public AABB getRenderBoundingBox(WaterworksGateBlockEntity be) {
        return new AABB(be.getBlockPos()).inflate(4.0, 0.0, 4.0).expandTowards(0.0, 8.0, 0.0);
    }

    @Override
    public int getViewDistance() {
        return 128;
    }

    @Override
    public void extractRenderState(WaterworksGateBlockEntity be, RenderState state, float partialTick, Vec3 cameraPos,
                                   @Nullable ModelFeatureRenderer.CrumblingOverlay crumblingOverlay) {
        BlockEntityRenderer.super.extractRenderState(be, state, partialTick, cameraPos, crumblingOverlay);
        state.there = be.getLevel() != null && be.getBlockState().getBlock() instanceof WaterworksGateBlock && be.getBlockState().getValue(WaterworksGateBlock.GATE) != Gate.OPEN;
        if (!state.there) return;
        state.size = ((WaterworksGateBlock) be.getBlockState().getBlock()).size;
        state.alongZ = be.getBlockState().getValue(WaterworksGateBlock.AXIS) == Direction.Axis.Z;
        state.depth = be.getBlockState().getValue(WaterworksGateBlock.GATE) == Gate.SINKING ? be.depthNow(partialTick) : 0.0F;
        state.light[0] = LightCoordsUtil.getLightCoords(be.getLevel(), be.getBlockPos().above());
        state.light[1] = LightCoordsUtil.getLightCoords(be.getLevel(), be.getBlockPos().above(state.size == Size.GREAT ? 5 : 3));
        if (be.getLevel() instanceof ClientLevel level) state.shade = level.cardinalLighting();
    }

    @Override
    public void submit(RenderState s, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if (!s.there) return;
        poseStack.pushPose();
        if (s.alongZ) {                                      // its middle is the low edge of the first cell
            poseStack.translate(1.0, 0.0, 0.0);
            poseStack.rotateDegrees(Axis.YP, -90.0F);
        }
        poseStack.translate(0.0, -s.depth, 0.0);
        List<Face> leaf = leaf(s.size);
        float floor = 16.0F * s.depth + s.size.sill, up = s.shade.byFace(Direction.UP);
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(TEXTURE), (pose, vc) -> {
            for (Face f : leaf) face(f, pose, vc, floor, ARGB.gray(Math.min(1.0F, up * f.shade)), s.light[f.high ? 1 : 0]);
        });
        poseStack.popPose();
    }

    private static void face(Face f, PoseStack.Pose pose, VertexConsumer vc, float floor, int colour, int light) {
        List<float[]> cut = LabyrinthCopperGateRenderer.cut(f.corners, floor);
        for (int i = 1; i + 1 < cut.size(); i += 2) {
            for (float[] v : List.of(cut.getFirst(), cut.get(i), cut.get(i + 1), cut.get(Math.min(i + 2, cut.size() - 1)))) {
                vc.addVertex(pose, v[0] / 16.0F, v[1] / 16.0F, v[2] / 16.0F).setColor(colour).setUv(v[3], v[4])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
            }
        }
    }

    // --- its shape

    static synchronized List<Face> leaf(Size size) {
        return LEAVES.computeIfAbsent(size, WaterworksGateRenderer::build);
    }

    private static List<Face> build(Size size) {
        List<Face> out = new ArrayList<>();
        boolean great = size == Size.GREAT;
        int r = size.radius, y = size.spring, band = great ? 11 : 10;
        frame(out, r - band, r, y, 3, 13, 1.0F);
        frame(out, r - band - 2, r - band, y, 5, 11, 0.8F);    // a thinner edge inside it
        int[][] bars = great ? new int[][] {{5, 14}, {21, 30}} : new int[][] {{4, 11}, {15, 22}};
        int in = r - band - 1;
        for (int[] b : bars) {
            float top = y + (float) Math.sqrt(in * in - b[0] * b[0]);          // to where its inner edge meets the frame
            for (int way : new int[] {-1, 1}) box(out, way * b[0], way * b[1], 0, top, 6, 10, b == bars[0] ? 0.95F : 0.9F);
        }
        // an arc in each lower corner: a leg and a quarter of a ring
        int middle = great ? 41 : 25, foot = 15, r0 = great ? 11 : 7, r1 = great ? 19 : 12;
        for (int way : new int[] {-1, 1}) {
            ring(out, way * middle, foot, r0, r1, 4, 12, way > 0 ? 90 : 0, way > 0 ? 180 : 90, 6, 1.0F);
            box(out, way * (middle - r1), way * (middle - r0), 0, foot, 4, 12, 1.0F);
        }
        if (!great) ring(out, 0, y + r - band - 1, 7, 12, 4, 12, 180, 360, 12, 1.0F);
        return List.copyOf(out);
    }

    /** A round arch on two legs, from r0 to r1 px of the middle. */
    private static void frame(List<Face> out, int r0, int r1, int spring, int z0, int z1, float shade) {
        ring(out, 0, spring, r0, r1, z0, z1, 0, 180, 24, shade);
        for (int way : new int[] {-1, 1}) box(out, way * r0, way * r1, 0, spring, z0, z1, shade);
    }

    private static void box(List<Face> out, float a, float b, float y0, float y1, float z0, float z1, float shade) {
        float x0 = Math.min(a, b), x1 = Math.max(a, b);
        prism(out, new float[][] {{x0, y0}, {x1, y0}, {x1, y1}, {x0, y1}}, z0, z1, shade, true);
    }

    /** Wedges round (x, y), a0 to a1 degrees counted from +x up. */
    private static void ring(List<Face> out, float x, float y, float r0, float r1, float z0, float z1, float a0, float a1, int n, float shade) {
        for (int i = 0; i < n; i++) {
            double a = Math.toRadians(a0 + (a1 - a0) * i / n), b = Math.toRadians(a0 + (a1 - a0) * (i + 1) / n);
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a), cb = (float) Math.cos(b), sb = (float) Math.sin(b);
            prism(out, new float[][] {{x + r0 * ca, y + r0 * sa}, {x + r1 * ca, y + r1 * sa}, {x + r1 * cb, y + r1 * sb}, {x + r0 * cb, y + r0 * sb}}, z0, z1, shade, false);
        }
    }

    /** A flat piece z0 to z1 px through the gate; p: its outline from the front, counterclockwise. ends: whether its sides 0 and 2 can be seen, too. */
    private static void prism(List<Face> out, float[][] p, float z0, float z1, float shade, boolean box) {
        float middle = Arrays.stream(p).map(q -> q[1]).reduce(0.0F, Float::sum) / 4;
        boolean high = middle > 48;
        List<float[]> front = new ArrayList<>(4), back = new ArrayList<>(4);
        for (int i = 0; i < 4; i++) {
            float[] a = p[i], b = p[3 - i];
            front.add(corner(a[0], a[1], z1, a[0], a[1]));
            back.add(corner(b[0], b[1], z0, -b[0], b[1]));
        }
        out.add(new Face(front, shade, high));
        out.add(new Face(back, shade, high));
        for (int i = box ? 0 : 1; i < 4; i += box ? 1 : 2) {
            float[] a = p[i], b = p[(i + 1) % 4];
            float dx = b[0] - a[0], dy = b[1] - a[1], up = -dx / (float) Math.hypot(dx, dy);          // the side's outward normal is (dy, -dx)
            if (box && up < -0.9F) continue;                     // a foot is in the sill
            boolean flat = Math.abs(dx) > Math.abs(dy);          // the picture runs on over the edge, through the gate
            out.add(new Face(List.of(side(a, z1, z1 - z0, flat, false), side(a, z0, z1 - z0, flat, true), side(b, z0, z1 - z0, flat, true), side(b, z1, z1 - z0, flat, false)),
                    shade * (up > 0 ? 0.82F + 0.18F * up : 0.82F + 0.2F * up), high));
        }
    }

    private static float[] side(float[] p, float z, float deep, boolean flat, boolean far) {
        float more = far ? deep : 0;
        return corner(p[0], p[1], z, flat ? p[0] : p[0] + more, flat ? p[1] - more : p[1]);
    }

    /** x, y, z in px, and the place on the picture that is px along and up from its lower middle. */
    private static float[] corner(float x, float y, float z, float along, float up) {
        return new float[] {x, y, z, (64 + along) / SHEET, (SHEET - 2 - up) / SHEET};
    }
}
