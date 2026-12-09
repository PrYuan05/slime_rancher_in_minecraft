package com.pryuan.mcslime.client.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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
 */
public final class PositionTiledBlockModel implements DynamicBlockStateModel {
    private static final Direction[] DIRS = Direction.values();

    private final int size;
    private final List<BlockStateModel> tiles;
    private final Material.Baked particle;
    @BakedQuad.MaterialFlags
    private final int materialFlags;

    PositionTiledBlockModel(int size, List<BlockStateModel> tiles) {
        this.size = size;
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
        return Math.floorMod(v, size) * size + Math.floorMod(u, size);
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
            key = key * 64 + tileIndex(d, pos);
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

    /** One tile model's part, limited to the faces that use that tile; unculled quads come from the first part only. */
    private record FacePart(BlockStateModelPart part, EnumSet<Direction> faces, boolean unculled) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            if (direction == null) {
                return unculled ? part.getQuads(null) : List.of();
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

    public record Unbaked(int size, List<BlockStateModel.Unbaked> tiles) implements CustomUnbakedBlockStateModel {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.intRange(1, 8).fieldOf("size").forGetter(Unbaked::size),
                BlockStateModel.Unbaked.CODEC.listOf(1, 64).fieldOf("tiles").forGetter(Unbaked::tiles))
                .apply(i, Unbaked::new));

        public Unbaked {
            if (tiles.size() != size * size) {
                throw new IllegalArgumentException("position_tiled needs size*size = " + size * size + " tiles, got " + tiles.size());
            }
        }

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            return new PositionTiledBlockModel(size, tiles.stream().map(t -> t.bake(baker)).toList());
        }

        @Override
        public void resolveDependencies(Resolver resolver) {
            for (BlockStateModel.Unbaked tile : tiles) {
                tile.resolveDependencies(resolver);
            }
        }

        @Override
        public MapCodec<? extends CustomUnbakedBlockStateModel> codec() {
            return MAP_CODEC;
        }
    }
}
