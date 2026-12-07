package com.pryuan.mcslime;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.block.RefineryLinkBlock;
import com.pryuan.mcslime.datagen.McSlimeM3Data;
import com.pryuan.mcslime.slimepedia.SlimepediaEntryCatalog;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Milestone 3 unit tests: verifies vanilla world_preset/normal.json override removal,
 * Rainbow Island dimension & all 5 biomes, all 21 SR2 resources, DataGen assets, and Slimepedia entries.
 */
class M3WorldgenAndResourcesTest {
    private static final Path PROJECT_ROOT = findProjectRoot();

    private static Path findProjectRoot() {
        Path cur = Path.of("").toAbsolutePath();
        while (cur != null) {
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
            cur = cur.getParent();
        }
        return Path.of("").toAbsolutePath();
    }

    @Test
    void vanillaNormalWorldPresetOverrideIsRemoved() {
        Path normalPreset = PROJECT_ROOT.resolve("src/main/resources/data/minecraft/worldgen/world_preset/normal.json");
        assertFalse(Files.exists(normalPreset),
                "Vanilla minecraft:normal world_preset override must not exist (breaks biome mod compatibility)");
    }

    @Test
    void rainbowIslandUsesTerraBlenderOverworldWithAllFiveBiomesAndValidFeatures() throws IOException {
        Path mainRes = PROJECT_ROOT.resolve("src/main/resources");
        assertFalse(Files.exists(mainRes.resolve("data/mcslime/dimension/rainbow_island.json")),
                "Obsolete independent dimension JSON should be removed in favor of TerraBlender OverworldRegion");
        assertEquals(5, com.pryuan.mcslime.world.RainbowIslandBiomes.ALL.size());
        var region = new com.pryuan.mcslime.world.RainbowIslandRegion(
                McSlimeMod.id("overworld_region"), com.pryuan.mcslime.world.RainbowIslandRegion.DEFAULT_WEIGHT);
        assertEquals(4, region.getWeight());

        String[] biomes = {"rainbow_fields", "starlight_strand", "ember_valley", "powderfall_bluffs", "grey_labyrinth"};
        for (String b : biomes) {
            Path bf = mainRes.resolve("data/mcslime/worldgen/biome/" + b + ".json");
            assertTrue(Files.exists(bf), "Missing biome JSON: " + b);
            JsonObject bObj = JsonParser.parseString(Files.readString(bf, StandardCharsets.UTF_8)).getAsJsonObject();
            assertTrue(bObj.has("attributes"), "MC 26.3 biome missing attributes: " + b);
            var step9 = bObj.getAsJsonArray("features").get(9).getAsJsonArray();
            int modFeatures = 0;
            for (var el : step9) {
                String id = el.getAsString();
                if (id.startsWith("mcslime:")) {
                    modFeatures++;
                    String path = id.substring("mcslime:".length());
                    assertTrue(Files.exists(mainRes.resolve("data/mcslime/worldgen/placed_feature/" + path + ".json")),
                            "Missing placed_feature JSON referenced by " + b + ": " + id);
                    assertTrue(Files.exists(mainRes.resolve("data/mcslime/worldgen/feature/" + path + ".json")),
                            "Missing feature JSON referenced by " + b + ": " + id);
                    assertFalse(Files.exists(mainRes.resolve("data/mcslime/neoforge/biome_modifier/add_flora_" + path.replace("wild_", "") + ".json")),
                            "Feature " + id + " in biome " + b + " duplicates a neoforge:add_features biome_modifier (causes FeatureSorter self-cycle!)");
                }
            }
            assertTrue(modFeatures >= 2, "Biome " + b + " should declare at least 2 mcslime resource node features, found " + modFeatures);
        }
    }

    @Test
    void all21Sr2ResourcesAreTrackedInRefineryLink() {
        assertEquals(21, RefineryLinkBlock.ALL_21_SR2_RESOURCES.size(),
                "Expected all 21 SR2 crafting resources to be accepted by Refinery Link");
    }

    @Test
    void m3DataGenResourceAndNodeAssetsExist() {
        Path mainRes = PROJECT_ROOT.resolve("src/main/resources");
        Path gen = PROJECT_ROOT.resolve("src/generated/resources");

        for (String id : McSlimeM3Data.M3_RESOURCE_IDS) {
            assertTrue(Files.exists(mainRes.resolve("assets/mcslime/textures/item/" + id + ".png")), "Missing texture: " + id);
            assertTrue(Files.exists(gen.resolve("assets/mcslime/models/item/" + id + ".json")), "Missing model: " + id);
            assertTrue(Files.exists(gen.resolve("assets/mcslime/items/" + id + ".json")), "Missing client item: " + id);
        }
        for (String id : McSlimeM3Data.M3_NODE_IDS) {
            assertTrue(Files.exists(mainRes.resolve("assets/mcslime/textures/block/" + id + ".png")), "Missing node texture: " + id);
            assertTrue(Files.exists(gen.resolve("assets/mcslime/blockstates/" + id + ".json")), "Missing node blockstate: " + id);
            assertTrue(Files.exists(gen.resolve("assets/mcslime/models/block/" + id + ".json")), "Missing node block model: " + id);
            assertTrue(Files.exists(gen.resolve("assets/mcslime/models/item/" + id + ".json")), "Missing node item model: " + id);
            assertTrue(Files.exists(gen.resolve("assets/mcslime/items/" + id + ".json")), "Missing node client item: " + id);
            assertTrue(Files.exists(gen.resolve("data/mcslime/loot_table/blocks/" + id + ".json")), "Missing node loot table: " + id);
        }
    }

    @Test
    void slimepediaWorldTabIncludesEmberPowderfallAndRainbowIsland() {
        var worldIds = SlimepediaEntryCatalog.build().get(SlimepediaEntryCatalog.Tab.WORLD)
                .stream().map(SlimepediaEntryCatalog.Entry::id).toList();
        assertTrue(worldIds.contains("world_ember_valley"));
        assertTrue(worldIds.contains("world_powderfall_bluffs"));
        assertTrue(worldIds.contains("world_rainbow_island"));
    }

    @Test
    void rainbowIslandBiomesHaveNoFeatureOrderCycle() throws IOException {
        Path biomeDir = PROJECT_ROOT.resolve("src/main/resources/data/mcslime/worldgen/biome");
        String[] biomes = {"rainbow_fields", "starlight_strand", "ember_valley", "powderfall_bluffs", "grey_labyrinth"};
        // Build directed edges per generation step across all 5 biomes and verify DAG (Kahn's algorithm)
        for (int step = 0; step < 11; step++) {
            java.util.Map<String, java.util.Set<String>> edges = new java.util.HashMap<>();
            java.util.Map<String, Integer> indeg = new java.util.HashMap<>();
            for (String b : biomes) {
                JsonObject obj = JsonParser.parseString(
                        Files.readString(biomeDir.resolve(b + ".json"), StandardCharsets.UTF_8)).getAsJsonObject();
                var features = obj.getAsJsonArray("features");
                if (features == null || step >= features.size()) continue;
                var list = features.get(step).getAsJsonArray();
                String prev = null;
                for (var el : list) {
                    String cur = el.getAsString();
                    edges.computeIfAbsent(cur, k -> new java.util.HashSet<>());
                    indeg.putIfAbsent(cur, 0);
                    if (prev != null && !prev.equals(cur) && edges.get(prev).add(cur)) {
                        indeg.merge(cur, 1, Integer::sum);
                    }
                    prev = cur;
                }
            }
            java.util.ArrayDeque<String> q = new java.util.ArrayDeque<>();
            indeg.forEach((k, v) -> { if (v == 0) q.add(k); });
            int visited = 0;
            while (!q.isEmpty()) {
                String u = q.poll();
                visited++;
                for (String v : edges.getOrDefault(u, java.util.Set.of())) {
                    int next = indeg.merge(v, -1, Integer::sum);
                    if (next == 0) q.add(v);
                }
            }
            assertEquals(indeg.size(), visited, "Feature order cycle detected in Rainbow Island step " + step);
        }
    }

    @Test
    void allFiveBiomesHaveAtmosphereAndSignatureLandmarks() throws Exception {
        java.util.Map<String, String> expectedLandmarks = java.util.Map.of(
                "rainbow_fields", "rainbow_calcite_arch",
                "starlight_strand", "starlight_great_tree",
                "ember_valley", "ember_boulder_stack",
                "powderfall_bluffs", "glacial_ice_spire"
        );
        assertNotNull(com.pryuan.mcslime.world.McSlimeWorldgen.RAINBOW_CALCITE_ARCH);
        assertNotNull(com.pryuan.mcslime.world.McSlimeWorldgen.RAINBOW_GROVE);
        assertNotNull(com.pryuan.mcslime.world.McSlimeWorldgen.STARLIGHT_GREAT_TREE);
        assertNotNull(com.pryuan.mcslime.world.McSlimeWorldgen.STARLIGHT_ZONE_TREE);
        assertNotNull(com.pryuan.mcslime.world.McSlimeWorldgen.EMBER_BOULDER_STACK);
        assertNotNull(com.pryuan.mcslime.world.McSlimeWorldgen.GLACIAL_ICE_SPIRE);
        assertNotNull(com.pryuan.mcslime.world.McSlimeWorldgen.FROZEN_CUBE_BOULDER);

        for (var entry : expectedLandmarks.entrySet()) {
            String biome = entry.getKey();
            String landmark = entry.getValue();
            Path featPath = PROJECT_ROOT.resolve("src/main/resources/data/mcslime/worldgen/feature/" + landmark + ".json");
            Path placedPath = PROJECT_ROOT.resolve("src/main/resources/data/mcslime/worldgen/placed_feature/" + landmark + ".json");
            assertTrue(Files.exists(featPath), "Missing landmark feature JSON: " + featPath);
            assertTrue(Files.exists(placedPath), "Missing landmark placed_feature JSON: " + placedPath);

            JsonObject root = JsonParser.parseString(Files.readString(
                    PROJECT_ROOT.resolve("src/main/resources/data/mcslime/worldgen/biome/" + biome + ".json"))).getAsJsonObject();
            JsonObject attrs = root.getAsJsonObject("attributes");
            assertTrue(attrs.has("minecraft:visual/sky_color"), biome + " missing sky_color");
            assertTrue(attrs.has("minecraft:visual/fog_color"), biome + " missing fog_color");

            var localMods = root.getAsJsonArray("features").get(2).getAsJsonArray();
            boolean found = false;
            for (var el : localMods) {
                if (("mcslime:" + landmark).equals(el.getAsString())) {
                    found = true;
                    break;
                }
            }
            assertTrue(found, biome + " features[2] must include mcslime:" + landmark);
        }

        // Grey Labyrinth uses 6 editable Jigsaw .nbt structures instead of hardcoded natural bricks
        for (String nbt : java.util.List.of(
                "pillar_colonnade.nbt", "broken_archway.nbt", "prism_obelisk.nbt",
                "sunken_courtyard.nbt", "twin_gate_towers.nbt", "collapsed_bridge.nbt")) {
            assertTrue(Files.exists(PROJECT_ROOT.resolve("src/main/resources/data/mcslime/structure/grey_labyrinth/" + nbt)),
                    "Missing editable Grey Labyrinth NBT structure: " + nbt);
        }
        assertTrue(Files.exists(PROJECT_ROOT.resolve("src/main/resources/data/mcslime/worldgen/structure/grey_labyrinth_ruins.json")));
        assertTrue(Files.exists(PROJECT_ROOT.resolve("src/main/resources/data/mcslime/worldgen/structure_set/grey_labyrinth_ruins.json")));

        // Verify all 9 custom SR2 terrain blocks have blockstates & models
        for (String b : java.util.List.of("starlight_pink_grass", "starlight_blue_grass",
                "starlight_pink_leaves", "starlight_blue_leaves", "ember_grass", "ember_cypress_leaves",
                "frozen_stone", "icy_glacier_stone", "frozen_stone_bricks")) {
            assertTrue(Files.exists(PROJECT_ROOT.resolve("src/main/resources/assets/mcslime/blockstates/" + b + ".json")),
                    "Missing blockstate for " + b);
            assertTrue(Files.exists(PROJECT_ROOT.resolve("src/main/resources/assets/mcslime/models/block/" + b + ".json")),
                    "Missing block model for " + b);
        }
    }
}
