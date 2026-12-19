package com.pryuan.mcslime;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Overlay layers survive the flicker fixes (user 2026-12-19: 「rainbow field那邊的草方塊」 lost a side of its grass
 * overlay when a tool dropped faces lying under another face of the same plane). An overlay layer is an element on the
 * same box as one before it whose faces are tinted or use an "overlay" texture: it keeps a face, a tinted side overlay
 * keeps all four sides, and the rainbow grass blocks and the nutrient soils keep theirs.
 */
class ModelLayersTest {
    private static final List<String> SIDES = List.of("north", "south", "east", "west");

    private static Path findProjectRoot() {
        Path cur = Path.of("").toAbsolutePath();
        while (cur != null) {
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
            cur = cur.getParent();
        }
        return Path.of("").toAbsolutePath();
    }

    private static final Path MODELS = findProjectRoot().resolve("src/main/resources/assets/mcslime/models");

    private static boolean layerFace(JsonObject face) {
        return face.has("tintindex") || (face.has("texture") && face.get("texture").getAsString().contains("overlay"));
    }

    /** The overlay layers of a model: elements repeating an earlier element's box whose faces are all layer faces. */
    private static List<JsonObject> layers(Path p) throws IOException {
        JsonObject m = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
        List<JsonObject> out = new ArrayList<>();
        if (!m.has("elements")) return out;
        Set<String> boxes = new HashSet<>();
        for (JsonElement el : m.getAsJsonArray("elements")) {
            JsonObject e = el.getAsJsonObject();
            String box = e.get("from") + "" + e.get("to");
            JsonObject faces = e.getAsJsonObject("faces");
            boolean layer = !boxes.add(box) || faces.isEmpty();
            if (layer && faces.keySet().stream().allMatch(d -> layerFace(faces.getAsJsonObject(d)))) out.add(e);
        }
        return out;
    }

    @Test
    void overlayLayersKeepTheirFaces() throws IOException {
        List<String> bad = new ArrayList<>();
        try (Stream<Path> files = Files.walk(MODELS)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList())
                for (JsonObject e : layers(p)) {
                    JsonObject faces = e.getAsJsonObject("faces");
                    boolean tintedSide = SIDES.stream().anyMatch(d -> faces.has(d) && faces.getAsJsonObject(d).has("tintindex"));
                    if (faces.isEmpty() || tintedSide && !SIDES.stream().allMatch(faces::has))
                        bad.add(MODELS.relativize(p) + " " + faces.keySet());
                }
        }
        assertTrue(bad.isEmpty(), "overlay layers missing faces: " + bad);
    }

    @Test
    void grassAndSoilOverlaysAreThere() throws IOException {
        for (String n : List.of("rainbow_grass_block", "rainbow_grass_block_v1", "rainbow_grass_block_v2", "rainbow_grass_block_v3")) {
            List<JsonObject> l = layers(MODELS.resolve("block/" + n + ".json"));
            assertTrue(l.stream().anyMatch(e -> SIDES.stream().allMatch(d -> e.getAsJsonObject("faces").has(d))),
                    n + ": the tinted grass overlay should cover all four sides");
        }
        for (String n : List.of("nutrient_soil", "nutrient_soil_alt")) {
            List<JsonObject> l = layers(MODELS.resolve("block/" + n + ".json"));
            assertTrue(l.stream().anyMatch(e -> e.getAsJsonObject("faces").has("up")), n + ": the overlay on top should be there");
        }
    }
}
