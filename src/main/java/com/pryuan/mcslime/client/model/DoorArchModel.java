package com.pryuan.mcslime.client.model;

import com.pryuan.mcslime.block.DoorArch;
import com.pryuan.mcslime.block.GemDoorWall;
import com.pryuan.mcslime.block.LabyrinthArchCornerBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.SimpleModelWrapper;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import org.joml.Vector3f;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * A cell of a door with a round top ({@link DoorArch}): the door's own model while it stands, and the stone over its arch. Front and back of that are cut
 * out of the faces of the stone beside the doorway ({@link GemDoorWall}) at the cell's own place, so the wall's pattern, its light and its shadows run
 * on to the arch's edge; the underside is that stone's underside or side, laid along the arch.
 *
 * <p>It is put round the doors' models when they are baked; their block states know nothing of it. Where a {@link LabyrinthArchCornerBlock} stands in the
 * corner of the doorway, that draws this side of the arch. Where nothing stands in the corner (gates put up before it had stone), the cell beside it draws
 * the corner's stone too.
 */
public final class DoorArchModel implements DynamicBlockStateModel {
    private final BlockStateModel door;

    private DoorArchModel(BlockStateModel door) { this.door = door; }

    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        Map<BlockState, BlockStateModel> models = event.getBakingResult().blockStateModels();
        for (Block block : List.of(McSlimeBlocks.LABYRINTH_COPPER_GATE.get(), McSlimeBlocks.SHADOW_SUNDIAL_DOOR.get())) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                if (((DoorArch.Door) block).archCell(state) != null) models.computeIfPresent(state, (s, model) -> new DoorArchModel(model));
            }
        }
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        if (!(state.getBlock() instanceof DoorArch.Door block)) return;
        if (block.stands(state)) door.collectParts(level, pos, state, random, parts);
        DoorArch.Cell at = block.archCell(state);
        if (at == null) return;
        Direction along = along(at);
        for (int way = -1; way <= 1; way += 2) {
            DoorArch.Cell corner = at.corner(way);
            BlockPos there = pos.relative(along, corner.column() - at.column()).above(corner.row() - at.row());
            BlockState inCorner = level.getBlockState(there);
            if (inCorner.getBlock() instanceof LabyrinthArchCornerBlock) continue;
            stone(level, pos, at, way, null, random, parts);
            if (at.row() == corner.row() && at.column() + way == corner.column() && inCorner.canBeReplaced()) {
                stone(level, there, corner, way, way > 0 ? along : along.getOpposite(), random, parts);
            }
        }
    }

    private static Direction along(DoorArch.Cell at) { return at.along() == Direction.Axis.X ? Direction.EAST : Direction.SOUTH; }

    /** What of one half of the arch lies in a cell; {@code beside}: it is not the door's own, but the next one on that side. */
    private static void stone(BlockAndTintGetter level, BlockPos pos, DoorArch.Cell at, int way, @Nullable Direction beside, RandomSource random, List<BlockStateModelPart> parts) {
        List<DoorArch.Piece> pieces = at.arch().stone(at.column(), at.row()).stream().filter(p -> p.way() == way).toList();
        List<DoorArch.Under> under = at.arch().under(at.column(), at.row()).stream().filter(u -> u.way() == way).toList();
        if (pieces.isEmpty() && under.isEmpty()) return;
        Direction front = at.along() == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
        List<BlockStateModelPart> own = new ArrayList<>(2);
        for (Direction face : List.of(front, front.getOpposite())) {
            BlockState stone = GemDoorWall.beside(level, pos, face, at.column(), at.arch().columns - 1 - at.column(), at.row(), at.arch().rows, way);
            own.clear();
            Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(stone).collectParts(level, pos, stone, random, own);
            for (BlockStateModelPart part : own) {
                QuadCollection.Builder wall = new QuadCollection.Builder(), arch = new QuadCollection.Builder();
                quads(at, way, face, d -> facing(part, d), (side, q) -> {
                    if (beside == null) {
                        if (side == null) arch.addUnculledFace(q);
                        else wall.addCulledFace(side, q);
                    } else if (side == null || !level.getBlockState(pos.relative(side)).isSolidRender()) {
                        arch.addUnculledFace(moved(q, beside));
                    }
                });
                parts.add(new Wall(wall.build(), soft(part.ambientOcclusion(), stone.getLightEmission(level, pos)), part.particleMaterial()));
                parts.add(new SimpleModelWrapper(arch.build(), false, part.particleMaterial()));
            }
        }
    }

    /**
     * Whether the stone gets the soft shadows of its corners, as told by its own model and its own light. A block that shines has none unless its model asks
     * for them, and the vault doors do shine: beside the wall their stone would be flat and lighter.
     */
    static TriState soft(TriState asked, int light) { return asked == TriState.DEFAULT ? light == 0 ? TriState.TRUE : TriState.FALSE : asked; }

    /** Faces of the stone in the wall's own plane. */
    private record Wall(QuadCollection quads, TriState ambientOcclusion, Material.Baked particleMaterial) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction side) { return quads.getQuads(side); }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() { return ambientOcclusion != TriState.FALSE; }

        @Override
        @BakedQuad.MaterialFlags
        public int materialFlags() { return quads.materialFlags(); }
    }

    private static List<BakedQuad> facing(BlockStateModelPart part, Direction side) {
        List<BakedQuad> out = new ArrayList<>(part.getQuads(side));
        for (BakedQuad q : part.getQuads(null)) if (q.direction() == side) out.add(q);
        return out;
    }

    /** Takes a face of the stone; {@code side} is the side of its cell that it lies on, null if it lies inside. */
    @FunctionalInterface
    interface Out {
        void add(@Nullable Direction side, BakedQuad quad);
    }

    /**
     * One half of the arch in a cell as it is seen from {@code face}, one side of the wall; with the wall's south or east side go the arch's underside and its
     * outsides, for where nothing stands beside the doorway or over it.
     *
     * @param stone the faces of the stone that the arch is made of, by side
     */
    static void quads(DoorArch.Cell at, int way, Direction face, Function<Direction, List<BakedQuad>> stone, Out out) {
        Direction along = along(at), outside = way > 0 ? along : along.getOpposite();
        Direction.Axis a = along.getAxis(), y = Direction.Axis.Y, depth = face.getAxis();
        List<DoorArch.Piece> pieces = at.arch().stone(at.column(), at.row()).stream().filter(p -> p.way() == way).toList();
        for (BakedQuad q : stone.apply(face)) {
            Sheet sheet = Sheet.of(q, a, y);
            if (sheet != null) for (DoorArch.Piece p : pieces) out.add(face, sheet.piece(p.from() / 16, p.to() / 16, p.lowFrom() / 16, p.lowTo() / 16));
        }
        if (face.getAxisDirection() == Direction.AxisDirection.NEGATIVE) return;
        for (DoorArch.Under u : at.arch().under(at.column(), at.row())) {
            if (u.way() != way) continue;
            boolean steep = Math.abs(u.y1() - u.y0()) > 0.75 * u.length();
            double start = u.start() / 16 - Math.floor(u.start() / 16 + 1.0E-6), end = start + u.length() / 16;
            for (BakedQuad q : stone.apply(steep ? outside.getOpposite() : Direction.DOWN)) {
                Sheet sheet = Sheet.of(q, steep ? y : a, depth);
                if (sheet == null) continue;
                boolean up = steep || way < 0;                                      // which way the sheet's first axis runs: up the arch or down it
                out.add(null, up ? sheet.laid(a, start, u.x0() / 16, u.y0() / 16, end, u.x1() / 16, u.y1() / 16)
                        : sheet.laid(a, 1 - end, u.x1() / 16, u.y1() / 16, 1 - start, u.x0() / 16, u.y0() / 16));
            }
        }
        if (at.column() == at.corner(way).column()) {
            for (BakedQuad q : stone.apply(outside)) {
                Sheet sheet = Sheet.of(q, depth, y);
                double low = pieces.stream().filter(p -> way < 0 ? p.from() < 1.0E-6 : p.to() > 16 - 1.0E-6).mapToDouble(p -> way < 0 ? p.lowFrom() : p.lowTo()).min().orElse(16) / 16;
                if (sheet != null && low < 1) out.add(outside, sheet.piece(0, 1, low, low));
            }
        }
        if (at.row() == at.arch().rows - 1) {
            for (BakedQuad q : stone.apply(Direction.UP)) {
                Sheet sheet = Sheet.of(q, a, depth);
                if (sheet != null) for (DoorArch.Piece p : pieces) out.add(Direction.UP, sheet.piece(p.from() / 16, p.to() / 16, 0, 0));
            }
        }
    }

    private static BakedQuad moved(BakedQuad q, Direction by) {
        Vector3f[] at = new Vector3f[4];
        for (int n = 0; n < 4; n++) at[n] = new Vector3f(q.position(n)).add(by.getStepX(), by.getStepY(), by.getStepZ());
        return new BakedQuad(at[0], at[1], at[2], at[3], q.packedUV0(), q.packedUV1(), q.packedUV2(), q.packedUV3(), q.direction(), q.materialInfo(), q.bakedNormals(), q.bakedColors());
    }

    /**
     * A whole face of a block, and which piece of the texture lies where on it; places on it are counted along two axes, 0..1.
     *
     * @param far  which of its corners lie at 1 on the first axis, {@code high} on the second
     * @param u    the texture at 0, 0; {@code ua} how it goes on along the first axis, {@code ub} along the second
     */
    record Sheet(BakedQuad q, Direction.Axis a, Direction.Axis b, boolean[] far, boolean[] high, float u, float v, float ua, float va, float ub, float vb) {
        static @Nullable Sheet of(BakedQuad q, Direction.Axis a, Direction.Axis b) {
            boolean[] far = new boolean[4], high = new boolean[4];
            int start = -1, right = -1, up = -1;
            for (int n = 0; n < 4; n++) {
                float x = on(q, n, a), y = on(q, n, b);
                far[n] = x > 0.5F;
                high[n] = y > 0.5F;
                if (Math.min(Math.abs(x), Math.abs(1 - x)) > 1.0E-3F || Math.min(Math.abs(y), Math.abs(1 - y)) > 1.0E-3F) return null;      // it does not fill the side
                if (!far[n] && !high[n]) start = n;
                else if (!high[n]) right = n;
                else if (!far[n]) up = n;
            }
            if (start < 0 || right < 0 || up < 0) return null;
            float u = UVPair.unpackU(q.packedUV(start)), v = UVPair.unpackV(q.packedUV(start));
            return new Sheet(q, a, b, far, high, u, v, UVPair.unpackU(q.packedUV(right)) - u, UVPair.unpackV(q.packedUV(right)) - v,
                    UVPair.unpackU(q.packedUV(up)) - u, UVPair.unpackV(q.packedUV(up)) - v);
        }

        private static float on(BakedQuad q, int n, Direction.Axis axis) {
            return axis == Direction.Axis.X ? q.position(n).x() : axis == Direction.Axis.Y ? q.position(n).y() : q.position(n).z();
        }

        private long uv(double x, double y) {
            return UVPair.pack((float) (u + x * ua + y * ub), (float) (v + x * va + y * vb));
        }

        /** What of the face lies between two places on the first axis, over a line from {@code lowFrom} to {@code lowTo}; its corners keep their order. */
        BakedQuad piece(double from, double to, double lowFrom, double lowTo) {
            Vector3f[] at = new Vector3f[4];
            long[] uv = new long[4];
            for (int n = 0; n < 4; n++) {
                double x = far[n] ? to : from, y = high[n] ? 1 : far[n] ? lowTo : lowFrom;
                at[n] = new Vector3f(q.position(n)).setComponent(a.ordinal(), (float) x).setComponent(b.ordinal(), (float) y);
                uv[n] = uv(x, y);
            }
            return new BakedQuad(at[0], at[1], at[2], at[3], uv[0], uv[1], uv[2], uv[3], q.direction(), q.materialInfo(), q.bakedNormals(), q.bakedColors());
        }

        /**
         * The strip of the face between two places on its first axis, laid along a line: there its one end lies at {@code (x0, y0)}, the other at
         * {@code (x1, y1)}, places in the cell along the wall ({@code along}) and up. The second axis is the wall's thickness.
         */
        BakedQuad laid(Direction.Axis along, double from, double x0, double y0, double to, double x1, double y1) {
            Vector3f[] at = new Vector3f[4];
            long[] uv = new long[4];
            for (int n = 0; n < 4; n++) {
                at[n] = new Vector3f(q.position(n)).setComponent(along.ordinal(), (float) (far[n] ? x1 : x0)).setComponent(1, (float) (far[n] ? y1 : y0));
                uv[n] = uv(far[n] ? to : from, high[n] ? 1 : 0);
            }
            return new BakedQuad(at[0], at[1], at[2], at[3], uv[0], uv[1], uv[2], uv[3], q.direction(), q.materialInfo());
        }
    }

    @Override
    @Deprecated
    public Material.Baked particleMaterial() { return door.particleMaterial(); }

    @Override
    @Deprecated
    @BakedQuad.MaterialFlags
    public int materialFlags() { return door.materialFlags(); }
}
