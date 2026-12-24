package com.pryuan.mcslime.client.render.tree;

import com.pryuan.mcslime.block.FruitTreeLogBlock;
import java.util.List;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.TriState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;
import org.jspecify.annotations.Nullable;

/**
 * An upright fruit tree log: part of the tree's trunk when it stands in a tree, a plain post when it was built with. A tree is a
 * column of the logs on solid ground with its own leaves round the top; the block so many up from the ground draws that piece
 * of the trunk ({@code <tree>_trunk_<n>.json}, docs/art_spec_v7/fruit_trees/trunks.py).
 */
record TreeTrunkModel(BlockStateModel original, List<BlockStateModelPart> pieces, Block leaves) implements DynamicBlockStateModel {
    /** Taller than any fruit tree's trunk. */
    private static final int TALLEST = 8;

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        int piece = level == BlockAndTintGetter.EMPTY ? -1 : piece(level, pos, state.getBlock());
        if (piece < 0) {
            original.collectParts(level, pos, state, random, parts);
            return;
        }
        boolean goesOn = piece + 1 < pieces.size() && upright(level.getBlockState(pos.above()), state.getBlock());
        parts.add(goesOn ? new Uncapped(pieces.get(piece)) : pieces.get(piece));
    }

    /** Which piece of the trunk this log is, -1 when it is none. */
    private int piece(BlockAndTintGetter level, BlockPos pos, Block log) {
        BlockPos.MutableBlockPos at = pos.mutable().move(Direction.DOWN);
        int up = 0;
        while (upright(level.getBlockState(at), log)) {
            at.move(Direction.DOWN);
            if (++up >= pieces.size()) return -1;
        }
        BlockState ground = level.getBlockState(at);
        if (ground.isAir() || ground.getBlock() == log || ground.canBeReplaced()) return -1;
        at.setWithOffset(pos, Direction.UP);
        for (int i = 0; upright(level.getBlockState(at), log); i++) {
            if (i > TALLEST) return -1;
            at.move(Direction.UP);
        }
        int x = at.getX(), y = at.getY() - 1, z = at.getZ();
        for (int dy = 2; dy >= -1; dy--) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            if (level.getBlockState(at.set(x + dx, y + dy, z + dz)).getBlock() == leaves) return up;
        return -1;
    }

    private static boolean upright(BlockState state, Block log) {
        return state.getBlock() == log && state.getValue(FruitTreeLogBlock.ROOT) == FruitTreeLogBlock.Root.NONE && state.getValue(FruitTreeLogBlock.AXIS) == Direction.Axis.Y;
    }

    /** A piece with the trunk going on above it: its cut ends (culled upwards in the model) are not drawn. */
    private record Uncapped(BlockStateModelPart piece) implements BlockStateModelPart {
        @Override
        public List<BakedQuad> getQuads(@Nullable Direction direction) {
            return direction == Direction.UP ? List.of() : piece.getQuads(direction);
        }

        @Override
        @Deprecated
        public boolean useAmbientOcclusion() {
            return piece.useAmbientOcclusion();
        }

        @Override
        public TriState ambientOcclusion() {
            return piece.ambientOcclusion();
        }

        @Override
        public Material.Baked particleMaterial() {
            return piece.particleMaterial();
        }

        @Override
        @BakedQuad.MaterialFlags
        public int materialFlags() {
            return piece.materialFlags();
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
