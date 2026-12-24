package com.pryuan.mcslime.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Set;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** The six steps of the long road's crystal rock (docs/art_spec_v7/labyrinth/paint_crystal_rock.py): their colours, their edges, and that one goes on into the next. */
class LabyrinthCrystalRockTest {
    /** SR2's crystals from the foot to the tip. */
    private static final int[][] STEPS = {{70, 64, 140}, {92, 88, 170}, {112, 112, 190}, {140, 142, 212}, {172, 178, 228}, {208, 214, 242}};

    private static BufferedImage sheet(int step) throws IOException {
        return ImageIO.read(LabyrinthCrystalRockTest.class.getResource("/assets/mcslime/textures/block/labyrinth_crystal_rock_" + step + "_ctm.png"));
    }

    private static String text(String path) throws IOException {
        try (InputStream in = LabyrinthCrystalRockTest.class.getResourceAsStream(path)) {
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    private static double bright(int rgb) {
        return 0.299 * (rgb >> 16 & 255) + 0.587 * (rgb >> 8 & 255) + 0.114 * (rgb & 255);
    }

    @Test
    void everyStepHasItsColour() throws IOException {
        for (int k = 1; k <= 6; k++) {
            BufferedImage s = sheet(k);
            assertEquals(64, s.getWidth());
            assertEquals(64, s.getHeight());
            double[] sum = new double[3];
            Set<Integer> tones = new HashSet<>();
            for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
                int c = s.getRGB(x, y);
                assertEquals(255, c >>> 24, "a clear texel in step " + k);
                tones.add(c);
                for (int i = 0; i < 3; i++) sum[i] += c >> 16 - 8 * i & 255;
            }
            assertTrue(tones.size() <= 5, "step " + k + " has " + tones.size() + " tones");
            for (int i = 0; i < 3; i++) assertEquals(STEPS[k - 1][i], sum[i] / 4096, 3, "step " + k + ", channel " + i);
        }
    }

    /** The same patch of the pattern lies at the same place in all six, so that a wall made of two steps shows no cut through it. */
    @Test
    void allStepsShareOnePattern() throws IOException {
        BufferedImage first = sheet(1);
        for (int k = 2; k <= 6; k++) {
            BufferedImage s = sheet(k), below = sheet(k - 1);
            double lightest = 0, darkest = 255;
            for (int y = 0; y < 64; y++) for (int x = 0; x < 64; x++) {
                boolean same = first.getRGB(x, y) == first.getRGB((x + 1) % 64, y);
                assertEquals(same, s.getRGB(x, y) == s.getRGB((x + 1) % 64, y), "step " + k + " at " + x + ", " + y);
                lightest = Math.max(lightest, bright(below.getRGB(x, y)));
                darkest = Math.min(darkest, bright(s.getRGB(x, y)));
            }
            assertTrue(lightest >= darkest, "steps " + (k - 1) + " and " + k + " share no tone: " + lightest + " and " + darkest);
        }
    }

    /** The pattern goes on over the sheet's edges: no more changes of tone there than anywhere inside. */
    @Test
    void theSheetGoesOnOverItsEdges() throws IOException {
        BufferedImage s = sheet(3);
        int most = 0, across = 0, down = 0;
        for (int line = 0; line < 64; line++) {
            int right = 0, below = 0;
            for (int i = 0; i < 64; i++) {
                if (s.getRGB(line, i) != s.getRGB((line + 1) % 64, i)) right++;
                if (s.getRGB(i, line) != s.getRGB(i, (line + 1) % 64)) below++;
            }
            if (line < 63) most = Math.max(most, Math.max(right, below));
            else { across = right; down = below; }
        }
        assertTrue(across <= most && down <= most, "changes over the edges: " + across + " and " + down + ", inside at most " + most);
    }

    @Test
    void noVacpackAndNoWalkingThrough() throws IOException {
        for (String tag : new String[]{"mcslime/tags/block/vacpack_unmineable.json", "minecraft/tags/block/blocks_motion_no_leaves.json"}) {
            Set<String> in = new HashSet<>();
            JsonParser.parseString(text("/data/" + tag)).getAsJsonObject().getAsJsonArray("values")
                    .forEach(e -> { if (e.isJsonPrimitive()) in.add(e.getAsString()); });
            for (int k = 1; k <= 6; k++) assertTrue(in.contains("mcslime:labyrinth_crystal_rock_" + k), "step " + k + " is not in " + tag);
        }
    }
}
