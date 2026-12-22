package com.pryuan.mcslime.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.slime.SlimeSpecies;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.NoDataSpecialModelRenderer;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.Locale;
import java.util.function.Consumer;

/**
 * The plort statue's item: the same grey stone slime the placed statue shows ({@link PlortStatueRenderer}), unfed,
 * facing the viewer, instead of the old dome block model.
 */
public class PlortStatueSpecialRenderer implements NoDataSpecialModelRenderer {
    private final SlimeSpecies species;

    public PlortStatueSpecialRenderer(SlimeSpecies species) {
        this.species = species;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, int overlay, boolean foil, int outline) {
        // facing north, like a furnace's front: the side the block item's GUI view shows
        PlortStatueRenderer.submitStatue(poseStack, collector, species, 180.0F, false, null, light, 1.0F, 0.0F, 1);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> out) {
        for (float x : new float[]{0F, 1F}) for (float y : new float[]{0F, 1.2F}) for (float z : new float[]{0F, 1F}) {
            out.accept(new Vector3f(x, y, z));
        }
    }

    public record Unbaked(String species) implements NoDataSpecialModelRenderer.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.STRING.optionalFieldOf("species", "pink").forGetter(Unbaked::species)).apply(i, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<Void> bake(SpecialModelRenderer.BakingContext ctx) {
            SlimeSpecies sp;
            try {
                sp = SlimeSpecies.valueOf(species.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                sp = SlimeSpecies.PINK;
            }
            return new PlortStatueSpecialRenderer(sp);
        }
    }
}
