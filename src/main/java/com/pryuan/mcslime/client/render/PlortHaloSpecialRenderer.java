package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * Soft round glow behind a 3D plort (ground / item frame). A camera-facing quad through the cube centre with a
 * stepped radial gradient (textures/misc/plort_halo.png), tinted with the plort icon's outline colour, full bright.
 * The opaque cube in front hides the middle, so only the ring around it shows.
 */
public class PlortHaloSpecialRenderer implements NoDataSpecialModelRenderer {
    private static final Identifier TEX = McSlimeMod.id("textures/misc/plort_halo.png");
    /** Halo radius in model pixels (the cube is 8 px wide). */
    private static final float R = 9.0f;
    private final float r, g, b;

    public PlortHaloSpecialRenderer(int color) {
        this.r = (color >> 16 & 255) / 255f;
        this.g = (color >> 8 & 255) / 255f;
        this.b = (color & 255) / 255f;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
        Matrix4f m = poseStack.last().pose();
        Vector3f centre = m.transformPosition(new Vector3f(0.5f, 0.5f, 0.5f));
        float scale = m.getScale(new Vector3f()).x();
        poseStack.pushPose();
        poseStack.last().pose().identity().translate(centre);
        poseStack.last().normal().identity();
        poseStack.rotate(Minecraft.getInstance().gameRenderer.mainCamera().rotation());
        poseStack.scale(scale, scale, scale);
        float h = R / 16f;
        collector.submitCustomGeometry(poseStack, RenderTypes.entityTranslucentEmissive(TEX), (pose, vc) -> {
            float[][] v = {{-h, -h, 0, 1}, {h, -h, 1, 1}, {h, h, 1, 0}, {-h, h, 0, 0}};
            for (float[] p : v) {
                vc.addVertex(pose, p[0], p[1], 0f).setColor(r, g, b, 1f).setUv(p[2], p[3])
                  .setOverlay(overlay).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(pose, 0f, 0f, 1f);
            }
        });
        poseStack.popPose();
    }

    @Override
    public void getExtents(Consumer<Vector3fc> out) {
        float lo = (8 - R) / 16f, hi = (8 + R) / 16f;
        for (float x : new float[]{lo, hi}) for (float y : new float[]{lo, hi}) for (float z : new float[]{lo, hi}) {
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
            return new PlortHaloSpecialRenderer(color);
        }
    }
}
