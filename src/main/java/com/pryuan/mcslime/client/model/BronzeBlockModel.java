package com.pryuan.mcslime.client.model;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ResolvedModel;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.block.CustomUnbakedBlockStateModel;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

/**
 * The Labyrinth's one bronze (sheet 104): blocks, slabs, stairs and walls of it join into one piece of metal. The surface lies on the world, eight blocks
 * wide, and the lit edge ({@link BronzeFace}) runs only where the metal ends. {@code labyrinth_bronze}, the {@code labyrinth_brass_*} building blocks and
 * strips of {@code gilded_labyrinth_brick} ({@link BronzeStrip}) are all the same; a gilded brick outside a strip is drawn as the stone beside it.
 *
 * <p>Blockstate JSON: {@code {"type": "mcslime:bronze", "surface": ..., "upper": ..., "light": ..., "mid": ...}}, one picture for each
 * {@link BronzeFace.Tone}: the first two 128 px wide and laid on the world, the last two plain. Written, like the item models, by
 * docs/art_spec_v7/labyrinth/bronze_set/build_bronze_blocks.py.
 */
public final class BronzeBlockModel implements DynamicBlockStateModel {
    private static final Map<Integer, List<BronzeFace.Rect>> WHOLE = new ConcurrentHashMap<>();
    private static final Map<BlockState, Filled> FILLED = new ConcurrentHashMap<>();
    /** What a gilded brick outside a strip can be drawn as: the brickwork that the ruins and the old great wall were built of. */
    private static final TagKey<Block> BRICKWORK = TagKey.create(Registries.BLOCK, McSlimeMod.id("gilded_brick_brickwork"));

    /** Where a face's picture lies on the world: the game's own way of laying one on a cube. */
    enum Side {
        DOWN(Direction.DOWN, Direction.EAST, Direction.NORTH), UP(Direction.UP, Direction.EAST, Direction.SOUTH),
        NORTH(Direction.NORTH, Direction.WEST, Direction.DOWN), SOUTH(Direction.SOUTH, Direction.EAST, Direction.DOWN),
        WEST(Direction.WEST, Direction.SOUTH, Direction.DOWN), EAST(Direction.EAST, Direction.NORTH, Direction.DOWN);

        final Direction face, right, down;

        Side(Direction face, Direction right, Direction down) {
            this.face = face;
            this.right = right;
            this.down = down;
        }

        /** The place in the picture, 8 x 8 blocks large, that a block shows: {column, row}. */
        int[] tile(BlockPos pos) { return new int[]{Math.floorMod(along(pos, right), 8), Math.floorMod(along(pos, down), 8)}; }

        private static int along(BlockPos pos, Direction way) { return pos.get(way.getAxis()) * way.getAxisDirection().getStep(); }

        /** The neighbour so many cells to the right, down and out of the face, as an index into 3 x 3 x 3. */
        int cell(int r, int d, int out) {
            return 13 + r * step(right, 1, 3, 9) + d * step(down, 1, 3, 9) + out * step(face, 1, 3, 9);
        }

        private static int step(Direction way, int x, int y, int z) { return way.getStepX() * x + way.getStepY() * y + way.getStepZ() * z; }
    }

    /** Which of a block's 16 x 16 x 16 pixels are metal. */
    record Filled(boolean[] px, boolean whole) {
        static final Filled ALL = new Filled(null, true);

        static Filled of(BlockState state) {
            boolean[] px = new boolean[4096];
            state.getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).forAllBoxes((x0, y0, z0, x1, y1, z1) -> {
                for (int z = px(z0); z < px(z1); z++) for (int y = px(y0); y < px(y1); y++) for (int x = px(x0); x < px(x1); x++) px[x + 16 * y + 256 * z] = true;
            });
            for (boolean b : px) if (!b) return new Filled(px, false);
            return ALL;
        }

        private static int px(double at) { return Math.clamp(Math.round(at * 16), 0, 16); }

        /** The pixel {@code x} to the right on the face, {@code y} down, {@code depth} in from it. */
        boolean at(Side side, int x, int y, int depth) {
            return whole || px[on(side.right, x) + on(side.down, y) + on(side.face, 15 - depth)];
        }

        private static int on(Direction way, int n) {
            int one = way.getAxis() == Direction.Axis.X ? 1 : way.getAxis() == Direction.Axis.Y ? 16 : 256;
            return one * (way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? n : 15 - n);
        }
    }

    /** One picture on the six sides of a cube, of which rectangles are cut. */
    record Picture(Map<Direction, BakedQuad> sides, int width) {
        BakedQuad cut(Side side, BronzeFace.Rect r, int depth, int[] tile) {
            BakedQuad q = sides.get(side.face);
            float u0 = 0, u1 = 0, v0 = 0, v1 = 0;
            boolean[] far = new boolean[4], low = new boolean[4];
            for (int n = 0; n < 4; n++) {
                far[n] = on(q, n, side.right) > 0.5F;
                low[n] = on(q, n, side.down) > 0.5F;
                float u = UVPair.unpackU(q.packedUV(n)), v = UVPair.unpackV(q.packedUV(n));
                if (far[n]) u1 = u; else u0 = u;
                if (low[n]) v1 = v; else v0 = v;
            }
            int left = width > 16 ? tile[0] * 16 : 0, top = width > 16 ? tile[1] * 16 : 0;
            Vector3f[] at = new Vector3f[4];
            long[] uv = new long[4];
            for (int n = 0; n < 4; n++) {
                int x = far[n] ? r.x1() : r.x0(), y = low[n] ? r.y1() : r.y0();
                at[n] = new Vector3f();
                put(at[n], side.right, x / 16F);
                put(at[n], side.down, y / 16F);
                put(at[n], side.face, 1 - depth / 16F);
                uv[n] = UVPair.pack(u0 + (u1 - u0) * (left + x) / width, v0 + (v1 - v0) * (top + y) / width);
            }
            return new BakedQuad(at[0], at[1], at[2], at[3], uv[0], uv[1], uv[2], uv[3], side.face, q.materialInfo());
        }

        private static float on(BakedQuad q, int n, Direction way) {
            float p = way.getAxis() == Direction.Axis.X ? q.position(n).x() : way.getAxis() == Direction.Axis.Y ? q.position(n).y() : q.position(n).z();
            return way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? p : 1 - p;
        }

        private static void put(Vector3f at, Direction way, float p) {
            at.setComponent(way.getAxis().ordinal(), way.getAxisDirection() == Direction.AxisDirection.POSITIVE ? p : 1 - p);
        }
    }

    private final Map<BronzeFace.Tone, Picture> pictures;
    private final Material.Baked particle;

    private BronzeBlockModel(Map<BronzeFace.Tone, Picture> pictures, Material.Baked particle) {
        this.pictures = pictures;
        this.particle = particle;
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        if (gilded(state) && buried(level, pos)) return;                       // the towers hold twenty thousand of these
        if (gilded(state) && !strip(level, pos)) {
            BlockState stone = stoneBeside(level, pos);
            List<BlockStateModelPart> own = new ArrayList<>(2);
            model(stone).collectParts(level, pos, stone, random, own);
            for (BlockStateModelPart part : own) parts.add(new Stone(part));
            return;
        }
        QuadCollection.Builder out = new QuadCollection.Builder();
        faces(level, pos, bronze(state) || gilded(state) ? FILLED.computeIfAbsent(state, Filled::of) : Filled.ALL, out);
        parts.add(new Metal(out.build(), particle));
    }

    private void faces(BlockAndTintGetter level, BlockPos pos, Filled own, QuadCollection.Builder out) {
        Filled[] near = new Filled[27];
        boolean[] solid = new boolean[27];
        for (int i = 0; i < 27; i++) {
            if (i == 13) continue;
            BlockPos at = pos.offset(i % 3 - 1, i / 3 % 3 - 1, i / 9 - 1);
            BlockState s = level.getBlockState(at);
            solid[i] = s.isSolidRender();
            if (!bronze(s) && !(gilded(s) && strip(level, at))) continue;
            near[i] = FILLED.computeIfAbsent(s, Filled::of);
        }
        near[13] = own;
        faces(near, solid, (side, depth, rects) -> {
            int[] tile = side.tile(pos);
            for (BronzeFace.Rect r : rects) {
                BakedQuad q = pictures.get(r.tone()).cut(side, r, depth, tile);
                if (depth == 0) out.addCulledFace(side.face, q);
                else out.addUnculledFace(q);
            }
        });
    }

    /** Takes what one side of the block shows, {@code depth} pixels in from the side of its cell. */
    @FunctionalInterface
    interface Out {
        void add(Side side, int depth, List<BronzeFace.Rect> rects);
    }

    /**
     * What the block in the middle of 3 x 3 x 3 shows.
     *
     * @param near  the metal in each of them, null for none
     * @param solid which of them hide the side of the middle one that they touch
     */
    static void faces(Filled[] near, boolean[] solid, Out out) {
        Filled own = near[13];
        boolean whole = true;
        for (Filled f : near) whole &= f == null || f.whole;
        for (Side side : Side.values()) {
            boolean hidden = solid[side.cell(0, 0, 1)], wall = side.face.getAxis().isHorizontal();
            if (whole) {
                if (hidden) continue;
                int cover = 0, beside = 0;
                for (int b = 0; b < 9; b++) {
                    int r = b % 3 - 1, d = b / 3 - 1;
                    if (near[side.cell(r, d, 0)] != null || near[side.cell(r, d, 1)] != null) cover |= 1 << b;
                    if (wall && near[side.cell(r, d, -1)] != null) beside |= 1 << b;
                }
                out.add(side, 0, WHOLE.computeIfAbsent(cover << 9 | beside, k -> BronzeFace.whole(k >> 9, k & 511)));
                continue;
            }
            for (int depth = hidden ? 1 : 0; depth < (own.whole ? 1 : 16); depth++) {
                boolean[] here = new boolean[256];
                boolean any = false;
                for (int k = 0; k < 256; k++) any |= here[k] = metal(near, side, k % 16, k / 16, depth, 0) && !metal(near, side, k % 16, k / 16, depth - 1, 0);
                if (!any) continue;
                boolean[] cover = new boolean[BronzeFace.SIDE * BronzeFace.SIDE], beside = new boolean[cover.length];
                for (int y = -16; y < 32; y++) {
                    for (int x = -16; x < 32; x++) {
                        int k = BronzeFace.at(x, y);
                        cover[k] = metal(near, side, x, y, depth, 0) || metal(near, side, x, y, depth - 1, 0);
                        beside[k] = cover[k] || wall && metal(near, side, x, y, depth, -1);
                    }
                }
                out.add(side, depth, BronzeFace.rects(here, cover, beside));
            }
        }
    }

    /** Whether the pixel is metal, {@code depth} in from this block's face (-1: just before it), and {@code out} blocks further out. */
    private static boolean metal(Filled[] near, Side side, int x, int y, int depth, int out) {
        Filled f = near[side.cell(Math.floorDiv(x, 16), Math.floorDiv(y, 16), out - Math.floorDiv(depth, 16))];
        return f != null && f.at(side, Math.floorMod(x, 16), Math.floorMod(y, 16), Math.floorMod(depth, 16));
    }

    private static boolean gilded(BlockState s) { return s.is(McSlimeBlocks.GILDED_LABYRINTH_BRICK.get()); }

    /** Bronze wherever it stands; a gilded brick only is in a strip. */
    private static boolean bronze(BlockState s) {
        return s.is(McSlimeBlocks.LABYRINTH_BRASS_BLOCK.get()) || s.is(McSlimeBlocks.LABYRINTH_BRONZE.get()) || s.is(McSlimeBlocks.LABYRINTH_BRASS_SLAB.get())
                || s.is(McSlimeBlocks.LABYRINTH_BRASS_STAIRS.get()) || s.is(McSlimeBlocks.LABYRINTH_BRASS_WALL.get());
    }

    private static boolean strip(BlockAndTintGetter level, BlockPos pos) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        return BronzeStrip.has((x, y, z) -> gilded(level.getBlockState(at.set(x, y, z))), (x, y, z) -> level.getBlockState(at.set(x, y, z)).isSolidRender(),
                pos.getX(), pos.getY(), pos.getZ());
    }

    /** Whether nothing of the block can be seen: all six blocks beside it hide its sides. */
    private static boolean buried(BlockAndTintGetter level, BlockPos pos) {
        for (Direction d : Direction.values()) if (!level.getBlockState(pos.relative(d)).isSolidRender()) return false;
        return true;
    }

    /** The brickwork most often met on the brick's six sides ({@link #BRICKWORK}: its own wall), or plain Labyrinth stone brick where there is none. */
    private static BlockState stoneBeside(BlockAndTintGetter level, BlockPos pos) {
        BlockState[] six = new BlockState[6];
        for (Direction d : Direction.values()) six[d.ordinal()] = level.getBlockState(pos.relative(d));
        BlockState best = McSlimeBlocks.LABYRINTH_STONE_BRICK.get().defaultBlockState();
        long most = 0;
        for (BlockState s : six) {
            if (!s.is(BRICKWORK)) continue;
            long n = Arrays.stream(six).filter(k -> k == s).count();
            if (n > most) {
                best = s;
                most = n;
            }
        }
        return best;
    }

    private static BlockStateModel model(BlockState state) { return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state); }

    @Override
    @Deprecated
    public Material.Baked particleMaterial() { return particle; }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        if (!gilded(state) || strip(level, pos)) return particle;
        BlockState stone = stoneBeside(level, pos);
        return model(stone).particleMaterial(level, pos, stone);
    }

    @Override
    @Deprecated
    @BakedQuad.MaterialFlags
    public int materialFlags() { return 0; }

    /** Soft shadows also on the gilded brick, which shines a little: beside its neighbours it would be flat and lighter. */
    private record Metal(QuadCollection quads, Material.Baked particleMaterial) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction side) { return quads.getQuads(side); }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() { return true; }

        @Override
        public TriState ambientOcclusion() { return TriState.TRUE; }

        @Override
        @BakedQuad.MaterialFlags
        public int materialFlags() { return quads.materialFlags(); }
    }

    /** The stone beside a lone gilded brick, in the brick's place. */
    private record Stone(BlockStateModelPart part) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction side) { return part.getQuads(side); }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() { return part.useAmbientOcclusion(); }

        @Override
        public TriState ambientOcclusion() { return part.ambientOcclusion() == TriState.DEFAULT ? TriState.TRUE : part.ambientOcclusion(); }

        @Override
        public Material.Baked particleMaterial() { return part.particleMaterial(); }

        @Override
        @BakedQuad.MaterialFlags
        public int materialFlags() { return part.materialFlags(); }
    }

    public record Unbaked(Identifier surface, Identifier upper, Identifier light, Identifier mid) implements CustomUnbakedBlockStateModel {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.fieldOf("surface").forGetter(Unbaked::surface), Identifier.CODEC.fieldOf("upper").forGetter(Unbaked::upper),
                Identifier.CODEC.fieldOf("light").forGetter(Unbaked::light), Identifier.CODEC.fieldOf("mid").forGetter(Unbaked::mid)).apply(i, Unbaked::new));
        private static final Identifier CUBE = Identifier.withDefaultNamespace("block/cube_all");

        @Override
        public BlockStateModel bake(ModelBaker baker) {
            ResolvedModel cube = baker.getModel(CUBE);
            Map<BronzeFace.Tone, Picture> pictures = new EnumMap<>(BronzeFace.Tone.class);
            Material.Baked particle = null;
            for (BronzeFace.Tone tone : BronzeFace.Tone.values()) {
                TextureSlots.Resolver resolver = new TextureSlots.Resolver().addLast(new TextureSlots.Data.Builder().addTexture("all", new Material(switch (tone) {
                    case SURFACE -> surface;
                    case UPPER -> upper;
                    case LIGHT -> light;
                    case MID -> mid;
                })).build());
                for (ResolvedModel m = cube; m != null; m = m.parent()) resolver.addLast(m.wrapped().textureSlots());
                TextureSlots slots = resolver.resolve(cube);
                QuadCollection quads = cube.getTopGeometry().bake(slots, baker, Variant.SimpleModelState.DEFAULT.asModelState(), cube, cube.getTopAdditionalProperties());
                Map<Direction, BakedQuad> sides = new EnumMap<>(Direction.class);
                for (Direction d : Direction.values()) sides.put(d, quads.getQuads(d).getFirst());
                pictures.put(tone, new Picture(sides, tone == BronzeFace.Tone.SURFACE || tone == BronzeFace.Tone.UPPER ? 128 : 16));
                if (particle == null) particle = ResolvedModel.resolveParticleMaterial(slots, baker, cube);
            }
            return new BronzeBlockModel(pictures, particle);
        }

        @Override
        public void resolveDependencies(Resolver resolver) { resolver.markDependency(CUBE); }

        @Override
        public MapCodec<? extends CustomUnbakedBlockStateModel> codec() { return MAP_CODEC; }
    }
}
