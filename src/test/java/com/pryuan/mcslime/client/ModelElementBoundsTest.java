package com.pryuan.mcslime.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The game throws at a model element that starts or ends more than 16 pixels outside its block (before it is turned). For a part of a
 * blockstate file that happens only when a chunk with the part is drawn, and it closes the game (2027-01-01, the mended trims of the Terrarium).
 */
class ModelElementBoundsTest {
    private static Path assets() {
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent())
            if (Files.exists(cur.resolve("build.gradle"))) return cur.resolve("src/main/resources/assets/mcslime");
        throw new IllegalStateException("project folder not found");
    }

    private static int check(String name, JsonArray elements, List<String> bad) {
        int seen = 0;
        for (JsonElement e : elements) {
            JsonObject o = e.getAsJsonObject();
            if (!o.has("from")) continue;                                  // a triangle: PartsBlockDefinition reads its corners itself
            seen++;
            for (String k : List.of("from", "to"))
                for (JsonElement v : o.getAsJsonArray(k))
                    if (v.getAsFloat() < -16 || v.getAsFloat() > 32) {
                        bad.add(name + " " + k + " " + o.get(k));
                        break;
                    }
        }
        return seen;
    }

    @Test
    void partsOfBlockstateFilesStayInReach() throws IOException {
        List<String> bad = new ArrayList<>();
        int files = 0, seen = 0;
        try (var list = Files.list(assets().resolve("blockstates"))) {
            for (Path f : list.filter(q -> q.toString().endsWith(".json")).toList()) {
                String text = Files.readString(f);
                if (!text.contains("\"mcslime:parts\"")) continue;
                files++;
                JsonArray parts = JsonParser.parseString(text).getAsJsonObject().getAsJsonArray("parts");
                for (int i = 0; i < parts.size(); i++)
                    seen += check(f.getFileName() + " part " + i, JsonParser.parseString(parts.get(i).getAsString()).getAsJsonArray(), bad);
            }
        }
        assertTrue(files >= 2 && seen > 60000, "the trims and the curled plants: " + files + " files, " + seen + " elements");
        assertEquals(List.of(), bad.subList(0, Math.min(20, bad.size())), bad.size() + " elements out of reach");
    }

    @Test
    void blockModelsStayInReach() throws IOException {
        List<String> bad = new ArrayList<>();
        int seen = 0;
        try (var walk = Files.walk(assets().resolve("models"))) {
            for (Path f : walk.filter(q -> q.toString().endsWith(".json")).toList()) {
                String text = Files.readString(f);
                if (!text.contains("\"elements\"")) continue;
                JsonElement root = JsonParser.parseString(text);
                if (root.getAsJsonObject().get("elements") instanceof JsonArray a) seen += check(assets().relativize(f).toString(), a, bad);
            }
        }
        assertTrue(seen > 1000, "elements read: " + seen);
        assertEquals(List.of(), bad.subList(0, Math.min(20, bad.size())), bad.size() + " elements out of reach");
    }
}
