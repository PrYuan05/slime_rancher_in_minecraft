package com.pryuan.mcslime.client.render.tree;

import com.pryuan.mcslime.block.FruitingLeavesBlock;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import net.neoforged.neoforge.client.model.quad.BakedColors;
import net.neoforged.neoforge.client.model.quad.BakedNormals;
import org.joml.Vector3f;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * A fruit tree's leaf block: leaves shaped by the trunk and the leaves near ({@link LeafShape}) in place of the cube, and the
 * block's own blossom and fruit, the same models as ever, moved in or out to where the leaves now end.
 */
record FruitLeavesModel(BlockStateModel original, BakedQuad.MaterialInfo leaf) implements DynamicBlockStateModel {
    private static final Direction[] FACES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    /** The sides in {@link LeafShape}'s order. */
    private static final int UP = 4, DOWN = 5;

    /** One fruit or blossom with its stem: its faces, middle and half size. */
    private record Cluster(List<BakedQuad> quads, double[] mid, double[] half) {}

    /** The clusters of each fruit model (the game keeps one object for each, until the models are loaded again). */
    private static final Map<BlockStateModelPart, List<Cluster>> CLUSTERS = java.util.Collections.synchronizedMap(new IdentityHashMap<>());

    private record Moved(List<BlockStateModelPart> from, List<BakedQuad> quads) {}

    static void clear() {
        CLUSTERS.clear();
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        List<BlockStateModelPart> own = new ArrayList<>();
        original.collectParts(level, pos, state, random, own);
        if (own.isEmpty()) return;
        CrownCells cells = CrownCells.at(level, pos, LeafShape.Style.FRUIT);
        BlockPos at = CrownCells.local(level, pos);
        int cell = at.getY() << 8 | at.getZ() << 4 | at.getX();
        Material.Baked particle = own.getFirst().particleMaterial();
        parts.add(new Faces(leaves(cells, at, cell, pos, leaf), particle));
        if (state != null && state.hasProperty(FruitingLeavesBlock.AGE) && state.getValue(FruitingLeavesBlock.AGE) == 0) return;
        List<BakedQuad> fruit = fruit(cells, at, cell, own);
        if (!fruit.isEmpty()) parts.add(new Faces(fruit, particle));
    }

    // ------------------------------------------------------------------------------------------------ leaves

    private record Shaped(BakedQuad.MaterialInfo leaf, List<BakedQuad> quads) {}

    /** The leaves of the block at {@code at} (in its section), in the picture {@code leaf}; kept until what shapes them changes. */
    static List<BakedQuad> leaves(CrownCells cells, BlockPos at, int cell, BlockPos pos, BakedQuad.MaterialInfo leaf) {
        if (cells.leaves.get(cell) instanceof Shaped known && known.leaf == leaf) return known.quads;
        List<LeafShape.Face> faces;
        synchronized (cells) {
            faces = cells.shape.faces(at.getX(), at.getY(), at.getZ(), pos.asLong());
        }
        List<BakedQuad> quads = new ArrayList<>(faces.size() * 2);
        for (LeafShape.Face f : faces) {
            quads.add(quad(f, at, false, leaf));
            if (f.twoSided()) quads.add(quad(f, at, true, leaf));
        }
        cells.leaves.put(cell, new Shaped(leaf, quads));
        return quads;
    }

    private static BakedQuad quad(LeafShape.Face f, BlockPos at, boolean back, BakedQuad.MaterialInfo leaf) {
        float across = leaf.sprite().contents().width(), down = leaf.sprite().contents().height();   // LeafShape counts in texels
        Vector3f[] p = new Vector3f[4];
        long[] uv = new long[4];
        int[] normal = new int[4], tone = new int[4];
        for (int v = 0; v < 4; v++) {
            int c = back ? v : 3 - v;   // the game goes round a face the other way
            p[v] = new Vector3f(f.at()[c * 3] - at.getX(), f.at()[c * 3 + 1] - at.getY(), f.at()[c * 3 + 2] - at.getZ());
            uv[v] = UVPair.pack(leaf.sprite().getU(f.uv()[c * 2] / across), leaf.sprite().getV(f.uv()[c * 2 + 1] / down));
            normal[v] = BakedNormals.pack(f.normal()[c * 3], f.normal()[c * 3 + 1], f.normal()[c * 3 + 2]);
            int t = Math.min(255, Math.round(f.tone()[c] * 255));
            tone[v] = ARGB.color(255, t, t, t);
        }
        return new BakedQuad(p[0], p[1], p[2], p[3], uv[0], uv[1], uv[2], uv[3],
                Direction.getApproximateNearest(f.normal()[0], f.normal()[1], f.normal()[2]), leaf,
                BakedNormals.of(normal[0], normal[1], normal[2], normal[3]), BakedColors.of(tone[0], tone[1], tone[2], tone[3]));
    }

    // ------------------------------------------------------------------------------------------------ fruit

    private static List<BakedQuad> fruit(CrownCells cells, BlockPos at, int cell, List<BlockStateModelPart> own) {
        // the same faces each time they are asked for: the fruit that grows is found again by its faces (SwayingPlants)
        if (cells.fruit.get(cell) instanceof Moved m && m.from.equals(own)) return m.quads;
        List<BakedQuad> out = new ArrayList<>();
        synchronized (cells) {
            for (BlockStateModelPart part : own) move(cells.shape, at.getX(), at.getY(), at.getZ(), CLUSTERS.computeIfAbsent(part, FruitLeavesModel::clusters), out);
        }
        cells.fruit.put(cell, new Moved(List.copyOf(own), out));
        return out;
    }

    private static void move(LeafShape shape, int x, int y, int z, List<Cluster> clusters, List<BakedQuad> out) {
        boolean[] open = new boolean[6];
        for (int f = 0; f < 6; f++) open[f] = !shape.crown(x + LeafShape.OUT[f][0], y + LeafShape.OUT[f][1], z + LeafShape.OUT[f][2]);
        int had = out.size();
        Cluster biggest = null;
        for (Cluster c : clusters) {
            if (biggest == null || c.quads.size() > biggest.quads.size()) biggest = c;
            int side = -1;
            double far = -9;
            for (int f = 0; f < 6; f++) {
                double d = along(c.mid, f);
                if (f != UP && open[f] && d > far) {
                    far = d;
                    side = f;
                }
            }
            if (side < 0 || far < 0.2 && !shape.lone(x, y, z)) continue;   // it hangs on a side that is shut: inside the crown
            int[] n = LeafShape.OUT[side];
            double s = shape.out(x, y, z, c.mid[0] - n[0] * far, c.mid[1] - n[1] * far, c.mid[2] - n[2] * far, side) - 0.5 + (side == DOWN ? 0.03 : 0.05);
            for (BakedQuad q : c.quads) {
                boolean seen = false;
                for (int v = 0; v < 4 && !seen; v++) {
                    Vector3fc p = q.position(v);
                    seen = !shape.buried(x + p.x() + n[0] * s, y + p.y() + n[1] * s, z + p.z() + n[2] * s);
                }
                if (seen) out.add(shifted(q, n[0] * s, n[1] * s, n[2] * s));
            }
        }
        if (out.size() > had || biggest == null) return;
        for (int f : new int[]{DOWN, 1, 0, 3, 2, UP}) {   // it bears, but its fruit hung on shut sides: one bunch on an open side
            if (!open[f]) continue;
            int[] n = LeafShape.OUT[f];
            double reach = shape.out(x, y, z, 0, 0, 0, f) + Math.abs(along(biggest.half, f)) - 0.04;
            for (BakedQuad q : biggest.quads) out.add(shifted(q, n[0] * reach - biggest.mid[0], n[1] * reach - biggest.mid[1], n[2] * reach - biggest.mid[2]));
            return;
        }
    }

    private static double along(double[] v, int side) {
        int[] n = LeafShape.OUT[side];
        return v[0] * n[0] + v[1] * n[1] + v[2] * n[2];
    }

    private static BakedQuad shifted(BakedQuad q, double x, double y, double z) {
        Vector3f d = new Vector3f((float) x, (float) y, (float) z);
        return new BakedQuad(new Vector3f(q.position0()).add(d), new Vector3f(q.position1()).add(d), new Vector3f(q.position2()).add(d), new Vector3f(q.position3()).add(d),
                q.packedUV0(), q.packedUV1(), q.packedUV2(), q.packedUV3(), q.direction(), q.materialInfo(), q.bakedNormals(), q.bakedColors());
    }

    /** The fruit's faces (all but the old leaf cube's), put together where they touch. */
    private static List<Cluster> clusters(BlockStateModelPart part) {
        List<BakedQuad> quads = new ArrayList<>();
        for (Direction face : FACES) for (BakedQuad q : part.getQuads(face)) if (!cubeFace(q)) quads.add(q);
        int n = quads.size();
        double[][] box = new double[n][];
        int[] group = new int[n];
        for (int i = 0; i < n; i++) {
            box[i] = box(List.of(quads.get(i)));
            group[i] = i;
        }
        for (boolean more = true; more; ) {
            more = false;
            for (int i = 0; i < n; i++) for (int j = 0; j < i; j++) {
                if (group[i] == group[j] || !touch(box[i], box[j])) continue;
                group[i] = group[j] = Math.min(group[i], group[j]);
                more = true;
            }
        }
        Map<Integer, List<BakedQuad>> sets = new java.util.TreeMap<>();
        for (int i = 0; i < n; i++) sets.computeIfAbsent(group[i], k -> new ArrayList<>()).add(quads.get(i));
        List<Cluster> out = new ArrayList<>();
        for (List<BakedQuad> set : sets.values()) {
            double[] b = box(set);
            out.add(new Cluster(set, new double[]{(b[0] + b[3]) / 2 - 0.5, (b[1] + b[4]) / 2 - 0.5, (b[2] + b[5]) / 2 - 0.5},
                    new double[]{(b[3] - b[0]) / 2, (b[4] - b[1]) / 2, (b[5] - b[2]) / 2}));
        }
        return out;
    }

    private static boolean touch(double[] a, double[] b) {
        for (int i = 0; i < 3; i++) if (a[i] - 0.02 > b[i + 3] || b[i] - 0.02 > a[i + 3]) return false;
        return true;
    }

    private static double[] box(List<BakedQuad> quads) {
        double[] b = {9, 9, 9, -9, -9, -9};
        for (BakedQuad q : quads) for (int v = 0; v < 4; v++) for (int a = 0; a < 3; a++) {
            b[a] = Math.min(b[a], q.position(v).get(a));
            b[a + 3] = Math.max(b[a + 3], q.position(v).get(a));
        }
        return b;
    }

    private static boolean cubeFace(BakedQuad q) {
        double[] b = box(List.of(q));
        int full = 0, flat = 0;
        for (int a = 0; a < 3; a++) {
            if (Math.abs(b[a]) < 0.002 && Math.abs(b[a + 3] - 1) < 0.002) full++;
            else if (b[a + 3] - b[a] < 0.002 && (Math.abs(b[a]) < 0.002 || Math.abs(b[a] - 1) < 0.002)) flat++;
        }
        return full == 2 && flat == 1;
    }

    // ------------------------------------------------------------------------------------------------ the rest

    /** Faces that no neighbour hides. */
    record Faces(List<BakedQuad> quads, Material.Baked particleMaterial) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            return direction == null ? quads : List.of();
        }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() {
            return true;
        }

        @Override
        public TriState ambientOcclusion() {
            return TriState.DEFAULT;
        }

        @Override
        @BakedQuad.MaterialFlags
        public int materialFlags() {
            return 0;
        }
    }

    @Override
    @Deprecated
    public Material.Baked particleMaterial() {
        return original.particleMaterial();
    }

    @Override
    @Deprecated
    @BakedQuad.MaterialFlags
    public int materialFlags() {
        return original.materialFlags();
    }
}
