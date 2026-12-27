package com.pryuan.mcslime.client.model;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.SingleVariant;
import net.minecraft.client.renderer.block.dispatch.Variant;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.neoforged.neoforge.client.model.block.CustomBlockModelDefinition;

/**
 * A block with one model file for each value of its whole-number property. The game's own {@code "variants"} list holds every entry against
 * every other entry and then against every state of the block, so sixteen thousand of them kept one thread busy for 13 seconds of each start
 * (measured 2026-12-27) while everything else had finished.
 *
 * <p>Blockstate JSON: {@code {"neoforge:definition_type": "mcslime:numbered", "property": "part", "models": "mcslime:block/lining/p"}}.
 * The state where the property is n is drawn as the model {@code mcslime:block/lining/p<n>}, just as {@code "part=n": {"model": ...}} is.
 */
public record NumberedModelsDefinition(String property, Identifier models) implements CustomBlockModelDefinition {
    public static final MapCodec<NumberedModelsDefinition> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("property").forGetter(NumberedModelsDefinition::property),
            Identifier.CODEC.fieldOf("models").forGetter(NumberedModelsDefinition::models))
            .apply(i, NumberedModelsDefinition::new));

    @Override
    public Map<BlockState, BlockStateModel.UnbakedRoot> instantiate(StateDefinition<Block, BlockState> states, Supplier<String> source) {
        if (!(states.getProperty(property) instanceof IntegerProperty number)) {
            throw new IllegalArgumentException("no whole-number property " + property + " for " + source.get());
        }
        Map<BlockState, BlockStateModel.UnbakedRoot> out = new IdentityHashMap<>();
        for (BlockState state : states.getPossibleStates()) {
            out.put(state, new SingleVariant.Unbaked(new Variant(models.withSuffix("" + state.getValue(number)))).asRoot());
        }
        return out;
    }

    @Override
    public MapCodec<? extends CustomBlockModelDefinition> codec() {
        return MAP_CODEC;
    }
}
