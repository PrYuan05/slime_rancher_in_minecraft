package com.pryuan.mcslime.client.render.tree;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.FruitTreeLogBlock;
import com.pryuan.mcslime.block.FruitingLeavesBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/** The seven fruit trees whose leaves and trunks take their shape from each other (Kookadoba's bush does not). */
public final class FruitTrees {
    private FruitTrees() {}

    private record Tree(String name, Supplier<FruitTreeLogBlock> log, Supplier<FruitingLeavesBlock> leaves, StandaloneModelKey<BlockStateModelPart> crown,
                        List<StandaloneModelKey<BlockStateModelPart>> trunk) {}

    private static final List<Tree> TREES = List.of(
            tree("pogofruit", McSlimeBlocks.POGOFRUIT_LOG, McSlimeBlocks.POGOFRUIT_LEAVES, 4),
            tree("mint_mango", McSlimeBlocks.MINT_MANGO_LOG, McSlimeBlocks.MINT_MANGO_LEAVES, 4),
            tree("cuberry", McSlimeBlocks.CUBERRY_LOG, McSlimeBlocks.CUBERRY_LEAVES, 2),
            tree("phase_lemon", McSlimeBlocks.PHASE_LEMON_LOG, McSlimeBlocks.PHASE_LEMON_LEAVES, 3),
            tree("pomegranite", McSlimeBlocks.POMEGRANITE_LOG, McSlimeBlocks.POMEGRANITE_LEAVES, 5),
            tree("prickle_pear", McSlimeBlocks.PRICKLE_PEAR_LOG, McSlimeBlocks.PRICKLE_PEAR_LEAVES, 4),
            tree("polaricherry", McSlimeBlocks.POLARICHERRY_LOG, McSlimeBlocks.POLARICHERRY_LEAVES, 2));

    private static Tree tree(String name, Supplier<FruitTreeLogBlock> log, Supplier<FruitingLeavesBlock> leaves, int pieces) {
        List<StandaloneModelKey<BlockStateModelPart>> trunk = new ArrayList<>();
        for (int k = 0; k < pieces; k++) trunk.add(key(name + "_trunk_" + k));
        return new Tree(name, log, leaves, key(name + "_crown"), List.copyOf(trunk));
    }

    private static StandaloneModelKey<BlockStateModelPart> key(String name) {
        return new StandaloneModelKey<>(() -> McSlimeMod.MODID + ":" + name);
    }

    public static void onRegisterStandalone(ModelEvent.RegisterStandalone event) {
        for (Tree t : TREES) {
            event.register(t.crown, SimpleUnbakedStandaloneModel.simpleModelWrapper(McSlimeMod.id("block/" + t.name + "_crown")));
            for (int k = 0; k < t.trunk.size(); k++)
                event.register(t.trunk.get(k), SimpleUnbakedStandaloneModel.simpleModelWrapper(McSlimeMod.id("block/" + t.name + "_trunk_" + k)));
        }
    }

    /** Before the GPU grass takes the fruit's models apart ({@code SwayingPlants}), which has to see these. */
    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        CrownCells.clear();
        FruitLeavesModel.clear();
        Map<BlockState, BlockStateModel> models = event.getBakingResult().blockStateModels();
        var baked = event.getBakingResult().standaloneModels();
        for (Tree t : TREES) {
            BakedQuad.MaterialInfo leaf = leaf(baked.get(t.crown));
            if (leaf == null) {
                McSlimeMod.LOGGER.error("[FruitTrees] no crown picture for {}: its leaves stay cubes", t.name);
                continue;
            }
            for (BlockState state : t.leaves.get().getStateDefinition().getPossibleStates())
                models.computeIfPresent(state, (s, model) -> new FruitLeavesModel(model, leaf));
            List<BlockStateModelPart> pieces = new ArrayList<>();
            for (var key : t.trunk) if (baked.get(key) != null) pieces.add(baked.get(key));
            if (pieces.size() < t.trunk.size()) {
                McSlimeMod.LOGGER.error("[FruitTrees] {} of {} trunk pieces for {}: its logs stay posts", pieces.size(), t.trunk.size(), t.name);
                continue;
            }
            for (BlockState state : t.log.get().getStateDefinition().getPossibleStates())
                if (state.getValue(FruitTreeLogBlock.ROOT) == FruitTreeLogBlock.Root.NONE && state.getValue(FruitTreeLogBlock.AXIS) == Direction.Axis.Y)
                    models.computeIfPresent(state, (s, model) -> new TreeTrunkModel(model, List.copyOf(pieces), t.leaves.get()));
        }
    }

    /** How a crown's faces are drawn, from the model that names its picture; null if there is none. */
    static BakedQuad.@org.jspecify.annotations.Nullable MaterialInfo leaf(@org.jspecify.annotations.Nullable BlockStateModelPart crown) {
        if (crown == null || crown.getQuads(null).isEmpty()) return null;
        // lit by each block's own light, not by its neighbours' shadows, or every block's edge would show on the crown
        BakedQuad.MaterialInfo m = crown.getQuads(null).getFirst().materialInfo();
        return new BakedQuad.MaterialInfo(m.sprite(), m.layer(), m.itemRenderType(), m.itemGlintRenderType(), m.itemGlintSpecialRenderType(),
                m.tintIndex(), m.shadeDirectionOverride(), m.lightEmission(), false);
    }

    /**
     * A block was put down or taken away (client): when it is a fruit tree's log or leaf, the chunk sections whose leaves can
     * see it are drawn again. The game itself only does so for the sections right next to the block.
     */
    public static void onBlockChanged(BlockPos pos, BlockState was, BlockState now, SectionDirty sections) {
        if (CrownCells.kind(was) == CrownCells.kind(now) && was.getBlock() == now.getBlock() || !shapes(was) && !shapes(now)) return;
        redraw(pos, sections);
    }

    static void redraw(BlockPos pos, SectionDirty sections) {
        int r = LeafShape.REACH;
        for (int x = SectionPos.blockToSectionCoord(pos.getX() - r); x <= SectionPos.blockToSectionCoord(pos.getX() + r); x++)
            for (int y = SectionPos.blockToSectionCoord(pos.getY() - r); y <= SectionPos.blockToSectionCoord(pos.getY() + r); y++)
                for (int z = SectionPos.blockToSectionCoord(pos.getZ() - r); z <= SectionPos.blockToSectionCoord(pos.getZ() + r); z++) sections.set(x, y, z);
    }

    private static boolean shapes(BlockState state) {
        return state.getBlock() instanceof FruitTreeLogBlock || state.getBlock() instanceof FruitingLeavesBlock leaves && !leaves.isBush();
    }

    @FunctionalInterface
    public interface SectionDirty {
        void set(int x, int y, int z);
    }
}
