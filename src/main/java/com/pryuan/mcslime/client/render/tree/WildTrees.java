package com.pryuan.mcslime.client.render.tree;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.OutdoorTreeBlock;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/** The trees of the four zones (all but the palms), whose leaves take their shape from the trunk and the leaves round them. */
public final class WildTrees {
    private WildTrees() {}

    private record Leaves(String name, Supplier<? extends Block> block, StandaloneModelKey<BlockStateModelPart> crown) {}

    private static final List<Leaves> LEAVES = List.of(
            leaves("starlight_pink_leaves", McSlimeBlocks.STARLIGHT_PINK_LEAVES),
            leaves("starlight_blue_leaves", McSlimeBlocks.STARLIGHT_BLUE_LEAVES),
            leaves("starlight_violet_leaves", McSlimeBlocks.STARLIGHT_VIOLET_LEAVES),
            leaves("rf_cypress_leaves", McSlimeBlocks.RF_CYPRESS_LEAVES),
            leaves("rf_bonsai_leaves", McSlimeBlocks.RF_BONSAI_LEAVES),
            leaves("ember_cypress_leaves", McSlimeBlocks.EMBER_CYPRESS_LEAVES),
            leaves("ember_red_shrub", McSlimeBlocks.EMBER_RED_SHRUB),
            leaves("crimson_spruce_leaves", McSlimeBlocks.CRIMSON_SPRUCE_LEAVES),
            leaves("pb_spire_leaves", McSlimeBlocks.PB_SPIRE_LEAVES),
            leaves("pb_frost_shrub", McSlimeBlocks.PB_FROST_SHRUB),
            leaves("aurora_pine_leaves", McSlimeBlocks.AURORA_PINE_LEAVES));

    /** The logs these trees are cut into, for a tree built by hand. */
    private static final List<Supplier<? extends Block>> LOGS = List.of(McSlimeBlocks.SS_MANGROVE_WOOD, McSlimeBlocks.SS_PUFFBALL_LOG, McSlimeBlocks.RF_CYPRESS_LOG,
            McSlimeBlocks.RF_BONSAI_LOG, McSlimeBlocks.EV_AMBER_LOG, McSlimeBlocks.EV_CHARWOOD_LOG, McSlimeBlocks.CRIMSON_SPRUCE_LOG, McSlimeBlocks.REDWOOD_LOG,
            McSlimeBlocks.AURORA_PINE_LOG);

    /** Read from many threads, never changed once made. */
    private static volatile Map<Block, Integer> kinds;

    private static Leaves leaves(String name, Supplier<? extends Block> block) {
        return new Leaves(name, block, new StandaloneModelKey<>(() -> McSlimeMod.MODID + ":" + name + "_crown"));
    }

    private static Map<Block, Integer> kinds() {
        Map<Block, Integer> known = kinds;
        if (known != null) return known;
        Map<Block, Integer> made = new IdentityHashMap<>();
        for (Supplier<? extends Block> log : LOGS) made.put(log.get(), LeafShape.Cells.LOG);
        for (Leaves l : LEAVES) made.put(l.block.get(), LeafShape.Cells.LEAF);
        return kinds = made;
    }

    static int kind(BlockState state) {
        if (state.isAir()) return LeafShape.Cells.OPEN;
        Integer own = kinds().get(state.getBlock());
        if (own != null) return own;
        if (state.getBlock() instanceof OutdoorTreeBlock) return LeafShape.Cells.LOG;
        return state.isSolidRender() ? LeafShape.Cells.SOLID : LeafShape.Cells.OPEN;
    }

    public static void onRegisterStandalone(ModelEvent.RegisterStandalone event) {
        for (Leaves l : LEAVES) event.register(l.crown, SimpleUnbakedStandaloneModel.simpleModelWrapper(McSlimeMod.id("block/" + l.name + "_crown")));
    }

    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        CrownCells.clear();
        Map<BlockState, BlockStateModel> models = event.getBakingResult().blockStateModels();
        for (Leaves l : LEAVES) {
            BakedQuad.MaterialInfo leaf = FruitTrees.leaf(event.getBakingResult().standaloneModels().get(l.crown));
            if (leaf == null) {
                McSlimeMod.LOGGER.error("[WildTrees] no crown picture for {}: it stays a cube", l.name);
                continue;
            }
            for (BlockState state : l.block.get().getStateDefinition().getPossibleStates()) models.computeIfPresent(state, (s, model) -> new WildLeavesModel(model, leaf));
        }
    }

    /** As {@link FruitTrees#onBlockChanged}, for these trees: a log or leaf put down or taken away. */
    public static void onBlockChanged(BlockPos pos, BlockState was, BlockState now, FruitTrees.SectionDirty sections) {
        if (was.getBlock() != now.getBlock() && (shapes(was) || shapes(now))) FruitTrees.redraw(pos, sections);
    }

    private static boolean shapes(BlockState state) {
        return state.getBlock() instanceof OutdoorTreeBlock || kinds().containsKey(state.getBlock());
    }
}
