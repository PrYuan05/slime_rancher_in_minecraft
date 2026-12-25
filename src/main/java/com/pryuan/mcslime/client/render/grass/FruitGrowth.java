package com.pryuan.mcslime.client.render.grass;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.util.Util;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import org.joml.Vector3fc;
import org.jspecify.annotations.Nullable;

/**
 * Fruit growing up a stage, smoothly, with the GPU grass on (user 2026-12-18: 「作物(包含蔬果)會有長大的過程(由小到大)」,
 * 「B只有GPU版內是平滑長大」, and for the fruit trees 「也要」). The fruit trees' leaves ({@code FruitingLeavesBlock}) carry their
 * blossom and fruit in the same model as the leaf cube, and Pogofruit and Mint Mango also hang a fruit block under them
 * ({@code HangingFruitBlock}); all of it is drawn in the chunk mesh. When one is seen to go up exactly one stage near the
 * camera, for the few seconds it grows its chunk mesh keeps only the leaf cube ({@link Wrapped}) and the fruit's quads
 * are drawn by {@link SwayingPlants}' pipeline (no sway), lit by the same block renderer the chunk mesh uses, each
 * fruit scaled about where it hangs from the old stage's size to the new one. When it has grown the section is rebuilt
 * and the fruit is back in the chunk mesh.
 * <p>
 * Same rules as the crops: only a stage seen to come (not a chunk loading, joining, a field coming into range, a jump of
 * several stages, a harvest, or bone meal the player just used there); nothing changes with the GPU grass off, or with
 * fast (opaque) leaves, where the leaves' cutout would not match.
 */
public final class FruitGrowth {
    private FruitGrowth() {}

    /** A growth: when it began (draw clock and wall clock), its starting scale. */
    record Growth(float start, float from, long millis) {}

    /** Client: each fruit block's stage as last seen, and the fruit growing now (block pos as long). */
    static final Map<Long, Integer> KNOWN_AGE = new ConcurrentHashMap<>();
    static final Map<Long, Growth> GROWING = new ConcurrentHashMap<>();
    /** What each section's latest build was told: the fruit it draws growing (left out of its chunk mesh). */
    static final Map<Long, Map<Long, Growth>> BUILT = new ConcurrentHashMap<>();
    /** Blocks the player has just used bone meal on (pos -> wall clock): their next stage shows at once. */
    static final Map<Long, Long> BONE_MEAL = new ConcurrentHashMap<>();

    static boolean isFruit(BlockState state) {
        return state.getBlock() instanceof com.pryuan.mcslime.block.FruitingLeavesBlock
                || state.getBlock() instanceof com.pryuan.mcslime.block.HangingFruitBlock;
    }

    static int age(BlockState state) {
        return state.getBlock() instanceof com.pryuan.mcslime.block.HangingFruitBlock
                ? state.getValue(com.pryuan.mcslime.block.HangingFruitBlock.AGE)
                : state.getValue(com.pryuan.mcslime.block.FruitingLeavesBlock.AGE);
    }

    static BlockState withAge(BlockState state, int age) {
        return state.getBlock() instanceof com.pryuan.mcslime.block.HangingFruitBlock
                ? state.setValue(com.pryuan.mcslime.block.HangingFruitBlock.AGE, age)
                : state.setValue(com.pryuan.mcslime.block.FruitingLeavesBlock.AGE, age);
    }

    /** Whether the latest build of {@code pos}'s section draws its fruit growing (so its chunk mesh leaves it out). */
    static boolean drawnGrowing(BlockPos pos) {
        Map<Long, Growth> built = BUILT.get(SectionPos.asLong(pos));
        return built != null && built.containsKey(pos.asLong());
    }

    // ------------------------------------------------------------------------------------------------ leaf or fruit

    /**
     * A leaf-cube face: its four corners lie on one face of the block (0 or 1 across) and fill it (0 to 1 both ways).
     * Everything else in a fruiting leaves model is blossom or fruit. {@code xyz} is the 4 corners, x y z each.
     */
    static boolean isLeafFace(float[] xyz) {
        final float e = 0.002F;
        for (int axis = 0; axis < 3; axis++) {
            float c = xyz[axis];
            if (Math.abs(c) > e && Math.abs(c - 1.0F) > e) continue;
            boolean flat = true;
            for (int v = 1; v < 4; v++) flat &= Math.abs(xyz[v * 3 + axis] - c) <= e;
            if (!flat) continue;
            boolean full = true;
            for (int other = 0; other < 3; other++) {
                if (other == axis) continue;
                float lo = 9, hi = -9;
                for (int v = 0; v < 4; v++) {
                    lo = Math.min(lo, xyz[v * 3 + other]);
                    hi = Math.max(hi, xyz[v * 3 + other]);
                }
                full &= Math.abs(lo) <= e && Math.abs(hi - 1.0F) <= e;
            }
            if (full) return true;
        }
        return false;
    }

    static boolean isLeafFace(BakedQuad q) {
        float[] xyz = new float[12];
        for (int v = 0; v < 4; v++) {
            Vector3fc p = q.position(v);
            xyz[v * 3] = p.x();
            xyz[v * 3 + 1] = p.y();
            xyz[v * 3 + 2] = p.z();
        }
        return isLeafFace(xyz);
    }

    /**
     * The quads of each fruit tree's bare leaves (its stage 0, all variants), by corner positions: a leaves model that
     * is not a plain cube (Kookadoba's) has its own shape, and whatever it has at stage 0 is leaves, not fruit.
     */
    static final Map<net.minecraft.world.level.block.Block, java.util.Set<String>> BARE = new ConcurrentHashMap<>();

    static String signature(BakedQuad q) {
        StringBuilder b = new StringBuilder();
        for (int v = 0; v < 4; v++) {
            Vector3fc p = q.position(v);
            b.append(Math.round(p.x() * 1000)).append(',').append(Math.round(p.y() * 1000)).append(',').append(Math.round(p.z() * 1000)).append(';');
        }
        return b.toString();
    }

    /** A quad of the leaves themselves (not blossom or fruit): a leaf-cube face, or part of the tree's bare leaves. */
    static boolean isLeaf(net.minecraft.world.level.block.Block block, BakedQuad q) {
        if (block instanceof com.pryuan.mcslime.block.HangingFruitBlock) return false;
        if (isLeafFace(q)) return true;
        if (block instanceof com.pryuan.mcslime.block.FruitingLeavesBlock && q.materialInfo().sprite().contents().name().getPath().endsWith("_crown")) return true;   // the leaves shaped by their tree (client.render.tree)
        java.util.Set<String> bare = block == null ? null : BARE.get(block);
        return bare != null && bare.contains(signature(q));
    }

    /** One of the model's parts with only its leaves ({@code leaves}) or only its fruit. */
    record Filtered(BlockStateModelPart part, boolean leaves, net.minecraft.world.level.block.Block block) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            List<BakedQuad> all = part.getQuads(direction);
            if (all.isEmpty()) return all;
            List<BakedQuad> mine = new ArrayList<>(all.size());
            for (BakedQuad q : all) if (isLeaf(block, q) == leaves) mine.add(q);
            return mine;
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

    /**
     * A fruit block's model: its own parts, untouched (the very same objects), except while its fruit is drawn growing,
     * when it keeps only the leaf cube ({@link #leavesOnly}) or, as the grower's view, only the fruit.
     */
    record Wrapped(BlockStateModel original, @Nullable Boolean only) implements DynamicBlockStateModel {
        Wrapped(BlockStateModel original) {
            this(original, null);
        }

        @Override
        public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
            boolean leaves;
            if (only != null) leaves = only;
            else if (drawnGrowing(pos)) leaves = true;
            else {
                original.collectParts(level, pos, state, random, parts);
                return;
            }
            int from = parts.size();
            original.collectParts(level, pos, state, random, parts);
            for (int i = from; i < parts.size(); i++) parts.set(i, new Filtered(parts.get(i), leaves, state == null ? null : state.getBlock()));
        }

        /** The fruit alone, for the grower. */
        Wrapped fruitOnly() {
            return new Wrapped(original, Boolean.FALSE);
        }

        @Override
        @Deprecated
        public Material.Baked particleMaterial() {
            return original.particleMaterial();
        }

        @Override
        public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return original.particleMaterial(level, pos, state);
        }

        @Override
        @Deprecated
        @BakedQuad.MaterialFlags
        public int materialFlags() {
            return original.materialFlags();
        }

        @Override
        @BakedQuad.MaterialFlags
        public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
            return original.materialFlags(level, pos, state);
        }
    }

    // ------------------------------------------------------------------------------------------------ where it hangs

    /**
     * Each fruit quad's growth origin (block space): the fruit's quads are grouped into touching clusters, one per fruit
     * or blossom, and each grows from where it hangs: a fruit under the leaves from its top, one on a side from the
     * side it sits on, a hanging fruit block from the top of its block (its stem).
     */
    static Map<BakedQuad, float[]> origins(List<BakedQuad> quads, boolean hangingBlock) {
        Map<BakedQuad, float[]> out = new IdentityHashMap<>();
        int n = quads.size();
        if (hangingBlock) {
            for (BakedQuad q : quads) out.put(q, new float[]{0.5F, 1.0F, 0.5F});
            return out;
        }
        float[][] box = new float[n][];
        for (int i = 0; i < n; i++) box[i] = bounds(List.of(quads.get(i)));
        int[] group = new int[n];
        for (int i = 0; i < n; i++) group[i] = i;
        for (int i = 0; i < n; i++) for (int j = i + 1; j < n; j++) if (touch(box[i], box[j])) {
            int a = find(group, i), b = find(group, j);
            if (a != b) group[a] = b;
        }
        Map<Integer, List<BakedQuad>> clusters = new java.util.HashMap<>();
        for (int i = 0; i < n; i++) clusters.computeIfAbsent(find(group, i), k -> new ArrayList<>()).add(quads.get(i));
        for (List<BakedQuad> c : clusters.values()) {
            float[] b = bounds(c);
            float cx = (b[0] + b[3]) / 2, cy = (b[1] + b[4]) / 2, cz = (b[2] + b[5]) / 2;
            float[] o;
            if (b[4] <= 0.06F) o = new float[]{cx, b[4], cz};   // under the leaves: from its top
            else {
                float[] d = {Math.abs(b[0]), Math.abs(1 - b[3]), Math.abs(b[2]), Math.abs(1 - b[5]), Math.abs(1 - b[4])};
                int w = 0;
                for (int k = 1; k < d.length; k++) if (d[k] < d[w]) w = k;
                o = switch (w) {
                    case 0 -> new float[]{b[0], cy, cz};
                    case 1 -> new float[]{b[3], cy, cz};
                    case 2 -> new float[]{cx, cy, b[2]};
                    case 3 -> new float[]{cx, cy, b[5]};
                    default -> new float[]{cx, b[1], cz};   // on top: from its bottom
                };
            }
            for (BakedQuad q : c) out.put(q, o);
        }
        return out;
    }

    /** The biggest side of the fruit's quads all together, 0 for none. */
    static float size(List<BakedQuad> quads) {
        if (quads.isEmpty()) return 0;
        float[] b = bounds(quads);
        return Math.max(b[3] - b[0], Math.max(b[4] - b[1], b[5] - b[2]));
    }

    private static int find(int[] g, int i) {
        while (g[i] != i) i = g[i] = g[g[i]];
        return i;
    }

    private static boolean touch(float[] a, float[] b) {
        final float e = 0.03F;
        return a[0] <= b[3] + e && b[0] <= a[3] + e && a[1] <= b[4] + e && b[1] <= a[4] + e && a[2] <= b[5] + e && b[2] <= a[5] + e;
    }

    private static float[] bounds(List<BakedQuad> quads) {
        float[] b = {9, 9, 9, -9, -9, -9};
        for (BakedQuad q : quads) for (int v = 0; v < 4; v++) {
            Vector3fc p = q.position(v);
            b[0] = Math.min(b[0], p.x());
            b[1] = Math.min(b[1], p.y());
            b[2] = Math.min(b[2], p.z());
            b[3] = Math.max(b[3], p.x());
            b[4] = Math.max(b[4], p.y());
            b[5] = Math.max(b[5], p.z());
        }
        return b;
    }

    /** All the fruit quads a model draws for this block (the same variant the chunk mesh picks). */
    static List<BakedQuad> fruitQuads(BlockStateModel original, BlockAndTintGetter level, BlockPos pos, BlockState state) {
        List<BlockStateModelPart> parts = new ArrayList<>();
        RandomSource random = RandomSource.create();
        random.setSeed(state.getSeed(pos));
        new Wrapped(original, Boolean.FALSE).collectParts(level, pos, state, random, parts);
        List<BakedQuad> quads = new ArrayList<>();
        for (BlockStateModelPart p : parts) {
            quads.addAll(p.getQuads(null));
            for (Direction d : Direction.values()) quads.addAll(p.getQuads(d));
        }
        return quads;
    }

    /** How many fruit blocks are growing a stage right now (for captures). */
    public static int growingNow() {
        return GROWING.size();
    }

    static float drawSeconds() {
        return (float) ((Util.getMillis() % 3_600_000L) / 1000.0);
    }
}
