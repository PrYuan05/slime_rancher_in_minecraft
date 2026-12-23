package com.pryuan.mcslime.client.model;

import com.mojang.math.Transformation;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.block.dispatch.BlockModelRotation;
import net.minecraft.client.renderer.item.CuboidItemModelWrapper;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ModelRenderProperties;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import org.joml.Matrix4fc;

/**
 * An item that glows all over (unstable food and plorts): every face is lit as if it faced the sky, so no side of it is shaded.
 * The game shades an item's faces by their direction whatever {@code light_emission} says; that only keeps the model bright
 * in the dark, so the model needs it as well. Drawn with the game's own render types: nothing extra to draw.
 *
 * <p>Item definition: {@code {"type": "mcslime:evenly_lit", "model": ...}}, the fields of {@code minecraft:model}.
 */
public final class EvenlyLitItemModel {
    private static final BakedNormals UP = BakedNormals.of(BakedNormals.pack(0.0F, 1.0F, 0.0F));

    private EvenlyLitItemModel() {}

    /** The same face, lit from above. */
    public static BakedQuad skyward(BakedQuad q) {
        return new BakedQuad(q.position0(), q.position1(), q.position2(), q.position3(), q.packedUV0(), q.packedUV1(), q.packedUV2(), q.packedUV3(),
                q.direction(), q.materialInfo(), UP, q.bakedColors());
    }

    public record Unbaked(CuboidItemModelWrapper.Unbaked plain) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = CuboidItemModelWrapper.Unbaked.MAP_CODEC.xmap(Unbaked::new, Unbaked::plain);

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            plain.resolveDependencies(resolver);
        }

        /** As {@link CuboidItemModelWrapper.Unbaked#bake}, with the faces turned to the sky. */
        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            ModelBaker baker = context.blockModelBaker();
            ResolvedModel model = baker.getModel(plain.model());
            TextureSlots textures = model.getTopTextureSlots();
            QuadCollection.Builder quads = new QuadCollection.Builder();
            for (BakedQuad q : model.bakeTopGeometry(textures, baker, BlockModelRotation.IDENTITY).getAll()) quads.addUnculledFace(skyward(q));
            return new CuboidItemModelWrapper(plain.tints(), quads.build(), ModelRenderProperties.fromResolvedModel(baker, model, textures),
                    Transformation.compose(transformation, plain.transformation()));
        }

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }
    }
}
