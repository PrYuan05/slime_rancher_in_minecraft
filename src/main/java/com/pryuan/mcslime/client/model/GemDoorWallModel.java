package com.pryuan.mcslime.client.model;

import com.mojang.serialization.MapCodec;
import com.pryuan.mcslime.block.GemDoorMove;
import com.pryuan.mcslime.block.GemDoorWall;
import com.pryuan.mcslime.block.PlortDoorPartBlock;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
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
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * The wall round a round gem door ({@link PlortDoorPartBlock}): the faces of the stone beside each cell ({@link GemDoorWall}), cut out where the
 * round hole is. They come from that stone's own model at the cell's own place, so its pattern, its light and the shadows in its corners run on
 * from the wall up to the hole's edge, which PlortDoorRenderer draws before it.
 *
 * <p>Blockstate JSON: {@code {"type": "mcslime:gem_door_wall", "plain": {"model": ...}}}; {@code plain} is for cells of no round door.
 */
public final class GemDoorWallModel implements DynamicBlockStateModel {
    private final BlockStateModel plain;

    private GemDoorWallModel(BlockStateModel plain) { this.plain = plain; }

    private static BlockStateModel of(BlockState state) {
        return Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
    }

    private static Direction front(BlockState state) {
        return state.getValue(PlortDoorPartBlock.AXIS) == Direction.Axis.X ? Direction.SOUTH : Direction.EAST;
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        int[] cell = state.hasProperty(PlortDoorPartBlock.FRAME) ? GemDoorMove.cell(state.getValue(PlortDoorPartBlock.FRAME)) : null;
        if (cell == null) return;
        wall(level, pos, random, cell[0], cell[1], cell[2], List.of(front(state), front(state).getOpposite()), GemDoorMove.wall(cell[0], cell[1], cell[2]), parts);
    }

    /**
     * What of the wall lies in a cell of a doorway {@code size} blocks wide, {@code i} beside its middle column and {@code j} up: the faces of the
     * stone beside it on the sides {@code faces}, cut to {@code boxes}, and where nothing stands beside the doorway its outside. Where the walls on
     * the left and on the right are not of one stone, they meet in the middle of the middle column.
     */
    static void wall(BlockAndTintGetter level, BlockPos pos, RandomSource random, int size, int i, int j, List<Direction> faces, List<double[]> boxes, List<BlockStateModelPart> parts) {
        boolean side = Math.abs(i) == size / 2, top = j == size - 1;
        if (boxes.isEmpty() && !side && !top) return;
        Direction front = faces.getFirst(), along = front.getAxis() == Direction.Axis.Z ? Direction.EAST : Direction.SOUTH;
        List<BlockStateModelPart> own = new ArrayList<>(2);
        for (Direction face : faces) for (int way = i > 0 ? 1 : -1; way <= (i < 0 ? -1 : 1); way += 2) {
            BlockState stone = GemDoorWall.beside(level, pos, face, size, i, j, way);
            boolean halves = i == 0 && stone != GemDoorWall.beside(level, pos, face, size, i, j, -way);
            if (i == 0 && way > 0 && !halves) continue;                       // one stone on both sides: the whole width is there
            own.clear();
            of(stone).collectParts(level, pos, stone, random, own);
            for (BlockStateModelPart part : own) {
                List<BakedQuad> cut = new ArrayList<>(boxes.size());
                for (BakedQuad q : facing(part, face)) for (double[] box : halves ? half(boxes, way) : boxes) {
                    BakedQuad piece = cut(q, along == Direction.EAST, box);
                    if (piece != null) cut.add(piece);
                }
                if (!cut.isEmpty()) parts.add(new Face(part, face, cut));
                if (face != front || i == 0 && way > 0) continue;
                // where nothing stands beside the doorway, its outside shows
                if (side) parts.add(new Face(part, i > 0 ? along : along.getOpposite(), part.getQuads(i > 0 ? along : along.getOpposite())));
                if (top) parts.add(new Face(part, Direction.UP, part.getQuads(Direction.UP)));
            }
        }
    }

    /** What of the boxes lies in one half of the cell: the eastern or southern one, or the other. */
    static List<double[]> half(List<double[]> boxes, int way) {
        List<double[]> out = new ArrayList<>(boxes.size());
        for (double[] b : boxes) {
            double from = way > 0 ? Math.max(b[0], 8) : b[0], to = way > 0 ? b[2] : Math.min(b[2], 8);
            if (from < to) out.add(new double[]{from, b[1], to, b[3]});
        }
        return out;
    }

    private static List<BakedQuad> facing(BlockStateModelPart part, Direction face) {
        List<BakedQuad> out = new ArrayList<>(part.getQuads(face));
        for (BakedQuad q : part.getQuads(null)) if (q.direction() == face) out.add(q);
        return out;
    }

    /** What of an upright rectangular face lies in the box {from, low, to, high} (px along the wall and up), with its own piece of the texture; null if nothing does. */
    static @Nullable BakedQuad cut(BakedQuad q, boolean alongX, double[] box) {
        float a0 = Float.MAX_VALUE, a1 = -Float.MAX_VALUE, b0 = Float.MAX_VALUE, b1 = -Float.MAX_VALUE;
        for (int n = 0; n < 4; n++) {
            float a = along(q.position(n), alongX), b = q.position(n).y();
            a0 = Math.min(a0, a);
            a1 = Math.max(a1, a);
            b0 = Math.min(b0, b);
            b1 = Math.max(b1, b);
        }
        float from = Math.max(a0, (float) (box[0] / 16.0)), to = Math.min(a1, (float) (box[2] / 16.0));
        float low = Math.max(b0, (float) (box[1] / 16.0)), high = Math.min(b1, (float) (box[3] / 16.0));
        if (from >= to || low >= high) return null;
        int start = -1, right = -1, up = -1;
        boolean[] isRight = new boolean[4], isUp = new boolean[4];
        for (int n = 0; n < 4; n++) {
            float a = along(q.position(n), alongX), b = q.position(n).y();
            isRight[n] = a1 - a < a - a0;
            isUp[n] = b1 - b < b - b0;
            if (Math.min(a1 - a, a - a0) > 1.0E-3F || Math.min(b1 - b, b - b0) > 1.0E-3F) return null;      // not a rectangle: no stone's face
            if (!isRight[n] && !isUp[n]) start = n;
            else if (!isUp[n]) right = n;
            else if (!isRight[n]) up = n;
        }
        if (start < 0 || right < 0 || up < 0) return null;
        float u = UVPair.unpackU(q.packedUV(start)), v = UVPair.unpackV(q.packedUV(start)), w = a1 - a0, h = b1 - b0;
        float ua = (UVPair.unpackU(q.packedUV(right)) - u) / w, va = (UVPair.unpackV(q.packedUV(right)) - v) / w;
        float ub = (UVPair.unpackU(q.packedUV(up)) - u) / h, vb = (UVPair.unpackV(q.packedUV(up)) - v) / h;
        Vector3fc[] at = new Vector3fc[4];
        long[] uv = new long[4];
        for (int n = 0; n < 4; n++) {
            float a = isRight[n] ? to : from, b = isUp[n] ? high : low;
            at[n] = alongX ? new Vector3f(a, b, q.position(n).z()) : new Vector3f(q.position(n).x(), b, a);
            uv[n] = UVPair.pack(u + (a - a0) * ua + (b - b0) * ub, v + (a - a0) * va + (b - b0) * vb);
        }
        return new BakedQuad(at[0], at[1], at[2], at[3], uv[0], uv[1], uv[2], uv[3], q.direction(), q.materialInfo(), q.bakedNormals(), q.bakedColors());
    }

    private static float along(Vector3fc p, boolean alongX) { return alongX ? p.x() : p.z(); }

    @Override
    @Deprecated
    public Material.Baked particleMaterial() { return plain.particleMaterial(); }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        int[] cell = state.hasProperty(PlortDoorPartBlock.FRAME) ? GemDoorMove.cell(state.getValue(PlortDoorPartBlock.FRAME)) : null;
        if (cell == null) return plain.particleMaterial();
        BlockState stone = GemDoorWall.beside(level, pos, front(state), cell[0], cell[1], cell[2]);
        return of(stone).particleMaterial(level, pos, stone);
    }

    @Override
    @Deprecated
    @BakedQuad.MaterialFlags
    public int materialFlags() { return plain.materialFlags(); }

    /** Some faces of a stone's part, all on one side. */
    private record Face(BlockStateModelPart part, Direction side, List<BakedQuad> quads) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) { return direction == side ? quads : List.of(); }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() { return part.useAmbientOcclusion(); }

        @Override
        public TriState ambientOcclusion() { return part.ambientOcclusion(); }

        @Override
        public Material.Baked particleMaterial() { return part.particleMaterial(); }

        @Override
        @BakedQuad.MaterialFlags
        public int materialFlags() { return part.materialFlags(); }
    }

    public record Unbaked(BlockStateModel.Unbaked plain) implements CustomUnbakedBlockStateModel {
        public static final MapCodec<Unbaked> MAP_CODEC = BlockStateModel.Unbaked.CODEC.fieldOf("plain").xmap(Unbaked::new, Unbaked::plain);

        @Override
        public BlockStateModel bake(ModelBaker baker) { return new GemDoorWallModel(plain.bake(baker)); }

        @Override
        public void resolveDependencies(Resolver resolver) { plain.resolveDependencies(resolver); }

        @Override
        public MapCodec<? extends CustomUnbakedBlockStateModel> codec() { return MAP_CODEC; }
    }
}
