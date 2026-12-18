package com.pryuan.mcslime.client.render.grass;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The fruit trees' smooth growth (GPU grass only): when nothing is growing the wrapped model hands over the very same
 * parts as the original (so cullface, tint, AO and render type cannot change), and only the leaf cube's faces count as
 * leaves.
 */
class FruitGrowthTest {
    /** A part with no quads, told apart by identity. */
    private record StubPart(int id) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            return List.of();
        }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() {
            return id % 2 == 0;
        }

        @Override
        public Material.Baked particleMaterial() {
            return null;
        }

        @Override
        public int materialFlags() {
            return id;
        }
    }

    /** Hands out two of its three parts, picked by the random source, as a weighted variant model does. */
    private record StubModel(List<BlockStateModelPart> parts) implements BlockStateModel {
        @Override
        public void collectParts(RandomSource random, List<BlockStateModelPart> output) {
            int skip = random.nextInt(parts.size());
            for (int i = 0; i < parts.size(); i++) if (i != skip) output.add(parts.get(i));
        }

        @Override
        @Deprecated
        public Material.Baked particleMaterial() {
            return null;
        }

        @Override
        @Deprecated
        public int materialFlags() {
            return 0;
        }
    }

    @Test
    void notGrowingTheWrappedModelGivesTheSameParts() {
        StubModel original = new StubModel(List.of(new StubPart(1), new StubPart(2), new StubPart(3)));
        FruitGrowth.Wrapped wrapped = new FruitGrowth.Wrapped(original);
        FruitGrowth.BUILT.clear();
        for (int seed = 0; seed < 32; seed++) {
            BlockPos pos = new BlockPos(seed * 3, 70, -seed);
            List<BlockStateModelPart> a = new ArrayList<>(), b = new ArrayList<>();
            original.collectParts((BlockAndTintGetter) null, pos, null, RandomSource.create(seed), a);
            wrapped.collectParts((BlockAndTintGetter) null, pos, null, RandomSource.create(seed), b);
            assertEquals(a.size(), b.size());
            for (int i = 0; i < a.size(); i++) assertSame(a.get(i), b.get(i), "part " + i + " was replaced at seed " + seed);
        }
    }

    @Test
    void growingTheChunkMeshKeepsOnlyTheLeavesAndTheGrowerOnlyTheFruit() {
        StubModel original = new StubModel(List.of(new StubPart(1), new StubPart(2), new StubPart(3)));
        BlockPos pos = new BlockPos(5, 70, 9);
        FruitGrowth.BUILT.clear();
        FruitGrowth.BUILT.put(net.minecraft.core.SectionPos.asLong(pos), java.util.Map.of(pos.asLong(), new FruitGrowth.Growth(1.0F, 0.5F, 0L)));
        try {
            List<BlockStateModelPart> chunk = new ArrayList<>(), grower = new ArrayList<>();
            new FruitGrowth.Wrapped(original).collectParts((BlockAndTintGetter) null, pos, null, RandomSource.create(4), chunk);
            new FruitGrowth.Wrapped(original).fruitOnly().collectParts((BlockAndTintGetter) null, pos, null, RandomSource.create(4), grower);
            assertEquals(2, chunk.size());
            for (BlockStateModelPart p : chunk) assertTrue(p instanceof FruitGrowth.Filtered f && f.leaves());
            for (BlockStateModelPart p : grower) assertTrue(p instanceof FruitGrowth.Filtered f && !f.leaves());
            // a filtered part keeps its part's AO and material flags
            FruitGrowth.Filtered f = (FruitGrowth.Filtered) chunk.getFirst();
            assertEquals(f.part().materialFlags(), f.materialFlags());
            assertEquals(f.part().ambientOcclusion(), f.ambientOcclusion());
        } finally {
            FruitGrowth.BUILT.clear();
        }
    }

    private static float[] quad(float... xyz) {
        return xyz;
    }

    @Test
    void onlyFullBlockFacesAreLeaves() {
        // the leaf cube's six faces
        assertTrue(FruitGrowth.isLeafFace(quad(0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1)));   // down
        assertTrue(FruitGrowth.isLeafFace(quad(0, 1, 0, 0, 1, 1, 1, 1, 1, 1, 1, 0)));   // up
        assertTrue(FruitGrowth.isLeafFace(quad(0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0, 0)));   // north
        assertTrue(FruitGrowth.isLeafFace(quad(1, 0, 1, 1, 1, 1, 0, 1, 1, 0, 0, 1)));   // south
        assertTrue(FruitGrowth.isLeafFace(quad(0, 0, 1, 0, 1, 1, 0, 1, 0, 0, 0, 0)));   // west
        assertTrue(FruitGrowth.isLeafFace(quad(1, 0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1)));   // east
        // a fruit's face hanging under the leaves, a blossom just off the side, a small face on the block's side, and a
        // cross quad of a hanging fruit block
        assertFalse(FruitGrowth.isLeafFace(quad(0.46F, -0.2F, 0.25F, 0.65F, -0.2F, 0.25F, 0.65F, -0.2F, 0.44F, 0.46F, -0.2F, 0.44F)));
        assertFalse(FruitGrowth.isLeafFace(quad(-0.001F, 0.34F, 0.42F, -0.001F, 0.72F, 0.42F, -0.001F, 0.72F, 0.79F, -0.001F, 0.34F, 0.79F)));
        assertFalse(FruitGrowth.isLeafFace(quad(0, 0.3F, 0.3F, 0, 0.7F, 0.3F, 0, 0.7F, 0.7F, 0, 0.3F, 0.7F)));
        assertFalse(FruitGrowth.isLeafFace(quad(0.15F, 0, 0.15F, 0.15F, 1, 0.15F, 0.85F, 1, 0.85F, 0.85F, 0, 0.85F)));
        // a fruit face lying on the leaf cube's bottom but smaller than it
        assertFalse(FruitGrowth.isLeafFace(quad(0.2F, 0, 0.2F, 0.8F, 0, 0.2F, 0.8F, 0, 0.8F, 0.2F, 0, 0.8F)));
    }
}
