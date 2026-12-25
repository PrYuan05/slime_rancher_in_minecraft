package com.pryuan.mcslime.client.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.cuboid.CuboidModel;
import net.minecraft.client.resources.model.cuboid.CuboidModelElement;
import net.minecraft.client.resources.model.cuboid.UnbakedCuboidGeometry;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.neoforge.client.model.block.CustomBlockModelDefinition;
import org.joml.Vector3fc;

/**
 * A block of thousands of small parts whose models all stand in its one blockstate file. Fifteen thousand model files take the
 * game many seconds to find, open and read one by one.
 *
 * <p>Blockstate JSON: {@code {"neoforge:definition_type": "mcslime:parts", "property": "part", "textures": {...}, "parts": ["...", ...]}}.
 * Entry n of {@code parts} is the {@code elements} list of a model written out as text, with ' for its quotes, drawn where the
 * block's whole-number property is n. Text, because the whole file read into Json objects takes hundreds of megabytes. All parts
 * share {@code textures} (with {@code particle}) and have no ambient occlusion.
 */
public record PartsBlockDefinition(String property, Map<String, Identifier> textures, List<String> parts) implements CustomBlockModelDefinition {
    public static final MapCodec<PartsBlockDefinition> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("property").forGetter(PartsBlockDefinition::property),
            Codec.unboundedMap(Codec.STRING, Identifier.CODEC).fieldOf("textures").forGetter(PartsBlockDefinition::textures),
            Codec.STRING.listOf().fieldOf("parts").forGetter(PartsBlockDefinition::parts))
            .apply(i, PartsBlockDefinition::new));

    @Override
    public Map<BlockState, BlockStateModel.UnbakedRoot> instantiate(StateDefinition<Block, BlockState> states, Supplier<String> source) {
        if (!(states.getProperty(property) instanceof IntegerProperty number)) {
            throw new IllegalArgumentException("no whole-number property " + property + " for " + source.get());
        }
        TextureSlots.Data.Builder data = new TextureSlots.Data.Builder();
        textures.forEach((slot, texture) -> data.addTexture(slot, new Material(texture)));
        TextureSlots slots = new TextureSlots.Resolver().addLast(data.build()).resolve(source::get);
        Map<BlockState, BlockStateModel.UnbakedRoot> out = new IdentityHashMap<>();
        for (BlockState state : states.getPossibleStates()) {
            int n = state.getValue(number);
            if (n < parts.size()) {
                out.put(state, new Part(parts.get(n), slots, () -> source.get() + " part " + n));
            }
        }
        return out;
    }

    @Override
    public MapCodec<? extends CustomBlockModelDefinition> codec() {
        return MAP_CODEC;
    }

    private record Part(String elements, TextureSlots slots, ModelDebugName name) implements BlockStateModel.UnbakedRoot {
        @Override
        public BlockStateModel bake(BlockState state, ModelBaker baker) {
            return new Drawn(this, new LateBaker(baker.materials()), ResolvedModel.resolveParticleMaterial(slots, baker, name));
        }

        private BlockStateModelPart quads(ModelBaker baker, Material.Baked particle) {
            List<CuboidModelElement> list = List.of(CuboidModel.GSON.fromJson(elements, CuboidModelElement[].class));
            return new SimpleModelWrapper(UnbakedCuboidGeometry.bake(list, slots, baker, Variant.SimpleModelState.DEFAULT.asModelState(), name), false, particle);
        }

        @Override
        public Object visualEqualityGroup(BlockState state) {
            return this;
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            // no model files
        }

        /** One of a kind: the game compares these by the thousand, and comparing the elements themselves is slow. */
        @Override
        public boolean equals(Object other) {
            return this == other;
        }

        @Override
        public int hashCode() {
            return System.identityHashCode(this);
        }
    }

    /**
     * A part's model, worked out the first time it is drawn and then kept: a world shows a few hundred of the tens of thousands at once.
     * Chunks are built on several threads, so it is worked out under a lock.
     */
    private static final class Drawn implements BlockStateModel {
        private final Material.Baked particle;
        private Part part;
        private ModelBaker baker;
        private volatile BlockStateModelPart model;

        Drawn(Part part, ModelBaker baker, Material.Baked particle) {
            this.part = part;
            this.baker = baker;
            this.particle = particle;
        }

        private BlockStateModelPart model() {
            BlockStateModelPart done = model;
            if (done == null) {
                synchronized (this) {
                    done = model;
                    if (done == null) {
                        model = done = part.quads(baker, particle);
                        part = null;
                        baker = null;
                    }
                }
            }
            return done;
        }

        @Override
        public void collectParts(RandomSource random, List<BlockStateModelPart> output) {
            output.add(model());
        }

        @Override
        public Material.Baked particleMaterial() {
            return particle;
        }

        @Override
        public int materialFlags() {
            return model().materialFlags();
        }

        @Override
        public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
            return this;
        }
    }

    /** What working out a part needs once loading is over: the textures. The game's own baker would keep every model file it read in memory. */
    private record LateBaker(MaterialBaker materials) implements ModelBaker, ModelBaker.Interner {
        @Override
        public ModelBaker.Interner interner() {
            return this;
        }

        @Override
        public Vector3fc vector(Vector3fc vector) {
            return vector;
        }

        @Override
        public BakedQuad.MaterialInfo materialInfo(BakedQuad.MaterialInfo material) {
            return material;
        }

        @Override
        public ResolvedModel getModel(Identifier location) {
            throw new UnsupportedOperationException();
        }

        @Override
        public BlockStateModelPart missingBlockModelPart() {
            throw new UnsupportedOperationException();
        }

        @Override
        public <T> T compute(ModelBaker.SharedOperationKey<T> key) {
            return key.compute(this);
        }
    }
}
