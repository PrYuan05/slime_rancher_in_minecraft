package com.pryuan.mcslime.client.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import org.jspecify.annotations.Nullable;

/**
 * Connected ("repeat") block textures: one large seamless texture is cut into {@code size × size} tiles, and every face
 * of the block shows the tile that matches its world position on that face's plane. A rock wall then shows one
 * continuous pattern over {@code size} blocks instead of the same 16 px square on every block.
 *
 * <p>Blockstate JSON: {@code {"type": "mcslime:position_tiled", "size": 4, "tiles": [{"model": ...}, ...]}} with
 * {@code size * size} tile models in row-major order (row = texture v, column = texture u). Each tile model is an
 * ordinary cube whose faces show the matching window of the large texture (written by
 * {@code docs/art_spec_v7/terrain/paint_rf_connected.py}).
 *
 * <p>The mapping follows vanilla's default cube UVs, so neighbouring blocks continue each other:
 * south u = x, north u = -x, east u = -z, west u = z, sides v = -y; up (u, v) = (x, z); down (u, v) = (x, -z).
 *
 * <p>Connected + random form: {@code {"type": "mcslime:position_tiled", "size": 4, "template": "mcslime:block/ctm/cube4",
 * "maps": [{"side": ..., "top": ..., "bottom": ...}, ...]}}. Each entry of {@code maps} is one large texture set; the
 * tile models {@code <template>_0 .. _15} are baked once per set with those textures. Every face picks a set from a hash
 * of its block position and direction. All sets share the tile-border pixels (written by
 * {@code docs/art_spec_v7/terrain/paint_island_connected.py}), so any mix of sets stays seamless while the inside of
 * every block varies.
 */
public final class PositionTiledBlockModel implements DynamicBlockStateModel {
    private static final Direction[] DIRS = Direction.values();

    private final int size;
    private final int sets;
    private final List<BlockStateModel> tiles;
    private final Material.Baked particle;
    @BakedQuad.MaterialFlags
    private final int materialFlags;

    PositionTiledBlockModel(int size, int sets, List<BlockStateModel> tiles) {
        this.size = size;
        this.sets = sets;
        this.tiles = tiles;
        this.particle = tiles.getFirst().particleMaterial();
        int flags = 0;
        for (BlockStateModel tile : tiles) {
            flags |= tile.materialFlags();
        }
        this.materialFlags = flags;
    }

    int tileIndex(Direction face, BlockPos pos) {
        int u;
        int v;
        switch (face) {
            case SOUTH -> { u = pos.getX(); v = -pos.getY(); }
            case NORTH -> { u = -pos.getX(); v = -pos.getY(); }
            case EAST -> { u = -pos.getZ(); v = -pos.getY(); }
            case WEST -> { u = pos.getZ(); v = -pos.getY(); }
            case UP -> { u = pos.getX(); v = pos.getZ(); }
            default -> { u = pos.getX(); v = -pos.getZ(); }
        }
        int tile = Math.floorMod(v, size) * size + Math.floorMod(u, size);
        return sets <= 1 ? tile : pickSet(face, pos) * size * size + tile;
    }

    /** Which texture set a face uses: a fixed hash of the block position and face, so it never changes between rebuilds. */
    int pickSet(Direction face, BlockPos pos) {
        long h = pos.getX() * 0x2F0F3A1BL ^ pos.getY() * 0x6C8E9CF5L ^ pos.getZ() * 0x5BD1E995L ^ (face.ordinal() + 1) * 0x9E3779B9L;
        h ^= h >>> 29;
        h *= 0xBF58476D1CE4E5B9L;
        h ^= h >>> 32;
        return (int) Math.floorMod(h, (long) sets);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        int[] index = new int[DIRS.length];
        for (Direction d : DIRS) {
            index[d.ordinal()] = tileIndex(d, pos);
        }
        boolean[] done = new boolean[DIRS.length];
        boolean first = true;
        List<BlockStateModelPart> sub = new ArrayList<>(2);
        for (Direction d : DIRS) {
            if (done[d.ordinal()]) {
                continue;
            }
            int tile = index[d.ordinal()];
            EnumSet<Direction> faces = EnumSet.noneOf(Direction.class);
            for (Direction e : DIRS) {
                if (!done[e.ordinal()] && index[e.ordinal()] == tile) {
                    faces.add(e);
                    done[e.ordinal()] = true;
                }
            }
            sub.clear();
            tiles.get(tile).collectParts(level, pos, state, random, sub);
            for (BlockStateModelPart part : sub) {
                parts.add(new FacePart(part, faces, first));
            }
            first = false;
        }
    }

    @Override
    public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        long key = 0;
        for (Direction d : DIRS) {
            key = key * 1024 + tileIndex(d, pos);
        }
        return new GeometryKey(this, key);
    }

    private record GeometryKey(PositionTiledBlockModel model, long tiles) {}

    @Override
    @Deprecated
    public Material.Baked particleMaterial() {
        return particle;
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return particle;
    }

    @Override
    @Deprecated
    @BakedQuad.MaterialFlags
    public int materialFlags() {
        return materialFlags;
    }

    @Override
    @BakedQuad.MaterialFlags
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return materialFlags;
    }

    /**
     * One tile model's part, limited to the faces that use that tile. Unculled quads (a slab's inner top face, say) are
     * limited the same way by the way they face, so each one comes from the tile its own face picked.
     */
    private record FacePart(BlockStateModelPart part, EnumSet<Direction> faces, boolean unculled) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            if (direction == null) {
                List<BakedQuad> all = part.getQuads(null);
                if (all.isEmpty()) {
                    return all;
                }
                List<BakedQuad> mine = new ArrayList<>(all.size());
                for (BakedQuad q : all) {
                    if (faces.contains(q.direction())) {
                        mine.add(q);
                    }
                }
                return mine;
            }
            return faces.contains(direction) ? part.getQuads(direction) : List.of();
        }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() {
            return part.useAmbientOcclusion();
        }

        @Override
        public TriState ambientOcclusion() {
            return part.ambientOcclusion();
        }

        @Override
        public Material.Baked particleMaterial() {
            return part.particleMaterial();
        }

        @Override
        @BakedQuad.MaterialFlags
        public int materialFlags() {
            return part.materialFlags();
        }
    }

    public record Unbaked(int size, Optional<List<BlockStateModel.Unbaked>> tiles, Optional<Identifier> template,
                          Optional<List<Map<String, Identifier>>> maps) implements CustomUnbakedBlockStateModel {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(1, 8).fieldOf("size").forGetter(Unbaked::size),
                BlockStateModel.Unbaked.CODEC.listOf(1, 64).optionalFieldOf("tiles").forGetter(Unbaked::tiles),
                Identifier.CODEC.optionalFieldOf("template").forGetter(Unbaked::template),
                Codec.unboundedMap(Codec.STRING, Identifier.CODEC).listOf(1, 16).optionalFieldOf("maps").forGetter(Unbaked::maps))
                .apply(i, Unbaked::new));

        public Unbaked {
            if (tiles.isPresent()) {
                if (tiles.get().size() != size * size) {
                    throw new IllegalArgumentException("position_tiled needs size*size = " + size * size + " tiles, got " + tiles.get().size());
                }
            } else if (template.isEmpty() || maps.isEmpty()) {
                throw new IllegalArgumentException("position_tiled needs either \"tiles\" or \"template\" + \"maps\"");
            }
        }

        private Identifier tileModel(int i) {
            return template.orElseThrow().withSuffix("_" + i);
        }

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            if (tiles.isPresent()) {
                return new PositionTiledBlockModel(size, 1, tiles.get().stream().map(t -> t.bake(baker)).toList());
            }
            List<BlockStateModel> baked = new ArrayList<>();
            for (Map<String, Identifier> set : maps.get()) {
                TextureSlots.Data.Builder data = new TextureSlots.Data.Builder();
                set.forEach((slot, texture) -> data.addTexture(slot, new Material(texture)));
                TextureSlots.Data overrides = data.build();
                for (int i = 0; i < size * size; i++) {
                    ResolvedModel model = baker.getModel(tileModel(i));
                    TextureSlots.Resolver resolver = new TextureSlots.Resolver().addLast(overrides);
                    for (ResolvedModel m = model; m != null; m = m.parent()) {
                        resolver.addLast(m.wrapped().textureSlots());
                    }
                    TextureSlots slots = resolver.resolve(model);
                    // Bake the geometry and particle directly: ResolvedModel.bakeTopGeometry / resolveParticleMaterial cache one
                    // result per template model whatever texture slots are passed, so every block sharing a template
                    // would show the first block's textures.
                    BlockStateModelPart part = new SimpleModelWrapper(
                            model.getTopGeometry().bake(slots, baker, Variant.SimpleModelState.DEFAULT.asModelState(), model,
                                    model.getTopAdditionalProperties()),
                            model.getTopAmbientOcclusion(), ResolvedModel.resolveParticleMaterial(slots, baker, model));
                    baked.add(new SingleVariant(part));
                }
            }
            return new PositionTiledBlockModel(size, maps.get().size(), baked);
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            if (tiles.isPresent()) {
                for (BlockStateModel.Unbaked tile : tiles.get()) {
                    tile.resolveDependencies(resolver);
                }
            } else {
                for (int i = 0; i < size * size; i++) {
                    resolver.markDependency(tileModel(i));
                }
            }
        }

        @Override
        public MapCodec<? extends CustomUnbakedBlockStateModel> codec() {
            return MAP_CODEC;
        }
    }
}
