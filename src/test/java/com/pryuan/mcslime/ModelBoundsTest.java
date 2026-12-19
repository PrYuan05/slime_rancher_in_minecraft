package com.pryuan.mcslime;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every model element stays within -16..32 on each axis: the game refuses to load a model whose "from" or "to" goes
 * past that ("'to' specifier exceeds the allowed boundaries") and draws the missing-model cube instead.
 */
class ModelBoundsTest {
    private static Path findProjectRoot() {
        Path cur = Path.of("").toAbsolutePath();
        while (cur != null) {
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
            cur = cur.getParent();
        }
        return Path.of("").toAbsolutePath();
    }

    @Test
    void everyElementStaysWithinTheAllowedBounds() throws IOException {
        Path models = findProjectRoot().resolve("src/main/resources/assets/mcslime/models");
        List<String> bad = new ArrayList<>();
        int checked = 0;
        try (Stream<Path> files = Files.walk(models)) {
            for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                JsonObject m = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
                if (!m.has("elements")) continue;
                int i = 0;
                for (JsonElement el : m.getAsJsonArray("elements")) {
                    JsonObject e = el.getAsJsonObject();
                    for (String key : new String[] {"from", "to"})
                        for (int a = 0; a < 3; a++) {
                            double v = e.getAsJsonArray(key).get(a).getAsDouble();
                            if (v < -16 || v > 32) bad.add(models.relativize(p) + " #" + i + " " + key + " " + e.getAsJsonArray(key));
                        }
                    i++;
                    checked++;
                }
            }
        }
        assertTrue(checked > 1000, "only " + checked + " elements found: wrong models folder?");
        assertTrue(bad.isEmpty(), "elements past -16..32: " + bad);
    }
}
