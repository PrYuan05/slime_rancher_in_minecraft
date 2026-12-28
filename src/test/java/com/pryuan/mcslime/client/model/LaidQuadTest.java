package com.pryuan.mcslime.client.model;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** The metal plates of the Terrarium's trims lie on the world: no stretch, no seam between blocks, nothing past the picture's edge. */
class LaidQuadTest {
    private static final Path ROOT = root();
    private static final Path ASSETS = ROOT.resolve("src/main/resources/assets/mcslime");

    @Test
    void theWaysLieInTheFaceAtRightAnglesAndAreOneBlockLong() {
        assertArrayEquals(new double[]{1, 0, 0, -1, 0}, LaidQuad.ways(0, 0, 3), 1e-9, "a wall that looks south: right is the east, down is down");
        assertArrayEquals(new double[]{1, 0, 0, 0, 1}, LaidQuad.ways(0, 2, 0), 1e-9, "a floor");
        Random random = new Random(7);
        for (int i = 0; i < 500; i++) {
            double[] n = {random.nextGaussian(), random.nextGaussian(), random.nextGaussian()}, w = LaidQuad.ways(n[0], n[1], n[2]);
            assertEquals(1, Math.hypot(w[0], w[1]), 1e-9);
            assertEquals(1, Math.sqrt(w[2] * w[2] + w[3] * w[3] + w[4] * w[4]), 1e-9);
            assertEquals(0, w[0] * n[0] + w[1] * n[2], 1e-9, "across lies in the face");
            assertEquals(0, w[2] * n[0] + w[3] * n[1] + w[4] * n[2], 1e-9, "down lies in the face");
            assertEquals(0, w[0] * w[2] + w[1] * w[4], 1e-9, "at right angles");
            assertTrue(w[3] <= 1e-9, "down never climbs");
        }
    }

    @Test
    void aPlaceKeepsItsTexelWhicheverFaceDrawsIt() {
        Random random = new Random(3);
        for (int i = 0; i < 2000; i++) {
            double place = random.nextDouble() * 2000 - 1000, one = place - random.nextDouble() * 3, other = place - random.nextDouble() * 3;
            double a = LaidQuad.start(one, 4) + place - one, b = LaidQuad.start(other, 4) + place - other;
            assertTrue(a >= 0 && a < 8 && b >= 0 && b < 8, "inside the picture");
            double off = Math.abs(a - b) % 4;
            assertEquals(0, Math.min(off, 4 - off), 1e-9);
        }
    }

    @Test
    void theTrimsPlatesFitTheirPicture() throws IOException {
        JsonObject root = JsonParser.parseString(Files.readString(ASSETS.resolve("blockstates/labyrinth_copper_trim.json"))).getAsJsonObject();
        for (JsonElement slot : root.getAsJsonArray("laid")) {
            String texture = root.getAsJsonObject("textures").get(slot.getAsString()).getAsString().replace("mcslime:", "");
            var image = ImageIO.read(ASSETS.resolve("textures/" + texture + ".png").toFile());
            assertEquals(128, image.getWidth(), texture);
            for (int x = 0; x < 64; x++) {
                for (int y = 0; y < 64; y++) {
                    int c = image.getRGB(x, y);
                    assertTrue(c == image.getRGB(x + 64, y) && c == image.getRGB(x, y + 64) && c == image.getRGB(x + 64, y + 64), texture + " repeats every 64 px");
                }
            }
        }
        JsonObject textures = root.getAsJsonObject("textures");
        for (var rim : root.getAsJsonObject("rims").entrySet()) {
            assertTrue(root.getAsJsonArray("laid").contains(new JsonPrimitive(rim.getKey())), rim.getKey() + "'s faces have a picture that knows nothing of their edge");
            int looks = rim.getValue().getAsJsonArray().size();
            assertTrue(looks == 1 || looks == 2, "a lit edge, and perhaps a dark one: " + rim);
            for (JsonElement slot : rim.getValue().getAsJsonArray()) {
                String texture = textures.get(slot.getAsString()).getAsString().replace("mcslime:", "");
                if (root.getAsJsonArray("laid").contains(slot)) continue;
                var image = ImageIO.read(ASSETS.resolve("textures/" + texture + ".png").toFile());
                int colour = image.getRGB(image.getWidth() / 2, image.getHeight() / 2);
                for (int x = 0; x < image.getWidth(); x++) for (int y = 0; y < image.getHeight(); y++) assertEquals(colour, image.getRGB(x, y), texture + " is of one colour");
            }
        }
        for (JsonElement part : root.getAsJsonArray("parts")) {
            for (JsonElement element : JsonParser.parseString(part.getAsString()).getAsJsonArray()) {
                JsonObject o = element.getAsJsonObject();
                String faces = o.get("faces").toString();
                if (!faces.contains("#copper_") && !faces.contains("#brass_") && !faces.contains("#bronze_")) continue;
                assertTrue(!faces.contains("cullface"), "a part has no culled faces");
                JsonArray[] corners = o.has("corners") ? o.getAsJsonArray("corners").asList().stream().map(JsonElement::getAsJsonArray).toArray(JsonArray[]::new)
                        : new JsonArray[]{o.getAsJsonArray("from"), o.getAsJsonArray("to")};
                for (JsonArray a : corners) {
                    for (JsonArray b : corners) {
                        double l = 0;
                        for (int k = 0; k < 3; k++) l += Math.pow(a.get(k).getAsDouble() - b.get(k).getAsDouble(), 2);
                        assertTrue(l <= 64 * 64, "longer than its picture's repeat: " + o);
                    }
                }
            }
        }
    }

    private static Path root() {
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent())
            if (Files.exists(cur.resolve("build.gradle"))) return cur;
        return Path.of("").toAbsolutePath();
    }
}
