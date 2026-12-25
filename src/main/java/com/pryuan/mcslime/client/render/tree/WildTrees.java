package com.pryuan.mcslime.client.render.tree;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.block.CypressLeavesBlock;
import com.pryuan.mcslime.block.OutdoorTreeBlock;
import com.pryuan.mcslime.block.TreeLeavesBlock;
import com.pryuan.mcslime.dimension.LabyrinthDimension;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.jspecify.annotations.Nullable;

/**
 * The trees of the four zones (all but the palms), whose leaves take their shape from the trunk and the leaves round them. The Grey
 * Labyrinth's buildings use the same leaf blocks as bushes and hangings: in that dimension they keep their old look, all but the leaves
 * that are marked as a tree's ({@link TreeLeavesBlock#CROWN}).
 */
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
            leaves("aurora_pine_leaves", McSlimeBlocks.AURORA_PINE_LEAVES),
            leaves("labyrinth_cobalt_leaves", McSlimeBlocks.LABYRINTH_COBALT_LEAVES),
            leaves("dream_canopy", McSlimeBlocks.DREAM_CANOPY));

    /** The logs these trees are cut into, for a tree built by hand. */
    private static final List<Supplier<? extends Block>> LOGS = List.of(McSlimeBlocks.SS_MANGROVE_WOOD, McSlimeBlocks.SS_PUFFBALL_LOG, McSlimeBlocks.RF_CYPRESS_LOG,
            McSlimeBlocks.RF_BONSAI_LOG, McSlimeBlocks.EV_AMBER_LOG, McSlimeBlocks.EV_CHARWOOD_LOG, McSlimeBlocks.CRIMSON_SPRUCE_LOG, McSlimeBlocks.REDWOOD_LOG,
            McSlimeBlocks.AURORA_PINE_LOG);

    /** The colours of the labyrinth's trees, {@link LeafShape#TONES} crown pictures in one. */
    private static final StandaloneModelKey<BlockStateModelPart> TONES = new StandaloneModelKey<>(() -> McSlimeMod.MODID + ":labyrinth_tree_crown");

    /** What {@link LeafShape.Cells} says of each state of these leaves and logs. Read from many threads, never changed once made. */
    private static volatile Map<BlockState, Integer> kinds;

    private static Leaves leaves(String name, Supplier<? extends Block> block) {
        return new Leaves(name, block, new StandaloneModelKey<>(() -> McSlimeMod.MODID + ":" + name + "_crown"));
    }

    private static Map<BlockState, Integer> kinds() {
        Map<BlockState, Integer> known = kinds;
        if (known != null) return known;
        Map<BlockState, Integer> made = new IdentityHashMap<>();
        for (Supplier<? extends Block> log : LOGS) for (BlockState state : log.get().getStateDefinition().getPossibleStates()) made.put(state, LeafShape.Cells.LOG);
        for (Leaves l : LEAVES) for (BlockState state : l.block.get().getStateDefinition().getPossibleStates())
            made.put(state, LeafShape.Cells.LEAF | (flame(state) ? LeafShape.Cells.FLAME : 0) | tone(state) << LeafShape.Cells.TONE);
        return kinds = made;
    }

    /** A flame's long leaves are in the picture of the eight colours and in the labyrinth's own two; other leaves are drawn round. */
    private static boolean flame(BlockState leaves) {
        return leaves.getValue(TreeLeavesBlock.CROWN) == TreeLeavesBlock.Crown.FLAME
                && (tone(leaves) > 0 || leaves.is(McSlimeBlocks.LABYRINTH_COBALT_LEAVES.get()) || leaves.is(McSlimeBlocks.DREAM_CANOPY.get()));
    }

    private static int tone(BlockState leaves) {
        if (leaves.is(McSlimeBlocks.DREAM_CANOPY.get())) return leaves.getValue(TreeLeavesBlock.CROWN) == TreeLeavesBlock.Crown.ROUND ? LeafShape.Cells.PALE : 0;
        return leaves.hasProperty(CypressLeavesBlock.TONE) ? leaves.getValue(CypressLeavesBlock.TONE) : 0;
    }

    public static void register(IEventBus modEventBus) {
        modEventBus.addListener(WildTrees::onRegisterStandalone);
        modEventBus.addListener(EventPriority.HIGH, WildTrees::onModifyBakingResult);
    }

    /** Whether leaves that are not marked as a labyrinth tree's are shaped in {@code dimension}. */
    static boolean shaped(@Nullable ResourceKey<Level> dimension) {
        return dimension != LabyrinthDimension.LEVEL;
    }

    /** The leaves of a labyrinth tree: shaped wherever they are. */
    static boolean crowned(BlockState leaves) {
        return leaves.getValue(TreeLeavesBlock.CROWN) != TreeLeavesBlock.Crown.NONE;
    }

    private static boolean shapedHere() {
        Level level = Minecraft.getInstance().level;
        return level == null || shaped(level.dimension());
    }

    /**
     * The dense leaf blocks hide the sides of the blocks beside them, which the cubes covered and the shaped leaves do not
     * ({@code Block.shouldRenderFace}). Asked for every hidden face of every block, so the cheap questions come first.
     */
    public static boolean showsWhatIsBehind(BlockState leaves) {
        return leaves.getBlock() instanceof TreeLeavesBlock && kinds().containsKey(leaves) && (crowned(leaves) || shapedHere());
    }

    static int kind(BlockState state) {
        if (state.isAir()) return LeafShape.Cells.OPEN;
        Integer own = kinds().get(state);
        if (own != null) return own;
        if (state.getBlock() instanceof OutdoorTreeBlock) return LeafShape.Cells.LOG;
        return state.isSolidRender() ? LeafShape.Cells.SOLID : LeafShape.Cells.OPEN;
    }

    private static void onRegisterStandalone(ModelEvent.RegisterStandalone event) {
        for (Leaves l : LEAVES) event.register(l.crown, SimpleUnbakedStandaloneModel.simpleModelWrapper(McSlimeMod.id("block/" + l.name + "_crown")));
        event.register(TONES, SimpleUnbakedStandaloneModel.simpleModelWrapper(McSlimeMod.id("block/labyrinth_tree_crown")));
    }

    private static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        CrownCells.clear();
        Map<BlockState, BlockStateModel> models = event.getBakingResult().blockStateModels();
        BakedQuad.MaterialInfo tones = FruitTrees.leaf(event.getBakingResult().standaloneModels().get(TONES));
        if (tones == null) McSlimeMod.LOGGER.error("[WildTrees] no crown picture for the labyrinth's trees: they stay cubes");
        for (Leaves l : LEAVES) {
            BakedQuad.MaterialInfo leaf = FruitTrees.leaf(event.getBakingResult().standaloneModels().get(l.crown));
            if (leaf == null) {
                McSlimeMod.LOGGER.error("[WildTrees] no crown picture for {}: it stays a cube", l.name);
                continue;
            }
            for (BlockState state : l.block.get().getStateDefinition().getPossibleStates()) {
                BakedQuad.MaterialInfo own = tone(state) > 0 && tone(state) <= LeafShape.TONES ? tones : leaf;
                if (own != null) models.computeIfPresent(state, (s, model) -> new WildLeavesModel(model, own, s.canOcclude(), s.is(McSlimeBlocks.DREAM_CANOPY.get()), crowned(s) ? () -> true : WildTrees::shapedHere));
            }
        }
    }

    /** As {@link FruitTrees#onBlockChanged}, for these trees: a log or leaf put down or taken away. */
    public static void onBlockChanged(BlockPos pos, BlockState was, BlockState now, FruitTrees.SectionDirty sections) {
        if ((was.getBlock() != now.getBlock() || kind(was) != kind(now)) && (shapes(was) || shapes(now))) FruitTrees.redraw(pos, sections);
    }

    private static boolean shapes(BlockState state) {
        return state.getBlock() instanceof OutdoorTreeBlock || kinds().containsKey(state);
    }
}
