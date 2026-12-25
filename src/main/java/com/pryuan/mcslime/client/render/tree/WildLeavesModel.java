package com.pryuan.mcslime.client.render.tree;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import org.jspecify.annotations.Nullable;

/**
 * A wild tree's leaf block: leaves shaped by the trunk and the leaves near ({@link LeafShape.Style#WILD}) in place of the cube.
 * Where {@code shaped} says no (the leaves on the walls and floors of the Grey Labyrinth, whose buildings use the same blocks) it is the
 * old model and nothing else.
 *
 * @param dense the block lets no light through, so its own place is dark: each leaf is lit from the open side it lies on
 */
record WildLeavesModel(BlockStateModel original, BakedQuad.MaterialInfo leaf, boolean dense, BooleanSupplier shaped) implements DynamicBlockStateModel {
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP, Direction.DOWN};

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        if (!shaped.getAsBoolean()) {
            original.collectParts(level, pos, state, random, parts);
            return;
        }
        CrownCells cells = CrownCells.at(level, pos, LeafShape.Style.WILD);
        BlockPos at = CrownCells.local(level, pos);
        int cell = at.getY() << 8 | at.getZ() << 4 | at.getX();
        List<BakedQuad> leaves = FruitLeavesModel.leaves(cells, at, cell, pos, leaf);
        if (leaves.isEmpty()) return;
        if (!dense) {
            parts.add(new FruitLeavesModel.Faces(leaves, original.particleMaterial()));
            return;
        }
        if (cells.fruit.get(cell) instanceof Sided known && known.from == leaves) {
            parts.add(known);
            return;
        }
        Sided sided = sided(leaves, cells.shape, at, original.particleMaterial());
        cells.fruit.put(cell, sided);
        parts.add(sided);
    }

    static Sided sided(List<BakedQuad> leaves, LeafShape shape, BlockPos at, Material.Baked particle) {
        List<List<BakedQuad>> sides = new ArrayList<>();
        for (int f = 0; f < 7; f++) sides.add(new ArrayList<>());
        boolean[] open = new boolean[6];
        boolean any = false;
        for (int f = 0; f < 6; f++) any |= open[f] = shape.open(at.getX() + LeafShape.OUT[f][0], at.getY() + LeafShape.OUT[f][1], at.getZ() + LeafShape.OUT[f][2]);
        // shut in but for the trunk: seen past it, and lit from there; the block's own place is pitch dark
        if (!any) for (int f = 0; f < 6; f++) open[f] = shape.wood(at.getX() + LeafShape.OUT[f][0], at.getY() + LeafShape.OUT[f][1], at.getZ() + LeafShape.OUT[f][2]);
        for (BakedQuad q : leaves) {
            double x = 0, y = 0, z = 0, far = -9;
            for (int v = 0; v < 4; v++) {
                x += q.position(v).x() / 4 - 0.125;
                y += q.position(v).y() / 4 - 0.125;
                z += q.position(v).z() / 4 - 0.125;
            }
            int side = -1;
            for (int f = 0; f < 6; f++) {
                double d = x * LeafShape.OUT[f][0] + y * LeafShape.OUT[f][1] + z * LeafShape.OUT[f][2];
                if (!open[f] || d <= far) continue;
                far = d;
                side = f;
            }
            sides.get(side < 0 ? 6 : SIDES[side].ordinal()).add(q);
        }
        return new Sided(leaves, sides, particle);
    }

    /** Each face with the side it takes its light from. */
    record Sided(List<BakedQuad> from, List<List<BakedQuad>> sides, Material.Baked particleMaterial) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            return sides.get(direction == null ? 6 : direction.ordinal());
        }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() {
            return false;
        }

        @Override
        public TriState ambientOcclusion() {
            return TriState.FALSE;
        }

        @Override
        @BakedQuad.MaterialFlags
        public int materialFlags() {
            return 0;
        }
    }

    @Override
    public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return shaped.getAsBoolean() ? null : original.createGeometryKey(level, pos, state, random);
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return original.particleMaterial(level, pos, state);
    }

    @Override
    @BakedQuad.MaterialFlags
    public int materialFlags(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return original.materialFlags(level, pos, state);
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
