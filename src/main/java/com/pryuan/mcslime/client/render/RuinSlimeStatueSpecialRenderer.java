package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.block.RuinSlimeStatueBlock;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.Locale;
import java.util.function.Consumer;

/** A carved stone slime's item: the statue itself, facing the viewer. */
public class RuinSlimeStatueSpecialRenderer implements NoDataSpecialModelRenderer {
    private final RuinSlimeStatueBlock.Face face;

    public RuinSlimeStatueSpecialRenderer(RuinSlimeStatueBlock.Face face) { this.face = face; }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
        poseStack.pushPose();
        poseStack.translate(0.5, 0.0, 0.5);
        RuinSlimeStatueRenderer.submitStatue(poseStack, collector, face, 180.0F, 0.0F, 0.0F, 1.0F, 1, light, false);
        poseStack.popPose();
    }

    @Override
    public void getExtents(Consumer<Vector3fc> out) {
        for (float x : new float[]{0F, 1F}) for (float y : new float[]{0F, 1F}) for (float z : new float[]{0F, 1F}) out.accept(new Vector3f(x, y, z));
    }

    public record Unbaked(String face) implements NoDataSpecialModelRenderer.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.fieldOf("face").forGetter(Unbaked::face)).apply(i, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() { return MAP_CODEC; }

        @Override
        public SpecialModelRenderer<Void> bake(SpecialModelRenderer.BakingContext ctx) {
            return new RuinSlimeStatueSpecialRenderer(RuinSlimeStatueBlock.Face.valueOf(face.toUpperCase(Locale.ROOT)));
        }
    }
}
