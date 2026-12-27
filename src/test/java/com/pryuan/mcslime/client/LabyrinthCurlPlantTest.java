package com.pryuan.mcslime.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.pryuan.mcslime.block.LabyrinthCurlPlantBlock;
import org.junit.jupiter.api.Test;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.imageio.ImageIO;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The curled plants' parts: a model for each, every picture there, and 16 texels to a block on every face, whatever the plant's size. */
class LabyrinthCurlPlantTest {
    private static Path assets() {
        for (Path p = Path.of("").toAbsolutePath(); p != null; p = p.getParent()) {
            Path a = p.resolve("src/main/resources/assets/mcslime");
            if (Files.isDirectory(a)) return a;
        }
        throw new IllegalStateException("no assets folder");
    }

    @Test
    void everyFaceHasSixteenTexelsToABlock() throws IOException {
        JsonObject root = JsonParser.parseString(Files.readString(assets().resolve("blockstates/labyrinth_curl_plant.json"))).getAsJsonObject();
        JsonArray parts = root.getAsJsonArray("parts");
        assertEquals(LabyrinthCurlPlantBlock.PARTS, parts.size());
        Map<String, Integer> side = new HashMap<>();
        for (var t : root.getAsJsonObject("textures").entrySet()) {
            BufferedImage image = ImageIO.read(assets().resolve("textures/" + t.getValue().getAsString().substring("mcslime:".length()) + ".png").toFile());
            assertEquals(image.getWidth(), image.getHeight(), t.getKey());
            side.put("#" + t.getKey(), image.getWidth());
        }
        List<String> bad = new ArrayList<>();
        for (int n = 0; n < parts.size(); n++) {
            for (var e : JsonParser.parseString(parts.get(n).getAsString()).getAsJsonArray()) {
                if (!e.getAsJsonObject().has("uv")) continue;                         // a copper trim or a slab in the plant's cell
                JsonArray at = e.getAsJsonObject().getAsJsonArray("corners"), uv = e.getAsJsonObject().getAsJsonArray("uv");
                assertEquals(at.size(), uv.size());
                int width = side.get(e.getAsJsonObject().get("texture").getAsString());
                double[] shown = new double[2];
                for (var corner : uv) for (int k = 0; k < 2; k++) assertTrue(corner.getAsJsonArray().get(k).getAsDouble() >= 0 && corner.getAsJsonArray().get(k).getAsDouble() <= 1, "part " + n + " looks past its picture");
                shown[0] = area(at, 3, 1);
                shown[1] = area(uv, 2, width);
                // faces smaller than two texels by two, cut off where a stem bends, show less than a texel's difference
                if (shown[0] > 4 && Math.abs(Math.sqrt(shown[1] / shown[0]) - 1) > 0.15) bad.add("part " + n + ": " + 16 * Math.sqrt(shown[1] / shown[0]));
            }
        }
        assertTrue(bad.isEmpty(), bad.size() + " faces are stretched or squeezed, e.g. " + bad.stream().limit(5).toList());
    }

    /** The area of a face of three or four corners, in texels (a sixteenth of a block is one). */
    private static double area(JsonArray corners, int of, double scale) {
        double sum = 0;
        for (int i = 1; i + 1 < corners.size(); i++) {
            double[] a = new double[3], b = new double[3];
            for (int k = 0; k < of; k++) {
                double o = corners.get(0).getAsJsonArray().get(k).getAsDouble();
                a[k] = (corners.get(i).getAsJsonArray().get(k).getAsDouble() - o) * scale;
                b[k] = (corners.get(i + 1).getAsJsonArray().get(k).getAsDouble() - o) * scale;
            }
            sum += Math.sqrt(Math.pow(a[1] * b[2] - a[2] * b[1], 2) + Math.pow(a[2] * b[0] - a[0] * b[2], 2) + Math.pow(a[0] * b[1] - a[1] * b[0], 2)) / 2;
        }
        return sum;
    }
}
