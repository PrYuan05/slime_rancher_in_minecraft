package com.pryuan.mcslime;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Every loot table is in 26.3's format. 26.3 reads only {@code modifier} and {@code condition} (a condition object has a
 * {@code type}); the old {@code functions} / {@code conditions} / {@code function} keys, and condition objects keyed
 * {@code "condition": "<id>"}, are silently ignored, so an old table still loads but keeps only "what drops" and loses its
 * counts, tools, chances and block states. Converter: docs/collab/loot/convert_loot_26_3.py.
 */
class LootTableFormatTest {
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
    void noLootTableUsesThePre26_3Keys() throws IOException {
        List<String> bad = new ArrayList<>();
        int tables = 0;
        for (String root : List.of("src/main/resources/data/mcslime/loot_table", "src/generated/resources/data/mcslime/loot_table")) {
            Path dir = PROJECT_ROOT.resolve(root);
            if (!Files.isDirectory(dir)) continue;
            try (Stream<Path> files = Files.walk(dir)) {
                for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                    tables++;
                    JsonElement json = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8));
                    walk(json, PROJECT_ROOT.relativize(p).toString().replace('\\', '/') + " $", bad);
                }
            }
        }
        assertTrue(tables > 150, "expected the mod's loot tables, found " + tables);
        assertTrue(bad.isEmpty(), bad.size() + " pre-26.3 loot table keys (silently ignored by the game; run "
                + "docs/collab/loot/convert_loot_26_3.py):\n  " + String.join("\n  ", bad.subList(0, Math.min(40, bad.size()))));
    }

    private static void walk(JsonElement e, String path, List<String> bad) {
        if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            for (String k : List.of("functions", "conditions", "function"))
                if (o.has(k)) bad.add(path + "." + k);
            if (o.has("condition") && o.get("condition").isJsonPrimitive() && !o.has("type"))
                bad.add(path + ".condition (old condition object: use \"type\")");
            for (var en : o.entrySet()) walk(en.getValue(), path + "." + en.getKey(), bad);
        } else if (e.isJsonArray()) {
            JsonArray a = e.getAsJsonArray();
            for (int i = 0; i < a.size(); i++) walk(a.get(i), path + "[" + i + "]", bad);
        }
    }
}
