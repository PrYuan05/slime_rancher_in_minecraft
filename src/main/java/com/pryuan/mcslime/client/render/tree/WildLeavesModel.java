package com.pryuan.mcslime.client.render.tree;

import java.util.List;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;

/** A wild tree's leaf block: leaves shaped by the trunk and the leaves near ({@link LeafShape.Style#WILD}) in place of the cube. */
record WildLeavesModel(BlockStateModel original, BakedQuad.MaterialInfo leaf) implements DynamicBlockStateModel {
    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        CrownCells cells = CrownCells.at(level, pos, LeafShape.Style.WILD);
        BlockPos at = CrownCells.local(level, pos);
        List<BakedQuad> leaves = FruitLeavesModel.leaves(cells, at, at.getY() << 8 | at.getZ() << 4 | at.getX(), pos, leaf);
        if (!leaves.isEmpty()) parts.add(new FruitLeavesModel.Faces(leaves, original.particleMaterial()));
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
