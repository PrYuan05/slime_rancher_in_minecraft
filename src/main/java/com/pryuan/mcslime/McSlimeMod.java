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
        com.pryuan.mcslime.registry.McSlimeFluids.FLUID_TYPES.register(modEventBus);
        com.pryuan.mcslime.registry.McSlimeFluids.FLUIDS.register(modEventBus);
        com.pryuan.mcslime.registry.McSlimeDataComponents.DATA_COMPONENTS.register(modEventBus);
        com.pryuan.mcslime.registry.McSlimeStructures.STRUCTURE_PLACEMENTS.register(modEventBus);
        com.pryuan.mcslime.registry.McSlimeStructures.BIOME_SOURCES.register(modEventBus);
        com.pryuan.mcslime.registry.McSlimeStructures.CHUNK_GENERATORS.register(modEventBus);
        com.pryuan.mcslime.block.StoryPortalBlock.LABYRINTH_TELEPORT_HOOK =
                com.pryuan.mcslime.dimension.LabyrinthDimension::teleportToLabyrinth;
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
        com.pryuan.mcslime.world.FixedFacingProcessor.FIXED_FACING.getId();   // load the Flutter rift's fixed-facing processor before the register binds
        com.pryuan.mcslime.world.GordoFacingProcessor.GORDO_FACING.getId();   // load the Gordo facing processor (kit-carved Gordo caves) before the register binds
        com.pryuan.mcslime.world.GroundFitProcessor.PROCESSORS.register(modEventBus);

        // Mod-bus listeners
        modEventBus.addListener(this::onCommonSetup);
        modEventBus.addListener(McSlimeEntities::registerAttributes);
        modEventBus.addListener(McSlimeEntities::registerSpawnPlacements);
        modEventBus.addListener(McSlimeNetwork::registerPayloads);
        modEventBus.addListener(McSlimeGameTests::registerGameTests);
        // Silo talks to hoppers and pipes through the NeoForge item capability (both halves of the 2-block silo)
        modEventBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) -> e.registerBlock(
                net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, (level, pos, state, be, side) -> {
                    var silo = com.pryuan.mcslime.block.SiloBlock.entityAt(level, pos);
                    return silo == null ? null : silo.handler();
                }, com.pryuan.mcslime.registry.McSlimeBlocks.SILO.get()));

        // Game-bus listeners
        NeoForge.EVENT_BUS.register(new McSlimeEvents());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerAboutToStartEvent e) ->
                com.pryuan.mcslime.world.archipelago.ArchipelagoBiomeCache.bind(e.getServer().registryAccess()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> {
            com.pryuan.mcslime.world.archipelago.ArchipelagoBiomeCache.clear();
            com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.clear();
            com.pryuan.mcslime.world.archipelago.RegionMapBaker.clear();
        });
        // the region map's base: bake it in the background as soon as the world is up (the terrain is bound by then)
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent e) ->
                com.pryuan.mcslime.world.archipelago.RegionMapBaker.start(e.getServer().overworld().getSeed()));
        // SR2 zone terrain fields are seeded per world: bind them before the overworld generates chunks
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.LevelEvent.Load e) -> {
            if (e.getLevel() instanceof net.minecraft.server.level.ServerLevel level
                    && level.dimension() == net.minecraft.world.level.Level.OVERWORLD) {
                com.pryuan.mcslime.world.archipelago.ArchipelagoTerrain.bind(level.getSeed());
            }
        });
        // New worlds start at the Conservatory hub, not where vanilla's climate spawn finder lands
        NeoForge.EVENT_BUS.addListener(McSlimeMod::onCreateWorldSpawn);
        NeoForge.EVENT_BUS.addListener(McSlimeMod::logArchipelagoCheck);
        NeoForge.EVENT_BUS.addListener(com.pryuan.mcslime.world.archipelago.SpawnPlateau::onServerStarted);

        // Synced Config (Cozy mode Tarr toggle, Radiant bag multiplier, market volatility — synced server -> client)
        modContainer.registerConfig(ModConfig.Type.SYNCED, McSlimeConfig.SPEC);
    }

    private void onCommonSetup(net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            com.pryuan.mcslime.world.archipelago.ArchipelagoHeightShaper.setSeaFluid(
                    () -> McSlimeBlocks.SLIME_SEA.get().defaultBlockState());
            // The TerraBlender region is no longer registered: inside the 2,400-block archipelago the biome
            // layout is fixed (ArchipelagoTopology), and outside it the world stays vanilla. Registering the
            // region scattered stray Rainbow Island biomes across the vanilla overworld beyond the archipelago.
            terrablender.api.MaterialRuleManager.addRules(
                    terrablender.api.MaterialRuleManager.RuleCategory.OVERWORLD,
                    MODID,
                    com.pryuan.mcslime.world.RainbowIslandSurfaceRules::makeRules);
        });
    }

    /**
     * Story spawn from the implementation plan: the Conservatory hub at chunk (0, 0), player on the y=72
     * plateau facing north toward it. The plan says (0, 72, 18), but the hub template is 24x24 and jigsaw
     * rotates it, so it can cover z -23..23 around the origin; z=18 would land inside its wall. Spawn is
     * at (0, 73, 30): just south of the hub for every rotation, still on the flat plateau. Vanilla's spawn finder
     * searches climate noise for land and knows nothing about the archipelago, so it is cancelled here.
     * Respawn radius 0 keeps new players on that spot instead of scattering them into the hub building.
     */
    private static void onCreateWorldSpawn(net.neoforged.neoforge.event.level.LevelEvent.CreateSpawnPosition event) {
        if (!(event.getLevel() instanceof net.minecraft.server.level.ServerLevel level)
                || level.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            return;
        }
        // route A: the Conservatory is gone, players start in the middle of the empty 48 x 48 spawn plateau
        net.minecraft.core.BlockPos spawn = new net.minecraft.core.BlockPos(0,
                com.pryuan.mcslime.world.archipelago.ArchipelagoTopology.CONSERVATORY_PLATEAU_Y + 1, 0);
        event.getSettings().setSpawn(net.minecraft.world.level.storage.LevelData.RespawnData.of(
                net.minecraft.world.level.Level.OVERWORLD, spawn, 180.0F, 0.0F));
        level.getGameRules().set(net.minecraft.world.level.gamerules.GameRules.RESPAWN_RADIUS, 0, level.getServer());
        event.setCanceled(true);
    }

    /** Startup self-check: logs the biome actually generated at the spawn and at each region's story anchor. */
    private static void logArchipelagoCheck(net.neoforged.neoforge.event.server.ServerStartedEvent event) {
        net.minecraft.server.level.ServerLevel overworld = event.getServer().overworld();
        int[][] probes = {{0, 18}, {-224, -192}, {-736, -384}, {-1312, -832}, {928, 864}, {1536, 1568}, {0, -1728}, {500, 0}};
        String[] names = {"spawn", "rf_pink_geyser_ledge", "ev_rock_cavern", "ev_batty_lava_cave", "ss_gordo_caves",
                "ss_labyrinth_rift", "pb_saber_return", "slime_sea"};
        for (int i = 0; i < probes.length; i++) {
            net.minecraft.core.BlockPos p = new net.minecraft.core.BlockPos(probes[i][0], 72, probes[i][1]);
            String resolved = overworld.getChunkSource().getGenerator().getBiomeSource()
                    .createUncachedResolver(overworld.getChunkSource().randomState())
                    .getNoiseBiome(p.getX() >> 2, 18, p.getZ() >> 2)
                    .unwrapKey().map(k -> k.identifier().toString()).orElse("?");
            String stored = i == 0 ? overworld.getBiome(p).unwrapKey().map(k -> k.identifier().toString()).orElse("?") : "-";
            LOGGER.info("[Archipelago] {} ({}, {}): resolver={} generatedChunk={}", names[i], p.getX(), p.getZ(), resolved, stored);
        }
        LOGGER.info("[Archipelago] spawn = {}", overworld.getRespawnData());
        // Conservatory hub sanity: structure starts in chunk (0,0), plateau top blocks, hub footprint contents
        var hubChunk = overworld.getChunk(0, 0);
        LOGGER.info("[Archipelago] chunk(0,0) structure starts: {}", hubChunk.getAllStarts().keySet().stream()
                .map(st -> overworld.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getKey(st))
                .toList());
        for (int[] c : new int[][]{{0, 30}, {8, 8}, {20, 20}, {30, -30}, {40, 0}}) {
            int top = overworld.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, c[0], c[1]) - 1;
            LOGGER.info("[Archipelago] top block at ({}, {}) y={} -> {}", c[0], c[1], top,
                    overworld.getBlockState(new net.minecraft.core.BlockPos(c[0], top, c[1])));
        }
        java.util.Map<String, Integer> hub = new java.util.TreeMap<>();
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) for (int y = 68; y < 86; y++) {
            var st = overworld.getBlockState(new net.minecraft.core.BlockPos(x, y, z));
            if (!st.isAir()) hub.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(st.getBlock()).toString(), 1, Integer::sum);
        }
        LOGGER.info("[Archipelago] hub area (0..23, 68..85, 0..23) blocks: {}", hub);
        // Landmark census: generate 7x7 chunks around a point per biome and count each landmark's signature blocks
        if (java.nio.file.Files.exists(java.nio.file.Path.of("mcslime_census.flag"))) {   // opt-in: create run/mcslime_census.flag
            int[][] areas = {{160, 160}, {-736, -384}, {-1312, -832}, {928, 864}, {0, -1728}};
            String[] areaNames = {"rainbow", "ember_basin", "ember_volcano", "starlight", "powderfall"};
            net.minecraft.world.level.block.Block[] marks = {
                    net.minecraft.world.level.block.Blocks.SMOOTH_QUARTZ, net.minecraft.world.level.block.Blocks.AMETHYST_BLOCK,
                    com.pryuan.mcslime.registry.McSlimeBlocks.STARLIGHT_PINK_LEAVES.get(), com.pryuan.mcslime.registry.McSlimeBlocks.STARLIGHT_BLUE_LEAVES.get(),
                    com.pryuan.mcslime.registry.McSlimeBlocks.EMBER_CYPRESS_LEAVES.get(), net.minecraft.world.level.block.Blocks.SMOOTH_SANDSTONE,
                    net.minecraft.world.level.block.Blocks.BLUE_ICE, com.pryuan.mcslime.registry.McSlimeBlocks.FROZEN_STONE.get(),
                    net.minecraft.world.level.block.Blocks.OAK_LOG, net.minecraft.world.level.block.Blocks.BIRCH_LOG,
                    com.pryuan.mcslime.registry.McSlimeBlocks.RAINBOW_GRASS_BLOCK.get(), net.minecraft.world.level.block.Blocks.GRASS_BLOCK,
                    com.pryuan.mcslime.registry.McSlimeBlocks.STARLIGHT_PINK_GRASS.get(), com.pryuan.mcslime.registry.McSlimeBlocks.STARLIGHT_BLUE_GRASS.get(),
                    com.pryuan.mcslime.registry.McSlimeBlocks.EMBER_GRASS.get()};
            for (int a = 0; a < areas.length; a++) {
                java.util.Map<String, Integer> counts = new java.util.LinkedHashMap<>();
                int ccx = areas[a][0] >> 4, ccz = areas[a][1] >> 4;
                for (int cx = ccx - 3; cx <= ccx + 3; cx++) for (int cz = ccz - 3; cz <= ccz + 3; cz++) {
                    var chunk = overworld.getChunk(cx, cz);
                    for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                        int top = chunk.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z);
                        for (int y = top - 30; y <= top; y++) {
                            var b = chunk.getBlockState(new net.minecraft.core.BlockPos(cx * 16 + x, y, cz * 16 + z)).getBlock();
                            for (var m : marks) if (b == m) counts.merge(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(m).getPath(), 1, Integer::sum);
                        }
                    }
                }
                LOGGER.info("[Archipelago] census {} around ({}, {}): {}", areaNames[a], areas[a][0], areas[a][1], counts);
            }
            LOGGER.info("[Archipelago] census landmark diagnostics: {}", new java.util.TreeMap<>(com.pryuan.mcslime.world.McSlimeWorldgen.DIAG));
            LOGGER.info("[Archipelago] census done");
        }
        var tpl = event.getServer().getStructureTemplateManager().get(id("story/conservatory_hub"));
        LOGGER.info("[Archipelago] hub template loaded={} size={}", tpl.isPresent(), tpl.map(t -> t.getSize().toString()).orElse("-"));
        for (var start : hubChunk.getAllStarts().values()) {
            LOGGER.info("[Archipelago] hub start box={} pieces={}", start.getBoundingBox(), start.getPieces().size());
            var box = start.getBoundingBox();
            int cx = (box.minX() + box.maxX()) / 2, cz = (box.minZ() + box.maxZ()) / 2;
            StringBuilder col = new StringBuilder();
            for (int y = box.minY() - 1; y <= box.maxY(); y++) {
                col.append(y).append('=').append(net.minecraft.core.registries.BuiltInRegistries.BLOCK
                        .getKey(overworld.getBlockState(new net.minecraft.core.BlockPos(cx, y, cz)).getBlock()).getPath()).append(' ');
            }
            LOGGER.info("[Archipelago] hub centre column ({}, {}): {}", cx, cz, col);
        }
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }
}
