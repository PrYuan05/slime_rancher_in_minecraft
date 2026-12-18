package com.pryuan.mcslime;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Every mcslime model the game will load exists and loads: each blockstate's models are there, each model's mcslime
 * parent and textures are there, and every element has 1 to 6 faces (26.3 rejects the whole model otherwise and the
 * block shows as the purple-black missing model; 2026-12-18, the Shadow collector's cut pieces with no faces left).
 */
public class ModelReferencesTest {
    private static final Path[] ROOTS = {projectRoot().resolve("src/main/resources/assets/mcslime"), projectRoot().resolve("src/generated/resources/assets/mcslime")};

    /** The project folder: gradle runs the tests from build/minecraft-junit, so look up for src/main/resources. */
    public static Path projectRoot() {
        for (Path d = Path.of("").toAbsolutePath(); d != null; d = d.getParent())
            if (Files.isDirectory(d.resolve("src/main/resources/assets/mcslime"))) return d;
        throw new IllegalStateException("no src/main/resources/assets/mcslime above " + Path.of("").toAbsolutePath());
    }

    private static Path find(String kind, String path) {
        for (Path r : ROOTS) {
            Path p = r.resolve(kind).resolve(path);
            if (Files.isRegularFile(p)) return p;
        }
        return null;
    }

    private static List<Path> all(String kind) throws IOException {
        List<Path> out = new ArrayList<>();
        for (Path r : ROOTS) {
            Path d = r.resolve(kind);
            if (!Files.isDirectory(d)) continue;
            try (Stream<Path> s = Files.walk(d)) { s.filter(p -> p.toString().endsWith(".json")).forEach(out::add); }
        }
        return out;
    }

    private static JsonObject read(Path p) throws IOException {
        return JsonParser.parseString(Files.readString(p)).getAsJsonObject();
    }

    /** "mcslime:block/x" -> "block/x"; null for another namespace (vanilla's own files). */
    private static String local(String id) {
        if (id.startsWith("mcslime:")) return id.substring(8);
        return id.contains(":") ? null : id;
    }

    private static void models(JsonElement e, List<String> out) {
        if (e == null) return;
        if (e.isJsonArray()) { for (JsonElement x : e.getAsJsonArray()) models(x, out); return; }
        if (e.isJsonObject() && e.getAsJsonObject().has("model")) out.add(e.getAsJsonObject().get("model").getAsString());
    }

    @Test
    void everyBlockstateModelAndTextureLoads() throws IOException {
        List<String> problems = new ArrayList<>();
        assertTrue(all("blockstates").size() > 50 && all("models").size() > 100, "found no blockstates or models under " + ROOTS[0]);
        for (Path bs : all("blockstates")) {
            JsonObject j = read(bs);
            List<String> refs = new ArrayList<>();
            if (j.has("variants")) for (var v : j.getAsJsonObject("variants").entrySet()) models(v.getValue(), refs);
            if (j.has("multipart")) for (JsonElement part : j.getAsJsonArray("multipart")) models(part.getAsJsonObject().get("apply"), refs);
            for (String id : refs) {
                String l = local(id);
                if (l != null && find("models", l + ".json") == null) problems.add(bs.getFileName() + " -> missing model " + id);
            }
        }
        for (Path m : all("models")) {
            JsonObject j = read(m);
            String name = m.toString().replace('\\', '/');
            name = name.substring(name.indexOf("/models/") + 8);
            if (j.has("parent")) {
                String l = local(j.get("parent").getAsString());
                if (l != null && find("models", l + ".json") == null) problems.add(name + " -> missing parent " + j.get("parent").getAsString());
            }
            if (j.has("textures")) for (var t : j.getAsJsonObject("textures").entrySet()) {
                String v = t.getValue().isJsonPrimitive() ? t.getValue().getAsString() : null;
                if (v == null || v.startsWith("#")) continue;
                String l = local(v);
                if (l != null && find("textures", l + ".png") == null) problems.add(name + " -> missing texture " + v);
            }
            if (j.has("elements")) {
                int k = 0;
                for (JsonElement e : j.getAsJsonArray("elements")) {
                    JsonObject faces = e.getAsJsonObject().getAsJsonObject("faces");
                    int n = faces == null ? 0 : faces.size();
                    if (n < 1 || n > 6) problems.add(name + " -> element " + k + " has " + n + " faces");
                    k++;
                }
            }
        }
        assertTrue(problems.isEmpty(), problems.size() + " model problems:\n" + String.join("\n", problems.subList(0, Math.min(40, problems.size()))));
    }
}
