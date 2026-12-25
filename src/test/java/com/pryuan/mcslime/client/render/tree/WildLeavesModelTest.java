package com.pryuan.mcslime.client.render.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.pryuan.mcslime.dimension.LabyrinthDimension;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The leaves on the labyrinth's walls and floors stay the cubes they were, with blades on their free sides (user, 2026-12-25), and outside it no leaf is lost on the way to the screen. */
class WildLeavesModelTest {
    private static final Object KEY = new Object();
    /** Stone wherever one looks: a leaf block in it has no free side for a blade to come out of. */
    private static final BlockAndTintGetter STONE = (BlockAndTintGetter) Proxy.newProxyInstance(WildLeavesModelTest.class.getClassLoader(), new Class<?>[] {BlockAndTintGetter.class},
            (level, asked, with) -> asked.getName().equals("getBlockState") ? Blocks.STONE.defaultBlockState() : null);

    /** The block's own model: notes that it was asked, and puts down one part. */
    private static final class Old implements BlockStateModel {
        final BlockStateModelPart part = new WildLeavesModel.Sided(List.of(), List.of(), null);
        int asked;

        @Override
        public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
            asked++;
            parts.add(part);
        }

        @Override
        public Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
            return KEY;
        }

        @Override
        @Deprecated
        public void collectParts(RandomSource random, List<BlockStateModelPart> parts) {
            parts.add(part);
        }

        @Override
        @Deprecated
        public Material.Baked particleMaterial() {
            return null;
        }

        @Override
        @Deprecated
        public int materialFlags() {
            return 5;
        }
    }

    @Test
    void onlyTheLabyrinthKeepsTheOldLook() {
        assertFalse(WildTrees.shaped(LabyrinthDimension.LEVEL));
        assertTrue(WildTrees.shaped(Level.OVERWORLD));
        assertTrue(WildTrees.shaped(Level.NETHER));
    }

    @Test
    void inTheLabyrinthItIsTheOldModelAndNothingElseWhereNoSideIsFree() {
        for (boolean dense : new boolean[] {false, true}) {
            Old old = new Old();
            WildLeavesModel model = new WildLeavesModel(old, null, dense, false, () -> false);
            List<BlockStateModelPart> parts = new ArrayList<>();
            RandomSource random = RandomSource.create(1);
            model.collectParts(STONE, BlockPos.ZERO, null, random, parts);
            assertEquals(1, old.asked);
            assertEquals(1, parts.size());
            assertSame(old.part, parts.getFirst());
            assertNull(model.createGeometryKey(null, BlockPos.ZERO, null, random), "its blades go by its place");
            assertEquals(5, model.materialFlags(null, BlockPos.ZERO, null));
        }
    }

    /** Dense leaves are lit from their open sides: each face is kept once, on an open side, or on none when the block is shut in. */
    @Test
    void everyLeafIsLitFromAnOpenSide() {
        BlockPos at = new BlockPos(8, 8, 8);
        List<BakedQuad> leaves = new ArrayList<>();
        for (Direction d : Direction.values()) for (float far : new float[] {0.1F, 0.4F, 0.7F}) {
            leaves.add(quad(0.5F + d.getStepX() * far, 0.5F + d.getStepY() * far, 0.5F + d.getStepZ() * far));
        }
        for (int shut = 0; shut < 64; shut++) {
            int walls = shut;
            LeafShape shape = new LeafShape((x, y, z) -> {
                for (Direction d : Direction.values()) {
                    if (x == 8 + d.getStepX() && y == 8 + d.getStepY() && z == 8 + d.getStepZ() && (walls >> d.ordinal() & 1) != 0) return LeafShape.Cells.SOLID;
                }
                return x == 8 && y == 8 && z == 8 ? LeafShape.Cells.LEAF : LeafShape.Cells.OPEN;
            }, LeafShape.Style.WILD);
            WildLeavesModel.Sided sided = WildLeavesModel.sided(leaves, shape, at, null);
            Map<BakedQuad, Boolean> seen = new IdentityHashMap<>();
            for (Direction d : Direction.values()) {
                if ((shut >> d.ordinal() & 1) != 0) assertTrue(sided.getQuads(d).isEmpty(), "leaves put on the shut side " + d);
                for (BakedQuad q : sided.getQuads(d)) assertNull(seen.put(q, true));
            }
            assertEquals(shut == 63 ? leaves.size() : 0, sided.getQuads(null).size());
            for (BakedQuad q : sided.getQuads(null)) assertNull(seen.put(q, true));
            assertEquals(leaves.size(), seen.size());
        }
        // on a block open all round, a face lies on the side it is nearest to
        WildLeavesModel.Sided open = WildLeavesModel.sided(leaves, new LeafShape((x, y, z) -> x == 8 && y == 8 && z == 8 ? LeafShape.Cells.LEAF : LeafShape.Cells.OPEN,
                LeafShape.Style.WILD), at, null);
        for (Direction d : Direction.values()) assertEquals(3, open.getQuads(d).size(), d.toString());
    }

    /** On whole trees of the two dense leaves nothing is left to the dark of its own block (in game: a black patch by the trunk). */
    @Test
    void noLeafOfAWholeTreeIsLeftInTheDark() {
        int lit = 0;
        for (var kind : List.of(com.pryuan.mcslime.world.terrain.TreeShapes.Kind.EV_CHARWOOD, com.pryuan.mcslime.world.terrain.TreeShapes.Kind.REDWOOD))
            for (int s = 0; s < kind.count(); s++) {
                Map<List<Integer>, Integer> cells = new java.util.HashMap<>();
                for (int[] c : com.pryuan.mcslime.world.terrain.TreeShapes.grown(kind, s, 0))
                    cells.put(List.of(c[0], c[1], c[2]), c[3] == com.pryuan.mcslime.world.terrain.TreeShapes.LEAF ? LeafShape.Cells.LEAF : LeafShape.Cells.LOG);
                LeafShape shape = new LeafShape((x, y, z) -> cells.getOrDefault(List.of(x, y, z), LeafShape.Cells.OPEN), LeafShape.Style.WILD);
                for (var c : cells.entrySet()) {
                    if (c.getValue() != LeafShape.Cells.LEAF) continue;
                    int x = c.getKey().get(0), y = c.getKey().get(1), z = c.getKey().get(2);
                    List<BakedQuad> quads = new ArrayList<>();
                    for (LeafShape.Face f : shape.faces(x, y, z, 7 + x * 31L + y * 961L + z * 7L)) quads.add(quad(f.at()[0] - x, f.at()[1] - y, f.at()[2] - z));
                    WildLeavesModel.Sided sided = WildLeavesModel.sided(quads, shape, new BlockPos(x, y, z), null);
                    assertEquals(0, sided.getQuads(null).size(), kind + " " + s + ": dark leaves at " + c.getKey());
                    lit += quads.size();
                }
            }
        assertTrue(lit > 1000, "faces looked at: " + lit);
    }

    private static BakedQuad quad(float x, float y, float z) {
        return new BakedQuad(new Vector3f(x - 0.05F, y - 0.05F, z), new Vector3f(x + 0.05F, y - 0.05F, z), new Vector3f(x + 0.05F, y + 0.05F, z), new Vector3f(x - 0.05F, y + 0.05F, z),
                0, 0, 0, 0, Direction.SOUTH, null);
    }
}
