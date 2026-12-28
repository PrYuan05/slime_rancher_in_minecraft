package com.pryuan.mcslime.client.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import net.minecraft.client.model.geom.builders.UVPair;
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
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.neoforge.client.model.block.CustomBlockModelDefinition;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * A block of thousands of small parts whose models all stand in its one blockstate file. Fifteen thousand model files take the
 * game many seconds to find, open and read one by one.
 *
 * <p>Blockstate JSON: {@code {"neoforge:definition_type": "mcslime:parts", "property": "part", "textures": {...}, "parts": ["...", ...]}}.
 * Entry n of {@code parts} is the {@code elements} list of a model written out as text, with ' for its quotes, drawn where the
 * block's whole-number property is n. Text, because the whole file read into Json objects takes hundreds of megabytes. All parts
 * share {@code textures} (with {@code particle}) and have no ambient occlusion.
 *
 * <p>An element may be a triangle instead of a box: {@code {"corners": [[x, y, z], [x, y, z], [x, y, z]], "faces": {"up": {"texture": "#..."}}}},
 * seen from the side its corners run round against the clock, in a texture of one colour. Triangles that share their corners make a bent
 * surface without a slit, which boxes cut from corner to corner by their texture do not.
 *
 * <p>With a list of {@code "uv"} beside its {@code "texture"}, one [u, v] for each corner from 0 to 1, a face shows its texture there, and may have
 * four corners: {@code {"corners": [...], "uv": [[u, v], ...], "texture": "#..."}}. The curled plants are made of these.
 *
 * <p>{@code "laid": ["...", ...]}, which may be left out, names the slots whose pictures lie on the world ({@link LaidQuad}); the uv written
 * for their faces does not count.
 *
 * <p>{@code "rims": {"...": ["...", "..."]}}, which may be left out, names the slots whose broad faces get an edge, lit above and dark below ({@link TrimRims}).
 */
public record PartsBlockDefinition(String property, Map<String, Identifier> textures, List<String> parts, List<String> laid, Map<String, List<String>> rims) implements CustomBlockModelDefinition {
    public static final MapCodec<PartsBlockDefinition> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("property").forGetter(PartsBlockDefinition::property),
            Codec.unboundedMap(Codec.STRING, Identifier.CODEC).fieldOf("textures").forGetter(PartsBlockDefinition::textures),
            Codec.STRING.listOf().fieldOf("parts").forGetter(PartsBlockDefinition::parts),
            Codec.STRING.listOf().optionalFieldOf("laid", List.of()).forGetter(PartsBlockDefinition::laid),
            Codec.unboundedMap(Codec.STRING, Codec.STRING.listOf()).optionalFieldOf("rims", Map.of()).forGetter(PartsBlockDefinition::rims))
            .apply(i, PartsBlockDefinition::new));

    @Override
    public Map<BlockState, BlockStateModel.UnbakedRoot> instantiate(StateDefinition<Block, BlockState> states, Supplier<String> source) {
        if (!(states.getProperty(property) instanceof IntegerProperty number)) {
            throw new IllegalArgumentException("no whole-number property " + property + " for " + source.get());
        }
        TextureSlots.Data.Builder data = new TextureSlots.Data.Builder();
        textures.forEach((slot, texture) -> data.addTexture(slot, new Material(texture)));
        TextureSlots slots = new TextureSlots.Resolver().addLast(data.build()).resolve(source::get);
        Set<Identifier> onWorld = laid.stream().map(textures::get).collect(Collectors.toUnmodifiableSet());
        Map<BlockState, BlockStateModel.UnbakedRoot> out = new IdentityHashMap<>();
        for (BlockState state : states.getPossibleStates()) {
            int n = state.getValue(number);
            if (n < parts.size()) {
                out.put(state, new Part(parts.get(n), slots, onWorld, rims, () -> source.get() + " part " + n));
            }
        }
        return out;
    }

    @Override
    public MapCodec<? extends CustomBlockModelDefinition> codec() {
        return MAP_CODEC;
    }

    private record Part(String elements, TextureSlots slots, Set<Identifier> laid, Map<String, List<String>> rims, ModelDebugName name) implements BlockStateModel.UnbakedRoot {
        @Override
        public BlockStateModel bake(BlockState state, ModelBaker baker) {
            return new Drawn(this, new LateBaker(baker.materials()), ResolvedModel.resolveParticleMaterial(slots, baker, name));
        }

        private Quads quads(ModelBaker baker, Material.Baked particle) {
            List<CuboidModelElement> boxes = new ArrayList<>();
            QuadCollection.Builder quads = new QuadCollection.Builder();
            for (JsonElement element : JsonParser.parseString(elements).getAsJsonArray()) {
                JsonObject object = element.getAsJsonObject();
                if (object.has("corners")) {
                    quads.addUnculledFace(object.has("uv") ? textured(object, baker) : triangle(object, baker));
                } else {
                    CuboidModelElement box = CuboidModel.GSON.fromJson(object, CuboidModelElement.class);
                    boxes.add(box);
                    for (TrimRims.Rim rim : TrimRims.of(box, rims)) {
                        List<Vector3f> at = rim.corners();
                        quads.addUnculledFace(flat(at.get(0), at.get(1), at.get(2), at.get(3), "#" + rim.slot(), box.shadeDirectionOverride(), baker));
                    }
                }
            }
            quads.addAll(UnbakedCuboidGeometry.bake(boxes, slots, baker, Variant.SimpleModelState.DEFAULT.asModelState(), name));
            QuadCollection all = quads.build();
            QuadCollection.Builder still = new QuadCollection.Builder();
            List<LaidQuad> onWorld = new ArrayList<>();
            for (BakedQuad quad : all.getAll()) {                          // a part has no culled faces: its pieces lie anywhere in the block
                if (laid.contains(quad.materialInfo().sprite().contents().name())) {
                    onWorld.add(LaidQuad.of(quad));
                } else {
                    still.addUnculledFace(quad);
                }
            }
            return onWorld.isEmpty() ? new Quads(new SimpleModelWrapper(all, false, particle), List.of())
                    : new Quads(new SimpleModelWrapper(still.build(), false, particle), List.copyOf(onWorld));
        }

        /** A quad whose last two corners are one: exactly the corners written, so that neighbours meet in the same edge. */
        private BakedQuad triangle(JsonObject element, ModelBaker baker) {
            JsonArray corners = element.getAsJsonArray("corners");
            Vector3f[] at = new Vector3f[3];
            for (int i = 0; i < 3; i++) {
                JsonArray c = corners.get(i).getAsJsonArray();
                at[i] = new Vector3f(c.get(0).getAsFloat(), c.get(1).getAsFloat(), c.get(2).getAsFloat()).div(16);
            }
            return flat(at[0], at[1], at[2], at[2], element.getAsJsonObject("faces").getAsJsonObject("up").get("texture").getAsString(), Direction.UP, baker);
        }

        /** A face of one colour, that of its texture's middle; one of a texture that lies on the world gets its place there later. */
        private BakedQuad flat(Vector3f a, Vector3f b, Vector3f c, Vector3f d, String texture, @Nullable Direction shade, ModelBaker baker) {
            Vector3f normal = new Vector3f(b).sub(a).cross(new Vector3f(c).sub(a));
            Material.Baked material = baker.materials().resolveSlot(slots, texture, name);
            BakedQuad.MaterialInfo info = BakedQuad.MaterialInfo.of(material, material.sprite().contents().computeTransparency(0, 0, 1, 1), -1, shade, 0, false);
            long middle = UVPair.pack(material.sprite().getU(0.5F), material.sprite().getV(0.5F));
            return new BakedQuad(a, b, c, d, middle, middle, middle, middle, Direction.getApproximateNearest(normal.x, normal.y, normal.z), info);
        }

        /** Three or four corners, each with its place in the texture. A triangle's last corner stands twice. */
        private BakedQuad textured(JsonObject element, ModelBaker baker) {
            JsonArray corners = element.getAsJsonArray("corners");
            JsonArray places = element.getAsJsonArray("uv");
            Material.Baked material = baker.materials().resolveSlot(slots, element.get("texture").getAsString(), name);
            Vector3f[] at = new Vector3f[4];
            long[] uv = new long[4];
            for (int i = 0; i < 4; i++) {
                JsonArray c = corners.get(Math.min(i, corners.size() - 1)).getAsJsonArray();
                JsonArray p = places.get(Math.min(i, corners.size() - 1)).getAsJsonArray();
                at[i] = new Vector3f(c.get(0).getAsFloat(), c.get(1).getAsFloat(), c.get(2).getAsFloat()).div(16);
                uv[i] = UVPair.pack(material.sprite().getU(p.get(0).getAsFloat()), material.sprite().getV(p.get(1).getAsFloat()));
            }
            Vector3f normal = new Vector3f(at[2]).sub(at[0]).cross(new Vector3f(at[3]).sub(at[1]));
            BakedQuad.MaterialInfo info = BakedQuad.MaterialInfo.of(material, material.sprite().contents().computeTransparency(0, 0, 1, 1), -1, Direction.UP, 0, false);
            return new BakedQuad(at[0], at[1], at[2], at[3], uv[0], uv[1], uv[2], uv[3], Direction.getApproximateNearest(normal.x, normal.y, normal.z), info);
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

    /** A part's faces: those that look the same wherever the block stands, and those whose picture lies on the world. */
    private record Quads(SimpleModelWrapper still, List<LaidQuad> laid) {
        BlockStateModelPart at(BlockPos pos) {
            if (laid.isEmpty()) return still;
            QuadCollection.Builder quads = new QuadCollection.Builder().addAll(still.quads());
            for (LaidQuad quad : laid) quads.addUnculledFace(quad.at(pos));
            return new SimpleModelWrapper(quads.build(), false, still.particleMaterial());
        }
    }

    /** What a part with laid pictures looks like: which part, and where. */
    private record Placed(Drawn part, BlockPos pos) {}

    /**
     * A part's model, worked out the first time it is drawn and then kept: a world shows a few hundred of the tens of thousands at once.
     * Chunks are built on several threads, so it is worked out under a lock.
     */
    private static final class Drawn implements BlockStateModel {
        private final Material.Baked particle;
        private Part part;
        private ModelBaker baker;
        private volatile Quads model;

        Drawn(Part part, ModelBaker baker, Material.Baked particle) {
            this.part = part;
            this.baker = baker;
            this.particle = particle;
        }

        private Quads model() {
            Quads done = model;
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
            output.add(model().at(BlockPos.ZERO));
        }

        @Override
        public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> output) {
            output.add(model().at(pos));
        }

        @Override
        public Material.Baked particleMaterial() {
            return particle;
        }

        @Override
        public int materialFlags() {
            int flags = model().still().materialFlags();
            for (LaidQuad quad : model().laid()) flags |= quad.quad().materialInfo().flags();
            return flags;
        }

        @Override
        public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
            return model().laid().isEmpty() ? this : new Placed(this, pos.immutable());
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
