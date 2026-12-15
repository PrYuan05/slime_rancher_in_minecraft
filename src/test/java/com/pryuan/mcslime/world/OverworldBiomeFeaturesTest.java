package com.pryuan.mcslime.world;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lava belongs to Ember Valley only: SR2's Rainbow Fields, Starlight Strand, Powderfall and the Slime Sea have none.
 * Vanilla's lava lakes and springs in those biomes left orange pools in the Starlight meadows (seed 777, 1283,61,927).
 */
class OverworldBiomeFeaturesTest {
    private static final String[] NO_LAVA = {"rainbow_fields", "starlight_strand_pink", "starlight_strand_blue", "powderfall_bluffs", "slime_sea"};

    @Test
    void onlyEmberValleyPlacesLava() throws Exception {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("src/main/resources"))) root = root.getParent();
        assertNotNull(root);
        Path dir = root.resolve("src/main/resources/data/mcslime/worldgen/biome");
        for (String id : NO_LAVA) {
            JsonArray steps = JsonParser.parseString(Files.readString(dir.resolve(id + ".json"))).getAsJsonObject().getAsJsonArray("features");
            for (JsonElement step : steps) {
                for (JsonElement f : step.getAsJsonArray()) {
                    assertFalse(f.getAsString().contains("lava"), id + " places " + f.getAsString());
                }
            }
        }
        // Ember keeps its lava
        String basin = Files.readString(dir.resolve("ember_valley_basin.json"));
        assertTrue(basin.contains("minecraft:spring_lava"));
    }
}
