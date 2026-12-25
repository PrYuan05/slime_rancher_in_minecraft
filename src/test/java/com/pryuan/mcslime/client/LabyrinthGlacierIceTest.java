package com.pryuan.mcslime.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** The blue ice of the Terrarium's last halls (docs/art_spec_v7/labyrinth/paint_glacier_ice.py): its colour, its calm, its edges, and that all six sides take the one sheet. */
class LabyrinthGlacierIceTest {
    private static final String NAME = "labyrinth_glacier_ice";
    private static final int SIZE = 128;

    private static BufferedImage sheet() throws IOException {
        return ImageIO.read(LabyrinthGlacierIceTest.class.getResource("/assets/mcslime/textures/block/" + NAME + "_ctm.png"));
    }

    private static JsonObject json(String path) throws IOException {
        try (InputStream in = LabyrinthGlacierIceTest.class.getResourceAsStream(path)) {
            return JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }

    /** SR2's walls there lie at hue 223 to 233; no texel is clear, and no tone stands far off the rest. */
    @Test
    void cleanBlueAndOpaque() throws IOException {
        BufferedImage s = sheet();
        assertEquals(SIZE, s.getWidth());
        assertEquals(SIZE, s.getHeight());
        double[] sum = new double[3];
        Set<Integer> tones = new HashSet<>();
        for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) {
            int c = s.getRGB(x, y);
            assertEquals(255, c >>> 24, "a clear texel at " + x + ", " + y);
            tones.add(c);
            for (int i = 0; i < 3; i++) sum[i] += c >> 16 - 8 * i & 255;
        }
        assertTrue(tones.size() <= 7, tones.size() + " tones");
        int[] mean = {97, 124, 237};
        for (int i = 0; i < 3; i++) assertEquals(mean[i], sum[i] / (SIZE * SIZE), 4, "channel " + i);
        for (int c : tones) {
            float[] hsv = java.awt.Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null);
            assertTrue(hsv[0] * 360 > 215 && hsv[0] * 360 < 236, "hue " + hsv[0] * 360);
        }
    }

    /** The pattern goes on over the sheet's edges: no more changes of tone there than anywhere inside. */
    @Test
    void theSheetGoesOnOverItsEdges() throws IOException {
        BufferedImage s = sheet();
        int most = 0, across = 0, down = 0;
        for (int line = 0; line < SIZE; line++) {
            int right = 0, below = 0;
            for (int i = 0; i < SIZE; i++) {
                if (s.getRGB(line, i) != s.getRGB((line + 1) % SIZE, i)) right++;
                if (s.getRGB(i, line) != s.getRGB(i, (line + 1) % SIZE)) below++;
            }
            if (line < SIZE - 1) most = Math.max(most, Math.max(right, below));
            else { across = right; down = below; }
        }
        assertTrue(across <= most && down <= most, "changes over the edges: " + across + " and " + down + ", inside at most " + most);
    }

    @Test
    void oneSheetOnAllSides() throws IOException {
        JsonObject state = json("/assets/mcslime/blockstates/" + NAME + ".json").getAsJsonObject("variants").getAsJsonObject("");
        assertEquals("mcslime:position_tiled", state.get("type").getAsString());
        assertEquals(SIZE / 16, state.get("size").getAsInt());
        JsonObject map = state.getAsJsonArray("maps").get(0).getAsJsonObject();
        for (String side : new String[]{"side", "top", "bottom"}) assertEquals("mcslime:block/" + NAME + "_ctm", map.get(side).getAsString(), side);
    }

    @Test
    void noVacpackAndNoWalkingThrough() throws IOException {
        for (String tag : new String[]{"mcslime/tags/block/vacpack_unmineable.json", "minecraft/tags/block/blocks_motion_no_leaves.json"}) {
            Set<String> in = new HashSet<>();
            json("/data/" + tag).getAsJsonArray("values").forEach(e -> { if (e.isJsonPrimitive()) in.add(e.getAsString()); });
            assertTrue(in.contains("mcslime:" + NAME), "not in " + tag);
        }
    }
}
