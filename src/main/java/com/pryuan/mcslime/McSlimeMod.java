package com.pryuan.mcslime;

import com.mojang.logging.LogUtils;
import com.pryuan.mcslime.event.McSlimeEvents;
import com.pryuan.mcslime.gametest.McSlimeGameTests;
import com.pryuan.mcslime.network.McSlimeNetwork;
import com.pryuan.mcslime.registry.McSlimeAttachments;
import com.pryuan.mcslime.registry.McSlimeBlockEntities;
import com.pryuan.mcslime.registry.McSlimeBlocks;
import com.pryuan.mcslime.registry.McSlimeCreativeTabs;
import com.pryuan.mcslime.registry.McSlimeEntities;
import com.pryuan.mcslime.registry.McSlimeItems;
import com.pryuan.mcslime.registry.McSlimeSounds;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(McSlimeMod.MODID)
public class McSlimeMod {
    public static final String MODID = "mcslime";
    public static final Logger LOGGER = LogUtils.getLogger();

    public McSlimeMod(IEventBus modEventBus, ModContainer modContainer) {
        LOGGER.info("Initializing Slime Rancher in Minecraft ({})", MODID);

        // Register DeferredRegisters
        McSlimeBlocks.BLOCKS.register(modEventBus);
        McSlimeBlockEntities.BLOCK_ENTITIES.register(modEventBus);
        McSlimeItems.ITEMS.register(modEventBus);
        McSlimeEntities.ENTITIES.register(modEventBus);
        com.pryuan.mcslime.registry.McSlimeParticles.PARTICLE_TYPES.register(modEventBus);
        McSlimeSounds.SOUND_EVENTS.register(modEventBus);
        McSlimeAttachments.ATTACHMENTS.register(modEventBus);
        McSlimeCreativeTabs.TABS.register(modEventBus);
        McSlimeGameTests.TEST_FUNCTIONS.register(modEventBus);
        com.pryuan.mcslime.world.McSlimeWorldgen.FEATURE_TYPES.register(modEventBus);
        com.pryuan.mcslime.world.GroundFitProcessor.PROCESSORS.register(modEventBus);

        // Mod-bus listeners
        modEventBus.addListener(this::onCommonSetup);
        modEventBus.addListener(McSlimeEntities::registerAttributes);
        modEventBus.addListener(McSlimeEntities::registerSpawnPlacements);
        modEventBus.addListener(McSlimeNetwork::registerPayloads);
        modEventBus.addListener(McSlimeGameTests::registerGameTests);
        // Silo talks to hoppers and pipes through the NeoForge item capability
        modEventBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) -> e.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, com.pryuan.mcslime.registry.McSlimeBlockEntities.SILO.get(),
                (be, side) -> be.handler()));

        // Game-bus listeners
        NeoForge.EVENT_BUS.register(new McSlimeEvents());

        // Synced Config (Cozy mode Tarr toggle, Radiant bag multiplier, market volatility — synced server -> client)
        modContainer.registerConfig(ModConfig.Type.SYNCED, McSlimeConfig.SPEC);
    }

    private void onCommonSetup(net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            terrablender.api.Regions.register(new com.pryuan.mcslime.world.RainbowIslandRegion(
                    id("overworld_region"),
                    com.pryuan.mcslime.world.RainbowIslandRegion.DEFAULT_WEIGHT));
            terrablender.api.MaterialRuleManager.addRules(
                    terrablender.api.MaterialRuleManager.RuleCategory.OVERWORLD,
                    MODID,
                    com.pryuan.mcslime.world.RainbowIslandSurfaceRules::makeRules);
        });
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
