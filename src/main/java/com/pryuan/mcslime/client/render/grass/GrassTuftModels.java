package com.pryuan.mcslime.client.render.grass;

import com.pryuan.mcslime.McSlimeMod;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DynamicBlockStateModel;

/**
 * Rainbow short and tall grass, and the other islands' grass tufts, become tufts of GPU grass blades ({@link GrassBladeRenderer}). While the blades are on,
 * these wrappers leave the plants' crossed sprites out of the chunk mesh; with the blades off (config or
 * {@code MCSLIME_GRASS_BLADES=0}) they draw the original sprites, so the plants never go missing. Toggling rebuilds
 * the chunk meshes ({@link GrassBladeRenderer}).
 *
 * <p>The block state JSONs and sprites are untouched; the original models stay the fallback.
 */
public final class GrassTuftModels {
    private GrassTuftModels() {}

    public static void onModifyBakingResult(ModelEvent.ModifyBakingResult event) {
        Map<BlockState, BlockStateModel> models = event.getBakingResult().blockStateModels();
        int wrapped = 0;
        java.util.List<Block> plants = new java.util.ArrayList<>(List.of(McSlimeBlocks.RAINBOW_SHORT_GRASS.get(), McSlimeBlocks.RAINBOW_TALL_GRASS.get()));
        plants.addAll(List.of(GrassBladeRenderer.isleTuftBlocks()));   // Ember Valley / Starlight tufts too
        plants.addAll(List.of(GrassBladeRenderer.labyrinthTuftBlocks()));   // the Dream Land's petal tufts
        plants.addAll(List.of(GrassBladeRenderer.vanillaShortPlants()));   // vanilla grass and ferns (Labyrinth, Powderfall)
        plants.addAll(List.of(GrassBladeRenderer.vanillaTallPlants()));
        plants.addAll(List.of(GrassBladeRenderer.flowerBlocks()));   // GPU flower patches
        for (Block block : plants) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                BlockStateModel original = models.get(state);
                if (original == null || original instanceof HiddenWhileTufted) continue;
                models.put(state, new HiddenWhileTufted(original));
                wrapped++;
            }
        }
        McSlimeMod.LOGGER.debug("[GrassBlades] tuft fallback wrappers on {} plant states", wrapped);
    }

    /** The plant's own model when the blades are off; nothing (the GPU tuft stands there) when they are on. */
    private record HiddenWhileTufted(BlockStateModel original) implements DynamicBlockStateModel {
        @Override
        public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
            if (GrassBladeRenderer.tuftsActive()) return;
            original.collectParts(level, pos, state, random, parts);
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
}
