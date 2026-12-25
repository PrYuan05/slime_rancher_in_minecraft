package com.pryuan.mcslime.client.render.tree;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** The labyrinth trees' leaves: their picture, and that the script that plants them knows the game's leaf blocks. */
class LabyrinthTreePictureTest {
    private static BufferedImage picture(String name) throws Exception {
        try (var in = LabyrinthTreePictureTest.class.getResourceAsStream("/assets/mcslime/textures/block/" + name + ".png")) {
            return ImageIO.read(in);
        }
    }

    /** Eight times the cypress' crown picture, leaf for leaf, from blue to green, each with the four long leaves of a flame besides. */
    @Test
    void eightColoursOfOnePicture() throws Exception {
        BufferedImage one = picture("rf_cypress_leaves_crown"), all = picture("labyrinth_tree_crown");
        assertEquals(128 * LeafShape.ACROSS, all.getWidth());
        assertEquals(128 * LeafShape.TONES / LeafShape.ACROSS, all.getHeight());
        double last = 1;
        for (int t = 0; t < LeafShape.TONES; t++) {
            double hue = 0;
            int n = 0, flame = 0;
            for (int x = 0; x < 128; x++) for (int y = 0; y < 128; y++) {
                int c = all.getRGB(t % LeafShape.ACROSS * 128 + x, t / LeafShape.ACROSS * 128 + y);
                boolean seen = c >>> 24 != 0;
                if (one.getRGB(x, y) >>> 24 != 0) assertTrue(seen, "a hole in colour " + (t + 1) + " at " + x + " " + y);
                else if (seen) {
                    flame++;
                    assertTrue(x >= 50 && y >= 60 && y < 88, "colour " + (t + 1) + " has something of its own at " + x + " " + y);
                }
                if (!seen) continue;
                hue += Color.RGBtoHSB(c >> 16 & 255, c >> 8 & 255, c & 255, null)[0];
                n++;
            }
            assertTrue(flame > 800, "colour " + (t + 1) + " has no long leaves");
            assertTrue(hue / n < last - 0.01, "colour " + (t + 1) + " is not greener than the one before");
            last = hue / n;
        }
    }

    @Test
    void theScriptKnowsTheLeaves() throws Exception {
        Path root = root();
        String script = Files.readString(root.resolve("scripts/sr2/mod_trees.py")), game = Files.readString(root.resolve("src/main/java/com/pryuan/mcslime/client/render/tree/WildTrees.java"));
        String crowns = script.substring(script.indexOf("CROWNS = "), script.indexOf(")}", script.indexOf("CROWNS = ")));
        assertEquals(names(game, "leaves\\(\"(\\w+)\""), names(crowns, "'(\\w+)'"));
    }

    /** Gradle runs the tests in a folder below the project's. */
    private static Path root() {
        for (Path cur = Path.of("").toAbsolutePath(); cur != null; cur = cur.getParent()) if (Files.exists(cur.resolve("build.gradle"))) return cur;
        return Path.of("").toAbsolutePath();
    }

    private static Set<String> names(String text, String pattern) {
        return Pattern.compile(pattern).matcher(text).results().map(m -> m.group(1)).collect(Collectors.toCollection(TreeSet::new));
    }
}
