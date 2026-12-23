package com.pryuan.mcslime.world;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.block.FruitTreeSaplingBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The overworld's small fixes that live in data files and in the fruit trees' plan. */
class OverworldSmallFixesTest {
    private static final List<String> EMBER = List.of("ember_valley_basin", "ember_valley_volcano");
    private static final List<String> STRAND = List.of("starlight_strand_blue", "starlight_strand_pink");

    private static String data(String file) throws IOException {
        Path root = Path.of("").toAbsolutePath();
        while (root != null && !Files.exists(root.resolve("src/main/resources"))) root = root.getParent();
        assertNotNull(root);
        return Files.readString(root.resolve("src/main/resources/data").resolve(file));
    }

    private static Set<String> values(String file) throws IOException {
        Set<String> out = new TreeSet<>();
        for (JsonElement e : JsonParser.parseString(data(file)).getAsJsonObject().getAsJsonArray("values")) assertTrue(out.add(e.getAsString()), file + " lists " + e + " twice");
        return out;
    }

    /** SR2 keeps its Fire slimes to the volcano. */
    @Test
    void fireSlimesOnlySpawnByTheVolcano() throws IOException {
        assertFalse(data("mcslime/worldgen/biome/ember_valley_basin.json").contains("mcslime:fire_slime"));
        assertTrue(data("mcslime/worldgen/biome/ember_valley_volcano.json").contains("mcslime:fire_slime"));
    }

    /** The wild crops SR2 grows in each zone are there, and nothing the zones already had is gone. */
    @Test
    void eachZoneGrowsItsSr2Crops() throws IOException {
        Map<String, List<String>> zones = Map.of(
                "water_lettuce", List.of("rainbow_fields", EMBER.get(0), EMBER.get(1), STRAND.get(0), STRAND.get(1)),
                "pogofruit", List.of("rainbow_fields", EMBER.get(0), EMBER.get(1), STRAND.get(0), STRAND.get(1), "powderfall_bluffs"),
                "cuberry", List.of("rainbow_fields", EMBER.get(0), EMBER.get(1), STRAND.get(0), STRAND.get(1), "powderfall_bluffs"),
                "slime_carrot", List.of("rainbow_fields", EMBER.get(0), EMBER.get(1), STRAND.get(0), STRAND.get(1), "powderfall_bluffs"),
                "heart_beet", List.of("rainbow_fields", EMBER.get(0), EMBER.get(1), STRAND.get(0), STRAND.get(1), "powderfall_bluffs"),
                "odd_onion", List.of(EMBER.get(0), EMBER.get(1), "powderfall_bluffs"),
                "turbo_tater", List.of("rainbow_fields"),
                "phase_lemon", List.of("rainbow_fields", STRAND.get(0), STRAND.get(1)));
        for (var e : zones.entrySet()) {
            Set<String> tag = values("mcslime/tags/worldgen/biome/has_flora_" + e.getKey() + ".json");
            for (String zone : e.getValue()) assertTrue(tag.contains("mcslime:" + zone), e.getKey() + " is missing in " + zone);
        }
    }

    /** Vanilla's own entries (ice, packed ice, barrier) stay: the tag is added to, never replaced. */
    @Test
    void theSnowTagAddsToVanillas() throws IOException {
        String file = "minecraft/tags/block/cannot_support_snow_layer.json";
        assertFalse(JsonParser.parseString(data(file)).getAsJsonObject().get("replace").getAsBoolean());
        assertTrue(values(file).contains("mcslime:crimson_spruce_leaves"));
    }

    /** Every fruit tree still has plenty of leaves that carry fruit, and leaves inside or on top that do not. */
    @Test
    void fruitTreesCarryFruitOnTheirOutside() {
        for (var shape : FruitTreeSaplingBlock.TreeShape.values()) {
            if (shape == FruitTreeSaplingBlock.TreeShape.KOOKADOBA) continue;
            var plan = FruitTreeSaplingBlock.planTree(shape, BlockPos.ZERO, RandomSource.create(7));
            long carry = plan.leaves().stream().filter(p -> FruitTreeSaplingBlock.carriesFruit(plan, p)).count();
            assertTrue(carry >= 20, shape + " has only " + carry + " leaves that carry fruit");
            assertTrue(carry < plan.leaves().size(), shape + " carries fruit on every leaf");
        }
    }
}
