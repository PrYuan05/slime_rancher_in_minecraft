package com.pryuan.mcslime.block;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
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
 * Fruit drawn on the fruit-tree leaves (stage 2 and 3 models) hangs from the leaves: every piece of fruit, taken
 * with the pieces it touches, reaches at least 1 px into the leaf cube (user 2026-12-18 「那個薄荷果實沒有連到樹葉」).
 * Stems and twigs added for that (named "twig" / "neck") never lie in the plane of another face (no flicker).
 */
class FruitJoinsLeavesTest {
    private static final Path MODELS = findProjectRoot().resolve("src/main/resources/assets/mcslime/models/block");

    private static Path findProjectRoot() {
        Path cur = Path.of("").toAbsolutePath();
        while (cur != null) {
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
            cur = cur.getParent();
        }
        return Path.of("").toAbsolutePath();
    }

    private record Box(double[] from, double[] to, boolean rotated, String name) {}

    private static List<Box> boxes(Path p) throws IOException {
        JsonObject m = JsonParser.parseString(Files.readString(p)).getAsJsonObject();
        List<Box> out = new ArrayList<>();
        for (JsonElement el : m.getAsJsonArray("elements")) {
            JsonObject e = el.getAsJsonObject();
            out.add(new Box(arr(e.getAsJsonArray("from")), arr(e.getAsJsonArray("to")), e.has("rotation"),
                    e.has("name") ? e.get("name").getAsString() : ""));
        }
        return out;
    }

    private static double[] arr(JsonArray a) {
        return new double[]{a.get(0).getAsDouble(), a.get(1).getAsDouble(), a.get(2).getAsDouble()};
    }

    private static boolean cube(Box b) {
        return b.from[0] == 0 && b.from[1] == 0 && b.from[2] == 0 && b.to[0] == 16 && b.to[1] == 16 && b.to[2] == 16;
    }

    private static boolean touch(Box a, Box b) {
        for (int i = 0; i < 3; i++) if (a.from[i] > b.to[i] + 0.7 || b.from[i] > a.to[i] + 0.7) return false;
        return true;
    }

    private static double depth(Box b) {
        double d = Double.MAX_VALUE;
        for (int i = 0; i < 3; i++) d = Math.min(d, Math.min(b.to[i], 16) - Math.max(b.from[i], 0));
        return d;
    }

    @Test
    void everyFruitReachesIntoItsLeaves() throws IOException {
        List<Path> models;
        try (Stream<Path> s = Files.list(MODELS)) {
            models = s.filter(p -> p.getFileName().toString().matches("[a-z_]+_leaves_stage[23]_\\d\\.json")).sorted().toList();
        }
        assertFalse(models.isEmpty());
        for (Path p : models) {
            List<Box> fruit = new ArrayList<>(boxes(p).stream().filter(b -> !cube(b)).toList());
            while (!fruit.isEmpty()) {
                List<Box> c = new ArrayList<>(List.of(fruit.removeLast()));
                for (boolean grew = true; grew; ) {
                    grew = false;
                    for (Box b : List.copyOf(fruit)) if (c.stream().anyMatch(x -> touch(b, x))) { c.add(b); fruit.remove(b); grew = true; }
                }
                double reach = c.stream().mapToDouble(FruitJoinsLeavesTest::depth).max().orElse(0);
                assertTrue(reach >= 0.99, p.getFileName() + ": a fruit reaches only " + reach + " px into its leaves");
            }
        }
    }

    @Test
    void stemsAndTwigsShareNoPlane() throws IOException {
        try (Stream<Path> s = Files.list(MODELS)) {
            for (Path p : s.filter(q -> q.getFileName().toString().matches("[a-z_]+_leaves_stage[23]_\\d\\.json")).toList()) {
                List<Box> all = boxes(p);
                for (Box a : all) {
                    if (a.name.isEmpty()) continue;
                    for (Box b : all) {
                        if (b == a || b.rotated) continue;
                        for (int ax = 0; ax < 3; ax++) {
                            int o1 = (ax + 1) % 3, o2 = (ax + 2) % 3;
                            boolean overlap = Math.min(a.to[o1], b.to[o1]) - Math.max(a.from[o1], b.from[o1]) > 0.01
                                    && Math.min(a.to[o2], b.to[o2]) - Math.max(a.from[o2], b.from[o2]) > 0.01;
                            for (double va : new double[]{a.from[ax], a.to[ax]})
                                for (double vb : new double[]{b.from[ax], b.to[ax]})
                                    assertFalse(overlap && Math.abs(va - vb) < 0.01, p.getFileName() + ": the " + a.name + " shares a plane");
                        }
                    }
                }
            }
        }
    }
}
