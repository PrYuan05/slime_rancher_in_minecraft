package com.pryuan.mcslime.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.Set;
import java.util.TreeSet;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** Gigi's picture has every cell the renderer takes from it, and the renderer uses them all. */
class GigiRendererTest {
    private static BufferedImage picture() throws IOException {
        try (var in = GigiRendererTest.class.getResourceAsStream("/assets/mcslime/textures/entity/gigi_hologram.png")) {
            return ImageIO.read(in);
        }
    }

    private static int alpha(BufferedImage im, int cell, int x, int y) {
        return im.getRGB((int) (GigiRenderer.cellU(cell) * im.getWidth()) + x, (int) (GigiRenderer.cellV(cell) * im.getHeight()) + y) >>> 24;
    }

    @Test
    void everyPoseStandsOnItsLowestRowAndHasItsWhiteShape() throws IOException {
        BufferedImage im = picture();
        assertEquals(4 * GigiRenderer.CELL, im.getWidth());
        assertEquals(4 * GigiRenderer.CELL, im.getHeight());
        for (int pose = 0; pose < GigiRenderer.POSES; pose++) {
            int feet = 0, all = 0;
            for (int y = 0; y < GigiRenderer.CELL; y++) for (int x = 0; x < GigiRenderer.CELL; x++) {
                int a = alpha(im, pose, x, y);
                assertTrue(a == 0 || a == 255, "pose " + pose + ": her thinness is the renderer's");
                assertEquals(a, alpha(im, GigiRenderer.POSES + pose, x, y), "pose " + pose + " and its white shape differ at " + x + "," + y);
                if (a > 0) all++;
                if (a > 0 && y == GigiRenderer.CELL - 1) feet++;
            }
            assertTrue(all > 200 && feet >= 4, "pose " + pose + ": " + all + " px, " + feet + " on the lens");
        }
        assertTrue(alpha(im, GigiRenderer.GLOW, 16, 31) > 100 && alpha(im, GigiRenderer.GLOW, 16, 0) == 0, "the light should start at the lens and end below the top");
        assertEquals(-1, im.getRGB((int) (GigiRenderer.cellU(GigiRenderer.WHITE) * 128) + 7, (int) (GigiRenderer.cellV(GigiRenderer.WHITE) * 128) + 7), "the dashes' colour is the renderer's");
    }

    @Test
    void sheWavesWhenSheHasComeAndAgainLater() {
        Set<Integer> seen = new TreeSet<>();
        for (float age = 0; age < 700; age += 0.5F) seen.add(GigiRenderer.pose(age));
        assertEquals(Set.of(0, 1, 2, 3, 4, 5), seen);
        assertTrue(GigiRenderer.pose(20) >= GigiRenderer.WAVE && GigiRenderer.pose(20 + 320) >= GigiRenderer.WAVE && GigiRenderer.pose(150) <= GigiRenderer.BREATH);
        assertNotEquals(GigiRenderer.pose(13), GigiRenderer.pose(19), "her hand should move");
    }

    @Test
    void theDarkLinesRunOn() {
        assertEquals(1, GigiRenderer.line(3), 1e-6);
        assertEquals(0, GigiRenderer.line(1.5F), 1e-6);
        for (float at = 0; at < 9; at += 0.01F) assertTrue(Math.abs(GigiRenderer.line(at) - GigiRenderer.line(at + 0.01F)) < 0.011F, "a line jumps at " + at);
    }
}
