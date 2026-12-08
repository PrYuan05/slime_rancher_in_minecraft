package com.pryuan.mcslime.datagen;

import com.pryuan.mcslime.McSlimeMod;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;

import java.util.Set;

/**
 * Entry point for MC 26.3 NeoForge DataGen ({@code ./gradlew runData}).
 * Outputs to {@code src/generated/resources/}. All new M1+ content should register providers here.
 */
@EventBusSubscriber(modid = McSlimeMod.MODID)
public final class McSlimeDataGenerators {
    private McSlimeDataGenerators() {}

    @SubscribeEvent
    public static void onGatherData(GatherDataEvent.Client event) {
        PackOutput output = event.getGenerator().getPackOutput();

        RegistrySetBuilder reloadableBuilder = new RegistrySetBuilder()
                .add(Registries.LOOT_TABLE, ctx -> {
                    McSlimeTreasurePodLoot.bootstrap(ctx);
                    McSlimeGadgetData.bootstrapLoot(ctx);
                    McSlimeM3Data.bootstrapLoot(ctx);
                });

        event.addProvider(DatapackBuiltinEntriesProvider.forReloadableLayer(
                output,
                "McSlime Reloadable Data",
                event.getWorldLookupProvider(),
                event.getReloadableLookupProvider(),
                reloadableBuilder,
                Set.of(McSlimeMod.MODID)));

        event.addProvider(new McSlimeGadgetData.ModelAssetsProvider(output));
        event.addProvider(new McSlimeM3Data.AssetsProvider(output));
        event.addProvider(new McSlimeM4Data.ResourceAssetsProvider(output));
        event.addProvider(new McSlimeM4Data.AdvancementProvider(output));
        event.addProvider(new StoryStructureBuilder(output));
    }
}
