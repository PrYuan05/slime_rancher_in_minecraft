package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * Solid outline around a 3D plort cube (inverted hull): a slightly larger cube in the icon's outline colour whose
 * faces point inward, so back-face culling leaves only the far side visible as a rim around the silhouette.
 * Unlit (full bright, flat normal) so the stroke reads as one flat colour like the icon's 1 px outline.
 */
public class PlortOutlineSpecialRenderer implements NoDataSpecialModelRenderer {
    /** Cube is 4..12 px; the hull adds this many px on every side. */
    private static final float W = 0.85f;
    private static final float LO = (4 - W) / 16f, HI = (12 + W) / 16f;
    /** True while a statue holds its plort (render thread only): SR2's sits in the frame without a line round it. */
    static boolean hidden;
    private final float r, g, b;

    public PlortOutlineSpecialRenderer(int color) {
        this.r = (color >> 16 & 255) / 255f;
        this.g = (color >> 8 & 255) / 255f;
        this.b = (color & 255) / 255f;
    }

    private void v(PoseStack.Pose pose, VertexConsumer vc, float x, float y, float z, int overlay) {
        vc.addVertex(pose, x, y, z).setColor(r, g, b, 1f).setUv(0.5f, 0.5f).setOverlay(overlay)
          .setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0f, 1f, 0f);
    }

    /** Quads are listed outward counter-clockwise and emitted reversed, so they face inward and get culled on the near side. */
    private void face(PoseStack.Pose pose, VertexConsumer vc, float[][] q, int overlay) {
        for (int i = 3; i >= 0; i--) v(pose, vc, q[i][0], q[i][1], q[i][2], overlay);
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
        if (hidden) return;
        float l = LO, h = HI;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityCutoutCull(SlimeBodyMesh.WHITE), (pose, vc) -> {
            face(pose, vc, new float[][]{{l, h, l}, {l, h, h}, {h, h, h}, {h, h, l}}, overlay);   // up
            face(pose, vc, new float[][]{{l, l, l}, {h, l, l}, {h, l, h}, {l, l, h}}, overlay);   // down
            face(pose, vc, new float[][]{{l, l, h}, {h, l, h}, {h, h, h}, {l, h, h}}, overlay);   // south (+z)
            face(pose, vc, new float[][]{{h, l, l}, {l, l, l}, {l, h, l}, {h, h, l}}, overlay);   // north (-z)
            face(pose, vc, new float[][]{{h, l, h}, {h, l, l}, {h, h, l}, {h, h, h}}, overlay);   // east (+x)
            face(pose, vc, new float[][]{{l, l, l}, {l, l, h}, {l, h, h}, {l, h, l}}, overlay);   // west (-x)
        });
    }

    @Override
    public void getExtents(Consumer<Vector3fc> out) {
        for (float x : new float[]{LO, HI}) for (float y : new float[]{LO, HI}) for (float z : new float[]{LO, HI}) {
            out.accept(new Vector3f(x, y, z));
        }
    }

    public record Unbaked(int color) implements NoDataSpecialModelRenderer.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.INT.fieldOf("color").forGetter(Unbaked::color)).apply(i, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<Void> bake(SpecialModelRenderer.BakingContext ctx) {
            return new PlortOutlineSpecialRenderer(color);
        }
    }
}
